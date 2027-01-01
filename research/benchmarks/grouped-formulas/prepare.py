"""Recreate independent measurement groups and chronological folds."""
from pathlib import Path
import numpy as np
import pandas as pd
import zipfile
from sklearn.model_selection import GroupKFold

def put(name,fold,x,y,g,tr,va,te,blocks,part=None):
    assert not (set(tr)&set(va) or set(tr)&set(te) or set(te)&set(va))
    assert np.isfinite(x).all() and np.isfinite(y).all()
    if name in ['cnc','airfoil','yacht','concrete','battery','grind','power','slump','auto']:
        for a,b in [(tr,va),(tr,te),(va,te)]:
            assert not set(g[a])&set(g[b])
    if part is None: part=np.full(len(y),fold)
    Path('work').mkdir(exist_ok=True)
    np.savez('work/%s-%02d.npz'%(name,fold), train=x[tr], target=y[tr], groups=g[tr], valid=x[va],
             valid_y=y[va], test=x[te], test_y=y[te],ids=te,block=blocks[te],part=part[te])
    print(name,fold,len(tr),len(va),len(te),x.shape[1],len(set(blocks[te])),flush=True)

def grouped(k,x,y,groups,allocation=None):
    g=np.unique(groups,axis=0,return_inverse=True)[1].reshape(-1)
    if allocation is None:
        folds=[idx for _,idx in GroupKFold(5).split(x,y,g)]
    else:
        folds=[np.flatnonzero(allocation==a) for a in range(6)]
    for i,te in enumerate(folds):
        va=folds[(i+1)%len(folds)]
        tr=np.setdiff1d(np.arange(len(y)),np.r_[te,va])
        put(k,i+1,x,y,g,tr,va,te,g)

def readz(name):
    return zipfile.ZipFile('data/'+name+'.zip')

def build():
    for k in ['airfoil','yacht']:
        z=readz(k)
        a=np.loadtxt(z.open(z.namelist()[0]))
        grouped(k,a[:,:-1],a[:,-1],a[:,1:5] if k=='airfoil' else a[:,:5])
    z=readz('concrete')
    a=pd.read_excel(z.open('Concrete_Data.xls')).drop_duplicates().to_numpy(float)
    assert a.shape==(1005,9) and len(np.unique(a[:,:7],axis=0))==428
    grouped('concrete',a[:,:8],a[:,8],a[:,:7])
    z=readz('cnc')
    dfs=[]
    for ex in [1,2]:
        d=pd.read_csv(z.open('Exp%d.csv'%ex))
        d['pair']=d.Tool_ID.rank(method='dense').astype(int)-1
        assert d.groupby('Run_ID').size().eq(6).all()
        assert (d.groupby('Run_ID')[['ap','vc','f','F','Tool_ID']].nunique()==1).all().all()
        dfs.append(d.groupby('Run_ID').mean(numeric_only=True))
    d=pd.concat(dfs)
    assert len(d)==102 and d.Tool_ID.nunique()==12
    grouped('cnc',np.c_[d[['ap','vc','f','F']],d.ap*d.f],d.Ra.to_numpy(),d.Tool_ID.to_numpy(),d.pair.to_numpy())
    z=readz('gas')
    d=pd.concat([pd.read_csv(z.open('gt_%d.csv'%yr)).assign(year=yr) for yr in range(2011,2016)])
    assert d.shape==(36733,12)
    years=d.year.to_numpy()
    g=(years-2011)*100+(d.groupby('year').cumcount().to_numpy()//168)
    for yr in (2013,2014,2015):
        put('gas',yr,d.iloc[:,:9].to_numpy(),d.NOX.to_numpy(),g,np.flatnonzero(years<yr-1),
            np.flatnonzero(years==yr-1),np.flatnonzero(years==yr),g)
    z=readz('air')
    cols=['PT08.S1(CO)','PT08.S2(NMHC)','PT08.S3(NOx)','PT08.S4(NO2)','PT08.S5(O3)','T','RH','AH']
    d=pd.read_csv(z.open('AirQualityUCI.csv'),sep=';',decimal=',').replace(-200,np.nan).dropna(subset=cols+['CO(GT)'])
    dates=pd.to_datetime(d.Date,format='%d/%m/%Y')
    g=((dates-pd.Timestamp('2004-03-01')).dt.days//7).to_numpy()
    for i,start in enumerate(['2004-10-01','2004-12-01','2005-02-01']):
        lo=pd.Timestamp(start)
        val=lo-pd.DateOffset(months=1)
        hi=lo+pd.DateOffset(months=2)
        put('air',i+1,d[cols].to_numpy(),d['CO(GT)'].to_numpy(),g,np.flatnonzero(dates<val),
            np.flatnonzero((dates>=val)&(dates<lo)),np.flatnonzero((dates>=lo)&(dates<hi)),g)
    z=readz('severson')
    root=z.namelist()[0].split('/')[0]+'/data/'
    x,y=[],[]
    for name in ['train','test1','test2']:
        life=np.loadtxt(z.open(root+'cycle_lives/'+name+'_cycle_lives.csv'))
        y.extend(life)
        for i in range(len(life)):
            c=np.loadtxt(z.open(root+name+'/cell%d.csv'%(i+1)),delimiter=',',usecols=(8,48,98))
            delta=c[:,2]-c[:,0]
            x.append([np.log10(np.var(delta)),np.log10(abs(delta.min())),delta.mean(),
                 np.median(delta),np.percentile(delta,90)-np.percentile(delta,10),
                 np.log10(np.var(c[:,1]-c[:,0])),c[-1,0],c[-1,2]])
    ids=np.arange(124)
    va=np.sort(np.random.default_rng(20270101).choice(41,8,replace=False))
    put('battery',1,np.array(x),np.array(y),ids,np.setdiff1d(ids[:41],va),va,
        ids[41:],ids,np.where(ids<84,1,2))
if __name__=='__main__':build()
