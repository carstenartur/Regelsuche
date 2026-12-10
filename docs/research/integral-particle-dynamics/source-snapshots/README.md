# Historische Physikquellen unabhängig von späteren Commit-IDs

Stand: 10. Dezember 2026. Diese drei Archive bewahren die originalen Quellen des synthetischen Erstversuchs und beider öffentlicher Adapterläufe. Jede Repository-Datei stammt unverändert aus `git show`, nicht aus dem inzwischen weiterentwickelten Arbeitsbaum. GitData kann bei der Veröffentlichung andere Commit-IDs erzeugen; die öffentliche Basis plus das jeweilige Overlay stellt trotzdem den vollständigen damaligen Repository-Tree wieder her.

**Gemeinsame Basis:** `36ead748d6874662d1d519a31b1dc8da6eef7586`.

| Archiv | Lokaler historischer Freeze | Dateien | Größe | Vollständig rekonstruierter Git-Tree |
|---|---|---:|---:|---|
| `public-v1-6a0f0cb.tar.xz` | `6a0f0cb09313821fc97f0e3847a47720a0113380` | 33 | 154.796 Bytes | `c3f147eb17a0d3f437bdb22f5d7e2682b61cc43e` |
| `synthetic-88db5e2.tar.xz` | `88db5e2ba511561a3ab12380141cb0cca60184b7` | 12 | 124.572 Bytes | `e0024e9d6c9463e7e713ce49e4bda7a78bf5891f` |
| `public-v2-ef084a3.tar.xz` | `ef084a37960894993bfa9212fd741d14124054c2` | 83 | 421.696 Bytes | `9d6b34f6727d94748318fa5a67141b6848157a98` |

## Vollständiger Inhalt der drei Stände

Das V1-Archiv enthält alle **20** im ursprünglichen V1-Manifest gebundenen Learnerdateien. Dazu gehören auch Dateien, die gegenüber der Basis unverändert sind. Zusätzlich sind sämtliche geänderten oder neuen Dateien des damaligen Commits enthalten, insbesondere Kernimplementierung, SDK-Fassade, Java-Transport, Studien- und Testquellen. Die 33 Dateien bilden die Vereinigung dieser Mengen.

Der synthetische Freeze ist separat gesichert, weil die Kernimplementierung und die SDK-Fassade vor dem öffentlichen V1-Lauf noch um Unterbrechung und aktive Auswahl ergänzt wurden. Das zweite Archiv enthält den vollständigen damaligen Diff zur selben Basis. Vorbestehende Kompilierabhängigkeiten und POMs kommen unverändert aus der Basis. Die spätere Normierungskorrektur und Weak-Position-Erweiterungen werden in keinen älteren Snapshot rückwirkend eingefügt.

Das V2-Archiv enthält alle **22** im V2-Manifest gebundenen Learnerquellen sowie ausdrücklich `ParticleDynamics.java`, `WeakPositionBalance.java`, `CenteredLeastSquares.java` und `RegelsucheDiscovery.java`. Zusammen mit dem vollständigen Diff zur gemeinsamen Basis ergeben sich 83 Dateien. Dieser Diff schließt die damals bereits vorhandene V1-Evidenz ein; dadurch lässt sich der gesamte damalige Repository-Tree nachweisen.

**Die Snapshots sind nachträgliche Publikations- und Wiederherstellungsnachweise für bereits aufgezeichnete Code-Freezes.** Insbesondere der V2-Snapshot wurde nach Abschluss seiner 18 Messzeilen erstellt. Er begründet keinen nachträglichen Vorab-Freeze, kein neues Präregistrierungsdatum und keinen zusätzlichen Wettbewerbslauf.

## Inhalt und Bindung

Jedes Archiv enthält:

- `manifest.json`: Basis-Commit, lokale Freeze-ID, vollständiger Git-Tree sowie Pfad, Modus, Bytezahl, SHA-256, Git-Blob-SHA-1 und Basis-Hash jeder Repository-Datei.
- `files/`: die exakt eingefrorenen Repository-Dateien mit ihren ursprünglichen relativen Pfaden.
- `restore.py`: geprüfte Wiederherstellung auf einem sauberen Basischeckout; vorhandene abweichende Dateien werden zurückgewiesen.
- `REPRODUCE.md`: minimale Wiederherstellung, Kompilierung und ausdrücklich optionale neue Studien-/Simulatorläufe.

