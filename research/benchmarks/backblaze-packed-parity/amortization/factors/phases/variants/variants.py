"""Generate isolated ablations at build time, without flags in production methods."""
from pathlib import Path
import subprocess
import sys

out=Path(sys.argv[1]).resolve()
root=Path(__file__).resolve().parents[7]
revision='629e0041f6f17f7be327ba4fcf9815b2fe5b3cc1'
def old(name):
    blob={'PackedParityPlan.java':'ec154d4a5e80a6eb3f0a26ccd94407b03ecfd073','SharedByteXor.java':'34517fc7f3fc45dcf7e76fa09fb047953852c463'}[name]
    return subprocess.check_output(['git','cat-file','blob',blob],cwd=root,text=True)

plan='PackedParityPlan.java'
xor='SharedByteXor.java'
original=old(plan)
oldxor=old(xor)
# Pin the measured search-based implementation before direct packing became the default.
new=subprocess.check_output(['git','cat-file','blob','5216d5a952ecc4d8245015989acd6568cd1f81c0'],cwd=root,text=True)
newxor=subprocess.check_output(['git','cat-file','blob','d2231c50b2ee1de48a3c8eeb8da85cfd2c84686e'],cwd=root,text=True)
def section(s,a,b):
    return s[s.index(a):s.index(b,s.index(a))]

for mode in ['old','counts','scratch','cache','all']:
    path=out/mode
    path.mkdir()
    s=new
    counts=mode in ['counts','all']
    if mode not in ['scratch','all']:
        s=s.replace('    private final AtomicReference<int[]> spare = new AtomicReference<>();\n','')
        s=s.replace(section(s,'        if (length == 0)','        int end ='),section(original,'        int[] scratch =','        int end ='))
        s=s.replace('    }\n\n    private boolean validWindow','        return true;\n    }\n\n    private boolean validWindow')
    if mode not in ['cache','all']:
        s=s.replace(section(s,'    // Values are packed','    private final '),'')
        s=s.replace(section(s,'            int hash =','            for (int value ='),'''            if (workspace == null) workspace = new SharedByteXor.Workspace();
            int[] compiled = SharedByteXor.compile(basis, outputs, workspace);
''')
        s=s.replace('            if (missing) remember(outputs, basis, compiled, start);\n','')
    if not counts:
        s=''.join(line for line in s.splitlines(True) if 'SharedByteXor.Workspace' not in line)
        s=s.replace('basis, outputs, workspace','basis, outputs')
    if mode=='old':
        assert s[s.index('public final class'):]==original[original.index('public final class'):]
        s=original
    (path/plan).write_text(s)
    (path/xor).write_text(newxor if counts else oldxor)
