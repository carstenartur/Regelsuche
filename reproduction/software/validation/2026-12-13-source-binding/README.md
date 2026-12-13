# Fresh-source receipt correction

Review found that the first receipt helper could run old `target/classes` after
the corresponding sources were removed. The original missing-source regression
therefore failed: Maven and the old helper returned success. The prior v1
receipt and log remain unchanged in [their original directory](../2026-12-13/).

The v2 helper requires the three Java files and service registration. It captures
all input bytes, builds those bytes in a fresh temporary directory, and compares
the complete original input inventory after execution. Old build output is never
copied. Per-attempt logs remain outside that disposable build directory.

## Observed controls

- [Original regression](regression-before.log.gz): one test, one expected failure
  against the original helper. Removing every source still returned success.
- [Corrected regressions](regression-after.log.gz): three tests passed. Missing
  sources fail, a deliberately failing Java source with an old timestamp is
  executed, and a failed attempt survives a later successful attempt.
- [Fresh v2 execution](software-reproduction-receipt.json): all three released
  workflows passed against 17 resolved 0.5.5 runtime JARs. The
  [original execution log](software-reproduction.log.gz) is losslessly compressed;
  the receipt hashes its uncompressed bytes.
- [Manifest](manifest.json): verifier, regression source, POM, and retained
  artifact hashes. The receipt also hashes all example inputs.

The tests use actual Maven compilation and Java execution. To repeat with JDK 25
and already cached dependencies, run from `reproduction/software`:

```bash
python3 -m unittest -v test_verify
python3 verify.py --offline
```

Set `REGELSUCHE_EXAMPLES_MAVEN` for the regression suite or use the receipt
helper's `--maven` argument when the Maven executable is not on `PATH`.

These are project-local source-binding and installation checks. They do not
establish external human replication, competition performance, or qualification.
