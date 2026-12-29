"""Count compilation log tags, not executed machine instructions."""
from pathlib import Path
import sys
import pandas as pd
from collect import timings


def tags(prefix):
    counts = [0,0]
    with prefix.with_suffix('.xml').open() as stream:
        for line in stream:
            for i,op in enumerate(('_compress_l','_expand_l')):
                counts[i] += line.count(f"<intrinsic id='{op}'")
    return counts


def collect(source,dest):
    rows = []
    for j in [25,27,28]:
        for b in range(2):
            for arm in ['normal','disabled']:
                prefix = source/'intrinsic'/f'{j}-{b}-{arm}'
                vm,shots = timings(prefix,j,b,'SliceShared')
                counts = tags(prefix)
                if arm=='disabled' and any(counts):
                    raise ValueError(prefix)
                rows.append([j,vm,b,arm,*counts,*shots,sum(shots)/5])
    pd.DataFrame(rows,columns='jdk vm block arm compress_tags expand_tags us1 us2 us3 us4 us5 mean_us'.split()).to_csv(
        dest/'intrinsic.csv',index=False,float_format='%.9g')


if __name__=='__main__':
    collect(*map(Path,sys.argv[1:]))
