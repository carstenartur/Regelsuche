# Integer sequence discovery with competing models

`RegelsucheDiscovery.discoverSequenceLaws(firstIndex, terms, recurrenceLimits, generatorLimits)` fits the bounded polynomial baseline and three additional model families to consecutive integer observations. A model can be inspected and used again with a fresh forecast budget. All test inputs carry only their original start index and numbers. Source matching remains a separate choice. [Models, budgets and supported offsets](models.md)

```java
var fit = RegelsucheDiscovery.discoverSequenceLaws(0, terms,
        new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768),
        new SequenceGenerators.Limits(2_000_000, 4096, 4));
var six = fit.forecast(6);
var suggestedValues = six.values();
var allModelsAndAttempts = six.alternatives();
```

A polynomial recurrence that produces all requested terms has priority. Otherwise the selector requires agreement between all complete generator forecasts. Different complete forecasts produce `AMBIGUOUS`. Failed and limited attempts remain visible, including when another model supplies a value. Four observations from the supplied prefix validate the newly fitted generator laws. The external suffix is read only after every prediction is fixed. The [frozen trial](protocol.md) and its [public source snapshot](https://github.com/carstenartur/Regelsuche/commit/cfa5873d154a4450b82095bfecf8461445f1069b) identify all populations, methods and resource limits.

## Independent transfer

Each cell counts exact six-term forecasts / wrong six-term forecasts / abstentions. The 64-term cases are longer observations of a subset of the same entries and are reported separately. Forty-four source IDs were fixed in advance. Ten entries in the hashed sample published fewer than 20 terms in their pinned OEIS record. Eight records contained at least 70 terms.

| Prefix length and group | Eligible | Polynomial recurrence | Combined Java search |
| --- | ---: | ---: | ---: |
| 14, digital | 5 | 0 / 0 / 5 | 0 / 0 / 5 |
| 14, partitions and products | 5 | 0 / 0 / 5 | 4 / 0 / 1 |
| 14, arithmetic sets | 5 | 0 / 0 / 5 | 3 / 0 / 2 |
| 14, other recurrences and combinatorics | 5 | 1 / 0 / 4 | 1 / 0 / 4 |
| 14, hashed sample | 14 | 1 / 1 / 12 | 1 / 1 / 12 |
| **14, total** | **34** | **2 / 1 / 31** | **9 / 1 / 24** |
| **64, total** | **8** | **1 / 0 / 7** | **4 / 0 / 4** |

The four newly predicted short product rows were A000009, A000700, A000712 and A000726. Correct short arithmetic-set forecasts were A001248, A001358 and A030513. Two digital rows, A014577 and A020985, became predictable from 64 observations. A016156 produced the wrong six-term forecast under both Java configurations from 14 values and the correct six-term forecast from 64 values. None of the new methods improved the short hashed-sample score. No generator arm reached its budget or offered conflicting complete rollouts across the 42 input rows in this trial. [Predictions](results/portfolio.tsv) · [Baseline](results/polynomial.tsv) · [All hypotheses and abstentions](results/alternatives.tsv)

## Development panel and controls

On the previous 15 official cases the combined finder got all six forecasts correct for all 15, versus 12 with the polynomial finder alone. Three of those entries motivated the new methods. Both configurations gave the wrong third forecast on the delayed synthetic Fibonacci continuation. On the independently generated block of 10,000 fair bitstrings, the polynomial baseline gave 7 exact forecasts, 418 wrong forecasts and 9,575 abstentions. The combined search gave 7 exact, 425 wrong and 9,568 abstentions. These counts measure complete six-bit continuations with a fixed seed. They include all polynomial predictions.

## Local run and costs

On Linux/Java 25 the two isolated Java processes for the 42 external inputs took 0.126 s and 0.282 s for the baseline and combined search; their peak resident sizes were respectively 54,884 and 77,716 KiB. JVM startup, class loading, fitting, six-term rollout and writing all candidate diagnostics are included. Each process had a 192 MiB maximum Java heap and two active processors. This is one measurement with locally cached data. [Recorded process totals](results/java-resources.json)

From the repository root, with Java 25, Maven and Python 3:

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=SequencePortfolioTest -Dsurefire.failIfNoSpecifiedTests=false
cp=$(python3 -c 'import xml.etree.ElementTree as E; from pathlib import Path; p=next(Path("regelsuche-discovery-sdk/target/surefire-reports").glob("TEST-*SequencePortfolioTest.xml")); print(E.parse(p).find(".//property[@name=\"java.class.path\"]").get("value"))')
panel=docs/research/sequence-generators
python3 "$panel"/evaluate.py --classpath "$cp" --output /tmp/regelsuche-transfer
python3 "$panel"/evaluate.py --classpath "$cp" --output /tmp/regelsuche-regression --regression
python3 "$panel"/evaluate.py --classpath "$cp" --output /tmp/regelsuche-random --controls
diff "$panel"/results/portfolio.tsv /tmp/regelsuche-transfer/portfolio.tsv
diff "$panel"/results/polynomial.tsv /tmp/regelsuche-transfer/polynomial.tsv
```

To regenerate the source fixtures, run `python3 docs/research/sequence-generators/prepare.py /path/to/local/oeisdata /tmp/regelsuche-sources` with the pinned commit, source trees and the 44 record blobs available locally. All three resulting files were verified byte for byte. The [entry manifest](sources.tsv) includes every original offset and Git blob ID. OEIS entries and their numeric derivatives are provided under CC BY-SA 4.0 by the OEIS Foundation and its contributors. [Source revision and licence](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216)
