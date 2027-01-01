;(() => {
  const cases = __SOLAR__;
  const panel=$('solar'), select=$('pvCase'), slider=$('pvSlider'), plot=$('pvPlot'), track=$('pvTrack');
  const label=(de,en)=>document.documentElement.lang==='en'?en:de;
  const number=x=>x.toFixed(2);
  let v, i, p, probes, traces, peak, worker, revealed=false;
  for (const [name] of cases) select.add(new Option(name,name));
  const names={HYBRID:'Hybrid',ADAPTIVE:'Regelsuche',UNIFORM:'Uniform',PERTURB_OBSERVE:'P&O',INCREMENTAL:'IncCond',
    GOLDEN:'Golden',SWARM:'PSO',BAYES:'GP-UCB',SECTION_SCAN:'Section scan',GLOBAL_SPLIT:'Global split',INTERVAL:'Interval'};
  function draw(){
    const w=plot.clientWidth, h=plot.clientHeight;
    if(!w || !v) return;
    const ctx=plot.getContext('2d'), scale=window.devicePixelRatio || 1;
    plot.width=w*scale; plot.height=h*scale; ctx.scale(scale,scale);
    const top=revealed?peak:Math.max(1,...probes.map(k=>p[k]));
    const x=k=>42+(w-62)*(v[k]-v[0])/(v.at(-1)-v[0]);
    const y=k=>h-32-(h-58)*p[k]/top;
    ctx.fillStyle='#f4f8fa';ctx.fillRect(0,0,w,h);
    ctx.font='12px system-ui';ctx.fillStyle='#244055';ctx.strokeStyle='#c5d6dd';
    for(let n=0;n<=4;n++){
      const b=h-32-(h-58)*n/4;
      ctx.beginPath();ctx.moveTo(42,b);ctx.lineTo(w-20,b);ctx.stroke();
      ctx.fillText((top*n/4).toFixed(1),3,b+4);
    }
    ctx.fillText('W',5,12);ctx.fillText(number(v[0])+' V',42,h-9);ctx.fillText(number(v.at(-1))+' V',w-66,h-9);
    function dot(k,color,r){
      ctx.beginPath();ctx.arc(x(k),y(k),r,0,Math.PI*2);ctx.fillStyle=color;ctx.fill();
    }
    if(revealed){
      ctx.strokeStyle='#183d56';ctx.lineWidth=2;ctx.beginPath();
      for(let k=0;k<v.length;k++) ctx.lineTo(x(k),y(k));
      ctx.stroke();dot(p.indexOf(peak),'#e38713',8);
      const points=traces[track.value];
      points.forEach(k=>dot(k,'#008377',4));
      $('pvTrace').textContent=points.map(k=>number(v[k])).join(' → ')+' V';
    }else{
      ctx.strokeStyle='#00796b';ctx.beginPath();ctx.moveTo(x(+slider.value),10);ctx.lineTo(x(+slider.value),h-32);ctx.stroke();
    }
    probes.forEach(k=>dot(k,'#ba3565',4));
  }
  function status(){
    const best=probes.length?Math.max(...probes.map(k=>p[k])):0;
    $('pvStatus').textContent=label('Du','You')+' · '+probes.length+'/10 · '+number(best)+' W'+
      (revealed?' · '+label('Maximum','Peak')+' '+number(peak)+' W @ '+number(v[p.indexOf(peak)])+' V · '+number(100*best/peak)+' %':'');
    $('pvV').textContent=number(v[slider.value])+' V';
    $('pvMeasure').disabled=revealed||probes.includes(+slider.value)||probes.length===10;
    draw();
  }
  function reset(){
    worker?.terminate(); worker=null;
    const [,count,grid,amps]=cases[select.selectedIndex];
    v=grid;
    i=amps;p=i.map((a,k)=>a*v[k]);peak=Math.max(...p);
    probes=[];revealed=false;traces={};
    slider.max=count-1; slider.value=Math.floor(count/2);slider.disabled=false;
    $('pvScores').hidden=true;$('pvReveal').disabled=false;
    status();
  }
  function reveal(){
    if(worker||revealed)return;
    $('pvReveal').disabled=true;slider.disabled=true;$('pvMeasure').disabled=true;
    const url=URL.createObjectURL(new Blob([$('core').textContent],{type:'text/javascript'}));
    worker=new Worker(url); URL.revokeObjectURL(url);
    worker.onerror=()=>{reset();$('pvStatus').textContent=label('Berechnung fehlgeschlagen','Calculation failed');};
    worker.onmessage=({data})=>{
      worker.terminate();worker=null;revealed=true;
      track.replaceChildren();$('pvRows').replaceChildren();
      for(const row of data.trim().split('\n')){
        const [id,...idx]=row.split(' ');
        traces[id]=idx.map(Number);track.add(new Option(names[id],id));
        const score=Math.max(...traces[id].map(k=>p[k]));
        const tr=$('pvRows').insertRow();
        for(const text of [names[id],number(score),number(score*100/peak)])tr.insertCell().textContent=text;
      }
      $('pvScores').hidden=false;status();
    };
    worker.postMessage({solar:true,volts:new Float64Array(v),amps:new Float64Array(i)});
  }
  $('pvLoad').onclick=()=>{
    const rows=$('pvInput').value.trim().split(/\r?\n/);
    if(/^v\s*;\s*a$/i.test(rows[0]))rows.shift();
    const pairs=rows.map(row=>row.split(';').map(s=>s.trim()?Number(s.replace(',','.')):NaN));
    if(pairs.length<10||pairs.length>50000||pairs.some(([u,a],j)=>pairs[j].length!==2||!Number.isFinite(u*a)||u<0||a<0||(j&&u<=pairs[j-1][0]))||!pairs.some(([u,a])=>u*a>0)){
      $('pvStatus').textContent=label('Ungültige Kennlinie','Invalid curve');return;
    }
    if(cases.at(-1)[0]!=='CSV')select.add(new Option('CSV','CSV'));
    cases[select.options.length-1]=['CSV',pairs.length,pairs.map(r=>r[0]),pairs.map(r=>r[1])];
    select.selectedIndex=cases.length-1;reset();
  };
  $('pvMeasure').onclick=()=>{probes.push(+slider.value);status();if(probes.length===10)reveal();};
  plot.onclick=e=>{
    if(slider.disabled)return;
    const u=v[0]+(v.at(-1)-v[0])*(e.offsetX-42)/(plot.clientWidth-62);
    slider.value=v.reduce((k,a,j)=>Math.abs(a-u)<Math.abs(v[k]-u)?j:k,0);
    $('pvMeasure').disabled=probes.includes(+slider.value);$('pvMeasure').click();
  };
  slider.oninput=status;track.onchange=draw;select.onchange=reset;
  $('pvReset').onclick=reset;$('pvReveal').onclick=reveal;
  new ResizeObserver(draw).observe(plot);
  new MutationObserver(status).observe(document.documentElement,{attributes:true,attributeFilter:['lang']});
  reset();
  if(location.hash.endsWith('solar')){panel.open=true;panel.scrollIntoView();}
})();
