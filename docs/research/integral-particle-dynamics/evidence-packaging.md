# Verlustfreie Evidenzarchive und historische Quellstände

Stand: 10. Dezember 2026. Diese Verpackung erfolgt **nach** den Messungen. Sie verändert weder Vorabprotokoll, Manifest, Ergebniszeilen noch die Bytes eines historischen Gesetzes oder Messbandes. Sie ist kein zusätzlicher Vorab-Freeze.

## Lesbare Berichte und kompakte Trialdateien

Protokolle, Scoretabellen, Zusammenfassungen und ursprüngliche Manifeste bleiben direkt lesbar. Die vielen einzelnen Gesetze, Erklärungen, Fitbeschreibungen und Messbänder liegen vollständig in zwei Archiven:

| Archiv | Ursprüngliche Trialdateien | Archivgröße | Erfolgreich rekonstruierter Nenner |
| --- | ---: | ---: | ---: |
| [public-v1/trial-artifacts.tar.xz](public-v1/trial-artifacts.tar.xz) | 36 | 248.924 Bytes | 12/12 Zeilen |
| [public-v2/trial-artifacts.tar.xz](public-v2/trial-artifacts.tar.xz) | 60 | 233.252 Bytes | 18/18 Zeilen |

Die zugehörigen [V1-](public-v1/artifact-index.json) und [V2-Inventare](public-v2/artifact-index.json) verzeichnen für jede ursprüngliche Datei Name, Bytezahl, Modus und SHA-256 sowie den Hash des gesamten Archivs. Die ursprünglichen Dateiinhalte und Modi bleiben erhalten. Nur die Container-Zeitstempel wurden für deterministische Verpackung auf null gesetzt; sie dienen nicht als Evidenzzeitstempel.

Beide Archive wurden jeweils in ein neues leeres Verzeichnis entpackt. Jede einzelne Datei wurde gegen ihren ursprünglichen SHA-256 geprüft; anschließend wurde der vollständige jeweilige Auditor ausgeführt. Die resultierenden Zusammenfassungen sind exakt gleich den gespeicherten Zusammenfassungen. Erst danach wurden die losen Trialdateien durch das Archiv ersetzt. Es gab in diesen beiden Läufen keine fehlgeschlagenen oder nichtendlichen Zeilen; die Auditoren und Tests erhalten deren Status dennoch im vollständigen Nenner.

Eine anschließende [unabhängige Wiederherstellungsprüfung](independent-archive-audit.json) bestätigt sämtliche **96 ursprünglichen Dateien** einschließlich Modi und SHA-256 sowie die exakt gleichen Zusammenfassungen mit **12 beziehungsweise 18 vollständigen Zeilen**. Während dieses Audits war Prozessstart ausdrücklich blockiert; es wurden keine Fits, Simulatorläufe oder Java-Prozesse ausgeführt.

### Reine Datenprüfung ohne neue Simulatorläufe

V1 lässt sich mit den unveränderten Metadaten in einem separaten Verzeichnis prüfen:

```bash
mkdir -p /tmp/physics-v1-replay
cp docs/research/integral-particle-dynamics/public-v1/manifest.json \
   docs/research/integral-particle-dynamics/public-v1/manifest.sha256 \
   docs/research/integral-particle-dynamics/public-v1/scores.tsv \
   /tmp/physics-v1-replay/
tar -xJf docs/research/integral-particle-dynamics/public-v1/trial-artifacts.tar.xz \
  -C /tmp/physics-v1-replay
python scripts/discover_physics/evidence.py /tmp/physics-v1-replay
```

Für V2 dieselben drei Metadatendateien aus `public-v2` in ein neues Verzeichnis kopieren, das dortige Archiv entpacken und den Dreiarm-Auditor aufrufen:

```bash
PYTHONPATH=scripts/discover_physics python -c \
  'import json; from particle_balance_study import audit; print(json.dumps(audit("/tmp/physics-v2-replay"), indent=2))'
```

