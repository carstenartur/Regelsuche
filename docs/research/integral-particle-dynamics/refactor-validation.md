# Verhaltenserhaltende Zerlegung nach der Messung

Stand: 10. Dezember 2026. Diese Qualitätsarbeit erfolgt **nach** den eingefrorenen Versuchen. Sie ist kein zusätzlicher Algorithmusversuch und ersetzt weder Quellen noch Resultate eines historischen Laufs.

## Anlass und Änderung

Das bestehende Komplexitätsgate meldete drei neue Methoden mit zu hoher kognitiver Komplexität. `ParticleDynamics.fit` trennt nun Eingabeprüfung, geordnete Strukturerzeugung, Kandidatenprüfung und Auswahl. `fitRows` trennt die beobachtete Stationarität, die Auswahl und Gewichtung der Fitzeilen sowie die Abbildung der Koeffizienten auf ein ausführbares Gesetz. Der Studienstarter delegiert Modellerzeugung, Ausgabeformatierung und Auswertung. Der zuvor unabhängig geprüfte Refaktor von `WeakPositionBalance` trennt ausschließlich die Eingabevalidierung ab.

Die Strukturerzeugung behält die frühere Reihenfolge bei: Radialexponent, Glättung, Massenexponent, einzelne Quellengewichte, lineares Feld, Drift und stationäre Hypothese. Bei den fünf binären Entscheidungen bezeichnet das höchstwertige Bit den Massenexponenten und das niedrigste die stationäre Hypothese. Damit bleiben auch unter gekapptem Kandidatenbudget dieselben Kandidaten zuerst an der Reihe. Ganze Trajektorienfolds, Addition der Validierungsfehler, Regressionsgewichte, Einfachheitstoleranz und Gleichstandsentscheidung ändern sich nicht.

| Methode | Kognitive Komplexität vorher → nachher | Zyklomatische Komplexität vorher → nachher |
| --- | ---: | ---: |
| `ParticleDynamics.fit` | 125 → 4 | 31 → 4 |
| `ParticleDynamics.fitRows` | 59 → 6 | 27 → 6 |
| `ParticleDynamicsStudy.main` | 49 → 4 | 14 → 4 |
| `WeakPositionBalance.fitRow` | 32 → 18 | 27 → 14 |

Der unveränderte Extractor 0.1.10 verarbeitete den vollständigen Bestand von **4.508 eingecheckten Java-Dateien**. Das unveränderte Java-Hotspotgate bestand ohne Verletzung. Die Gesamtqualifikation für Kontext- und Dokumentationsansprüche gehört zum vollständigen Integrationscheckout: Der sparsame lokale Checkout enthält nicht alle dafür erforderlichen Dokumente. Der [Qualifikationsnachweis](refactor-validation/qualification.json) nennt diese Grenze ausdrücklich; er gibt den unvollständigen Gesamtindex nicht als grünen Volltest aus. Es wurden weder Schwellen noch Baselines angehoben.

## Exakter Vergleich gegen die gemessene Implementierung

Vor der Neukompilierung wurden die 15 ursprünglichen Java-Klassendateien des V2-Stands `ef084a3` getrennt erhalten. Ihre [Hashes](refactor-validation/original-runtime-classes.json) wurden erneut geprüft. Die neuen Klassen stammen aus der Java-25-Kompilierung des Refaktors `8b4e157`. Die 15 gezielten Maven-Tests — neun Partikeltests, fünf schwache Bilanztests und ein SDK-Test — bestanden.

Der [Replay-Prüfer](../../../scripts/discover_physics/verify_particle_refactor.py) liest sämtliche erhaltenen Messbänder direkt aus den unveränderten Archiven. Er startet nur den alten und neuen Java-Fitter: **kein Simulator, kein Evaluator und keine neue Datenerhebung**. Er vergleicht die vollständigen JSON-Antworten nach kanonischer Schlüsselordnung und ohne numerische Toleranz.

- Alle **12 ursprünglichen V1-Bedingungen** liefern dieselbe Antwort.
- Alle **18 V2-Bedingungen** liefern dieselbe Antwort.
- Alle **18 V2-Antworten** stimmen zusätzlich exakt mit den im ursprünglichen Lauf gespeicherten Fitobjekten überein.

Der [vollständige Vergleich](refactor-validation/exact-fit-comparison.json) enthält für jede Bedingung Messband-, Anfrage- und Antwort-Hashes. Erfasst sind das Gesetz, der Validierungsfehler, die Parameterzahl, die Zahl geprüfter Kandidaten, die konkurrierenden Hypothesen und die Optionen. Der Vergleich belegt die Erhaltung dieser gespeicherten Fits; er ist kein Beweis über sämtliche möglichen Beobachtungen. Die unabhängige Codeprüfung bestätigt zusätzlich die erhaltene Enumeration, Budgetgrenze, Stationaritätsprüfung und Ausgabereihenfolge.

### Reproduktion

Die [Quelloverlays](source-snapshots/README.md) stellen den alten Stand auch ohne lokales Commitobjekt wieder her. Nach getrenntem Aufbau des alten und neuen Java-Classpaths:

```bash
python scripts/discover_physics/verify_particle_refactor.py \
  --java /path/to/java25 \
  --old-classpath "$PARTICLE_OLD_CLASSPATH" \
  --new-classpath "$PARTICLE_NEW_CLASSPATH" \
  --evidence docs/research/integral-particle-dynamics \
  --output /tmp/particle-refactor-comparison.json
```

Die Ergebnisdatei muss neu sein. Die alten Archive werden nur gelesen. Laufzeiten werden in diesem Vergleich nicht als Leistungsergebnis verwendet.

## Korrekte Benennung der optionalen Bilanzform

Die historische Erklärungsvorlage sprach auch bei W8 pauschal von Geschwindigkeitsinkrementen. Diese Erklärungen wurden nicht bewertet; die eingefrorenen Fitoptionen, der ausgeführte Code und der Ergebnisbericht bezeichneten die Positionsform korrekt. Künftige Erklärungen wählen die Formulierung anhand der vorhandenen Option `weakPosition`. Ein reiner Textabgleich gegen die 18 archivierten Modelle bestätigt unveränderte Erklärungstexte für alle zwölf Geschwindigkeitsfits und korrigierte Bezeichnungen für alle sechs Positionsfits. Die historischen TXT-Dateien und Quellarchive bleiben unverändert.
