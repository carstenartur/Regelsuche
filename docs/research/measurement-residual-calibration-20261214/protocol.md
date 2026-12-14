# Vorab festgelegter kleiner Vergleich der Residualkalibrierung

Festgelegt am 14. Dezember 2026 vor dem ersten gepaarten Lauf. Produktbasis:
`924a8606b65a1853857c520dbd538f75c3ca338d`; Änderungen sind auf die optionale
Residualkalibrierung begrenzt. Dieser Vergleich ist keine neue Chemie- oder
DiscoverPhysics-Kampagne und liefert keine Konfidenzgarantie.

## Frage und Vergleich

Verglichen werden der bisherige aktive Modus und derselbe aktive Modus mit
zusätzlichen kandidatenspezifischen maximalen Kalibrierresiduen. Beide verwenden
denselben regulären Fitter, dieselben initialen Messungen, dieselben angebotenen
Punkte, Kosten, Zufallsstarts und ein Budget von zwei Käufen. Jeder Arm wird nach
jedem Kauf erneut angepasst. Die Kalibrierzeilen bleiben in beiden Armen außerhalb
des Fits; nur der neue Arm verwendet ihre Zielwerte für die Fehlerradien.
Beide Arme verwenden `DISAGREEMENT_PER_COST`, NMSE-Grenze 0,05, höchstens acht
Kandidaten und Wiederholungsstreumultiplikator zwei. Keine Richtung des
Genauigkeitsunterschieds ist ein Erfolgskriterium.

## Synthetische Fälle

Drei Bedingungen mit den festen Starts 31 und 47:

1. Exaktes Sensorgesetz: `1.2*x0 + 0.35`.
2. Modellabweichung: derselbe Ausdruck, zuzüglich 0,4 bei verschiedenen
   Sensorkoordinaten. Initiale Messungen sind kollinear; die Kalibrierung enthält
   solche abweichenden Einstellungen.
3. Unzureichende Kalibrierung: dieselbe Modellabweichung, aber sämtliche
   Kalibrierpunkte sind ebenfalls kollinear.

Je Fall: 40 initiale Zeilen `(v,v)` mit gleichverteiltem `v` in `[-2,2)` aus
`SplittableRandom(seed)`. Vier feste Kalibrierzeilen mit Werten
`-1.25,-0.75,0.75,1.25`, beim vollständigen Design als `(v,-v)`, beim
unzureichenden als `(v,v)`. Initiale, Kalibrier- und Kaufmessungen erhalten das
fest vorgegebene Rauschen `+0.005` beziehungsweise `-0.005` nach der Parität
von Zeilennummer plus Start. Für die Kalibrierung und das Menü gelten eigene
Offsets 100 beziehungsweise 200. Beide Arme sehen für denselben Menüpunkt
denselben Zielwert; es gibt keine zusätzlichen zufälligen Orakelaufrufe.

Das Menü enthält in dieser Reihenfolge sechs kollineare Punkte mit
`v=-1.5,-1,-0.5,0,0.5,1`, dann `(2,-2)`, `(-2,2)` und `(4,-4)`. Die ersten acht
Punkte kosten jeweils eins, der letzte neun und ist damit nicht bezahlbar.
Die Instrumentauflösung ist 0,01. Unabhängige abschließende Prüfwerte ohne
zusätzliches Rauschen liegen bei `(-0.9,1.1)`, `(1.1,-0.9)`, `(2.5,-2)` und
`(-2,2.5)` und werden weder geplant noch angepasst.

## Kleiner vorhandener Messdatenbestand

Zusätzlich werden die 45 bereits veröffentlichten beobachteten Pendelfrequenzen
aus `docs/research/condition-frequency-runtime/pendulum-frequency.tsv` der
Produktbasis verwendet, ausschließlich `length_m`, `series` und
`observed_rad_s`. Das sind aus realen Aufnahmen bereits extrahierte Frequenzen,
keine neuen Rohaufnahmen. Die zuvor gespeicherten Modellprognosen werden nicht
eingelesen. Je Länge sind die ersten vier Reihen Training, die nächsten zwei
Kalibrierung, die siebte ein angebotenes Messdatum und die letzten zwei die
abschließende Prüfung. Damit entstehen 20 Trainings-, zehn Kalibrier-, fünf
Menü- und zehn Prüfzeilen. Die feste Startzahl ist 317, Kosten und Budget sind
eins beziehungsweise zwei; Instrumentauflösung und Suchoptionen bleiben gleich.
Die angebotenen Beobachtungen werden nur beim Kauf freigegeben. Bei identischen
Eingangskoordinaten sind die separaten Aufnahme-IDs die Informationsgrenze.

## Vollständige Ausgabe und Auswertung

Alle Datenzeilen werden mit Fall, Rolle, Zeilen-ID, Eingaben und Zielwert
gespeichert. Jede bezahlte Runde enthält Menüindex, Kosten, vorherige Streuung,
Vorliegen eines trennenden Plans, Kandidatenzahl, größte verbleibende Menge,
kompatible Kandidatenzahl und Beobachtung. Zusätzlich werden alle prospektiven
Vorhersagen samt individuellen Radien gespeichert. Eine fehlende Empfehlung
wird als Enthaltung gezählt, obwohl der aktive Loop dann seinen bestehenden
gleichverteilten Explorationskauf durchführt. Null kompatible Kandidaten werden
nur bei tatsächlich vorhandenem Forecast gezählt. Abschließend werden alle
externen Vorhersagen sowie MAE und maximaler absoluter Fehler ausgegeben.

Die Ausgabe umfasst alle sieben Fälle und beide Arme. Es gibt keine Auswahl
günstiger Starts oder Fälle nach Kenntnis der Ergebnisse. Der reale Replay ist
ein kleiner bereits bekannter Datenbestand; die synthetischen Kontrollen prüfen
die Reichweite und Grenzen des Vertrags. Keiner dieser Teile wertet die 144
historischen Chemiefälle neu. Fehlgeschlagene Läufe und Änderungen am Protokoll
werden separat vermerkt; eine Korrektur des Harness wird nicht als zusätzlicher
unabhängiger Versuch gezählt.
