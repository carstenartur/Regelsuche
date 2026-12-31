// Supplementary cost measurement only. See README.md#firmwarekosten.
// Linux: taskset -c 3 node --single-threaded costs.cjs > ../target/costs.csv
'use strict';
const fs=require('node:fs');
const assert=require('node:assert/strict');
const {folds,budget}=require('./baselines.cjs');
const calibration=require('../calibration.js');
const firmware=require('../firmware.js');
const {benchmark}=require('../firmware_test.js');
const settings={cpuMillis:budget,absolute:.05,relative:0,monotone:'none'};
const modes=['float','fixed'];
const ids=['affine','quadratic','linear','log','adaptive'];

function measure() {
  const affinity=fs.readFileSync('/proc/self/status','utf8').match(/^Cpus_allowed_list:\s*(\S+)/m)?.[1];
  assert.match(affinity||'',/^\d+$/,'Use taskset to bind the process to one CPU');
  const rows=[];
  let index=0;
  const sensors=Map.groupBy(folds(),r=>r.sensor);
  assert.equal(sensors.size,30);
  for (const [sensor,entries] of sensors) {
    const {fit,selection,level}=entries[0];
    assert.equal(level,-30);
    const job=calibration.train(fit,selection,settings);
    assert.ok(!job.timedOut&&job.selected>=0);
    const chosen=job.models[job.selected].id;
    const cases=Array.from(new Set([...ids,chosen])).flatMap(id=>modes.map(mode=>({id,mode})));
    // Balance position in the sequence. Do not time the winning method twice.
    const start=index++%cases.length;
    const order=cases.slice(start).concat(cases.slice(0,start));
    for (const [position,{id,mode}] of order.entries()) {
      const model=job.models.find(m=>m.id===id);
      assert.ok(model?.valid);
      const analysis=firmware.analyze(model,[],{mode});
      assert.equal(analysis.probeFailures,0);
      const timing=benchmark(model,{mode});
      const {ns,codeBytes,rodataBytes,dataBytes,times,callsPerTrial}=timing;
      const row={sensor,level,id,mode,chosen:+(id===chosen),position:position+1,
        knots:analysis.knots,modelBytes:analysis.bytes,codeBytes,rodataBytes,dataBytes,
        objectBytes:codeBytes+rodataBytes+dataBytes,probes:analysis.probes,maxDrift:analysis.maxDrift,
        callsPerTrial,ns};
      times.forEach((value,i)=>row['ns'+(i+1)]=value);
      rows.push(row);
    }
  }
  return rows;
}

function median(arr) {
  const sorted=arr.toSorted((a,b)=>a-b);
  return (sorted[14]+sorted[15])/2;
}

function summarize(rows) {
  const result=[];
  for (const id of [...ids,'auto']) {
    for (const mode of modes) {
      const group=rows.filter(r=>r.mode===mode && (id==='auto'?r.chosen:r.id===id));
      assert.equal(group.length,30);
      assert.equal(new Set(group.map(r=>r.sensor)).size,30);
      const med=key=>median(group.map(r=>r[key]));
      result.push({id,mode,ns:med('ns'),modelBytes:med('modelBytes'),objectBytes:med('objectBytes'),
        maxDrift:Math.max(...group.map(r=>r.maxDrift))});
    }
  }
  return result;
}

if (require.main===module) {
  const rows=measure();
  const summary=summarize(rows);
  const fields=Object.keys(rows[0]);
  console.log(fields.join(','));
  for (const row of rows) {
    const data=fields.map(k=>row[k]);
    assert(data.every(v=>typeof v==='number'?Number.isFinite(v):/^[A-Za-z0-9._-]+$/.test(v)));
    console.log(data.join(','));
  }
  console.error(JSON.stringify(summary,null,2));
}
module.exports={summarize};
