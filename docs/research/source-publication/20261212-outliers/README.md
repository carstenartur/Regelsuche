# Original source and publication transport: outliers

## Two distinct identities

This package preserves the exact original Git objects while making the reviewed
files available through a separate publication commit. New API commits are
publication states, **not historical protocol or executable freeze commits**.
Their author, committer, timestamp and commit identifiers may differ from the
originals. The recorded original source and result identities do not change.

| Original record | Identity |
| --- | --- |
| Reviewed original tip | `c2363c138b1db601da38ce7f78b489bec0deef2f` |
| Complete original tree | `56c0707d258250cc5878709757499f400f00fb1d` |
| Ordered original parents | `a42868c3ed28b234bdb9e2761d60e2001cb3de5c 3917b8d836ab7b06d3580c751d77ce0745b84d52` |
| Original bundle SHA-256 | `0fa6747ddc68fc1cc3d3af6a0a7f6f927315894f67c63192a83bff53d77efdff` |
| Original bundle bytes | 102710 |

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

First import the original reference bundle supplied in the same publication tree:

```bash
sha256sum docs/research/source-publication/20261212-reference/frozen-source.bundle
git bundle verify docs/research/source-publication/20261212-reference/frozen-source.bundle
git fetch docs/research/source-publication/20261212-reference/frozen-source.bundle \
  refs/heads/publication-original/20261212/reference:refs/heads/reproduce-original-reference-20261212
```

Its hash is recorded in that package's `provenance.json`. This restores the exact
original reference commit `3917b8d836ab7b06d3580c751d77ce0745b84d52`. The feature bundle intentionally excludes
that reference and its public ancestors, so it does not duplicate the large
reference evidence. Both required bundles are present in this publication tree.

Compare the following checksum with the value above, then import the original
source from this bundle:

```bash
sha256sum docs/research/source-publication/20261212-outliers/frozen-source.bundle
git bundle verify docs/research/source-publication/20261212-outliers/frozen-source.bundle
git fetch docs/research/source-publication/20261212-outliers/frozen-source.bundle \
  refs/heads/publication-original/20261212/outliers:refs/heads/reproduce-original-outliers-20261212
```

The imported commits retain their original trees, ordered parents, author and
committer records. Follow the restored original protocol and its pinned inputs
when reproducing an experiment. Any later reproduction has its own execution
receipt; it does not rewrite the historical freeze or reported result.

## Historical intermediate, separate from the final result

The bundle additionally preserves `66ee26c9bbafed565f8b500223555e44851955c5` as
`refs/heads/publication-original/20261212/outliers-result-before-amend`. It is the original result commit before its amendment to
`a923847b417654cfa760fe7b90120d541f6105e4`, with the same original protocol parent
`b6d89345bb0b6f09c7031931b3fe32be1d87c787`. Only `evidence.json` and `evidence.zip`
differ between those result trees. This archive reference is neither the final
feature tip nor a new protocol freeze. The final published study and its original
result files remain unchanged.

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
