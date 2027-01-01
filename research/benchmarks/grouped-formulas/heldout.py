"""New measurement series. Group and time boundaries are set before model selection."""
from prepare import put,grouped,readz
import numpy as np
import pandas as pd
from pathlib import Path
from hashlib import sha256
from urllib.request import urlopen
files={
    'power':('294/combined+cycle+power+plant','cc7b2a4977c0a44e8221c91d9a7e5746b3c68186cff7e5c61c70af6432b98c7a'),
    'slump':('182/concrete+slump+test','68d6a6813261bf8ecf79d8d7cc82b665bd5e9e6800c7705a16e671688c78e491'),
    'auto':('9/auto+mpg','5fc1507522b73b8050d3aa45df51eefe1b666ae5f428a5f1347b6483339f1003')}
for k,(url,digest) in files.items():
    path=Path('data')/(k+'.zip')
    if not path.exists():
        with urlopen('https://archive.ics.uci.edu/static/public/'+url+'.zip',timeout=90) as stream:
            data=stream.read()
        if sha256(data).hexdigest()!=digest:raise ValueError(k)
        path.write_bytes(data)
    if sha256(path.read_bytes()).hexdigest()!=digest:raise ValueError(k)
with readz('power') as z:
    a=pd.read_excel(z.open('CCPP/Folds5x2_pp.xlsx'),sheet_name=0).drop_duplicates().to_numpy(float)
    assert a.shape==(9527,5)
    grouped('power',a[:,:4],a[:,4],np.floor(a[:,0]))
with readz('slump') as z:
    a=pd.read_csv(z.open('slump_test.data')).to_numpy(float)
    assert a.shape==(103,11)
    grouped('slump',a[:,1:8],a[:,8],a[:,1:8])
with readz('auto') as z:
    a=pd.read_csv(z.open('auto-mpg.data'),header=None,sep=r'\s+',na_values='?',usecols=range(8)).dropna().to_numpy(float)
    assert a.shape==(392,8)
    year=a[:,6].astype(int)+1900
    put('auto',1,a[:,1:],a[:,0],year,np.flatnonzero(year<1978),np.flatnonzero((year>=1978)&(year<1980)),
        np.flatnonzero(year>=1980),year,year)