Die öffentlichen Snapshots enthalten zusätzlich das unveränderte ursprüngliche Qualifikationsmanifest als Metadatei. Dessen SHA-256 und Herkunft sind im Snapshotmanifest gebunden; es wird nicht in den historischen Quellbaum installiert. V1 stammt aus dem lokalen Evidenzcommit `b7f0152`; das V2-Manifest wurde unverändert aus dem abgeschlossenen Lauf übernommen und bindet dort den bereits vorher aufgezeichneten Learnerstand `ef084a3`.

[index.json](index.json) bindet alle drei Archive und die enthaltenen Snapshotmanifeste an SHA-256 und Dateigrößen. Es bindet außerdem [verification-results.json](verification-results.json). Die Entwicklungskommit-IDs sind als lokal gekennzeichnet. Die Wiederherstellung benötigt diese Commitobjekte nicht; sie benötigt die gemeinsame öffentliche Basis und die Archivbytes.

## Geprüfte Wiederherstellung ohne Fits

Alle drei Archive wurden neu entpackt und jeweils auf einen separaten sauberen sparsamen Checkout der Basis angewandt. `restore.py` wurde tatsächlich ausgeführt. Alle 33, zwölf beziehungsweise 83 wiederhergestellten Dateien entsprechen ihren SHA-256-Werten; alle **20 V1- und 22 V2-Learnerhashes** stimmen mit den ursprünglichen Qualifikationsmanifesten überein. Die vier ausdrücklich geforderten V2-Javaquellen wurden zusätzlich einzeln geprüft.

Anschließend wurden die wiederhergestellten Dateien ausschließlich in diesen separaten Checkouts gestagt und ihre vollständigen Git-Trees neu berechnet. Alle drei entsprechen **exakt** den oben genannten historischen Trees. Das prüft auch die Vollständigkeit des Diffs und die Dateimodi; es wurden nicht nur einzelne Java-Dateien verglichen. Die abschließend verpackten Archive wurden erneut gegen dieselben wiederhergestellten Quellbytes und Trees gebunden.

**Kein Build, Testfit oder Benchmarklauf wurde zur Erstellung oder Prüfung ausgeführt.** Der aktive Physik-Worktree und seine laufenden Runtime-Dateien wurden nicht verändert.

## Minimale Reproduktion

In einer Repositorykopie, die den Basis-Commit enthält, einen neuen Checkout anlegen. Das gewählte Archiv außerhalb dieses Checkouts entpacken und danach das mitgelieferte Skript aufrufen:

```bash
git worktree add --detach /ABS/physics-historical 36ead748d6874662d1d519a31b1dc8da6eef7586
tar -xJf /ABS/public-v1-6a0f0cb.tar.xz -C /ABS/extracted
python /ABS/extracted/public-v1-6a0f0cb/restore.py --verify-payload
python /ABS/extracted/public-v1-6a0f0cb/restore.py /ABS/physics-historical
```

Für die anderen Stände entsprechend `synthetic-88db5e2` oder `public-v2-ef084a3` verwenden. Die jeweiligen `REPRODUCE.md` beschreiben anschließend Java-25-/Maven-Kompilierung, die Jackson-Bridge und die unveränderten Aufrufe für die eingefrorenen Studien. Diese optionalen Aufrufe erzeugen neue Messungen und benötigen neue Ergebnisverzeichnisse. Eine neue Buildumgebung muss ihre Runtime erneut binden; der Quellenbeweis allein behauptet weder identische Laufzeiten noch identische Klassenbytes unter einem anderen Toolchainstand.

## Dateien für die finale Evidenzverpackung

Die folgenden sechs Dateien genügen für die Veröffentlichung. Entpackte Snapshotverzeichnisse und das lokale Verzeichnis `verification/` müssen nicht zusätzlich kopiert werden:

- `public-v1-6a0f0cb.tar.xz`
- `synthetic-88db5e2.tar.xz`
- `public-v2-ef084a3.tar.xz`
- `index.json`
- `verification-results.json`
- `README.md`

Die drei Archivgrößen zusammen betragen 701.064 Bytes. Erzeugungs- und Prüfhilfen bleiben für die lokale Nachvollziehbarkeit daneben verfügbar; die Archive selbst enthalten sämtliche Originaldateien, Manifeste und das eigenständig ausführbare Restore-Skript.
