"""Compile the alternative order in an isolated class directory."""
import sys
from pathlib import Path
src=Path(sys.argv[1]).read_text()
start=src.index('        long pairLimit')
end=src.index('        long remaining =')
out=src[:start]+"""        var branches = new RecursiveBranchCandidates().generateBranches(c,units,deadline,true);
        var evidence = branches.evidence().orElseThrow();
        long spent = evidence.consumedUnits();
        var out = branches.proposals();
        String status = evidence.status();
        long pairLimit = pairs ? Math.min(1_600_000L,(units-spent)/3) : 0;
        var search = new PairSearch(c,deadline,pairLimit);
        if (out.isEmpty() && pairLimit>0 && c.budget().maxCandidates()>0 && !deadline.stopRequested()) {
            out = search.solve();
        }
        long used = pairLimit-search.left;
"""+src[end:].replace('"deferred",deferred','"deferred",evidence.counters().get("deferred")')
Path('pilot/AdaptiveBranchCandidates.java').write_text(out)
compare=Path(__file__).with_name('Compare.java').read_text().replace('"priority"','"balance"')
Path('pilot/Compare.java').write_text(compare)
