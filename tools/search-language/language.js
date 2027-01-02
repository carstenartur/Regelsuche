'use strict';

const fs = require('node:fs');
const path = require('node:path');
const identifier = /^[A-Za-z]\w*$/;

const commands = new Map();
for (const row of fs.readFileSync(path.join(__dirname, 'commands.tsv'), 'utf8').trim().split(/\r?\n/)) {
    const [name, types, result, doc] = row.split('\t');
    commands.set(name, {name, args: types.split(' '), result, doc, signature: name + ' ' + types + ' → ' + result});
}

function tokens(line, index) {
    const code = line.split('#', 1)[0];
    return Array.from(code.matchAll(/\S+/g), m => ({line: index, start: m.index, text: m[0]}));
}

function accepts(expected, variable) {
    if (!variable) return false;
    switch (expected) {
        case 'Source': return ['Dataset', 'Residuals', 'Archive'].includes(variable.type);
        case 'Basis': return variable.type === 'Archive' && variable.basis;
        case 'Dataset': return ['Dataset', 'Residuals'].includes(variable.type);
        default: return variable.type === expected;
    }
}

function analyze(text) {
    const lines = text.split(/\r?\n/).map(tokens).filter(row => row.length);
    const legacy = !lines.some(([first]) => first.text === 'return') && lines.some(([first,, third]) => ['fit', 'run', 'allow', 'offer', 'limit', 'def', 'rule'].includes(first.text)
        || (first.text === 'let' && third?.text === ':'));
    const issues = [], symbols = new Map(), declarations = [], links = new Map();
    const data = {name: 'data', type: 'Dataset', target: 'data', uses: []};
    symbols.set('data', data);
    const result = {legacy, issues, symbols, declarations, links,
        header: lines[0]?.[0].line, budget: lines[1]?.[0].line};
    if (legacy || !lines.length) return result;

    function issue(at, message) { issues.push({at, message}); }
    function link(at, entity) { links.set(at.line + ':' + at.start, {at, entity}); }
    function argument(at, type) {
        if (type === 'Millis') {
            if (!/^\d{1,7}$/.test(at.text) || +at.text < 1 || +at.text > 3600000)
                issue(at, 'CPU-Budget zwischen 1 und 3600000 ms erwartet.');
            return;
        }
        const variable = symbols.get(at.text);
        if (!variable) return issue(at, 'Unbekannter Name: ' + at.text);
        link(at, variable);
        variable.uses.push(at);
        if (type && !accepts(type, variable)) {
            issue(at, type === 'Basis' ? 'Archiv mit adaptiver Basis erwartet.' : type + ' erwartet, gefunden: ' + variable.type);
        }
        return variable;
    }

    function bind([letToken, name, assignment, call, ...args]) {
        if (!identifier.test(name?.text || '') || assignment?.text !== ':=' || !call)
            return issue(letToken, 'Erwartet wird let name := befehl …');
        if (symbols.has(name.text)) return issue(name, 'Name bereits gebunden: ' + name.text);
        const command = commands.get(call.text);
        if (!command) return issue(call, 'Unbekannter Befehl: ' + call.text);
        link(call, command);
        if (args.length !== command.args.length) issue(call, command.signature);
        const values = args.map((arg, i) => command.args[i] && argument(arg, command.args[i]));
        const [left, right] = values;
        if (call.text === 'union' && left && right && left.target !== right.target)
            issue(args[1], 'Archive müssen dieselben Zielwerte verwenden.');
        const variable = {
            name: name.text, type: command.result, at: name, uses: [],
            target: command.result === 'Residuals' ? name.text : left?.target,
            basis: call.text === 'adaptive' || left?.basis || (call.text === 'union' && right?.basis)
        };
        symbols.set(name.text, variable);
        declarations.push(variable);
        link(name, variable);
    }

    const [header, budget, ...body] = lines;
    const words = header.map(t => t.text).join(' ');
    if (!/^search [A-Za-z]\w* : Search := by$/.test(words))
        issue(header[0], 'Kopfzeile: search name : Search := by');
    if (budget?.[0].text !== 'budget' || budget.length !== 2)
        issue(budget?.[0] || header[0], 'Gesamtbudget fehlt: budget 45000');
    else argument(budget[1], 'Millis');

    for (const row of body) {
        const [first, second] = row;
        if (result.end !== undefined) issue(first, 'Anweisung nach return.');
        else if (first.text === 'let') bind(row);
        else if (first.text === 'breakpoint') {
            if (second) issue(second, 'breakpoint benötigt kein Argument.');
        } else if (first.text === 'watch' || first.text === 'return') {
            if (row.length !== 2) issue(first, 'Genau ein Name erwartet.');
            else argument(second, first.text === 'watch' ? undefined : 'Formula');
            if (first.text === 'return') result.end = first.line;
        } else issue(first, 'Anweisung erwartet: let, watch, breakpoint oder return.');
    }
    if (result.end === undefined) issue(lines.at(-1)[0], 'Am Ende fehlt return mit einer Formel.');
    return result;
}

function suggestions(model, line, prefix) {
    if (model.legacy || prefix.includes('#') || line > model.end) return [];
    const words = prefix.trimStart().split(/\s+/);
    words.pop(); // VS Code filters by the word being edited.
    const [first, , assignment, operation, input] = words;
    if (!first) {
        const controls = [
            {name:'search', snippet:'search ${1:experiment} : Search := by\n    budget ${2:45000}\n    $0'},
            {name:'budget', snippet:'budget ${1:45000}'},
            {name:'let', snippet:'let ${1:name} := $0'},
            {name:'watch'}, {name:'breakpoint'}, {name:'return'}
        ];
        if (model.header === undefined || line <= model.header) return controls.slice(0, 1);
        if (model.budget === undefined || line <= model.budget) return controls.slice(1, 2);
        return controls.slice(2);
    }
    const available = [...model.symbols.values()].filter(v => !v.at || v.at.line < line);
    if (first === 'let' && assignment === ':=' && !operation) {
        return [...commands.values()].map(command => {
            const args = command.args.map((type, i) => {
                const value = type === 'Millis' ? '1000' : available.find(v => accepts(type, v))?.name || type;
                return '${' + (i + 1) + ':' + value + '}';
            });
            return {...command, snippet: [command.name, ...args].join(' ')};
        });
    }
    if (first === 'watch' && words.length === 1) return available;
    const expected = first === 'return' && words.length === 1 ? 'Formula'
        : first === 'let' && assignment === ':=' && commands.get(operation)?.args[words.length - 4];
    return available.filter(v => accepts(expected, v) &&
        (operation !== 'union' || !input || model.symbols.get(input)?.target === v.target));
}

function formatLine(text, indent) {
    const hash = text.indexOf('#');
    const code = (hash < 0 ? text : text.slice(0, hash)).trim().replace(/\s+/g, ' ');
    if (!code) return text.trimEnd();
    const comment = hash < 0 ? '' : '  ' + text.slice(hash).trimEnd();
    return (/^search /.test(code) ? '' : indent) + code + comment;
}

module.exports = {commands, identifier, analyze, suggestions, formatLine};
