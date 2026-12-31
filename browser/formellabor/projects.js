// A project is an editable local data file, not a certificate. Recompute every
// number from bounded expression trees. Never restore predictions or executable UI.
function installProjects() {
  const schema='regelsuche.formellabor/1';
  const limit=5*1024*1024;
  const requireValid=ok=>{
    if(!ok) throw Error(tr('Unvollständiges oder ungültiges Formellabor-Projekt.',
      'Incomplete or invalid Formellabor project.'));
  };
  const integer=(n,max)=>Number.isInteger(n)&&n>=0&&n<=max;
  function shape(obj,keys) {
    requireValid(obj&&typeof obj==='object'&&!Array.isArray(obj)&&
      Object.keys(obj).length===keys.length&&keys.every(k=>Object.hasOwn(obj,k)));
  }
  function capture() {
    const {indices,mask,models,selected,quick,tolerance,uncertainty,revealTest,frozen}=context();
    const compared=$('compareWith').value;
    requireValid(!pending&&models.every(m=>m.portable)&&$('tolerance').validity.valid&&$('uncertainty').validity.valid);
    return {
      schema,text:$('xy').value,head:$('head').value,lang,indices,quick,mask,
      selected:selected.id,revealTest,frozen:frozen?.id??null,
      comparison:compared===''?null:models[+compared].id,
      entries:models.map(({id,name,nameEn,expr})=>({id,name,nameEn:nameEn||name,expr})),
      settings:{
        z:$('zcol').value===''?null:+$('zcol').value,
        extras:Array.from($('extras').querySelectorAll('input:checked'),el=>+el.value),
        blind:$('blind').checked,block:$('block').checked,syntax:$('syntax').value,
        tolerance,uncertainty,residuals,families:Array.from($('familylist').querySelectorAll('input'),b=>b.checked),
        operators:Object.fromEntries(catalog.operators.map(k=>[k,$('operator_'+k).value])),
        constants:catalog.constants.filter(k=>$('constant_'+k).checked),
        profile:$('profile').value,overrides:modifications(),cpuMillis:$('cpu').valueAsNumber
      }
    };
  }
  function validate(doc) {
    shape(doc,['schema','text','head','lang','indices','quick','mask','selected','revealTest','frozen','comparison','entries','settings']);
    const {text,head,quick,mask,indices,entries,settings:s}=doc;
    requireValid(doc.schema===schema&&['de','en'].includes(doc.lang)&&['auto','yes','no'].includes(head));
    requireValid(typeof text==='string'&&text.length<=1048576&&!/[\0\r]/.test(text));
    shape(s,['z','extras','blind','block','syntax','tolerance','uncertainty','residuals','families','operators',
      'constants','profile','overrides','cpuMillis']);
    requireValid([s.blind,s.block,s.residuals,quick,doc.revealTest].every(v=>typeof v==='boolean'));
    requireValid(Array.isArray(s.families)&&s.families.length===labels.length&&s.families.every(v=>typeof v==='boolean'));
    requireValid(typeof s.syntax==='string'&&Object.hasOwn(LabFormula.formats,s.syntax));
    requireValid([s.tolerance,s.uncertainty].every(v=>v===null||Number.isFinite(v)&&v>=0));
    requireValid(integer(s.cpuMillis,2000)&&s.cpuMillis>0&&catalog.profiles.some(p=>p.name===s.profile));
    requireValid(s.overrides&&typeof s.overrides==='object'&&!Array.isArray(s.overrides)&&
      Object.entries(s.overrides).every(([k,v])=>rows.has(k)&&catalog.modes.includes(v)));
    shape(s.operators,catalog.operators);
    requireValid(Object.values(s.operators).every(v=>['allow','off','prefer'].includes(v)));
    requireValid(Array.isArray(s.constants)&&s.constants.length===new Set(s.constants).size&&
      s.constants.every(v=>catalog.constants.includes(v)));

    const source=tableOf(text,head);
    const validColumn=i=>integer(i,source.names.length-1);
    requireValid(Array.isArray(indices)&&indices.length>=2&&indices.length<=17&&indices.every(validColumn));
    requireValid((s.z===null||validColumn(s.z))&&Array.isArray(s.extras)&&s.extras.every(validColumn)&&
      s.extras.every((v,i)=>!i||v>s.extras[i-1]));
    const all=[indices[0],...(s.z===null?[]:[s.z]),...s.extras,indices.at(-1)];
    requireValid(new Set(all).size===all.length);
    const expected=quick?[indices[0],...(s.z===null?[]:[s.z]),indices.at(-1)]:all;
    requireValid(expected.length===indices.length&&indices.every((v,i)=>v===expected[i]));
    const data=source.rows.map(row=>indices.map(i=>numberValue(row.data[i])));
    requireValid(data.every(r=>r.every(v=>Number.isFinite(v)&&Math.abs(v)<=1e100)));
    const count=s.blind?Math.floor(data.length/5):0;
    requireValid(data.length-count>=10&&(!doc.revealTest||count>0));
    const split=quick?data.map((_,i)=>i>=data.length-count?'2':(i+1)%5===0?'1':'0').join(''):
      LabModels.partition(data,count,s.block);
    requireValid(split===mask);

    requireValid(Array.isArray(entries)&&entries.length>=1&&entries.length<=32);
    const clean=entries.map(e=>{
      shape(e,['id','name','nameEn','expr']);
      requireValid(integer(e.id,200)&&(quick?e.id<labels.length:e.id>=100));
      requireValid([e.name,e.nameEn].every(t=>typeof t==='string'&&/^[\p{L}\p{N}][\p{L}\p{N} .·_()/-]{0,99}$/u.test(t)));
      requireValid(typeof e.expr==='string'&&e.expr.length<=8192);
      const tree=LabFormula.parse(e.expr);
      requireValid(LabFormula.size(tree)<=256&&LabFormula.inputs(tree)<indices.length);
      // Exercise the selected renderer before replacing a live project.
      LabFormula.format(tree,s.syntax);
      return {id:e.id,name:e.name,nameEn:e.nameEn,expr:e.expr};
    });
    requireValid(new Set(clean.map(m=>m.id)).size===clean.length);
    const models=LabModels.rank(data,mask,clean,quick);
    requireValid(models.length===clean.length);
    const get=id=>models.find(m=>m.id===id);
    requireValid(get(doc.selected)&&(doc.revealTest?get(doc.frozen):doc.frozen===null));
    requireValid(doc.comparison===null||doc.comparison!==doc.selected&&get(doc.comparison));
    return {data,indices,names:indices.map(i=>source.names[i]),quick,models,mask,
      frozen:get(doc.frozen)??null,revealTest:doc.revealTest,imported:true};
  }
  function restore(doc,ready) {
    gallerySettings=null;
    const s=doc.settings;
    reset();
    if(lang!==doc.lang) toggleLanguage(doc.lang);
    $('head').value=doc.head;$('xy').value=doc.text;
    $('source').textContent=tr('Projektdatei','Project file');
    onSourceChange();
    $('xcol').value=String(ready.indices[0]);$('ycol').value=String(ready.indices.at(-1));
    secondInput(s.z===null?'':String(s.z));extras();
    for(const input of $('extras').querySelectorAll('input')) input.checked=s.extras.includes(+input.value);
    for(const key of ['blind','block']) $(key).checked=s[key];
    for(const key of ['profile','syntax','tolerance','uncertainty']) $(key).value=s[key]??'';
    $('cpu').value=s.cpuMillis;
    // A mathematical domain promise must be made explicitly for this session.
    $('domain').checked=false;
    defaults();
    for(const [k,v] of Object.entries(s.overrides)) rows.get(k).select.value=v;
    filterMethods();
    for(const [k,v] of Object.entries(s.operators)) $('operator_'+k).value=v;
    for(const k of catalog.constants) $('constant_'+k).checked=s.constants.includes(k);
    changeVocabulary();
    updateFamilies(s.families.reduce((mask,on,i)=>on?mask|(1<<i):mask,0));
    $('engine').value=ready.quick?'fit':'discovery';
    switchEngine();swap('local');
    session=ready;
    // A project may have been opened in another session. Treat any already
    // revealed test as exploratory, even if its original model is still selected.
    if(ready.revealTest){markTest();ready.reused=true}
    residuals=s.residuals;
    showModel(ready.models.find(m=>m.id===doc.selected));
    if(doc.comparison!==null) {
      $('compareWith').value=String(ready.models.findIndex(m=>m.id===doc.comparison));
      draw(residuals);
    }
    $('state').textContent=tr(
      'Projekt neu ausgewertet. Anpassung und Herkunft sind ungeprüft. Bereichszusage bei Bedarf erneuern.',
      'Project re-evaluated. Fit and provenance unverified. Reconfirm any domain assumptions.');
  }

  // Draw only the disclosed part of the selected model. A separate static plot
  // avoids serializing the interactive page, source table or tooltip contents.
  function figure(ctx,errors) {
    const {selected:m,data,revealTest}=ctx;
    const points=[];
    for(let i=0;i<data.length;i++){
      if(m.mask[i]==='2'&&!revealTest) continue;
      const estimate=m.pred[i],observed=data[i].at(-1);
      if(!Number.isFinite(estimate)||!Number.isFinite(observed-estimate)) continue;
      points.push({x:data[i].length===2?data[i][0]:i+1,
        y:errors?observed-estimate:observed,z:errors?0:estimate,part:m.mask[i]});
    }
    const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');
    svg.setAttribute('viewBox','0 0 840 332');
    svg.setAttribute('role','img');
    svg.setAttribute('font-family','system-ui, sans-serif');
    svg.setAttribute('font-size','14');
    const draw=(name,attrs,text)=>{
      const el=document.createElementNS(svg.namespaceURI,name);
      for(const [k,v] of Object.entries(attrs)) el.setAttribute(k,String(v));
      if(text!==undefined) el.textContent=text;
      svg.append(el);
    };
    const title=errors?tr('Residuen · Messwert − Vorhersage','Residuals · Observed − predicted'):
      tr('Messwerte und Vorhersagen','Observations and predictions');
    draw('title',{},title);
    draw('rect',{width:840,height:332,fill:'white'});
    draw('text',{x:14,y:22,'font-weight':600,fill:'#143f44'},title);
    const domain=values=>{
      const scale=Math.max(...values.map(Math.abs))||1;
      const scaled=values.map(v=>v/scale),lo=Math.min(...scaled),hi=Math.max(...scaled);
      return {ratio:v=>hi===lo ? 0.5 : (v/scale-lo)/(hi-lo),tick:p=>scale*((1-p)*lo+p*hi)};
    };
    const x=domain(points.map(p=>p.x)),y=domain(points.flatMap(p=>[p.y,p.z]));
    const X=v=>99+710*x.ratio(v),Y=v=>240-192*y.ratio(v);
    const fmt=v=>String(Number(v.toPrecision(4))).replace('.',lang==='de'?',':'.');
    for(let j=0;j<=4;j++){
      const tx=x.tick(j/4),ty=y.tick(j/4);
      if(!j||x.ratio(tx)!==x.ratio(x.tick(0))) draw('text',{x:X(tx),y:263,'text-anchor':'middle'},fmt(tx));
      if(!j||y.ratio(ty)!==y.ratio(y.tick(0))) {
        draw('line',{x1:95,x2:813,y1:Y(ty),y2:Y(ty),stroke:'#d5dfe3'});
        draw('text',{x:87,y:Y(ty)+4,'text-anchor':'end'},fmt(ty));
      }
    }
    if(errors) draw('line',{x1:95,x2:813,y1:Y(0),y2:Y(0),stroke:'#2d4d74'});
    for(const p of points) {
      const px=X(p.x).toFixed(2),py=Y(p.y).toFixed(2);
      draw('circle',{cx:px,cy:py,r:3.5,fill:['#14776b','#b05408','#85468f'][+p.part]});
      if(!errors) draw('rect',{x:(+px-4).toFixed(2),y:(Y(p.z)-1).toFixed(2),width:8,height:2,fill:'#153080'});
    }
    draw('text',{x:453,y:288,'text-anchor':'middle'},data[0].length===2?'x0':tr('Messzeile','Row number'));
    const legend=[tr('Anpassung','Fit'),tr('Auswahl','Selection'),tr('Abschlusstest','Final test'),tr('Vorhersage','Prediction')];
    legend.forEach((label,i)=>{
      if((i===2&&!revealTest)||(i===3&&errors)) return;
      draw('text',{x:99+183*i,y:318,fill:['#14776b','#a84c00','#85468f','#153080'][i]},(i===3?'━ ':'● ')+label);
    });
    return svg;
  }
  function report(ctx) {
    const {names,data,selected,models,mask,revealTest,frozen,imported,quick}=ctx;
    const doc=document.implementation.createHTMLDocument('Regelsuche · Formellabor');
    doc.documentElement.lang=lang;
    const add=(parent,tag,text)=>{
      const el=doc.createElement(tag);
      if(text!==undefined) el.textContent=text;
      parent.append(el);
      return el;
    };
    add(doc.head,'meta').setAttribute('charset','utf-8');
    const policy=add(doc.head,'meta');
    policy.httpEquiv='Content-Security-Policy';
    policy.content="default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'";
    const viewport=add(doc.head,'meta');
    viewport.name='viewport';viewport.content='width=device-width, initial-scale=1';
    add(doc.head,'style',`
      body{max-width:54rem;margin:2rem auto;padding:0 1rem;color:#153538;font:1rem/1.5 system-ui,sans-serif}
      h1,h2{line-height:1.2;break-after:avoid}h2{font-size:1.2rem;margin-top:1.6rem}
      b,dt{font-weight:600}dd{margin:0 0 .7rem}p,dd,td,code,h1,h2{overflow-wrap:anywhere}
      table{border-collapse:collapse;width:100%;font-size:.87rem;table-layout:fixed}
      th,td{text-align:right;border-bottom:1px solid #ccd8d8;padding:.5rem .3rem;vertical-align:top}
      th:first-child,td:first-child{width:53%;text-align:left}
      tr,svg{break-inside:avoid}svg{width:100%;height:auto;display:block;margin:1rem 0}
      code{display:block;color:#154865}section{border-left:3px solid #15776b;padding-left:1rem}
      @page{margin:15mm}@media print{body{margin:0;padding:0;font-size:10pt}table{font-size:9pt}}
    `);
    const main=add(doc.body,'main');
    const p=text=>add(main,'p',text);
    const title=text=>add(main,'h2',text);
    const number=v=>Number.isFinite(v)?v.toLocaleString(lang==='de'?'de-DE':'en-US',
      {useGrouping:false,maximumSignificantDigits:6}):'–';
    const name=m=>String(models.indexOf(m)+1)+' · '+selectedName(m);
    const method=quick?tr('Modellvergleich','Model comparison'):
      selected.id===200?tr('JVM-Suche','JVM search'):tr('Lokale symbolische Suche','Local symbolic discovery');
    p('Regelsuche · Formellabor · '+new Date().toISOString().slice(0,10)+' UTC');
    add(main,'h1',tr('Modell für ','Model for ')+names.at(-1));
    const section=add(main,'section');
    add(section,'b',method+' · '+name(selected));
    add(section,'code','y ≈ '+LabFormula.format(selected.tree,'text'));
    add(section,'p',tr('RMSE der Auswahl ','Selection RMSE ')+number(selected.hold)+' · '+
      number(selected.size)+tr(' Baumknoten',' expression nodes'));
    if(imported) p(tr('Die Formeln stammen aus einer Projektdatei. Vorhersagen und Kennzahlen wurden neu berechnet. Herkunft, Anpassung und Trennung der Daten sind ungeprüft.',
      'Formulas came from a project file. Predictions and statistics were recomputed. Provenance, fitting and separation of the data are unverified.'));
    if(revealTest) {
      p(tr('Bei Öffnung des Abschlusstests ausgewählt · ','Selected when opening the final test · ')+name(frozen)+
        (selected!==frozen||ctx.reused?tr('. Der nachträgliche Vergleich ist explorativ. Für eine unabhängige Prüfung sind neue Daten nötig.',
          '. Comparisons after disclosure are exploratory. Use new data for an independent test.'):''));
    } else if(mask.includes('2')) {
      p(tr('Der Abschlusstest bleibt verdeckt. Seine Messwerte fließen weder in die Grafiken noch in die Kennzahlen ein.',
        'The final test is concealed. Its observations are excluded from plots and statistics.'));
    }
    title(tr('Daten und Gültigkeitsbereich','Data and scope'));
    const count=k=>mask.split(k).length-1;
    p([count('0')+tr(' Anpassungswerte',' fit rows'),count('1')+tr(' Auswahlwerte',' selection rows'),
      count('2')+tr(' reservierte Werte',' reserved rows')].join(' · '));
    p(quick?tr('Jede fünfte Entwicklungszeile diente der Auswahl.','Every fifth development row was used for selection.'):
      $('block').checked?tr('Auswahl auf den zuletzt erstmals beobachteten Eingabekombinationen.',
        'Selection used the last distinct input combinations in order of first appearance.'):
      tr('Jede fünfte unterschiedliche Eingabekombination diente der Auswahl.',
        'Every fifth distinct input combination was used for selection.'));
    const operators=vocabulary();
    const excluded=catalog.operators.filter(k=>!(operators.allowedOperators??catalog.operators).includes(k));
    if(excluded.length) p(tr('Gesperrte Operatoren · ','Excluded operators · ')+excluded.join(', '));
    if(!quick&&operators.preferredOperators?.length)
      p(tr('Bevorzugte Operatoren · ','Preferred operators · ')+operators.preferredOperators.join(', '));
    if(!quick&&operators.allowedConstants)
      p(tr('Erlaubte benannte Konstanten · ','Permitted named constants · ')+
        (operators.allowedConstants.join(', ')||tr('keine','none')));
    const ranges=add(main,'ul');
    names.forEach((value,i)=>{
      const values=data.filter((_,k)=>mask[k]==='0').map(row=>row[i]);
      add(ranges,'li',(i===names.length-1?'y':'x'+i)+' = '+value+
        tr(' · Anpassungsbereich ',' · Fit range ')+number(Math.min(...values))+' … '+number(Math.max(...values)));
    });
    p(tr('Die Bereiche gelten pro Spalte. Vorhersagen für neue Kombinationen oder außerhalb dieser Bereiche können unzuverlässig sein. Ein geringer Fehler belegt keine Identität oder Kausalität.',
      'Ranges apply to individual columns. Predictions for new combinations or beyond these ranges may be unreliable. A small error does not establish identity or causation.'));
    title(tr('Abweichungen und Messunsicherheit','Residuals and uncertainty'));
    const dl=add(main,'dl');
    for(const [k,v] of LabDiagnostics.report(ctx)) {
      add(dl,'dt',k);add(dl,'dd',v);
    }
    main.append(figure(ctx,false),figure(ctx,true));
    p(tr('Dargestellt sind Messstellen mit definierten Vorhersagen. Fehler und Zielgröße haben dieselbe Einheit.',
      'Plots include observed points with finite predictions. Errors use the units of the target.'));
    title(tr('Alle Kandidaten','All candidates'));
    p(tr('Anpassung und Auswahl sind RMSE-Werte. ◆ kennzeichnet die Pareto-Front aus Auswahlfehler und Baumgröße.',
      'Fit and selection show RMSE. ◆ indicates the Pareto frontier of selection error and expression size.'));
    const table=add(main,'table'),header=add(add(table,'thead'),'tr');
    for(const label of [tr('Modell','Model'),tr('Anpassung','Fit'),tr('Auswahl','Selection'),tr('Größe','Size')]) add(header,'th',label);
    const body=add(table,'tbody');
    for(const m of models) {
      const row=add(body,'tr'),cell=add(row,'td');
      add(cell,m===selected?'b':'span',name(m));
      add(cell,'code',m.expr);
      add(row,'td',number(m.train));add(row,'td',number(m.hold));
      add(row,'td',(m.pareto?'◆ ':'')+m.size);
    }
    title(tr('Ausgewählte Formel in LaTeX','Selected formula in LaTeX'));
    add(main,'code','y \\approx '+LabFormula.format(selected.tree,'latex'));
    return '<!doctype html>\n'+doc.documentElement.outerHTML;
  }

  const chooser=document.createElement('input');
  chooser.type='file';chooser.accept='.json,application/json';chooser.hidden=true;
  chooser.id='projectFile';
  document.body.append(chooser);
  $('projectOpen').onclick=()=>chooser.click();
  chooser.onchange=async()=>{
    const file=chooser.files[0];
    if(!file) return;
    chooser.value='';
    const ticket=++serial;
    pending=false;
    try {
      requireValid(file.size<=limit);
      const text=new TextDecoder('utf-8',{fatal:true}).decode(await file.arrayBuffer());
      if(ticket!==serial) return;
      const doc=JSON.parse(text);
      const ready=validate(doc);
      restore(doc,ready);
    } catch {
      if(ticket===serial) fail(tr('Projektdatei ungültig oder zu groß. Bitte ein Formellabor-Projekt bis 5 MiB auswählen.',
        'Invalid or oversized project. Choose a Formellabor project up to 5 MiB.'));
    }
  };
  function action(id,fn) {
    $(id).onclick=()=>{
      if(!session||!current) {
        fail(tr('Zuerst ein Modell auswählen.','Select a model first.'));
        return;
      }
      try {
        if(id!=='saveSvg'&&session.models.some(m=>!m.portable)) throw Error(tr(
          'Formelprüfung fehlgeschlagen. Export gesperrt.','Expression verification failed. Export disabled.'));
        fn(context());
      } catch(e) {fail(e.message)}
    };
  }
  action('projectSave',()=>{
    const doc=capture();
    validate(doc);
    const json=JSON.stringify(doc,null,2);
    requireValid(new Blob([json]).size<=limit);
    save('Formellabor-Projekt.json',json,'application/json');
  });
  action('saveSvg',ctx=>{
    const svg=new XMLSerializer().serializeToString(figure(ctx,residuals));
    save('Formellabor.svg',svg,'image/svg+xml');
  });
  action('report',ctx=>save('Formellabor-'+tr('Bericht','Report')+'.html',report(ctx),'text/html'));
}
