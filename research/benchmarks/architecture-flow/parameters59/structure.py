"""Remove the benefit of merely inlining single-use names. Count distinct expanded patterns across programs."""
import ast,csv,re
from collections import Counter

def inspect(text):
    functions={}
    refs=Counter()
    constants=0
    def shape(t):
        if isinstance(t,ast.Name):return t.id
        if isinstance(t,ast.BinOp):return (type(t.op).__name__,shape(t.left),shape(t.right))
        if isinstance(t,ast.Call):
            args=[shape(a) for a in t.args]
            if t.func.id not in functions:return (t.func.id,*args)
            def sub(body):
                if isinstance(body,str):return args[int(body[1:])]
                return (body[0],*(sub(k) for k in body[1:]))
            return sub(functions[t.func.id])
        raise ValueError(t)
    for line in text.splitlines():
        if line.startswith('  let '):
            rhs=line.split(' := ')[1]
            refs.update(re.findall(r'\bt\d+\b',rhs))
            constants+=int(rhs.startswith('f64_'))
        if line.startswith('  def '):
            name=line.split()[1]
            body=ast.parse(line.split(' := ')[1].replace('^','**'),mode='eval').body
            functions[name]=shape(body)
    return sum(k==1 for k in refs.values()),constants,set(functions.values())

freq=Counter()
rows=[]
for r in csv.DictReader(open('size.csv')):
    d=r['dataset']
    p,c,_=inspect(open('base/rs/'+d+'.search').read())
    q,e,f=inspect(open('new/rs/'+d+'.search').read())
    events=csv.reader(open('new/rs/'+d+'.events'),delimiter='\t')
    delta=sum(int(float(v[5])) for v in events if v[1]=='abstract' and v[2]=='SAVED_INLINE_SYMBOLS')
    assert c==e and int(r['before'])-p-(int(r['after'])-q)==delta>=0,d
    assert (delta>0)==(int(r['saved'])>0)
    freq.update(f)
    rows.append(dict(dataset=d,inline_before=int(r['before'])-p,inline_after=int(r['after'])-q,constants=c))
with open('structure.csv','w') as stream:
    w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
print('inline and constants',*[sum(r[k] for r in rows) for k in ('inline_before','inline_after','constants')])
print('patterns',len(freq),sum(k>=2 for k in freq.values()),sum(k>=10 for k in freq.values()))
print('after inlining',Counter((r['inline_before']>r['inline_after'],r['inline_before']<r['inline_after']) for r in rows))
print(freq.most_common(5))
