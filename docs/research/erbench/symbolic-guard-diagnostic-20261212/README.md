# Getrennte Diagnose des Symbolik-Guards — 12. Dezember 2026

**Alle 1.181 ursprünglichen Ausdrucksjobs sind einmalig bilanziert; alle 1.536 Arm-/Ziehungszuordnungen sind erhalten.** Der getrennte Lauf hat die ursprünglichen Formeln, Daten, Scorer und Grenzen übernommen. Es gab keine neuen Fits, keine Auswahl nach Ergebnissen und keine Wiederholung fehlgeschlagener Jobs.

Der ursprüngliche Versuch bleibt **NOT_QUALIFIED**. Dieser Lauf ist **DIAGNOSTIC_ONLY** und erteilt keine Einreichungsfreigabe. Er untersucht die Auswirkungen des bereits isoliert reproduzierten und regressionsgeprüften SIGTERM/Fork-Guards auf unbekannte symbolische Urteile.

## Alt und neu: dieselben Zuordnungen

| Arm | Urteil | Original | Diagnose |
|---|---|---:|---:|
| submitted-joint (768 Zuordnungen) | Begrenzte Autoren-Recovery | 55 | 55 |
| submitted-joint (768 Zuordnungen) | Recovery UNKNOWN | 259 | 1 |
| submitted-joint (768 Zuordnungen) | Strikte Identität | 45 | 45 |
| submitted-joint (768 Zuordnungen) | Identität UNKNOWN | 290 | 78 |
| translated (768 Zuordnungen) | Begrenzte Autoren-Recovery | 172 | 172 |
| translated (768 Zuordnungen) | Recovery UNKNOWN | 217 | 1 |
| translated (768 Zuordnungen) | Strikte Identität | 158 | 158 |
| translated (768 Zuordnungen) | Identität UNKNOWN | 238 | 61 |

Die Recovery ist die unveränderte, zeitlich begrenzte Autorenmetrik. Identität ist der getrennte strikte Symbolvergleich. Ein offenes Urteil bleibt UNKNOWN; zusätzlich geklärte Urteile ändern keine native Vorhersage des Originalversuchs.

## Statusübergänge der 1.181 eindeutigen Jobs

| Original → Diagnose | Jobs |
|---|---:|
| ok -> ok | 842 |
| partial -> partial | 37 |
| worker_exit -> ok | 249 |
| worker_exit -> partial | 52 |
| worker_exit -> worker_exit | 1 |

Verbleibende unbekannte Recovery-/Identitätsurteile nach gemeldetem Status:

| Status | Jobs mit mindestens einem offenen Urteil |
|---|---:|
| partial | 89 |
| worker_exit | 1 |

Die Belege mit mindestens einem offenen symbolischen Urteil nennen in **62 Jobs** `TimeoutError` und in **31 Jobs** `MemoryError`. Diese Meldungszählungen können überlappen; sie beziehen sich auf die dokumentierten Exceptions, nicht auf eine aus dem Status erratene Ursache. Ein erhaltenes unabhängiges Exportzertifikat bleibt auch bei einem späteren Abbruch des Symbolikprozesses nutzbar.

Die unveränderten Einzelgründe stehen vollständig in `job-postcheck.tsv.gz` und aggregiert in `postcheck.json`. Begrenzte Zeitbudgets beweisen weder Identität noch Nichtidentität.

## Numerische Export- und Native-Kontrolle

| Arm | Native Treffer unverändert | Diagnose-Exporttreffer | Abweichende Trefferentscheidungen | Fälle mit abweichender Endlichkeitsmaske |
|---|---:|---:|---:|---:|
| submitted-joint | 161 | 162 | 1 | 7 |
| translated | 304 | 306 | 2 | 8 |

Zwischen altem und neuem Export unterscheiden sich bei **0 Jobs** die gespeicherten Vektorbytes. Bei **0 Jobs** fehlt mindestens eine Vergleichskomponente; diese Vergleiche bleiben offen. Beide Listen sind vollständig archiviert.

