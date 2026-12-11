# Registered-program comparison against qualified main

PR #1630 retains its original complete reports and rejected trend from
[Gradle job 149529901971](https://github.com/carstenartur/Regelsuche/actions/runs/48651822521/job/149529901971).
The [provenance](provenance.json) records head `64f834f2`, actual CI test merge
`f06f2987`, both trees, the original artifact, all report digests and unchanged
policy inputs.

The active baseline is the complete native snapshot from independently accepted
merged main `cfce407b`. Its [shared evidence](../2026-12-10-main-cfce407b/README.md)
retains the original fully passing main CI, exact checkout/index binding and
archive verification. That directory is reused byte for byte from the same
reference maintenance in #1632; its scientific-learning comparison is a separate
diagnostic, not the registered-program candidate's evidence.

| Identical original measurement | Estimated units | Reference | Increase | Native trend |
| --- | ---: | ---: | ---: | --- |
| Accepted main cfce407b | 1,131,130 | 1,126,810 | 4,320 | Passed |
| Registered-program test merge | 1,142,110 | 1,126,810 | 15,300 | Rejected |
| Same program report, accepted-main reference | 1,142,110 | 1,131,130 | 10,980 | Passed |

The pinned, unmodified released extractor 0.1.10 and existing historical projection
driver reproduce the original candidate snapshot and rejected trend byte for
byte. With the accepted-main snapshot, the same native projection retains the
identical candidate snapshot and passes with **+10,980**, below the unchanged
**15,000** allowance. The seven gate/configuration inputs, threshold map,
selectors and estimator weights remain unchanged. No pending candidate supplies
reference values. Production and test sources are unchanged by this maintenance.

The [new comparison](accepted-main-trend.json) is a replay of the retained
original measurement. It does not scan or qualify the final candidate tree.
The final head, including this evidence documentation, still requires a fresh
native extraction and the complete unmodified CI.
