# Explicit historical comparative publication

This follow-up to `d41d53f7` fixes the frozen public comparison consumer.
Ordinary BestFirst, AStar, Beam and shared-fragment producers keep their current
search defaults. Named historical factories retain the published identities;
current configurations bind their different policies in provenance. No budget,
reference artifact, gate threshold or previous receipt changes.

The retained original publication rejection is reproduced locally. After the
legacy correction, the unchanged gate also rejects the shared-fragment work
counters. Both negative results remain in the logs. The final Java 25 / Maven
cohort passes all 49 tests; two fresh productive `--public` invocations execute
all 71 rows, validate every frozen input, and generate 152 byte-identical files.
The shared-fragment test checks complete decompressed original content. Original
compressed inputs remain byte-identical; they are not regenerated.

`qualification.json` binds sources, commands, tool versions, input/output hashes
and the full native result. The seven policies and accepted e5b reference remain
unchanged. The separate hosted PR integration remains an additional gate.
