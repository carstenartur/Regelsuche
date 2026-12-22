"""Recompute startup-inclusive crossings and a conservative opt-in dispatch profile."""
import csv
import math
from pathlib import Path
from statistics import median
import sys
from collect import sizes, write


def read(folder,name):
    with (folder/name).open() as stream:
        return list(csv.DictReader(stream))


def crossing(points, setup, minimum=1):
    """First measured grid point of a winning suffix, with no interpolation."""
    run = 0
    for calls,credit in reversed(points):
        if credit<=setup:
            break
        run += 1
    return (points[-run][0],points[-run-1][0] if run<len(points) else 0) if run>=minimum else (0,0)


def analyse(folder):
    builds = read(folder,'builds.csv')
    shots = read(folder,'shots.csv')
    setup = {(int(r['block']),int(r['kib'])):int(r['total_ns'])/1000 for r in builds}
    expected = {(b,k) for k in sizes for b in range(5)}
    if (len(builds)!=len(expected) or set(setup)!=expected or
            {(int(r['block']),int(r['kib'])) for r in shots}!=expected or
            len({r['class_sha256'] for r in builds})!=1 or
            any(cost<=0 for cost in setup.values())):
        raise ValueError('inconsistent inputs')
    if not all(int(r['hit'])==int(r['block'])-3 for r in builds if int(r['block'])>=3):
        raise ValueError('incomplete campaign')
    sha = builds[0]['class_sha256']
    points,curves,summary,profile,forecast = [],{},[],[],[]
    for k in sizes:
        step = 32768//k
        for b in range(5):
            group = [r for r in shots if int(r['block'])==b and int(r['kib'])==k]
            gib = 1 if b<3 else {1:4,4:5,16:7,64:8,256:8,1024:7}[k]
            if len(group)!=32*gib+1 or any(int(r['pair'])!=i or int(r['calls'])!=(i*step if i else 1)
                                    for i,r in enumerate(group)):
                raise ValueError((k,b))
            cumulative = []
            packed = vector = 0
            for r in group:
                n = int(r['calls'])
                packed += float(r['packed_us'])
                vector += float(r['vector_us'])
                cumulative.append((n,packed-vector))
                points.append([b,k,n,round(packed/1e6,9),round(vector/1e6,9),round((packed-vector-setup[b,k])/1e6,9)])
            curves[b,k] = cumulative
            cross,prev = crossing(cumulative,setup[b,k])
            summary.append([b,k,n,round(setup[b,k]/1000,4),prev,cross,
                            round(packed/1e6,6),round((vector+setup[b,k])/1e6,6)])
            if b<3:
                # Model from the first GiB only. Last half estimates the marginal saving.
                delta = (cumulative[-1][1]-cumulative[16][1])/(16*step)
                for hit in [0,1]:
                    charge = median(int(x['total_ns'])/1000 for x in builds if int(x['block'])==b and int(x['hit'])==hit)
                    debt = charge-cumulative[-1][1]
                    prediction = 0
                    if delta>0:
                        prediction = max(1,math.floor(n+debt/delta)+1)
                    forecast.append([b,k,hit,n,round(delta,6),round(debt/1e6,6),prediction])
        # Each observed overhead applied to BOTH extended traces as a sensitivity check.
        rules = []
        for source in [3,4]:
            required = [crossing(curves[b,k],setup[source,k],4)[0] for b in [3,4]]
            rules.append(max(required) if min(required)>0 else 0)
        if rules[0] and (not rules[1] or rules[0]<rules[1]):
            raise ValueError('inconsistent cold and stored policy')
        profile.append([k*1024,*rules,'28-ea+29-2360',sha])
    write(folder,'trajectory.csv','block kib calls packed_s vector_s net_saved_s',points)
    write(folder,'crossings.csv','block kib max_calls setup_ms previous first packed_s vector_inclusive_s',summary)
    write(folder,'forecast.csv','block kib hit last_calls tail_saving_us debt_s predicted_calls',forecast)
    write(folder,'profile.csv','bytes build_calls stored_calls vm sha256',profile)


if __name__=='__main__':
    analyse(Path(sys.argv[1]))
