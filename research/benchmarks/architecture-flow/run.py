"""Linux worker. Measure each fresh JVM separately, including startup and export."""
import os
from pathlib import Path
import subprocess
import sys

worker, workers, main = sys.argv[1:]
if len(os.sched_getaffinity(0)) != 1:
    raise SystemExit('Pin each worker to one CPU with taskset')
paths = sorted(Path('data').glob('*.csv'), key=lambda p: -p.stat().st_size)
for path in paths[int(worker)::int(workers)]:
    command = ['java', '-XX:ActiveProcessorCount=1', '-XX:+UseSerialGC', '-Xmx710m',
               '-cp', os.environ['CP'], 'de.regelsuche.math.algorithms.scientific.' + main, path.stem]
    with (Path('rs') / (path.stem + '.log')).open('w') as log:
        proc = subprocess.Popen(command, stdout=log, stderr=log)
        _, status, usage = os.wait4(proc.pid, 0)
        proc.returncode = os.waitstatus_to_exitcode(status)
        print(path.stem, proc.returncode, usage.ru_utime + usage.ru_stime, usage.ru_maxrss, flush=True)
        if proc.returncode:
            raise SystemExit(f'{main} failed on {path.stem}, see {log.name}')
