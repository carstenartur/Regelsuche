"""Recount source using a separate parser, including declarations, calls and operands."""
import ast,csv,re,statistics,json,struct,gzip
from pathlib import Path
import compare

def cost(s):
    score=0
    definitions=0
    calls=0
    for line in s.splitlines():
        if ':=' not in line or line.startswith('search '):continue
        header,rhs=line.strip().split(' := ')
        if header.startswith('def '):
            definitions+=1
            score+=1+len(header.split('(')[1].split(' :')[0].split())
        for node in ast.walk(ast.parse(rhs.replace('^','**'),mode='eval')):
            if isinstance(node,ast.BinOp):score+=1
            if isinstance(node,ast.Name):score+=1
            if isinstance(node,ast.Call) and re.fullmatch('f[0-9]+',node.func.id):calls+=1
    return score,definitions,calls

rows=[]
for r in csv.DictReader(open('details.csv')):
    d=r['dataset']
    before,after=[Path(folder+'/rs/'+d+'.search').read_text() for folder in ('base','new')]
    a,_,_=cost(before)
    b,n,c=cost(after)
    events=list(csv.reader(open('new/rs/'+d+'.events'),delimiter='\t'))
    gain=sum(int(float(v[5])) for v in events if v[1]=='abstract' and v[2]=='SAVED_SYMBOLS')
    assert a-b==gain and b<=a and len(after)<=len(before),d
    pred=[]
    for folder in ('base','new'):
        pred.append([struct.pack('>d',v) for v in json.loads(Path(folder+'/rs/'+d+'.pred').read_text())])
    assert pred[0]==pred[1] and r['old']==r['new'],d
    winners=[]
    for folder in ('base','new'):
        pool=compare.candidates(Path(folder),d)
        i=compare.winner(pool)
        direct=int(Path(folder+'/rs/'+d+'.cost').read_text().splitlines()[i])
        winners.append((pool[i],direct))
    assert winners[0]==winners[1],d
    rows.append(dict(dataset=d,points=r['n'],rmse=r['new'],before=a,after=b,saved=gain,
        definitions=n,calls=c,bytes_old=len(before.encode()),bytes_new=len(after.encode()),
        gzip_old=len(gzip.compress(before.encode(),mtime=0)),gzip_new=len(gzip.compress(after.encode(),mtime=0)),
        operations=r['new_ops'],direct=direct,cpu_old=r['old_cpu'],cpu_new=r['new_cpu']))
assert len(rows)==59
with open('size.csv','w') as stream:
    w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
for k in ('before','after','saved','definitions','calls','bytes_old','bytes_new','gzip_old','gzip_new','operations','direct'):
    vals=[int(r[k]) for r in rows]
    print(k,sum(vals),statistics.median(vals),max(vals))
print('shorter',sum(r['saved']>0 for r in rows),'gzip shorter',sum(r['gzip_new']<r['gzip_old'] for r in rows))
print('unchanged',[r['dataset'] for r in rows if not r['saved']])
