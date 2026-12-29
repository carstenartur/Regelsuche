"""Generate article figures from archived results. Run in this directory."""
import csv
from statistics import median,mean
import numpy as np
import matplotlib.pyplot as plt
from matplotlib.ticker import StrMethodFormatter

def read(name):
    with open('../data/'+name+'.csv') as f:
        return list(csv.reader(f))[1:]

ink,teal,rust,blue,grid='#11354c','#007569','#af450e','#447297','#d9e3ea'
plt.rcParams.update({'text.color':ink,'font.family':'DejaVu Sans','xtick.color':ink,'ytick.color':ink,'font.size':13})
def frame(title,sub,foot,h=6):
    global fig
    fig=plt.figure(figsize=(12,h))
    for y,t,z in [(.9,title,21),(.817,sub,13),(.044,foot,12)]:
        fig.text(.035,y,t,size=z,weight='bold' if z==21 else 'normal')
def axes(x,y,w,h):
    a=fig.add_axes((x,y,w,h))
    a.spines[:].set_visible(False)
    a.tick_params(length=0,pad=6)
    a.set_axisbelow(True)
    return a
def save(n):
    fig.savefig('reuse-'+n+'.png',dpi=200,facecolor='white')
    plt.close(fig)

P,C='Packed','CompactPREFERRED'
frame('Which Encoder Finishes First?', 'JDK 28 EA   /   4 KiB per shard   /   Shorter bars win within each pair. Each pair has its own scale.',
      'JMH 1.37   /   Medians of three forks per bar. Dots show individual forks. Fresh batches include first use.')
for i,(stage,batch,label,u) in enumerate([('warm',0,'One warm call','µs'),('cold',4096,'First 4,096 calls','ms'),('cold',32768,'First 32,768 calls','ms')]):
    a=axes(.036+i*.322,.15,.284,.52)
    a.set_title(label,color=ink,weight='bold',pad=14)
    a.axis('off')
    vals=[]
    for n in [P,C]:
        rows=[(s,float(t)) for j,m,s,e,b,_,t in read('initial') if j=='28' and m==stage and e==n and int(b)==batch]
        vals.append([mean(t for s,t in rows if s==k)/(1000 if batch else 1) for k in sorted(set(s for s,t in rows))])
    lim=max(map(max,vals))*1.04
    a.set(xlim=(0,lim),ylim=(-.37,1.8))
    for j,(r,c,n) in enumerate(zip(vals,[rust,teal],['Packed','Compact'])):
        y=1-j
        a.barh(y,median(r),height=.27,color=c)
        a.scatter(r,[y]*3,color='white',edgecolor=ink,zorder=4,s=60)
        a.text(0,y+.26,n,color=c,weight='bold')
        a.text(lim,y+.26,(f'{median(r):.2f}' if not batch else f'{median(r):,.0f}')+' '+u,ha='right',weight='bold')
save('winner')

frame('Three Ways to Compute the Same Parity Bytes','At one byte offset, each input contributes to three outputs. A and B are bytes from two inputs.',
      'The coefficients come from the 17 + 3 matrix. Tₖ[x] represents multiplication by k in the coding field.',6.25)
for i,(title,sub,lines,end,c) in enumerate([
    ('Backblaze','Look up each contribution',['P1     T₁₄₈[A]   ⊕   T₁₄₈[B]','P2     T₂₁₅[A]   ⊕   T₄₈[B]','P3     T₁₆₄[A]   ⊕   T₆₇[B]'],'51 lookups per offset',blue),
    ('Packed','Pack one column into an int',['A   T₁₄₈[A] | T₂₁₅[A] | T₁₆₄[A]','B   T₁₄₈[B] | T₄₈[B] | T₆₇[B]','XOR the packed words'],'17 lookups per offset',rust),
    ('Compact','Group equal factors in a row',['P1     T₁₄₈[A ⊕ B]','Split into two 4-bit lookups','Process 64 offsets at once'],'27 groups across 3 rows',teal)]):
    x=.034+i*.324
    fig.text(x,.676,title,size=18,color=c,weight='bold')
    fig.text(x,.603,sub,size=12.4)
    for k,line in enumerate(lines):
        fig.text(x,.49-k*.107,line,size=12.7,color=ink)
    fig.text(x,.153,end,weight='bold',color=c,size=13)
save('loops')

