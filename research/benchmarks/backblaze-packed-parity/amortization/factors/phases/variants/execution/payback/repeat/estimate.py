"""Reproduce the paired estimates, forecasts and horizon-limited scores using stdlib."""
from pathlib import Path
from statistics import median, mean
from math import floor, inf, isfinite
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from analyse import read, crossing
from collect import sizes, write

blocks = range(10,16)
gib = dict(zip(sizes,(4,5,7,8,8,7)))
states = ('build','hit')


def checkpoint(points, cost):
    return crossing(points,cost)[0] or inf


def forecast(points, cost, end, robust):
    """Only use observations through end. A tie is not a win."""
    prefix = points[:end+1]
    if prefix[-1][1]>cost:
        return 'ahead',checkpoint(prefix,cost)
    window = prefix[end//2:]
    def slope(a,b):
        return (b[1]-a[1])/(b[0]-a[0])
    rate = (median(slope(a,b) for i,a in enumerate(window) for b in window[i+1:])
            if robust else slope(window[0],window[-1]))
    if rate<=0:
        return 'no_slope',inf
    n,saved = prefix[-1]
    return 'forecast',n+floor((cost-saved)/rate)+1


def score(pred, observed, horizon):
    a,b = min(pred,horizon),min(observed,horizon)
    return abs(a-b)/b*100, int(a<b)


def show(v):
    return int(v) if isfinite(v) else ''


def load_runs(folder):
    costs = read(folder,'costs.csv')
    shots = read(folder,'shots.csv')
    expected = {(b,k) for k in sizes for b in blocks}
    charges = {(int(r['block']),int(r['kib'])):tuple(int(r[s+'_ns'])/1000 for s in states)
               for r in costs}
    if set(charges)!=expected or len(costs)!=len(expected):
        raise ValueError('incomplete cost grid')
    curves = {key:[] for key in expected}
    for r in shots:
        b,k = int(r['block']),int(r['kib'])
        series = curves[b,k]
        i = len(series)
        calls = int(r['calls'])
        a,v = float(r['packed_us']),float(r['vector_us'])
        if (int(r['pair'])!=i or calls!=max(1,i*32768//k) or
                int(r['packed_first'])!=(1-(b+i)%2) or not (0<a<inf and 0<v<inf)):
            raise ValueError((b,k,i))
        series.append((calls,(series[-1][1] if series else 0)+(a-v)))
    for (b,k),series in curves.items():
        if len(series)!=32*gib[k]+1 or not 0<charges[b,k][1]<charges[b,k][0]:
            raise ValueError((b,k))
    return charges,curves


def historical(parent):
    old = read(parent,'forecast.csv')
    curves = read(parent,'trajectory.csv')
    builds = read(parent,'builds.csv')
    prior = {}
    for k in sizes:
        for h,state in enumerate(states):
            estimates = [int(r['predicted_calls']) for r in old if int(r['kib'])==k and int(r['hit'])==h]
            if len(estimates)!=3 or min(estimates)<=0:
                raise ValueError('missing old forecasts')
            price, = [int(r['total_ns'])/1000 for r in builds if int(r['kib'])==k and int(r['block'])==3+h]
            projected = []
            for block in (3,4):
                points = [(int(r['calls']),(float(r['packed_s'])-float(r['vector_s']))*1e6)
                          for r in curves if int(r['block'])==block and int(r['kib'])==k]
                projected.append(checkpoint(points,price))
            prior[k,state] = dict(short=median(estimates),long=median(projected))
    return prior


def evaluate(folder):
    charges,curves = load_runs(folder)
    prior = historical(Path(__file__).resolve().parent.parent/'data')
    results,summary,projections = [],[],[]
    for k in sizes:
        for h,state in enumerate(states):
            outcomes = []
            horizon = gib[k]*1048576//k
            for b in blocks:
                points,cost = curves[b,k],charges[b,k][h]
                observed = checkpoint(points,cost)
                outcomes.append(observed)
                results.append([k,state,b,horizon,show(observed),show(crossing(points,cost)[1] or inf),
                                round((points[-1][1]-cost)/1e6,6)])
                def record(method,kind,value):
                    loss,early = score(value,observed,horizon)
                    projections.append([k,state,b,method,kind,show(value),show(observed),loss,early])
                for name,pred in prior[k,state].items():
                    record(name,'prior',pred)
                if b>=13:
                    record('local','prior',median(outcomes[:3]))
                for depth in (1,2):
                    for robust in (False,True):
                        name = ('robust' if robust else 'mean')+str(depth)
                        record(name,*forecast(points,cost,32*depth,robust))
            summary.append([k,state,horizon,32768//k,len(outcomes)-outcomes.count(inf),
                            show(min(outcomes)),show(median(outcomes)),show(max(outcomes))])
    write(folder,'estimates.csv','kib state block horizon first previous final_saved_s',results)
    write(folder,'summary.csv','kib state horizon step wins min median max',summary)
    write(folder,'forecasts.csv','kib state block method status predicted observed ape early',projections)
    scores = []
    eligible = {tuple(r[:3]) for r in projections if r[3]=='mean2' and r[4]!='ahead'}
    eligible &= {tuple(r[:3]) for r in projections if r[3]=='mean1' and r[4]!='ahead'}
    for group,methods in [('holdout',['short','long','local']),('all',['short','long']),
                          ('prefix1',['mean1','robust1']),('prefix2',['mean2','robust2']),
                          ('common',['mean1','robust1','mean2','robust2'])]:
        for state in (*states,'both'):
            for method in methods:
                selected = [r for r in projections if r[3]==method and (state=='both' or state==r[1])
                            and (group!='holdout' or r[2]>=13) and r[4]!='ahead'
                            and (group!='common' or tuple(r[:3]) in eligible)]
                loss = [r[-2] for r in selected]
                scores.append([group,state,method,len(loss),sum(r[5]=='' for r in selected),
                               sum(r[6]=='' for r in selected),sum(r[-1] for r in selected),
                               round(mean(loss),3) if loss else '',round(median(loss),3) if loss else ''])
    write(folder,'scores.csv','group state method n no_prediction censored early mape median_ape',scores)


if __name__=='__main__':
    evaluate(Path(sys.argv[1]))
