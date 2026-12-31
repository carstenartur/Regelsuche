// Optional secondary checks. The external data are supplied locally, in source order.
'use strict';
const fs=require('node:fs');
const assert=require('node:assert/strict');
const {createHash}=require('node:crypto');
globalThis.LabFormula=require('../formula.js');
const {partition,rank}=require('../models.js');
const {search}=require('../discovery.js');
const C=require('../calibration.js');
const cpuMillis=1500;

function read(file,digest) {
  const rows=JSON.parse(fs.readFileSync(file,'utf8'));
  assert.equal(createHash('sha256').update(JSON.stringify(rows)).digest('hex'),digest,
    'Check the input pairs, decimal separators and original row order in '+file);
  return rows;
}

function discovery(fit,selection,x) {
  const entries=search(fit.map(r=>[r[0]]),fit.map(r=>r[1]),{cpuMillis});
  const mask='0'.repeat(fit.length)+'1'.repeat(selection.length);
  const model=rank(fit.concat(selection),mask,entries)[0];
  return {value:model && LabFormula.evaluate(model.tree,[x])};
}

function table(log) {
  return (fit,selection,x)=>{
    // One knot per distinct fit input, using all repetitions at that input.
    const knots=Array.from(Map.groupBy(fit,r=>r[0]),([a,group])=>
      [a,group.reduce((sum,r)=>sum+r[1],0)/group.length]);
    const [a,u]=knots.findLast(r=>r[0]<x);
    const [b,v]=knots.find(r=>r[0]>x);
    const t=(x-a)/(b-a);
    const value=log && u>0 && v>0 ? Math.exp(Math.log(u)+t*(Math.log(v)-Math.log(u))) : u+t*(v-u);
    return {value};
  };
}

function calibration(fit,selection,x,settings) {
  const job=C.train(fit,selection,{cpuMillis,...settings});
  const model=job.models[job.selected];
  return {value:model && C.evaluate(model,x),timeout:job.timedOut,id:model?.id};
}

function measure(fn,fit,selection,x,settings) {
  const start=process.threadCpuUsage();
  const result=fn(fit,selection,x,settings);
  const cpu=process.threadCpuUsage(start);
  const cpuUs=cpu.user+cpu.system;
  const status=cpuUs>cpuMillis*1000 || result.timeout?'timeout':Number.isFinite(result.value)?'ok':'missing';
  return {...result,cpuUs,status};
}

const methods={discovery,linearTable:table(false),logTable:table(true),calibration};
const names=Object.keys(methods);

function summarize(folds,name,settings) {
  const results=folds.map(f=>f.results[name]);
  const errors=[],relative=[];
  let overBand=0;
  for(const fold of folds) {
    if(!names.every(n=>fold.results[n].status==='ok')) continue;
    for(const [,y] of fold.test) {
      const error=Math.abs(fold.results[name].value-y);
      errors.push(error);
      if(error>settings.absolute+settings.relative*Math.abs(y)) overBand++;
      if(settings.relative) {
        assert(y>0);
        relative.push(100*error/y);
      }
    }
  }
  const n=errors.length;
  relative.sort((a,b)=>a-b);
  const m=relative.length;
  const stats={method:name,ok:results.filter(r=>r.status==='ok').length,
    timeout:results.filter(r=>r.status==='timeout').length,
    missing:results.filter(r=>r.status==='missing').length,
    maxCpuUs:Math.max(...results.map(r=>r.cpuUs)),n,
    rmse:n?Math.hypot(...errors)/Math.sqrt(n):null,max:n?Math.max(...errors):null,overBand};
  if(m) {
    stats.medianPct=(relative[Math.floor((m-1)/2)]+relative[Math.floor(m/2)])/2;
    stats.maxPct=relative.at(-1);
    stats.atLeast100Pct=relative.filter(z=>z>=100).length;
  }
  return stats;
}

function check(label,rows,repetitions,settings) {
  const levels=Array.from(new Set(rows.map(r=>r[0])));
  const held=repetitions===1?levels.slice(1,-1):levels;
  const outside=[],folds=[];
  for(const x of held) {
    const test=rows.filter(r=>r[0]===x);
    const all=rows.filter(r=>r[0]!==x).concat(test);
    const mask=partition(all,test.length,false);
    const fit=all.filter((_,i)=>mask[i]==='0'),selection=all.filter((_,i)=>mask[i]==='1');
    assert.deepEqual([fit.length,selection.length,test.length],repetitions===1?[18,4,1]:[24,6,3]);
    const xs=new Set(fit.map(r=>r[0]));
    assert(!xs.has(x) && selection.every(r=>r[0]!==x && !xs.has(r[0])));
    const inside=a=>fit[0][0]<a && a<fit.at(-1)[0];
    assert.equal(selection.filter(r=>inside(r[0])).length,repetitions===1?4:3);
    if(!inside(x)) {
      outside.push(levels.indexOf(x)+1);
      continue;
    }
    const results={};
    const offset=folds.length%names.length;
    for(const name of names.slice(offset).concat(names.slice(0,offset)))
      results[name]=measure(methods[name],fit,selection,x,settings);
    folds.push({test,results});
  }
  console.log(label,{testLevels:held.length,outsidePositions:outside,inRange:folds.length,
    commonLevels:folds.filter(f=>names.every(n=>f.results[n].status==='ok')).length});
  const stats=names.map(name=>summarize(folds,name,settings));
  console.table(stats);
  if(stats.some(s=>s.timeout||s.missing)) process.exitCode=1;
  const selected=folds.map(f=>f.results.calibration).filter(r=>r.status==='ok');
  console.log('Selected',Object.fromEntries(Array.from(Map.groupBy(selected,r=>r.id),([id,g])=>[id,g.length])));
}

if(process.argv.length!==4) throw Error('node check-examples.cjs ../target/nist.json ../target/pirani.json');
const nist=read(process.argv[2],'037aa61c7ac13a4e52122dee86a8760c20bbbdbbae5a98f7fbe01ff9171cfe53');
const pirani=read(process.argv[3],'16643abfec09426a2006555f8aaa6f21df5076cc1de1760140d501d8fac82498');
const warm=Array.from({length:16},(_,i)=>[i,1+i+i*i/100]);
const validation=[1.5,4.5,8.5,11.5].map(x=>[x,1+x+x*x/100]);
for(const fn of Object.values(methods)) for(let i=0;i<3;i++) measure(fn,warm,validation,5.5,{});
check('NIST',nist,3,{absolute:0.0001,relative:0,monotone:'up'});
check('Pirani',pirani,1,{absolute:0,relative:0.1,monotone:'up',positive:true});
