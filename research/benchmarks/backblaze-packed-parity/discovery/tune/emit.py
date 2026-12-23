"""Lower a verified 17+3 descriptor into a finite family of Java schedules."""
from pathlib import Path
import sys

out = Path(sys.argv[2])
shifts, *matrix = [list(map(int, line.split())) for line in Path(sys.argv[1]).read_text().splitlines()]
assert len(shifts) == len(matrix) == 3 and all(len(r) == 17 for r in matrix)
variants = []
imports = """package tuning;
import jdk.incubator.vector.*;
import static jdk.incubator.vector.VectorOperators.*;
"""


def emit(name, fields, build, body):
    variants.append(name)
    (out / (name+'.java')).write_text(imports + f"""
final class {name} extends Guarded {{
    {fields}
    void build(byte[][] t, byte[][] m) {{
        {build}
    }}
    void run(byte[][] x, byte[][] y, int start, int end) {{
        {body}
    }}
}}
""")


def scalar(block, flat, wide):
    # A long holds two independent positions, each with its own three bytes.
    typ, step = ('long', 2) if wide else ('int', 1)
    name = ('Pair' if wide else 'Word') + ('Flat' if flat else 'Rows') + str(block)
    fields = 'int[] p = new int[4352];' if flat else 'int[][] p = new int[17][256];'
    def at(index):
        return f'p[(i<<8)+({index})]' if flat else f'p[i][{index}]'
    terms = [f'((t[m[{o}][i]&255][a]&255)<<{s})' for o,s in enumerate(shifts)]
    build = 'for(int i=0;i<17;i++) for(int a=0;a<256;a++) '+at('a')+'='+'|'.join(terms)+';'
    read = at('x[i][j]&255')
    if wide:
        read = f'(long){read} | ((long)'+at('x[i][j+1]&255')+'<<32)'
    stores = '\n'.join(f'y[{o}][j+{q}]=(byte)(v>>>{s+32*q});'
                       for q in range(step) for o,s in enumerate(shifts))
    if block:
        fields += f' final {typ}[] tmp=new {typ}[{block//step}];'
        body = f"""int limit=end-(end-start)%{step};
        for(int b=start;b<limit;) {{
            int stop=b+Math.min({block},limit-b);
            for(int i=0;i<17;i++) {{
                for(int j=b,u=0;j<stop;j+={step},u++) {{
                    {typ} value={read};
                    tmp[u]=i==0 ? value : tmp[u]^value;
                }}
            }}
            for(int j=b,u=0;j<stop;j+={step},u++) {{
                {typ} v=tmp[u];
                {stores}
            }}
            b=stop;
        }}
        tail(x,y,limit,end);"""
    else:
        body = f"""int j=start;
        for(;j<=end-{step};j+={step}) {{
            {typ} v=0;
            for(int i=0;i<17;i++) v^=({read});
            {stores}
        }}
        tail(x,y,j,end);"""
    emit(name,fields,build,body)


