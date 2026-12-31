// One-input calibration. Only training data enter the fitted coefficients,
// table knots, physical range and direction estimate. Never pass final rows.
const LabCalibration = (() => {
  'use strict';
  const ids = Object.freeze(['affine','quadratic','weightedAffine','weightedQuadratic',
    'linear','log','adaptive','adaptiveLog','isotonic','blend']);
  const number = x => Number.isFinite(x) && Math.abs(x) <= 1e100;
  const limit = (o,y) => o.absolute + o.relative*Math.abs(y);

  function settings(options) {
    const {absolute=0,relative=0,monotone='auto',positive=false,minY=null,maxY=null,
      cpuMillis=1500,allowed=ids} = options;
    if (![absolute,relative].every(x=>number(x)&&x>=0) ||
        !['none','auto','up','down'].includes(monotone) || typeof positive!=='boolean' ||
        minY!==null && !number(minY) || maxY!==null && !number(maxY) ||
        !Array.isArray(allowed) || !allowed.every(id=>ids.includes(id)) ||
        !Number.isInteger(cpuMillis) || cpuMillis<1 || cpuMillis>2000)
      throw new RangeError('Invalid calibration settings');
    const lower = Math.max(positive?0:-Infinity,minY??-Infinity), upper = maxY??Infinity;
    if(lower>upper) throw new RangeError('Inconsistent output limits');
    return {absolute,relative,monotone,lower,upper,cpuMillis,allowed};
  }

  function checkRows(rows) {
    if(!Array.isArray(rows) || rows.length>1024 ||
        !rows.every(r=>Array.isArray(r)&&r.length===2&&number(r[0])&&number(r[1])))
      throw new RangeError('Expected up to 1024 finite pairs');
  }

  function between(x,a,b,u,v,log) {
    const t=(x-a)/(b-a);
    const value=log && u>0 && v>0 ? Math.exp(Math.log(u)+t*(Math.log(v)-Math.log(u))) : u+t*(v-u);
    // exp(log(y)) can differ from y even on a constant interval.
    return Math.max(Math.min(u,v),Math.min(Math.max(u,v),value));
  }

  // The validity flag describes the selected constraints. Evaluating rejected
  // models inside their range remains possible for independent comparisons.
  function evaluate(m,x) {
    if(!Number.isFinite(x) || !(m.min<=x && x<=m.max)) return NaN;
    if(m.kind==='poly') {
      const z=(x-m.center)/m.scale;
      let y=m.coeff.at(-1);
      for(let j=m.coeff.length-2;j>=0;j--) y=y*z+m.coeff[j];
      return y;
    }
    const {xs,ys}=m;
    let lo=0,hi=xs.length-1;
    while(hi-lo>1) {
      const j=(lo+hi)>>1;
      if(x<xs[j]) hi=j;
      else lo=j;
    }
    if(x===xs[lo]) return ys[lo];
    if(x===xs[hi]) return ys[hi];
    return between(x,xs[lo],xs[hi],ys[lo],ys[hi],m.kind==='log');
  }

  function score(model,rows,o) {
    return predictionScore(rows.map(([x,y])=>[evaluate(model,x),y]),o);
  }

  function predictionScore(rows,o) {
    if(!rows.length) return null;
    const scaled=o.absolute>0||o.relative>0;
    let n=0,total=0,max=0,norm=0,violations=0,zeroMisses=0,worst=0,relativeNorm=0;
    for(const [prediction,y] of rows) {
      const e=Math.abs(prediction-y);
      if(!Number.isFinite(e)) continue;
      n++;
      total+=e;
      max=Math.max(max,e);
      norm=Math.hypot(norm,e);
      if(scaled) {
        const band=limit(o,y);
        if(e>band) violations++;
        if(!band && e>0) zeroMisses++;
        const ratio=band?e/band:0;
        worst=Math.max(worst,ratio);
        relativeNorm=Math.hypot(relativeNorm,ratio);
      }
    }
    const ratios=scaled && n>0 && !zeroMisses && Number.isFinite(relativeNorm);
    return {n,missing:rows.length-n,rmse:n?norm/Math.sqrt(n):null,
      mae:n?total/n:null,max:n?max:null,violations:scaled?violations:null,zeroMisses,
      worst:ratios?worst:null,normalized:ratios?relativeNorm/Math.sqrt(n):null};
  }

  function metrics(model,rows,options={}) {
    checkRows(rows);
    return score(model,rows,settings(options));
  }

  // Compensated sum for the centred moments used by the least-squares fit.
  function sum(values) {
    let s=0,c=0;
    for(const v of values) {
      const d=v-c, r=s+d;
      c=(r-s)-d;
      s=r;
    }
    return s;
  }

  // Orthogonal basis 1, u, u² - E[u²] - k u with u = z - E[z].
  // Translate y before computing moments to preserve small sensor signals.
  function polynomials(rows,min,max,o,weighted) {
    const center=min+(max-min)/2,scale=Math.max(max-center,center-min);
    const z=rows.map(([x])=>(x-center)/scale);
    const bands=rows.map(([,y])=>weighted?limit(o,y):1);
    const smallest=Math.min(...bands.filter(b=>b>0));
    if(!Number.isFinite(smallest)) return [];
    // A pure relative band may vanish. Cap the weight in the fit only.
    const floor=bands.includes(0)?Math.max(Number.MIN_VALUE,smallest/1000):smallest;
    const weights=bands.map(b=>(floor/(b||floor))**2);
    const mass=sum(weights);
    const average=f=>sum(weights.map((w,i)=>w*f(i)))/mass;
    const mz=average(i=>z[i]),u=z.map(v=>v-mz);
    const ref=rows[weights.indexOf(Math.max(...weights))][1];
    const my=average(i=>rows[i][1]-ref);
    const dy=rows.map(([,y])=>(y-ref)-my);
    const m2=average(i=>u[i]**2);
    if(!(m2>0)) return [];
    const slope=average(i=>u[i]*dy[i])/m2;
    const result=[];
    function add(id,coeff) {
      if(coeff.every(Number.isFinite))
        result.push({id,kind:'poly',min,max,center,scale,coeff,complexity:coeff.length});
    }
    add(weighted?'weightedAffine':'affine',[ref+(my-slope*mz),slope]);
    const k=average(i=>u[i]**3)/m2;
    const q=u.map(v=>v*v-m2-k*v);
    const qq=average(i=>q[i]**2);
    if(qq>1e-26*m2 && new Set(z).size>=3) {
      const c=average(i=>q[i]*(dy[i]-slope*u[i]))/qq;
      const b=slope-(2*mz+k)*c;
      add(weighted?'weightedQuadratic':'quadratic',[ref+(my-b*mz-c*(m2+mz*mz)),b,c]);
    }
    return result;
  }

  function table(id,kind,xs,ys) {
    return {id,kind,xs,ys,min:xs[0],max:xs.at(-1),complexity:2*xs.length+(kind==='log'?1:0)};
  }

  // Weighted pool-adjacent-violators projection. Preserve duplicate counts
  // even though each input has a single response in the exported table.
  function isotonic(ys,counts,sign,o) {
    const blocks=[];
    for(let i=0;i<ys.length;i++) {
      let value=ys[i],weight=counts[i];
      while(blocks.length && sign*(blocks.at(-1).value-value)>0) {
        const left=blocks.pop();
        weight+=left.weight;
        value+=(left.value-value)*(left.weight/weight);
      }
      blocks.push({value,weight,end:i+1});
    }
    const projected=[];
    for(const {value,end} of blocks)
      while(projected.length<end) projected.push(Math.max(o.lower,Math.min(o.upper,value)));
    return projected;
  }

  // Split each interval at its largest out-of-band residual. The retained
  // endpoints are shared, so the resulting sections meet at identical knots.
  function adaptive(xs,ys,log,o,expired) {
    const kept=new Set([0,xs.length-1]), pending=[[0,xs.length-1]];
    while(pending.length) {
      if(expired()) return null;
      const [a,b]=pending.pop();
      let pivot=-1,worst=0;
      for(let j=a+1;j<b;j++) {
        const y=between(xs[j],xs[a],xs[b],ys[a],ys[b],log);
        const excess=Math.abs(y-ys[j])-limit(o,ys[j]);
        if(excess>worst) {worst=excess;pivot=j}
      }
      if(pivot>=0) {
        kept.add(pivot);
        pending.push([a,pivot],[pivot,b]);
      }
    }
    const indices=Array.from(kept).sort((a,b)=>a-b);
    return table(log?'adaptiveLog':'adaptive',log?'log':'linear',
      indices.map(i=>xs[i]),indices.map(i=>ys[i]));
  }

  // On each table interval the endpoints suffice. For a quadratic also
  // inspect its vertex and both extreme derivatives, without a sampling grid.
  function rejection(m,monotone,o) {
    if(!o.allowed.includes(m.id)) return 'disabled';
    let values=m.ys, changes;
    if(m.kind==='poly') {
      const [,b,c=0]=m.coeff;
      const left=(m.min-m.center)/m.scale,right=(m.max-m.center)/m.scale;
      values=[evaluate(m,m.min),evaluate(m,m.max)];
      if(c) {
        const vertex=-b/(2*c);
        if(vertex>left && vertex<right) values.push((c*vertex+b)*vertex+m.coeff[0]);
      }
      changes=[b+2*c*left,b+2*c*right];
    } else changes=values.slice(1).map((v,i)=>v-values[i]);
    if(!values.every(Number.isFinite)||!changes.every(Number.isFinite)) return 'numeric';
    if(values.some(y=>y<o.lower || y>o.upper)) return 'bounds';
    if(monotone==='up' && changes.some(d=>d<0) || monotone==='down' && changes.some(d=>d>0))
      return 'monotone';
    return null;
  }

  function suggestions(ordered,points,span,o) {
    if(!ordered.length) return [];
    const candidates=[],range=points.at(-1)-points[0];
    for(let i=1;i<points.length;i++) {
      const a=points[i-1],b=points[i],gap=b-a,x=a+gap/2;
      if(!(a<x && x<b)) continue;
      const estimates=ordered.map(m=>evaluate(m,x));
      const spread=Math.max(...estimates)-Math.min(...estimates);
      const scale=limit(o,estimates[0]) || span;
      const conflict=spread?spread/(spread+scale):0;
      candidates.push({x,spread,gap,score:Math.sqrt(gap/range)*(1+conflict)});
    }
    return candidates.sort((a,b)=>b.score-a.score || a.x-b.x).slice(0,3);
  }

  // Sample an equal mix of local interpolation and a global quadratic.
  // This is a regular linear table for both the browser and the device.
  function blend(xs,ys,curve) {
    const grid=[],values=[];
    for(let i=1;i<xs.length;i++) {
      for(let j=0;j<4;j++) {
        const x=xs[i-1]+(xs[i]-xs[i-1])*j/4;
        if(x>=xs[i] || grid.length && x<=grid.at(-1)) continue;
        grid.push(x);
        const local=between(x,xs[i-1],xs[i],ys[i-1],ys[i],false);
        values.push((local+evaluate(curve,x))/2);
      }
    }
    grid.push(xs.at(-1));
    values.push((ys.at(-1)+evaluate(curve,xs.at(-1)))/2);
    return table('blend','linear',grid,values);
  }

  // Hold out whole input levels. Never refit on selection rows. Discard
  // incomplete comparisons rather than rewarding a smaller sample.
  function crossValidate(fit,selection,xs,valid,options,o,finish) {
    const tests=new Map(valid.map(m=>[m.id,selection.map(([x,y])=>[evaluate(m,x),y])]));
    for(const level of xs.slice(1,-1)) {
      if(performance.now()>=finish) return null;
      const inner=build(fit.filter(([x])=>x!==level),[],options,finish,false);
      if(inner.timedOut) return null;
      for(const [id,pairs] of tests) {
        const candidate=inner.models.find(m=>m.id===id && m.valid);
        const predicted=candidate?evaluate(candidate,level):NaN;
        for(const [x,y] of fit) if(x===level) pairs.push([predicted,y]);
      }
    }
    return new Map(valid.map(m=>[m,predictionScore(tests.get(m.id),o)]));
  }

  function train(fit,selection=[],options={}) {
    if(options.stable!==undefined && typeof options.stable!=='boolean')
      throw new RangeError('Expected boolean stable option');
    const finish=performance.now()+settings(options).cpuMillis;
    return build(fit,selection,options,finish,true);
  }

  function build(fit,selection,options,finish,outer) {
    const o=settings(options);
    const expired=()=>performance.now()>=finish;
    checkRows(fit);
    checkRows(selection);
    const groups=new Map();
    for(const [x,y] of fit) {
      if(!groups.has(x)) groups.set(x,[]);
      groups.get(x).push(y);
    }
    if(groups.size<2) throw new RangeError('Expected at least two distinct calibration inputs');
    const xs=Array.from(groups.keys()).sort((a,b)=>a-b);
    const counts=xs.map(x=>groups.get(x).length);
    const ys=xs.map(x=>{
      const g=groups.get(x);
      return g[0]+sum(g.map(v=>v-g[0]))/g.length;
    });
    const min=xs[0],max=xs.at(-1),span=Math.max(...ys)-Math.min(...ys);
    const monotone=o.monotone!=='auto'?o.monotone:
      ys.every((v,i)=>!i||v>=ys[i-1])?'up':ys.every((v,i)=>!i||v<=ys[i-1])?'down':'none';
    const warnings=[];
    if(groups.size<fit.length) warnings.push('repetitions');
    if(selection.some(([x])=>groups.has(x))) warnings.push('shared-inputs');
    if(selection.some(([x])=>x<min||x>max)) warnings.push('outside-selection');
    const useValidation=selection.some(([x])=>x>=min&&x<=max);
    if(!useValidation) warnings.push('no-validation');

    const models=[];
    function offer(m) {
      if(!m) return;
      m.reason=rejection(m,monotone,o);
      m.fit=score(m,fit,o);
      m.selection=score(m,selection,o);
      if(m.fit.missing) m.reason='numeric';
      m.valid=m.reason===null;
      models.push(m);
    }
    const stable=options.stable && (!outer || useValidation && !warnings.includes('shared-inputs')
      && xs.length>=6 && xs.length<=64);
    const curves=polynomials(fit,min,max,o,false);
    curves.forEach(offer);
    if(stable && curves[1] && !expired())
      offer(blend(xs,ys,curves[1]));
    offer(table('linear','linear',xs,ys));
    offer(table('log','log',xs,ys));
    if(!expired() && o.relative>0) polynomials(fit,min,max,o,true).forEach(offer);
    if(!expired()) offer(adaptive(xs,ys,false,o,expired));
    if(!expired()) offer(adaptive(xs,ys,true,o,expired));
    if(!expired()) {
      let projected=isotonic(ys,counts,monotone==='down'?-1:1,o);
      if(monotone==='none') {
        const down=isotonic(ys,counts,-1,o);
        const loss=values=>Math.hypot(...values.map((y,i)=>(y-ys[i])*Math.sqrt(counts[i])));
        if(loss(down)<loss(projected)) projected=down;
      }
      offer(table('isotonic','linear',xs,projected));
    }

    // Inner passes only need the candidate curves, never another selection.
    if(!outer) return {models,timedOut:expired()};
    const key=useValidation?'selection':'fit';
    const valid=models.filter(m=>m.valid);
    const cross=stable && valid.length
      ? crossValidate(fit,selection,xs,valid,options,o,finish) : null;
    const evidence=m=>cross?cross.get(m):m[key];
    const compare=(a,b)=>{
      const x=evidence(a),y=evidence(b);
      return x.missing-y.missing || x.zeroMisses-y.zeroMisses ||
        (x.violations??0)-(y.violations??0) ||
        (x.normalized??x.rmse)-(y.normalized??y.rmse) || x.max-y.max;
    };
    valid.sort(compare);
    // Compare each tied candidate with the same minimum, avoiding a
    // non-transitive comparator. Prefer a shorter model only at a numeric tie.
    if(valid.length) {
      const best=evidence(valid[0]);
      const maxBand=Math.max(...ys.map(y=>limit(o,y)));
      const band=best.normalized===null?1e-12*span:
        1e-12*Math.min(1,span/(maxBand||1));
      const tied=valid.filter(m=>{
        const s=evidence(m);
        return s.missing===best.missing && s.zeroMisses===best.zeroMisses &&
          s.violations===best.violations &&
          (s.normalized??s.rmse)<=(best.normalized??best.rmse)+band;
      });
      tied.sort((a,b)=>a.complexity-b.complexity || compare(a,b));
      valid.splice(0,tied.length,...tied);
    }
    if(cross) for(const m of valid) m.validation=cross.get(m);
    const selected=models.indexOf(valid[0]);
    const measured=new Set(xs);
    for(const [x] of selection) if(x>min&&x<max) measured.add(x);
    const next=suggestions(valid,Array.from(measured).sort((a,b)=>a-b),span,o);
    const timedOut=expired();
    if(timedOut) warnings.push('timeout');
    return {models,selected,next,monotone,warnings,timedOut,crossValidated:!!cross};
  }
  return Object.freeze({ids,train,evaluate,metrics});
})();
if(typeof module!=='undefined'&&module.exports) module.exports=LabCalibration;
