let javaResult=null, javaRequest=null;
let personal='',rememberHead='auto',pending=false;
function onSourceChange(reuse=false){
  if(pending){serial++;pending=false}
  $('example').value='custom';
  // Editing a sample continues that experiment with the visible controls.
  // Restoring pre-gallery settings here could silently release its test rows.
  if(reuse){gallerySettings=null;sampleNote()}
  else selectExample();
  personal=$('xy').value;rememberHead=$('head').value;
  configure(reuse);
}
function choose(){
  serial++;pending=false;
  const code=$('example').value;
  $('head').value=code==='custom'?rememberHead:'auto';
  $('source').textContent=code==='custom'?tr('Eigene Tabelle','My table'):tr('Beispieldaten','Sample data');
  $('xy').value=code==='custom'?personal:examples[code];
  selectExample();
  configure();
  if(code==='chamber'){
    swap('calibration');
    SensorLab.example();
    return;
  }
  if(code!=='custom'&&!$('calibration').hidden)swap('local');
  if(code==='power'){
    $('zcol').value='1';
    extras();
    updateFamilies();
  }
  if(code==='custom'){$('xy').focus();return}
  if(!$('comparison').hidden)execute();
}
function swap(key){
  const api=key==='api', cal=key==='calibration', local=key==='local';
  $('api').hidden=!api;$('comparison').hidden=!local;$('localrun').hidden=!local;
  $('calibration').hidden=!cal;
  $('data').toggleAttribute('data-calibrating',cal);
  $('localtab').setAttribute('aria-pressed',String(local));
  $('apitab').setAttribute('aria-pressed',String(api));
  $('calTab').setAttribute('aria-pressed',String(cal));
  if(local&&current)draw(residuals);
  if(cal&&src&&!pending)$('state').textContent='';
  if(api&&src&&!pending){$('state').textContent='';exportSummary()}
}
function extras(){
  $('domain').checked=false;
  const target=$('extras');target.replaceChildren();
  if(src&&src.names.length>2){
    const header=document.createElement('strong');header.textContent=tr('Weitere Eingaben für die Suche','Additional search inputs');target.append(header);
    src.names.forEach((s,i)=>{
      if(localColumns().includes(i))return;
      const label=document.createElement('label'), box=document.createElement('input');
      box.type='checkbox';box.value=i;box.onchange=()=>{$('domain').checked=false;reset();mapping()};
      label.className='check';label.append(box,(i+1)+' · '+s);target.append(label);
    });
  }
  mapping();
}
function columns(){
  return [...localColumns().slice(0,-1),...Array.from($('extras').querySelectorAll('input:checked'),el=>+el.value),+$('ycol').value];
}
function mapping(){invalidateJava();exportSummary()}
function exportSummary(){
  $('apistate').textContent='';
  if(!src)return;
  const total=src.rows.length, count=trainingCount();
  $('exportRows').textContent=lang==='en'?count+' of '+total+' rows in the JSON and CSV exports. '+
    (count===total?'All rows released for training.':(total-count)+' reserved test rows excluded.'):count+' von '+total+' Messungen für die Suche in JSON und CSV. '+
    (count===total?'Alle Messungen werden zum Training freigegeben.':
      'Die letzten '+(total-count)+' Zeilen bleiben für den Abschlusstest reserviert und werden nicht exportiert.');
  $('mapping').textContent=columns().map((c,k,a)=>(k===a.length-1?'y':'x'+k)+' = '+src.names[c]).join('   ·   ');
}
$('open').onclick=()=>$('file').click();
$('file').onchange=async()=>{
  const file=$('file').files[0];if(!file)return;
  $('file').value='';
  const tick=++serial;
  reset();pending=true;$('state').textContent=tr('Datei wird gelesen …','Reading file …');
  try{
    const workbook=/\.xlsx$/i.test(file.name);
    if(!workbook&&file.size>1048576)throw Error('Die Datei ist größer als 1 MiB.');
    const text=workbook?await LabWorkbook.read(file,lang):new TextDecoder('utf-8',{fatal:true}).decode(await file.arrayBuffer());
    if(tick!==serial)return;
    if(text.includes('\u0000'))throw Error('Bitte Text als UTF-8-CSV speichern.');
    pending=false;$('head').value='auto';$('xy').value=text;$('xy').scrollTop=0;
    $('source').textContent=file.name;onSourceChange();
  }catch(e){if(tick===serial){pending=false;fail((e instanceof TypeError?'Bitte CSV in UTF-8 verwenden.':e.message)+' Der bisherige Text bleibt erhalten.')}}
};
$('example').onchange=choose;
$('clear').onclick=()=>{personal='';rememberHead='auto';$('example').value='custom';choose()};
$('xy').oninput=()=>{$('source').textContent=tr('Eigene Tabelle','My table');onSourceChange(true)};
$('head').onchange=()=>{rememberHead=$('head').value;configure(true)};
for(const key of ['xcol','ycol','zcol'])$(key).onchange=()=>{
  if(key!=='zcol')secondInput($('zcol').value);
  extras();
  updateFamilies();
};
$('blind').onchange=()=>{$('domain').checked=false;reset();mapping()};
$('data').onsubmit=e=>{e.preventDefault();if(!pending&&!$('comparison').hidden)execute();else if(!$('calibration').hidden)SensorLab.run()};
$('calTab').onclick=()=>swap('calibration');
$('localtab').onclick=()=>swap('local');$('apitab').onclick=()=>swap('api');
$('download').onclick=localCSV;$('toggle').onclick=()=>draw(!residuals);
$('saveapi').onclick=()=>apiExport(true);$('savecsv').onclick=()=>apiExport(false);
$('defaults').onclick=defaults;$('profile').onchange=defaults;
$('visible').onchange=filterMethods;$('filter').oninput=filterMethods;
$('cpu').oninput=mapping;$('domain').onchange=mapping;
window.addEventListener('resize',()=>{if(current&&!$('comparison').hidden)draw(residuals)});
function familyCount(){return $('zcol').value===''?9:13}
function selectedIds(){
  return Array.from($('familylist').querySelectorAll('input:checked'),v=>+v.value).filter(i=>i<familyCount());
}
function selectedMask(){return selectedIds().reduce((n,i)=>n|(1<<i),0)}
function updateFamilies(mask){
  if(mask!==undefined)for(const box of $('familylist').querySelectorAll('input'))box.checked=Boolean(mask&(1<<box.value));
  $('familylist').querySelectorAll('label').forEach((el,i)=>el.hidden=i>=familyCount());
  $('amount').textContent='('+selectedIds().length+tr(' von ',' of ')+familyCount()+tr(' markiert)',' selected)');
  reset();
}
labels.forEach((name,id)=>{
  const label=document.createElement('label'), box=document.createElement('input');
  box.type='checkbox';box.value=id;box.id='curve'+id;box.onchange=()=>updateFamilies();
  label.className='check';label.append(box,name);$('familylist').append(label);
});
$('all').onclick=()=>updateFamilies((1<<labels.length)-1);$('polyonly').onclick=()=>updateFamilies(7);$('none').onclick=()=>updateFamilies(0);
updateFamilies((1<<labels.length)-1);
function invalidateJava(){
  javaRequest?.abort();
  javaRequest=null;
  javaResult=null;
  $('javaRun').disabled=false;
  $('javaStatus').textContent=$('javaFormula').textContent='';
  $('javaSave').hidden=$('javaCompare').hidden=true;
  $('javaCompare').onclick=null;
}
if(document.documentElement.dataset.engine==='jvm'){
  $('jvmControls').hidden=false;
  $('javaSave').onclick=()=>save('Regelsuche-JVM.json',JSON.stringify(javaResult,null,2),'application/json');
  $('javaRun').onclick=async()=>{
    invalidateJava();
    const request=new AbortController();
    javaRequest=request;
    $('javaRun').disabled=true;
    $('javaStatus').textContent=tr('Suche läuft …','Searching …');
    try{
      if(pending)throw Error('Die Datei wird noch eingelesen.');
      const split=symbolRows();
      if(split.fit.length<8)throw Error(tr('Mindestens acht Anpassungszeilen nötig.','At least eight fitting rows required.'));
      const data=split.fit.map(row=>row.join(',')).join('\n');
      const response=await fetch('search',{method:'POST',headers:{'Content-Type':'application/json'},
        body:jobText(data),signal:request.signal,redirect:'error',credentials:'omit'});
      if(!response.ok)throw Error('Java-Suche · HTTP '+response.status);
      const result=await response.json();
      if(javaRequest!==request)return;
      javaResult=result;
      $('javaStatus').textContent=result.termination+' · '+result.ranked+tr(' Kandidaten',' candidates');
      $('javaFormula').textContent=result.formula||tr('Kein Ergebnis','No result');
      $('javaSave').hidden=false;
      if(result.formula){
        $('javaCompare').hidden=false;
        $('javaCompare').onclick=()=>{
          try{
            present(split.data,split.mask,[{id:200,name:'Java · '+result.profile,expr:result.formula}],split.indices);
            swap('local');
          }catch{
            $('javaStatus').textContent=tr('Dieser Prädiktor ist nur als Java-Bericht verfügbar.','This predictor is available as a Java report only.');
          }
        };
      }
    }catch(error){
      if(javaRequest===request)$('javaStatus').textContent=LabLocale.error(error.message,lang);
    }finally{
      if(javaRequest===request)$('javaRun').disabled=false;
    }
  };
}
toolSetup();install();installVocabulary();installProjects();installGallery();
