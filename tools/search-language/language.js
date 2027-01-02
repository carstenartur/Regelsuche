'use strict';

const {spawn} = require('node:child_process');
const readline = require('node:readline');
const fs = require('node:fs');
const path = require('node:path');
const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
const jar = path.join(__dirname, 'regelsuche.jar');
const encode = value => Buffer.from(String(value)).toString('base64');
const decode = value => Buffer.from(value, 'base64').toString('utf8');
const help = new Map(fs.readFileSync(path.join(__dirname, 'commands.tsv'), 'utf8')
    .trim().split(/\r?\n/).map(line => {
        const [name,,, description] = line.split('\t');
        return [name, description];
    }));

// One in-order pipe per extension host. All language queries use the JVM compiler.
function connect() {
    const child = spawn(java, ['-Xmx192m', '-cp', jar, 'de.regelsuche.math.algorithms.scientific.EditorServer'],
        {cwd: __dirname, windowsHide: true});
    let failure, errorText = '', rows = [];
    const queue = [];
    function failed(error) {
        failure ??= error;
        for (const item of queue.splice(0)) item.reject(failure);
    }
    child.on('error', failed);
    child.stdin.on('error', failed);
    child.stderr.setEncoding('utf8').on('data', chunk => { errorText = (errorText + chunk).slice(-1024); });
    child.on('close', () => failed(new Error(errorText || 'Java-Prozess beendet.')));
    readline.createInterface({input: child.stdout, crlfDelay: Infinity}).on('line', line => {
        if (!queue.length) return;
        if (line) {
            rows.push(line.split('\t').map(decode));
            return;
        }
        const item = queue.shift();
        const error = rows.find(row => row[0] === 'error');
        if (error) item.reject(new Error(error[1]));
        else item.resolve(rows);
        rows = [];
    });
    function request(operation, source, argument = '') {
        if (failure) return Promise.reject(failure);
        return new Promise((resolve, reject) => {
            queue.push({resolve, reject});
            child.stdin.write(operation + '\t' + encode(source) + '\t' + encode(argument) + '\n');
        });
    }
    async function analyze(source) {
        const [header, ...data] = await request('analyze', source);
        const tokens = data.map(([, line, start, name, detail, definition]) =>
            ({line:+line, start:+start, name, detail, definition:+definition}));
        return {legacy:header[1] === 'true', errorLine:+header[2], diagnostic:header[3], tokens};
    }
    return {request, analyze, dispose: () => child.kill()};
}

module.exports = {connect, help, java, jar};
