# Original source and publication transport: reference

## Two distinct identities

This package preserves the exact original Git objects while making the reviewed
files available through a separate publication commit. New API commits are
publication states, **not historical protocol or executable freeze commits**.
Their author, committer, timestamp and commit identifiers may differ from the
originals. The recorded original source and result identities do not change.

| Original record | Identity |
| --- | --- |
| Reviewed original tip | `3917b8d836ab7b06d3580c751d77ce0745b84d52` |
| Complete original tree | `f239cf7941af45c05ff37f40af5dd4de664ba6a5` |
| Ordered original parents | `d6187057d41058ffcc3994156e245424524ca775` |
| Original bundle SHA-256 | `dba9bce48a8c6bda55c4813eda7463f5bcf5f137ef19f80a3cc838833db17f0c` |
| Original bundle bytes | 6817979 |

Every original tracked path, file mode and blob identifier remains unchanged.
`original-tree-manifest.json.gz` inventories the complete original tree without
path exclusions. Only publication provenance is added. A feature publication also
contains the unchanged reference publication package. `provenance.json` names the
exact additions, bundle prerequisites, preserved commits and original checkpoints.

## Restore the exact original commits

Use a full Regelsuche clone containing the public prerequisite
`d6187057d41058ffcc3994156e245424524ca775`. The repository's earlier frozen-source bundles and historical
runtime records retain their existing purpose and identities. This package does
not replace an original method, runtime freeze, scoring manifest or result.

Compare the following checksum with the value above, then import the original
source from this bundle:

```bash
sha256sum docs/research/source-publication/20261212-reference/frozen-source.bundle
git bundle verify docs/research/source-publication/20261212-reference/frozen-source.bundle
git fetch docs/research/source-publication/20261212-reference/frozen-source.bundle \
  refs/heads/publication-original/20261212/reference:refs/heads/reproduce-original-reference-20261212
```

The imported commits retain their original trees, ordered parents, author and
committer records. Follow the restored original protocol and its pinned inputs
when reproducing an experiment. Any later reproduction has its own execution
receipt; it does not rewrite the historical freeze or reported result.

## Qualification and chronology limits

The existing qualification belongs to the reviewed original tree. This additive
publication tree requires its own normal native and CI checks; the old results do
not automatically qualify the new tree. Preparing this package runs no fit,
scientific audit, Maven build or new benchmark, and supplies no new performance
claim. The separate confirmation membership remains a membership commitment only;
this transport step does not freeze its executable runtime or execute its fits.

The bundle preserves the previously recorded object graph and chronology records.
It does not create independent evidence that a freeze happened at a past time.
New publication or local validation commit identifiers are recorded outside these
files after tree creation, avoiding a self-referential commit or tree hash.
