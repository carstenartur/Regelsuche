// Run from the endliche-siebe directory with Node.js, Chrome and the
// three dependencies pinned in README.md. All math is typeset offline.
const fs = require('node:fs');
const { chromium } = require('playwright-core');
const md = require('markdown-it')({html:false,typographer:false});
const katex = require('katex');
const url = require('node:url');
const path = require('node:path');
const style = `
*{box-sizing:border-box}
body{margin:0;color:#142d3c;background:white;font:18px/1.53 Georgia,"Liberation Serif",serif}
main,nav,footer{max-width:48rem;margin:auto;padding:1rem}
nav,footer,.label,h1,h2,h3,th{font-family:Arial,"Liberation Sans",sans-serif}
nav,footer{font-size:.89em;background:#edf5f5}
a{color:#00635e;text-decoration-thickness:1px;text-underline-offset:2px}
.label{margin-top:1.6em;font-size:.74em;font-weight:700;letter-spacing:.13em;color:#00635e;border-top:4px solid;padding-top:1em}
h1{font-size:2.08em;letter-spacing:-.03em;line-height:1.1;margin:.6em 0}
h1+p{color:#526372;font-size:.93em}
h2,h3{line-height:1.24;break-after:avoid;margin:1.5em 0 .45em}
h2{font-size:1.26em}h3{font-size:1.04em;color:#00635e}
p{margin:.65em 0;orphans:3;widows:3}
table{width:100%;margin:1em 0;border-collapse:collapse;font-size:.90em;font-variant-numeric:tabular-nums}
th,td{border-bottom:1px solid #c8d9dc;padding:.27em .58em}
th{background:#153b4d;color:white;font-size:.92em}
tr:nth-child(even){background:#eff6f6}
tr,li,pre,.equation,.short{break-inside:avoid}
pre{line-height:1.34;padding:.8em;border-left:3px solid #008179;background:#f1f5f7;overflow:auto}
code{font: .84em "Liberation Mono",monospace}
pre code{font-size:.78em}
.equation{text-align:center;overflow:auto;padding:.55em 0}
math{font-size:1.07em}
@media screen and (max-width:670px){body{font-size:16px}h1{font-size:1.7em}table{display:block;overflow:auto}p,li{overflow-wrap:anywhere}}
@media print{
nav,footer{display:none}main{padding:0;margin:0;max-width:none}
body{font-size:11.2pt;line-height:1.38;-webkit-print-color-adjust:exact}
.label{margin:0}h1{font-size:22pt}h2{font-size:14pt;margin-top:1.1em}
pre{font-size:10.45pt;white-space:pre-wrap;overflow:visible}
td,th{padding:.2em .48em}table{font-size:10pt}a{text-decoration:none}
.equation{overflow:visible}
h2.appendix{break-before:page}
.katex{font-size:1.04em}
}`;
const target='https://github.com/carstenartur/Regelsuche/blob/work/forschungsnotizen-endliche-siebe-20261228/docs/forschungsnotizen/endliche-siebe/';
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME || '/usr/bin/google-chrome',args:['--no-sandbox']});
 try{
 for(const [idx,name] of ['ordinary','paired','diameters'].entries()) for(const lang of ['en','de']){
  const de=lang==='de',base=name+(de?'-de':''),other=name+(de?'':'-de'),edition=name+'-2026-12-28-v1-'+lang;
  const src=fs.readFileSync('papers/'+base+'.md','utf8');
  const math=[];
  let markup=md.render(src.replace(/\$\$([\s\S]*?)\$\$|\$([^$\n]+)\$/g,(_,display,inline)=>{
    const m=math.push({value:(display||inline).trim(),displayMode:!!display});
    return 'FORMULAZZ'+m+'ZZ';
  })).replace(/<p>(FORMULAZZ\d+ZZ)<\/p>/g,'<div class="equation">$1</div>');
  markup=markup.replace(/<table>[\s\S]*?<\/table>/g,x=>x.split('<tr>').length<14?x.replace('<table>','<table class="short">'):x);
  markup=markup.replace(/<h2>(Appendix A\.|Anhang A\.)/g,'<h2 class="appendix">$1');
  const title=src.split('\n')[0].slice(2);
  const html=print=>{
    const content=markup.replace(/FORMULAZZ(\d+)ZZ/g,(_,j)=>{
      const m=math[j-1];return katex.renderToString(m.value,{displayMode:m.displayMode,output:print?'html':'mathml',throwOnError:true,strict:'ignore'});
    });
    return '<!doctype html><html lang="'+lang+'"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>'+title+'</title><style>'+style+'</style></head><body><nav><a href="../index.html">'+(de?'Übersicht':'Overview')+'</a> · <a hreflang="'+(de?'en':'de')+'" href="'+other+'.html">'+(de?'English':'Deutsch')+'</a> · <a href="'+edition+'.pdf">PDF</a> · <a href="'+base+'.md">Markdown</a> · <a href="../evidence-2026-12-28-v1.zip">'+(de?'Prüfdateien':'Evidence')+'</a></nav><main><div class="label">REGELSUCHE &nbsp; / &nbsp; '+(de?'ENDLICHE SIEBE':'FINITE SIEVES')+' &nbsp; / &nbsp; 0'+(idx+1)+'</div>'+content+'</main><footer><a href="../index.html">'+(de?'Prüfprogramme und Lean-Beweise':'Checkers and Lean proofs')+'</a> · <a href="../SHA256SUMS">SHA-256</a></footer></body></html>';
  };
  fs.writeFileSync('papers/'+base+'.html',html(false));
  const page=await browser.newPage();
  const css=url.pathToFileURL(path.join(path.dirname(require.resolve('katex')),'katex.min.css')).href;
  const tmp='papers/.typeset.html';
  fs.writeFileSync(tmp,html(true).replace('<style>','<link rel="stylesheet" href="'+css+'"><style>'));
  await page.goto(url.pathToFileURL(path.resolve(tmp)).href);
  await page.emulateMedia({media:'print'});
  await page.evaluate(async target=>{
    for(const a of document.querySelectorAll('a[href]')){
      const h=a.getAttribute('href');
      if(!/^https?:/.test(h)) a.href=new URL(h,target+'papers/').href;
    }
    await document.fonts.ready;
    if(document.querySelector('.katex-error')||!document.querySelector('.katex'))throw Error("Typesetting error");
  },target);
  await page.pdf({path:'papers/'+edition+'.pdf',format:'A4',printBackground:true,displayHeaderFooter:true,headerTemplate:'<div></div>',footerTemplate:'<div style="width:100%;margin:0 20mm;font:9px Arial;color:#325368;display:flex;justify-content:space-between"><span>REGELSUCHE &nbsp; / &nbsp; 0'+(idx+1)+' &nbsp; / &nbsp; '+lang.toUpperCase()+' &nbsp; · &nbsp; 2026-12-28 &nbsp; · &nbsp; v1</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>',margin:{top:'18mm',bottom:'20mm',left:'20mm',right:'20mm'}});
  await page.close();fs.unlinkSync(tmp);console.log(edition,math.length);
 }
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
