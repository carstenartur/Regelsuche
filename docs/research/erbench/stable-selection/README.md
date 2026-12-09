# Public ERBench stability selection result

At revision `c3898718345e5575392fc5bac3fcf8c661092bf3` the ordinary and stability-aware searches selected the same expression on all 64 draws. Each search met the strict external numerical tolerance on 15/64 draws. Each produced two extreme outcomes across the 64 draws, counting nonfinite predictions. There were no fit failures. The nearest-rank 95th percentile of training-scaled external RMSE was 6546.18 for each search. The 99th percentile and maximum were nonfinite.

The difference in symbolic recovery is zero because every submitted expression is identical in its pair. The experiment did not measure absolute symbolic recovery. The training-median guard also yielded 15/64 strict recoveries and two extreme outcomes. The prespecified condition for requesting a fresh private entry was not met.

The [frozen protocol](protocol.md) gives the upstream data revision, family sampling, seeds, budgets and local replay command. [Per-draw scores](scores.tsv), [aggregate metrics](summary.json) and the [compressed frozen model tables](frozen-fits.tsv.gz) retain the evidence. The 64 draws come from 32 public families; repeated seeds within a family are related.

A retrospective comparison on two earlier public panels found fewer extreme errors than ordinary selection. The median guard had the same extreme counts. The original decision on the 64 fresh draws remains the basis for competition entry. [Historical panels and all paired scores](historical.md)
