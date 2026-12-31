// node formula_test.js [--jvm] [--runtimes]
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const f = require('./formula.js');

function near(got, expected, tolerance = 1e-11) {
  assert.ok(Number.isFinite(got) && Math.abs(got-expected) < tolerance * Math.max(1,Math.abs(expected)),
    String(got)+' vs '+expected);
}
const evaluate = (expr, row=[]) => f.evaluate(f.parse(expr),row);
assert.equal(evaluate('-2**2'),-4);
assert.equal(evaluate('(-2.0)**2'),4);
assert.equal(evaluate('pow(2, 3^2)'),512);
assert.equal(evaluate('2^-3'),1/8);
assert.equal(evaluate('3-1-2'),0);
assert.equal(evaluate('1/2*3'),1.5);
assert.equal(evaluate('ln(e)+cos(pi)+sqrt2'),Math.SQRT2);
assert.equal(evaluate('(-0.0)'),-0);
assert.equal(evaluate('x15',Array(16).fill(8)),8);
assert.equal(f.inputs(f.parse('x15+x2')),16);
assert.equal(f.size(f.parse('1+x0*x0')),5);
assert.ok(Number.isNaN(evaluate('sqrt(-1)')));
for (const bad of ['', 'x16','x01','x0 x1','MAX(1,2)','x0=0','x0+','constructor','__proto__',
  'constructor(x0)','(x0))','sin(1,2)','pow(x0)','1.23.3','1E99E1','1E444','1E-555',
  'NaN','<svg>','x0;print(1)','x0["a"]', '('.repeat(200)+'x1'+')'.repeat(200),
  'abs('.repeat(65)+'x0'+')'.repeat(65),' '.repeat(40000)]) assert.throws(()=>f.parse(bad));
for (const bad of [{op:'constructor'},{op:'var',index:99},{op:'num',value:'NaN'},
  {op:'+',args:[]},{op:'num',value:null}]) {
  assert.throws(()=>f.format(bad,'js'));
  assert.throws(()=>f.fromJSON(JSON.stringify({schema:'regelsuche.formula/1',tree:bad})));
}
assert.throws(()=>f.format(f.parse('1'),'constructor'));
assert.throws(()=>f.fromJSON('{"schema":"other","tree":{"op":"num","value":1}}'));
assert.throws(()=>f.fromJSON(' '.repeat(131073)));

