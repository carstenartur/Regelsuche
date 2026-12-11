# App-Verbraucher des exakten Suchstandards

Diese Ergänzung qualifiziert die nachgelagerten App-Verbraucher von PR #1642 auf
Elternstand `84ce7da8`. Die normale Suche bleibt exakt; ausschließlich ausdrücklich
benannte historische Replays wählen ihre ursprüngliche Identität. Die negativen
aktuellen Budgetbefunde und alle eingefrorenen Artefakte bleiben erhalten.

Die [Quittung](qualification.json) bindet Quellen, Kommandos, Berichte und Logs.
Der [Klassenabgleich](app-test-cohort.json) deckt sämtliche 351 ursprünglichen
App-CI-Testklassen sowie die neue Identitätsklasse ab: insgesamt 1.784 Fälle,
1.778 erfolgreich und sechs bestehende bedingte Auslassungen. Das Ergebnis stammt
aus einem erfolgreichen Lauf mit 351 Suiten und einem ergänzenden Lauf der zwei
API-Fälle in einer zusätzlichen package-private Top-Level-Klasse. Es ist kein
behaupteter einzelner ungefilterter Maven-Defaultlauf.

Der ursprüngliche lokale Nachweis enthält dieselben fünf Assertionfehler und
neun Fehler wie der Produktlauf. Auch der strikte Vorfehler und der spätere
600-Sekunden-Zeitabbruch bleiben als fehlgeschlagene Versuche erhalten. Der
Wiederholungslauf behält Timeout, Speicherlimit, Budgets und Quellbytes bei.
Die nativen Berichte verwenden unveränderte Referenz und Grenzwerte; endgültige
Hosted-CI und Mergefreigabe sind separate Anforderungen.