def vectors(shared, factor, species, compact=False):
    # Reuse input loads and nibble extraction. Equal coefficients allow
    # T[c][a] XOR T[c][b] = T[c][a XOR b] for a verified linear row.
    name = ('Grouped' if factor else 'Shared' if shared else 'Plain') + species
    fields = f"""static final VectorSpecies<Byte> S=ByteVector.SPECIES_{species};
    final ByteVector[] lo=new ByteVector[256], hi=new ByteVector[256];"""
    build = """for(byte[] row:m) for(byte c:row) {
            int id=c&255;
            if(lo[id]!=null) continue;
            byte[] l=new byte[S.length()],h=l.clone();
            for(int a=0;a<l.length;a++) {
                l[a]=t[id][a&15];
                h[a]=t[id][(a&15)<<4];
            }
            lo[id]=ByteVector.fromArray(S,l,0);
            hi[id]=ByteVector.fromArray(S,h,0);
        }"""
    if compact:
        # Keep the hot loop small. Use the same tables with positions innermost.
        pairs = []
        for o,row in enumerate(matrix):
            for c in dict.fromkeys(row):
                indices = [i for i,x in enumerate(row) if x==c]
                assert len(indices) <= 2
                pairs.append((o,c,indices[0],indices[-1]))
        data = ','.join('{'+','.join(map(str,p))+'}' for p in pairs)
        fields += ' static final int[][] TERMS={'+data+'};'
        body = """int stop=start+S.loopBound(end-start);
        for(int[] term:TERMS) {
            byte[] dst=y[term[0]], a=x[term[2]], b=x[term[3]];
            var l=lo[term[1]];
            var h=hi[term[1]];
            for(int j=start;j<stop;j+=S.length()) {
                var in=ByteVector.fromArray(S,a,j);
                if(term[2]!=term[3]) in=in.lanewise(XOR,ByteVector.fromArray(S,b,j));
                var low=in.and((byte)15).selectFrom(l);
                var high=in.lanewise(LSHR,4).and((byte)15).selectFrom(h);
                var v=low.lanewise(XOR,high);
                if(term[2]!=0) v=v.lanewise(XOR,ByteVector.fromArray(S,dst,j));
                v.intoArray(dst,j);
            }
        }
        tail(x,y,stop,end);"""
        emit('Compact'+species,fields,build,body)
        return
    body = ['int j=start;', 'for(;j<=end-S.length();j+=S.length()){']
    # Memoize expressions over all outputs, including common input XORs.
    memo = {}
    def let(expr):
        if shared and expr in memo:
            return memo[expr]
        var = 'v'+str(len(body))
        body.append(f'var {var}={expr};')
        memo[expr] = var
        return var
    def xor(items):
        while len(items)>1:
            items = [let(f'{a}.lanewise(XOR,{b})') for a,b in zip(items[::2],items[1::2])] + (items[-1:] if len(items)%2 else [])
        return items[0]
    for o,row in enumerate(matrix):
        groups = {}
        for i,c in enumerate(row):
            groups.setdefault((c,0 if factor else i),[]).append(i)
        values = []
        for (c,_),indices in groups.items():
            value = xor([let(f'ByteVector.fromArray(S,x[{i}],j)') for i in indices])
            low = let(f'{value}.and((byte)15)')
            high = let(f'{value}.lanewise(LSHR,4).and((byte)15)')
            values.append(xor([let(f'{low}.selectFrom(lo[{c}])'),let(f'{high}.selectFrom(hi[{c}])')]))
        body.append(f'{xor(values)}.intoArray(y[{o}],j);')
    body.extend(['}', 'tail(x,y,j,end);'])
    emit(name,fields,build,'\n        '.join(body))


for block in (0,128,512,2048):
    scalar(block,False,False)
for block in (0,512):
    scalar(block,True,False)
    scalar(block,False,True)
for species in ('128','PREFERRED'):
    for shared,factor in [(False,False),(True,False),(True,True)]:
        vectors(shared,factor,species)

for species in ('128','PREFERRED'):
    vectors(True,True,species,True)
for width in (2,4,8,17):
    init = 'for(int i=0;i<17;i++) for(int a=0;a<256;a++) p[i][a]=' + '|'.join(
        f'((t[m[{o}][i]&255][a]&255)<<{s})' for o,s in enumerate(shifts))+';'
    body = ['for(int j=start;j<end;j++){','int v=0;']
    for i in range(0,17,width):
        body.append('v^='+'^'.join(f'p[{a}][x[{a}][j]&255]' for a in range(i,min(i+width,17)))+';')
    body.extend(f'y[{o}][j]=(byte)(v>>>{s});' for o,s in enumerate(shifts))
    emit('Unroll'+str(width),'int[][] p = new int[17][256];',init,'\n'.join(body+['}']))

rows = ','.join('{'+','.join('(byte)'+str(c) for c in r)+'}' for r in matrix)
cases = '\n'.join(f'case "{name}" -> new {name}();' for name in variants)
(out/'Choices.java').write_text(imports + f"""
import com.backblaze.erasure.*;
final class Choices {{
    static final byte[][] MATRIX={{{rows}}};
    static CodingLoop make(String name) {{
        return switch(name) {{
            case "Original" -> new InputOutputByteTableCodingLoop();
            case "Packed" -> new qualification.PackedCodingLoop();
            {cases}
            default -> throw new IllegalArgumentException(name);
        }};
    }}
}}
""")
(out/'names').write_text('\n'.join(variants+['Original','Packed'])+'\n')
