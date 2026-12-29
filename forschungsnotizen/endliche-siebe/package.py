from pathlib import Path
import hashlib, zipfile, re, subprocess
from html.parser import HTMLParser
import fitz
from PIL import Image
files=sorted(Path("papers").glob("*.pdf"))
assert len(files)==6
thumbs=[]
for pdf in files:
    d=fitz.open(pdf)
    lines=[]
    for page in d:
        text=page.get_text()
        assert len(text.strip())>60, (pdf,page.number)
        assert not any(c in text for c in ["\ufffd","FORMULAZZ","file:///"]),pdf
        for word in page.get_text("words"):
            assert word[0]>12 and word[2]<page.rect.width-12,(pdf,word)
        pix=page.get_pixmap(matrix=fitz.Matrix(.32,.32),alpha=False)
        thumbs.append(Image.frombytes("RGB",(pix.width,pix.height),pix.samples))
        lines.append(text)
    print(pdf,len(d),len(''.join(lines)))
    assert all(v in ''.join(lines) for v in {"ordinary":["2058","3562","5190"],"paired":["2742","456"],"diameters":["4278","6818","2730"]}[pdf.name.split('-')[0]])
sheet=Image.new("RGB",(5*198,((len(thumbs)+4)//5)*278),"#aabbcc")
for i,t in enumerate(thumbs):sheet.paste(t,(198*(i%5)+3,278*(i//5)+3))
sheet.save("proof-pages.jpg",quality=88)
for path in sorted(Path("papers").glob("*.md")):
    txt=path.read_text()
    for block in re.findall(r'```python\n(.*?)```',txt,re.S):
        subprocess.run(["python3","-I","-"],input=block,text=True,check=True)
    if "-de" in path.stem:
        en=Path(str(path).replace("-de.md",".md")).read_text()
        for pattern in [r'```[\s\S]+?```',r'^\| \d+ .*']:
            assert re.findall(pattern,txt,re.M)==re.findall(pattern,en,re.M),path
with zipfile.ZipFile("evidence-2026-12-28-v1.zip","w",zipfile.ZIP_DEFLATED) as z:
    for p in sorted(Path(".").rglob("*")):
        if p.is_file() and p.suffix in [".js",".lean",".sh",".csv",".txt",".md",".cjs",".py"] and "node_modules" not in p.parts:
            z.write(p)
with zipfile.ZipFile("evidence-2026-12-28-v1.zip") as z:
    assert z.testzip() is None
with open("SHA256SUMS","w") as out:
    for p in sorted(Path(".").rglob("*")):
        if p.is_file() and p.name not in ["SHA256SUMS","proof-pages.jpg"] and "node_modules" not in p.parts:
            print(hashlib.sha256(p.read_bytes()).hexdigest(),p,sep="  ",file=out)