const expressions = [
  'sin(x0)+cos(x1)-tan(x0/3)+atan(x0)+tanh(x1)+sign(x0-x1)',
  'sqrt(abs(x1))+exp(x0)+log(2+x0)+2.25E-8',
  '20+60*exp(-x0/30)',
  'x0^(-2.41)+((-3.25)*x1)+1/2',
  'pi+sqrt2+e-(-0.0)+sign(0.0)',
  '(x0**x1)+cos(x0*x1)/(x0+x1)',
  '2.3234726699412206E-5+(-1.951015831895466)*x0'
];
for (const source of expressions) {
  const tree = f.parse(source);
  assert.deepEqual(f.fromJSON(f.format(tree,'json')),tree);
  assert.deepEqual(f.parse(f.format(tree,'text')),tree);
  for (const id of Object.keys(f.formats)) {
    const s = f.format(tree,id);
    assert.ok(s.length > 0 && !/(undefined|NaN|Infinity)/.test(s));
    assert.ok(f.hint(id,'en'));
  }
}
// Reverse the spreadsheet syntax for independent checks of cell mapping, grouping,
// function translation and decimal separators. No spreadsheet runtime is implied.
for (const id of ['excel','calc','excelDE','calcDE']) {
  for (const source of expressions) {
    const formula = f.format(f.parse(source),id);
    assert.ok(formula.startsWith('='));
    const canonical = formula.slice(1).replaceAll(',','.')
      .replace(/\b([A-P])2\b/g,(_,letter)=>'x'+(letter.charCodeAt(0)-65))
      .replace(/[A-Z]+(?=\()/g,fn=>({WURZEL:'sqrt',ARCTAN:'atan',VORZEICHEN:'sign',LN:'log'})[fn] || fn.toLowerCase());
    near(evaluate(canonical,[0.75,1.25]), evaluate(source,[0.75,1.25]));
  }
}
assert.equal(f.format(f.parse('sin(x0)+sqrt(x1)'),'excelDE'),'=(SIN(A2)+WURZEL(B2))');
assert.equal(f.format(f.parse('atan(-0.25)+sign(log(x15))'),'calcDE'),'=(ARCTAN((-0,25))+VORZEICHEN(LN(P2)))');
assert.equal(f.format(f.parse('x0^x1'),'matlab'),'(x0.^x1)');
assert.equal(f.format(f.parse('x0^x1'),'java'),'Math.pow(x0,x1)');
assert.equal(f.format(f.parse('log(x0)'),'maple'),'ln(x0)');
assert.equal(f.format(f.parse('atan(x0)'),'mathematica'),'ArcTan[x0]');
assert.equal(f.format(f.parse('sqrt(x0)/x1'),'latex'),'\\frac{\\sqrt{x_{0}}}{x_{1}}');
assert.match(f.format(f.parse('x0^2'),'mathml'),/<msup>/);
assert.equal(f.format(f.parse('1+1E-8'),'r'),'(1+1E-8)');

for (const expr of expressions.concat(['1/(x0-1)','x0*x0*x0-3*x0+1','abs(x0)'])) {
  const t = f.parse(expr), h = 1e-5, point = [1.25,2.1];
  for (let k=0; k<2; k++) {
    let current = t;
    for (let j=0; j<2; j++) {
      const sample = delta => f.evaluate(current,point.map((x,i)=>i===k ? x+delta : x));
      const reference = (sample(h)-sample(-h))/(2*h);
      current = f.derivative(current,k);
      near(f.evaluate(current,point),reference,1e-6);
    }
  }
}
const analysis = expr => f.analysis(f.parse(expr),'en');
const find = (expr,name) => analysis(expr).find(([key])=>key.startsWith(name))?.[1];
assert.equal(find('x0^2-3*x0+2','Roots'),'1, 2');
assert.equal(find('x0^2-3*x0+2','Minimum'),'x0 ≈ 1.5, y ≈ -0.25');
assert.equal(find('x0^3-3*x0','Inflection'),'x0 ≈ 0');
assert.equal(find('x0*x1','Solved'),'x0 = (y/x1)   (x1 ≠ 0)');
assert.equal(find('x10+x11','Solved'),'x10 = (y-x11)');
assert.equal(find('x0^2','Solved'),undefined);
assert.equal(find('0*x0','Solved'),undefined);
assert.equal(find('log(x0)','Real domain'),'x0 > 0');
assert.equal(find('abs(x0)','Additional'),'x0 ≠ 0');
for (const expr of ['20+60*exp(-x0/30)','3*log(x0)-1','1/(2*x0-1)','sqrt(x0)','tanh(x0)']) {
  const y = evaluate(expr,[1.25]);
  const inverse = find(expr,'Solved').split(' = ')[1].replaceAll('y','x0');
  near(evaluate(inverse,[y]),1.25);
}
for (const expr of ['20+60*exp(-x0/30)','3*log(x0)-1','1/(2*x0-1)','sqrt(x0)','sin(x0)-cos(3*x0)',
  'x0^3-3*x0+1','tan(x0)','x0^(-1.5)']) {
  const primitive = find(expr,'Antiderivative').replace(/ \+ C$/,'');
  near(f.evaluate(f.derivative(f.parse(primitive)),[1.25]),evaluate(expr,[1.25]));
}
console.log('Formula language, 18 formats, domain checks, derivatives, primitives, inverses and polynomial diagnostics passed.');

if (process.argv.includes('--jvm')) {
  const examples = require('./examples.json');
  const reference = require('./target/jvm-reference.json');
  let score = 0;
  for (const [name,report] of Object.entries(reference)) {
    const rows = examples[name].trim().split('\n').map(line=>[Number(line.split(';')[0])]);
    for (const line of report.trim().split('\n').slice(1)) {
      const [,source,,, ...expected] = line.split('\t');
      const tree = f.fromJSON(f.format(f.parse(source),'json'));
      assert.equal(rows.length,expected.length);
      rows.forEach((row,i)=>{near(f.evaluate(tree,row),Number(expected[i])); score++;});
    }
  }
  assert.ok(score > 0);
  console.log(score+' Java predictions reproduced after JSON round trip.');
}

if (process.argv.includes('--runtimes')) {
  // Only the fixed examples above are compiled. Pass no input files or shell commands.
  const {execFileSync} = require('node:child_process');
  const folder = fs.mkdtempSync(path.join(require('node:os').tmpdir(),'lab-code-'));
  const run = (binary,args) => execFileSync(binary,args,{cwd:folder,timeout:30000,encoding:'utf8'}).trim();
  const write = (file,body) => fs.writeFileSync(path.join(folder,file),body);
  const generate = (id,line) => expressions.map(expr=>line(f.format(f.parse(expr),id))).join('\n');
  const check = output => {
    const numbers = output.split(/\s+/).map(Number);
    assert.equal(numbers.length,expressions.length);
    numbers.forEach((v,i)=>near(v,evaluate(expressions[i],[0.75,1.25])));
  };
  try {
    write('formula-test.js','const x0=0.75,x1=1.25;\n'+generate('js',s=>'console.log('+s+');'));
    check(run(process.execPath,['formula-test.js']));
    write('Check.java','class Check {public static void main(String[] args) {double x0=0.75,x1=1.25;\n'+
      generate('java',s=>'System.out.println('+s+');')+'}}');
    check(run('java',['Check.java']));
    write('check.c','#include <stdio.h>\n#include <math.h>\nint main(void){double x0=0.75,x1=1.25;\n'+
      generate('c',s=>'printf("%.17g\\n",'+s+');')+'return 0;}');
    run('cc',['-std=c11','check.c','-lm','-o','check']);
    check(run(path.join(folder,'check'),[]));
    for (const id of ['python','numpy','sympy']) {
      write('check.py','import math, numpy as np, sympy as sp\nx0,x1=0.75,1.25\n'+
        generate(id,s=>'print(float('+s+'))'));
      check(run('python3',['-I','check.py']));
    }
    write('check.tex','\\documentclass{article}\n\\begin{document}\n'+
      generate('latex',s=>'\\['+s+'\\]')+'\n\\end{document}');
    run('pdflatex',['-no-shell-escape','-halt-on-error','-interaction=nonstopmode','check.tex']);
    write('check.xml','<models>'+generate('mathml',s=>s)+'</models>');
    run('python3',['-I','-c',"import xml.etree.ElementTree as ET; ET.parse('check.xml')"]);
    console.log('JS, Java, C, Python, NumPy and SymPy results matched. LaTeX compiled and MathML parsed.');
  } finally { fs.rmSync(folder,{recursive:true,force:true}); }
}