Der unabhängige Abschlussprüfer berechnet sämtliche **1181 verfügbaren Exportvektoren** und **1536 verfügbaren nativen Vektoren** anhand derselben Zielwerte und Toleranzen nach. Alle überprüfbaren Scorer-/Exportentscheidungen stimmen überein. Die vollständige Zuordnung einschließlich Endlichkeitsmasken, Bytegleichheit und maximaler endlicher Differenz steht in `native-export-comparison.tsv.gz`. Eine gleiche Trefferentscheidung belegt keine Bytegleichheit oder allgemeine Gleichheit der Definitionsbereiche.

## Vorabbindung und Integrität

Vor dem ersten Job wurde `plan.json` getrennt gesichert. Die neue Ausführung behält zwei Worker, CPUs 0/1, 768 MiB Speichergrenze pro äußerem Worker, 30 Sekunden äußere Wandzeit, 10 Sekunden Autoren-Recovery und 4 Sekunden Identitätsprüfung bei. Python, Paketimplementierungen, Hash-Seed und Quelldateien sind an denselben Laufzeitbestand gebunden.

Der separat reviewte Abschlussprüfer hat beide vollständigen Inventare, sämtliche Start-/Abschlussbelege, alle Eingabe-/Quell-/Anfragebindungen sowie die beiden Ergebnistabellen und sämtliche Summary-Felder gegen die Einzelbelege geprüft. Die ursprünglichen Ergebnisse sind unverändert.

| Beleg | SHA-256 |
|---|---|
| Plan vor erstem Job | `785dd9fd1413029c83f61f042d11721c87d78375d0f4d08e98353f27fbcba640` |
| Diagnoseabschluss | `85069fa1beeba36c5b3b1607649e088e7c390b4ac66a1af8a0b770d9a99b402d` |
| Abschlussprüfung | `0f583aa1f20151391cca943ccc8adff4078a5df65d7e887d065b2882fd0481a8` |
| Geprüfter Abschlussprüfer | `004fa5c9c10458c90f4e43c19ea3860cef63e996c326a4065aee4370198baf6b` |
| Ursprünglicher Abschluss | `2d46568c413912ef90bf11cbf1c49f4fd4c95cb05f0f34529b1ef10ed15ddd7a` |

Die gebundenen Treiber und `DIAGNOSTIC_PLAN.md` wurden während des gesamten Laufs nicht geändert. Git-Metadaten gehören nicht zu dieser Laufzeitbindung. `bindings.json` enthält alle Quellhashes.

## Roharchiv und Reproduktion

Das vollständige neue Roharchiv heißt **Regelsuche-Symbolikdiagnose-2026-12-12.zip**. Seine Größe und sein SHA-256 stehen im separaten öffentlichen `archive.json`. Das große ZIP gehört nicht ins Repository. Es enthält den vollständigen neuen Lauf, die separate Vorab-Plan-Kopie, Quellkopien, Regressionsevidenz, alle Abschlussprüfungen und ein Datei-Inventar.

Die unveränderte Originalabhängigkeit bleibt getrennt: **Regelsuche-Bestaetigung-2026-12-12.zip**, 158,680,371 Bytes, SHA-256 `7143db7db4a00ef41c60eb288bb3a50b3850d72118991890fc107f63939af6b5`. Sie enthält die ursprünglichen Eingaben, Fits, nativen Vektoren und Laufzeitbindungen. Der neue Diagnoselauf ersetzt diesen Bestand nicht.

Die Ausführung und ihre Abbruch-/Wiederaufnahmebedingungen sind im bereits gebundenen [Diagnoseplan](../symbolic-signal-guard-20261212/DIAGNOSTIC_PLAN.md) beschrieben. Alle Tabellen in diesem Verzeichnis sind bytegleiche, verlustfrei komprimierte Originalbelege.
