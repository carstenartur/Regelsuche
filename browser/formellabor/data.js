let src=null,serial=0,residuals=false;
function numberValue(value){
  const n=value.trim().replace(',','.');
  return /^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?$/i.test(n)?Number(n):NaN;
}
function tokenize(s,sep,no){
  if(sep===' ')return s.trim().split(/\s+/);
  const a=[];let x='',quote=false,closed=false;
  for(let i=0;i<s.length;i++){
    const c=s[i];
    if(quote){
      if(c!=='"')x+=c;
      else if(s[i+1]==='"'){x+='"';i++}
      else {quote=false;closed=true}
    }else if(c===sep){a.push(x.trim());x='';closed=false}
    else if(c==='"'&&!x.trim()&&!closed)quote=true;
    else if(closed&&c.trim()||c==='"')throw Error('Anführungszeichen in Zeile '+no+' prüfen.');
    else x+=c;
  }
  if(quote)throw Error('Offene Anführungszeichen in Zeile '+no+'.');
  a.push(x.trim());return a;
}
function tableOf(text,head=$('head').value) {
  if(text.length>1048576)throw Error('Die Tabelle ist größer als 1 MiB.');
  const lines=text.replace(/^\uFEFF/,'').split(/\r\n?|\n/).map((s,i)=>[s,i+1]).filter(([s])=>s.trim());
  if(!lines.length)throw Error('Öffne eine Datei oder füge Messwerte ein.');
  if(lines.length>1025)throw Error('Mehr als 1.024 Messzeilen. Die Java-CLI unterstützt größere Dateien.');
  const probe=lines[Math.min(lines.length-1,1)][0].replace(/"(?:[^"]|"")*"/g,'q').trim();
  const parts=probe.split(/\s+/);
  const decimalPair=parts.length===2&&parts.every(v=>v.includes(',')&&Number.isFinite(numberValue(v)));
  const sep=probe.includes('\t')?'\t':probe.includes(';')?';':probe.includes(',')&&!decimalPair?',':' ';
  const all=lines.map(([s,i])=>({data:tokenize(s,sep,i),line:i}));
  const first=all[0].data,m=first.length;
  if(m<2||m>128)throw Error('Bitte verwende 2 bis 128 Spalten mit Tabulator, Semikolon oder Komma als Trennzeichen.');
  for(const r of all)if(r.data.length!==m)throw Error('Zeile '+r.line+' enthält '+r.data.length+' statt '+m+' Spalten.');
  const header=head==='yes'||(head==='auto'&&first.every(s=>s&&!Number.isFinite(numberValue(s))&&/[a-zäöüßµ]/i.test(s))&&all.length>1&&all[1].data.filter(s=>Number.isFinite(numberValue(s))).length>=2);
  if(header)all.shift();
  if(!all.length)throw Error('Unter der Kopfzeile fehlen Werte.');
  if(all.length>1024)throw Error('Maximal 1.024 Messzeilen möglich.');
  const names=first.map((s,i)=>header&&s?s.substring(0,100):tr('Spalte ','Column ')+(i+1));
  return {names,rows:all,header};
}
function fail(msg){$('state').className='error';$('state').textContent=LabLocale.error(msg,lang)}
function secondInput(previous){
  const z = $('zcol');
  z.replaceChildren(new Option(tr('Keine','None'),''));
  $('second').hidden = !src || src.names.length < 3;
  if (!src) return;
  src.names.forEach((name,i)=>{
    if (i !== +$('xcol').value && i !== +$('ycol').value)
      z.add(new Option((i+1)+' · '+name, String(i)));
  });
  if (previous !== undefined) z.value=previous;
  if (z.selectedIndex<0) z.selectedIndex=0;
}
function localColumns(){
  const z = $('zcol').value;
  return [+$('xcol').value, ...(z===''?[]:[+z]), +$('ycol').value];
}
function configure(reuse=false){
  reset();$('apistate').textContent='';
  const additional=Array.from($('extras').querySelectorAll('input:checked'),el=>el.value);
  const old=src, orig=[$('xcol').value,$('ycol').value];
  const z = $('zcol').value;
  src=null;secondInput();$('exportRows').textContent='';$('size').textContent='';$('extras').replaceChildren();$('mapping').textContent='';
  for(const id of ['xcol','ycol']){$(id).replaceChildren();$(id).disabled=true}
  try{
    src=tableOf($('xy').value);
    const same=reuse&&old&&JSON.stringify(old.names)===JSON.stringify(src.names);
    for(const [k,id] of ['xcol','ycol'].entries()){
      const el=$(id);
      src.names.forEach((value,i)=>el.add(new Option((src.header?(i+1)+' · ':'')+value,String(i))));
      el.value=same?orig[k]:String(k===0?0:src.names.length-1);el.disabled=false;
    }
    $('size').textContent=src.rows.length+' × '+src.names.length+(src.header?tr(' · mit Kopf',' · header'):'');
    if($('head').value==='auto')$('head').options[0].textContent=src.header?tr('Automatisch · ja','Automatic · yes'):tr('Automatisch · nein','Automatic · no');
    secondInput(same?z:undefined);updateFamilies();extras();
    if(same){for(const box of $('extras').querySelectorAll('input'))box.checked=additional.includes(box.value); mapping()}

  }catch(e){if($('xy').value.trim())fail(e.message)}
}
function trainingCount(){
  return src.rows.length-reserved(src.rows.length);
}
function values(indices,local){
  if(!src)throw Error($('state').textContent||'Bitte Messwerte und Spalten prüfen.');
  if(new Set(indices).size!==indices.length)throw Error('Wähle verschiedene Spalten für die Eingaben und das Ziel.');
  if(local&&src.rows.length<10)throw Error('Der Modellvergleich benötigt mindestens 10 Zeilen.');
  // Both training exports exclude the test partition before converting any cells.
  const inputRows=local?src.rows:src.rows.slice(0,trainingCount());
  if(!local&&(inputRows.length<8||inputRows.length>1024||indices.length>17))
    throw Error('Die API benötigt 8 bis 1.024 Zeilen außerhalb des Abschlusstests und 1 bis 16 Eingabespalten.');

  return numericRows(inputRows,indices,local);
}
function numericRows(inputRows,indices,local){
  return inputRows.map(({data,line})=>{
    const row=indices.map(i=>{
      const n=numberValue(data[i]);
      if(!Number.isFinite(n))throw Error('Zeile '+line+', Spalte '+(i+1)+' enthält keine gültige Zahl.');
      if(local&&Math.abs(n)>1e100)throw Error('Bitte die Größenordnung in Zeile '+line+' verkleinern.');
      return n;
    });
return row;
  });
}
function read(){
  if(!src)configure();
  return values(localColumns(),true);
}
function save(name,content,type){
  const a=document.createElement('a');
  const url=URL.createObjectURL(new Blob([content],{type:type+';charset=utf-8'}));
  a.href=url;a.download=name;document.body.appendChild(a);a.click();a.remove();
  setTimeout(()=>URL.revokeObjectURL(url),20000);
}
function localCSV(){
  if(!current)return;
  const [data,best]=current;
  const head=data[0].slice(0,-1).map((_,i)=>'x'+i);
  const header=lang==='en'?['Source row',...head,'y','Prediction','Residual','Partition','Model']:['Quellzeile',...head,'y','Vorhersage','Residuum','Verwendung','Modell'];
  const use=lang==='en'?['Fit','Selection','Final test']:['Anpassung','Auswahl','Abschlusstest'];
  const lines=data.map((row,i)=>{
    if(!session.revealTest&&best.mask[i]==='2')return null;
    const y=row.at(-1), pred=best.pred[i];
    const numbers=[src.rows[i].line,...row,pred,y-pred].map(v=>Number.isFinite(v)?(lang==='de'?String(v).replace('.',','):String(v)):'');
    return [...numbers,use[best.mask[i]],selectedName(best).replace(/[^a-zA-Z0-9äöüÄÖÜß +·_-]/g,'').replace(/^[ +_-]+/,'')].join(';');
  });
  save('Regelsuche-Vorhersagen.csv','\ufeff'+[header.join(';'),...lines.filter(Boolean),''].join('\r\n'),'text/csv');
}
function draw(flag){
  if(!current)return;
  residuals=flag;
  $('toggle').setAttribute('aria-pressed',String(flag));
  $('toggle').textContent=flag?tr('Kurve anzeigen','Show curve'):tr('Residuen anzeigen','Show residuals');
  const columns=session.names;
  $('axes').textContent=(flag?tr('Residuen (Messwert − Vorhersage)','Residuals (observation − prediction)'):'y · '+columns.at(-1))+
    (columns.length===2?'   /   x · '+columns[0]:tr('   /   Messzeile','   /   Row'));
  $('graph').setAttribute('aria-label',$('axes').textContent);
  $('legend').textContent=flag?tr('Nulllinie','Zero line'):tr('Vorhersage','Prediction');
  chart(...current);
}
