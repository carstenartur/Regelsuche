"""Translate fitted numeric regressors to existing SearchFlow expressions, without test labels."""
import csv,struct
from pathlib import Path
import numpy as np,json

def literal(v):
    assert np.isfinite(v)
    return 'f64_'+struct.pack('>d',v).hex()
def bind(expr):
    name='v'+str(len(lines))
    lines.append(f'let {name} : Real := {expr}')
    return name
def total(items):
    if len(items)==1:return items[0]
    h=len(items)//2
    return bind('('+total(items[:h])+' + '+total(items[h:])+')')
def cut(j,c,l,r):
    return bind(f'split(x{j},{literal(c)},{l},{r})')
def boundary(c,strict=False):
    # Largest double rounded by conversion to float32 to the low side of the split.
    b=np.float32(c)
    if float(b)>c or (strict and float(b)==c): b=np.nextafter(b,np.float32(-np.inf))
    mid=(float(b)+float(np.nextafter(b,np.float32(np.inf))))/2
    return mid if np.float32(mid)==b else np.nextafter(mid,-np.inf)
def sk(t,i=0):
    if t.children_left[i]<0:return literal(t.value[i,0,0])
    return cut(t.feature[i],boundary(t.threshold[i]),sk(t,t.children_left[i]),sk(t,t.children_right[i]))
def hist(nodes,i=0):
    n=nodes[i]
    if n['is_leaf']:return literal(n['value'])
    return cut(n['feature_idx'],n['num_threshold'],hist(nodes,n['left']),hist(nodes,n['right']))
def light(n):
    if 'leaf_value' in n:return literal(n['leaf_value'])
    assert n['decision_type']=='<='
    return cut(n['split_feature'],n['threshold'],light(n['left_child']),light(n['right_child']))
def cat(t,i=0,p=0):
    if i==len(t['splits'] or []):return literal(t['leaf_values'][p])
    s=t['splits'][i]
    return cut(s['float_feature_index'],boundary(float(s['border'])),cat(t,i+1,p),cat(t,i+1,p+(1<<i)))
def xgb(n):
    if 'leaf' in n:return literal(float(np.float32(n['leaf'])))
    children={t['nodeid']:t for t in n['children']}
    return cut(int(n['split'][1:]),boundary(float(np.float32(n['split_condition'])),True),
               xgb(children[n['yes']]),xgb(children[n['no']]))
def translate(key,m):
    if key=='linear':
        return total([literal(m.intercept_)]+[f'({literal(v)} * x{i})' for i,v in enumerate(m.coef_)])
    if key=='kernel':
        scale,model=m.steps[0][1],m.steps[1][1]
        z=[bind(f'((x{i} - {literal(a)}) / {literal(b)})') for i,(a,b) in enumerate(zip(scale.mean_,scale.scale_))]
        terms=[]
        for center,w in zip(model.X_fit_,model.dual_coef_):
            diff=[bind(f'({a} - {literal(b)})') for a,b in zip(z,center)]
            norm=total([f'({v} * {v})' for v in diff])
            terms.append(bind(f'({literal(w)} * exp({literal(-1/len(z))} * {norm}))'))
        return total(terms)
    if key in ['forest','extra']:
        return bind(f'({total([sk(t.tree_) for t in m.estimators_])} / {literal(len(m.estimators_))})')
    if key=='hist':
        return total([literal(m._baseline_prediction.item())]+[hist(t[0].nodes) for t in m._predictors])
    if key=='lgb':return total([light(t['tree_structure']) for t in m.booster_.dump_model()['tree_info']])
    if key=='cat':
        m.save_model('cat.json',format='json')
        info=json.load(open('cat.json'))
        scale,bias=info['scale_and_bias']
        trees=total([cat(t) for t in info['oblivious_trees']])
        return bind(f'({literal(bias[0])} + ({literal(scale)} * {trees}))')
    if key=='xgb':
        b=m.get_booster()
        base=json.loads(b.save_config())['learner']['learner_model_param']['base_score']
        return total([literal(float(np.float32(base.strip('[]'))))]+[xgb(json.loads(t)) for t in b.get_dump(dump_format='json')])
    raise ValueError(key)
def emit(f,key,m,x,t):
    global lines
    lines=[]
    pred=m.predict(np.vstack([x,t]))
    old=json.load(open(Path('prior',f.stem+'.json')))[key][1]
    np.testing.assert_allclose(pred[len(x):],old,rtol=1e-12,atol=1e-12)
    root=translate(key,m)
    path=Path('witness',f.stem)
    Path(str(path)+'.search').write_text('search check : Search := by\nbudget 37000\nlimit 8192\n'+'\n'.join(lines)+'\noffer '+root+'\n')
    Path(str(path)+'.pred').write_text('\n'.join(map(str,pred.tolist())))
    print(f.stem,key,len(lines),flush=True)
cases={r['dataset'] for r in csv.DictReader(open('diagnosis.csv')) if float(r['menu_gap'])>1e-8}
winner={r['dataset']:r['best'] for r in csv.DictReader(open('forecast.csv')) if r['dataset'] in cases}
assert len(winner)==41
import warnings
from sklearn.linear_model import Ridge,LinearRegression
from sklearn.ensemble import ExtraTreesRegressor, RandomForestRegressor,HistGradientBoostingRegressor
from sklearn.kernel_ridge import KernelRidge
from xgboost import XGBRegressor
from lightgbm import LGBMRegressor
from catboost import CatBoostRegressor
warnings.filterwarnings('ignore')
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import make_pipeline
import os
assert len(os.sched_getaffinity(0))==1
for f in sorted(Path('train').glob('*.csv')):
    a=np.loadtxt(f,delimiter=',',ndmin=2)
    x,y=a[:,:-1],a[:,-1]
    t=np.loadtxt(Path('test')/f.name,delimiter=',',ndmin=2)
    for key,m in dict(mean=None,linear=LinearRegression(),ridge=make_pipeline(StandardScaler(),Ridge()),
            kernel=make_pipeline(StandardScaler(),KernelRidge(alpha=.1,kernel='rbf')),
            extra=ExtraTreesRegressor(n_estimators=100,n_jobs=1,random_state=42),
            forest=RandomForestRegressor(n_estimators=100,n_jobs=1,random_state=42),
            hist=HistGradientBoostingRegressor(min_samples_leaf=5,early_stopping=False,random_state=42),
            xgb=XGBRegressor(n_estimators=300,n_jobs=1,random_state=42),
            cat=CatBoostRegressor(iterations=400,thread_count=1,random_seed=42,verbose=False,allow_writing_files=False),
            lgb=LGBMRegressor(n_estimators=350,min_child_samples=5,n_jobs=1,verbosity=-1,random_state=42)).items():
        if winner.get(f.stem)==key:emit(f,key,m.fit(x,y),x,t)
