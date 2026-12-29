"""Score independent test rounds. Usage: python3 score.py output_directory"""
from pathlib import Path
from statistics import median
from itertools import combinations
import sys
import math
import numpy as np
import pandas as pd
from scipy.optimize import isotonic_regression

ROOT = Path(sys.argv[1])
KEY = ['jdk', 'fork', 'size']
MODELS = ['early', 'local', 'batch']
raw = pd.read_csv(ROOT/('raw.csv' if (ROOT/'raw.csv').exists() else 'raw.csv.gz'))


def require(condition):
    if not condition:
        raise ValueError('Incomplete or inconsistent prediction data')


def line(series):
    # Theil-Sen slope and median residual intercept, no test observations.
    slopes = [(series[b]-series[a])/(b-a) for a,b in combinations(series.index, 2)]
    slope = median(slopes)
    cost = median(slope*n - y for n,y in series.items())
    return slope, cost


def pairs(data, phase, grid, rounds, other):
    part = data[data.phase == phase]
    require(set(part.arm) == {0,other} and set(part.n) == set(grid))
    frame = part.pivot(index=['n','trial'], columns='arm', values='ns')
    require(frame.notna().all().all() and len(frame) == len(grid)*rounds)
    require(set(part.trial) == set(range(rounds)))
    return frame


def process(data, early, key):
    size = key[2]
    step = 16384 // size
    warm = pairs(data,'warm',[1048576//size],5,1)
    rate = (warm[0].median()-warm[1].median())/(1048576//size)
    local = data[data.phase=='local']
    require(len(local)==15 and set(local.trial)==set(range(15)))
    fit = pairs(data,'fit',[1,4*step,8*step,16*step],7,2)
    savings = (fit[0]-fit[2]).groupby('n').median()
    models = [(rate, early), (rate, local.ns.median()), line(savings)]
    grid = [step*x for x in [*range(2,21),24,32]]
    test = pairs(data,'test',grid,7,2)
    delta = (test[0]-test[2]).groupby('n').median()
    smooth = isotonic_regression(delta.values).x
    # Interval only. No interpolation between measured points.
    losses = [n for n,y in zip(grid,smooth) if y<=0]
    wins = [n for n,y in zip(grid,smooth) if y>0]
    lo, hi = max(losses,default=0), min(wins,default=math.inf)
    output = dict(zip(KEY,key), lo=lo, hi=hi)
    observed = delta.to_frame('saving_ns')
    observed['smoothed_ns'] = smooth
    observed['n_wins'] = (test[0]>test[2]).groupby('n').sum()
    for name,(slope,cost) in zip(MODELS,models):
        pred = max(1,math.floor(cost/slope)+1) if slope>0 else math.inf
        estimate = delta.index.to_numpy()*slope-cost
        observed[name+'_ns'] = estimate
        output[name+'_rate'] = slope
        output[name+'_cost'] = cost
        output[name+'_n'] = pred
        output[name+'_miss'] = max(0,lo+1-pred,pred-hi)/step if math.isfinite(pred) else math.inf
        output[name+'_errors'] = int(((estimate>0)!=(delta>0)).sum())
        output[name+'_mae'] = np.mean(abs(estimate-delta.to_numpy()))
        output[name+'_regret'] = np.sum(np.where((estimate>0)!=(delta>0),abs(delta),0))
    return output, observed.reset_index().assign(**dict(zip(KEY,key)))


require(set(raw.jdk)=={25,27,28} and set(raw.fork)==set(range(6)))
require(len(raw)==18*(31+3*(15+10+56+294)))
require(raw.notna().all().all() and (raw.ns>0).all() and (raw.gc>=0).all())
require(not raw.duplicated(KEY+['phase','n','trial','arm']).any())
rows, points = [], []
for (jdk,fork),run in raw.groupby(KEY[:2]):
    early = run[run.phase=='early']
    require(len(early)==31 and set(early.trial)==set(range(31)))
    for size in (1024,4096,16384):
        subset = run[run['size']==size]
        require(subset.phase.iloc[-294:].eq('test').all())
        row, obs = process(subset,early.ns.median(),(jdk,fork,size))
        rows.append(row)
        points.append(obs)
require(len(rows)==54)
scores = pd.DataFrame(rows)
scores.to_csv(ROOT/'scores.csv',index=False,float_format='%.4f')
pd.concat(points).to_csv(ROOT/'points.csv',index=False,float_format='%.4f')
for m in MODELS:
    print(m,'wrong decisions',scores[m+'_errors'].sum(),'/ 1134',
          'mean absolute error (ms)',scores[m+'_mae'].mean()/1e6,
          'total regret (ms)',scores[m+'_regret'].sum()/1e6,
          'median grid miss',scores[m+'_miss'].median())
