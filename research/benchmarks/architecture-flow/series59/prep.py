import pandas as pd,numpy as np,json
from pathlib import Path
for k,(target,*inputs) in json.load(open('schema.json')).items():
 d=k.split('/')[1];df=pd.read_csv('raw/'+k.replace('/','_')+'.csv')[[*inputs,target]].dropna()
 X=pd.get_dummies(df[inputs],drop_first=True,dtype=float)
 y=df[target].astype(float)
 assert 8<=len(y) and 1<=X.shape[1]<=16 and y.std()>0 and X.drop_duplicates().shape[0]>=3,(k,X.shape)
 np.savetxt('data/'+d+'.csv',np.column_stack([X,y]),fmt='%.17g',delimiter=',')
 print(k,len(df),X.shape[1],target,','.join(X.columns))
