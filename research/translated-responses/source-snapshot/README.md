# Historische Formelquellen und CI-Nachprüfung

Das Archiv [formula-runtime-c3867cc.tar.xz](formula-runtime-c3867cc.tar.xz)
bewahrt den gemessenen mathematischen Stand aus dem **lokalen** Commit
`c3867cc63e0114dc643b933ce56a92e79f26b8c5`. Spätere GitData-Publikationscommits
müssen diese Commit-ID nicht enthalten. Die unveränderten Git-Bytes rekonstruieren
auf der öffentlichen Basis `36ead748d6874662d1d519a31b1dc8da6eef7586` den vollständigen
Tree `baa1cc3e04b405d9ab61f8916ade2ba6dd2ae3a6`.

[index.json](index.json) bindet Archiv, internes Quellenmanifest und
[Wiederherstellungsprüfung](verification-results.json) über SHA-256. Enthalten
sind alle 20 geänderten Pfade gegenüber der Basis sowie alle Dateien aus dem
unveränderten [13-Dateien-Manifest](../evidence/implementation-manifest.json) und
dem [103-Dateien-Manifest des SRBench-Laufs](../../../../research/srbench/formula-transfer/source-manifest.json).
Gemeinsam sind es 111 qualifizierte Quellen; einschließlich der übrigen
historischen Änderungen enthält die Überlagerung 118 Dateien. Jede besitzt
Pfad, Modus, Bytezahl, SHA-256, Git-Blob-ID und ursprünglichen Basishash.

Das Archiv wurde **nach** den Messungen zur Veröffentlichung und Wiederherstellung
erstellt. Es ist kein neuer Vorab-Freeze. Eine unabhängige Entpackung und Anwendung
auf eine saubere Basiskopie bestätigte alle qualifizierten Hashes und den
vollständigen Git-Tree, ohne Build oder neue Anpassung. Der damalige native
Prüfer aus dem lokalen Commit `0683714` liegt zusätzlich unter
`historical-tools/`; er gehört nicht zum früheren c386-Laufzeitbaum.

## Wiederherstellung

Das Archiv außerhalb eines separaten sauberen Checkouts entpacken. Dann:

```bash
git -C /ABS/separater-checkout checkout --detach 36ead748d6874662d1d519a31b1dc8da6eef7586
python /ABS/formula-runtime-c3867cc/restore.py --verify-payload
python /ABS/formula-runtime-c3867cc/restore.py /ABS/separater-checkout
git -C /ABS/separater-checkout add --all
git -C /ABS/separater-checkout write-tree
```

Der letzte Befehl muss `baa1cc3e04b405d9ab61f8916ade2ba6dd2ae3a6` ausgeben.
Der Prüfer kontrolliert alle Nutzdaten und ursprünglichen Ziele vor dem Schreiben.
`REPRODUCE.md` im Archiv beschreibt den optionalen Java-25-Build. Für den
SRBench-Transfer bleiben die später veröffentlichten Adapter- und Runnerdateien
getrennt vom wiederhergestellten mathematischen Laufzeitbaum; ihre ursprünglichen
Hashes stehen im Versuchsmanifest.

## Semantikerhaltende CI-Korrektur

Die gemeinsame Options-Vertragsprüfung musste die beiden neuen Optionen in
beiden Aufbauketten einschalten. Die Erwartung `EnumSet.allOf` bleibt bestehen;
der breite Standard enthält weiterhin keine der neuen Optionen.

Der Nachlauf der Koeffizientenauswahl wurde aus `discoverInternal` in eine
eigene Methode ausgelagert. Der native Prüfer trennt nun Quellenbindung,
Rekonstruktion, Vorhersage und Dateiausgabe. Rechenoperationen, Reihenfolge,
Schwellen und der Zeitpunkt des Zugriffs auf externe Daten bleiben erhalten.
Diese Extraktion ändert die heutigen Quelldateihashes; die historischen
Manifeste bleiben unverändert und werden durch das Archiv erfüllt.

Die abschließende Prüfung besteht 31 gezielte Maven-Tests einschließlich aller
sechs SDK-Vertragsfälle. Der unveränderte Extractor 0.1.10 und der originale
Hotspot-Gate bestehen ohne Ausnahme oder geänderte Policy. Die kognitive und
zyklomatische Komplexität von `discoverInternal` sinkt von 30/28 auf 24/24,
die von `SymbolicCoefficientNativeReplay.main` von 45/24 auf 3/4.
Alle 482 nativen Vorhersagedateien und beide TSV-Journale sind nach erneuter
Ausführung des umgebauten Prüfers **bytegleich** mit den eingefrorenen Ausgaben.
Hierfür wurde keine Suche oder Anpassung ausgeführt. Die Prüfsummen und
Nachweise stehen in [ci-verification.json](ci-verification.json) und
[native-replay-verification.json.gz](native-replay-verification.json.gz).
