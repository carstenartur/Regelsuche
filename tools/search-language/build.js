'use strict';

// Assemble the editor and debugger from the same compiled classes as the JVM API.
const path = require('node:path');
const fs = require('node:fs');
const os = require('node:os');
const {execFileSync} = require('node:child_process');
const modules = process.argv.length > 2 ? process.argv.slice(2) :
    ['regelsuche-math-algorithms', 'regelsuche-core'].map(m => path.resolve(__dirname, '../..', m, 'target/classes'));
const classes = fs.mkdtempSync(path.join(os.tmpdir(), 'regelsuche-'));
function run(tool, ...args) {
    const command = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', tool) : tool;
    execFileSync(command, args, {cwd: __dirname, stdio: 'inherit'});
}
try {
    run('javac', '-proc:none', '-Xlint:all', '-Werror', '-cp', modules.join(path.delimiter),
        '-d', classes, 'EditorServer.java', 'SearchConsole.java');
    run('jar', '--create', '--file', 'regelsuche.jar', '-C', classes, '.', '-C', '../..', 'LICENSE',
        ...modules.flatMap(m => ['-C', m, 'de/regelsuche']));
} finally {
    fs.rmSync(classes, {recursive:true, force:true});
}
