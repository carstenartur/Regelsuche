"""Export and plot individual Compact calls, with compilation completion markers."""
import csv
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from statistics import median
import matplotlib.pyplot as plt
from analyze import read, write, versions

def extract():
    times=[]
    jit=[]
    for v in versions:
        for seed in range(9201,9204):
            path=Path(f'{v}/zoom{seed}')
            rows=list(csv.reader(path.with_suffix('.csv').open()))[1:]
            compiled={}
            for _,e in ET.iterparse(path.with_suffix('.xml')):
                if e.tag=='nmethod':
                    compiled[e.get('compile_id')]=e.get('method','').replace(' ','.')
                e.clear()
            starts=[]
            ends=[]
            for row in rows:
                if row[0]=='interval':
                    starts.append(int(row[1]))
                    ends.append(int(row[2]))
                    assert len(starts)==int(row[3])
                else:
                    if row[0]=='jdk.Compilation':
                        assert compiled[row[5]].startswith(row[4]+'.')
                    jit.append([v,seed,*row])
            assert len(starts)==512
            times.extend([[v,seed,'start',*starts],[v,seed,'end',*ends]])
    write('zoom.csv','jdk seed boundary '+' '.join(f'call{i}_ns' for i in range(1,513)),times)
    write('compiler.csv','jdk seed kind start_ns end_ns through_call method compile_id level osr reason',jit)

if '--extract' in sys.argv:
    extract()
ink,teal,rust,blue,grid='#11354c','#007569','#af450e','#447297','#d9e3ea'
fig,axes=plt.subplots(1,2,figsize=(11.6,6.45),sharey=True)
fig.subplots_adjust(left=.113,right=.96,top=.69,bottom=.22,wspace=.10)
fig.text(.035,.90,'What Happens During the First 512 Calls?',size=21,weight='bold',color=ink)
fig.text(.035,.82,'One dot per Compact call in a fresh JVM   /   4 KiB per shard   /   Each vertical step is a factor of ten',size=12.4,color=ink)
for ax,v in zip(axes,versions):
    ax.set_title('JDK 27' if v==27 else 'JDK 28 EA',size=14,weight='bold',color=ink,pad=11)
    ax.spines[:].set_visible(False)
    ax.set_axisbelow(True)
    ax.tick_params(length=0,pad=6,colors=ink,labelsize=11)
    ax.grid(color=grid)
    ax.set_yscale('log')
    ax.set_xticks([1,128,256,384,512])
    ax.set_xlim(-8,521)
    for seed in range(9201,9204):
        rows=[list(map(int,r[3:])) for r in read('zoom.csv') if int(r[0])==v and int(r[1])==seed]
        times=[(b-a)/1000 for a,b in zip(*rows)]
        assert len(times)==512 and min(times)>0
        events=[r for r in read('compiler.csv') if int(r[0])==v and int(r[1])==seed and r[6]=='tuning.CompactPREFERRED.run']
        print(v,seed,round(times[0]),round(median(times[1:33]),2),round(median(times[-32:]),2),[(r[2],r[5],r[8:]) for r in events])
        if seed!=9201: continue
        ax.scatter(range(1,513),times,s=9,color=blue,alpha=.72,linewidths=0)
        for r in events:
            if r[2]=='jdk.Compilation' and r[8]=='4' and int(r[5])>0:
                ax.axvline(int(r[5]),lw=1.5,color=rust,linestyle='--')
    ax.set_yticks([1,10,100,1000,10000,100000,1000000],['1 µs','10 µs','100 µs','1 ms','10 ms','100 ms','1 s'])
fig.text(.53,.113,'Call number     /     Dashed lines mark calls during which a level 4 compilation of Compact.run finished.',ha='center',color=ink,size=11.4)
fig.text(.035,.043,'JFR diagnostic runs   /   First of three forks on each JDK   /   Includes instrumentation. The first call creates the adapter.',size=11.2,color=ink)
fig.savefig('compact-jit.png',dpi=250,facecolor='white')
