# Program discovery: native complexity and product qualification

Final source: `6fd80e9f64e872ace66c9c78ab50fb6c5c8833fb`; tree
`8154c33449460b091444082194c9ba01eb3608d4`; main included through
`7f5020e3aac6a226ad3449cf73ed8ac265d8fe14`.

That locally qualified source is published as
[`9d247c6ff2410c092ae78c690974f10a71ac75b2`](https://github.com/carstenartur/Regelsuche/commit/9d247c6ff2410c092ae78c690974f10a71ac75b2)
with exactly the same tree `8154c33449460b091444082194c9ba01eb3608d4`.
The recorded tests remain attributed to local `6fd80e9f`; this mapping does not
claim a new run on the published commit.

**Final result:** 38 selected Java-25 product tests passed across 21 reactor
modules, without failures, errors or skips. The released native complexity
extractor plus the unchanged repository hotspot verifier passed with 17 current
hotspot identities and no violations. The strategy-code-reference check passed.
This is not a claim that the complete Gradle or AI-knowledge lifecycle ran.

| Original run | Product tests | Native result |
| --- | --- | --- |
| `bb2bb21` | 38 passed | Cost dispatcher: 34 cognitive / 19 cyclomatic |
| `00e74b22` | 38 passed | Combined scalar/scratch test: 34 / 13 |
| `6fd80e9f` | 38 passed | Passed |

The first run's product sources match `bb2bb21`; one uncommitted documentation
link was added during qualification. It is not attributed to an unchanged whole
commit tree. The later two runs used the exact clean commit trees in the receipt.
The final eight-line test extraction preserves the same test, loop inputs,
assertions and execution order. No baseline, policy limit or exception changed.

`verification.json` binds each observed run to its source, exit status, runtime,
original file path, uncompressed SHA-256 and gzip SHA-256. All 48 compressed
artifacts were decompressed and compared byte for byte with their originals.
They retain the three Maven logs, 18 original Surefire XMLs, three full native
measurement/report sets with class and test method facts, native stdout/stderr,
the final four strict compiler input lists, the strategy log and native build log.

`product-source-manifest.json` binds the final 16-file slice to Git blobs and
SHA-256 values. `tooling/source-manifest.json` binds the 37 unchanged released
Java sources plus service resource; `tooling/classpath-manifest.json` binds the
22 resolved dependency JARs. The exact reusable invocation, source restoration,
scope and runtime paths are documented in `tooling/README.md`.

## Reconstructing the intermediate sources

The lossless full-index Git patches in `source-reconstruction/` reproduce
`bb2bb21` → `00e74b22` → `6fd80e9f`. Their raw and gzip hashes, starting and
resulting trees are in [source-reconstruction.json](source-reconstruction.json).
Both patches were applied sequentially to a separate Git index, starting at the
publicly reachable `bb2bb21`; `git write-tree` matched both original target trees
exactly. No working source tree or test result was relabeled during this check.

To reproduce, fetch the published commit above, select a fresh `GIT_INDEX_FILE`,
run `git read-tree bb2bb21e1d2d13b236ab17638475481bc8a0b395`, then decompress and
apply each patch in order with `git apply --cached --binary`. Compare
`git write-tree` after each step with the corresponding receipt. The first run's
additional uncommitted documentation link remains explicitly outside its
whole-tree claim.

The field-name-only review of the 26 XML/log files found no candidate secret
property names; [field-name-review.json](field-name-review.json) records its
precise scope. No field values were emitted or retained by that review.

These are retained observations, not newly executed tests. The D feature diff
remains separate from this evidence bundle. All files were prepared locally;
publication is handled separately by the coordinating agent.
