'use strict';

const vscode = require('vscode');
const {connect, help, java, jar} = require('./language');
const language = 'regelsuche';
const terminals = new WeakSet();
const graphs = {
    provideTerminalLinks({terminal, line}) {
        if (!terminals.has(terminal)) return [];
        const match = /(?:^|\s)Plot (.+\.svg)\s*$/.exec(line);
        if (!match || !require('node:path').isAbsolute(match[1])) return [];
        return [{startIndex:line.indexOf(match[1]), length:match[1].length, path:match[1],
            tooltip:'Diagramm neben dem Suchprogramm öffnen'}];
    },
    async handleTerminalLink(link) {
        const image = await vscode.workspace.fs.readFile(vscode.Uri.file(link.path));
        const panel = vscode.window.createWebviewPanel('regelsuche.plot', require('node:path').basename(link.path),
            vscode.ViewColumn.Beside, {enableScripts:false, localResourceRoots:[]});
        panel.webview.html = '<!doctype html><meta http-equiv="Content-Security-Policy" content="default-src \'none\'; img-src data:">' +
            '<img width="100%" alt="Regelsuche" src="data:image/svg+xml;base64,' + Buffer.from(image).toString('base64') + '">';
    }
};

function range({line, start, name}) {
    return new vscode.Range(line, start, line, start + name.length);
}

function providers(server, model) {
    async function at(doc, pos) {
        const {tokens} = await model(doc);
        return tokens.find(t => t.line === pos.line && t.start <= pos.character && pos.character <= t.start + t.name.length);
    }
    async function variable(doc, pos) {
        const token = await at(doc, pos);
        if (!token || token.definition < 0) throw new Error('Nur gebundene Namen lassen sich umbenennen.');
        return token;
    }
    async function references(doc, token) {
        if (!token || token.definition === -2) return [];
        return (await model(doc)).tokens.filter(t => t.definition === token.definition);
    }
    return {
        async provideCompletionItems(doc, pos) {
            const prefix = doc.getText().slice(0, doc.offsetAt(pos));
            return (await server.request('complete', prefix)).map(([kind, name, detail, snippet]) => {
                const item = new vscode.CompletionItem(name, vscode.CompletionItemKind[kind]);
                item.detail = detail;
                if (kind === 'Function') item.documentation = help.get(name);
                if (snippet) item.insertText = new vscode.SnippetString(snippet);
                return item;
            });
        },

        async provideHover(doc, pos) {
            const token = await at(doc, pos);
            if (!token) return;
            const text = new vscode.MarkdownString().appendCodeblock(token.name + ' : ' + token.detail);
            if (token.definition === -2 && help.has(token.name)) text.appendText(help.get(token.name));
            return new vscode.Hover(text);
        },

        async provideDefinition(doc, pos) {
            const tokens = await references(doc, await at(doc, pos));
            const binding = tokens.find(t => t.line === t.definition);
            if (binding) return new vscode.Location(doc.uri, range(binding));
        },

        async provideReferences(doc, pos, context) {
            const tokens = await references(doc, await at(doc, pos));
            return tokens.filter(t => context.includeDeclaration || t.line !== t.definition)
                .map(t => new vscode.Location(doc.uri, range(t)));
        },

        async prepareRename(doc, pos) {
            return range(await variable(doc, pos));
        },

        async provideRenameEdits(doc, pos, name) {
            const version = doc.version;
            const tokens = await references(doc, await variable(doc, pos));
            const edits = new vscode.WorkspaceEdit();
            let source = doc.getText();
            for (const token of tokens.reverse()) {
                const span = range(token);
                source = source.slice(0, doc.offsetAt(span.start)) + name + source.slice(doc.offsetAt(span.end));
                edits.replace(doc.uri, span, name);
            }
            await server.request('rename', source, name);
            if (doc.version === version) return edits;
        },

        async provideDocumentSymbols(doc) {
            return (await model(doc)).tokens.filter(t => t.definition === t.line).map(t =>
                new vscode.DocumentSymbol(t.name, t.detail, vscode.SymbolKind.Variable, doc.lineAt(t.line).range, range(t)));
        },

        async provideDocumentFormattingEdits(doc, options) {
            const version = doc.version;
            const indent = options.insertSpaces ? ' '.repeat(options.tabSize) : '\t';
            const rows = await server.request('format', doc.getText(), indent);
            if (doc.version !== version) return [];
            const changes = [];
            rows.forEach(([, formatted], i) => {
                const line = doc.lineAt(i);
                if (formatted !== line.text) changes.push(vscode.TextEdit.replace(line.range, formatted));
            });
            return changes;
        }
    };
}

