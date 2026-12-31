// Build an inert, printable document. Every numeric view, including the
// firmware simulation, uses the same explicit list of disclosed groups.
const CalibrationReport = (() => {
  'use strict';
  const styles=`
    *{box-sizing:border-box}
    body{margin:0 auto;max-width:60rem;padding:2rem;color:#153538;background:#fff;
         font:1rem/1.48 system-ui,sans-serif;font-variant-numeric:tabular-nums}
    header{border-top:5px solid #006c61;padding-top:.7rem}
    h1,h2{line-height:1.18;letter-spacing:-.02em;break-after:avoid}
    h1{font-size:2rem;margin:.5rem 0}h2{font-size:1.27rem;margin:1.6rem 0 .45rem}
    small{color:#006c61;font-weight:650;letter-spacing:.04em}
    p{margin:.5rem 0;overflow-wrap:anywhere}code{display:block;color:#154564;overflow-wrap:anywhere}
    .note,figcaption{font-size:.88em;color:#3e5759}
    a{color:#154564;text-underline-offset:.14em}
    .highlight{border-left:4px solid #007465;padding:.35rem 1rem;margin:1rem 0;background:#f0f7f5}
    .warning{border-left:4px solid #b65b14;padding:.2rem .7rem;color:#774212}
    .table{overflow-x:auto}table{border-collapse:collapse;font-size:.86em;width:100%}
    th,td{padding:.44rem .5rem;text-align:right;border-bottom:1px solid #cfdddb;vertical-align:top}
    th{background:#edf4f3;font-weight:650}th:first-child,td:first-child{text-align:left}
    td{white-space:nowrap}td:first-child{white-space:normal}
    .chosen{color:#005c53;font-weight:700;border-left:3px solid #007465}
    figure{margin:1rem 0}svg{width:100%;height:auto;display:block}
    tr,figure,.highlight{break-inside:avoid}
    @media(max-width:620px){body{padding:1rem;font-size:.95rem}th,td{padding:.3rem}}
    @page{size:A4;margin:14mm}
    @media print{
      body{padding:0;font:10pt/1.36 system-ui,sans-serif;margin:0}
      .table{overflow:visible}table{font-size:8.5pt;table-layout:fixed}th,td{padding:3pt;overflow-wrap:anywhere}
      td{white-space:normal}th:first-child{width:22%}thead{display:table-header-group}
      h1{font-size:21pt}h2{font-size:14pt;margin:12pt 0 5pt}
      .appendix{break-before:page;margin-top:0}
    }`;

  function graph(doc,model,groups,tr,fmt) {
    const svg=doc.createElementNS('http://www.w3.org/2000/svg','svg');
    svg.setAttribute('viewBox','0 0 876 420');
    svg.setAttribute('role','img');
    svg.setAttribute('font-size','15');
    svg.setAttribute('fill','#233f47');
    function draw(tag,attrs,text) {
      const el=doc.createElementNS(svg.namespaceURI,tag);
      for(const [key,value] of Object.entries(attrs)) el.setAttribute(key,String(value));
      if(text!==undefined) el.textContent=text;
      svg.append(el);
    }
    draw('title',{},tr('Kennlinie und Residuen','Calibration curve and residuals'));
    const {min,max}=model;
    const points=groups.flatMap((g,i)=>g.rows.map(([x,y])=>({x,y,i,e:y-LabCalibration.evaluate(model,x)})))
      .filter(p=>Number.isFinite(p.e));
    const grid=new Set([min,max,...(model.xs||[]),...points.map(p=>p.x)]);
    for(let i=1;i<257;i++) grid.add(min+(max-min)*i/257);
    const line=Array.from(grid).sort((a,b)=>a-b).map(x=>[x,LabCalibration.evaluate(model,x)])
      .filter(([,y])=>Number.isFinite(y));
    const values=[...points.map(p=>p.y),...line.map(p=>p[1])];
    const lo=Math.min(...values),hi=Math.max(...values);
    const X=x=>115+692*((x-min)/(max-min));
    const Y=y=>hi===lo?117:196-158*((y-lo)/(hi-lo));
    const limit=Math.max(0,...points.map(p=>Math.abs(p.e)));
    const R=e=>305-(limit?48*(e/limit):0);
    function ticks(a,b,f,horizontal) {
      // For a large offset, label the difference from the first value.
      const offset=a!==b && Math.abs(b-a)<Math.abs(a)*.001?a:0;
      for(let j=0;j<=(a===b?0:4);j++) {
        const d=(b-a)*j/4,v=f(a)+(f(b)-f(a))*j/4;
        if(!horizontal) draw('line',{x1:110,x2:813,y1:v,y2:v,stroke:'#d6e0e0'});
        draw('text',horizontal?{x:v,y:380,'text-anchor':'middle'}:
          {x:102,y:v+5,'text-anchor':'end'},fmt(offset?d:a+d,5));
      }
      return offset?' − ('+fmt(offset,17)+')':'';
    }
    draw('text',{x:110,y:19,'font-weight':650},'y'+ticks(lo,hi,Y,false));
    draw('text',{x:110,y:239,'font-weight':650},tr('Residuum','Residual'));
    ticks(-limit,limit,R,false);
    draw('line',{x1:110,x2:813,y1:305,y2:305,stroke:'#637b82'});
    draw('text',{x:461,y:409,'text-anchor':'middle'},'x'+ticks(min,max,X,true));
    draw('polyline',{points:line.map(([x,y])=>X(x).toFixed(2)+','+Y(y).toFixed(2)).join(' '),
      fill:'none',stroke:'#214975','stroke-width':2.4});
    for(const {x,y,e,i} of points) {
      const px=X(x);
      for(const py of [Y(y),R(e)]) {
        if(i===0) draw('circle',{cx:px,cy:py,r:3.5,fill:'#007465'});
        if(i===1) draw('rect',{x:px-3.5,y:py-3.5,width:7,height:7,fill:'#bd5207'});
        if(i===2) draw('path',{d:'M'+px+' '+(py-5)+'l5 9h-10z',fill:'#784391'});
      }
    }
    return svg;
  }

  function html(ctx) {
    const {names,fit,selection,options,model,job,firmware,reserved}=ctx;
    const lang=ctx.lang==='en'?'en':'de',tr=(de,en)=>lang==='en'?en:de;
    const title=tr('Kalibrierbericht','Calibration report');
    const doc=document.implementation.createHTMLDocument(title);
    doc.documentElement.lang=lang;
    function add(parent,tag,text,cls) {
      const el=doc.createElement(tag);
      if(text!==undefined) el.textContent=text;
      if(cls) el.className=cls;
      parent.append(el);
      return el;
    }
    add(doc.head,'meta').setAttribute('charset','utf-8');
    const csp=add(doc.head,'meta');
    csp.httpEquiv='Content-Security-Policy';
    csp.content="default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'";
    const viewport=add(doc.head,'meta');
    viewport.name='viewport';viewport.content='width=device-width, initial-scale=1';
    add(doc.head,'style',styles);
    const page=add(doc.body,'main');
    const p=(s,cls)=>add(page,'p',s,cls);
    const h=s=>add(page,'h2',s);
    const fmt=(n,digits=7)=>Number.isFinite(n)?
      String(+n.toPrecision(digits)).replace('.',lang==='de'?',':'.'):'–';
    const raw=n=>String(n).replace('.',lang==='de'?',':'.');
    function table(headers) {
      const t=add(add(page,'div',undefined,'table'),'table');
      const head=add(add(t,'thead'),'tr');
      for(const s of headers) add(head,'th',s).scope='col';
      const body=add(t,'tbody');
      return (values,highlight=false)=>{
        const row=add(body,'tr',undefined,highlight?'chosen':'');
        for(const v of values) add(row,'td',v);
      };
    }
    const modelName=m=>({
      affine:tr('Gerade','Affine'),quadratic:tr('Parabel','Quadratic'),
      weightedAffine:tr('Gewichtete Gerade','Weighted affine'),
      weightedQuadratic:tr('Gewichtete Parabel','Weighted quadratic'),
      linear:tr('Lineare Tabelle','Linear table'),log:tr('Logarithmische Tabelle','Log table'),
      adaptive:tr('Linear in Teilbereichen','Adaptive linear'),adaptiveLog:tr('Logarithmisch in Teilbereichen','Adaptive log'),
      isotonic:tr('Isotone Tabelle','Isotonic table'),blend:tr('Gemischte Tabelle','Blended table')
    })[m.id]||m.id;
    const {absolute=0,relative=0,minY,maxY,positive}=options;
    const bands=absolute>0||relative>0;
    const groups=[{name:tr('Anpassung','Fit'),rows:fit},{name:tr('Auswahl','Selection'),rows:selection}];
    const disclosed=ctx.revealed===true && ctx.test?.length>0;
    if(disclosed) groups.push({name:tr('Abschlusstest','Final test'),rows:ctx.test});
    const header=add(page,'header');
    add(header,'small','REGELSUCHE · FORMELLABOR · '+new Date().toISOString().slice(0,10)+' UTC');
    add(header,'h1',title);
    add(header,'p','x = '+names[0]+'   →   y = '+names[1]);
    const box=add(page,'section',undefined,'highlight');
    add(box,'b',modelName(model)+' · '+raw(model.min)+' ≤ x ≤ '+raw(model.max));
    add(box,'p',bands?tr('Zulässiger absoluter Fehler','Allowed absolute error')+' ≤ '+
      raw(absolute)+' + '+raw(relative)+' × |y|':tr('Kein Toleranzband vorgegeben.','No tolerance specified.'));
    if(!disclosed) add(box,'p',reserved?
      tr('Abschlusstest verdeckt. Ausgeschlossene Zeilen','Final test concealed. Excluded rows')+' · '+reserved:
      tr('Kein unabhängiger Abschlusstest reserviert.','No independent final test reserved.'));
    else if(ctx.shared) add(box,'p',tr('Rohwerte aus dem Abschlusstest kommen auch in den Entwicklungsdaten vor. Dieser Vergleich ist explorativ.',
      'Test inputs overlap with development data. This comparison is exploratory.'),'warning');
    else if(ctx.exploratory) add(box,'p',tr('Der Abschlusstest wurde bereits geöffnet. Dieser Vergleich ist explorativ.',
      'The final test was previously disclosed. This comparison is exploratory.'),'warning');
    else add(box,'p',tr('Abschlusstest für das bei Öffnung gewählte Modell.','Final test for the model selected at disclosure.'));
    h(tr('Fehler in der Einheit von y','Errors in units of y'));
    const labels=[tr('Gruppe','Group'),tr('Gültig','Valid'),tr('Fehlend','Missing'),'RMSE','MAE',
      'Maximum',tr('Außerhalb Toleranz','Over limit')];
    const groupRow=table(labels);
    for(const g of groups) {
      const v=LabCalibration.metrics(model,g.rows,options);
      groupRow([g.name,v?.n??0,v?.missing??0,fmt(v?.rmse),fmt(v?.mae),fmt(v?.max),v?.violations??'–']);
    }
    p(tr('RMSE ist der quadratische Mittelwert der Fehler. MAE und Maximum beziehen sich auf die absoluten Fehler. Fehlende Vorhersagen bleiben aus der Wertung.',
      'RMSE is the root mean square error. MAE and maximum use absolute errors. Missing predictions are excluded from the statistics.'),'note');
    const fig=add(page,'figure');
    fig.append(graph(doc,model,groups,tr,fmt));
    add(fig,'figcaption',groups.map((g,i)=>['● ','■ ','▲ '][i]+g.name).join('   ·   ')+
      tr('   ·   Linie für die gewählte Kennlinie. Gezeigt werden Messwerte mit gültiger Vorhersage.',
        '   ·   Line for the selected curve. Only observations with valid predictions are shown.'));
    p(tr('Ein positives Residuum bedeutet, dass der Messwert über der Vorhersage liegt. Längere Folgen mit gleichem Vorzeichen können auf eine systematische Abweichung hinweisen.',
      'A positive residual means that the observation exceeds the prediction. Long runs of the same sign can indicate systematic error.'));
    p(tr('Dieser Bericht ist kein Kalibrierschein.','This report is not a calibration certificate.'),'note');
    if(ctx.chamber===true) {
      const source=p(tr('Daten von ','Data by ')+'Janne Erik Torvela, University of Oulu · ','note');
      add(source,'a','nested_chamber_calibrate').href=
        'https://github.com/JTorvela/nested_chamber_calibrate/tree/5d4454c31f01f53b00e375eccb74f92336bc7df6';
      source.append(' · g0.ID0 '+tr('(gemittelt und umsortiert)','(averaged and reordered)')+' · ');
      add(source,'a','CC BY 4.0').href='https://creativecommons.org/licenses/by/4.0/';
    }
    h(tr('Modellwahl','Model selection')).className='appendix';
    const automatic=job.models[job.selected];
    if(automatic) p(tr('Automatische Wahl','Automatic choice')+' · '+modelName(automatic));
    if(job.crossValidated) p(tr('Die Wertung umfasst separate Auswahlwerte und verdeckte Anpassungsstufen.',
      'Scoring includes selection rows and held-out fit levels.'));
    const basis=job.crossValidated?tr('Wertung','Scoring'):tr('Auswahl','Selection');
    const comparison=table([tr('Modell','Model'),tr('Größe','Size'),tr('Anpassung','Fit')+' RMSE',
      basis+' RMSE',basis+tr(' über Grenze',' over limit'),tr('Status','Status')]);
    const reasons={disabled:tr('Deaktiviert','Disabled'),bounds:tr('Wertebereich','Bounds'),
      monotone:tr('Monotonie','Monotonicity'),numeric:tr('Numerik','Arithmetic')};
    for(const m of job.models) {
      const active=m.id===model.id;
      const evidence=job.crossValidated?m.validation:m.selection;
      comparison([modelName(m),m.complexity,fmt(m.fit?.rmse),fmt(evidence?.rmse),evidence?.violations??'–',
        active?tr('Gewählt','Selected'):m.valid?tr('Zulässig','Eligible'):reasons[m.reason]||'–'],active);
    }
    p(tr('Größe zählt Koeffizienten oder zwei Zahlen pro Stützstelle plus eins bei logarithmischer Interpolation. Die Zulassung bezieht sich auf Modell- und Bereichsvorgaben.',
      'Size counts coefficients or two numbers per knot plus one for log interpolation. Eligibility reflects model and range constraints.'),'note');
    const direction={up:tr('nicht fallend','nondecreasing'),down:tr('nicht steigend','nonincreasing'),
      none:tr('frei','unconstrained')};
    const lower=Math.max(positive?0:-Infinity,minY??-Infinity);
    p([tr('Richtung','Direction')+' · '+direction[job.monotone]+
        (options.monotone==='auto'?tr(' (automatisch)',' (automatic)'):''),
      (Number.isFinite(lower)?raw(lower):'−∞')+' ≤ y ≤ '+(Number.isFinite(maxY)?raw(maxY):'∞'),
      tr('Zeitgrenze','Time limit')+' '+(options.cpuMillis??1500)+' ms'].join('   ·   '));
    const notices={
      'no-validation':tr('Die Modellwahl beruht allein auf der Anpassung.','Selection used fitting errors alone.'),
      'outside-selection':tr('Auswahlwerte außerhalb des Bereichs fehlen in der Wertung.','Out-of-range selection rows were excluded.'),
      'shared-inputs':tr('Einige Eingaben liegen in beiden Entwicklungsgruppen vor.','The development groups share some inputs.'),
      repetitions:tr('Die Anpassung enthält Wiederholungen.','The fit includes repeated inputs.'),
      timeout:tr('Die Suche erreichte die Zeitgrenze.','The search reached its time limit.')
    };
    for(const key of job.warnings) if(notices[key]) p(notices[key],'warning');

    h(tr('Übertragung in die Firmware','Firmware assessment'));
    const {target,mode}=firmware||{};
    const targetName={arduino:'Arduino',esp32:'ESP32',stm32:'STM32'}[target]||'Arduino';
    p(targetName+' · '+(mode==='fixed'?tr('Festkomma','Fixed point'):tr('Gleitkomma','Floating point')+' · binary32'));
    try {
      const runs=groups.map(g=>LabFirmware.analyze(model,g.rows,{target,mode,absolute,relative}));
      const ref=runs[0];
      p([tr('Parameter','Parameters')+' ≈ '+ref.bytes+' B',
        tr('Rechenoperationen','Arithmetic operations')+' ≈ '+ref.operations,
        tr('Suchvergleiche','Search comparisons')+' ≤ '+ref.comparisons,
        tr('Transzendente Funktionen','Transcendental calls')+' ≤ '+ref.transcendentals].join(' · '));
      if(ref.xStep!==null) p(tr('Schrittweiten','Step sizes')+' · x = '+raw(ref.xStep)+' · y = '+raw(ref.yStep));
      const fwRow=table([labels[0],labels[1],labels[2],'RMSE',tr('Max. Differenz','Max. deviation'),
        tr('Prüfpunkte','Probes'),labels[6]]);
      runs.forEach((v,i)=>fwRow([groups[i].name,v.n,v.missing,fmt(v.rmse),fmt(v.maxDrift),
        (v.probes-v.probeFailures)+' / '+v.probes,v.violations??'–']));
      if(runs.some(v=>v.probeFailures)) p(tr('Einige numerische Prüfpunkte sind fehlgeschlagen.',
        'Some arithmetic probes failed.'),'warning');
    } catch {
      p(tr('Für diese Darstellung ist keine Firmwareanalyse verfügbar.',
        'Firmware analysis is unavailable for this representation.'),'warning');
    }
    p(tr('Die maximale Differenz bezieht sich auf den Vergleich der simulierten Zielarithmetik mit der Kennlinie an einzelnen Prüfpunkten. Die Prüfung des kompilierten Codes und der Hardware bleibt erforderlich.',
      'Maximum deviation compares simulated target arithmetic with the curve at discrete probes. The compiled code and hardware still require testing.'),'note');
    if(job.next.length) {
      h(tr('Vorschläge für weitere Messungen','Suggested measurements'));
      const nextRow=table(['x',tr('Breite der Lücke','Gap width'),tr('Spannweite der Prognosen','Prediction spread'),tr('Priorität','Priority')]);
      for(const v of job.next) nextRow([raw(v.x),fmt(v.gap),fmt(v.spread),fmt(v.score)]);
      p(tr('Die Vorschläge verwenden Anpassung und Auswahl. Vorab die Erreichbarkeit am Prüfstand klären.',
        'Suggestions use fit and selection data. Confirm feasibility on the test stand.'),'note');
    }

    h(tr('Rechenvorschrift','Calculation')).className='appendix';
    p(tr('Die folgenden Werte gelten innerhalb der angegebenen x-Grenzen.',
      'Use these parameters only within the stated x range.'));
    if(model.kind==='poly') {
      add(page,'code','z = (x − ('+raw(model.center)+')) / '+raw(model.scale));
      add(page,'code','ŷ = '+model.coeff.map((c,i)=>'('+raw(c)+')'+['',' × z',' × z²'][i]).join(' + '));
    } else {
      p(model.kind==='log'?tr('Zwischen positiven Stützstellen wird ln(ŷ) linear interpoliert und anschließend zurückgerechnet. Sonst wird ŷ linear interpoliert.',
        'Interpolate ln(ŷ) linearly between positive knots and exponentiate. Otherwise interpolate ŷ linearly.'):
        tr('Zwischen den Stützstellen wird ŷ linear interpoliert.','Interpolate ŷ linearly between adjacent knots.'));
      const knot=table(['#','x','ŷ']);
      model.xs.forEach((v,i)=>knot([i+1,raw(v),raw(model.ys[i])]));
    }
    h(tr('Messwerte und Residuen','Measurements and residuals'));
    p(tr('Residuum = Messwert − Vorhersage. Nummerierung je Gruppe. Die Grenzprüfung erfolgt vor der Rundung für die Anzeige.',
      'Residual = observation − prediction. Rows are numbered within each group. Limits are checked before display rounding.'),'note');
    const detail=table([labels[0],'#','x','y','ŷ',tr('Residuum','Residual'),tr('Grenze','Limit'),tr('Im Band','Within')]);
    for(const g of groups) g.rows.forEach(([x,y],i)=>{
      const estimate=LabCalibration.evaluate(model,x),error=y-estimate,band=absolute+relative*Math.abs(y);
      const verdict=!bands||!Number.isFinite(error)?'–':Math.abs(error)<=band?tr('Ja','Yes'):tr('Nein','No');
      detail([g.name,i+1,raw(x),raw(y),fmt(estimate,10),fmt(error),bands?fmt(band):'–',verdict]);
    });
    return '<!doctype html>\n'+doc.documentElement.outerHTML;
  }
  return Object.freeze({html,graph});
})();
