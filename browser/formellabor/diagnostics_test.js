'use strict';
// Run with node diagnostics_test.js. Uses the identical expression evaluator as the page.
const assert = require('node:assert/strict');
const D = require('./diagnostics.js');
const F = require('./formula.js');

function example(data,mask,expr,extra={}) {
  const tree = F.parse(expr);
  const selected = {name:expr,expr,tree,mask,pred:data.map(row => F.evaluate(tree,row.slice(0,-1)))};
  return {selected, models:[selected], data, names:['Time [s]','Distance [m]'],
          evaluate:F.evaluate,lang:'en',...extra};
}
function close(a,b) { assert.ok(Math.abs(a-b)<1e-10, a+' vs '+b); }

const zero = example([[0,1],[1,1],[2,1],[3,1]],'0001','1');
assert.equal(D.statistics(zero,'0').r2,null);
assert.equal(D.statistics(zero,'1').bias,0);
assert.deepEqual(D.statistics(zero,'2'),{n:0,missing:0});
assert.equal(D.repeats(zero).sd,null);
assert.match(D.report(zero)[0][1],/informed/);

const line = example([[0,0],[1,1],[3,3],[2,3],[3,3.5],[4,4],[5,4.5]],'0012222','x0',
  {tolerance:0.5,uncertainty:0.25});
const test = D.statistics(line,'2');
assert.equal(test.n,4);
assert.equal(test.within,3);
assert.equal(test.inside,1);
assert.equal(test.outside,1);
assert.equal(test.unclear,2);
assert.equal(test.bias,0.25);
assert.equal(test.max,1);
assert.equal(test.mae,0.5);
close(test.rmse,Math.sqrt(1.5/4));
close(test.r2,-.2);
assert.match(D.report(line)[0][1],/RMSE change from fit/);
assert.match(D.report(line)[0][1],/Test rows with known inputs 1/);
assert.match(D.report({...line,lang:'de'})[0][0],/Abschlusstest/);
const missing = example([[1,0],[0,0],[-1,0]],'022','1/x0');
assert.equal(D.statistics(missing,'2').missing,1);
assert.match(D.report(missing).flat().join(' '),/Undefined predictions 1/);
assert.equal(D.statistics({...line,tolerance:null},'2').within,undefined);
assert.equal(D.statistics({...line,tolerance:0},'2').within,1);

const rep = example([[1,2],[1,4],[2,3],[2,7],[3,8],[3,6],[1,250]],'0011012','x0');
const spread = D.repeats(rep);
assert.equal(spread.count,3);
assert.equal(spread.shared,1);
close(spread.sd,2);
assert.equal(D.repeats(example([[1,2,4],[1,3,7]],'00','x0')).count,0);
assert.equal(D.repeats(example([[1,1e15],[1,1e15]],'00','x0')).sd,0);

const trend = example(Array.from({length:12},(_,i) => [i,i+1]), '2'.repeat(12),'0');
assert.match(D.patterns(trend,D.statistics(trend,'2')).join(' '),/too low.*Trend/);
const wave = example(Array.from({length:32},(_,i) => [i,Math.sin(i*Math.PI/2)]),'1'.repeat(32),'0');
assert.match(D.patterns(wave,D.statistics(wave,'1')).join(' '),/recurrence after 4/);
assert.deepEqual(D.patterns(zero,D.statistics(zero,'0')),[]);

function dimensions(expr, ...names) {
  return D.unitCheck({names, selected:{tree:F.parse(expr)}});
}
assert.equal(dimensions('x0*x1','U [V]','I [A]','P [W]'),'compatible');
assert.equal(dimensions('x0/x1^2','s [m]','t [s]','a [m/s²]'),'compatible');
assert.equal(dimensions('sqrt(x0)','Area [m²]','Side [cm]'),'compatible');
assert.equal(dimensions('x0+x1','U [V]','I [mA]','P [W]'),'review');
assert.equal(dimensions('sin(x0)','t [s]','y [1]'),'review');
assert.equal(dimensions('exp(x0/x1)','t [s]','delay [s]','y [1]'),'compatible');
assert.equal(dimensions('x0','x','y [1]'),'unknown');
assert.equal(dimensions('x0','x [constructor]','y [1]'),'unknown');

