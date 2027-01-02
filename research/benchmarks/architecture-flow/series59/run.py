from pathlib import Path
import time,os,sys,subprocess
assert len(os.sched_getaffinity(0))==1
for path in sorted(Path('data').glob('*.csv'),key=lambda p:-p.stat().st_size)[int(sys.argv[1])::int(sys.argv[2])]:
    d=path.stem
    with open('rs/'+d+'.log','w') as err:
        proc=subprocess.Popen(['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx710m','-cp',os.environ['CP'],'de.regelsuche.math.algorithms.scientific.'+sys.argv[3],d],stderr=err,stdout=err)
        _,status,usage=os.wait4(proc.pid,0)
        proc.returncode=os.waitstatus_to_exitcode(status)
        print(d,proc.returncode,usage.ru_utime+usage.ru_stime,usage.ru_maxrss,flush=True)
