# Component-driver maintenance after the completed study

This record concerns a structural cleanup of the supplied-formula control driver.
It does not change the production solver, study protocol, discovery worker, frozen
runtime, original component measurements or any of the 432 discovery fits.

## First integration failure and correction

The first [integration CI run](https://github.com/carstenartur/Regelsuche/actions/runs/48938822826)
at head `5fc6b8c9548169b9079356f8310e9cc29c825799` rejected
`StableMechanismStudy.positive(...)`: the original 0.1.10 extractor measured
cyclomatic complexity **36**, above the existing limit **35**. The retained
[CI binding](ci-failure.json) identifies the actual merge tree, job, artifact and
unmodified failure reports.

The reproduction driver now delegates source-formula construction to
`sourceFormula(...)` and stress-point construction to `stressPoint(...)`.
The independent delta review reconstructs the new file from exactly these two
extractions. Every branch expression, default failure, seed, random-call order,
arithmetic operation and the single creation of `qs` remain unchanged.

The first cleanup extracted only the source formula. It passed the absolute
quality limit, but the repository's separate hotspot comparison still rejected
the new `positive(...)` hotspot. That attempt and its failure are retained. The
second cleanup additionally extracts stress-point construction and passes both
unchanged gates. No thresholds, baselines, source filters or policy exceptions
were changed.

| Source | `positive` cyclomatic complexity | Absolute quality check | Hotspot comparison |
|---|---:|---|---|
| Original study source | 36 | Failed in hosted CI | Not used to authorize integration |
| First cleanup | 29 | Passed locally | Failed locally: new hotspot |
| Final cleanup | 21 | Passed locally | Passed locally, no exceptions |

The final local repository maxima are **33 cyclomatic** and **64 cognitive**, with
limits 35 and 65. The new helpers measure 8/0 and 9/1 respectively. The original
extractor's 37 core sources and 19 runtime JARs were checked before the local
invocation; the source commit `b409bed957c31d63ce7b6ef37205890f0f0ebd9a` declares
version 0.1.10. The original repository hotspot reporter was used unchanged.

[quality-verification.zip](quality-verification.zip) retains the exact reports,
commands, source/runtime bindings and independent reviews for both attempts;
[its manifest](quality-verification-manifest.json) binds all 25 included files.
Large derived repository inventories are omitted from this compact copy. These
are local branch checks; the complete hosted CI on the synthetic merge tree is
a separate integration requirement.

## Original and maintained sources

| Version | SHA-256 |
|---|---|
| Original measured component driver | `1ff2734f47b260719fb03f77df30a07f39f986f465b2cca4376b8fb196f8d6f7` |
| First cleanup | `6156056ac637672bd69a2c40344f4f7701c8c9627d1f0da5e5f99fedafa9e72d` |
| Final cleanup | `bd24ccc5a72bdb8c033ea342cdea53299ae925bcda5eaae451d469abb75383ac` |

The [original source](StableMechanismStudy.original.java.gz) is byte-identical to
the file in commit `5fc6b8c9548169b9079356f8310e9cc29c825799`, the retained study
sources and the study archive. The [first cleanup](StableMechanismStudy.attempt-01.java.gz)
is retained separately. The current uncompressed source is the maintained
reproduction driver, not a replacement for the source hash in the original freeze.

## Complete component-output comparison

The final driver compiled with Java 25 and `-Xlint:all -Werror`. It ran exactly
once on each of the two frozen classpaths, in new output/class directories. The
first cleanup had no component execution; only its source inspection and quality
checks had run. No discovery fit or original study command was repeated.

On each classpath all 72 records match the original: 48 rewrite controls and 24
rejection controls, with 6,144 stress points and all 104 domain checks preserved.
The complete comparison preserves array order, JSON types, numeric lexemes and
signed zero. All **25,928 double values** are IEEE-bit-identical, including **32
negative zeros** and **1,072 positive zeros**; all 504 integer lexemes and 5,328
NaN/infinity strings are unchanged.

Raw JSON bytes differ only in object-key order within the 104 `domain_points`
objects. The two retained original outputs already differ in key order. The
comparison sorts object keys only and obtains identical complete canonical
outputs. There was no retry to obtain a particular key order and no serialization
change. Raw hashes remain separate from canonical hashes in the comparison record.

The [comparison summary](component-comparison.json) exposes those hashes and
counts directly. [component-comparison.zip](component-comparison.zip) preserves
the complete comparator, its eight controls, all four original/new raw outputs,
compiler and execution logs, immutable input/runtime bindings and source snapshots.
Its internal manifest binds every payload file. The outer [checksums](checksums.json)
bind all files in this maintenance record.
