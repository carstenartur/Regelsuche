# Formellabor · lokale symbolische Suche

**Hypothese.** Wenn ein Messprozess eine unbekannte Zeitkonstante hat,
kann eine Exponentialfunktion mit einem freien inneren Faktor diesen Verlauf
auch auf späteren Messpunkten besser abbilden als eine feste Basisfunktion.

**Umsetzungsstand.** Die Offline-Suche in [discovery.js](discovery.js) erhält
ausschließlich die Anpassungszeilen. Ihre Schnittstelle verarbeitet 3 bis 1.024
Zeilen mit 1 bis 16 Eingängen. Sie erzeugt zulässige Terme aus Eingangsspalten,
einfachen Funktionen, paarweisen Operationen und deren Verkettungen. Bis zu fünf
Polynomgrade und Summen von bis zu sechs ausgewählten Termen ergänzen die Suche.
Ein vollständiges lineares Modell kann alle Eingänge verwenden. Die Lösung des
linearen Teilproblems erfolgt über eine skalierte QR-Zerlegung. Für Exponential-
und Potenzfunktionen, Sättigung sowie Schwingungen mit freier Phase wird jeweils
ein nichtlinearer Parameter zunächst auf einem Raster gesucht und anschließend
im ausgewählten Intervall mit dem goldenen Schnitt verfeinert.

Gesperrte Operatoren stehen für die ausgegebenen Ausdrücke nicht zur Verfügung.
Bevorzugte Operatoren werden innerhalb ihrer Gruppe zuerst versucht.
Eine Liste benannter Konstanten begrenzt die angebotenen trigonometrischen
Grundformen mit π, e oder √2. Geschätzte Zahlenwerte bleiben frei.
Kürzere Koeffizienten sind eigene Varianten. Sie müssen die Anpassung mit
einer RMSE-Erhöhung von höchstens 10⁻¹² des größten absoluten Zielwerts
bestehen (für lauter Nullen gilt der Maßstab 1).

Das Zeitlimit von 1 bis 2.000 ms gilt als kooperative Zeitgrenze im Worker.
Laufzeitpausen, eine bereits begonnene Rechnung und die abschließende Sortierung
können die Grenze überschreiten. Zusätzlich werden höchstens 32 Millionen
gewichtete Zeilenschritte für Anpassungen freigegeben. Eine Rechnung mit m
Spalten und n Zeilen kostet hier n · m² Schritte. Maximal 32 unterschiedliche
Ausdrücke werden zur unabhängigen Auswahl weitergereicht. Die Vorauswahl
reserviert Plätze für unterschiedliche Modellfamilien. Das Zeitlimit kann
einzelne Familien ausschließen, insbesondere bei vielen Eingängen.

**Befund.** Nach dem Checkout im Verzeichnis `browser/formellabor` den Befehl
`node discovery_test.js` ausführen. [Der Test](discovery_test.js) simuliert
T(t) = 20 + 60 exp(−t/30) für ganze Minuten von 0 bis 60. Von den ersten 49
Werten entfallen neun auf die Modellwahl. Nur 40 Zeilen gelangen zur Suche.
Die führende gefundene Formel wird auf allen 61 Punkten und zusätzlich bei
120 Minuten mit einer absoluten Fehlerschranke von 10⁻¹⁰ geprüft. Der Test
umfasst außerdem freie Frequenz und Phase, Potenz, Sättigung, Polynome,
mehrere Eingänge, Wiederholungen, Operatorverbote und Budgetabbruch.

**Folgerung.** Das Beispiel belegt die Wiedergewinnung einer bekannten
synthetischen Kurve. Über die Güte bei Rauschen oder die Überlegenheit eines
Verfahrens bei gleichem Rechenbudget trifft der Test keine Aussage. Andere
Frequenzen können zwischen den Messpunkten abweichen. Die Offline-Suche
implementiert ein begrenztes eigenes Verfahren. Die vollständige JVM-Suche
mit ihren Profilen und Verfahrensschaltern bleibt separat nutzbar.
