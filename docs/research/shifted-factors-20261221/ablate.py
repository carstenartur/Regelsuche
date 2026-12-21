"""Isolate Huber reweighting from relaxed admission. Compile an experimental copy only."""
import os,subprocess,tempfile
from pathlib import Path
from panels import panels

def ablate(source,probe,cp):
    data=panels()
    lines=''.join(v['line'] for v in data.values() if v['label'] in ('high','low','spikes','old_noise','check_noise','check_spikes'))
    with tempfile.TemporaryDirectory() as d:
        work=Path(d)
        marker='if (robustSeed!=null && spend(0))'
        src=source.read_text()
        assert src.count(marker)==1
        (work/source.name).write_text(src.replace(marker,'if (false)'))
        (work/probe.name).write_text(probe.read_text().replace('new int[]{0,1}','new int[]{1}'))
        subprocess.run(['javac','-J-XX:ActiveProcessorCount=1','-proc:none','-cp',cp,'-d',d,work/source.name,work/probe.name],check=True)
        with open('unweighted.tsv','x') as out:
            subprocess.run(['java','-XX:-UsePerfData','-Xmx384m','-XX:ActiveProcessorCount=1','-cp',d+os.pathsep+cp,
                    'de.regelsuche.math.algorithms.scientific.Probe'],input=lines,text=True,stdout=out,check=True)
