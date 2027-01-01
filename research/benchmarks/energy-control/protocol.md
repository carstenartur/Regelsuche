# Versuchsplan vor dem ersten Vergleich

Die Fragestellung ist, wie viel eine stündlich neu gesuchte Regel gegenüber
einer modellprädiktiven Planung spart oder kostet. Es gibt keinen Fit auf die
Prüfwochen. Modellparameter, Prognosen, Merkmale und Kandidatenzahl bleiben
über die Wochen fest. Maßstab ist die Summe der Betriebskosten in Euro mit
linearer Bewertung der Energiedifferenz zwischen Anfang und Ende jeder Woche.
Niedriger ist besser. Alle Einzelverluste, Gleichstände und zusätzlichen
Gewinne werden gegenüber jedem Vergleichsarm ausgewiesen. Nur für identische
Wochen und Anlagen paaren. Weder negative Stromrechnungen noch sehr kleine
Kostendifferenzen als prozentuale Einsparung berichten.

- Eingangsdaten sind die Stundenwerte aus Konstanz 2017. Wärmepumpe und
  PV-Speicher laufen als getrennte Simulationen. Eine Woche beginnt jeweils
  um 00 Uhr UTC, dauert 168 Stunden und startet bei 50 % Füllstand.
- Wärme beginnt am 8., 15., 22. und 29. Januar, 5. und 12. Februar,
  12., 19. und 26. November sowie 3., 10. und 17. Dezember. Die drei
  Modellhäuser verwenden (kWh/K, kW/K, kW thermisch) von (4,0.12,5),
  (8,0.20,8) und (12,0.26,11). Das gemeinsame Komfortband ist 20–22 °C.
  Zusätzlich Mitteltemperatur, Strom und Grenzverletzungen angeben.
- PV beginnt am 8. jedes Monats. Speichergröße, Lade-/Entladeleistung und
  Einspeisegrenze in kWh bzw. kW sind (5,2.5,3), (10,5,4) und (15,5,5).
  Zusätzlich Bezug, Einspeisung, Abregelung und Durchsatz angeben.
- Primärprognose ist das Stundenprofil des Vortags. Sensitivität ist der
  Mittelwert der drei vorangegangenen Tagesprofile. Nur abgeschlossene
  Stunden verwenden. 24 Stunden Planung, nach jeder Stunde neu beginnen.
  Der lokale Stellmechanismus berücksichtigt die im Betrieb verfügbare
  Energie sowie Temperaturgrenzen. Er meldet den erreichten Zustand zurück.
- Regelsuche (246 geschlossene Simulationen), Kreuzentropie (6 × 41 Pläne)
  und Raster-Bellman (23 × 16 × 16 + 16) verbrauchen jeweils genau
  5.904 Modellübergänge pro Entscheidung. Zusätzlich gelten für jedes
  Verfahren ein Thread und maximal 6 CPU-Sekunden pro Woche inklusive
  Prognose, Regler und Auswertung. Ein Überschreiten bricht den Lauf ab.
  CPU-Zeit getrennt berichten. Keine künstliche Auslastung für die beiden
  einfachen Regeln oder die analytische kontinuierliche Bellman-Lösung.
- Vergleichsarme sind die einfache Bedarfsregel, eine vorausschauende
  Faustregel, beide numerischen Planer, der exakte Planer für die
  Prognose und FeedbackSearch. Der exakte Planer erhält keine zukünftigen
  Messwerte. Für alle gelten dieselben Stellmöglichkeiten und Endpreise.
  Zusätzlich zum Abstand zu diesem Referenzplaner den stärksten Vergleich
  über die gesamte jeweilige Messreihe benennen. Keine Auswahl des jeweils
  besten Reglers mit nachträglicher Kenntnis einer Einzelwoche.
- 2 Anwendungen × 3 Anlagenmodelle × 12 Wochen × 2 Prognosen ergeben
  144 gepaarte Fälle. Die Wochen desselben Standorts und die abgeleiteten
  Varianten sind keine 144 unabhängigen Feldversuche.
