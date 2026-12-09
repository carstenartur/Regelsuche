# Recombined response functions on unseen observations

Using the ordinary SDK winner, the broad Java portfolio recovered zero of the nine noiseless cases by the frozen numerical criterion. Enabling `withRecombinedResponses()` on that same portfolio recovered all nine. Each case had 120 fitting/validation observations drawn from a square of side two and 160 new evaluation observations from a square of side four. No external evaluation targets entered model construction or selection.

| Constructed response | Broad | Broad plus recombination |
| --- | ---: | ---: |
| Product of a cosine and a sine | 0/3 | 3/3 |
| Product of an exponential and a hyperbolic tangent | 0/3 | 3/3 |
| Sum of a scaled sine and a scaled hyperbolic tangent | 0/3 | 3/3 |
| Independent uniform noise | 0/3 | 0/3 |

The extension evaluates sums and products of pairs of unary functions selected from sine, cosine, exponential and hyperbolic tangent, over at most four input columns. A bounded grid admits up to eight distinct structures using only fitting rows. For each pair of trial rates, least squares refits the intercept and outer coefficient(s) on the full fitting fold. Both existing validation folds then participate in the ordinary ranking.

For the nine recovered cases, the evaluation NMSE was between 1.68e-18 and 1.37e-16. The threshold was 1e-8. On the third independent noise draw the extension selected a recombined expression, increasing NMSE from 1.016 to 1.038. The summed search times were 827 ms for the broad arm and 928 ms with recombination. Each draw ran broad first and included one measured call per arm. These times describe this run. The families explicitly exercise the proposed grammar, and the evaluation measures numerical recovery on new points. The [separate public ERBench follow-up](erbench/README.md) measures both selected symbolic recovery and coverage of the candidate portfolio on unrelated tasks.

[Protocol before implementation](https://github.com/carstenartur/Regelsuche/blob/207faf73025e25e6373c832180a1fed6c6aca23e/docs/research/recombined-response/protocol.md) · [24 output rows](results.tsv) · [Maven run with Java 25](https://github.com/carstenartur/Regelsuche/actions/runs/48171759670/job/147851743408)

From the repository root with Java 25, run

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk -am \
  -Dtest=RecombinedResponseTest,RecombinedResponseStudyTest \
  -Drecombined.study=true -Dsurefire.failIfNoSpecifiedTests=false test
```
