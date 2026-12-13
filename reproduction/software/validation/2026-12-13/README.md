# Project-local release consumer verification

The three example classes ran against **Regelsuche 0.5.5** with Temurin
25.0.5.1 and Maven 3.10.2. The retained successful attempt was copied outside
the Git checkout and executed offline after Maven Central resolution. No
project source classes or reactor installations were added to its classpath.
The receipt records all example/POM/verifier inputs and 17 resolved runtime JARs.
It uses the original v1 verifier. Review subsequently found that this verifier
could accept stale compiled classes in a reused build directory; that limitation
does not turn this observed outside-checkout run into a new verification of v2.
The v2 verifier requires the sources and compiles captured inputs in a fresh
directory. Its separate regression controls and run are recorded in
[the source-binding correction](../2026-12-13-source-binding/README.md).

- [Original successful log](software-reproduction.log.gz), losslessly gzip-compressed;
  the receipt hashes the uncompressed bytes.
- [Original successful receipt](software-reproduction-receipt.json).
- [Unavailable-command negative control](unavailable-command-control.json).

The missing-Maven control returned failure before the successful attempt.
Both per-attempt receipts remained present; the later pass did not overwrite
the failed attempt. Each successful Java program executed its assertions,
including the changed-source rejection, 364 direct pair-loop comparisons,
exact large integers and three unused numerical observations.

This is automated project-local verification. The outside-checkout run
establishes packaging isolation; it does not establish an independent human
replication, a usability score or competition qualification. Source or
dependency changes require a new receipt. The files retain their original
paths and timestamps as execution metadata; those paths are not setup
requirements for another machine.
