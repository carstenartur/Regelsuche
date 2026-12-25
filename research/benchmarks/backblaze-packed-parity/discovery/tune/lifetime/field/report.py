"""From the field directory run python3 report.py [path-to-output/field]."""
import csv
import json
import sys
from pathlib import Path
from statistics import median, mean

def read(path):
    with open(path) as f:
        return list(csv.reader(f))[1:]

def write(path,header,rows):
    with open(path,'w',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(header)
        w.writerows(rows)

def export(root):
    cold=[]
    warm=[]
    for v in (27,28):
        d=root/str(v)
        for path in sorted(d.glob('*.json')):
            for x in json.loads(path.read_text()):
                p=x['params']
                s,n=p['seed'],p['name']
                m=x['primaryMetric']
                assert m['scoreUnit']=='us/op' and x['threads']==x['forks']==1
                raw,=m['rawData']
                if x['mode']=='ss':
                    assert len(raw)==1 and x['warmupIterations']==0
                    with (d/(s+n+'.csv')).open() as f:
                        (seed,name,*t),=csv.reader(f)
                    assert (s,n)==(seed,name) and len(t)==129
                    assert int(t[-1])<=raw[0]*1000+1000
                    cold.append([v,s,n,raw[0],*t])
                else:
                    assert len(raw)==6 and x['warmupIterations']==5
                    warm.append([v,s,n,p['batch'],p['slots'],*raw])
    assert len(cold)==30 and len(warm)==78
    write('fresh.csv',['jdk','seed','name','jmh_us','first_ns']+[f'n{i*256}_ns' for i in range(1,129)],cold)
    write('ready.csv',['jdk','seed','name','batch','slots']+[f'us{i}' for i in range(1,7)],warm)

if len(sys.argv)>1:
    export(Path(sys.argv[1]))

O,P,C='Original','Packed','CompactPREFERRED'
out=[]
for v in ['27','28']:
    print('JDK',v)
    def rate(name):
        return median(mean(map(float,r[4:10])) for r in read('../data/warm.csv')
                      if r[0]==v and r[2]==name and r[3]=='4096')
    saving=(rate(P)-rate(C))*1000
    assert saving>0
    old={(s,n):list(map(int,t)) for s,n,z,_,*t in read('../data/traces'+v+'.csv') if z=='4096'}
    def forecast(a,b,i):
        k=1 if i==0 else i*256
        return k+max(0,b[i]-a[i])/saving
    fixed=median(forecast(old[str(s),P],old[str(s),C],1) for s in range(9001,9006))
    historical=int(next(r[-2] for r in read('../data/summary.csv') if r[:2]==[v,'4096']))
    print('saved us, fixed, historical',saving/1000,fixed,historical)
    cold={(int(s),n):list(map(int,t)) for j,s,n,_,*t in read('fresh.csv') if j==v}
    assert len(cold)==15 and all(all(x<y for x,y in zip(t,t[1:])) for t in cold.values())
    seeds=range(9401,9406)
    for n in [O,P,C]:
        print(n,'ms',*[round(median(cold[s,n][i] for s in seeds)/1e6,2) for i in (0,1,16,128)])
    for s in seeds:
        a,b=cold[s,P],cold[s,C]
        last=max((i for i in range(129) if a[i]<=b[i]),default=-1)
        actual='' if last==128 else max(1,(last+1)*256)
        preds=[forecast(a,b,0),forecast(a,b,1),fixed,historical]
        out.append([v,s,actual,*[round(x,2) for x in preds]])
        print(out[-1])
    rows=[r for r in out if r[0]==v and r[2]!='']
    print('median absolute errors',*[round(median(abs(r[i]-r[2]) for r in rows)) for i in range(3,7)])
    warm={(int(s),n,int(b),int(k)):mean(map(float,t)) for j,s,n,b,k,*t in read('ready.csv') if j==v}
    assert len(warm)==39
    for n in [O,P,C]:
        for b,k in [(0,1),(0,64),(0,1024)]+([] if n==O else [(1,1),(16,1)]):
            a=[warm[s,n,b,k]/max(1,b) for s in range(9401,9404)]
            print(n,b,k,round(median(a),2),[round(x,2) for x in a])
write('forecasts.csv',['jdk','seed','observed','after1','after256','prior256','priorMedian'],out)

if len(sys.argv)>2:
    builds=[]
    for v in ['27','28']:
        for path in sorted((Path(sys.argv[2])/v).glob('*.json')):
            for x in json.loads(path.read_text()):
                p=x['params']
                m=x['primaryMetric']
                assert x['mode']=='avgt' and m['scoreUnit']=='us/op' and x['forks']==x['threads']==1
                raw,=m['rawData']
                assert len(raw)==6 and x['warmupIterations']==5
                builds.append([v,p['seed'],p['name'],*raw])
    assert len(builds)==18
    write('construct.csv',['jdk','seed','name']+[f'us{i}' for i in range(1,7)],builds)
if Path('construct.csv').exists():
    for v in ['27','28']:
        for n in [O,P,C]:
            values=[mean(map(float,t)) for j,s,m,*t in read('construct.csv') if j==v and m==n]
            assert len(values)==3
            print('create',v,n,round(median(values),2),values)
