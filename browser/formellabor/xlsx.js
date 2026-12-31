/*
 * Local OOXML value import. Never follows a URL, runs macros or uses formula
 * caches. Only the first worksheet and a small set of XML parts are opened.
 */
const LabWorkbook = (() => {
  'use strict';
  const MiB=1024*1024;
  const crcTable=Uint32Array.from({length:256},(_,i)=>{
    for(let n=0;n<8;n++) i=(i>>>1)^((i&1)?0xedb88320:0);
    return i;
  });
  function checksum(bytes) {
    let code=0xffffffff;
    for(const b of bytes) code=crcTable[(code^b)&255]^(code>>>8);
    return (code^0xffffffff)>>>0;
  }
  const children=(el,tag)=>Array.from(el.children).filter(c=>c.localName===tag&&c.namespaceURI===el.namespaceURI);
  const first=(el,tag)=>children(el,tag)[0];
  const textRuns=el=>first(el,'t')?.textContent??children(el,'r').map(r=>first(r,'t')?.textContent??'').join('');

  async function read(file,lang='de') {
    const message=(de,en)=>lang==='en'?en:de;
    const invalid=message('Ungültige oder nicht unterstützte XLSX-Datei. Bitte als UTF-8-CSV speichern.',
      'Invalid or unsupported XLSX file. Please save as UTF-8 CSV.');
    const large=message('XLSX zu groß. Maximal 4 MiB, 1.025 Zeilen inkl. Kopf und 128 Spalten.',
      'XLSX too large. Maximum 4 MiB, 1,025 rows including headers and 128 columns.');
    const unsupported=message('Bitte eine XLSX-Datei ohne Makros, Formeln und externe Verknüpfungen verwenden.',
      'Use XLSX without macros, formulas or external links.');
    const browser=message('Dieser Browser kann XLSX nicht entpacken. Bitte CSV verwenden.',
      'This browser cannot decompress XLSX. Please use CSV.');
    const check=(ok,reason=invalid)=>{if(!ok) throw Error(reason)};
    try {
      check(file.size<=4*MiB,large);
      const bytes=new Uint8Array(await file.arrayBuffer());
      const view=new DataView(bytes.buffer);
      const u16=i=>view.getUint16(i,true), u32=i=>view.getUint32(i,true);
      const utf8=new TextDecoder('utf-8',{fatal:true});
      const decode=(start,end)=>utf8.decode(bytes.subarray(start,end));

      // Use central sizes also for ZIPs written with streaming data descriptors.
      let end=bytes.length-22;
      const floor=Math.max(0,end-65535);
      while(end>=floor&&(u32(end)!==0x06054b50||end+22+u16(end+20)!==bytes.length)) end--;
      check(end>=floor&&u32(end+4)===0&&u16(end+8)===u16(end+10));
      const count=u16(end+10),directory=u32(end+16),parts=new Map();
      check(directory+u32(end+12)===end&&count>0&&count<=256);
      let offset=directory,total=0;
      for(let i=0;i<count;i++) {
        check(offset+46<=end&&u32(offset)===0x02014b50);
        const flags=u16(offset+8),method=u16(offset+10),crc=u32(offset+16);
        const compressed=u32(offset+20),size=u32(offset+24),length=u16(offset+28);
        const local=u32(offset+42),name=decode(offset+46,offset+46+length);
        check((flags&~0x80e)===0&&(method===0||method===8)&&u16(offset+34)===0);
        check(length>0&&length<=512&&!parts.has(name)&&!name.startsWith('/')&&
          !name.includes('..')&&!name.includes('\\')&&!name.includes(':')&&!name.includes('\0'));
        check(!/(externalLinks\/|vbaProject|\.bin$)/i.test(name),unsupported);
        total+=size;
        check(size<=8*MiB&&total<=24*MiB,large);
        check(local+30<=directory&&u32(local)===0x04034b50&&u16(local+6)===flags&&u16(local+8)===method);
        const start=local+30+u16(local+26)+u16(local+28);
        check(start+compressed<=directory&&decode(local+30,local+30+u16(local+26))===name);
        if(!(flags&8)) check(u32(local+14)===crc&&u32(local+18)===compressed&&u32(local+22)===size);
        parts.set(name,{start,compressed,size,crc,method});
        offset+=46+length+u16(offset+30)+u16(offset+32);
      }
      check(offset===end);

      async function xml(name,root) {
        const part=parts.get(name);
        check(part);
        const {start,compressed,size,crc,method}=part;
        let payload=bytes.subarray(start,start+compressed);
        if(method===8) {
          let decoder;
          try {decoder=new DecompressionStream('deflate-raw')}
          catch {throw Error(browser)}
          const reader=new Blob([payload]).stream().pipeThrough(decoder).getReader();
          payload=new Uint8Array(size);
          let used=0;
          while(true) {
            const {done,value}=await reader.read();
            if(done) break;
            if(used+value.byteLength>size) {
              await reader.cancel();
              throw Error(invalid);
            }
            payload.set(value,used);used+=value.byteLength;
          }
          check(used===size);
        }
        check(payload.length===size&&checksum(payload)===crc);
        const source=utf8.decode(payload);
        check(!/<!|<\?(?!xml\s)/i.test(source));
        let tags=0;
        for(let i=0;i<source.length;i++) if(source[i]==='<'&&++tags>550000) throw Error(large);
        const doc=new DOMParser().parseFromString(source,'application/xml');
        check(doc.documentElement?.localName===root&&!doc.getElementsByTagNameNS('*','parsererror').length);
        return doc.documentElement;
      }

      // Resolve the workbook order, not the lexicographic file order.
      const sheet=first(first(await xml('xl/workbook.xml','workbook'),'sheets'),'sheet');
      check(sheet);
      const id=Array.from(sheet.attributes).find(a=>a.localName==='id')?.value;
      check(id);
      let sheetPath;
      for(const path of parts.keys()) if(path.endsWith('.rels')) {
        const relationships=await xml(path,'Relationships');
        for(const rel of children(relationships,'Relationship')) {
          const target=rel.getAttribute('Target');
          check(target&&(!rel.hasAttribute('TargetMode')||rel.getAttribute('TargetMode')==='Internal')
            &&!/^\/\/|[:\\]/.test(target),unsupported);
          if(path==='xl/_rels/workbook.xml.rels'&&rel.getAttribute('Id')===id) {
            check(!sheetPath&&rel.getAttribute('Type')?.endsWith('/worksheet'));
            sheetPath=target.startsWith('/')?target.slice(1):'xl/'+target;
            check(/^xl\/worksheets\/[\w.-]+\.xml$/.test(sheetPath));
          }
        }
      }
      check(sheetPath);
      const strings=parts.has('xl/sharedStrings.xml')
        ? children(await xml('xl/sharedStrings.xml','sst'),'si').map(textRuns) : [];
      function value(cell) {
        check(!first(cell,'f'),unsupported);
        const type=cell.getAttribute('t')||'n';
        const raw=first(cell,'v')?.textContent.trim()??'';
        if(type==='inlineStr') return textRuns(first(cell,'is'));
        if(!raw) return '';
        if(type==='s') {
          check(/^\d+$/.test(raw)&&+raw<strings.length);
          return strings[+raw];
        }
        if(type==='b') {
          check(raw==='0'||raw==='1');
          return raw;
        }
        check(type==='n'&&/^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?$/.test(raw)&&Number.isFinite(Number(raw)));
        return raw;
      }

      const sheetData=first(await xml(sheetPath,'worksheet'),'sheetData');
      const rows=[];
      let width=0,previous=0,written=0;
      for(const row of children(sheetData,'row')) {
        const rowNo=Number(row.getAttribute('r')??previous+1);
        check(Number.isInteger(rowNo)&&rowNo>previous);
        check(rowNo<=1025,large);
        previous=rowNo;
        const cells=[];
        for(const cell of children(row,'c')) {
          let index=cells.length;
          if(cell.hasAttribute('r')) {
            const address=/^([A-Z]{1,3})([1-9]\d*)$/.exec(cell.getAttribute('r'));
            check(address&&Number(address[2])===rowNo);
            index=0;
            for(const letter of address[1]) index=26*index+letter.charCodeAt(0)-64;
            index--;
          }
          check(index>=cells.length);
          check(index<128,large);
          const raw=value(cell);
          check(raw.length<=32767,large);
          check(!/[\r\n]/.test(raw));
          const field=/["\t]/.test(raw)?'"'+raw.replaceAll('"','""')+'"':raw;
          written+=field.length;
          check(written<=MiB,large);
          cells[index]=field;
        }
        width=Math.max(width,cells.length);
        if(cells.some(Boolean)) rows.push(cells);
      }
      check(rows.length&&width>=2);
      check(written+width*rows.length<=MiB,large);
      return rows.map(cells=>{cells.length=width;return cells.join('\t')}).join('\n');
    } catch(e) {
      if([invalid,large,unsupported,browser].includes(e.message)) throw e;
      throw Error(invalid);
    }
  }
  return {read};
})();