Die Ausgabe muss den gespeicherten `summary.json` entsprechen. Für diese Datenprüfung werden keine neuen Fits, keine Java-Prozesse und keine Originalsimulatorläufe gestartet.

## Exakte historische Quellen trotz späterer Veröffentlichung

Unveröffentlichte lokale Commit-IDs allein sind kein dauerhaft verfügbarer Abrufweg. Drei [Quelloverlays](source-snapshots/README.md) erhalten deshalb die exakten damaligen Repository-Dateien auf der gemeinsamen öffentlichen Basis `36ead748d6874662d1d519a31b1dc8da6eef7586`:

| Historischer Stand | Archiv | Vollständig rekonstruierter Git-Tree |
| --- | --- | --- |
| Synthetischer Erstversuch `88db5e2` | [synthetic-88db5e2.tar.xz](source-snapshots/synthetic-88db5e2.tar.xz) | `e0024e9d6c9463e7e713ce49e4bda7a78bf5891f` |
| Öffentlicher V1-Freeze `6a0f0cb` | [public-v1-6a0f0cb.tar.xz](source-snapshots/public-v1-6a0f0cb.tar.xz) | `c3f147eb17a0d3f437bdb22f5d7e2682b61cc43e` |
| Öffentlicher V2-Freeze `ef084a3` | [public-v2-ef084a3.tar.xz](source-snapshots/public-v2-ef084a3.tar.xz) | `9d6b34f6727d94748318fa5a67141b6848157a98` |

Der [Index](source-snapshots/index.json) bindet Archivgrößen und SHA-256. Die [unabhängigen Wiederherstellungsprüfungen](source-snapshots/verification-results.json) vergleichen nicht nur ausgewählte Dateien: Nach tatsächlicher Anwendung der Restore-Skripte auf getrennte saubere Basischeckouts entsprechen die **gesamten Git-Trees** exakt den oben angegebenen Ständen. Alle 20 V1- beziehungsweise 22 V2-Learnerhashes stimmen mit ihren originalen Laufmanifesten überein. Das V2-Overlay enthält außerdem ausdrücklich `ParticleDynamics`, `WeakPositionBalance`, `CenteredLeastSquares` und `RegelsucheDiscovery`.

Der getrennte [Java-Quellnachweis zu V2](public-v2/java-source-recovery.json) wurde nach dem Lauf aus unveränderten `git show ef084a3:...`-Bytes erstellt und gegen die Archivbytes geprüft. Er benennt seinen nachgelagerten Veröffentlichungszweck ausdrücklich. Das ursprüngliche V2-Manifest bleibt unverändert. Künftige Snapshot-Aufrufe erfassen die vier Java-Quellhashes bereits direkt neben den Runtime-Hashes; diese Verbesserung wird keinem alten Freeze rückwirkend zugeschrieben.

Die Overlays enthalten Originalbytes, Dateimodi, SHA-256, Git-Blobhashes, Basisbezüge und ein geprüftes Restore-Skript. Ihre Wiederherstellung benötigt die öffentliche Basis und die Archivbytes, **nicht** das jeweilige lokale Commitobjekt. Eine neue Kompilierung oder Simulatorreproduktion muss ihre eigene Umgebung und Runtime binden; der Quellbeweis behauptet keine identischen Laufzeiten unter anderen Toolchains.

Alle drei Quellarchive zusammen benötigen 701.064 Bytes; einschließlich beider Trialarchive sind es 1.183.240 Bytes. Die vollständige Evidenz bleibt damit erhalten, ohne dutzende generierte Trialdateien einzeln im Veröffentlichungsdiff zu verteilen.

Die danach zur Einhaltung des bestehenden Komplexitätsgates zerlegte Implementierung wurde gegen die unveränderte historische Runtime geprüft: [30/30 gespeicherte Fits stimmen exakt überein](refactor-validation.md). Die Quelloverlays bewahren weiterhin den ursprünglichen, vor dieser Zerlegung gemessenen Stand.
