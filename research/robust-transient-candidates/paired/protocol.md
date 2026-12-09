# Confirmation by a second sensor

This fixed synthetic test compares three fits of a primary sensor using the same quadratic background terms. HUBER uses robust regression alone. EVENT can add local pulse terms. REFERENCE can also use an independent event fit to the other sensor's observations. Only the two training streams enter estimation. The evaluation labels never do.

Eight seeds (402013 + 991 i for i from 0 to 7) give eight matched trials per scenario. The two sensors have different backgrounds, sampling rates (257 and 202 observations over [−1, 1]), Gaussian noise draws, gains and possibly opposite polarity. A trial uses the same streams and pulse parameters across scenarios. The first Gaussian excursion has a variable position, width, sign and height. The second is 0.72 time units later. These experiments test supplied basis fits, not model selection.

| Case | Primary measurement | Other sensor | True pulses on primary |
| --- | --- | --- | --- |
| QUIET | Noise and background | Noise and background | None |
| SHARED | First pulse | Same time | First |
| SINGLE_FAULT | First pulse | No pulse | None |
| COMMON_FAULT | First pulse | Same time | None |
| DELAYED | First pulse | Delayed by 0.21 | First |
| MISSING | First pulse | No pulse | First |
| MIXED | Both pulses | First only | First |
| PARTIAL | Both pulses | First only | Both |

SHARED and COMMON_FAULT, SINGLE_FAULT and MISSING, and MIXED and PARTIAL each have identical observations but different evaluation targets. Thus the study also measures the cost of a wrong interpretation. The 64 scenarios are paired development cases, not independent samples of real sensor reliability.

Score the median untrimmed RMSE on 512 new noise-free primary times and count improvements, ties and regressions against EVENT and HUBER with absolute tolerance 1e-10. A missing model counts as infinite error. Report inferred pulse counts separately. No shifts are estimated or corrected, and results are not used to change the design.

With Java 25, after compiling the SDK and its dependencies, run from this directory. The root variable refers to the compiled repository.

```bash
sha256sum -c frozen.sha256
classes=$(find "$root" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" SensorStudy.java > observed.tsv
cmp observed.tsv paired.tsv
```
