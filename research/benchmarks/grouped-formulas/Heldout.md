# Auswertungsplan, 1. Januar 2027

Die zehn früheren Reihen bleiben Entwicklungsdaten mit unveränderten Aufteilungen.
Drei neue Zielreihen bleiben bis zum Festschreiben der neuen Verfahren für die Bewertung zurückgestellt.

* Combined Cycle, erste der fünf Permutationen, identische Zeilen abziehen, gruppiert nach vollen Temperaturgraden (floor AT). Ziel ist PE in MW.
* Slump Test, Gruppierung nach den sieben Mischungsgrößen. Nur SLUMP in cm als Ziel. Kein FLOW, keine Festigkeit und keine Zeilennummer als Eingang.
* Auto MPG, vollständige Beobachtungen, sieben numerische Eingänge ohne Fahrzeugname. Modelljahre 1970–77 zum Lernen, 1978–79 zur externen Auswahl, 1980–82 zur Prüfung, gruppiert nach Modelljahr.

Für die ersten zwei gilt der gleiche zyklische GroupKFold(5) wie zuvor. Neue Modelle verwenden ausschließlich das Fitset zur wiederholten Gruppenwahl und abschließenden Anpassung, den bisherigen linearen Abgleich mit externer Validierung für CO und NOx sowie die unveränderte logarithmische Batterieskala. Feste, vor dem Test definierte Gültigkeitsbereiche ohne Zugriff auf Testwerte. Die Referenzen und alten Laufzeiten werden aus dem geprüften Lauf übernommen und für die drei neuen Reihen ergänzt. Alle Modelle erhalten wie zuvor bis zu 45 Prozess-CPU-Sekunden auf einem Kern je Familie und Split. Keine zweite Chance bei Zeitüberschreitung. Bei mehreren Implementierungsstufen zählt die vorab festgelegte letzte automatische Stufe. Die vorherige Stufe wird separat als Kontrolle ausgewertet. Gleiches Erfolgskriterium wie in Protocol.md. Keine nachträgliche Auswahl unter PR-Ständen.

Vor Öffnen der neuen Testfehler ist Adaptive mit drei Zusatzblöcken und Seed 20270101 die Hauptvariante. Die Variante Grouped ist die Kontrolle. Die Kandidatenliste ist auf die validierten, typisierten Formeln dieser beiden neuen APIs beschränkt. Es gibt keine nachgelagerte Auswahl anhand der bisherigen Profilsuche. Panel.java legt die Eingangsintervalle vor dem Fit fest.
