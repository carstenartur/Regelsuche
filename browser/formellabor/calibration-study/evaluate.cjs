// Compare frozen predictors on identical outer folds. See README for the protocol.
'use strict';
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {baselines, budget, run, folds}=require('./baselines.cjs');
const C=require('../calibration.js');
const F=require('../firmware.js');
const threshold=0.05;
const settings={cpuMillis:budget,absolute:threshold,relative:0,monotone:'none'};
function calibrate(fit,selection,x) {
  const job=C.train(fit,selection,settings);
  const model=job.models[job.selected];
  return {value:model && C.evaluate(model,x),id:model?.id,model,timeout:job.timedOut};
}
function write(file,rows) {
  const fields=Object.keys(rows[0]);
  const lines=rows.map(row=>fields.map(k=>{
    const v=row[k];
    if (v==null) return '';
    assert(typeof v==='number'?Number.isFinite(v):!/[\r\n,"]/.test(v));
    return v;
  }).join(','));
  fs.writeFileSync(file,fields.join(',')+'\n'+lines.join('\n')+'\n');
}
function jvm(rows,file) {
  const [head,...lines]=fs.readFileSync(file,'utf8').trim().split(/\r?\n/);
  assert.equal(head,'sensor,level,prediction,cpuUs,status');
  assert.equal(lines.length,570);
  for (const [k,{sensor,level,x,y}] of Array.from(folds()).entries()) {
    const [name,stage,prediction,time,status]=lines[k].split(',');
    assert.equal(name,sensor);
    assert.equal(stage,String(level));
    assert(time!=='' && Number.isInteger(+time) && +time>=0);
    const value=prediction===''?null:+prediction;
    assert.equal(status,+time>budget*1000?'timeout':Number.isFinite(value)?'ok':'missing');
    rows.push({sensor,level,x,y,name:'jvm',status,value,cpuUs:+time});
  }
}
function aggregate(rows,sensor,method) {
  const good=rows.filter(v=>v.status==='ok');
  const errors=good.map(v=>Math.abs(v.value-v.y));
  const us=rows.map(v=>v.cpuUs).sort((a,b)=>a-b);
  const n=good.length;
  return {sensor,method,n,failures:rows.length-n,
    rmse:n?Math.hypot(...errors)/Math.sqrt(n):null,
    mae:n?errors.reduce((a,b)=>a+b)/n:null,max:n?Math.max(...errors):null,
    over005:errors.filter(e=>e>threshold).length,
    medianCpuUs:(us[Math.floor((us.length-1)/2)]+us[Math.floor(us.length/2)])/2,maxCpuUs:us.at(-1)};
}

function main() {
  const [, , javaFile, out]=process.argv;
  if (!out) throw Error('node evaluate.cjs ../target/jvm.csv ../target/results');
  fs.mkdirSync(out,{recursive:true});
  const methods={...baselines(),calibration:calibrate};
  const rows=run(methods);
  jvm(rows,javaFile);
  const names=[...Object.keys(methods),'jvm'];
  const metrics=[];
  const grouped=Map.groupBy(rows,r=>r.sensor);
  for(const [sensor,entries] of [...grouped,['all',rows]]) {
    for(const name of names) {
      const current=entries.filter(r=>r.name===name);
      assert.equal(current.length,sensor==='all'?570:19);
      metrics.push(aggregate(current,sensor,name));
    }
  }
  write(path.join(out,'metrics.csv'),metrics);
  const lookup=new Map(rows.map(r=>[r.sensor+'_'+r.level+'_'+r.name,r]));
  assert.equal(lookup.size,rows.length);
  const predictions=[],failures=[];
  for(const {sensor,level,x,y} of folds()) {
    const record={sensor,level,x,y};
    for(const name of names) {
      const r=lookup.get(sensor+'_'+level+'_'+name);
      if(r.status!=='ok') failures.push({sensor,level,name,status:r.status});
      record[name]=r.status==='ok'?r.value:null;
      if(name==='calibration') record.chosen=r.id;
    }
    // Reuse the frozen winner for deployment checks outside the prediction timer.
    if(record.calibration!==null) {
      const {model}=lookup.get(sensor+'_'+level+'_calibration');
      assert.equal(model.id,record.chosen);

      for(const mode of ['float','fixed']) {
        const value=F.evaluate(model,x,{...settings,target:'stm32',mode});
        assert(Number.isFinite(value));
        record[mode]=value;
      }
    }
    predictions.push(record);
  }
  write(path.join(out,'predictions.csv'),predictions);
  console.table(metrics.filter(r=>r.sensor==='all'));
  fs.writeFileSync(path.join(out,'failures.json'),JSON.stringify(failures,null,2)+'\n');
  if(failures.length) process.exitCode=1;
}
main();
