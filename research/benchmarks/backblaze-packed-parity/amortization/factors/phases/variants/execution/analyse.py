from pathlib import Path
import sys
import pandas as pd
from collect import names


def analyse(folder):
    result = []
    blocks = []
    for j in [25,27,28]:
        raw = pd.read_csv(folder/f'{j}.csv.gz')
        for mode,group in raw.groupby('mode'):
            isolated = mode=='isolated'
            g = group.groupby(['block','variant'])
            if len(g)!=24 or not g.size().eq(5 if isolated else 80).all():
                raise ValueError((j,mode))
            wall = (g.us.mean() if isolated else g.us.median()).unstack()
            cpu = g.cpu_ns.median().unstack()/1000
            alloc = g.bytes.median().unstack()
            for v in names:
                plain = v.replace('Shared','Plain')
                for b in range(3):
                    blocks.append([j,mode,v,b,wall[v][b],cpu[v][b],alloc[v][b]])
                result.append([j,mode,v,wall[v].median(),wall[v].min(),wall[v].max(),
                               None if isolated else cpu[v].median(),None if isolated else alloc[v].median(),(wall[v]/wall.Packed).median(),
                               (wall[v]/wall[plain]).median(),(wall[v]<wall[plain]).sum(),
                               None if isolated else (cpu[v]/cpu[plain]).median()])
    pd.DataFrame(result,columns=('jdk mode variant wall_us min_us max_us cpu_us bytes '
        'ratio_packed ratio_plain wins_plain cpu_ratio_plain').split()).to_csv(
        folder/'summary.csv',index=False,float_format='%.8g')
    pd.DataFrame(blocks,columns='jdk mode variant block wall_us cpu_us bytes'.split()).to_csv(
        folder/'forks.csv',index=False,float_format='%.9g')


if __name__=='__main__':
    analyse(Path(sys.argv[1]))
