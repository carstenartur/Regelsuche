'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const language = require('./language');
const read = file => fs.readFileSync(path.join(__dirname, file), 'utf8');
const example = read('residual.rsearch');
const loop = read('inverse.rsearch');
const server = language.connect();
test.after(() => server.dispose());

test('source scopes for old and typed programs, JVM signatures and help texts', async () => {
    const patterns = require('./grammar.json').patterns.map(p => new RegExp(p.match));
    for (const line of ['run adaptive 1000', 'polynomial 500', 'let a := best b', '# result', 'watch f', 'for f in a', 'plot x'])
        assert.ok(patterns.some(pattern => pattern.test(line)));
    for (const old of ['fit all 1000\nsymbolic 500', 'search x : Search := by\nbudget 1\nrun expand 1'])
        assert.equal((await server.analyze(old)).legacy, true);
    const calls = await server.request('complete', example.split('polynomial')[0]);
    assert.deepEqual(new Set(calls.map(row => row[1])), new Set(language.help.keys()));
    for (const [, name] of calls) assert.ok(language.help.get(name));
});

test('one running VM analyzes interleaved Unicode, incomplete and invalid documents', async () => {
    const source = example.replaceAll('\n', '\r\n') + '# µ 𐓐';
    const [valid, invalid, proposals, formatting] = await Promise.all([
        server.analyze(source), server.analyze(example.replace('union base scored', 'union base extra')),
        server.request('complete', loop.split('plot fitted')[0] + 'plot '), server.request('format', source, '\t')
    ]);
    assert.equal(valid.errorLine, -1);
    assert.deepEqual(valid.tokens.filter(t => t.name === 'f').map(t => t.line), [3, 4, 9]);
    assert.equal(invalid.errorLine, 11);
    assert.match(invalid.diagnostic, /different targets/);
    assert.deepEqual(proposals.map(row => row[1]), ['back', 'data', 'errors', 'fitted']);
    assert.equal(formatting[1][1], '\tbudget 8000');
    assert.equal(formatting.at(-1)[1], '# µ 𐓐');
    await assert.rejects(server.request('rename', source, 'x\nwatch data'));
    await assert.rejects(server.request('rename', source.replace('let f :=', 'let base :='), 'base'));
    await server.request('rename', source, 'f');
    assert.deepEqual(await server.request('breakpoint', source, 7), [['-7']]);
});

test('the packaged JVM debugger emits three SVGs at a breakpoint', t => {
    const dir = fs.mkdtempSync(path.join(require('node:os').tmpdir(), 'search graphs '));
    t.after(() => fs.rmSync(dir, {recursive:true, force:true}));
    const output = require('node:child_process').execFileSync(language.java, [
        '-Djava.io.tmpdir=' + dir, '-cp', language.jar, 'SearchConsole', 'inverse.rsearch', 'sample.csv'
    ], {cwd:__dirname, input:'continue\nquit\n', encoding:'utf8'});
    assert.match(output, /Kandidat 1/);
    const files = fs.readdirSync(dir).filter(name => name.endsWith('.svg'));
    assert.equal(files.length, 3);
    for (const file of files) assert.match(fs.readFileSync(path.join(dir, file), 'utf8'), /<svg/);
});

function activate(api, bridge) {
    const extension = {}, subscriptions = [];
    vm.runInNewContext(read('extension.js'), {exports:extension, Buffer, require: name =>
        name === 'vscode' ? api : name === './language' ? bridge : require(name)});
    extension.activate({subscriptions});
    return subscriptions;
}

test('no Java or debugger in untrusted workspaces', () => {
    assert.equal(activate({workspace:{isTrusted:false}}, {connect:() => assert.fail()}).length, 0);
});

test('VS Code uses Java locations, validates renames and exposes links only on debugger terminals', async () => {
    const doc = {languageId:'regelsuche', uri:{scheme:'file', fsPath:'/an example.rsearch'},
        version:1, getText:() => example, lineAt:i => ({
            text:example.split('\n')[i], firstNonWhitespaceCharacterIndex:4, range:{start:i}, rangeIncludingLineBreak:i
        }), offsetAt:pos => example.split('\n').slice(0, pos.line).reduce((n, s) => n + s.length + 1, pos.character)};
    let links, provider, check, inserted, terminalOptions, graphOptions;
    const commands = {}, terminal = {show(){}}, webview = {};
    const api = {
        workspace:{isTrusted:true, textDocuments:[], onDidOpenTextDocument(fn){ check = fn; },
            onDidChangeTextDocument(){}, onDidCloseTextDocument(){}, fs:{readFile:async () => Buffer.from('<svg/>')}},
        commands:{registerCommand:(name, fn) => { commands[name] = fn; }},
        languages:new Proxy({createDiagnosticCollection:() => ({set:(_, issues) => assert.equal(issues.length, 0)})}, {
            get:(target, key) => target[key] || ((_, methods) => { provider = methods; })
        }), EndOfLine:{CRLF:2},
        window:{
            activeTextEditor:{document:doc, selection:{active:{line:4}}, edit:fn => fn({insert:(...parts) => { inserted = parts; }})},
            registerTerminalLinkProvider(p){ links = p; },
            showOpenDialog:async () => [{scheme:'file', fsPath:'/path with spaces/sample.csv'}],
            createTerminal(options){ terminalOptions = options; return terminal; },
            createWebviewPanel(type, title, column, options){ graphOptions = options; return {webview}; }
        },
        Range:class {constructor(line, character, endLine, end){this.start={line,character}; this.end={line:endLine,character:end};}},
        WorkspaceEdit:class {edits = []; replace(uri, range, name){this.edits.push([range.start.line, name]);}},
        Uri:{file:f => f}, ViewColumn:{Beside:2}
    };
    activate(api, {...language, connect:() => server});
    await check(doc);
    await commands['regelsuche.toggleBreakpoint']();
    assert.deepEqual(inserted, [4, '    breakpoint\n']);
    const pos = {line:4, character:28};
    const changes = await provider.provideRenameEdits(doc, pos, 'model');
    assert.deepEqual(changes.edits, [[9,'model'], [4,'model'], [3,'model']]);
    await assert.rejects(provider.provideRenameEdits(doc, pos, 'base'));
    await commands['regelsuche.debug']();
    assert.deepEqual(Array.from(terminalOptions.shellArgs.slice(-2)), [doc.uri.fsPath, '/path with spaces/sample.csv']);
    const line = 'Plot /path with spaces/graph.svg';
    assert.equal(links.provideTerminalLinks({terminal:{}, line}).length, 0);
    const [graph] = links.provideTerminalLinks({terminal, line});
    assert.equal(graph.path, '/path with spaces/graph.svg');
    await links.handleTerminalLink(graph);
    assert.equal(graphOptions.enableScripts, false);
    assert.match(webview.html, /data:image\/svg\+xml;base64,PHN2Zy8\+/);
});

test('the Java compiler tells the debugger which input files to request', async () => {
    assert.deepEqual(await server.request('inputs', read('series.rsearch')), []);
    const evidence = await server.request('inputs', read('validate.rsearch'));
    assert.deepEqual(evidence.map(row => row[0]), ['--validate', '']);
    for (const program of ['thermal.rsearch', 'reservoir.rsearch'])
        assert.equal((await server.request('inputs', read(program))).length, 1);
});
