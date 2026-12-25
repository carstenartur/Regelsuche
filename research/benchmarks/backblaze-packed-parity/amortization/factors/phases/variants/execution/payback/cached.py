"""Private content-addressed generated class cache for the pinned 17+3 benchmark."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import sys
import tempfile
import time

here = Path(__file__).resolve().parent


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def obtain(base, harness, root):
    start = time.perf_counter_ns()
    root.mkdir(exist_ok=True,mode=0o700)
    info = root.lstat()
    if not stat.S_ISDIR(info.st_mode) or info.st_uid != os.getuid() or info.st_mode & 0o077:
        raise PermissionError('use a private local cache directory')
    jdk = Path(os.environ['J28']).resolve()
    parts = [here/'cached.py',here.parent/'emit.py',jdk/'release',
             harness/'qualification/HotKernel.class',
             harness/'de/regelsuche/math/algorithms/iteration/Discover.class']
    parts.extend(sorted((base/'classes').rglob('*.class')))
    key = hashlib.sha256(''.join(map(digest,parts)).encode()).hexdigest()
    dest = root/key
    name = 'qualification/VectorShared.class'
    def valid():
        return (dest/name).is_file() and (dest/'sha256').is_file() and digest(dest/name)==(dest/'sha256').read_text()
    hit = valid()
    times = {}
    if not hit:
        tmp = Path(tempfile.mkdtemp(dir=root))
        try:
            cp = os.pathsep.join(map(str,[harness,base/'classes']))
            def run(label,cmd,stdout=None):
                before = time.perf_counter_ns()
                subprocess.run(cmd,check=True,stdout=stdout)
                times[label] = time.perf_counter_ns()-before
            with (tmp/'circuit.txt').open('wb') as stream:
                run('discover',[jdk/'bin/java','-cp',cp,'de.regelsuche.math.algorithms.iteration.Discover'],stream)
            run('emit',[sys.executable,here.parent/'emit.py',tmp,'--vector-only'])
            run('javac',[jdk/'bin/javac','--add-modules','jdk.incubator.vector','-proc:none','-cp',cp,
                         '-d',tmp,tmp/'VectorShared.java'])
            (tmp/'sha256').write_text(digest(tmp/name))
            if dest.exists():
                raise RuntimeError('invalid cache entry or concurrent build, use a new cache directory')
            tmp.rename(dest)
        finally:
            if tmp.exists():
                shutil.rmtree(tmp)
    if not valid():
        raise ValueError('class verification failed')
    return dict(hit=hit,key=key,folder=str(dest),sha256=digest(dest/name),size=(dest/name).stat().st_size,
                total=time.perf_counter_ns()-start,**times)


if __name__=='__main__':
    print(json.dumps(obtain(*map(Path,sys.argv[1:]))))
