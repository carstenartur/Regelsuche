# Ergänzung: komplexe Verbraucherergebnisse ausdrücklich ablehnen

Diese Ergänzung behebt den P2-Befund der unabhängigen Prüfung nach dem
[ersten Ausführungsvertrags-Nachweis](../execution-contract-20261213/README.md).
Die dortigen Quellen, Logs, Manifeste und das ursprüngliche Implementierungsbundle
bleiben unverändert. Insbesondere gelten dessen 94 Python-Tests weiterhin nur
für den dort aufgezeichneten Stand, nicht für diese nachträgliche Korrektur.

## Hypothese und reproduzierter Fehler

`audit_native_export` wandelte das Ergebnis eines ausdrücklich benannten
Verbrauchers unmittelbar mit `np.asarray(..., dtype=np.float64)` um. NumPy
verwarf dabei bei komplexen Arrays und NumPy-Skalaren die imaginäre Komponente
mit einer `ComplexWarning`. Die Prüfung meldete anschließend `EVALUATED`, obwohl
das komplexe Ergebnis den reellwertigen Vertrag nicht erfüllte. Das betraf auch
imaginäres NaN oder Unendlich und komplexe Werte in gemischten Objektarrays.

Der neue Verhaltenstest wurde zuerst gegen die unveränderte Adapterquelle aus
`0fcec43ebd5f51fe8953be41a535d9692a7361b3` ausgeführt. Die Testquelle wurde zwischen
diesem Lauf und der Korrektur nicht verändert. [complex-before.log.gz](complex-before.log.gz)
zeichnet **30 fehlgeschlagene Komplexfälle und vier erfolgreiche reelle
Kontrollen** auf. [baseline-regressions.patch.gz](baseline-regressions.patch.gz)
enthält die Tests für die erneute Anwendung auf diesen ursprünglichen Stand.
Log und Patch sind verlustfrei komprimiert; ihre ursprünglichen Bytes samt
Leerzeichen bleiben erhalten. Die entpackten SHA-256-Werte stehen im Manifest.

Die 30 Fälle kombinieren Null, einen endlichen Wert, NaN, positives und negatives
Unendlich als imaginäre Komponente mit sechs Darstellungen: `complex64`- und
`complex128`-Arrays, gemischte Objektarrays mit jeweils einem NumPy-Skalar dieser
Typen, einen `complex128`-Skalar sowie ein nulldimensionales komplexes Array.
Der Objektarray-Fall enthält zuerst einen reellen Wert; die Prüfung muss deshalb
auch einen späteren komplexen Wert erkennen.

## Umsetzung

Codecommit: `4904d73a828503e5407d989158bcee25db606bbc`.

Die Korrektur betrifft ausschließlich
[regressor.py](../../../research/srbench/experiment/methods/regelsuche/regressor.py)
und [test_native_export.py](../../../research/srbench/test_native_export.py).
Vor jeder Float-Umwandlung prüft der Adapter nun den ursprünglichen Arraytyp.
Bei einem Objektarray prüft er zusätzlich seine Elemente auf komplexe Typen.
Jedes solche Ergebnis wird als `EVALUATION_FAILED` mit der Fehlerklasse
`TypeError` zurückgegeben. Es entsteht kein Verbraucher-Vergleich und es wird
keine imaginäre Komponente verworfen. Auch ein komplexer Typ mit imaginärem
Anteil null ist unter diesem ausdrücklich reellwertigen Vertrag nicht zulässig.

Die vier positiven Kontrollen erhalten dagegen skalare reelle Werte, reelle
Arrays, reelle NumPy-Skalare in Objektarrays sowie reelles NaN und Unendlich.
Sie bleiben `EVALUATED`; die vorhandene Vergleichsrechnung bewahrt ihre
nichtendlichen Ergebnisse. Es wurden weder Vorhersagen ersetzt noch
Fehlerzählungen abgeschwächt.

## Neue Ausführungsbelege

| Lauf | Ergebnis | Beleg |
|---|---|---|
| Neue Kontrollen vor der Korrektur | 30 fehlgeschlagen, 4 bestanden; 13 übrige Tests nicht ausgewählt | [complex-before.log.gz](complex-before.log.gz) |
| Identische Kontrollen nach der Korrektur | 34 bestanden; 13 übrige Tests nicht ausgewählt | [complex-after.log](complex-after.log) |
| Vollständige relevante Python-Suite auf dem neuen Codecommit | 128 bestanden, keine Fehler oder übersprungenen Tests, 38,50 Sekunden | [python-suite.log](python-suite.log) |

Die Suite besteht aus `test_regressor.py`, `test_provider_catalog.py`,
`test_native_export.py` und `test_search_deadline.py`. Sie enthält die bisherigen
94 Tests und die 34 neuen Kontrollen. Die 34 fokussierten Erfolge werden nicht
nochmals als unabhängige Tests gezählt. Die Java-Test-Suiten wurden nicht erneut
ausgeführt; die Python-Suite verwendet bei ihren bestehenden SDK-Kontrollen
die vorhandenen Java-Klassen. Kein Java-Quelltext wurde geändert.

