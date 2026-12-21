# Regelsuche – wiederaufgenommener FM-Portfoliovergleich, 21.12.2026

Alle 780 Fälle wurden in beiden Varianten vollständig abgeschlossen. Der am 21.12. abgebrochene Lauf enthielt 443 vollständige erweiterte Ergebnisse. Die fehlenden 337 wurden nach Wiederaufnahme ergänzt. Die 720 früheren Referenzmessungen blieben erhalten, die 60 neuen FM-Referenzmessungen wurden neu ausgeführt. Die 780 ID-Paare sind vollständig und eindeutig. Kein protokollierter Fristablauf oder Providerfehler. Referenzdateien aus früheren Läufen enthalten 29 Spalten, neuere Dateien 32; die verwendeten gemeinsamen Ergebnisfelder sind identisch.

## Ergebnis

- 444 historische Aufgaben: 20 → 20 Treffer, sämtliche ausgewählten Ausdrücke unverändert. Generierung 7.046.601.619 → 7.391.400.755 Einheiten (+4,89 %); Anpassung 935.332.697 → 943.640.280 (+0,89 %).
- 276 frühere unabhängige Aufgaben: 197 → 197 Treffer, identische finale Ausdrücke.
- 60 neue FM-Strukturtests: 5 → 38 Treffer, 33 Gewinne, 0 Verluste, 48 Änderungen des ausgewählten Ausdrucks. Generierung 484.038.750 → 550.439.654 (+13,72 %), Anpassung 58.810.259 → 66.094.011 (+12,39 %). Die neue Stufe liefert für 48 Aufgaben Vorschläge, 38 Rohvorschläge bestehen den externen Test.
- Bei zwei unabhängig gezogenen Serien zur physikalischen Demodulation (je 108 Fälle) bleibt die frühere kombinierte Methode mit 96 bzw. 94 Treffern die stärkere Einzelmethode. Die neue gemeinsame Rekonstruktion erreicht allein 35 bzw. 37. Auswahl anhand des Trainings-Wellenformfehlers kombiniert 96 bzw. 95 Treffer. Bei beiden Serien bleiben alle 12 überlagerten Träger ohne hinreichend genaue Modulationsfunktion.
- Fünf der neuen Aufgaben mit zweitem FM-Träger werden nicht gelöst. Ein zusätzlicher stationärer Träger gelingt bei drei von fünf Fällen. Die strenge externe Punkt-Toleranz ist kein Maß für statistische Entrauschung.

Die angegebenen Treffer verlangen auf jedem externen Datenpunkt einen absoluten Fehler von höchstens 1e-8 + 1e-6 * |y|. Die physikalische Demodulation verwendet RMSE(m) <= 0,1. Die synthetischen Familien sind gezielt methodennah; sie ergeben keine verblindete Wettbewerbswertung. Gleiche Suchgrenzen (20 Mio. Generator- und Anpassungseinheiten, 768 Kandidaten, 63 Knoten, zwölf Parameter, 20 Anpassungsschritte und kooperative 30 Sekunden) bedeuten keine gleiche tatsächliche Laufzeit. Die Stufe bleibt optional.

## Implementierung

`FrequencyModulationCandidates` nutzt ein generierungsbudgetiertes Screening der Koordinaten und ihrer Summen/Differenzen, eine interpolierte Hilfsreihe zur Phaseninitialisierung, STFT-Reassignment, schmalbandige und phasengesteuerte Schätzungen, nichtlineare gemeinsame Anpassung auf Originalzeitpunkten, verschachtelte Phasen und zwei Modulationstöne sowie einen stationären zweiten Träger. Das bisherige `ModulationLawSearch` liefert bei Bedarf einen Startwert. Der Ansatz trennt keine beliebigen Mehrträgersignale. `reconstruct` liefert die Wellenform und Frequenzausdrücke pro Kanal; die Umrechnung zur Modulation benötigt kalibrierten Träger und Sensitivität. Die allgemeine Suche erhält den Formelbaum durch den optionalen Anbieter `AdaptivePortfolio.modulated(...)`. Die Standardstrategie bleibt unverändert. Die lokalen Quelltexte bauen auf dem archivierten Patch 4e53c8a4 aus dem bereits gemergten PR #1774 auf.

## Reproduktion

Die Treiber `FmPortfolioRun.java` und `CarrierReplay.java` sowie `fresh.py` und `evaluate.py` dokumentieren den Versuch. Die privaten Messmatrizen, Rohprotokolle, Prüfsummen und Wiederholungsskripte sind separat archiviert. `summary.tsv` enthält aggregierte Paarvergleiche. Der Treiber schaltet mit dem Argument `baseline` die FM-Stufe ab; Referenz und Erweiterung verwenden die gleichen Suchgrenzen. Die drei Regressionstests können nach dem Checkout mit `mvn -pl regelsuche-math-algorithms -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest=FrequencyModulationCandidatesTest` ausgeführt werden.

## Verifikation und Veröffentlichung

Java 25, Maven 3.9.11: 196 gezielte Tests bestanden, keine Fehler und keine übersprungenen Tests (`fm/maven.log`). Die drei neuen Tests sind enthalten. Der erste Entwicklungsschritt wurde gegen main als [PR #1777](https://github.com/carstenartur/Regelsuche/pull/1777) veröffentlicht, noch nicht gemergt. Vollständige CI und fachliche Review sind noch offen.
