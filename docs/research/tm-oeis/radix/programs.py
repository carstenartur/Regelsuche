"""Freeze SDK programs first, then check original definitions, exact values and interpreter cost."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
from verify_stride import check_certificate,verify_program

ROOT=Path(__file__).resolve().parents[4]
sys.path.insert(0,str(ROOT/'scripts'))
from loda_definition import catalogue_definition,compare_definition

OEIS='bad7b4f6390ba97a8a74ae5622c6dd7da5606216'
LODA='f1b383b2344ab03ae8f79f41289360a6bd4394bd'


def cmd(*args):
    return subprocess.run(args,check=True,capture_output=True).stdout


def replay(args,key):
    entry=cmd('git','-C',args.oeis,'show',f'{OEIS}:seq/{key[:4]}/{key}.seq')
    raw=entry.decode().splitlines()
    values=','.join(l.split(' ',2)[2].strip(',') for l in raw if l.startswith(('%S ','%T ','%U '))).split(',')
    out=args.output/key
    cmd(args.java,'-XX:-UsePerfData','-Xmx80m','-cp',args.classpath,str(Path(__file__).with_name('SequenceExports.java')),'0',','.join(values[:25]),str(out))
    result=dict(source_sha256=hashlib.sha256(entry).hexdigest(), programs=[])
    if key=='A048736':
        catalogue=cmd('git','-C',args.catalogue,'show',f'{LODA}:oeis/048/{key}.asm')
        (out/'catalogue.asm').write_bytes(catalogue)
        proof=json.loads((out/'certificate.json').read_text())
        result['certificate']=check_certificate(proof,entry.decode())
        verify_program((out/'strided.asm').read_text(),proof)
        exact=[1,1,1,1]
        for i in range(4,256):
            value,remainder=divmod(exact[i-2]+exact[i-1]*exact[i-3],exact[i-4])
            assert remainder==0
            exact.append(value)
    else:
        definition=catalogue_definition(entry,key,0)
        assert definition is not None
        exact=[definition.term(i) for i in range(256)]
    selected = 'strided.asm' if key == 'A048736' else '0-SHORTEST.asm'
    saved = Path(__file__).parent / 'programs' / key
    assert (out / selected).read_bytes() == saved.with_suffix('.asm').read_bytes()
    if key == 'A048736':
        assert proof == json.loads(saved.with_suffix('.json').read_bytes())
    for path in sorted(out.glob('*.asm')):
        source=path.read_bytes()
        rows=[tuple(map(int,line.split())) for line in cmd(args.loda,'eval',path,'-b','-t','256','-l','error').splitlines()]
        assert rows==list(enumerate(exact))
        steps=list(map(int,cmd(args.loda,'eval',path,'-s','-t','256','-l','error').decode().strip().split(',')))
        assert len(steps)==256
        row=dict(name=path.name,sha256=hashlib.sha256(source).hexdigest(),values=len(rows),steps=sum(steps),
                 instructions=sum(bool(l.strip()) and not l.strip().startswith(('#',';')) for l in source.decode().splitlines()))
        if key!='A048736': row['definition']=compare_definition(definition,source.decode(),rows)
        result['programs'].append(row)
    return result


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    for name in ['classpath','oeis','catalogue']: parser.add_argument(name)
    parser.add_argument('output',type=Path)
    parser.add_argument('--java',default='java')
    parser.add_argument('--loda',default=os.environ.get('LODA_BIN','loda'))
    args=parser.parse_args()
    print(json.dumps({key:replay(args,key) for key in ('A003132','A004463','A004505','A048736')},indent=2))
