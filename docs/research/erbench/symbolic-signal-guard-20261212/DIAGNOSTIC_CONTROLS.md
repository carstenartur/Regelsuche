# Kontrollen des getrennten Diagnoseaudits

Vor dem ersten öffentlichen Diagnosedurchlauf bestanden am 12. Dezember 2026
alle **46 Tests** unter `scripts/erbench`, ohne Fehler oder Auslassung.
[Unverändertes Protokoll](evidence/diagnostic-driver-suite.log) und
[Quell-/Laufbeleg](evidence/diagnostic-driver-suite.json) halten diesen Stand fest.

Die fünf neuen Kontrollen prüfen die unveränderte vollständige Übernahme aller
Jobs und Ressourceneinstellungen, strikt getrennte Original-/Ausgabepfade,
Ablehnung veränderter Quellen oder entfernter Jobs, unveränderliche Übernahme
abgeschlossener und abgebrochener Diagnoseversuche sowie einen vollständigen
Durchlauf mit zwei konstruierten `x_0 + 1`-Jobs durch den gebundenen echten
Autorenprüfer. Der dabei konstruierte Originalstatus bleibt `NOT_QUALIFIED`;
seine Dateien bleiben bytegleich. Die Kontrolle behauptet kein ursprüngliches
Benchmarkresultat.

Der [Diagnoseplan](DIAGNOSTIC_PLAN.md) wird mit dem ausführbaren Treiber und der
Laufzeit vor dem vollständigen Start gebunden. Diese Kontrollen sind noch kein
Ergebnis für die 1.181 öffentlichen Ausdrucksjobs.
