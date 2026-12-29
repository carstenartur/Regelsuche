"""Secondary checks. Compare only observed crossings, then aggregate by JVM."""
from pathlib import Path
import sys
from statistics import mean
from estimate import read, write


def compare(folder):
    data = read(folder,'forecasts.csv')
    def key(r):
        return r['block'],r['kib'],r['state']
    report = []
    for group,methods in [('holdout',['short','long','local']),('common',['mean1','robust1','mean2','robust2'])]:
        active = [{key(r) for r in data if r['method']==m and r['status']!='ahead'} for m in methods]
        ids = set.intersection(*active)
        baseline = {}
        for m in methods:
            subset = [r for r in data if r['method']==m and key(r) in ids]
            losses = {}
            exact = []
            for r in subset:
                losses.setdefault(key(r)[:2],[]).append(float(r['ape']))
                if r['predicted'] and r['observed']:
                    exact.append(100*abs(int(r['predicted'])/int(r['observed'])-1))
            if not baseline:
                baseline = {j:mean(v) for j,v in losses.items()}
            changes = [mean(v)-baseline[j] for j,v in losses.items()]
            report.append([group,m,len(exact),round(mean(exact),3) if exact else '',
                           len(changes),sum(x<0 for x in changes),sum(x>0 for x in changes)])
    write(folder,'sensitivity.csv','group method complete uncapped_mape jvms improved worse',report)


if __name__=='__main__':
    compare(Path(sys.argv[1]))
