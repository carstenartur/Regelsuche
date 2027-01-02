"""Static inventory for review. Numeric heuristics are not necessarily admission checks."""
from pathlib import Path
import re,sys,csv
root=Path(sys.argv[1])
pattern=re.compile(r'\b(?:maxNodes|maxDepth|maxTerms|maxCandidates|maxEvaluations|operationLimit|MAX_[A-Z_]+|[A-Z_]+_LIMIT)\b|\.(?:limit|depth|boundedOperationCount|directOperationCount)\(|(?:>=?|<=?)\s*[1-9][0-9_]+\b|Math.min\(\d{2,}')
paths=sorted(root.glob('*.java'))
assert len(paths)>100
with open('inventory.csv','w') as stream:
    writer=csv.writer(stream,lineterminator='\n')
    writer.writerow(['file','line','match'])
    for p in paths:
        for i,line in enumerate(p.read_text().splitlines(),1):
            if line.strip().startswith(('*','//','/*')):continue
            if pattern.search(line):writer.writerow([p.name,i,line.strip()])
print(len(paths),'files scanned')
