// Run with Node 24, --single-threaded, pinned to one CPU. See README.
'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const {createHash}=require('node:crypto');
const {baselines,folds,budget}=require('./baselines.cjs');
const C=require('../calibration.js');
const sources=[
  ['nist','037aa61c7ac13a4e52122dee86a8760c20bbbdbbae5a98f7fbe01ff9171cfe53',{absolute:1e-4,monotone:'up'}],
  ['pirani','16643abfec09426a2006555f8aaa6f21df5076cc1de1760140d501d8fac82498',{relative:.1,positive:true,monotone:'up'}],
  ['pontius','4d0726a995ab875ebdf95575ceb754ef28c4235b04ffa597207f7d665d4b91a8',{monotone:'up'}],
  ['chwirut2','5029dccde01af3d8755df649aaaaf8bfd7fb207ae9e1023cbe04fcf3979909a6',{monotone:'down'}]
];
const inverse=process.argv.includes('--inverse');
function* temperatureTrials() {
  for(const fold of folds()) yield {...fold,options:{absolute:.05,monotone:'none'}};
  for(const fold of folds(true)) yield {...fold,options:{absolute:.05,monotone:'none'}};
}
function* trials() {
  if(!inverse) yield* temperatureTrials();
  for(const [name,digest,settings] of sources) {
    if(inverse && name==='pirani') continue;
    const sensor=inverse?name+'-inverse':name;
    const options=inverse?{monotone:settings.monotone}:settings;
    const raw=JSON.parse(fs.readFileSync(__dirname+'/../target/'+name+'.json','utf8'));
    assert.equal(createHash('sha256').update(JSON.stringify(raw)).digest('hex'),digest);
    const rows=Array.from(Map.groupBy(raw,r=>r[0]),([x,group])=>
      [x,group.reduce((sum,r)=>sum+r[1],0)/group.length])
      .map(([x,y])=>inverse?[y,x]:[x,y]).sort((a,b)=>a[0]-b[0]);
    for(const [level,[x,y]] of rows.entries()) {
      if(!level||level===rows.length-1) continue;
      const fit=[],selection=[],dev=rows.filter(r=>r[0]!==x);
      // Spread the same number of selection levels as the Java quick fitter.
      const k=Math.floor(dev.length/5);
      const positions=new Set(Array.from({length:k},(_,i)=>Math.floor((i+1)*dev.length/(k+1))));
      dev.forEach((r,i)=>(positions.has(i)?selection:fit).push(r));
      assert(fit[0][0]<x && x<fit.at(-1)[0] && selection.length===k);
      yield {sensor,level,x,y,fit,selection,options};
    }
  }
}
function calibration(stable) {
  return (fit,selection,x,options)=>{
    const job=C.train(fit,selection,{...options,stable,cpuMillis:budget});
    const m=job.models[job.selected];
    return {value:m && C.evaluate(m,x),id:m?.id,timeout:job.timedOut,cv:job.crossValidated};
  };
}
assert.match(fs.readFileSync('/proc/self/status','utf8').match(/^Cpus_allowed_list:\s*(\S+)/m)?.[1]||'',/^\d+$/);
const methods={quick:baselines().quick,previous:calibration(false),stable:calibration(true)};
const names=Object.keys(methods);
const warm=Array.from({length:16},(_,i)=>[i,1+i+i*i/100]);
const check=[1.5,4.5,8.5,11.5].map(x=>[x,1+x+x*x/100]);
for(const fn of Object.values(methods)) for(let i=0;i<3;i++) fn(warm,check,5.5,{});
const records=[];
let index=0;
for(const {sensor,level,x,y,fit,selection,options} of trials()) {
  const offset=index++%names.length;
  for(const name of names.slice(offset).concat(names.slice(0,offset))) {
    const start=process.threadCpuUsage();
    const result=methods[name](fit,selection,x,options);
    const cpu=process.threadCpuUsage(start);
    const us=cpu.user+cpu.system;
    const status=result.timeout||us>budget*1000?'timeout':Number.isFinite(result.value)?'ok':'missing';
    if(status!=='ok'||name==='stable'&&!result.cv) process.exitCode=1;
    records.push({sensor,level,x,y,name,value:result.value,id:result.id,us,status});
  }
}
assert.equal(index,inverse?47:2633);
console.log(Object.keys(records[0]).join(','));
for(const row of records) console.log(Object.values(row).join(','));
for(const [sensor,rows] of Map.groupBy(records,r=>r.sensor.startsWith('g')?(+r.sensor.split('ID')[1]<6?'DS30':'DS105'):r.sensor)) {
  for(const name of names) {
    const group=rows.filter(r=>r.name===name && r.status==='ok');
    const errors=group.map(r=>Math.abs(r.value-r.y));
    console.error(sensor,name,group.length,Math.hypot(...errors)/Math.sqrt(group.length),
      Math.max(...errors),Math.max(...group.map(r=>r.us)));
  }
}
