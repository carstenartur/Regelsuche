# Automatic-singularity refactor qualification

The integration quality gate identified the combined dispatch, root solving and
bilinear elimination in `DarbouxRationalSingularities.discover` as one complex
method. Separate private methods now express separated quadratics, bilinear
coefficient extraction, the elimination polynomial, and candidate recovery.
The supported classes, tests, thresholds, exact arithmetic order, statuses,
independent substitution and work charging remain unchanged.

The [new source manifest](source-sha256.txt) binds this refactored implementation.
The original [qualification](../qualification.json), [source manifest](../source-sha256.txt)
and [results](../results.csv) remain untouched as historical evidence.

The focused existing tests repeat rational translations, scaling, repeated and
irrational roots, unsupported/nonisolated cases, cancellation and work limits,
C1 composition and the canonical whole-workflow transport. All 21 tests in three
suites passed with no failures, errors or skips under Java 25.0.5.1 and Maven
3.10.2; [qualification.json](qualification.json) records the exact invocation.

The existing automatic rational-logistic test was rerun as part of this focused
qualification. It again returns four factors, rank three, no caller points and
11,977 total work units. The [retained repeated row](results.csv) is byte-identical
to the original result file. The supplied-point C1 control also remains at four
factors, rank three, 27 assignments and 11,704 work units. This repeat is
sufficient for the extraction-only source change; no new experiment or broader
benchmark was run or claimed.

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery -am -Dtest=DarbouxRationalSingularitiesTest,DarbouxSpectralSearchTest,DarbouxAnalysisWorkflowTest -Dsurefire.failIfNoSpecifiedTests=false test
```
