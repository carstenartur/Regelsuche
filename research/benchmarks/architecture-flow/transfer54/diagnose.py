"""Retrospective use of outer labels, never fed back into model selection."""
import numpy as np
import csv,json
from pathlib import Path
with open('diagnosis.csv','w') as stream:
    writer=csv.writer(stream,lineterminator='\n')
    writer.writerow(['dataset','chosen','oracle','competition','selector_gap','menu_gap','best_index'])
    for row in csv.DictReader(open('forecast.csv')):
        d=row['dataset']
        y=np.loadtxt('truth/'+d+'.csv',ndmin=1)
        menu=Path('menu',d+'.csv.tsv').read_text().splitlines()
        assert len(menu)==8
        scores=[np.sqrt(np.mean((y-json.loads(line.split('\t')[1]))**2))/float(row['sd']) for line in menu]
        choice=float(row['transfer'])
        baseline=float(row['envelope'])
        assert min(abs(choice-v) for v in scores)<1e-10
        writer.writerow([d,choice,min(scores),baseline,choice-min(scores),min(scores)-baseline,np.argmin(scores)])
