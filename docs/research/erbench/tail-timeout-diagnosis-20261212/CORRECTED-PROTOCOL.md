# Separately declared transport control after a missing-dependency error

The original plan was frozen as `cb88371313222ccbdc7e8ea067dd71b8a8a414ea`.
Pre-launch cap/partial-log corrections were frozen as
`cd75f9f967e007cab27a9b389e8d4bce807c99f7`. The resulting four attempts are
retained unchanged in `attempt-1`; all exited with an export error. Their
searches returned normally after 1.917--2.597 seconds, but the standalone
classpath lacked the SDK's Jackson dependency. Native encoding then raised
`NoClassDefFoundError: com/fasterxml/jackson/core/JsonFactory`. Compilation
and the constructed process/kill controls had not exercised that codec.
This was a harness setup error, not a product timeout or successful export.

The coordinator explicitly authorized a new, separately named control after
this diagnosis. It does not resume or retry an entry in the first run. Both
sets of outputs, hashes, process statuses and timing values remain visible.
No historical ERBench receipt or numerical result changes.

Before opening a saved case in the corrected run, `preflight.py` obtains all
dependency JARs from the fresh SDK Surefire report, strictly compiles the
unchanged Java driver and runs its entire search, portfolio export and RNP1
encode/decode path on the constructed affine data `x=-0.5+i/24`, `y=2*x+3`,
24 rows. Its completion and native bit-equality receipt binds the actual
classpath, JAR hashes, Java binary and driver class. The corrected coordinator
requires that successful receipt for the exact supplied classpath and driver.

After the preflight succeeds, commit this corrected declaration and harness
before launching **four new attempts**, in a separate `attempt-2` directory.
The two IDs and their exact training bytes, order, translated configuration,
provider `none`, ordinary selection, full/30,000-ms arms, 45-second hard cap,
768 MiB heap, CPU 0 affinity, single active processor and serial execution are
identical to the [first declaration](PROTOCOL.md). Product code remains
`ff7e1a63d138e2e395db6fdcdbf225928e466be3`. No allowance, feature, case choice
or model-selection setting is adjusted to improve a result.

The only operational changes are a complete declared SDK dependency classpath
and the required successful end-to-end constructed preflight. There is no
evaluation/holdout access, reference formula, author score or competition
classification. New process results cannot retroactively repair the first
run. If the corrected searches again finish below the requested 30 seconds,
report no observed deadline rescue and no reproduction of the historical tail
under the newly recorded isolated conditions.
