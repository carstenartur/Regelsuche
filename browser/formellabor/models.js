// Partition before generating hypotheses. Development rows never include a final-test row.
const LabModels=(()=>{
  function partition(data,count,block){
    const end=data.length-count;
    if(end<10)throw Error('At least 10 development rows required.');
    const key=row=>JSON.stringify(row.slice(0,-1));
    const groups=new Map();
    for(let i=0;i<end;i++)if(!groups.has(key(data[i])))groups.set(key(data[i]),groups.size);
    if(groups.size<5)throw Error('Mindestens fünf verschiedene Eingaben nötig. / At least five distinct inputs required.');
    const cut=groups.size-Math.floor(groups.size/5);
    const mask=data.map((row,i)=>{
      if(i>=end)return '2';
      const group=groups.get(key(row));
      return (block?group>=cut:(group+1)%5===0)?'1':'0';
    }).join('');
    return mask;
  }

  function build(data,mask,entry){
    const tree=LabFormula.parse(entry.expr);
    if(LabFormula.inputs(tree)>=data[0].length)throw Error('Input outside table');
    const predictions=data.map(row=>LabFormula.evaluate(tree,row.slice(0,-1)));
    const pred=entry.pred??predictions;
    if(pred.length!==data.length)throw Error('Missing predictions');
    const losses=[[],[]];
    let portable=true;
    for(let i=0;i<data.length;i++){
      const group=Number(mask[i]);
      const value=pred[i], computed=predictions[i];
      if(group===2)continue;
      if(!Number.isFinite(value))return null;
      if(entry.pred&&(!Number.isFinite(computed)||Math.abs(value-computed)>1e-10*Math.max(Math.abs(computed),Math.abs(value))))portable=false;
      losses[group].push(data[i].at(-1)-value);
    }
    const [train,hold]=losses.map(errors=>Math.hypot(...errors)/Math.sqrt(errors.length));
    if(!Number.isFinite(train)||!Number.isFinite(hold))return null;
    // Check discovery against the independent column evaluator before emitting exports.
    if(entry.fitRMSE!==undefined){
      const scale=Math.max(...data.map((r,i)=>mask[i]==='0'?Math.abs(r.at(-1)):0))||1;
      if(!Number.isFinite(entry.fitRMSE)||Math.abs(entry.fitRMSE-train)>1e-10*scale)return null;
    }
    return {...entry,mask,tree,pred,portable,train,hold,size:LabFormula.size(tree)};
  }

  function rank(data,mask,entries,quick=false){
    if(mask.length!==data.length||!/^[012]+$/.test(mask)||!mask.includes('0')||!mask.includes('1'))
      throw Error('Invalid split');
    const models=[],distinct=new Set();
    for(const entry of entries){
      if(distinct.has(entry.expr))continue;
      distinct.add(entry.expr);
      try{
        const model=build(data,mask,entry);
        if(model)models.push(model);
      }catch(error){
        if(!(error instanceof RangeError))throw error;
      }
    }
    if(!models.length)return [];
    const dev=data.flatMap((r,i)=>mask[i]==='2'?[]:[r.at(-1)]);
    const lo=Math.min(...dev),hi=Math.max(...dev),scale=Math.max(Math.abs(lo),Math.abs(hi));
    // Keep the historical fixed-family contract. Free discovery also handles small signals and large offsets.
    const tolerance=quick?1e-10*Math.max(1,scale):Math.max(1e-10*(hi-lo),16*Number.EPSILON*scale);
    models.sort((a,b)=>a.hold-b.hold);
    const best=models[0].hold;
    const tied=models.filter(m=>m.hold<=best+tolerance);
    tied.sort((a,b)=>quick?a.id-b.id:a.size-b.size||a.expr.length-b.expr.length||a.hold-b.hold);
    for(const model of models){
      model.pareto=!models.some(other=>other.size<=model.size&&other.hold<=model.hold&&
        (other.size<model.size||other.hold<model.hold));
    }
    return tied.concat(models.slice(tied.length));
  }
  return {partition,rank};
})();

if(typeof module!=='undefined'&&module.exports)module.exports=LabModels;
