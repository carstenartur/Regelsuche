# Zweite Reviewkorrektur: skalare Elemente im Verbraucher-Objektarray

Diese Ergänzung folgt auf die [erste Komplexkorrektur](../execution-contract-complex-consumer-20261213/README.md).
Deren 128-Test-Beleg und der [ursprüngliche 94-Test-Beleg](../execution-contract-20261213/README.md)
bleiben an ihre damaligen Quellen gebunden. Keine frühere Datei wird überschrieben.

## Reproduktion und Vertrag

Die erneute unabhängige Prüfung fand einen Bypass: Ein Objektarray kann als
Element ein nulldimensionales Objektarray mit `np.complex128(1+nanj)` enthalten.
Der bisherige Test erkannte nur den äußeren Typ. Die folgende Float-Konvertierung
verwarf weiterhin den imaginären Anteil und meldete eine erfolgreiche Prüfung.

Die neuen Tests wurden zuerst auf unverändertem Codecommit
`4904d73a828503e5407d989158bcee25db606bbc` ausgeführt. [before.log.gz](before.log.gz)
hält **18 fehlgeschlagene und neun erfolgreiche Kontrollen** fest. Darunter sind
zehn verschachtelte Komplexfälle mit imaginärer Null, endlichem Wert, NaN und
beiden Unendlichkeiten in nulldimensionalen und ein-elementigen Objektarrays.
Weitere Fälle betreffen unzulässige Objekte und die unterdrückte Warnung eines
verlustbehafteten Verbrauchers. Einige Container scheiterten schon vorher mit
einem anderen Fehlertyp; nicht alle 18 Fehler waren erfolgreiche Auswertungen.
Die drei neuen Zykluskontrollen wurden vor der Korrektur bewusst nicht ausgeführt,
um keine rekursive NumPy-Konvertierung zyklischer Eingaben auszulösen.

Codecommit der Korrektur: `84e162baccd37dddbc4d1ac40b61f5a7885a7264`.
Objektarray-Elemente müssen nun `numbers.Real`, `decimal.Decimal` oder
`numpy.bool_` sein. Das umfasst gewöhnliche Python-/NumPy-Reelle, Brüche,
Dezimalwerte und Booleans. Verschachtelte Arrays, Listen, andere Container und
sonstige konvertierbare Objekte werden vor jeder Float-Konvertierung mit
`EVALUATION_FAILED`/`TypeError` abgelehnt. Die Prüfung traversiert diese Objekte
nicht rekursiv. Ein lokaler Warnungskontext behandelt außerdem jede
`ComplexWarning` des Verbrauchers oder der Konvertierung als
`EVALUATION_FAILED`/`ComplexWarning`, auch wenn der Aufrufer diese Warnung ignoriert.
Es entsteht in beiden Fällen kein Vergleich und kein Ersatzvektor.

## Neue Ausführung und Quellenbindung

Die relevante Python-Suite wurde nach der Korrektur **einmal** ausgeführt:
**158 Tests bestanden in 39,63 Sekunden**, ohne Fehler oder Auslassung.
[python-suite.log](python-suite.log) bindet diesen Lauf an den neuen Codecommit.
Die zusätzlichen 30 Kontrollen umfassen drei selbst- beziehungsweise gegenseitig
zyklische Objekte, einen nichtnumerischen `__float__`-Träger, dessen Konvertierung
nicht aufgerufen werden darf, sowie gewöhnliche reelle Objekt-/Skalarwerte.
Reelles NaN und Unendlich behalten ihre nichtendlichen Vergleichsergebnisse.

```bash
python3 -m pytest -q \
  research/srbench/test_regressor.py research/srbench/test_provider_catalog.py \
  research/srbench/test_native_export.py research/srbench/test_search_deadline.py
```

Die exakte Umgebung steht in [runtime-delta.json](runtime-delta.json): eigene
Bridge-Kopien unter `/tmp/regelsuche-task3-object-python-modules`, deaktivierte
automatische pytest-Plugins und `JAVA_TOOL_OPTIONS='-Xmx512m -XX:ActiveProcessorCount=2'`.
Alle **20.626 erfassten Pfadeinträge** beziehungsweise **15.432 eindeutigen Dateien**
behielten während der Ausführung ihren Hash. Nicht ausführungsrelevante
pytest-Caches sind aus diesem neuen Snapshot ausgenommen; frühere Bridge-Dateien
wurden nicht gelöscht. Das Delta ergänzt das hashgebundene ursprüngliche
Runtime-Manifest. Java-Artefakte blieben identisch; keine Java-Test-Suite und
kein Maven-Build wurden wiederholt.

[manifest.json](manifest.json) bindet beide Python-Quelldateien, die unveränderte
Vorher-/Nachher-Testquelle und die Artefakte. Der komprimierte
[Regressionspatch](baseline-regressions.patch.gz) und das Vorher-Log bewahren ihre
ursprünglichen Bytes. Der Vorher-Befehl mit Auswahl der neuen nichtzyklischen
Kontrollen steht vollständig im Log.

Das separate [Implementierungsbundle](implementation.bundle) benötigt den
vorigen Codecommit `4904d73...` und enthält den exakt getesteten neuen Commit.
Nach den ersten beiden Bundles lässt sich der neue Stand wie folgt herstellen:

```bash
git fetch origin 4faea4f290b0d957e1b8fbeab8b09eb1dde7d996
git fetch "$PWD/docs/research/execution-contract-20261213/implementation.bundle" HEAD:refs/regelsuche/execution-contract-20261213
git fetch "$PWD/docs/research/execution-contract-complex-consumer-20261213/implementation.bundle" HEAD:refs/regelsuche/complex-consumer-20261213
task_bundle="$PWD/docs/research/execution-contract-object-consumer-20261213/implementation.bundle"
git bundle verify "$task_bundle"
git fetch "$task_bundle" HEAD:refs/regelsuche/object-consumer-20261213
task_checkout=$(mktemp -d)
git worktree add --detach "$task_checkout/source" refs/regelsuche/object-consumer-20261213
git -C "$task_checkout/source" rev-parse HEAD
```

Erwarteter HEAD: `84e162baccd37dddbc4d1ac40b61f5a7885a7264`. Spätere
Veröffentlichungscommits werden nicht als dieser lokale Teststand ausgegeben.

## Strategieindex und Grenzen

Der zuvor separat vorbereitete Ausführungsvertrags-Eintrag ist auf Anweisung
der Integration jetzt auf diesem Branch im Strategien-Index enthalten, samt
beiden Reviewergänzungen. Der offizielle Referenzgenerator lief mit `--write`
und `--check` erfolgreich über **765 Markierungen**; [strategy-gate.log](strategy-gate.log)
enthält die Befehle. Dies ist ein Dokumentationsgate, kein erneuter Java-Produkttest.
Historische Messwerte und der Silverbox-Status wurden dabei nicht geändert.

Die letzte unabhängige, lesende Nachprüfung bleibt ein Integrationsschritt.
Arbiträre Verbrauchercallbacks werden weiterhin nicht isoliert oder allgemein
zertifiziert. Die bekannte äußere SymPy-Vereinfachung wird nicht repariert;
Mathematik, Standards, Benchmarkfälle und **NOT_QUALIFIED** bleiben unverändert.
