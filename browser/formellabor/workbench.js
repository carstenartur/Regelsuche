let lang='de',session=null;
// Session-only reminder, never persisted to browser storage. Project imports are unverified.
const seenTests=new Set();
function markTest(){
  const key=JSON.stringify(session.data.filter((_,i)=>session.mask[i]==='2'));
  session.reused=seenTests.has(key);
  if(seenTests.size>=16)seenTests.delete(seenTests.values().next().value);
  seenTests.add(key);
}
const tr=(de,en)=>lang==='en'?en:de;
const englishLabels=['Straight line','Quadratic','Cubic','Sine','Square root','Logarithm','Cosine',
  'Exponential','Tangent','Linear plane','Difference','Product','Quotient'];
const selectedName=m=>lang==='en'?m.nameEn||m.name:m.name;
function node(tag,text,cls){
  const n=document.createElement(tag);n.textContent=text;
  if(cls)n.className=cls;
  return n;
}
function context(){
  const limit=id=>{
    const v=$(id).valueAsNumber;
    return Number.isFinite(v)&&v>=0?v:null;
  };
  return {...session,lang,selected:current[1],tolerance:limit('tolerance'),uncertainty:limit('uncertainty'),
    evaluate:LabFormula.evaluate};
}
function summaryList(el,items){
  el.replaceChildren();
  for(const [k,v] of items)el.append(node('dt',k),node('dd',v));
}
function diagnostics(){
  if(!current)return;
  for(const id of ['tolerance','uncertainty']){
    if(!$(id).validity.valid){
      $('diagnostics').textContent=tr('Bitte eine nichtnegative Zahl eingeben.','Enter a nonnegative number.');
      return;
    }
  }
  LabDiagnostics.render($('diagnostics'),context());
}
function showCode(){
  const m=current[1],id=$('syntax').value;
  $('clipboard').textContent=$('expression').value='';
  $('copyCode').disabled=$('fileCode').disabled=true;
  try{
    $('expression').value=LabFormula.format(m.tree,id);
    $('syntaxHint').textContent=LabFormula.hint(id,lang);
    $('copyCode').disabled=$('fileCode').disabled=false;
  }catch{
    $('syntaxHint').textContent=tr('Ausdruck für dieses Format zu groß.','Expression too large for this format.');
  }
}
// Round the headline only. Downloads, diagnostics and the detailed expression
// retain full precision. Preserve grouping even for powers and right operands.
function displayFormula(tree, parent=0){
  const {op,args}=tree;
  if(op==='var')return tree.index===0?'x':tree.index===1?'z':'x'+tree.index;
  if(op==='num'){
    if(tree.constant)return {pi:'π',sqrt2:'√2',e:'e'}[tree.constant];
    const value=String(+tree.value.toPrecision(6)).replace('-', '−');
    return tree.value<0&&parent>=3?'('+value+')':value;
  }
  if(args.length===1)return op+'('+displayFormula(args[0])+')';
  const power=op==='^',level=power?3:op==='*'||op==='/'?2:1;
  const left=displayFormula(args[0],level+(power?1:0));
  const symbol={'+':' + ','-':' − ','*':' · ','/':' / ','^':'^'}[op];
  const right=displayFormula(args[1],level+1);
  const text=left+symbol+right;
  return level<parent?'('+text+')':text;
}
function showModel(m){
  if(active)active();
  $('compute').disabled=false;
  const {data,models,names,mask,revealTest}=session;
  current=[data,m];
  $('name').textContent=selectedName(m);
  $('rmse').textContent=showNum(m.hold);
  $('full').textContent=m.expr;
  $('formula').textContent='y ≈ '+displayFormula(m.tree);
  const fit=mask.split('0').length-1,hold=mask.split('1').length-1,test=mask.length-fit-hold;
  $('fitcount').textContent=tr('Anpassung','Fit')+' ('+fit+')';
  $('holdcount').textContent=tr('Auswahl','Selection')+' ('+hold+')';
  $('testcount').hidden=$('testscore').hidden=!(test&&revealTest);
  $('reveal').hidden=!test||revealTest;
  $('reveal').textContent=tr('Abschlusstest öffnen','Reveal final test')+' ('+test+')';
  $('testcount').textContent=tr('Abschlusstest','Final test')+' ('+test+')';
  $('testscore').textContent='';
  if(test&&revealTest){
    const errors=data.flatMap((r,i)=>mask[i]==='2'?[r.at(-1)-m.pred[i]]:[]);
    const err=Math.hypot(...errors)/Math.sqrt(test);
    $('testscore').textContent=tr('Abschlusstest · ','Final test · ')+test+tr(' Zeilen · ',' rows · ')+
      (Number.isFinite(err)?'RMSE '+showNum(err):tr('Undefinierte Vorhersage.','Undefined prediction.'))+
      (m!==session.frozen||session.reused?tr(' Erkundung nach Öffnung des Tests.',' Exploratory comparison after revealing the test.'):'');
  }
  $('interpret').textContent=tr('◆ markiert Modelle, die keine einfachere oder gleich große Formel bei gleicher oder besserer Genauigkeit übertrifft. Größe zählt Baumknoten.',
    '◆ marks the trade-off frontier between selection RMSE and expression tree size.');
  $('variables').textContent=names.map((n,i)=> (i===names.length-1?'y':i===0?'x₀ (x)':i===1?'x₁ (z)':'x'+i)+' = '+n).join(' · ');
  $('xlabel').textContent='x · '+names[0];
  $('secondquery').hidden=names.length<3;
  $('zlabel').textContent='z · '+(names[1]||'');
  $('queryMore').replaceChildren();
  for(let i=2;i<names.length-1;i++){
    const label=node('label','x'+i+' · '+names[i]),field=document.createElement('input');
    field.inputMode='decimal';field.oninput=()=>$('prediction').textContent='';
    label.append(field);$('queryMore').append(label);
  }
  $('prediction').textContent='';
  $('ranking').replaceChildren();
  for(const candidate of models){
    const row=$('ranking').insertRow(),b=node('button',selectedName(candidate),'textbtn');
    b.type='button';b.setAttribute('aria-pressed',String(m===candidate));
    if(candidate===m)row.className='best';
    b.onclick=()=>{showModel(candidate);$('name').scrollIntoView({block:'nearest'})};
    const cell=row.insertCell();
    cell.append(b,node('small',candidate.expr));
    for(const value of [showNum(candidate.train),showNum(candidate.hold),(candidate.pareto?'◆ ':'')+candidate.size])
      row.insertCell().textContent=value;
  }
  $('compareWith').replaceChildren(new Option(tr('Keine zweite Kurve','No second curve'),''));
  models.forEach((v,i)=>{if(v!==m)$('compareWith').add(new Option((i+1)+' · '+selectedName(v),i))});
  $('compareWith').value='';
  $('expressionPanel').hidden=$('algebra').hidden=!m.portable;
  $('checkMessage').textContent=m.portable?tr('Formelbaum an den Entwicklungsdaten geprüft.','Expression tree checked against development predictions.'):
    tr('Abweichung bei der Rückprüfung. Export gesperrt.','Prediction mismatch. Export disabled.');
  if(m.id===200)$('checkMessage').textContent=tr('Java-Anzeigeformel neu ausgewertet. Kein unabhängiger Vergleich mit dem Prädiktor.','Re-evaluated Java display expression. No independent predictor check.');
  if(session.imported)$('checkMessage').textContent=tr('Projektformel neu ausgewertet. Herkunft und Anpassung ungeprüft.','Project formula re-evaluated. Origin and fit unverified.');
  if(m.portable){
    showCode();
    summaryList($('casItems'),LabFormula.analysis(m.tree,lang));
  }
  $('idle').hidden=true;$('result').hidden=false;
  frontier();diagnostics();draw(residuals);
}
function present(data,mask,entries,indices,quick=false){
  const models=LabModels.rank(data,mask,entries,quick);
  if(!models.length)throw Error(tr('Keine gültige Formel. Prüfe Operatoren und Datenbereich.',
    'No valid formula. Check operators and domain.'));
  session={data,mask,models,names:indices.map(i=>src.names[i]),indices,revealTest:false,frozen:null,quick};
  residuals=false;
  showModel(models[0]);
  $('state').textContent=data.length+tr(' Messungen ausgewertet.',' observations evaluated.');
}
function symbolRows(){
  const indices=columns(),data=values(indices,true);
  if(indices.length>17)throw Error(tr('Maximal 16 Eingaben.','Up to 16 inputs.'));
  const mask=LabModels.partition(data,reserved(data.length),$('block').checked);
  return {indices,data,mask,fit:data.filter((r,i)=>mask[i]==='0')};
}
function discover(){
  reset();
  try{
    const {indices,data,mask,fit}=symbolRows();
    const url=URL.createObjectURL(new Blob([$('discovery').textContent],{type:'text/javascript'}));
    const worker=new Worker(url);
    const stop=()=>{clearTimeout(timer);worker.terminate();URL.revokeObjectURL(url);active=null;$('run').disabled=false};
    const failSearch=e=>{stop();fail(e)};
    const timer=setTimeout(()=>failSearch(tr('Zeitlimit erreicht.','Timeout.')),8000);
    active=stop;
    $('run').disabled=true;$('state').textContent=tr('Suche läuft …','Searching …');
    worker.onerror=()=>failSearch(tr('Die Suche wurde abgebrochen.','Search failed.'));
    worker.onmessage=({data:reply})=>{
      if(active!==stop)return;
      stop();
      try{
        if(reply.error)throw Error(reply.error);
        present(data,mask,reply.models.map((m,i)=>({...m,id:100+i})),indices);
      }catch(e){fail(e.message)}
    };
    worker.postMessage({fit,options:{...vocabulary(),cpuMillis:1500}});
  }catch(e){fail(e.message)}
}
function switchEngine(){
  reset();
  const search=$('engine').value==='discovery';
  $('families').hidden=search;
  $('splitOptions').hidden=!search;
  $('run').textContent=search?tr('Formeln suchen','Discover formulas'):tr('Formeln vergleichen','Compare models');
  $('fitHint').hidden=search;
}
function toolSetup(){
  $('engine').onchange=switchEngine;
  $('block').onchange=reset;
  $('compareWith').onchange=()=>draw(residuals);
  $('reveal').onclick=()=>{
    markTest();
    session.revealTest=true;
    session.frozen=current[1];
    showModel(current[1]);
  };
  $('uncertainty').oninput=$('tolerance').oninput=diagnostics;
  for(const [id,title] of Object.entries(LabFormula.formats))$('syntax').add(new Option(title,id));
  $('syntax').value='latex';
  $('syntax').onchange=showCode;
  $('copyCode').onclick=async()=>{
    try{
      await navigator.clipboard.writeText($('expression').value);
      $('clipboard').textContent=tr('Kopiert','Copied');
    }catch{
      $('expression').focus();$('expression').select();
      $('clipboard').textContent=tr('Markiert. Bitte kopieren.','Selected. Copy the text.');
    }
  };
  $('fileCode').onclick=()=>{
    const format=$('syntax').value;
    const ext=({latex:'tex',json:'json',mathml:'mml'})[format]||'txt';
    save('Formellabor-'+format+'.'+ext,$('expression').value+'\n',ext==='json'?'application/json':'text/plain');
  };
  $('allModels').onclick=()=>{
    const {names,models}=session;
    const items=models.filter(m=>m.portable).map(m=>({name:selectedName(m),train:m.train,selection:m.hold,
      size:m.size,pareto:m.pareto,formula:JSON.parse(LabFormula.format(m.tree,'json'))}));
    save('Formellabor-Modelle.json',JSON.stringify({names,items},null,2),'application/json');
  };
}

// Buttons remain reachable from the table even when several scores coincide.
function frontier(){
  const {models}=session,plot=$('frontier');
  plot.replaceChildren();
  const maxSize=Math.max(...models.map(m=>m.size));
  const maxError=Math.max(...models.map(m=>m.hold))||1;
  for(const [i,m] of models.entries()){
    const mark=node('button','',m.pareto?'optimal':'');
    mark.type='button';
    mark.setAttribute('aria-pressed',String(m===current[1]));
    mark.title=(i+1)+' · '+selectedName(m)+' · '+m.size+' · RMSE '+showNum(m.hold);
    mark.setAttribute('aria-label',mark.title);
    mark.style.left=(100*m.size/maxSize)+'%';
    mark.style.bottom=(100*m.hold/maxError)+'%';
    mark.onclick=()=>showModel(m);
    plot.append(mark);
  }
  $('limits').textContent=tr('Auswahlfehler','Selection error')+' ↑ 0 … '+showNum(maxError)+'  ·  '+
    tr('Größe','Size')+' → 0 … '+maxSize;
}
