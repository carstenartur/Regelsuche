// An independent one-input experiment. Never pass the final rows to train().
const SensorLab=(()=>{
  'use strict';
  let experiment=null;
  const C=LabCalibration;
  const fmt=(n,d=6)=>Number.isFinite(n)?String(+n.toPrecision(d)).replace('.',tr(',','.')):'–';
  const name=m=>({
    affine:tr('Gerade','Affine'),quadratic:tr('Parabel','Quadratic'),
    weightedAffine:tr('Gewichtete Gerade','Weighted affine'),
    weightedQuadratic:tr('Gewichtete Parabel','Weighted quadratic'),
    linear:tr('Lineare Tabelle','Linear table'),log:tr('Logarithmische Tabelle','Log table'),
    adaptive:tr('Linear in Teilbereichen','Adaptive linear'),
    adaptiveLog:tr('Logarithmisch in Teilbereichen','Adaptive log'),
    isotonic:tr('Isotone Tabelle','Isotonic table'),blend:tr('Gemischte Tabelle','Blended table')
  })[m.id]||m.id;
  const firmware=()=>({target:$('calTarget').value,mode:$('calMode').value});
  const groups=()=>[experiment.fit,experiment.selection,...(experiment.revealed?[experiment.test]:[])];
  function status(msg,error=false){
    $('calStatus').className=error?'error':'calHint';
    $('calStatus').textContent=msg;
  }
  function reset(){
    experiment=null;
    $('calResult').hidden=true;
    $('calChoice').replaceChildren();
    $('calPlot').replaceChildren();
    for(const id of ['calHeader','calAdapter','calTests'])$(id).onclick=null;
    $('calX').value='';
    $('calTest').textContent='';
    status('');
  }
  function option(key,optional=false){
    const value=$(key).value.trim();
    if(optional&&!value)return null;
    const n=numberValue(value);
    if(!Number.isFinite(n)||Math.abs(n)>1e100||(!optional&&n<0)){
      $(key).focus();
      throw Error(tr('Zahl prüfen. Toleranzen müssen mindestens null sein.',
        'Check the number. Tolerances must be nonnegative.'));
    }
    return n;
  }
  function run(){
    reset();
    try{
      if(pending||!src)throw Error(tr('Prüfe zuerst die Messwerte.','Check your readings first.'));
      const indices=[+$('xcol').value,+$('ycol').value];
      if(indices[0]===indices[1])throw Error(tr('Wähle verschiedene Spalten für x und y.','Choose different columns for x and y.'));
      const options={absolute:option('calAbsolute'),relative:option('calRelative')/100,
        stable:$('calStable').checked,positive:$('calPositive').checked,monotone:$('calDirection').value,
        minY:option('calMin',true),maxY:option('calMax',true),cpuMillis:1500};
      if(Math.max(options.minY??-Infinity,options.positive?0:-Infinity)>(options.maxY??Infinity))
        throw Error(tr('Die Ausgabegrenzen widersprechen sich.','Output limits conflict.'));
      const count=trainingCount();
      const rows=numericRows(src.rows.slice(0,count),indices,true);
      const xs=Array.from(new Set(rows.map(r=>r[0]))).sort((a,b)=>a-b);
      if(xs.length<2)throw Error(tr('Mindestens zwei verschiedene Rohwerte außerhalb des Tests nötig.',
        'Provide at least two distinct raw inputs outside the test.'));
      // Keep boundaries for interpolation. Use every fourth interior group for selection.
      const check=new Set(xs.slice(0,-1).filter((_,i)=>i%4===3));
      const fit=[],selection=[];
      for(const row of rows)(check.has(row[0])?selection:fit).push(row);
      const job=C.train(fit,selection,options);
      if(job.selected<0)throw Error(tr('Keine zulässige Kennlinie. Prüfe Richtung und Grenzen.',
        'No eligible curve. Check direction and limits.'));
      experiment={fit,selection,options,job,indices,names:indices.map(i=>src.names[i]),
        reserved:src.rows.length-count,test:[],revealed:false,exploratory:false,
        model:job.models[job.selected],chamber:$('example').value==='chamber'};
      redraw();
    }catch(error){reset();status(LabLocale.error(error.message,lang),true)}
  }
  function reveal(){
    try{
      const ctx=experiment;
      const test=numericRows(src.rows.slice(-ctx.reserved),ctx.indices,true);
      const key=JSON.stringify(test);
      const development=new Set([...ctx.fit,...ctx.selection].map(r=>r[0]));
      ctx.shared=test.some(r=>development.has(r[0]));
      ctx.exploratory=seenTests.has(key)||ctx.shared;
      if(seenTests.size>=16)seenTests.delete(seenTests.values().next().value);
      seenTests.add(key);
      ctx.revealed=true;
      ctx.test=test;
      redraw();
    }catch(error){status(LabLocale.error(error.message,lang),true)}
  }
  function score(s){
    return 'n = '+s.n+' · RMSE '+fmt(s.rmse)+(s.mae===undefined?'':' · MAE '+fmt(s.mae))+' · Max '+fmt(s.max)+
      (s.violations==null?'':tr(' · über Toleranz ',' · over tolerance ')+s.violations)+
      (s.missing?tr(' · außerhalb des Bereichs ',' · outside range ')+s.missing:'');
  }
  function predict(){
    const {model,names}=experiment;
    const y=C.evaluate(model,numberValue($('calX').value));
    $('calY').textContent=!$('calX').value.trim()?'':Number.isFinite(y)?names[1]+' = '+fmt(y,10):
      tr('Gib einen Wert innerhalb des Messbereichs ein.','Enter a value within the measured range.');
  }
  function ranking(){
    const {job,model,selection,fit,options}=experiment;
    const basis=job.crossValidated?'validation':selection.length?'selection':'fit';
    const rows=selection.length?selection:fit;
    const table=$('calRank');
    table.replaceChildren();
    const head=table.createTHead().insertRow();
    for(const text of [tr('Kennlinie','Curve'),'RMSE','Max',tr('Über Limit','Over limit'),'Bytes',tr('Aufwand','Cost')]){
      const cell=node('th',text);cell.scope='col';head.append(cell);
    }
    const body=table.createTBody();
    for(const m of job.models){
      const row=body.insertRow(),s=m[basis];
      if(m===model)row.className='calCurrent';
      const label=node('th',name(m)+(m.xs?' · '+(m.xs.length-1):''));label.scope='row';row.append(label);
      if(!m.valid){
        const reason={bounds:tr('Ausgabegrenze','Output limit'),monotone:tr('Verlauf','Direction'),
          numeric:tr('Zahlenbereich','Numeric range')};
        const cell=row.insertCell();cell.colSpan=5;
        cell.textContent=tr('Ausgeschlossen','Excluded')+' · '+(reason[m.reason]||m.reason);
        continue;
      }
      let bytes='–',cost='–';
      try{
        const a=LabFirmware.analyze(m,rows,{...options,...firmware()});
        bytes=a.bytes;cost=[a.operations,a.comparisons,a.transcendentals].join(' / ');
      }catch{ /* The curve remains usable in double precision. */ }
      for(const v of [fmt(s.rmse,4),fmt(s.max,4),s.violations??'–',bytes,cost])row.insertCell().textContent=v;
    }
    $('calRankHelp').textContent=(job.crossValidated?tr('Kreuzvalidierung und Auswahl','Cross-validation and selection'):selection.length?
      tr('Auswahlwerte','Selection rows'):tr('Nur Anpassungswerte','Fit rows only'))+
      tr(' · Fehler vor Rundung, Anzahl der Segmente beim Tabellennamen. Aufwand und Speicher für ',
        ' · Errors before rounding, segment count next to each table. Cost and storage for ')+
      $('calMode').selectedOptions[0].textContent+'.';
  }
  function deployment(){
    const {model,options}=experiment;
    const settings={...options,...firmware()};
    $('calDownloads').hidden=true;
    for(const id of ['calHeader','calAdapter','calTests'])$(id).onclick=null;
    const box=$('calQuant');
    box.className='calHint';
    try{
      const a=LabFirmware.analyze(model,groups().flat(),settings);
      if(a.probeFailures)throw Error(tr('Nicht darstellbare Werte im Messbereich.','Values not representable within range.'));
      const code=LabFirmware.generate(model,settings);
      box.textContent=tr('Sichtbare Messwerte nach Rundung','Visible observations after rounding')+
        ' · '+score({...a,max:a.maxError})+
        tr('. Größte Abweichung zur ungerundeten Kennlinie an ','. Largest difference from the original over ')+
        a.probes+tr(' Prüfpunkten',' probes')+' · '+fmt(a.maxDrift)+
        (a.mode==='fixed'?tr('. Schrittweite x / y ','. Step x / y ')+fmt(a.xStep)+' / '+fmt(a.yStep):'')+
        tr('. Grenzen und Verlauf nach Rundung auf der Platine nachprüfen.',
          '. Recheck limits and direction on the board after rounding.');
      if(a.violations||a.missing)box.className='calWarning';
      $('calDownloads').hidden=false;
      for(const [id,file,content] of [['calHeader','calibration.h',code.header],
        ['calAdapter','calibration_adapter.h',code.adapter],['calTests','calibration_test.c',code.tests]]){
        $(id).onclick=()=>save(file,content,'text/plain');
      }
    }catch(error){box.className='error';box.textContent=error.message}
  }
  function redraw(){
    if(!experiment)return;
    const {fit,selection,model,names,job,options,test,reserved,exploratory,revealed,shared}=experiment;
    $('calResult').hidden=false;
    const best=job.models[job.selected],dir={none:tr('frei','unrestricted'),up:tr('steigend','nondecreasing'),down:tr('fallend','nonincreasing')};
    const messages=[fit.length+tr(' Anpassung',' fit'),selection.length+tr(' Auswahl',' selection'),
      reserved+tr(' Abschlusstest',' final test'),dir[job.monotone]];
    if(!selection.length)messages.push(tr('Weniger als fünf verschiedene Rohwerte. Auswahl nach Anpassungsfehler.',
      'Fewer than five distinct inputs. Choice based on fit errors.'));
    if(job.timedOut)messages.push(tr('Zeitlimit erreicht. Vergleich unvollständig.','Timeout. Comparison incomplete.'));
    if(job.crossValidated)messages.push(tr('Kreuzvalidierung und Auswahl','Cross-validation and selection'));
    else if(options.stable)messages.push(tr('Kreuzvalidierung nicht verfügbar','Cross-validation unavailable'));
    status(messages.join(' · '));
    $('calBest').textContent=name(best);
    $('calBasis').textContent=job.crossValidated?tr('Kreuzvalidierung + Auswahl · RMSE','Cross-validation + selection · RMSE'):selection.length?tr('Auswahl · RMSE','Selection · RMSE'):tr('Anpassung · RMSE','Fit · RMSE');
    $('calScore').textContent=fmt((best.validation||best.selection||best.fit).rmse);
    const select=$('calChoice');select.replaceChildren();
    job.models.forEach((m,i)=>{if(m.valid)select.add(new Option(name(m)+(m===best?' · Auto':''),i,false,m===model))});
    $('calFormula').textContent=(model.kind==='poly'?
      'z = (x − ('+model.center+')) / '+model.scale+'\ny = '+model.coeff.map((v,i)=>'('+v+')'+['',' z',' z²'][i]).join(' + '):
      name(model)+' · '+model.xs.length+tr(' Stützstellen im Bericht',' knots in report'))+
      '\n'+fmt(model.min,12)+' ≤ x ≤ '+fmt(model.max,12);
    $('calReveal').hidden=!reserved||revealed;
    const note=$('calTest');
    note.className=exploratory?'calWarning':'calHint';
    note.textContent=revealed?tr('Abschlusstest','Final test')+' · '+score(C.metrics(model,test,options))+
      (shared?tr('. Rohwerte kommen auch in den Entwicklungsdaten vor.','. Some raw inputs also appear in development.'):'')+
      (exploratory?tr(' Explorativ. Für eine unabhängige Prüfung neue Messwerte verwenden.',
        ' Exploratory. Use fresh readings for independent verification.'):''):
      reserved?tr('Testwerte bleiben bis zum Öffnen aus Diagramm und Exporten ausgeschlossen.',
        'Test rows are excluded from the chart and exports until opened.'):
      tr('Kein Abschlusstest reserviert.','No final test reserved.');
    $('calPlot').replaceChildren(CalibrationReport.graph(document,model,groups().map(rows=>({rows})),tr,fmt));
    $('calCaption').textContent='x = '+names[0]+' · y = '+names[1]+tr(' · ● Anpassung · ■ Auswahl',' · ● Fit · ■ Selection')+
      (revealed?tr(' · ▲ Abschlusstest',' · ▲ Final test'):'')+tr(' · Residuum = Messwert − Vorhersage',' · Residual = reading − prediction');
    $('calXName').textContent=names[0];
    predict();
    $('calNext').replaceChildren(...job.next.map(v=>node('li','x = '+fmt(v.x,12)+tr(' · Lücke ',' · gap ')+fmt(v.gap)+
      tr(' · Streuung ',' · spread ')+fmt(v.spread))));
    ranking();deployment();
  }
  function example(){
    $('calForm').reset();
    $('calAbsolute').value=tr('0,05','0.05');
    $('calDirection').value='none';
    run();
  }
  function csv(){
    const rows=['partition,x,y,prediction,residual'];
    groups().forEach((group,i)=>{
      for(const [x,y] of group){
        const v=C.evaluate(experiment.model,x);
        rows.push([['fit','selection','test'][i],x,y,Number.isFinite(v)?v:'',Number.isFinite(v)?y-v:''].join(','));
      }
    });
    save('calibration.csv',rows.join('\r\n')+'\r\n','text/csv');
  }
  $('calForm').oninput=reset;
  $('calForm').onsubmit=e=>{e.preventDefault();run()};
  $('calReveal').onclick=reveal;
  $('calChoice').onchange=()=>{
    if(experiment.revealed)experiment.exploratory=true;
    experiment.model=experiment.job.models[+$('calChoice').value];
    redraw();
  };
  $('calCSV').onclick=csv;
  $('calX').oninput=predict;
  $('calReport').onclick=()=>save('calibration-report.html',
    CalibrationReport.html({...experiment,lang,firmware:firmware()}),'text/html');
  $('calTarget').onchange=$('calMode').onchange=()=>{ranking();deployment()};
  return Object.freeze({run,reset,redraw,example});
})();
