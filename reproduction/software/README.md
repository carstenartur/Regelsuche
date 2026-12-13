# Reproduce three released Regelsuche workflows

This is an independent Maven consumer of **Regelsuche 0.5.5** from Maven Central.
It has no Regelsuche parent POM, reactor dependency, source-directory injection,
or file repository. Copying this directory outside the checkout is sufficient.
Its dependency coordinates stay pinned when the development version advances.

## Run

Install JDK 25 and Maven 3.9.9 or newer in the 3.x line. From this directory:

```bash
java --version
mvn --version
mvn --batch-mode --no-transfer-progress verify
```

The first run downloads ordinary Maven dependencies. A successful build runs
all three programs below and their embedded assertions. A failed assertion
fails `verify`; merely printing an expression cannot pass.

| Program | Question answered | Executable checks |
| --- | --- | --- |
| `example.HelloRule` | Can a published plugin register and replay `x + 0 -> x`? | Service loading, exact result, replay, rejection of `x + 1`. The algebraic identity is supplied by the plugin author. |
| `example.CheckedPairReduction` | Can a searched plan replace the exact pair sum by a one-pass moment computation? | Independent plan verification, rejection against a changed source, 364 direct-loop comparisons including empty/duplicate inputs, exact integers above the primitive range. |
| `example.EquationDiscovery` | Can the released SDK recover a numerical model from observations? | 160 constructed rows, internal split accounting, finite validation errors below `1e-20`, three unused points with absolute error at most `1e-10`. This is a tutorial control, not a benchmark. |

Run one program after compilation, for example:

```bash
mvn --batch-mode compile exec:java -Dexec.mainClass=example.CheckedPairReduction
```

## Expected observations

The first two programs print these assertions after checking them:

```text
rule=hello-add-zero
before=x + 0
after=x
replay=VERIFIED
negative=REJECTED
proof=AUTHOR_SUPPLIED_IDENTITY
pair=VERIFIED_ONE_PASS_54
pair-counterexample=REJECTED
pair-direct-comparisons=364
pair-large-integers=EXACT
```

The discovery example prints `equation=FOUND`, `features=3`, `rows=160`, its
actual fitted formula, the observed validation errors and
`unseen-points=VERIFIED_3`. Formula spelling and floating-point residuals are
diagnostic output, not byte-level pass criteria. The generator is
`-7.25*x2*sqrt(x0)/x1` on positive inputs. Numerical agreement at finitely many
points does not establish a symbolic identity or an unrestricted domain claim.

## Retain a machine-readable run receipt

Python 3.9 or newer is optional; the ordinary Maven command above is sufficient.
For a shareable log and receipt:

```bash
python3 verify.py
```

The script writes `target/software-reproduction.log` and
`target/software-reproduction-receipt.json`, binding source and resolved-JAR
hashes, tool versions, process exit status and expected observations. It requires
the three Java sources and service registration, captures their current bytes,
and builds them in a fresh temporary directory. Existing `target/classes` and
old source timestamps cannot supply a successful result. Every
attempt is also preserved under `target/software-reproduction-runs/`; the two
top-level files are convenience copies of the latest attempt. `--maven /path/to/mvn`
selects an executable; `--offline` explicitly records cache-only execution.
Keep failed receipts too, and copy any records to retain before `mvn clean`
removes the target directory. Do not edit them into passing results. The receipt
deliberately makes no claim of external independence or competition
qualification; a reviewer records independence separately in the
[external evaluation protocol](../../docs/external-evaluation.md).

Maintainers can run the source-binding regression controls with
`python3 -m unittest -v test_verify`. This requires already cached Maven
dependencies and JDK 25; `REGELSUCHE_EXAMPLES_MAVEN` selects the Maven executable.
The controls compile a real baseline and check missing sources, changed sources
with old timestamps, and preservation of a failed attempt before a later pass.

These examples verify installation and bounded behavior. They do not reproduce
the ERBench or Silverbox campaigns, assess first-time-user success rates, prove
all plugins sound, or demonstrate superiority to SymPy. The
[software paper](../../paper/software-paper.md) and
[evidence map](../../docs/research/product-readiness.md) give those boundaries.
