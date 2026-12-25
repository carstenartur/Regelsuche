"""Generate straight-line XOR expressions for a fixed 17+3 matrix, in three representations."""
import json
from pathlib import Path
import sys

dest = Path(sys.argv[1])
lines = (dest/'circuit.txt').read_text().splitlines()
if len(lines)!=51:
    raise ValueError('incomplete circuit')
circuits = [tuple(map(json.loads,lines[i:i+3])) for i in range(0,51,3)]


def combine(terms, vector, op='XOR'):
    if not vector:
        return '('+(' ^ ' if op=='XOR' else ' | ').join(terms)+')'
    x,*rest = terms
    for y in rest:
        x += f'.lanewise({op}, {y})'
    return x


def emit(kind, shared):
    vector = kind=='Vector'
    sliced = kind=='Slice'
    name = kind+('Shared' if shared else 'Plain')
    parent = 'HotKernel' if len(sys.argv)>2 else 'Kernel'
    out = ['package qualification;', 'import jdk.incubator.vector.*;',
           'import static jdk.incubator.vector.VectorOperators.*;',
           f'final class {name} extends {parent} {{',
           '    @Override public void encode(byte[][] a, int n) {']
    if sliced or vector:
        stride = '64' if sliced else 'SPECIES.length()'
        out += [f'        int end = n - n % {stride};']
    else:
        out.append('        int end = n;')
    for i in range(17):
        out.append(f'        row{i}(a, end);')
    if sliced or vector:
        out.append('        if (end < n) tail(a, end, n);')
    out.append('    }')
    for i,(basis,gates,eq) in enumerate(circuits):
        if not shared:
            gates = []
            eq = [[b for b,v in enumerate(basis) if (v>>k)&1] for k in range(24)]
        if len(eq)!=24 or not all(eq):
            raise ValueError('unexpected geometry')
        inc = '64' if sliced else 'SPECIES.length()' if vector else '1'
        out += [f'    private void row{i}(byte[][] a, int end) {{',
                f'        for (int j=0; j<end; j+={inc}) {{']
        def line(s):
            out.append('            '+s+';')
        if sliced:
            line(f'split(a[{i}], j)')
        elif vector:
            line(f'var x = ByteVector.fromArray(SPECIES,a[{i}],j)')
        else:
            line(f'int x = a[{i}][j]')
        for b in range(8):
            expr = f'planes[{b}]' if sliced else (f'x.lanewise(LSHR,{b}).and((byte)1)' if vector else f'(x >>> {b}) & 1')
            line(f'var w{b} = {expr}')
        for k,pair in enumerate(gates,8):
            line(f'var w{k} = '+combine([f'w{x}' for x in pair],vector))
        for o in range(3):
            terms = []
            for b in range(8):
                value = combine([f'w{x}' for x in eq[o*8+b]],vector)
                if sliced:
                    line(f'planes[{b}] = {value}')
                else:
                    terms.append(value+f'.lanewise(LSHL,{b})' if vector else f'({value} << {b})')
            target = f'a[{17+o}]'
            if sliced:
                line(f'join({target}, j, {str(i!=0).lower()})')
            elif vector:
                value = combine(terms,True,'OR')
                if i:
                    value += f'.lanewise(XOR,ByteVector.fromArray(SPECIES,{target},j))'
                line(f'{value}.intoArray({target},j)')
            else:
                op = '^=' if i else '='
                line(f'{target}[j] {op} (byte)'+combine(terms,False,'OR'))
        out += ['        }','    }']
    (dest/(name+'.java')).write_text('\n'.join(out+['}'])+'\n')


if sys.argv[2:] == ['--vector-only']:
    emit('Vector',True)
elif len(sys.argv)==2:
    for kind in ['Scalar','Slice','Vector']:
        for shared in (False,True):
            emit(kind,shared)
else:
    raise SystemExit('expected output folder and optional --vector-only')
