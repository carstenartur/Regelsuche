// Curated experiments run entirely on this device. The NIST observations are in source order.
examples.cooling='t [min];T [°C]\n'+Array.from({length:61},(_,i)=>i+';'+(20+60*Math.exp(-i/30))).join('\n');
examples.oscillation='t [s];U [V]\n'+Array.from({length:80},(_,i)=>i/20+';'+(3+2*Math.sin(4*i/20+.4))).join('\n');
examples.repeats='x [V];y [V]\n'+Array.from({length:60},(_,i)=>{
  const x=Math.floor(i/3)/4;
  return x+';'+(2*x+0.1+[-.02,.03,-.01][i%3]).toFixed(3);
}).join('\n');
// J. Norris, NIST StRD, Calibration of Ozone Monitors. Swap original y,x columns for the lab.
examples.norris='x;y\n'+[
  [0.2,0.1],[337.4,338.8],[118.2,118.1],[884.6,888.0],[10.1,9.2],[226.5,228.1],
  [666.3,668.5],[996.3,998.5],[448.6,449.1],[777,778.9],[558.2,559.2],[0.4,0.3],
  [0.6,0.1],[775.5,778.1],[666.9,668.8],[338,339.3],[447.5,448.9],[11.6,10.8],
  [556,557.7],[228.1,228.3],[995.8,998],[887.6,888.8],[120.2,119.6],[0.3,0.3],
  [0.3,0.6],[556.8,557.6],[339.1,339.3],[887.2,888],[999,998.5],[779,778.9],
  [11.1,10.2],[118.3,117.6],[229.2,228.9],[669.1,668.4],[448.9,449.2],[0.5,0.2]
].map(r=>r.join(';')).join('\n');

// Derived from Torvela, University of Oulu, CC BY 4.0. See calibration-study/data.
// Reserve four interior plateaus at the end so neither endpoint is lost.
examples.chamber='DS18B20 [°C];TMP1 [°C]\n'+[
  [-39.5854250000,-40.0872911950],
  [-30.5827000000,-30.9736916675],
  [-24.7586000000,-25.0839054575],
  [-15.1044750000,-15.3287225675],
  [-10.2727000000,-10.4217568750],
  [-7.3528000000,-7.4794566600],
  [-5.4225250000,-5.5248903150],
  [-1.0083000000,-1.0615872275],
  [-0.2173500000,-0.2748316650],
  [0.7847250000,0.7480553000],
  [2.9434000000,2.9275092550],
  [7.4055000000,7.4008715150],
  [10.3643500000,10.3785359225],
  [15.3583250000,15.4034581575],
  [21.3427250000,21.4386184925],
  [31.2660000000,31.3682621775],
  [41.2196500000,41.3483502075],
  [-19.9347750000,-20.2268428125],
  [-3.4700500000,-3.5652635725],
  [4.9461000000,4.9318293750],
  [26.3147500000,26.4237357150]
].map(r=>r.join(';')).join('\n');

const gallery={
  chamber:['DS18B20 · 21 Mittelwerte aus der Klimakammer. Vier innere Temperaturstufen stehen am Ende für den Test bereit.',
    'DS18B20 · 21 chamber averages. Four interior temperatures are placed last for testing.'],
  cooling:['Simulation · Vergleiche die kubische Näherung im Schnellvergleich mit der freien Suche. Welche Kurve nähert sich langfristig 20 °C?',
    'Simulation · Compare the quick cubic fit with discovery. Which curve tends to 20 °C over time?'],
  oscillation:['Simulation · Schätze Frequenz und Phase. Prüfe, wie gut die Formel die letzten Schwingungen vorhersagt.',
    'Simulation · Estimate frequency and phase. Check how well the expression predicts the last cycles.'],
  repeats:['Simulation · Drei Messungen pro Spannung. Öffne die Fehleranalyse und prüfe Wiederholbarkeit und Toleranz.',
    'Simulation · Three readings per voltage. Open diagnostics to inspect repeatability and tolerance.'],
  norris:['Messdaten · 36 Beobachtungen zur Kalibrierung von Ozonmessgeräten. Vergleiche einfache und komplexe Modelle. Der NIST-Referenzfit verwendet alle Zeilen.',
    'Observed data · 36 ozone monitor calibration observations. Compare simple and complex models. The NIST reference fits all rows.'],
  sensor:['Simulation · Temperatur aus einer Sensorspannung vorhersagen.', 'Simulation · Predict temperature from sensor voltage.'],
  power:['Simulation · Wie hängen Spannung, Strom und Leistung zusammen?', 'Simulation · How are voltage, current and power related?']
};
function sampleNote(){
  const code=$('example').value;
  $('sampleNote').textContent=gallery[code]?.[lang==='en'?1:0]||'';
  $('chamberSource').hidden=code!=='chamber';
  $('sampleSource').hidden=code!=='norris';
  for(const button of document.querySelectorAll('[data-sample]'))button.setAttribute('aria-pressed',String(button.dataset.sample===code));
}
let gallerySettings;
function selectExample(){
  const code=$('example').value;
  sampleNote();
  const controls=['engine','blind','block','tolerance','uncertainty'].map($);
  const property=el=>el.type==='checkbox'?'checked':'value';
  if(!['cooling','oscillation','repeats','norris','chamber'].includes(code)){
    if(gallerySettings){
      controls.forEach((el,i)=>el[property(el)]=gallerySettings[i]);
      gallerySettings=null;
      switchEngine();
    }
    return;
  }
  gallerySettings??=controls.map(el=>el[property(el)]);
  $('engine').value='discovery';
  $('blind').checked=true;
  $('block').checked=false;
  $('tolerance').value=code==='cooling'?'0.5':code==='repeats'?'0.05':'';
  $('uncertainty').value=code==='repeats'?'0.01':'';
  switchEngine();
}
function toggleLanguage(code){
  lang=code==='en'?'en':'de';
  $('locale').value=lang;
  LabLocale.apply(lang);
  sampleNote();
  const values=$('extras').querySelectorAll('strong');
  if(values.length)values[0].textContent=tr('Weitere Eingaben für die Suche','Additional search inputs');
  if(src)$('size').textContent=src.rows.length+' × '+src.names.length+(src.header?tr(' · mit Kopf',' · header'):'');
  if($('example').value!=='custom')$('source').textContent=tr('Beispieldaten','Sample data');
  methodCounts();
  filterMethods();exportSummary();
  SensorLab.redraw();
  if(current){
    const comparison=$('compareWith').value;
    const queries=[...$('predict').querySelectorAll('input')].map(e=>e.value);
    showModel(current[1]);
    $('compareWith').value=comparison;
    draw(residuals);
    [...$('predict').querySelectorAll('input')].forEach((el,i)=>el.value=queries[i]||'');
    $('state').textContent=session.imported?tr('Projekt geladen.','Project loaded.'):
      current[0].length+tr(' Messungen ausgewertet.',' observations evaluated.');
  }
}
function installGallery(){
  $('locale').onchange=()=>toggleLanguage($('locale').value);
  for(const button of document.querySelectorAll('[data-sample]')){
    button.onclick=()=>{
      if(active)active();
      swap('local');
      $('example').value=button.dataset.sample;
      choose();
    };
  }
  const route=location.hash.slice(1).split('/');
  if(route[0]==='en')toggleLanguage('en');
  const code=route.at(-1)==='calibration'?'chamber':route.at(-1);
  if(Object.hasOwn(gallery,code))$('example').value=code;
  choose();
}