frame('When Does Each Call Get Faster?', 'Compact on JDK 28 EA   /   4 KiB per shard   /   One dot per call. Each vertical step is a factor of ten.',
      'JFR diagnostic forks 9201–9203. Lines mark completion of regular level 4 compilation of CompactPREFERRED.run.')
for j,s in enumerate(['9201','9202','9203']):
    a=axes(.107+j*.297,.21,.264,.46)
    start,end=[np.array(t,dtype=float) for v,k,_,*t in read('zoom') if v=='28' and k==s]
    stop,=[int(r[5]) for r in read('compiler') if r[:2]==['28',s] and r[6].endswith('PREFERRED.run') and r[8:10]==['4','false']]
    a.scatter(np.arange(1,513),(end-start)/1000,s=6,color=blue)
    a.set(yscale='log',ylim=(1,1e6),xlim=(0,520),xticks=[1,128,256,384,512])
    a.set_yticks(10**np.arange(7),['1 µs','10 µs','100 µs','1 ms','10 ms','100 ms','1 s'] if not j else ['']*7)
    a.minorticks_off()
    a.grid(color=grid)
    a.axvline(stop,ls='--',color=rust)
    a.set_title(f'Run {j+1}   /   Call {stop}',weight='bold',color=rust,size=14,pad=13)
fig.text(.53,.113,'Call number',ha='center')
save('jit')

frame('A Fast Loop Can Still Be Behind','JDK 28 EA   /   4 KiB per shard   /   Cumulative time saved by Compact in milliseconds',
      'Five pairs of fresh JVMs. The highlighted pair is seed 9003. The faint spike at the end belongs to another pair.',6.6)
a=axes(.102,.19,.852,.56)
a.set(xlim=(0,32768),ylim=(-825,1250),xticks=[0,4096,8192,12288,16384,20480,24576,28672,32768],yticks=[-750,-500,-250,0,250,500,750,1000,1250])
a.xaxis.set_major_formatter(StrMethodFormatter('{x:,.0f}'))
a.axhspan(-825,0,color='#fff3ed')
a.axhspan(0,1250,color='#edf9f7')
a.axhline(0,color=ink)
a.grid(axis='y',color=grid)
for s in range(9001,9006):
    d={n:np.array(t,dtype=float) for k,n,b,_,*t in read('traces28') if int(k)==s and b=='4096'}
    y=(d[P]-d[C])/1e6
    x=np.arange(129)*256
    x[0]=1
    a.plot(x,y,color=teal if s==9003 else '#a2baca',lw=3 if s==9003 else 1.2,zorder=4 if s==9003 else 2)
    if s==9003:
        for i,tx,ty in [(1,4200,-735),(65,8600,490),(128,20480,975)]:
            a.scatter(x[i],y[i],color=ink,s=55,zorder=6,clip_on=False)
            a.annotate(f'{x[i]:,} calls  /  {y[i]:+.1f} ms',(x[i],y[i]),xytext=(tx,ty),arrowprops=dict(arrowstyle='->',color=ink),weight='bold',size=12,zorder=5)
a.text(650,1050,'Compact leads',color=teal,weight='bold')
a.text(31400,-670,'Packed leads',color=rust,weight='bold',ha='right')
fig.text(.52,.105,'Completed calls',ha='center')
save('lead')

frame('Fewer Calls Can Mean More Data','Median checkpoint for a lasting Compact lead   /   JDK 28 EA   /   Five pairs per size',
      'Each pair processed 128 MiB per input shard. At 64 KiB, four pairs crossed and one still trailed at the end.')
for j,label in enumerate(['Calls','MiB per input shard']):
    a=axes(.11+j*.48,.18,.365,.50)
    rows=[r for r in read('summary') if r[0]=='28']
    vals=[int(r[-2])*(int(r[1])/2**20 if j else 1) for r in rows]
    a.set_yticks(range(4),['1 KiB','4 KiB','16 KiB','64 KiB'])
    a.set_title(label,color=ink,weight='bold',pad=12)
    a.set(xticks=[],xlim=(0,max(vals)*1.32))
    a.invert_yaxis()
    a.barh(range(4),vals,color=teal if j else blue,height=.53)
    for i,b in enumerate(vals):
        a.text(b+max(vals)*.035,i,f'{b:,.0f}',va='center',weight='bold')
save('volume')

def local(name):
    with open(name+'.csv') as f:
        return list(csv.reader(f))[1:]

frame('How Close Was the Forecast?', 'Each row pairs two fresh JVMs. The circle uses call 1. The square uses the first 256 calls. The diamond is observed.',
      'Calls at 4 KiB per shard   /   Earlier warm measurements supply the rate. All ten pairs crossed by the end.',6.4)
