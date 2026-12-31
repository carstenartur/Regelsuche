const names={STANDARD:'Standard',SYMBOLIC_REGRESSION:'Symbolische Regression',SIGNAL_ANALYSIS:'Signalanalyse',SYSTEM_IDENTIFICATION:'Systemidentifikation',EXPERIMENTAL:'Experimentell'};
const modes={ENABLED:'Ein',DISABLED:'Aus',AUTO:'Automatisch'};
const rows=new Map();
function profile(){return catalog.profiles.find(p=>p.name===$('profile').value)}
function modifications(){
  const def=profile().defaults;
  return Object.fromEntries([...rows].filter(([key,el])=>def[key]!==el.select.value).map(([key,el])=>[key,el.select.value]));
}
function filterMethods(){
  const filter=$('filter').value.toLowerCase(),view=$('visible').value;
  const changes=modifications();
  let active=0,auto=0,shown=0;
  for(const [key,{select,element,hint}] of rows){
    if(select.value==='ENABLED')active++;
    if(select.value==='AUTO')auto++;
    element.classList.toggle('changed',key in changes);
    element.hidden=!hint.includes(filter)||view==='diff'&&!(key in changes)||view==='on'&&select.value==='DISABLED';
    if(!element.hidden)shown++;
  }
  $('counts').textContent=lang==='en'?active+' on · '+auto+' automatic · '+(rows.size-active-auto)+' off · '+Object.keys(changes).length+' changed':active+' ein · '+auto+' automatisch · '+(rows.size-active-auto)+' aus · '+Object.keys(changes).length+' geändert';
  $('empty').hidden=shown>0;
}
function defaults(){
  const def=profile().defaults;
  for(const [key,row] of rows)row.select.value=def[key];
  $('visible').value='all';$('filter').value='';$('methods').scrollTop=0;filterMethods();mapping();
}
function install(){
  for(const p of catalog.profiles)$('profile').add(new Option(names[p.name],p.name));
  $('profile').value='SYMBOLIC_REGRESSION';
  for(const {name,titleDe:title,phase,description} of catalog.capabilities){
    const element=document.createElement('div'),select=document.createElement('select'),label=document.createElement('label'),code=document.createElement('code');
    element.className='method';code.textContent=name;label.append(title,code);select.id='op_'+name;label.htmlFor=select.id;
    for(const mode of catalog.modes)select.add(new Option(modes[mode],mode));
    select.onchange=()=>{mapping();filterMethods()};
    element.append(label,select);$('methods').append(element);rows.set(name,{select,element,phase,hint:(name+' '+title+' '+description).toLowerCase()});
  }
  defaults();
}
function apiExport(json){
  try{
    if(pending)throw Error('Die Datei wird noch eingelesen.');
    const training=values(columns(),false);
    const data=training.map(row=>row.join(',')).join('\n');
    if(json){
      const body=jobText(data);
      save('Regelsuche-Anfrage.json',body,'application/json');
    }else save('Regelsuche-Messwerte.csv',data+'\n','text/csv');
    $('apistate').className='';$('apistate').textContent=tr('Download für '+training.length+' Messungen vorbereitet. Es wurden keine Daten übertragen.', 'Prepared '+training.length+' rows for download. No data transferred.');
  }catch(e){$('apistate').className='error';$('apistate').textContent=LabLocale.error(e.message,lang)}
}

// Both the Worker and the request share the SDK's enumeration order and spelling.
function vocabulary(){
  const allowedOperators=catalog.operators.filter(k=>$('operator_'+k).value!=='off');
  const preferredOperators=allowedOperators.filter(k=>$('operator_'+k).value==='prefer');
  const allowedConstants=catalog.constants.filter(k=>$('constant_'+k).checked);
  const fields={};
  if(allowedOperators.length!==catalog.operators.length)fields.allowedOperators=allowedOperators;
  if(preferredOperators.length)fields.preferredOperators=preferredOperators;
  if(allowedConstants.length!==catalog.constants.length)fields.allowedConstants=allowedConstants;
  return fields;
}
function operatorMask(){
  return catalog.operators.reduce((mask,k,i)=>$('operator_'+k).value==='off'?mask:mask|(1<<i),0);
}
function changeVocabulary(){
  const {preferredOperators=[]}=vocabulary();
  $('only').disabled=!preferredOperators.length;
  methodCounts();
  mapping();
  reset();
}
function methodCounts(){
  const {allowedOperators=catalog.operators,preferredOperators=[]}=vocabulary();
  $('opcount').textContent='('+allowedOperators.length+tr(' erlaubt, ',' allowed, ')+preferredOperators.length+tr(' bevorzugt)',' preferred)');
  $('amount').textContent='('+selectedIds().length+tr(' von ',' of ')+familyCount()+tr(' markiert)',' selected)');
}
function installVocabulary(){
  const symbols={ADD:'Addition +',SUBTRACT:'Subtraktion −',MULTIPLY:'Produkt ×',DIVIDE:'Division ÷',
    POWER:'Potenz',SIN:'Sinus',COS:'Kosinus',TAN:'Tangens',TANH:'tanh',ATAN:'Arkustangens',SIGN:'Vorzeichen',
    EXP:'Exponentialfunktion',LOG:'Logarithmus',ABS:'Betrag',SQRT:'Wurzel'};
  for(const name of catalog.operators){
    const select=document.createElement('select'),label=document.createElement('label');
    select.id='operator_'+name;
    select.add(new Option('Erlaubt','allow'));
    select.add(new Option('Bevorzugt','prefer'));
    select.add(new Option('Aus','off'));
    select.onchange=changeVocabulary;
    label.append(symbols[name]||name,select);
    $('ops').append(label);
  }
  for(const name of catalog.constants){
    const box=document.createElement('input'),label=document.createElement('label');
    box.id='constant_'+name;
    box.checked=true;
    box.type='checkbox';
    box.onchange=changeVocabulary;
    label.className='check';
    label.append(box,({PI:'π',E:'e',SQRT_TWO:'√2'})[name]||name);
    $('constants').append(label);
  }
  $('erbench').onclick=()=>{
    for(const k of catalog.operators){
      if($('operator_'+k).value==='off')continue;
      if(catalog.erbenchPreset.includes(k))$('operator_'+k).value='prefer';
      else if($('operator_'+k).value==='prefer')$('operator_'+k).value='allow';
    }
    changeVocabulary();
  };
  $('only').onclick=()=>{
    for(const k of catalog.operators){
      if($('operator_'+k).value!=='prefer')$('operator_'+k).value='off';
    }
    changeVocabulary();
  };
  $('unlimited').onclick=()=>{
    for(const k of catalog.operators)$('operator_'+k).value='allow';
    changeVocabulary();
  };
  changeVocabulary();
}

function jobText(data){
  const cpuMillis=$('cpu').valueAsNumber;
  if(!Number.isInteger(cpuMillis)||cpuMillis<1||cpuMillis>2000)throw Error('Bitte eine ganze Zahl von 1 bis 2.000 Millisekunden wählen.');
  if([...rows.values()].filter(r=>r.phase==='PROVIDER'&&r.select.value==='ENABLED').length>16)throw Error('Maximal 16 Kandidatenanbieter dürfen gleichzeitig auf „Ein“ stehen.');
  const body=JSON.stringify({profile:profile().name,overrides:modifications(),cpuMillis,positiveRealReciprocals:$('domain').checked,data,...vocabulary()},null,2);
  if(new Blob([body]).size>524288)throw Error('Die Anfrage überschreitet das Limit von 512 KiB.');
  return body;
}