Der neue Lauf verwendet Python 3.12.16, NumPy 2.3.5, SymPy 1.14.0,
scikit-learn 1.8.0, pandas 2.2.3 und pytest 9.2.0. Vor und nach der Ausführung
wurden dieselben **20.631 Pfadeinträge** gehasht; sämtliche Hashes blieben
während der Tests unverändert. Die Liste enthält alternative Pfadschreibweisen
einiger Dateien; `unique_resolved_files` gibt im neuen Lauf zusätzlich die Zahl
eindeutiger aufgelöster Dateien an. Die im Log als Dateien bezeichnete Anzahl
ist die Zahl der Pfadeinträge.

[runtime-delta.json](runtime-delta.json) ergänzt das unveränderte ursprüngliche
Runtime-Manifest, dessen SHA-256 im Delta festgehalten ist. Seine Liste lässt
sich bilden, indem `removed_files` aus der alten Liste entfernt und danach
`changed_files_sha256` und `added_files_sha256` eingetragen werden. Die zwei
entfernten Einträge sind alte Bridge-Pfade, keine gelöschten Dateien: Für diesen
Lauf wurden eigene Bridge-Kopien angelegt. Sieben bereits vorhandene Pfade
unterscheiden sich vom ursprünglichen Lauf: die zwei korrigierten Python-Dateien,
zwei Python-Bytecode-Caches, der pytest-Cache sowie README und Manifest des
ursprünglichen Nachweises, die bereits in dessen abschließendem Dokumentationscommit
fertiggestellt wurden. Kein Java-Artefakt hat einen abweichenden Hash.

[manifest.json](manifest.json) bindet die Quellstände, Testausgänge und Dateien
dieser Ergänzung. Das ursprüngliche Manifest wurde nicht nachträglich auf den
neuen Code umgebogen.

## Befehle und Wiederherstellung

Der fokussierte Vorher-/Nachher-Befehl lautete:

```bash
PYTEST_DISABLE_PLUGIN_AUTOLOAD=1 \
PYTHONPATH=/tmp/regelsuche-task3-python-deps:/tmp/regelsuche-task3-python-modules:research/srbench/experiment:research/srbench \
python3 -m pytest -q research/srbench/test_native_export.py \
  -k 'complex_consumer_predictions or real_consumer_predictions'
```

Für die vollständige Suite wurde der korrigierte Adapter zusätzlich unter dem
vorgesehenen Modulnamen `regelsuche_srbench_regressor.py` nach
`/tmp/regelsuche-task3-complex-python-modules` kopiert. Dasselbe Verzeichnis
enthält die unveränderte Bridge `regelsuche_srbench_equations.py`. Die exakte
Umgebung und der Java-Klassenpfad stehen im neuen Runtime-Delta. Der Testbefehl
lautete bei diesem `PYTHONPATH`, `PYTEST_DISABLE_PLUGIN_AUTOLOAD=1` und
`JAVA_TOOL_OPTIONS='-Xmx512m -XX:ActiveProcessorCount=2'`:

```bash
python3 -m pytest -q \
  research/srbench/test_regressor.py \
  research/srbench/test_provider_catalog.py \
  research/srbench/test_native_export.py \
  research/srbench/test_search_deadline.py
```

Das separate [Implementierungsbundle](implementation.bundle) benötigt den
ursprünglichen Codecommit `0fcec43...` und enthält den neuen Codecommit
`4904d73...` samt den dazwischenliegenden Dokumentationscommits. Seine Prüfung
mit `git bundle verify` war erfolgreich. Damit bleibt der getestete Stand auch
dann wiederherstellbar, wenn der Veröffentlichungsconnector neue Commit-IDs
vergibt. Aus einem später veröffentlichten Checkout lassen sich beide lokalen
Quellstände ohne erfundene GitHub-Commitlinks laden:

```bash
task_original_bundle="$PWD/docs/research/execution-contract-20261213/implementation.bundle"
task_correction_bundle="$PWD/docs/research/execution-contract-complex-consumer-20261213/implementation.bundle"
git fetch origin 4faea4f290b0d957e1b8fbeab8b09eb1dde7d996
git bundle verify "$task_original_bundle"
git fetch "$task_original_bundle" HEAD:refs/regelsuche/execution-contract-20261213
git bundle verify "$task_correction_bundle"
git fetch "$task_correction_bundle" HEAD:refs/regelsuche/complex-consumer-20261213
task_checkout=$(mktemp -d)
git worktree add --detach "$task_checkout/source" refs/regelsuche/complex-consumer-20261213
git -C "$task_checkout/source" rev-parse HEAD
```

Erwarteter neuer HEAD: `4904d73a828503e5407d989158bcee25db606bbc`. Die lokalen
Testergebnisse werden nicht als Ausführung auf einem späteren Remote-Commit
umetikettiert.

## Folgerung und Grenzen

Der P2-Fehler ist durch einen reproduzierten Vertragstest und die neue Suite
abgedeckt. Die ursprünglich gemessene SymPy-Abweichung wird dadurch nicht
repariert und die bloße Prüfung eines benannten Verbrauchers ist weiterhin
keine allgemeine Garantie für Autor-Fidelity. Die wissenschaftliche Einordnung
bleibt **NOT_QUALIFIED**. Es wurden keine Wettbewerbsfälle, Messschwellen,
Fehlernenner oder zurückgehaltenen Ziele verändert oder neu ausgewertet.

Eine abschließende unabhängige, lesende Prüfung dieser begrenzten Korrektur
bleibt Aufgabe der Integration. Dieser Nachweis ersetzt sie nicht.
