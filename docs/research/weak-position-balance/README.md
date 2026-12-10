# Schwache Positionsbilanzen

Der wiederverwendbare Java-Baustein `WeakPositionBalance` erzeugt eine lineare
Beschleunigungsbilanz aus beobachteten Positionen und ausgewerteten Kraftmerkmalen.
Er benötigt keine gemessenen Geschwindigkeiten. Der Anlass ist die im öffentlichen
DiscoverPhysics-Beobachter stärkere Geschwindigkeitsverrauschung. Das
[vorab festgelegte Protokoll](protocol.md) liegt im lokalen Entwicklungscommit
`69ce347`; ein Simulatorvergleich gehört zu einem eigenen eingefrorenen Versuch.

## Diskrete Gleichung

Auf einem vollständigen Fenster verwendet der Baustein
`phi(u) = 16*u^2*(1-u)^2`. Sowohl `phi` als auch ihre erste Ableitung verschwinden
an beiden Fensterrändern. Für die Gleichung `x'' = sum(c_j*f_j(x))` ergibt
zweimalige partielle Integration die schwache Gleichung
`integral(phi''*x) = sum(c_j*integral(phi*f_j(x)))`.

Die beobachtete Bahn wird stückweise linear interpoliert. Ihre linke Seite ist
exakt `-sum(slope_k*(phi_{k+1}-phi_k))`; die Kraftmerkmale werden trapezoidal
integriert. Beide Seiten werden durch dieselbe positive Fensterfläche geteilt.
Konstante und lineare Bahnen werden annulliert. Bei konstanter Beschleunigung
liefert die Kombination auch auf nichtuniformen Zeitrastern den richtigen Wert:
Die Differenz benachbarter Sekantensteigungen beträgt genau die Beschleunigung
mal dem Mittel der beiden benachbarten Zeitintervalle, also das zugehörige
trapezoidale Gewicht. Das Entfernen der affinen Verbindung der beiden Endpunkte
verbessert die numerische Konditionierung, ohne die exakte Bilanz zu verändern.

`fitRow(times, positions, features)` gibt eine unveränderliche `Row` mit gemittelten
Kraftmerkmalen, Beschleunigungsmoment und Positionsrauschverstärkung zurück. Die
letztere ist die euklidische Norm der normierten Positionsgewichte. Für unabhängige
Positionsfehler mit gleicher Standardabweichung `sigma` hat das Ziel der linearen
Zeile die Standardabweichung `sigma * positionNoiseGain`.

## Kontrollierter Rauschvergleich

Auf dem vorab festgelegten Raster mit 41 Punkten und Abstand 0,01 beträgt diese
Verstärkung **25,67556898**. Die zentrale zweite Differenz aus drei Punkten hat
bei gleichem Abstand die Verstärkung **24.494,89742783**. Das Verhältnis der
Standardabweichungen beträgt rund **954**. Der Test rekonstruiert die Verstärkung
unabhängig durch Einzelstörungen sämtlicher Positionskoordinaten.

Das ist eine Aussage über zwei lineare Schätzer mit unterschiedlich breiten
Zeitfenstern. Die schwache Bilanz mittelt über 0,4 Zeiteinheiten und bestimmt
keine punktweise Beschleunigung mit der zeitlichen Auflösung einer Dreipunktformel.
Die Zahl belegt keine 954-fache Verbesserung einer gelernten Bahn. Rauschen in
den positionsabhängigen Kraftmerkmalen und Diskretisierungsfehler bleiben bestehen.
Überlappende Fenster können korrelierte Bilanzfehler erzeugen. Das ausgegebene
Rauschmaß ist daher keine vollständige Unsicherheit der geschätzten Koeffizienten.

## Grenzen und Prüfung

Es sind 3 bis 1.024 endliche, streng zeitlich aufsteigende Beobachtungen und 1 bis
128 Merkmale erlaubt. Nicht darstellbare Fensterflächen oder Ergebnisse sowie
unterlaufende oder subnormale Positionsgewichte werden ausdrücklich zurückgewiesen.
Eine unabhängige Review fand insbesondere
einen Gewichtsunterlauf auf einem extrem großen Zeitraster; der Baustein weist
diesen Fall nun zurück, statt eine darstellbare Beschleunigung fälschlich als null
auszugeben. Ein Regressionstest erhält das Gegenbeispiel.

Fünf gezielte Tests prüfen nichtuniforme quadratische Bahnen, affine Bewegungen
und Koordinatenänderungen, die unabhängige Rauschverstärkung, unveränderliche
Rückgaben sowie ungültige Daten und numerische Grenzen. Sie laufen im normalen
Maven-Bau mit Java 25 und den strikten Compilerregeln:

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am test \
  -Dtest=WeakPositionBalanceTest -Dsurefire.failIfNoSpecifiedTests=false
```

Die allgemeine Motivation passt zur schwachen Dynamikidentifikation, unter anderem
[Fourier Weak SINDy](https://proceedings.mlr.press/v331/chen26b.html). Dieser Baustein
verwendet eine feste kompakte Testfunktion. Er implementiert weder dessen
Fourier-/Multitaper-Auswahl noch einen vollständigen SINDy-Lerner. Der spätere
Partikelvergleich verwendet inzwischen gleiche Beobachtungen, Fensterbreiten und Suchbudgets:
Im [separat eingefrorenen Dreiarm-Versuch](../integral-particle-dynamics/public-v2.md)
senkt W8 vier von sechs Fehlern gegenüber jeder Geschwindigkeitsvariante, verliert
aber je einen bisherigen Schwellentreffer. W8 bleibt daher opt-in; der ursprüngliche
Geschwindigkeitsversuch und Default bleiben erhalten.
