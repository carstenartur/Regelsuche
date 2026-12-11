# Frozen experiment and publication source

The original experiment has three distinct source identities:

| Record | Git commit |
| --- | --- |
| Current mathematical/discovery product used in the comparison | `52fb159bf73cb649e34798516cee9e086c851f1e` |
| Independently reviewed harness, before any public observation | `26752105e45120b7cd4aba22f96a8325362dcbb5` |
| Subsequent commit retaining the executable/runtime freeze | `6b87bbda2a90acc173d201caf15e460a94cea80b` |

The submitted historical solver is
`b5b450ace959abe4892fc4694d846d8ddae694df`. The recorded Java classes,
dependencies, source files and runtime inputs are bound by
[`executable-source-manifest.json.gz`](executable-source-manifest.json.gz)
and [`runtime-companion.json`](runtime-companion.json). These records remain
historical when the code is integrated into later main or release commits.

## Restore the exact original Git objects

[`frozen-source.bundle`](frozen-source.bundle) is a 4,822,406-byte Git bundle.
Its SHA-256 is
`fc46772074d0d47c06531f5edc84088cbd5bddae8c25247c3f2b8ca061e1ca5a`.
It advertises `refs/heads/research/erbench-prequalification-20261211` at
`6b87bbda2a90acc173d201caf15e460a94cea80b` and requires the public repository
ancestor `a8e5c76dda156efc530580a981d3a97019b64188`.

From a full Regelsuche clone containing that prerequisite, run:

```bash
sha256sum docs/research/hybridsr/erbench-prequalification/frozen-source.bundle
git bundle verify docs/research/hybridsr/erbench-prequalification/frozen-source.bundle
git fetch docs/research/hybridsr/erbench-prequalification/frozen-source.bundle \
  refs/heads/research/erbench-prequalification-20261211:refs/heads/reproduce-erbench-20261211
git worktree add ../regelsuche-erbench-reproduce reproduce-erbench-20261211
```

The restored worktree contains the exact original protocol and bridge. Follow
that protocol with its pinned upstream source, product revisions and toolchain.
A new machine has different absolute classpath locations and must retain its
own executable freeze and reproduction outputs. The original freeze and
reported experiment identities stay unchanged.

## Publication-only bridge extraction

After the original experiment was frozen, the repository's existing quality
gate identified a complexity hotspot in the historical replay bridge.
The publication copy extracts ordered portfolio verification and single-candidate
scoring into two helpers. The original running experiment continues to use its
frozen bridge and class files. The mathematical solver, numerical expressions,
selection rules, limits and scoring thresholds are unchanged.

| Bridge source | SHA-256 |
| --- | --- |
| Original frozen source | `d38d7c5102342fee2e61cffc0b10423703b1ffa130cee4c9c9ad34908ae2c9bc` |
| Publication source after extraction | `cdf637279b39a6a067b8192da28d4c99937b4e48a0bf5ad807dd366463498c1f` |

Independent review and 13 constructed scenarios covering 30 original/publication
requests verified ordering, errors, native table bytes, selected-vector bytes,
nonfinite cases and file-creation behavior. All 4,303 frozen historical
classpath artifacts remained unchanged. A separate comparison of all 768
historical native replays is required before this publication change is merged;
its receipt belongs with the completed study. Its outputs are separate from
the original frozen evidence.

The complete measurement audit package is retained separately with its member
inventory and hashes. The compact result tables and decision report are added
after the declared evaluation phases. Source availability and successful
controls establish reproducibility prerequisites; comparative performance and
any competition-entry decision require the complete result and its stated limits.
