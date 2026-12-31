examples.sensor='Spannung [V];Temperatur [°C]\n'+Array.from({length:24},(_,i)=>(i/10)+';'+(6+2*i+0.12*Math.sin(i)).toFixed(2)).join('\n');
examples.power='Spannung [V];Strom [A];Leistung [W]\n'+Array.from({length:24},(_,i)=>[3+i%6,1+Math.floor(i/6),(3+i%6)*(1+Math.floor(i/6))].join(';')).join('\n');
const labels=['Gerade','Parabel','Kubische Kurve','Sinus','Wurzel','Logarithmus','Kosinus',
  'Exponentialfunktion','Tangens','Lineare Ebene','Differenz','Produkt','Quotient'];
const showNum=n=>n===0?'0':Math.abs(n)<.0001||Math.abs(n)>=100000?n.toExponential(2).replace('.',','):n.toLocaleString('de-DE',{maximumSignificantDigits:5});
let current=null;
function chart(data,model){
  const view=$('graph'),w=Math.max(270,view.clientWidth),h=view.clientHeight,l=65,r=w-12,t=14,b=h-31;
  view.replaceChildren();view.setAttribute('viewBox','0 0 '+w+' '+h);
  const pair=data[0].length===3;
  const pts=data.map((row,i)=>({x:pair?i+1:row[0],y:row.at(-1),v:model.pred[i],group:model.mask[i]}))
    .filter(p=>Number.isFinite(p.v)).sort((a,b)=>a.x-b.x);
  const min=pts[0].x,max=pts.at(-1).x;
  if(residuals)for(const p of pts){p.y-=p.v;p.v=0}
  const ys=pts.flatMap(p=>[p.y,p.v]);
  const low=Math.min(...ys),high=Math.max(...ys);
  const span=high===low?Math.max(1,Math.abs(high)*0.1):high-low,mid=(high+low)/2;
  const X=x=>l+(x-min)/(max-min)*(r-l),Y=y=>(t+b)/2-(y-mid)/span*(b-t)*.9;
  function paint(tag,attrs,content){
    const el=document.createElementNS('http://www.w3.org/2000/svg',tag);
    for(const [k,v] of Object.entries(attrs))el.setAttribute(k,v);
    if(content!==undefined)el.textContent=content;
    view.append(el);return el;
  }
  const txt={fill:'#4e6766','font-size':'11px'};
  for(let i=0;i<5;i++){
    const y=mid+span*(.5-i/4);
    paint('line',{x1:l,x2:r,y1:Y(y),y2:Y(y),stroke:'#dce4e2'});
    paint('text',{x:l-9,y:Y(y)+4,'text-anchor':'end',...txt},showNum(+y.toPrecision(3)));
  }
  const ticks=w<450?2:4;
  for(let i=0;i<=ticks;i++){
    const x=min+(max-min)*(i/ticks);
    paint('text',{x:X(x),y:b+18,'text-anchor':i===ticks?'end':i===0?'start':'middle',...txt},showNum(+x.toPrecision(3)));
  }
  if(!pair||residuals)paint('polyline',{points:pts.map(p=>X(p.x)+','+Y(p.v)).join(' '),fill:'none',stroke:'#195f96','stroke-width':2.4});
  for(const p of pts) {
    if(pair&&!residuals)paint('circle',{cx:X(p.x),cy:Y(p.v),r:3,fill:'#195f96'});
    const dot=p.group==='2'?paint('rect',{x:X(p.x)-4,y:Y(p.y)-4,width:8,height:8,fill:'#824796',
      transform:'rotate(45 '+X(p.x)+' '+Y(p.y)+')'}):p.group==='1'?paint('rect',{x:X(p.x)-4,y:Y(p.y)-4,width:8,height:8,stroke:'#b75412',fill:'white','stroke-width':2.1}):paint('circle',{cx:X(p.x),cy:Y(p.y),r:3.8,stroke:'white',fill:'#00675e','stroke-width':1});
    const label=document.createElementNS(dot.namespaceURI,'title');
    label.textContent=(pair?'Zeile ':'x = ')+showNum(p.x)+(residuals?' · Rest = '+showNum(p.y):' · y = '+showNum(p.y)+' · Modell = '+showNum(p.v));
    dot.append(label);
  }
}
function render(data,response){
  const [mask,...lines]=response.trim().split('\n');
  if(mask.length!==data.length || !/^[012]+$/.test(mask))throw Error('Ungültige Aufteilung der Messwerte.');
  const results=lines.filter(Boolean).map(line=>{
    const [id,expr,train,hold,...pred]=line.split('\t');
    return {mask,id:+id,expr,train:+train,hold:+hold,pred:pred.map(Number)};
  }).filter(c=>c.pred.length===data.length&&[c.train,c.hold].every(Number.isFinite)&&c.pred.every((n,i)=>mask[i]==='2'||Number.isFinite(n)));
  if(!results.length)throw Error('Keines der markierten Modelle lässt sich berechnen. Prüfe die erlaubten Operatoren und den Wertebereich der Daten.');
  const tol=1e-10*Math.max(1,...data.map((r,i)=>mask[i]==='2'?0:Math.abs(r.at(-1))));
  results.sort((a,b)=>a.hold-b.hold);
  const tied=results.filter(c=>c.hold-results[0].hold<=tol).sort((a,b)=>a.id-b.id);
  const ordered=tied.concat(results.filter(c=>!tied.includes(c))),best=ordered[0];
  $('name').textContent=labels[best.id];$('rmse').textContent=showNum(best.hold);
  $('full').textContent=best.expr;
  // Keep the Java tree grouping, including the parentheses around differences and quotients.
  const simple=best.expr.replace(/\d+\.\d+(?:E[-+]?\d+)?/g,m=>(+Number(m).toPrecision(6)).toString().replace('.',',').replace('e+','e'))
    .replaceAll('(x0*x0)','x²').replaceAll('(x²*x0)','x³').replaceAll('x0','x').replaceAll('x1','z')
    .replaceAll('sqrt(','√(').replaceAll('log(','ln(').replaceAll('*',' · ').replaceAll('+',' + ')
    .replaceAll('-','−');
  $('formula').textContent='y ≈ '+simple;
  const tb=$('ranking');tb.replaceChildren();
  for(const c of ordered){
    const tr=tb.insertRow();if(c===best)tr.className='best';
    for(const value of [labels[c.id],showNum(c.train),showNum(c.hold)])tr.insertCell().textContent=value;
  }
  const hold=mask.split('1').length-1;
  const final=data.filter((_,i)=>mask[i]==='2');
  const count=final.length;
  $('fitcount').textContent='Anpassung ('+(data.length-hold-count)+')';
  $('testcount').hidden=$('testscore').hidden=!count;
  $('testcount').textContent='Abschlusstest ('+count+')';
  if(count){
    const err=Math.hypot(...final.map((r,i)=>r.at(-1)-best.pred[data.length-count+i]))/Math.sqrt(count);
    $('testscore').textContent='Abschlusstest · '+count+' Zeilen · '+
      (Number.isFinite(err)?'RMSE '+showNum(err):'Mindestens eine Vorhersage ist undefiniert.');
  }
  $('xlabel').textContent='x · '+src.names[+$('xcol').value];
  $('secondquery').hidden=data[0].length===2;
  $('zlabel').textContent='z · '+src.names[+$('zcol').value];
  $('holdcount').textContent='Auswahl ('+hold+')';
  $('interpret').textContent=(tied.length>1?'Die Auswahlfehler der ersten '+tied.length+' Modelle sind praktisch gleich. ':'')+
    (results.length<selectedIds().length?'Einige Modelle sind durch die Operatorwahl oder den Wertebereich ausgeschlossen.':'Beide Spalten zeigen den RMSE in den Einheiten von y.');
  $('idle').hidden=true;$('result').hidden=false;
  current=[data,best];draw(false);
}
let active;
function reset(){
  invalidateJava();
  if(active)active();
  $('run').disabled=false;
  $('compute').disabled=false;
  $('forecast').open=false;
  $('prediction').textContent='';
  $('qx').value=$('qz').value='';
  current=null;
  $('result').hidden=true;
  $('idle').hidden=false;
  $('state').textContent='';
  $('state').className='';
  $('idle').textContent='Wähle die Spalten und starte den Vergleich.';
}
function workerRequest(data,models,query,success,error){
  if(active)active();
  const url=URL.createObjectURL(new Blob([$('core').textContent],{type:'text/javascript'}));
  const worker=new Worker(url);
  const timer=setTimeout(()=>failed('Die Berechnung hat das Zeitlimit von 10 Sekunden erreicht.'),10000);
  function close(){
    clearTimeout(timer);
    worker.terminate();
    URL.revokeObjectURL(url);
    active=null;
  }
  function failed(message){
    if(active!==close)return;
    close();
    error(message);
  }
  active=close;
  worker.onerror=()=>failed('Der lokale Worker konnte die Berechnung nicht ausführen.');
  worker.onmessage=e=>{
    if(active!==close)return;
    close();
    try{success(e.data)}catch(ex){error(ex.message)}
  };
  worker.postMessage({
    values:Float64Array.from(data.flat()),inputs:data[0].length-1,models,
    operators:operatorMask(),testRows:reserved(data.length),query
  });
}
function reserved(n){
  return $('blind').checked?Math.floor(n/5):0;
}
function execute(){
  reset();
  function error(message){reset();fail(message)}
  try{
    const data=read();
    if(data.length-reserved(data.length)<10)throw Error('Mit Abschlusstest sind mindestens 12 Zeilen nötig.');
    if(!selectedMask())throw Error('Wähle mindestens eine Modellfamilie.');
    $('state').textContent='Berechnung läuft …';
    $('run').disabled=true;
    $('idle').textContent='Der Java-Kern prüft die gewählten Modelle …';
    workerRequest(data,selectedMask(),null,response=>{
      $('run').disabled=false;
      render(data,response);
      $('state').textContent=data.length+' Messungen ausgewertet.';
    },error);
  }catch(ex){error(ex.message)}
}
$('predict').onsubmit=event=>{
  event.preventDefault();
  if(!current)return;
  const [data,best]=current;
  const query=Float64Array.from(data[0].length===2?['qx']:['qx','qz'],k=>numberValue($(k).value));
  const show=message=>{
    $('compute').disabled=false;
    $('prediction').textContent=message;
  };
  if(!query.every(Number.isFinite))return show('Bitte gültige Zahlen eingeben.');
  const outside=query.some((value,j)=>{
    const col=data.filter((_,i)=>best.mask[i]==='0').map(row=>row[j]);
    return value<Math.min(...col)||value>Math.max(...col);
  });
  $('compute').disabled=true;
  $('prediction').textContent='Berechnung läuft …';
  workerRequest(data,best.id,query,result=>show(Number.isFinite(result)?
    'y ≈ '+showNum(result)+(outside?' · Außerhalb des Anpassungsbereichs.':''):
    'Für diese Eingabe ist das Modell nicht definiert.'),show);
};
for(const id of ['qx','qz'])$(id).oninput=()=>{
  if(active&&current)active();
  $('compute').disabled=false;
  $('prediction').textContent='';
};
