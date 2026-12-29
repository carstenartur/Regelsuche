"""Align JMH wall measurements with the supplemental worker-only diagnostic."""
from pathlib import Path
import json
import sys
from estimate import read, write


def merge(source,dest):
    allrows,totals = [],[]
    for b in (20,21):
        run, = json.loads((source/f'{b}.json').read_text())
        m = run['primaryMetric']
        series, = m['rawData']
        events = read(source,f'{b}.csv')
        if (len(series)!=322 or len(events)!=322 or m['scoreUnit']!='us/op'
                or run['benchmark']!='qualification.Worker.measure' or run['params']['block']!=str(b)
                or run['warmupIterations']!=0 or run['mode']!='ss' or run['forks']!=1):
            raise ValueError(b)
        for i,(r,us) in enumerate(zip(events,series)):
            pair = i//2
            arm = ['table','vector'][(b+pair+i)%2]
            if (int(r['pair'])!=pair or r['variant']!=arm or int(r['block'])!=b
                    or int(r['calls'])!=(1 if pair==0 else 8191 if pair==1 else 8192)
                    or int(r['task_ns'])<=0):
                raise ValueError((b,i))
            r['wall_us'] = us
            allrows.append(list(r.values()))
        for arm in ('table','vector'):
            for label,lo,hi in [('all',0,161),('firstGiB',0,33),('lastGiB',129,161)]:
                t=[r for r in events if r['variant']==arm and lo<=int(r['pair'])<hi]
                def total(key):
                    return sum(int(r[key]) for r in t)
                wall = sum(r['wall_us'] for r in t)/1e6
                task = total('task_ns')/1e9
                totals.append([b,arm,label,total('calls'),round(wall,6),round(task,6),round(100*task/wall,2),
                               total('voluntary'),total('involuntary'),total('minor_faults'),total('major_faults')])
    write(dest,'worker.csv',' '.join(events[0]),allrows)
    write(dest,'worker_totals.csv','block variant window calls wall_s task_s percent voluntary involuntary minor_faults major_faults',totals)


if __name__=='__main__':
    merge(*map(Path,sys.argv[1:]))
