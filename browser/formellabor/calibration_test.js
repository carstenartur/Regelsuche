'use strict';
// Run with node calibration_test.js in the Formellabor directory.
const assert=require('node:assert/strict');
const {train,evaluate,metrics}=require('./calibration.js');
const found=(r,id)=>r.models.find(m=>m.id===id);
const winner=r=>r.models[r.selected];
const near=(x,y,tol=1e-12)=>assert.ok(Number.isFinite(x) && Math.abs(x-y)<=tol,x+' vs '+y);

const simple=train([[3,8],[0,2],[2,6]],[[1,4]]);
assert.equal(winner(simple).id,'affine');
assert.equal(simple.monotone,'up');
assert.deepEqual(simple.warnings,[]);
assert.equal(simple.timedOut,false);
for(const model of simple.models) {
  for(const x of [-1,3.01,NaN,Infinity,'0',null]) assert.ok(Number.isNaN(evaluate(model,x)));
  for(const x of [0,.5,1.5,2,3])
    assert.equal(evaluate(JSON.parse(JSON.stringify(model)),x),evaluate(model,x));
}
assert.deepEqual(simple.next.map(v=>v.x).sort(),[.5,1.5,2.5]);
assert.ok(simple.next.every((p,i)=>p.score>0 && (!i||simple.next[i-1].score>=p.score)));
assert.ok(simple.next.some(p=>p.spread>0));

// A short curve is usable without pretending it has passed independent validation.
const short=train([[0,1],[1,3]]);
assert.equal(winner(short).selection,null);
assert.deepEqual(short.warnings,['no-validation']);
assert.equal(found(short,'quadratic'),undefined);
const missing=train([[0,1],[1,3]],[[2,5]]);
assert.deepEqual(missing.warnings,['outside-selection','no-validation']);
assert.equal(winner(missing).selection.missing,1);
assert.equal(winner(missing).selection.rmse,null);
const mixed=train([[0,2],[2,6],[3,8]],[[1,4],[4,20]]);
assert.equal(winner(mixed).selection.n,1);
assert.equal(winner(mixed).selection.missing,1);
assert.ok(!mixed.next.some(p=>p.x===1||p.x>=3));

// Ranking must not leak into training. A different selection response may
// change the winner but leaves every coefficient and every knot unchanged.
const fit=[[0,1],[1,2],[2,4],[3,8],[4,16]];
const a=train(fit,[[.5,1.5],[1.5,3],[2.5,6],[3.5,12]]);
const b=train(fit,[[.5,2**.5],[1.5,2**1.5],[2.5,2**2.5],[3.5,2**3.5]]);
assert.equal(winner(a).kind,'linear');
assert.equal(winner(b).kind,'log');
const parameters=r=>r.models.map(({selection,...m})=>m);
assert.deepEqual(parameters(a),parameters(b));
assert.ok(winner(b).selection.rmse<1e-12);
const split=train([[0,0],[1,.0001],[2,.001],[4,.1],[6,10],[8,1000]],
  [[3,.01],[5,1],[7,100]],{absolute:.01,relative:.01});
assert.equal(winner(split).kind,'log');
assert.equal(winner(split).selection.violations,0);
near(evaluate(found(split,'log'),.5),.00005);
const plateau=train([[0,1e15],[1,1e15]],[],{allowed:['log'],minY:1e15,maxY:1e15});
near(evaluate(winner(plateau),.5),1e15);
const segment=train([[0,0],[1,1],[2,2],[3,5],[4,8],[5,11]],
  [[.5,.5],[3.5,6.5]],{absolute:.01});
assert.equal(winner(segment).id,'adaptive');
assert.deepEqual(winner(segment).xs,[0,2,5]);
near(evaluate(winner(segment),2),2);
assert.ok(winner(segment).fit.max<=.01);

// Relative tolerance is a fraction. At zero, a purely relative band is
// exactly zero. Do not divide by zero or silently drop a violation.
const flat=train([[0,0],[2,0]]);
const edge=metrics(winner(flat),[[0,0],[1,1],[2,2]],{absolute:.5,relative:.5});
assert.equal(edge.violations,1);
near(edge.worst,2/1.5);
const off=metrics(winner(short),[[0,0],[1,3]],{relative:.01});
assert.equal(off.zeroMisses,1);
assert.equal(off.violations,1);
assert.equal(off.worst,null);
assert.equal(off.normalized,null);
assert.equal(metrics(winner(flat),[]),null);
assert.equal(winner(flat).fit.violations,null);

