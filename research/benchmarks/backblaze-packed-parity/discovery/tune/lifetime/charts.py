"""Run after analyze.py. Use only the exported CSV measurements."""
import numpy as np
import matplotlib.pyplot as plt
from analyze import read, names, versions, seeds, sizes
ink,teal,rust,blue,grid='#11354c','#007569','#af450e','#447297','#d9e3ea'
plt.rcParams.update({'text.color':ink,'font.family':'DejaVu Sans','svg.fonttype':'none',
                     'xtick.color':ink,'ytick.color':ink,'font.size':12})

def frame(title,sub,foot):
    fig,axes=plt.subplots(1,2,figsize=(11.6,6.45),sharey=True)
    fig.subplots_adjust(left=.10,right=.965,top=.69,bottom=.22,wspace=.10)
    fig.text(.035,.90,title,size=21,weight='bold')
    fig.text(.035,.82,sub,size=12.8)
    fig.text(.035,.043,foot,size=11.2)
    for ax,v in zip(axes,versions):
        ax.set_title('JDK 27' if v==27 else 'JDK 28 EA',size=14,weight='bold',color=ink,pad=11)
        ax.spines[:].set_visible(False)
        ax.set_axisbelow(True)
        ax.tick_params(length=0,pad=6)
        ax.grid(color=grid)
    return fig,axes

def save(fig,key):
    fig.savefig('compact-'+key+'.png',dpi=250,facecolor='white')
    plt.close(fig)

fig,axes=frame('When Does Compact Recover Its Early Deficit?',
    'Packed time minus Compact time in milliseconds   /   4 KiB per shard   /   Each line pairs two fresh JVMs',
    'JMH single shot   /   AMD EPYC 9V74   /   Five pairs per JDK. The thick line shows the median at each checkpoint.')
for v,ax in zip(versions,axes):
    rows={(int(s),n):np.array(times,dtype=float) for s,n,z,total,*times in read(f'traces{v}.csv') if int(z)==4096}
    x=[1]+list(range(256,32769,256))
    y=np.array([(rows[s,names[0]]-rows[s,names[1]])/1e6 for s in seeds])
    ax.axhline(0,color=ink,lw=1.5)
    ax.plot(x,y.T,color=blue,lw=1.2,alpha=.55)
    ax.plot(x,np.median(y,axis=0),color=teal,lw=3)
    ax.set_xticks([0,8192,16384,24576,32768],['0','8,192','16,384','24,576','32,768'])
    ax.tick_params(axis='x',labelsize=10.4)
    ax.set_xlim(0,32768)
fig.text(.53,.108,'Completed calls     /     Above zero, Compact leads. Below zero, Packed leads.',ha='center',size=12)
save(fig,'balance')
fig,axes=frame('How Many Calls Does Each Shard Size Need?',
    'First checkpoint where Compact stays ahead through the end of the run   /   Each dot represents one pair',
    'Five pairs per row   /   Each tick multiplies the call count by four. Each run processes 128 MiB per data shard.')
for v,ax in zip(versions,axes):
    ax.set_xscale('log',base=2)
    for row in read('summary.csv'):
        if int(row[0])!=v: continue
        i=sizes.index(int(row[1]))
        for offset,val in zip([-.24,-.12,0,.12,.24],row[7:12]):
            ax.scatter(int(val) if val else int(row[6])*128,i+offset,marker='o' if val else '>',color=blue if val else rust,s=32)
        if row[12]:
            ax.scatter(int(row[12]),i,marker='D',s=82,color=teal,edgecolors='white',zorder=4)
    ax.set_yticks(range(4),['1 KiB','4 KiB','16 KiB','64 KiB'])
    ax.set_ylim(3.55,-.55)
    ax.set_xlim(230,150000)
    ticks=[512,2048,8192,32768,131072]
    ax.set_xticks(ticks,[f'{n:,}' for n in ticks])
    ax.tick_params(axis='x',labelsize=10.5)
fig.text(.53,.108,'Calls     /     Diamonds show medians. A triangle means no lasting lead by the final checkpoint.',ha='center',size=11.8)
save(fig,'sizes')