for j,v in enumerate(['27','28']):
    a=axes(.08+j*.48,.215,.39,.45)
    a.set_title(['JDK 27','JDK 28 EA'][j],color=ink,weight='bold',pad=12)
    a.set_yticks(range(5),[f'#{i}' for i in range(1,6)])
    rows=[r for r in local('forecasts') if r[0]==v]
    a.set(xlim=(-500,34500),xticks=[0,8192,16384,24576,32768],ylim=(4.5,-.5))
    a.xaxis.set_major_formatter(StrMethodFormatter('{x:,.0f}'))
    a.tick_params(labelsize=11)
    a.grid(axis='x',color=grid)
    for i,(_,s,t,f,g,*_) in enumerate(rows):
        if float(g)>34000 or float(f)>34000: raise ValueError('extend axis')
        x=float(t or 32768)
        a.plot([min(x,float(f),float(g)),max(x,float(f),float(g))],[i,i],color='#a0b7c8')
        for val,mark,c,dy in [(f,'o',rust,-.12),(g,'s',blue,.12),(x,'D' if t else '>',teal,0)]:
            a.scatter(float(val),i+dy,marker=mark,color=c,edgecolor='white',s=106,zorder=3)
for i,(c,t) in enumerate([(rust,'●  After 1 call'),(blue,'■  After 256 calls'),(teal,'◆  Actual checkpoint')]):
    fig.text(.17+i*.255,.123,t,color=c,weight='bold')
save('prediction')

frame('How Much Does Reuse Save?', 'Compact   /   Warm JVM   /   Microseconds per encode   /   Median of three fork means, with individual forks',
      '4 KiB per shard   /   One buffer set holds 80 KiB. Rotating through 1,024 sets touches 80 MiB of array payload.',6.35)
for j,v in enumerate(['27','28']):
    a=axes(.235+j*.388,.205,.338,.49)
    a.set_title(['JDK 27','JDK 28 EA'][j],color=ink,weight='bold',pad=12)
    vals=[[mean(map(float,t)) for k,s,n,*t in local('construct') if k==v and n==C]]
    for batch,slots in [(1,1),(16,1),(0,1),(0,64),(0,1024)]:
        vals.append([mean(map(float,t))/max(batch,1) for k,s,n,b,q,*t in local('ready') if k==v and n==C and int(b)==batch and int(q)==slots])
    labels=['New codec + loop','New loop per call','New loop per 16 calls','Reuse, 1 set','Reuse, 64 sets','Reuse, 1,024 sets']
    a.set_yticks(range(6),labels if j==0 else ['']*6)
    a.invert_yaxis()
    a.set_xticks([])
    limit=max(100, max(mean(map(float,t)) for k,s,n,*t in local('construct') if n==C))
    a.set_xlim(0,limit*1.35)
    for i,r in enumerate(vals):
        a.barh(i,median(r),height=.56,color=rust if i<3 else teal)
        a.scatter(r,[i]*3,color='white',edgecolor=ink,zorder=4,s=40)
        a.text(limit*1.32,i,f'{median(r):.2f}',ha='right',va='center',weight='bold')
save('buffers')

frame('Three Batch Sizes, Three Winners','JDK 28 EA   /   Total encoding time in milliseconds   /   Compare within each panel. The scale changes with batch size.',
      'Median of five fresh JVMs per loop. Dots show individual results at successive checkpoints in the same runs.')
for i,k in enumerate([1,16,128]):
    a=axes(.036+i*.322,.135,.282,.548)
    a.set_title(f'{256*k:,} calls',color=ink,weight='bold',pad=12)
    a.axis('off')
    vals=[[int(t[k])/1e6 for v,s,m,u,*t in local('fresh') if v=='28' and m==n] for n in ['Original',P,C]]
    lim=max(map(max,vals))*1.04
    a.set(xlim=(0,lim),ylim=(-.37,2.7))
    for j,(r,c,n) in enumerate(zip(vals,[blue,rust,teal],['Backblaze','Packed','Compact'])):
        y=2-j
        a.barh(y,median(r),height=.26,color=c)
        a.scatter(r,[y]*5,color='white',edgecolor=ink,zorder=4,s=38)
        a.text(0,y+.24,n,color=c,weight='bold')
        a.text(lim,y+.24,f'{median(r):,.1f}',ha='right',weight='bold')
save('three')
