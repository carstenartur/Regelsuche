'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const language = require('./language');
const {analyze, commands, formatLine, suggestions} = language;
const read = file => fs.readFileSync(path.join(__dirname, file), 'utf8');
const example = read('residual.rsearch');
const plan = [
    'search test : Search := by', 'budget 5000', 'let a := adaptive data 1000',
    'let f := best a', 'let r := residuals data f', 'let p := polynomial r 400',
    'let b := offer data f', 'let m := union b a', 'let h := refit m 500',
    'watch h', 'return f'
].join('\n');

test('catalogue and syntax scopes cover both dialects', () => {
    assert.equal(commands.size, read('commands.tsv').trim().split('\n').length);
    for (const command of commands.values()) assert.ok(command.doc);
    const patterns = require('./grammar.json').patterns.map(p => new RegExp(p.match));
    for (const line of ['run adaptive 1000', 'polynomial 500', 'let a := best b', '# result', 'watch f'])
        assert.ok(patterns.some(pattern => pattern.test(line)));
    for (const legacy of ['fit all 1000\nsymbolic 500', 'search x : Search := by\nbudget 1\nrun expand 1'])
        assert.equal(analyze(legacy).legacy, true);
});

test('typed bindings, debug statements and references', () => {
    assert.deepEqual(analyze(example.replaceAll('\n', '\r\n')).issues, []);
    const model = analyze(plan);
    assert.deepEqual(model.issues, []);
    assert.deepEqual(model.symbols.get('f').uses.map(t => t.line), [4, 6, 10]);
    assert.equal(model.links.get('10:7').entity.at.line, 3);
    assert.equal(model.links.get('3:9').entity, commands.get('best'));
    assert.equal(model.symbols.get('p').target, 'r');
});

test('typed argument suggestions ignore later bindings and comments', () => {
    const model = analyze(plan);
    const names = (line, prefix) => suggestions(model, line, prefix).map(s => s.name);
    assert.deepEqual(names(3, 'let f := best '), ['a']);
    assert.deepEqual(names(9, 'let x := refit '), ['a','m','h']);
    assert.deepEqual(names(9, 'let x := union p '), ['p']);
    assert.deepEqual(names(9, 'let x := predict '), ['data','r']);
    assert.deepEqual(names(9, 'return '), ['f']);
    assert.deepEqual(names(8, 'watch a # '), []);
    const call = suggestions(model, 5, 'let p := pol').find(c => c.name === 'polynomial');
    assert.ok(call.snippet.includes('1000'));
});

test('diagnostics identify bad syntax, data flow, ancestry and CPU limits', () => {
    for (const [from, to, pattern] of [
        ['union b a','union b p',/Zielwerte/], ['best a','best z',/Unbekannter Name/],
        ['refit m','refit b',/adaptive/], ['let m','let f',/bereits/],
        ['return f','return p',/Formula/], ['5000','00000001',/CPU/], ['400','0',/CPU/],
        ['5000','3600001',/CPU/], ['best a','bes a',/Befehl/],
        ['watch h','watch f h',/Genau/], ['watch h','breakpoint h',/Argument/],
        ['return f','return f\nwatch f',/nach return/], ['return f','',/Ende/]
    ]) assert.ok(analyze(plan.replace(from, to)).issues.some(i => pattern.test(i.message)), to);
});

test('formatting preserves tokens and comment contents', () => {
    const line = formatLine(' let   a :=    best pool # a   b', '  ');
    assert.equal(line, '  let a := best pool  # a   b');
    assert.equal(formatLine(line, '  '), line);
    assert.equal(formatLine('   search test : Search := by', ' '), 'search test : Search := by');
});

test('extension wiring and breakpoint command via editor test double', () => {
    const doc = {languageId:'regelsuche', version:1, getText:() => plan, lineAt:i => ({
        text:plan.split('\n')[i], firstNonWhitespaceCharacterIndex:0, range:{start:i}, rangeIncludingLineBreak:i
    })};
    let toggle, provider, errors;
    const diagnostics = {set:(_, issues) => { errors = issues; }};
    const api = {
        workspace:{textDocuments:[doc], onDidOpenTextDocument(){}, onDidChangeTextDocument(){}, onDidCloseTextDocument(){}},
        commands:{registerTextEditorCommand:(name, fn) => { toggle = fn; }},
        languages:new Proxy({createDiagnosticCollection:() => diagnostics}, {
            get:(target, key) => target[key] || ((_, methods) => { provider = methods; })
        }), EndOfLine:{CRLF:2}
    };
    const extension = {};
    vm.runInNewContext(read('extension.js'), {exports:extension, require:name => name === 'vscode' ? api : language});
    extension.activate({subscriptions:[]});
    assert.equal(errors.length, 0);
    assert.equal(typeof provider.provideDocumentFormattingEdits, 'function');
    const editor = {document:doc, selection:{active:{line:4}}};
    let edit;
    toggle(editor, {insert:(...parts) => { edit = parts; }});
    assert.deepEqual(edit, [4, 'breakpoint\n']);
    doc.lineAt = i => ({text:i === 3 ? 'breakpoint' : 'watch f', rangeIncludingLineBreak:i});
    toggle(editor, {delete:i => { edit = i; }});
    assert.equal(edit, 3);
});
