# CAVA-Installer: gemeinsamen Validierungspfad erkennen

## Ursache und abgegrenzte Änderung

Der Produktlauf [49128205428, Job 151125489687](https://github.com/carstenartur/Regelsuche/actions/runs/49128205428/job/151125489687)
erreicht nach dem vollständigen Maven-Reaktor die CAVA-Phase `buildMethod`.
Der originale [innere Containerlog](original-build-method.log) endet nach
`running install.sh` mit:

> The selected SDK lacks SRBench profiles, refit stability checks or regularized models.

Der Docker-Schritt endet mit Code 2. Der Quellen-Guard verlangt noch
`RepeatedEquationValidation.fitStable(` und `fitRegularized(`. Die tatsächlich
ausgecheckte CLI ordnet `CV_STABLE` beziehungsweise `CV_REGULARIZED` bereits
`Mode.STABLE` und `Mode.REGULARIZED` zu und übergibt den Modus an
`RegelsucheDiscovery.validateConfiguredEquations` mit gemeinsamer Deadline.
Die Quelle besitzt die benötigten Fähigkeiten; der alte Textguard erkennt
ihren gemeinsamen Aufrufpfad nicht.

Die Korrektur erhält alle bisherigen Oberflächenmarker. Der gemeinsame Pfad
wird nur akzeptiert, wenn beide richtigen `case`-Zuordnungen **und** der
konfigurierte SDK-Aufruf vorhanden sind. Der vorher akzeptierte direkte
Facade-Pfad bleibt erhalten; daraus folgt keine allgemeine Zusage für andere
historische Revisionen. CLI, Solver, Standardauswahl und mathematische
Bewertung ändern sich nicht.

Dies ist weiterhin ein konservativer **Quellen-/Kompatibilitätsguard**.
Er kompiliert oder analysiert Java nicht semantisch. Die unveränderte vollständige
CAVA-Qualifikation muss Installation und tatsächliches Laufzeitverhalten am
nachfolgend veröffentlichten Stand prüfen.

## Quellbindung und Originalbeleg

| Gegenstand | Bindung |
| --- | --- |
| Veröffentlichter Ausgangshead | `03c2041040e6bfdd4e856445abea960578057c92` |
| Tatsächlicher CI-Checkout | `c6fa795e77cf07d3435283ac0742e46ca59b5d34` |
| Gemeinsamer Ausgangsbaum | `bd444f62bd52bed7d19c85e70ddd9e2adbfe9b99` |
| Originalartefakt | `16686348874`, `cava-container-qualification`, 31.844 Byte |
| Artefakt-SHA-256 | `cf857bc455e33fb385e3054b9691546937d870fafdd4e7fe04d69a5636b67794` |
| Lokal geprüfter Code-Commit | `5ee1dc5ac4835a23b0704db04a33db101df33c9f` |
| Lokal geprüfter Codebaum | `778334f8def7724408555cf0d861c7eeeed209c8` |

[source-manifest.json](source-manifest.json) bindet alle vier geänderten
Code-/Testdateien, die unveränderte tatsächliche CLI, Laufzeitversionen und
alle Logs über SHA-256. Der lokale Code-Commit ist im
[inkrementellen Quellbundle](implementation.bundle) enthalten. Ein späterer
Transport über die GitHub-Schnittstelle kann eine andere Commit-ID erzeugen;
die hier beobachteten Tests behalten ihre ursprüngliche Quellbindung.

## Ausgeführte Kontrollen

| Ausführung | Beobachtung | Beleg |
| --- | --- | --- |
| Erster lokaler Teststart | `pytest` fehlt; keine Tests gesammelt | [Umgebungsprotokoll](preflight-missing-pytest.log) |
| Neue Regression vor Installeränderung | 2 fehlgeschlagen, 9 bestanden; beide Fehler entsprechen dem Original | [Erster Red-Lauf](red-initial-tests.log) |
| Finale Testbytes gegen originale `03c`-Quelldateien | 2 fehlgeschlagen, 9 bestanden | [Quellgebundener Red-Lauf](red-final-tests.log) |
| Finale Testbytes gegen korrigierten Installer | 11 bestanden | [Green-Lauf](green.log) |
| `MavenCavaContainerQualificationTest` | 12 bestanden, keine Fehler oder Skips | [Maven-Protokoll](maven-contract.log) |

Die beiden positiven Shell-Kontrollen verwenden die tatsächliche CLI und das
tatsächliche Installationsskript, einmal am Quellpfad und einmal als kopierten
CAVA-Adapter. Ein ausdrücklich gesetztes Maven-Programm protokolliert die
Buildargumente und beendet sich absichtlich mit Code 73. Das belegt, dass der
Guard die Buildgrenze erreicht, ohne einen Build oder Download auszuführen.

Neun negative Quellenmutationen verändern je eine der beiden Moduszuordnungen,
den gemeinsamen Aufruf oder einen bisherigen Pflichtmarker. Sie müssen mit
Code 2 vor Maven stoppen. Unbenutzte Namen beider Modi bleiben zusätzlich in
den negativen Quellen vorhanden; allein diese Tokens dürfen die falsche
Zuordnung nicht ausgleichen.

Die neue Python-Testdatei, das Installationsskript und die tatsächliche CLI
werden aus den gebundenen Git-Blobs in die obligatorische CAVA-Adapterphase
kopiert und gehasht. Die bestehende Java-Testklasse prüft dieses Inventar und
den ausgeführten Testbefehl. Der normale Java-Maven-Testpfad erhält dadurch
keine neue Host-Python-Abhängigkeit.

Die erste Regression wurde vor der Codeänderung ausgeführt. Danach wurden nur
die Lesbarkeit der Maven-Argumentprüfung und die unbenutzten Modustokens der
Gegenkontrollen ergänzt. Der separate finale Red-Lauf verwendet exakt dieselben
Testbytes wie der Green-Lauf. Die ursprünglichen Logs bleiben erhalten.

## Reproduktion

Das Bundle setzt den veröffentlichten Ausgangscommit voraus. Vom Repository aus:

```bash
git fetch origin 03c2041040e6bfdd4e856445abea960578057c92
git fetch /absoluter/pfad/implementation.bundle refs/heads/fix/cava-installer-contract-20261213
git worktree add --detach /tmp/cava-installer-code 5ee1dc5ac4835a23b0704db04a33db101df33c9f
cd /tmp/cava-installer-code
```

Voraussetzung für die Shell-Kontrolle: Bash, Python mit `pytest==8.3.5` und
Java 25 auf `PATH`. Lokal wurden Python 3.12.16, OpenJDK 25.0.5.1+2 und
Maven 3.10.2 verwendet. `pytest` wurde getrennt unter
`/tmp/regelsuche-cava-test-python` installiert. Der tatsächliche Green-Befehl:

```bash
PATH=/home/agent/regelsuche-tools/jdk-25.0.5.1+2/bin:$PATH \
PYTHONPATH=/tmp/regelsuche-cava-test-python \
PYTEST_DISABLE_PLUGIN_AUTOLOAD=1 PYTEST_ADDOPTS= PYTEST_PLUGINS= \
python -m pytest -q -p no:cacheprovider research/srbench/test_installation.py
```

Für die Red-Kontrolle werden ausschließlich der ursprüngliche Installer und
die ursprüngliche CLI mit den finalen neuen Tests kombiniert:

```bash
task_cava_baseline=$(mktemp -d)
git archive 03c2041040e6bfdd4e856445abea960578057c92 \
  research/srbench/algorithms/regelsuche/install.sh \
  regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java \
  | tar -x -C "$task_cava_baseline"
git show 5ee1dc5ac4835a23b0704db04a33db101df33c9f:research/srbench/test_installation.py \
  > "$task_cava_baseline/research/srbench/test_installation.py"
python -m pytest -q -p no:cacheprovider "$task_cava_baseline/research/srbench/test_installation.py"
```

Mit derselben Python-/Java-Umgebung wird Exit 1 mit zwei fehlgeschlagenen und
neun bestandenen Kontrollen erwartet. Lokal wurde diese Dateikombination über
`git show` nach `/tmp/regelsuche-cava-installer-baseline` geschrieben.

Der kleine Java-Vertragslauf wurde aus dem korrigierten Worktree so gestartet:

```bash
MAVEN_OPTS='-Xmx384m -XX:ActiveProcessorCount=2' \
JAVA_TOOL_OPTIONS='-Xmx384m -XX:ActiveProcessorCount=2' \
python /home/agent/regelsuche-tools/run-maven.py -B -ntp \
  -pl maven-build-contract -Dtest=MavenCavaContainerQualificationTest -DforkCount=0 test
```

Der lokale Helfer wählt die oben genannten JDK-/Maven-Versionen und den lokalen
Abhängigkeitscache. Mit entsprechend eingerichteter Umgebung sind dieselben
Maven-Argumente direkt über `mvn` ausführbar. Es wurde kein voller Reactor,
Docker-Qualifikationslauf oder Benchmark neu gestartet. Die drei neuen
Strategie-Codeanker wurden mit dem vorhandenen `StrategyCodeReferences`-Generator
erzeugt und anschließend geprüft. Historische Forschungsbelege und
`NOT_QUALIFIED` bleiben unverändert.
