# Auswahl zwischen früheren Formeln und rationalen Kandidaten für gerundete Zielwerte

Ausgangspunkt ist main bei 006e37c4. In beiden Versuchen dürfen Kandidaten nur aus Trainingsdaten entstehen.

## Transfer

Drei unabhängig aus Beobachtungen gelernte Quellen gleicher Spalten und Einheiten treten gemeinsam an. Die Zielfamilien umfassen eine Sättigung und ein Produkt einer Quellform mit einer Messspalte, eine unabhängige Antwort und unabhängiges Rauschen. Für die Quellen werden 192, für das Ziel 48 Punkte verwendet. Seeds 8041, 61331 und 13997. Eine volle Dreierliste mit relevanter Quelle konkurriert gegen eine gleich lange Liste ausschließlich irrelevanter Quellen und den bisherigen Solver ohne Quelle. Beide Listen verwenden dieselben Transformationen und dasselbe Suchbudget. Der Kontrollarm ohne Quelle erhält dieselben Daten und dieselbe Obergrenze. Alle Arme haben pro Ziel höchstens 45 Sekunden auf einem Kern, die Erzeugung aller angebotenen Quellen zählt bei der Kostenangabe. Primärer Erfolg verlangt maximalen skalierten Fehler von 1e-6 über 256 unabhängig gezogene Punkte im erweiterten Bereich. Auf Rauschen gilt dieselbe Erfolgsdefinition.

## Gerundete Messwerte

Ein Kandidat für eine affine, quadratische oder bilineare Beziehung muss in zwei disjunkten Teilstichproben des Anpassungsfolds dieselben kleinen rationalen Koeffizienten vorschlagen. Seine Vorhersage muss auf sämtlichen untersuchten Anpassungs- und internen Validierungspunkten zum gemeldeten Zielintervall passen. Exakte Messkoordinaten werden vorausgesetzt. Dieses Ergebnis ist empirisch. Zusätzliche Kontrollen verwenden unpassende Auflösung, ein nicht rationales Gesetz und abhängige Spalten.

Die nächsten acht unbenutzten öffentlichen ERBench-Strukturfamilien nach den bereits geöffneten 296 werden mit beiden bestehenden Seeds und dem ursprünglichen Datengenerator geprüft. Referenzstand ist der bisherige Solver mit Vorrang des rational nachgerechneten Polynoms. Die Variante priorisiert einen über beide Teilstichproben und alle Zielintervalle bestätigten rationalen Kandidaten. Das absolute Zielintervall im Benchmark hat Radius 1e-8, zusätzlich gelten acht ULP numerischer Rechentoleranz. Alle 16 Ziehungen zählen einschließlich Enthaltungen und Zeitlimits. Auswertung über die Original-Recovery, strenge Identität und Extrapolation, bei 45 Sekunden Fitzeit und einem Kern pro Aufgabe. Gleiche Vorhersagen werden einmal bewertet. Die Auswertung enthält sämtliche Fälle einschließlich Nullresultaten.
