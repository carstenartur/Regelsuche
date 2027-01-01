"""Run with PV_Database.xlsx and Mendeley xjs42j8dtf v2 zip, OptimalPV zip."""
import hashlib, io, re, struct, sys, zipfile
import numpy as np
from scipy.io import loadmat

def write(name, v, i):
    order = np.argsort(v)
    v, i = v[order], i[order]
    assert len(v) == len(i) and np.isfinite(v+i).all() and np.all(np.diff(v)>0) and v.min()>=0 and max(v*i)>0, name
    out.write(struct.pack('>H', len(name))+name.encode('ascii')+struct.pack('>i',len(v)))
    out.write(np.asarray([v,i], dtype='>f8').tobytes())

def rows(z, index):
    xml=z.read(f'xl/worksheets/sheet{index}.xml')
    for row in xml.split(b'</row>')[1:-1]:
        yield np.fromstring(b' '.join(re.findall(b'<v>([^<]+)',row)), sep=' ')

with open('curves.bin','wb') as out:
    with zipfile.ZipFile(sys.argv[2]) as z:
        for f in sorted(z.namelist()):
            if not f.endswith('.mat'): continue
            d=loadmat(io.BytesIO(z.read(f)),squeeze_me=True)
            v,i=d['Vpanel'],d['Ipanel']
            name=f.split('/')[-1][:-4]
            if 'ProcessedData/' in f:
                write('processed/'+name,v,i)
            else:
                bins=np.minimum(299,((v-v.min())*300/np.ptp(v)).astype(int))
                count=np.bincount(bins)
                keep=count>0
                write('raw/'+name,*[np.bincount(bins,x)[keep]/count[keep] for x in (v,i)])
    with zipfile.ZipFile(sys.argv[3]) as z:
        for f in z.namelist():
            if not f.endswith('.mat'): continue
            d=loadmat(io.BytesIO(z.read(f)),simplify_cells=True)['data']
            skipped=0
            for j,(v,i) in enumerate(zip(d['Voltage'],d['Current'],strict=True)):
                if np.size(v)<10:
                    skipped+=1
                    continue
                x,inv,count=np.unique(v,return_inverse=True,return_counts=True)
                y=np.bincount(inv,i)/count
                write(f'optimal/{f[:-4]}-{j+1}',x[x>=0],y[x>=0])
            if skipped: print(f,'short records',skipped,flush=True)
    with open(sys.argv[1],'rb') as src:
        assert hashlib.file_digest(src,'sha256').hexdigest()=='69f0af6d7a2e01d1b8899e7c5909c73494100a753c1672a4f1e3e068e2aad338'
    with zipfile.ZipFile(sys.argv[1]) as z:
        v=np.array([row[1] for row in list(rows(z,2))[1:]])
        assert np.allclose(v,np.arange(2071)*.02)
        ref={int(row[0]):row[9] for row in rows(z,1)}
        errors=[]
        for s in range(1,11):
            for row in rows(z,s+2):
                k=int(row[0])
                errors.append(abs(ref.pop(k)-max(v*row[1:])))
                write(f'sim{s:02}/{k}',v,row[1:])
            print(s,len(errors),max(errors),flush=True)
        assert not ref and len(errors)==14400
