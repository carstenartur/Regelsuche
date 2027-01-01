import ast,json,sys
from pathlib import Path
sys.setrecursionlimit(10000)
def refs(d):
    models=[]
    for name in ('poly','sparse','ridge','gp'):
        p=Path('gp/'+d+'.json' if name=='gp' else 'ref/'+d+'_'+name+'.json')
        models.append((name,json.loads(p.read_text())))
    return [(e,k,name,s) for name,m in models for e,k,s in m['pool']],sum(m['cpu'] for name,m in models)
def dump(t):
    if isinstance(t,ast.Name):yield t.id
    elif isinstance(t,ast.Constant):yield str(t.value)
    elif isinstance(t,ast.UnaryOp) and isinstance(t.op,ast.USub):yield str(-t.operand.value)
    elif isinstance(t,ast.BinOp):
        yield from dump(t.left)
        yield from dump(t.right)
        yield type(t.op).__name__
    else: raise ValueError(ast.dump(t))
if __name__=='__main__':
    for p in sorted(Path('data').glob('*.csv')):
        pool,cpu=refs(p.stem)
        error,size,name,expression=min(pool)
        assert cpu<=45 and name!='gp'
        print(p.stem,' '.join(dump(ast.parse(expression.replace('^','**'),mode='eval').body)),sep='\t')
