'use strict';
// Run with node discovery_test.js. Validate the public expressions, not fitter internals.
const assert=require('node:assert/strict');
const {search}=require('./discovery.js');
const {parse,evaluate}=require('./formula.js');

function discover(rows,fn,options) {
  const values=rows.map(r=>fn(...r));
  const results=search(rows,values,options);
  assert.ok(results.length>0&&results.length<=32);
  assert.equal(new Set(results.map(r=>r.expr)).size,results.length);
  for(const candidate of results) {
    assert.ok(candidate.name&&candidate.nameEn);
    const tree=parse(candidate.expr);
    assert.ok(rows.every(r=>Number.isFinite(evaluate(tree,r))),candidate.expr);
  }
  return results;
}
function predicts(results,rows,fn,tolerance=1e-8) {
  const best=parse(results[0].expr);
  for(const row of rows) {
    const deviation=Math.abs(evaluate(best,row)-fn(...row));
    assert.ok(deviation<tolerance,results[0].expr+' at '+row+' error '+deviation);
  }
}

const times=Array.from({length:61},(_,t)=>[t]);
const training=times.slice(0,49).filter(([t])=>t%5!==4);
const cooling=t=>20+60*Math.exp(-t/30);
assert.equal(training.length,40);
const curve=discover(training,cooling);
assert.match(curve[0].expr,/exp/);
predicts(curve,times.concat([[120]]),cooling,1e-10);
const restricted=discover(training,cooling,{allowedOperators:['ADD','EXP','MULTIPLY']});
assert.ok(restricted.every(c=>!c.expr.includes('/')));
predicts(restricted,times,cooling);
for(const fn of [
  t=>3+7*Math.sin(.63*t+.69), t=>12-4*Math.cos(.32*t+.15),
  t=>4+2*t**1.45, t=>2+7*t/(2+t), t=>3*t*t-2*t+1,
  t=>Math.log(1+t*t)
]) predicts(discover(training,fn),times,fn);

const many=Array.from({length:50},(_,i)=>[i*.1,Math.cos(i*.4),Math.sin(i*.27)]);
for(const fn of [
  (x,y,z)=>5+3*x*y+8*z, (x,y,z)=>x+z-2*y, (x,y)=>x*Math.sin(y),
  (x,y)=>Math.sin(x+y)
]) predicts(discover(many,fn),many,fn);
const repeats=training.concat(training);
predicts(discover(repeats,cooling),times,cooling);

const quotient=discover(many,(x,y)=>x/y,{allowedOperators:['DIVIDE'],preferredOperators:['ADD']});
assert.equal(quotient[0].expr,'(x0/x1)');
assert.ok(quotient.every(c=>/^[x0-2()/]+$/.test(c.expr)));
assert.deepEqual(discover(training,cooling,{allowedOperators:[]}).map(c=>c.expr),['x0']);
const sin=t=>Math.sin(Math.PI*t);
const angles=many.map(([x])=>[x]);
assert.equal(discover(angles,sin)[0].expr,'sin((pi*x0))');
assert.ok(discover(angles,sin,{allowedConstants:[]}).every(c=>!/\b(pi|e|sqrt2)\b/.test(c.expr)));
const wave=t=>6*Math.cos(.6*t+.7)+2;
const cosine=discover(training,wave,{allowedOperators:['COS','ADD','MULTIPLY']});
assert.ok(cosine.every(c=>!c.expr.includes('sin')));
predicts(cosine,times,wave);

// Inspect the parsed trees, so a minus sign inside a scalar literal cannot
// accidentally stand in for the subtraction operator in these checks.
const arithmetic={'+':'ADD','-':'SUBTRACT','*':'MULTIPLY','/':'DIVIDE','^':'POWER'};
const dictionary=[...Object.values(arithmetic),'SIN','COS','TAN','TANH','ATAN','SIGN','EXP','LOG','ABS','SQRT'];
let state=12345678;
function random() {
  state=(Math.imul(state,1664525)+1013904223)>>>0;
  return state/4294967296;
}
function checkOps(node,allowed) {
  if(node.op==='num'||node.op==='var') return;
  assert.ok(allowed.has(arithmetic[node.op]??node.op.toUpperCase()),node.op);
  for(const arg of node.args) checkOps(arg,allowed);
}
for(let trial=0;trial<100;trial++) {
  const columns=1+Math.floor(random()*4);
  const rows=Array.from({length:3+Math.floor(random()*30)},()=>Array.from({length:columns},()=>random()*4-2));
  const allowedOperators=dictionary.filter(()=>random()<.5);
  const candidates=discover(rows,x=>Math.sin(x)+random()*.1,{allowedOperators});
  for(const c of candidates) checkOps(parse(c.expr),new Set(allowedOperators));
}

for(const inputs of [[[0]],[[1],[2,3],[4]],[[0],[Infinity],[3]],Array(3).fill(Array(17).fill(1))]) {
  assert.throws(()=>search(inputs,inputs.map(()=>1)),RangeError);
}
assert.throws(()=>search(times,times.map(()=>NaN)),RangeError);
assert.throws(()=>search(times,times.map(()=>1),{cpuMillis:2001}),RangeError);
assert.throws(()=>search(times,[0,1,2]),RangeError);

// Use a deterministic clock for the budget check, independent of runner speed.
const clock=globalThis.performance;
let calls=0;
try {
  globalThis.performance={now(){return ++calls}};
  const limited=search(training,training.map(([t])=>cooling(t)),{cpuMillis:3});
  assert.equal(calls,4);
  assert.ok(limited.length<curve.length);
} finally {
  globalThis.performance=clock;
}

const wide=Array.from({length:1024},(_,i)=>Array.from({length:16},(_,j)=>Math.sin(i*(j+1)*.025)));
const y=wide.map(row=>2*row[15]+1);
const started=performance.now();
const bounded=search(wide,y,{cpuMillis:25});
console.log('Wide search (1024 × 16, soft limit 25 ms):',Math.round(performance.now()-started),'ms,',bounded.length,'candidates');
assert.ok(bounded.length<=32);
console.log('Offline discovery tests passed');

// Selection tolerance must track signal variation, even at very small amplitudes or large offsets.
globalThis.LabFormula=require('./formula.js');
const ranker=require('./models.js');
for(const [factor,offset] of [[1e-12,0],[1,1e12]]){
  const series=Array.from({length:61},(_,i)=>[i/10,offset+factor*((i/10)**2+15)]);
  const mask=ranker.partition(series,12,false);
  const fitting=series.filter((r,i)=>mask[i]==='0');
  const results=search(fitting.map(r=>[r[0]]),fitting.map(r=>r[1]));
  const [selected]=ranker.rank(series,mask,results);
  assert.ok(selected.hold<0.01*factor,selected.expr);
}
