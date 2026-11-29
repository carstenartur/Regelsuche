# Paid native size receipt

The ordinary primitive frontier inspects a state's complexity for scheduling and then checks the node-count goal when it admits that state. SHARED keeps an identity table of expression sizes. NATIVE passes the scheduler's measured size directly to the goal check through one query-local expression/count pair. It pays for creating the receipt, every native node visit, every publication of a pair and each identity comparison when consuming the receipt. If a different expression intervened, the goal check pays for a fresh native traversal and publishes the new measurement. Prepared models, custom goals and resource-observed queries keep their configured execution paths. Both controls use the same providers, scheduling, primitive verification and independently replayed proof.

| Public stream | Cases | SHARED on time | NATIVE on time | SHARED total work | NATIVE total work |
| --- | ---: | ---: | ---: | ---: | ---: |
| MIXED | 1,024 | 861 | 874 | 622,234 | 613,786 |
| A | 512 | 384 | 384 | 339,904 | 336,544 |
| B | 512 | 384 | 384 | 308,384 | 304,032 |
| C | 512 | 384 | 384 | 291,488 | 287,072 |
| D | 512 | 480 | 480 | 183,362 | 180,802 |
| E | 256 | 224 | 224 | 170,048 | 168,672 |

On E9, SHARED used 244 units for search and 12 for final replay. NATIVE found the same three-step proof in 239 plus 12. A regression sets aside five units before starting the solver and confirms successful replay under the remaining 251-unit cap. Reserving six units makes the answer exceed its remaining allowance. The trained selector pays its actual dispatch and training costs in the separate seven-arm comparison.

The work breakdown includes mathematical audit costs for all tasks. Each digest covers the full sequence of records with their proof-path hashes. All six streams were public during development. [Full costs and ledger hashes](native-receipts.json)

To reproduce from the repository root with Java 25 and Maven, run two fresh JVMs with opposite arm orders. The study checks each SHARED digest and its aggregate against the previous publication.

```bash
runs=$(mktemp -d)
for r in 0 1; do
  mvn -B -pl regelsuche-learning -am -Dtest=SharedNodeReceiptStudyTest \
    -Dsurefire.failIfNoSpecifiedTests=false "-Dreceipts.research=$PWD/docs/research" \
    "-Dreceipts.output=$runs/receipt-$r.json" "-Dreceipts.rotation=$r" test || exit 1
done
cmp "$runs/receipt-0.json" "$runs/receipt-1.json"
```