// A quadratic with nondecreasing measured ordinates can have a negative
// interior minimum. A grid or knot-only check would miss this violation.
const bowed=[[0,0],[1,.1],[2,1]];
const mono=train(bowed,[],{monotone:'up'});
assert.equal(found(mono,'quadratic').reason,'monotone');
const nonnegative=train(bowed,[],{monotone:'none',positive:true});
const parabola=found(nonnegative,'quadratic');
assert.equal(parabola.reason,'bounds');
assert.ok(evaluate(parabola,.375)<0);
assert.ok(winner(nonnegative).valid);
const empty=train(bowed,[],{allowed:['quadratic'],positive:true});
assert.equal(empty.selected,-1);
assert.deepEqual(empty.next,[]);
assert.equal(found(empty,'affine').reason,'disabled');
const down=train([[1,4],[2,2],[3,1]],[[1.5,3]]);
assert.equal(down.monotone,'down');
const projected=train([[0,1],[1,4],[1,6],[2,2],[3,9]],[[1,5],[2.5,7]],
  {allowed:['isotonic'],minY:1.5,maxY:8,monotone:'up'});
assert.deepEqual(found(projected,'linear').ys,[1,5,2,9]);
assert.deepEqual(winner(projected).ys,[1.5,4,4,8]);
assert.deepEqual(projected.warnings,['repetitions','shared-inputs']);
for(let i=0;i<300;i++) {
  const x=i/100,y=evaluate(winner(projected),x);
  assert.ok(y>=1.5 && y<=8 && y<=evaluate(winner(projected),(i+1)/100));
}

// A tie threshold based on the output offset or a fixed absolute floor
// would make an affine model win these small, reproducible deviations.
for(const [offset,gain] of [[1e15,1],[0,1e-16],[0,1e-100]]) {
  const row=x=>[x+offset,offset+gain*((x-3)**2+1)];
  const data=Array.from({length:11},(_,i)=>row(i));
  const result=train(data,[row(3.5)],{absolute:.01,relative:.01});
  assert.equal(winner(result).id,'quadratic');
  assert.ok(winner(result).selection.rmse<=gain*1e-10);
  assert.ok(found(result,'weightedQuadratic').fit.rmse<=gain*1e-10);
}
const w=train([[0,1],[1,2],[2,3],[3,4],[4,40]],[[.5,1.5]],{relative:.05});
assert.ok(found(w,'weightedAffine').fit.normalized<found(w,'affine').fit.normalized);
assert.ok(found(w,'weightedQuadratic').fit.normalized<found(w,'quadratic').fit.normalized);

for(const opts of [{absolute:-1},{relative:NaN},{cpuMillis:0},{cpuMillis:2001},
  {minY:1,maxY:0},{positive:true,maxY:-2},{allowed:['missing']},{monotone:'strict'}])
  assert.throws(()=>train(fit,[],opts),RangeError);
for(const data of [[],[[1,2]],[[1,1],[1,3]],[[0,1],[2,Infinity]],[[0,1],[1,3,4]],
  [[1,'2'],[3,4]],Array(1025).fill([0,2])]) assert.throws(()=>train(data),RangeError);
const large=Array.from({length:1024},(_,i)=>[i,i%2]);
const full=train(large,[[.5,.5]],{absolute:.1,relative:.01});
assert.equal(found(full,'adaptive').xs.length,1024);
assert.ok(full.next.every(s=>Number.isFinite(s.score)));
// The two observations at x=3 must leave the fit together, including
// when their response differs from the interpolation of adjacent levels.
const repeated=[[0,0],[1,1],[2,2],[3,5],[3,5],[4,4],[5,5],[6,6]];
const stableOptions={stable:true,monotone:'none'};
const cv=train(repeated,[[.5,.5]],stableOptions);
assert.ok(cv.crossValidated);
const lineTable=found(cv,'linear');
assert.equal(lineTable.validation.n,7);
near(lineTable.validation.rmse,Math.sqrt(10/7));
assert.equal(lineTable.selection.rmse,0);
const blended=found(cv,'blend');
assert.equal(blended.xs.length,25);
near(evaluate(blended,3),(5+evaluate(found(cv,'quadratic'),3))/2);
const altered=train(repeated,[[.5,50]],stableOptions);
assert.deepEqual(found(altered,'blend').ys,blended.ys);
assert.equal(train(repeated,[],stableOptions).crossValidated,false);
assert.equal(train(repeated,[[2,2]],stableOptions).crossValidated,false);
assert.deepEqual(train(fit,[[.5,1.5]],stableOptions),train(fit,[[.5,1.5]],{monotone:'none'}));
assert.equal(train(large,[[.5,.5]],stableOptions).crossValidated,false);
assert.equal(train(repeated,[[.5,.5]],{...stableOptions,allowed:['linear']}).models
  .find(m=>m.id==='blend').reason,'disabled');
assert.equal(found(train(repeated,[[.5,.5]],{...stableOptions,maxY:4}),'blend').reason,'bounds');
assert.throws(()=>train(repeated,[],{stable:'yes'}),RangeError);
console.log('Calibration tests passed: fitting, selection, physical constraints, segmentation, tolerance, range, next measurements');
