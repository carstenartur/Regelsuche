'use strict';

const vscode = require('vscode');
const {analyze, formatLine, identifier, suggestions} = require('./language');
const language = 'regelsuche';

const cache = new WeakMap();
function model(doc) {
    if (cache.get(doc)?.version !== doc.version) {
        cache.set(doc, {version: doc.version, value: analyze(doc.getText())});
    }
    return cache.get(doc).value;
}

function range({line, start, text}) {
    return new vscode.Range(line, start, line, start + text.length);
}

function at(doc, position) {
    const word = doc.getWordRangeAtPosition(position);
    return word && model(doc).links.get(position.line + ':' + word.start.character)?.entity;
}

function requireVariable(doc, position) {
    const variable = at(doc, position);
    if (!variable?.at) throw new Error('Nur gebundene Namen lassen sich umbenennen.');
    return variable;
}

const provider = {
    provideCompletionItems(doc, pos) {
        const prefix = doc.lineAt(pos.line).text.slice(0, pos.character);
        return suggestions(model(doc), pos.line, prefix).map(s => {
            const kind = vscode.CompletionItemKind;
            const item = new vscode.CompletionItem(s.name, s.type ? kind.Variable : s.args ? kind.Function : kind.Keyword);
            item.detail = s.signature || s.type;
            item.documentation = s.doc;
            if (s.snippet) item.insertText = new vscode.SnippetString(s.snippet);
            return item;
        });
    },

    provideHover(doc, pos) {
        const entity = at(doc, pos);
        if (!entity) return;
        const text = new vscode.MarkdownString().appendCodeblock(entity.signature || entity.name + ' : ' + entity.type);
        if (entity.doc) text.appendText(entity.doc);
        return new vscode.Hover(text);
    },

    provideDefinition(doc, pos) {
        const variable = at(doc, pos);
        if (variable?.at) return new vscode.Location(doc.uri, range(variable.at));
    },

    provideReferences(doc, pos, context) {
        const variable = at(doc, pos);
        if (!variable?.uses) return [];
        const refs = context.includeDeclaration && variable.at ? [variable.at, ...variable.uses] : variable.uses;
        return refs.map(token => new vscode.Location(doc.uri, range(token)));
    },

    prepareRename(doc, pos) {
        return range(requireVariable(doc, pos).at);
    },

    provideRenameEdits(doc, pos, name) {
        const variable = requireVariable(doc, pos);
        if (!identifier.test(name) || (variable.name !== name && model(doc).symbols.has(name)))
            throw new Error('Ungültiger oder bereits vergebener Name.');
        const edits = new vscode.WorkspaceEdit();
        for (const token of [variable.at, ...variable.uses]) edits.replace(doc.uri, range(token), name);
        return edits;
    },

    provideDocumentSymbols(doc) {
        return model(doc).declarations.map(v =>
            new vscode.DocumentSymbol(v.name, v.type, vscode.SymbolKind.Variable, doc.lineAt(v.at.line).range, range(v.at)));
    },

    provideDocumentFormattingEdits(doc, options) {
        if (model(doc).legacy) return [];
        const indent = options.insertSpaces ? ' '.repeat(options.tabSize) : '\t';
        const changes = [];
        for (let i = 0; i < doc.lineCount; ++i) {
            const line = doc.lineAt(i);
            const formatted = formatLine(line.text, indent);
            if (formatted !== line.text) changes.push(vscode.TextEdit.replace(line.range, formatted));
        }
        return changes;
    }
};

function toggleBreakpoint(editor, edit) {
    const doc = editor.document;
    if (doc.languageId !== language || model(doc).legacy) return;
    const index = editor.selection.active.line;
    const current = doc.lineAt(index);
    for (const i of [index, index - 1]) {
        if (i >= 0 && doc.lineAt(i).text.trim() === 'breakpoint') {
            edit.delete(doc.lineAt(i).rangeIncludingLineBreak);
            return;
        }
    }
    if (!/^\s*(let|watch|return)\s/.test(current.text)) return;
    const indent = current.text.slice(0, current.firstNonWhitespaceCharacterIndex);
    edit.insert(current.range.start, indent + 'breakpoint' + (doc.eol === vscode.EndOfLine.CRLF ? '\r\n' : '\n'));
}

exports.activate = context => {
    const api = vscode.languages;
    const diagnostics = api.createDiagnosticCollection(language);
    function check(doc) {
        if (doc.languageId !== language) return;
        diagnostics.set(doc.uri, model(doc).issues.map(i => new vscode.Diagnostic(range(i.at), i.message)));
    }
    context.subscriptions.push(
        diagnostics,
        vscode.workspace.onDidOpenTextDocument(check),
        vscode.workspace.onDidChangeTextDocument(event => check(event.document)),
        vscode.workspace.onDidCloseTextDocument(doc => diagnostics.delete(doc.uri)),
        api.registerCompletionItemProvider(language, provider, ' '),
        api.registerHoverProvider(language, provider),
        api.registerDefinitionProvider(language, provider),
        api.registerReferenceProvider(language, provider),
        api.registerRenameProvider(language, provider),
        api.registerDocumentSymbolProvider(language, provider),
        api.registerDocumentFormattingEditProvider(language, provider),
        vscode.commands.registerTextEditorCommand('regelsuche.toggleBreakpoint', toggleBreakpoint)
    );
    vscode.workspace.textDocuments.forEach(check);
};
