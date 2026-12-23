# Compiling a regular expression per ID or per batch

Run `bash research/benchmarks/regex/run.sh /tmp/regex-results` from the repository root with JDK 25, curl, sha256sum and Python 3 on Linux. Use a fresh output directory. Alternatively select the regex benchmark in the CI workflow when available on the default branch. The script checks the four downloaded JMH dependencies against the existing digest list.

Each JMH operation validates a batch of 1, 10 or 100 IDs with the same expression. Both variants construct a matcher per ID. The first calls Pattern.matches for every ID. The second compiles one Pattern inside the measured method and reuses it until the batch ends. The preflight checks both return 1, 5 and 50 hits respectively. For one ID only the matching input occurs. Larger batches alternate a match and a miss. Compare methods within the same batch size.

JMH 1.37, average time, one thread, three forks per combination, four one-second warmup iterations and six one-second measurement iterations per fork. G1 with 512 MiB fixed heap. The test measures warm throughput costs expressed as average time per batch. It excludes JVM startup. Each fork contributes one mean to the overall mean. Divide by the batch size for ns/ID. Do not treat the 18 iterations as independent process starts.

## Run on 2026-12-23

[CI job 158352488666](https://github.com/carstenartur/Regelsuche/actions/runs/51263974398/job/158352488666), revision 2264e76ec6fcd948079436ab6c38d45b073e7a1e. GitHub-hosted Ubuntu 24.04 x64, Intel Xeon 6975P-C, Temurin 25.0.5.1+2-LTS. All six preflight checks passed. The [108 iteration scores](iterations.csv) reproduce the six JMH means. The workflow also uploads the original JSON as regex-jmh.

| IDs | Each (ns/batch) | Once (ns/batch) | Each (ns/ID) | Once (ns/ID) | Each / once |
|---:|---:|---:|---:|---:|---:|
| 1 | 127.61 | 127.23 | 127.61 | 127.23 | 1.003 |
| 10 | 1290.48 | 316.91 | 129.05 | 31.69 | 4.072 |
| 100 | 12601.36 | 2383.59 | 126.01 | 23.84 | 5.287 |

At one ID both methods compile once. The ranges of fork means overlap. At 10 and 100 IDs, all three reuse fork means were lower than every per-ID compilation fork mean for that batch size. The observed benefit includes the cost of one compilation per batch. These points do not locate the first beneficial batch size or establish a universal ratio.
