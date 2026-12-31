/*
 * Bounded, training-only discovery for the offline Formellabor worker.
 * Expressions are data in the shared formula grammar, never executable code.
 * The JVM search remains a separate engine with its own profile and budget.
 */
const LabDiscovery = (() => {
  'use strict';
  const unary = {
    SIN:Math.sin, COS:Math.cos, TAN:Math.tan, TANH:Math.tanh, ATAN:Math.atan,
    SIGN:Math.sign, EXP:Math.exp, LOG:Math.log, ABS:Math.abs, SQRT:Math.sqrt
  };
  const binary = {
    ADD:['+', (a,b)=>a+b], SUBTRACT:['-', (a,b)=>a-b], MULTIPLY:['*', (a,b)=>a*b],
    DIVIDE:['/', (a,b)=>a/b], POWER:['^', Math.pow]
  };
  const constants = {PI:['pi',Math.PI], E:['e',Math.E], SQRT_TWO:['sqrt2',Math.SQRT2]};
  const allOps = [...Object.keys(unary), ...Object.keys(binary)];
  const now = () => performance.now();
  function dot(a,b) {
    let v=0;
    for(let i=0;i<a.length;i++) v+=a[i]*b[i];
    return v;
  }
  function average(a) {
    let sum=0;
    for(let i=0;i<a.length;i++) sum+=a[i];
    return sum/a.length;
  }
  function maxAbs(a) {
    let m=0;
    for(let i=0;i<a.length;i++) m=Math.max(m,Math.abs(a[i]));
    return m;
  }
  const literal = x => x<0 ? '('+x+')' : String(x);
  function term(coefficient,expr) {
    return coefficient===1 ? expr : '('+literal(coefficient)+'*'+expr+')';
  }
  function search(inputs,targets,options={}) {
    const start=now(),n=inputs.length,d=inputs[0]?.length;
    if(n<3||n>1024||targets.length!==n||!d||d>16||!targets.every(Number.isFinite)
       ||!inputs.every(r=>r.length===d&&r.every(Number.isFinite))) {
      throw new RangeError('Expected 3–1024 finite training rows with 1–16 inputs.');
    }
    const millis=options.cpuMillis??1500;
    if(!Number.isInteger(millis)||millis<1||millis>2000) throw new RangeError('Expected 1–2000 ms.');
    const allowed=new Set(options.allowedOperators??allOps);
    const preferred=new Set(options.preferredOperators??[]);
    const named=new Set(options.allowedConstants??Object.keys(constants));
    const ops=allOps.filter(k=>allowed.has(k)).sort((a,b)=>Number(preferred.has(b))-Number(preferred.has(a)));
    const functions=ops.filter(op=>op in unary);
    const operators=ops.filter(op=>op in binary);
    const mult=allowed.has('MULTIPLY'),add=allowed.has('ADD');
    const scale=maxAbs(targets)||1;
    const y=Float64Array.from(targets,t=>t/scale),mean=add?average(y):0;
    const x=Array.from({length:d},(_,j)=>({expr:'x'+j, v:Float64Array.from(inputs,r=>r[j])}));
    const stop=Symbol('budget');
    let remaining=32000000;
    function spend(units=1) {
      remaining-=units*n;
      if(remaining<0||now()-start>=millis) throw stop;
    }

    // Modified Gram-Schmidt with a reorthogonalisation pass. The response and
    // columns are scaled separately. Reject a singular model instead of assigning
    // arbitrary coefficients to unidentifiable parameters.
    function fit(columns) {
      const m=columns.length;
      spend(m*m);
      if(!m||m+(add?1:0)>=n||m>1&&!(mult&&add)) return null;
      const q=[],r=[],offsets=[],scales=[],weights=[];
      for(let j=0;j<m;j++) {
        const c=columns[j].v,s=maxAbs(c);
        if(!s||!Number.isFinite(s)) return null;
        const v=c.slice();
        for(let i=0;i<n;i++) v[i]/=s;
        const a=add?average(v):0;
        for(let i=0;i<n;i++) v[i]-=a;
        const row=new Float64Array(m);
        for(let pass=0;pass<2;pass++) {
          for(let k=0;k<j;k++) {
            const h=dot(v,q[k]);
            row[k]+=h;
            for(let i=0;i<n;i++) v[i]-=h*q[k][i];
          }
        }
        const length=Math.sqrt(dot(v,v));
        if(length<=1e-12*Math.sqrt(n)) return null;
        for(let i=0;i<n;i++) v[i]/=length;
        row[j]=length;
        let coefficient=0;
        for(let i=0;i<n;i++) coefficient+=v[i]*(y[i]-mean);
        q.push(v); r.push(row); offsets.push(a); scales.push(s); weights.push(coefficient);
      }
      let intercept=mean;
      for(let j=m-1;j>=0;j--) {
        let w=weights[j];
        for(let k=j+1;k<m;k++) w-=r[k][j]*weights[k];
        weights[j]=mult?w/r[j][j]:scales[j]/scale;
        intercept-=offsets[j]*weights[j];
      }
      const coefficients=weights.map((w,j)=>mult?w*(scale/scales[j]):1);
      const bias=intercept*scale;
      if(!Number.isFinite(bias)||!coefficients.every(Number.isFinite)) return null;
      return score(columns,bias,coefficients);
    }

    function score(columns,bias,coefficients) {
      let loss=0;
      for(let i=0;i<n;i++) {
        let p=bias;
        for(let j=0;j<columns.length;j++) p+=coefficients[j]*columns[j].v[i];
        loss+=(p/scale-y[i])**2;
      }
      if(!Number.isFinite(loss)) return null;
      return {bias,coefficients,loss:loss/n,columns};
    }

    function expression(model) {
      let expr=model.bias===0?'':literal(model.bias);
      model.columns.forEach((column,j)=>{
        const b=model.coefficients[j];
        if(!b) return;
        const t=term(b,column.expr);
        expr=expr?'('+expr+'+'+t+')':t;
      });
      return expr||'0';
    }
    const candidates=new Map(),features=[];
    function keep(model,name,nameEn,expr) {
      if(!model) return;
      expr=expr??expression(model);
      if(!candidates.has(expr)) candidates.set(expr,{name,nameEn,expr,loss:model.loss});
    }
    // Keep the original result. Offer a second, shorter coefficient variant only
    // if its own training RMSE differs by at most 1e-12 of the response scale.
    function readable(model) {
      if(!model) return;
      for(const precision of [3,6,9,12]) {
        const round=v=>Number(v.toPrecision(precision));
        const b=Math.abs(model.bias)<1e-13*scale?0:round(model.bias);
        const weights=model.coefficients.map((v,j)=>Math.abs(v)*maxAbs(model.columns[j].v)<1e-13*scale?0:round(v));
        const variant=score(model.columns,b,weights);
        if(variant&&Math.sqrt(variant.loss)<=Math.sqrt(model.loss)+1e-12) {
          keep(variant,'Kurze Koeffizienten','Short coefficients');
          return;
        }
      }
    }
    function offer(column,name='Baustein',nameEn='Basis term',pool=true) {
      const model=fit([column]);
      if(model) {
        keep(model,name,nameEn);
        if(pool) features.push({column,loss:model.loss});
      }
      // Preserve unfitted simple laws when the fitted coefficients contain
      // rounding noise or no scaling is allowed by the caller.
      if(!model||expression(model)!==column.expr) {
        let error=0;
        for(let i=0;i<n;i++) error+=(column.v[i]/scale-y[i])**2;
        if(Number.isFinite(error)) keep({loss:error/n},'Grundform','Basic form',column.expr);
      }
      if(model&&pool) readable(model);
    }
    function combine(a,b,op) {
      const [symbol,f]=binary[op];
      const v=new Float64Array(n);
      for(let i=0;i<n;i++) v[i]=f(a.v[i],b.v[i]);
      return {expr:'('+a.expr+symbol+b.expr+')',v};
    }
    function apply(a,op) {
      return {expr:op.toLowerCase()+'('+a.expr+')',v:a.v.map(unary[op])};
    }

    // Variable projection. Select a basin on a bounded grid, then refine only
    // the nonlinear parameter. The linear parameters are refitted at every point.
    function refine(grid,trial) {
      let best=null,at=-1;
      function attempt(p) {
        const candidate=trial(p);
        if(candidate&&(!best||candidate.loss<best.loss)) best=candidate;
        return candidate?.loss??Infinity;
      }
      for(let i=0;i<grid.length;i++) {
        const previous=best;
        attempt(grid[i]);
        if(best!==previous) at=i;
      }
      if(!best) return null;
      let l=grid[Math.max(0,at-1)],r=grid[Math.min(at+1,grid.length-1)];
      const fraction=(Math.sqrt(5)-1)/2;
      let a=r-fraction*(r-l),b=l+fraction*(r-l);
      let fa=attempt(a),fb=attempt(b);
      for(let i=0;i<64&&a<b;i++) {
        if(fa<=fb) {
          r=b; b=a; fb=fa; a=r-fraction*(r-l); fa=attempt(a);
        } else {
          l=a; a=b; fa=fb; b=l+fraction*(r-l); fb=attempt(b);
        }
      }
      return best;
    }
    function nonlinear(column,op) {
      const {v,expr}=column;
      const low=Math.min(...v),high=Math.max(...v),span=high-low;
      if(!(span>0&&Number.isFinite(span))) return;
      const steps=Array.from({length:41},(_,j)=>(j-20)/2);
      if(op==='EXP'&&mult) {
        const grid=[-64,-32,-16,...steps,16,32,64];
        const best=refine(grid,p=>{
          const k=p/span;
          const result=fit([{expr:'exp('+term(k,expr)+')',v:v.map(z=>Math.exp(k*z))}]);
          if(result) result.rate=k;
          return result;
        });
        keep(best,'Exponentiell','Exponential');
        readable(best);
        if(best&&allowed.has('DIVIDE')) {
          const tau=Number((1/best.rate).toPrecision(6));
          if(Number.isFinite(tau)&&tau!==0) {
            const variant=fit([{expr:'exp(('+expr+'/'+literal(tau)+'))',v:v.map(z=>Math.exp(z/tau))}]);
            if(variant&&Math.sqrt(variant.loss)<=Math.sqrt(best.loss)+1e-12) {
              readable(variant);
              keep(variant,'Zeitkonstante','Time constant');
            }
          }
        }
      }
      if(op==='POWER'&&low>=0) {
        const best=refine(steps,p=>{
          if(p===0||low===0&&p<0) return null;
          return fit([{expr:'('+expr+'^'+literal(p)+')',v:v.map(z=>Math.pow(z,p))}]);
        });
        keep(best,'Potenzgesetz','Power law');
        readable(best);
      }
      if(op==='DIVIDE'&&add&&low>=0) {
        const best=refine(steps,p=>{
          const k=span*Math.exp(p);
          return fit([{expr:'('+expr+'/('+k+'+'+expr+'))',v:v.map(z=>z/(k+z))}]);
        });
        keep(best,'Sättigung','Saturation');
        readable(best);
      }
      if(op==='SIN'||op==='COS') {
        if(!add||!mult||n<5||op!==functions.find(f=>f==='SIN'||f==='COS')) return;
        const grid=Array.from({length:Math.min(256,2*n)},(_,j)=>(j+1)/4);
        const best=refine(grid,cycles=>{
          const k=2*Math.PI*cycles/span;
          if(!Number.isFinite(k)) return null;
          const sine={expr:'sin('+term(k,expr)+')',v:v.map(z=>Math.sin(k*z))};
          const cosine={expr:'cos('+term(k,expr)+')',v:v.map(z=>Math.cos(k*z))};
          const result=fit([sine,cosine]);
          if(!result) return null;
          const [s,c]=result.coefficients;
          // Even when only one trigonometric operator is allowed, its phase
          // can span the two fitted directions. Score the actual emitted form.
          const phase=op==='SIN'?Math.atan2(c,s):Math.atan2(-s,c);
          const angle={expr:'('+term(k,expr)+'+'+literal(phase)+')',v:v.map(z=>k*z+phase)};
          return fit([apply(angle,op)]);
        });
        keep(best,'Schwingung','Oscillation');
        readable(best);
      }
    }

    function initial() {
      for(const column of x) offer(column,'Linear','Linear');
      if(mult&&add&&d>1) {
        const model=fit(x);
        keep(model,'Mehrfach linear','Multiple linear');
        readable(model);
      }
      for(const column of x) {
        if(mult) {
          const powers=[column];
          for(let j=2;j<=5;j++) {
            const power=combine(powers.at(-1),column,'MULTIPLY');
            offer(power,'Monom','Monomial');
            powers.push(power);
            if(add) {
              const model=fit(powers);
              keep(model,'Polynom '+j+'. Grades','Polynomial of degree '+j);
              readable(model);
            }
          }
        }
        for(const op of functions) {
          offer(apply(column,op));
          if(mult&&(op==='SIN'||op==='COS')) {
            for(const [key,[symbol,c]] of Object.entries(constants)) {
              if(named.has(key)) offer(apply({expr:'('+symbol+'*'+column.expr+')',v:column.v.map(z=>c*z)},op));
            }
          }
        }
      }
      for(const op of operators) {
        for(let j=0;j<d;j++) for(let k=0;k<d;k++) {
          if(j===k||k<j&&(op==='MULTIPLY'||op==='ADD')) continue;
          offer(combine(x[j],x[k],op),'Verknüpfung','Interaction');
        }
      }
    }

    // Extend the best one-term features, including pairwise interactions, with
    // another permitted unary operator or binary operation on an input.
    function compose() {
      const beam=features.slice().sort((a,b)=>a.loss-b.loss).slice(0,12);
      for(const {column} of beam) {
        for(const op of functions) offer(apply(column,op),'Verkettung','Composition',false);
        for(const op of operators) {
          for(const input of x) offer(combine(column,input,op),'Verkettung','Composition',false);
        }
      }
      for(const input of x) {
        if(mult&&add) {
          const square=combine(input,input,'MULTIPLY');
          const shifted={expr:'(1+'+square.expr+')',v:square.v.map(z=>1+z)};
          for(const op of functions) offer(apply(shifted,op),'Verkettung','Composition',false);
        }
        for(const op of functions) {
          const a=apply(input,op);
          for(const outer of functions) offer(apply(a,outer),'Verkettung','Composition',false);
          if(mult) for(const b of x) offer(combine(a,b,'MULTIPLY'),'Wechselwirkung','Interaction',false);
        }
      }
    }

    function forwardSelection() {
      if(!add||!mult) return;
      const sorted=features.slice().sort((a,b)=>a.loss-b.loss);
      if(!sorted.length) return;
      const pool=[...new Set([...x,...sorted.slice(0,64).map(f=>f.column)])];
      const basis=[sorted[0].column];
      let loss=sorted[0].loss;
      if(loss<=1e-26) return;
      // Start from the best pair, not invariably from the best single term.
      // A correlated proxy can otherwise prevent a two-term law being found.
      let pair=null;
      const seeds=[...new Set([...x,sorted[0].column,...pool.slice(0,40)])];
      for(let j=0;j<seeds.length;j++) for(let k=0;k<j;k++) {
        const candidate=fit([seeds[k],seeds[j]]);
        if(candidate&&candidate.loss<(pair?.loss??loss)) pair=candidate;
      }
      if(pair) {
        basis.splice(0,1,...pair.columns);
        loss=pair.loss;
        keep(pair,'Termsumme','Sum of terms');
        readable(pair);
      }
      while(basis.length<6&&loss>1e-26) {
        let next=null;
        for(const feature of pool) {
          if(basis.includes(feature)) continue;
          const candidate=fit([...basis,feature]);
          if(candidate&&candidate.loss<(next?.loss??loss)) next=candidate;
        }
        if(!next||next.loss>loss*(1-1e-8)) break;
        loss=next.loss;
        basis.push(next.columns.at(-1));
        keep(next,'Termsumme','Sum of terms');
        readable(next);
      }
    }

    try {
      initial();
      for(const op of ops) for(const column of x) nonlinear(column,op);
      forwardSelection();
      compose();
    } catch(e) {
      if(e!==stop) throw e;
    }
    // A compact list for independent selection. Reserve slots for the best
    // representatives of different families before filling by training loss.
    const ranked=[...candidates.values()].sort((a,b)=>a.loss-b.loss||a.expr.length-b.expr.length);
    const unique=new Map();
    for(const entry of ranked) if(!unique.has(entry.name)) unique.set(entry.name,entry);
    const selected=[...new Set([...unique.values(),...ranked])].slice(0,32);
    return selected.sort((a,b)=>a.loss-b.loss).map(({name,nameEn,expr,loss})=>({name,nameEn,expr,fitRMSE:scale*Math.sqrt(loss)}));
  }
  return {search};
})();
if(typeof module!=='undefined'&&module.exports) module.exports=LabDiscovery;
