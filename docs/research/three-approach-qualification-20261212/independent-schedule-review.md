# Unabhängiger numerischer Review der Schedule-Projektion

Dieses Archiv bewahrt zwei bereits ausgeführte Reviewstände: `pava/` vor der
aktiven KKT-Flächenpolitur und `face/` nach deren Ergänzung. Beide verwenden
**dieselben 32 ursprünglichen QP-Fälle** aus `cases.json`, keine 64 unabhängigen
Fälle. Eingaben, Java-Harnesses, Quellsnapshots, Quellhashes, Umgebungsangaben,
Einzelresultate und Wiederholungsprogramme bleiben vollständig erhalten.

Die getrennt zusammengesetzten SciPy-SLSQP-Probleme dienen als numerische
Gegenkontrolle. **Das ist kein exakter Optimalitätsbeweis, kein Intervallzertifikat
und kein allgemeiner Leistungsbenchmark.** Die Produktionsprüfungen der
primären Zulässigkeit und des numerischen Dualitätsabstands bleiben davon
getrennt. SciPy 1.17.0, NumPy 2.3.5 und Java 25.0.5.1+2 wurden verwendet.

| Gespeicherter Stand | Fälle | Größte absolute Zielfunktionsdifferenz zu SLSQP | Größte normierte Punktdifferenz |
| --- | ---: | ---: | ---: |
| PAVA | 32 | 1.892708212380967e-11 | 1.3618278094115797e-6 |
| PAVA mit KKT-Flächenpolitur | 32 | 1.4506174039752295e-11 | 1.3618278094115797e-6 |

17 Fälle besitzen eine aktive Änderungsgrenze. Im zweiten Stand benutzen vier
Fälle (5, 14, 23, 24) tatsächlich den Politurpfad; die übrigen 28 bestehen das
bestehende Prüfgate. `face/reasons-and-sweeps.txt` bewahrt diese Unterscheidung.
Beide gespeicherten Quellsnapshots wurden beim damaligen Review separat
kompiliert; ihre Ausgabe stimmte jeweils exakt mit dem zugehörigen ursprünglichen
Modullauf überein. Das Verpacken führt keine neuen Tests aus.

## Bindung und Wiederholung

Die Quellstände lagen als Änderungen auf Commit
`8563291e8dd637e53075b07518191fb7dd8c8fe9` vor. Die gespeicherten Quellsnapshots
und ihre SHA-256-Werte binden deshalb die tatsächlich untersuchten Varianten;
der Basiscommit allein beschreibt sie nicht. Es handelt sich nicht um eine
pauschale Qualifikation jedes späteren Integrationsstands.

`members.sha256` bindet alle Archivmitglieder außer sich selbst. Die jeweiligen
`source-sha256.txt` binden die Quellsnapshots. `pava/executed-class-sha256.txt`
bewahrt zusätzlich die Hashes der zuerst ausgeführten Projektionsklassen.
Vorhandene `artifact-sha256.txt` bleiben unverändert als historische Manifeste.

Nach Entpacken, mit Java 25 und kompilierten Regelsuche-Modulabhängigkeiten:

```bash
python3 pava/reproduce.py --repo /path/to/Regelsuche --java-home /path/to/jdk25
python3 face/reproduce.py --repo /path/to/Regelsuche --java-home /path/to/jdk25
```

Die Programme kompilieren die archivierten Varianten in lokale `classes`-
Verzeichnisse und rekonstruieren die numerischen Vergleiche. Sie ändern keinen
Produktionsquelltext. `face/ScheduleFaceReview.java` ist der zusätzliche Harness,
der Rückgabegrund und Sweep-Zahl aufzeichnet. Die Java-Quellen sind historische
Archivmitglieder und sollen nicht als aktive `.java`-Dateien in den aktuellen
Quellbaum kopiert werden.

Das ZIP hat sortierte Mitgliedsnamen, einheitliche Zeitstempel (12. Dezember
2026, 00:00:00), feste Dateirechte und keine temporären Klassen oder Caches.
