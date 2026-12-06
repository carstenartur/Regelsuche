# Integer sequence discovery with competing models

`RegelsucheDiscovery.discoverSequenceLaws(firstIndex, terms, recurrenceLimits, generatorLimits)` fits the bounded polynomial baseline and three additional model families to consecutive integer observations. A model can be inspected and used again with a fresh forecast budget. All test inputs carry only their original start index and numbers. Source matching remains a separate choice. [Models, budgets and supported offsets](models.md)

```java
var fit = RegelsucheDiscovery.discoverSequenceLaws(0, terms,
        new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768),
        new SequenceGenerators.Limits(2_000_000, 4096, 4));
var six = fit.forecast(6);
var suggestedValues = six.values();
var allModelsAndAttempts = six.alternatives();
var recurrenceModel = fit.recurrence().model();
var executableGenerators = fit.generators().attempts().stream()
        .flatMap(attempt -> attempt.models().stream()).toList();
```

A polynomial recurrence that produces all requested terms has priority. Otherwise the selector requires agreement between all complete generator forecasts. Different complete forecasts produce `AMBIGUOUS`. Failed and limited attempts remain visible, including when another model supplies a value. The diagnostic model text is a display value. Use the returned model objects to predict again. Work budgets apply separately to a family and its fresh rollouts. Four observations from the supplied prefix validate the newly fitted generator laws. The external suffix is read only after every prediction is fixed. The [frozen trial](protocol.md) and its [public source snapshot](https://github.com/carstenartur/Regelsuche/commit/cfa5873d154a4450b82095bfecf8461445f1069b) identify all populations, methods and resource limits.

## Independent transfer

Each cell counts exact six-term forecasts / wrong six-term forecasts / abstentions. The 64-term cases are longer observations of a subset of the same entries and are reported separately. Forty-four source IDs were fixed in advance. Ten entries in the hashed sample published fewer than 20 terms in their pinned OEIS record. Eight records contained at least 70 terms.

| Prefix length and group | Eligible | Polynomial recurrence | Combined Java search | Sage ore_algebra |
| --- | ---: | ---: | ---: | ---: |
| 14, digital | 5 | 0 / 0 / 5 | 0 / 0 / 5 | 0 / 0 / 5 |
| 14, partitions and products | 5 | 0 / 0 / 5 | 4 / 0 / 1 | 0 / 0 / 5 |
| 14, arithmetic sets | 5 | 0 / 0 / 5 | 3 / 0 / 2 | 0 / 0 / 5 |
| 14, other recurrences and combinatorics | 5 | 1 / 0 / 4 | 1 / 0 / 4 | 1 / 0 / 4 |
| 14, hashed sample | 14 | 1 / 1 / 12 | 1 / 1 / 12 | 1 / 1 / 12 |
| **14, total** | **34** | **2 / 1 / 31** | **9 / 1 / 24** | **2 / 1 / 31** |
| **64, total** | **8** | **1 / 0 / 7** | **4 / 0 / 4** | **0 / 0 / 8** |

The four newly predicted short product rows were A000009, A000700, A000712 and A000726. Correct short arithmetic-set forecasts were A001248, A001358 and A030513. Two digital rows, A014577 and A020985, became predictable from 64 observations. A016156 produced the wrong six-term forecast under both Java configurations from 14 values and the correct six-term forecast from 64 values. None of the new methods improved the short hashed-sample score. No generator arm reached its budget or offered conflicting complete rollouts across the 42 input rows in this trial. [Predictions](results/portfolio.tsv) · [Baseline](results/polynomial.tsv) · [All hypotheses and abstentions](results/alternatives.tsv)

## External comparison with Sage

The reference process ran SageMath 10.10 on Python 3.12.16 with the actual `ore_algebra.guess` implementation. The input consists of the same prefix and declared start index given to Java. A shift of the polynomial variable expresses each sample relative to its first index. The runner requests all feasible shapes within order two and coefficient degree two (also for 64 observations), with the standard `ensure=0`, no prefix cut and one Sage worker. It rejects an operator outside the bounds or with any nonzero residual on the supplied prefix. Six exact recursive predictions require a nonsingular leading coefficient and integral output at every step. Each case has a 60-second wall-time limit. [Pinned ore_algebra source](https://github.com/mkauers/ore_algebra/tree/a9bce94221c11ae142a0e95e26baa8987783d246) · [Executable comparator](../../../scripts/sequence_transfer_ore.py) · [42 raw predictions and reasons](results/ore.tsv)

Sage returned three complete forecasts on the 42 input rows. Two were exact, one was wrong, 38 rows yielded no relation, and one proposed relation failed the exact prefix check. A016156 starts at index zero. The first 14 values are all one. The operator `1 − Sn` predicted six ones and missed the transition to zero on the sixth forecast. With 64 observations Sage returned the same operator. The window at n=18 has a₁₈−a₁₉=1−0=1, so the runner rejected it. Java's polynomial recurrence correctly forecast all six zeros from the longer prefix. This experiment evaluates bounded polynomial recurrence guessing. The added Java generator families are available in the combined column.

## Development panel and controls

On the previous 15 official cases the combined finder got all six forecasts correct for all 15, versus 12 with the polynomial finder alone. Three of those entries motivated the new methods. Both configurations gave the wrong third forecast on the delayed synthetic Fibonacci continuation. On the independently generated block of 10,000 fair bitstrings, the polynomial baseline gave 7 exact forecasts, 418 wrong forecasts and 9,575 abstentions. The combined search gave 7 exact, 425 wrong and 9,568 abstentions. These counts measure complete six-bit continuations with a fixed seed. They include all polynomial predictions. Sage forecast 12 of the 15 official development sequences exactly and abstained on three. Its third forecast on the separate, modified Fibonacci continuation was wrong. This Sage comparison covered 16 rows. The 10,000-row random experiment compares the two Java configurations. [16 Sage development and counterexample predictions](results/ore-regression.tsv)

## Local run and costs

On Linux/Java 25 the two isolated Java processes for the 42 external inputs took 0.126 s and 0.282 s for the baseline and combined search; their peak resident sizes were respectively 54,884 and 77,716 KiB. JVM startup, class loading, fitting, six-term rollout and writing all candidate diagnostics are included. Each process had a 192 MiB maximum Java heap and two active processors. This is one measurement with locally cached data. [Recorded process totals](results/java-resources.json)

On the 42 external inputs the isolated Sage process took 1.723 s with 233,136 KiB peak RSS. A separate import-only invocation took 1.713 s with 217,904 KiB peak RSS. The independent 16-row development run took 1.488 s with 232,580 KiB peak RSS. The totals include Python and Sage startup. The import-only measurement is a separate observation and is unsuitable for subtraction from a different run. OpenMP, OpenBLAS and MKL were limited to one thread, with one `guess` worker. Each process had local cached inputs. An independent repeat through `evaluate.py` reproduced all three methods' raw predictions on both panels byte for byte. [Sage process totals](results/ore-resources.json) · [Import measurement](results/ore-startup.json) · [Development process totals](results/ore-regression-resources.json)

From the repository root, use Java 25, Maven and Python 3. For the three-method runs, activate the Sage environment, set `SAGE_PYTHON` to its Python executable, and install the pinned ore_algebra revision or put its `src` directory on `PYTHONPATH`. Sage's executable directory must be on `PATH` for its GAP dependency. Omitting the `--sage-python` argument runs just the two Java methods.

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=SequencePortfolioTest -Dsurefire.failIfNoSpecifiedTests=false
cp=$(python3 -c 'import xml.etree.ElementTree as E; from pathlib import Path; p=next(Path("regelsuche-discovery-sdk/target/surefire-reports").glob("TEST-*SequencePortfolioTest.xml")); print(E.parse(p).find(".//property[@name=\"java.class.path\"]").get("value"))')
panel=docs/research/sequence-generators
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
python3 "$panel"/evaluate.py --classpath "$cp" --sage-python "$SAGE_PYTHON" --output /tmp/regelsuche-transfer
python3 "$panel"/evaluate.py --classpath "$cp" --sage-python "$SAGE_PYTHON" --output /tmp/regelsuche-regression --regression
python3 "$panel"/evaluate.py --classpath "$cp" --output /tmp/regelsuche-random --controls
diff "$panel"/results/portfolio.tsv /tmp/regelsuche-transfer/portfolio.tsv
diff "$panel"/results/polynomial.tsv /tmp/regelsuche-transfer/polynomial.tsv
diff "$panel"/results/ore.tsv /tmp/regelsuche-transfer/ore.tsv
diff "$panel"/results/ore-regression.tsv /tmp/regelsuche-regression/ore.tsv
```

To regenerate the source fixtures, run `python3 docs/research/sequence-generators/prepare.py /path/to/local/oeisdata /tmp/regelsuche-sources` with the pinned commit, source trees and the 44 record blobs available locally. All three resulting files were verified byte for byte. The [entry manifest](sources.tsv) includes every original offset and Git blob ID. OEIS entries and their numeric derivatives are provided under CC BY-SA 4.0 by the OEIS Foundation and its contributors. [Source revision and licence](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216)