async function toggleBreakpoint(server) {
    const editor = vscode.window.activeTextEditor;
    if (editor?.document.languageId !== language) return;
    const doc = editor.document, version = doc.version;
    const [[change]] = await server.request('breakpoint', doc.getText(), editor.selection.active.line);
    if (+change === 0 || version !== doc.version) return;
    const line = doc.lineAt(Math.abs(+change) - 1);
    const indent = line.text.slice(0, line.firstNonWhitespaceCharacterIndex);
    return editor.edit(edit => {
        if (+change < 0) edit.delete(line.rangeIncludingLineBreak);
        else edit.insert(line.range.start, indent + 'breakpoint' + (doc.eol === vscode.EndOfLine.CRLF ? '\r\n' : '\n'));
    });
}

async function debug(server) {
    const doc = vscode.window.activeTextEditor?.document;
    if (!vscode.workspace.isTrusted || doc?.languageId !== language) return;
    if (doc.uri.scheme !== 'file' || (doc.isDirty && !(await doc.save())))
        return vscode.window.showWarningMessage('Zum Debuggen das Programm als lokale Datei speichern.');
    const parameters = [];
    for (const [option, title] of await server.request('inputs', doc.getText())) {
        const [file] = await vscode.window.showOpenDialog({canSelectMany:false, filters:{Messwerte:['csv']}, title}) || [];
        if (!file || file.scheme !== 'file') return;
        if (option) parameters.push(option);
        parameters.push(file.fsPath);
    }
    const terminal = vscode.window.createTerminal({name:'Regelsuche', shellPath:java,
        shellArgs:['-cp', jar, 'SearchConsole', doc.uri.fsPath, ...parameters]});
    terminals.add(terminal);
    terminal.show();
}

exports.activate = context => {
    if (!vscode.workspace.isTrusted) return;
    const server = connect();
    const cache = new WeakMap();
    function model(doc) {
        if (cache.get(doc)?.version !== doc.version) {
            cache.set(doc, {version: doc.version, value: server.analyze(doc.getText())});
        }
        return cache.get(doc).value;
    }

    const provider = providers(server, model);
    const api = vscode.languages;
    const diagnostics = api.createDiagnosticCollection(language);
    let reported = false;
    async function check(doc) {
        if (doc.languageId !== language) return;
        const version = doc.version;
        try {
            const state = await model(doc);
            if (doc.version !== version || doc.isClosed) return;
            const issues = state.errorLine < 0 ? [] :
                [new vscode.Diagnostic(doc.lineAt(state.errorLine).range, state.diagnostic)];
            diagnostics.set(doc.uri, issues);
        } catch (error) {
            if (!reported) vscode.window.showErrorMessage('Regelsuche benötigt Java 25 und regelsuche.jar. ' + error.message);
            reported = true;
        }
    }
    context.subscriptions.push(
        server, diagnostics,
        vscode.window.registerTerminalLinkProvider(graphs),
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
        vscode.commands.registerCommand('regelsuche.toggleBreakpoint', () => toggleBreakpoint(server)),
        vscode.commands.registerCommand('regelsuche.debug', () => debug(server))
    );
    vscode.workspace.textDocuments.forEach(check);
};
