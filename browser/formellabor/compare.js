examples.sensor='Spannung [V];Temperatur [°C]\n'+Array.from({length:24},(_,i)=>(i/10)+';'+(6+2*i+0.12*Math.sin(i)).toFixed(2)).join('\n');
examples.power='Spannung [V];Strom [A];Leistung [W]\n'+Array.from({length:24},(_,i)=>[3+i%6,1+Math.floor(i/6),(3+i%6)*(1+Math.floor(i/6))].join(';')).join('\n');
const labels=['Gerade','Parabel','Kubische Kurve','Sinus','Wurzel','Logarithmus','Kosinus',
  'Exponentialfunktion','Tangens','Lineare Ebene','Differenz','Produkt','Quotient'];
const showNum=n=>n===0?'0':Math.abs(n)<.0001||Math.abs(n)>=100000?n.toExponential(2).replace('.',tr(',','.')):n.toLocaleString(tr('de-DE','en-US'),{maximumSignificantDigits:5});
let current=null;
function chart(data,model){
  const view=$('graph'),w=Math.max(270,view.clientWidth),h=view.clientHeight,l=65,r=w-12,t=14,b=h-31;
  view.replaceChildren();view.setAttribute('viewBox','0 0 '+w+' '+h);
  const pair=data[0].length>2;
  const other=$('compareWith').value===''?null:session.models[+$('compareWith').value];
  const pts=data.map((row,i)=>({x:pair?i+1:row[0],y:row.at(-1),v:model.pred[i],other:other?.pred[i],group:model.mask[i]}))
    .filter(p=>(session.revealTest||p.group!=='2')&&Number.isFinite(p.v)).sort((a,b)=>a.x-b.x);
  const min=pts[0].x,max=pts.at(-1).x;
  if(residuals)for(const p of pts){p.other=p.y-p.other;p.y-=p.v;p.v=0}
  const ys=pts.flatMap(p=>[p.y,p.v,p.other].filter(Number.isFinite));
  const low=Math.min(...ys),high=Math.max(...ys);
  const span=high===low?Math.max(1,Math.abs(high)*0.1):high-low,mid=(high+low)/2;
  const X=x=>min===max?(l+r)/2:l+(x-min)/(max-min)*(r-l),Y=y=>(t+b)/2-(y-mid)/span*(b-t)*.9;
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
  if(other){
    let move=true;
    const d=[];
    for(const p of pts){
      if(!Number.isFinite(p.other)){move=true;continue}
      d.push((move?'M':'L')+X(p.x)+' '+Y(p.other));move=false;
    }
    paint('path',{d:d.join(' '),fill:'none',stroke:'#9d4c16','stroke-width':2,'stroke-dasharray':'5 3'});
  }
  for(const p of pts) {
    if(pair&&!residuals)paint('circle',{cx:X(p.x),cy:Y(p.v),r:3,fill:'#195f96'});
    const dot=p.group==='2'?paint('rect',{x:X(p.x)-4,y:Y(p.y)-4,width:8,height:8,fill:'#824796',
      transform:'rotate(45 '+X(p.x)+' '+Y(p.y)+')'}):p.group==='1'?paint('rect',{x:X(p.x)-4,y:Y(p.y)-4,width:8,height:8,stroke:'#b75412',fill:'white','stroke-width':2.1}):paint('circle',{cx:X(p.x),cy:Y(p.y),r:3.8,stroke:'white',fill:'#00675e','stroke-width':1});
    const label=document.createElementNS(dot.namespaceURI,'title');
    label.textContent=(pair?tr('Zeile ','Row '):'x = ')+showNum(p.x)+(residuals?tr(' · Rest = ',' · residual = ')+showNum(p.y):' · y = '+showNum(p.y)+tr(' · Modell = ',' · model = ')+showNum(p.v));
    dot.append(label);
  }
}
function render(data,response){
  const [mask,...lines]=response.trim().split('\n');
  const results=lines.filter(Boolean).map(line=>{
    const [id,expr,train,hold,...pred]=line.split('\t');
    return {mask,id:+id,name:labels[+id],nameEn:englishLabels[+id],expr,train:+train,hold:+hold,pred:pred.map(Number)};
  });
  present(data,mask,results,localColumns(),true);
}
let active;
function reset(){
  SensorLab.reset();
  invalidateJava();
  if(active)active();
  $('run').disabled=false;
  $('compute').disabled=false;
  $('forecast').open=false;
  $('prediction').textContent='';
  $('qx').value=$('qz').value='';
  current=null;session=null;
  $('result').hidden=true;
  $('idle').hidden=false;
  $('state').textContent='';
  $('state').className='';
  $('idle').textContent=tr('Wähle die Spalten und starte den Vergleich.','Choose your columns and run the comparison.');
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
    if($('engine').value==='discovery')return discover();
    const data=read();
    if(columns().length>localColumns().length||new Set(data.slice(0,data.length-reserved(data.length)).map(row=>JSON.stringify(row.slice(0,-1)))).size<data.length-reserved(data.length)){
      $('engine').value='discovery';switchEngine();return discover();
    }
    if(data.length-reserved(data.length)<10)throw Error('Mit Abschlusstest sind mindestens 12 Zeilen nötig.');
    if(!selectedMask())throw Error('Wähle mindestens eine Modellfamilie.');
    $('state').textContent=tr('Berechnung läuft …','Computing …');
    $('run').disabled=true;
    $('idle').textContent=tr('Der Java-Kern prüft die gewählten Modelle …','Checking the selected models …');
    workerRequest(data,selectedMask(),null,response=>{
      $('run').disabled=false;
      render(data,response);
      $('state').textContent=data.length+tr(' Messungen ausgewertet.',' observations evaluated.');
    },error);
  }catch(ex){error(ex.message)}
}
$('predict').onsubmit=event=>{
  event.preventDefault();
  if(!current)return;
  const [data,best]=current;
  const fields=[$('qx'),$('qz'),...$('queryMore').querySelectorAll('input')].slice(0,data[0].length-1);
  const query=Float64Array.from(fields,k=>numberValue(k.value));
  const show=message=>{
    $('compute').disabled=false;
    $('prediction').textContent=message;
  };
  if(!query.every(Number.isFinite))return show(tr('Bitte gültige Zahlen eingeben.','Enter valid numbers.'));
  const outside=query.some((value,j)=>{
    const col=data.filter((_,i)=>best.mask[i]==='0').map(row=>row[j]);
    return value<Math.min(...col)||value>Math.max(...col);
  });
  $('compute').disabled=true;
  $('prediction').textContent=tr('Berechnung läuft …','Computing …');
  const display=result=>show(Number.isFinite(result)?
    'y ≈ '+showNum(result)+(outside?tr(' · Außerhalb des Anpassungsbereichs.',' · Outside the fitting range.'):''):
    tr('Für diese Eingabe ist das Modell nicht definiert.','Model undefined at this input.'));
  if(session.quick&&!session.imported)workerRequest(data,best.id,query,display,show);
  else display(LabFormula.evaluate(best.tree,query));
};
for(const id of ['qx','qz'])$(id).oninput=()=>{
  if(active&&current)active();
  $('compute').disabled=false;
  $('prediction').textContent='';
};