// The synthetic cooling example has 12 consecutive underestimates after selection.
const cooling = example(Array.from({length:61},(_,i) => [i,20+60*Math.exp(-i/30)]),
  '00001'.repeat(9)+'0000'+'2'.repeat(12),
  '79.90598950630813-1.7276470232861972E-4*(x0*x0*x0)+0.028160889905111994*x0*x0-1.951015831895466*x0',
  {tolerance:0.5,uncertainty:0.05});
const final = D.statistics(cooling,'2');
assert.equal(final.within,6);
assert.equal(final.inside,5);
assert.equal(final.unclear,2);
assert.equal(final.outside,5);
close(final.rmse,0.6624367218368005);
assert.match(D.patterns(cooling,final).join(' '),/too low.*Trend/);
const exponential = example(cooling.data,cooling.selected.mask,'20+60*exp(-x0/30)').selected;
assert.ok(D.measurement(cooling,exponential,[[0,60]]).separated);

const other = example(line.data,line.selected.mask,'x0^2').selected;
assert.deepEqual(D.bounds(line),[[0,1]]);
const proposal = D.measurement(line,other,[[0,8]]);
assert.deepEqual(proposal.point,[8]);
assert.deepEqual(proposal.prediction,[8,64]);
assert.deepEqual(proposal.radii,[.25,6.25]);
assert.ok(proposal.separated && proposal.beyond);
assert.equal(D.measurement(line,other,[[8,0]]),null);
assert.equal(D.measurement(line,{...other,portable:false}),null);
assert.match(D.report({...line,frozen:other})[0][1],/exploratory/);
assert.equal(D.measurement(line,other,[[0,NaN]]),null);
assert.ok(!D.measurement(line,other).separated);
assert.ok(!D.measurement({...line,uncertainty:25},other,[[0,8]]).separated);
const many = example([[0,0,0,0],[1,1,1,1],[1,1,1,1]],'001','x0');
assert.deepEqual(D.measurement(many,example(many.data,'001','x2').selected,
  [[1,1],[2,2],[3,5]]).point,[1,2,5]);
const bad = example(line.data,line.selected.mask,'1/x0').selected;
assert.equal(D.measurement(line,bad,[[0,0]]),null);
const two = example([[0,0,0],[1,1,0],[1,1,0]],'001','x0-x1');
assert.deepEqual(D.measurement(two,example(two.data,'001','0').selected,
  [[0,2],[0,3]]).point,[0,3]);

// Independent OLS and Student-t reference (scipy.stats.linregress and t.ppf(.975,4)).
const ols = example([[0,1],[1,2],[2,3],[3,5],[4,4],[5,6],[1,123],[0,789]],
  '00000012','1.1428571428571428+0.942857142857143*x0');
const ci = D.lineIntervals(ols);
close(ci.interceptRadius,1.4004455403522813);
close(ci.slopeRadius,.4625519384882005);
close(ci.predict(2.5).center,3.5);
close(ci.predict(2.5).radius,2.090031946940887);
close(ci.predict(4).radius,2.2021877087981614);
assert.equal(ci.predict(NaN),null);
assert.equal(D.lineIntervals(example(ols.data,ols.selected.mask,'x0+1')),null);
assert.equal(D.lineIntervals(example(ols.data,ols.selected.mask,'x0*x0')),null);
assert.equal(D.lineIntervals(example([[1,1],[1,2],[1,3]],'000','2*x0')),null);
assert.equal(D.lineIntervals(example([[0,0],[1,1],[2,2]],'000','x0')),null);
assert.match(D.report(ols).flat().join(' '),/95% line/);

// Hidden targets and even hidden coordinates must not influence diagnostics or design.
const hidden = {...line,revealTest:false};
const report = D.report(hidden);
assert.doesNotMatch(report.flat().join(' '),/Assessment on final test/);
for (let i=3;i<line.data.length;i++) {
  for (const array of [line.data,line.selected.pred,other.pred]) {
    Object.defineProperty(array,i,{get() { throw Error('Read reserved row '+i); }});
  }
}
assert.deepEqual(D.report(hidden),report);
assert.deepEqual(D.measurement(hidden,other,[[0,8]]),proposal);
assert.deepEqual(D.bounds(hidden),[[0,1]]);
console.log('Formellabor diagnostics passed');
