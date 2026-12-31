// Run from the checkout after the offline Maven build. No network or third-party packages.
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const {createHash} = require('node:crypto');
const {performance} = require('node:perf_hooks');
globalThis.LabFormula = require('../formula.js');
const {rank} = require('../models.js');
const {search} = require('../discovery.js');
const budget = 1500;

function temperature(held=false) {
  const csv = fs.readFileSync(path.join(__dirname,held?'../target/held.csv':'data/curves.csv'),'utf8').replace(/\r\n/g,'\n');
  assert.equal(createHash('sha256').update(csv).digest('hex'),
    held?'18f0a0fb207579df42bca5f2b722dd6422474fd5cc1c5abc034a5d30b3b09d86':'6157e1f5df6d03d6e32e223b4669b8a3fed156cbc2e6619e40d981cf8b02fc25');
  const sets = new Map();
  for (const line of csv.trim().split('\n').slice(1)) {
    const [sensor,level,x,y,n] = line.split(',');
    assert.equal(+n,400);
    if (!sets.has(sensor)) sets.set(sensor,[]);
    const rows = sets.get(sensor);
    assert([+x,+y,+level].every(Number.isFinite) && (!rows.length || rows.at(-1).x < +x));
    rows.push({level:+level,x:+x,y:+y});
  }
  assert.equal(sets.size,held?105:30);
  for (const rows of sets.values()) assert.equal(rows.length,21);
  return sets;
}

// Allocate entire plateaus. The test target is never supplied to a method.
// The quick Java fitter expects a selection row at every fifth position.
function* folds(held=false) {
  for (const [sensor,rows] of temperature(held)) {
    for (let i=1;i<rows.length-1;i++) {
      const fit=[], selection=[];
      rows.filter((_,k)=>k!==i).forEach(({x,y},j)=>{
        ([3,7,11,15].includes(j)?selection:fit).push([x,y]);
      });
      const {x,y,level}=rows[i];
      assert.equal(new Set([...fit,...selection,[x,y]].map(r=>r[0])).size,21);
      assert(fit[0][0]<x && x<fit.at(-1)[0] && fit.length===16 && selection.length===4);
      yield {sensor,level,fit,selection,x,y};
    }
  }
}

function quickRuntime() {
  // Use only the checkout's generated TeaVM module. No filenames or code from measurement data.
  const source = fs.readFileSync(path.join(__dirname,'../target/BrowserFit.js'),'utf8');
  const context = {console,performance,setTimeout,clearTimeout};
  vm.runInNewContext(source,context,{filename:'BrowserFit.js'});
  return context.compareMeasurements;
}
function quick(compare,models) {
  return (fit,selection,x)=>{
    const rows=[];
    for (let i=0;i<fit.length;i++) {
      rows.push(fit[i]);
      if ((i+1)%4===0 && (i+1)/4<=selection.length) rows.push(selection[(i-3)/4]);
    }
    rows.push([x,0]); // placeholder is masked as a test row in BrowserFit
    const text=compare(Float64Array.from(rows.flat()),1,models,-1,1);
    const [mask,...lines]=text.trim().split('\n');
    assert.equal(mask,'00001'.repeat(selection.length)+'0'.repeat(fit.length-4*selection.length)+'2');
    const entries=lines.map(line=>{
      const [id,expr,,, ...pred]=line.split('\t');
      return {id:+id,expr,pred:pred.map(Number)};
    });
    const m=rank(rows,mask,entries,true)[0];
    return {value:m?.pred.at(-1),id:m?.id};
  };
}

function discovery(fit,selection,x) {
  const entries=search(fit.map(r=>[r[0]]),fit.map(r=>r[1]),{cpuMillis:budget});
  const mask='0'.repeat(fit.length)+'1'.repeat(selection.length);
  const m=rank([...fit,...selection],mask,entries)[0];
  return {value:m && LabFormula.evaluate(m.tree,[x]),id:m?.nameEn};
}
function interpolate(log) {
  return (fit,selection,x)=>{
    const before=fit.filter(r=>r[0]<x).at(-1), after=fit.find(r=>r[0]>x);
    const [a,u]=before,[b,v]=after,t=(x-a)/(b-a);
    const value=log && u>0 && v>0 ? Math.exp(Math.log(u)+t*(Math.log(v)-Math.log(u))) : u+t*(v-u);
    return {value};
  };
}
function baselines() {
  const compare=quickRuntime();
  return {raw:(_f,_s,x)=>({value:x}),line:quick(compare,1),quadratic:quick(compare,2),
    quick:quick(compare,511),discovery,linearTable:interpolate(false),logTable:interpolate(true)};
}

function measure(fn,fit,selection,x) {
  const start=process.threadCpuUsage();
  const result=fn(fit,selection,x);
  const cpu=process.threadCpuUsage(start);
  const cpuUs=cpu.user+cpu.system;
  const status=cpuUs>budget*1000 || result.timeout?'timeout':Number.isFinite(result.value)?'ok':'missing';
  return {value:result.value,id:result.id??'',model:result.model,cpuUs,status};
}
function run(methods) {
  const warm=Array.from({length:16},(_,i)=>[i,1+i+i*i/100]);
  const check=[1.5,4.5,8.5,11.5].map(x=>[x,1+x+x*x/100]);
  const names=Object.keys(methods);
  for (const fn of Object.values(methods)) for (let i=0;i<3;i++) measure(fn,warm,check,5.5);
  const outcomes=[];
  let k=0;
  for (const {sensor,level,fit,selection,x,y} of folds()) {
    const shift=k++%names.length;
    for (const name of names.slice(shift).concat(names.slice(0,shift))) {
      const result=measure(methods[name],fit,selection,x);
      outcomes.push({sensor,level,x,y,name,...result});
    }
  }
  assert.equal(k,570);
  return outcomes;
}
if (require.main===module) {
  const rows=run(baselines());
  console.log('sensor,level,method,prediction,cpuUs,status');
  for (const r of rows) console.log([r.sensor,r.level,r.name,r.value,r.cpuUs,r.status].join(','));
}
module.exports={temperature,folds,baselines,budget,run};
