# Vorab festgelegter Vergleich lokaler Ausreißerfilter

Festgelegt am 11. Dezember 2026 vor dem ersten Lauf. Ausgangsstand:
`d6187057d41058ffcc3994156e245424524ca775`.

## Frage und Informationsgrenze

Kann die Übertragung lokaler Bildfilter auf eine geordnete eindimensionale
Messreihe den vorhandenen robusten Fit ergänzen, ohne echte Sprünge oder kurze
Pulse zu zerstören? Untersucht werden **Messfehler in Anpassungsdaten**.
Nichtendliche oder extrem große Vorhersagen einer Formel außerhalb dieser Daten
sind ein anderes Problem. Hier werden weder Wettbewerbsdaten noch deren
Prüfwerte verändert und keine ERBench-Erfolgszahlen gemessen.

Die sechs Verfahren erhalten dieselben 257 Anpassungszeilen. Ihre Parameter
stehen unten fest. Saubere externe Zielwerte werden ausschließlich zur
abschließenden Auswertung verwendet. Die richtigen Basisterme werden für diesen
Mechanismusvergleich vorgegeben; er ist keine freie Formelsuche. Der Fall
`unmodeled_peak` lässt den richtigen Pulsterm ausdrücklich weg.

## Daten

Neun Szenarien, zwei Raster, zwölf feste Seeds: **216 Datensätze**, je sechs
Verfahren, somit **1.296 Fits**. Seeds sind 6101100 bis 6101111. Das regelmäßige
Raster umfasst 257 Punkte in [-1, 1]. Das unregelmäßige Raster versetzt jeden
inneren Punkt um höchstens 0,175 Rasterabstände; Endpunkte und Reihenfolge
bleiben erhalten. Die Algorithmen bekommen keinen Störstellenindikator.

| Szenario | Wahres Signal | Messstörung / vorgegebene Basis |
| --- | --- | --- |
| `polynomial_exact` | 0,3 + 0,7x − 0,4x² | keine / vollständige Basis |
| `polynomial_white` | dasselbe Polynom | Gaußrauschen σ=0,02 |
| `polynomial_spikes` | dasselbe Polynom | Rauschen plus sechs isolierte ±[4,7]-Störungen |
| `boundary_spikes` | dasselbe Polynom | Rauschen plus ±6 an beiden Randpunkten |
| `wave_spikes` | 0,5 + 0,3x + 1,1 sin(3x) − 0,4 cos(5x) | Rauschen plus sechs isolierte Störungen |
| `true_step` | Polynom plus 1,25 sign(x−c) | Rauschen / Sprungterm enthalten |
| `true_peak` | Polynom plus 2 exp(−(x−c)²/(2w²)) | Rauschen / Pulsterm enthalten |
| `unmodeled_peak` | derselbe echte Puls | Rauschen / Pulsterm fehlt |
| `constant_bias` | Polynom | Rauschen plus konstanter Messversatz 0,2 |

Der Treiber legt Lage, Breite, Störindizes und Zufallsreihenfolge vollständig
fest. Zusätzliche 1.025 saubere Prüfpunkte in [-1,1] und 1.025 in [-1,25,1,25]
werden nach dem Fit ausgewertet. Sie gehen in keinen Filter oder Fit ein.

## Vorab festgelegte Verfahren

1. `least_squares`: vorhandener `RobustEquationFit.leastSquares`.
2. `huber_mad`: vorhandener `RobustEquationFit.fit`, Zeitspalte −1.
3. `huber_auto`: derselbe Fit, Zeitspalte 0; vorhandene FFT-/MAD-Entscheidung.
4. `hampel`: pro Punkt Median und 1,4826022185 × MAD im Fenster ±3,
   Schwelle 3σ. Markierte Zielwerte werden durch den Fenstermedian ersetzt;
   anschließend derselbe LS-Fit. Randfenster werden gekürzt.
5. `sobel_magnitude`: auf gleichmäßigem Raster zentrale Differenz
   gᵢ=(yᵢ₊₁−yᵢ₋₁)/(2h). Abweichungen vom Median der Ableitung im Fenster ±4
   über 3 × 1,4826022185 × MAD markieren i. Ersatz durch lokalen Zielmedian,
   dann LS. Die ersten und letzten vier Werte bleiben unverändert.
6. `paired_sobel`: auf demselben Raster werden i nur dann markiert, wenn
   gᵢ₋₁ und gᵢ₊₁ relativ zum gemeinsamen lokalen Ableitungsmedian entgegengesetzte
   Vorzeichen haben und beide die obige 3σ-Schwelle überschreiten. Zusätzlich
   muss yᵢ die Hampel-Schwelle überschreiten. Ersatz und LS wie oben.

Die Skalenuntergrenze beträgt 64 ULP der jeweiligen maximalen Absolutgröße
(mindestens 1). Alle Filterentscheidungen beruhen auf den unveränderten
Eingaben; Ersetzungen werden gleichzeitig angewandt. Die beiden Sobel-Varianten
enthalten sich auf nicht gleichmäßigem Raster (`unsupported_grid`); sie führen
dort unverändertes LS aus. Eine Nachbarschaft in beliebig sortierten
mehrdimensionalen Regressionsdaten ist damit nicht definiert.

## Auswertung und Entscheidung

Für jeden Fit: unveränderliche Eingabe-Hashes, Modellformel, interner und
erweiterter externer RMSE, Zahl markierter Punkte, erkannte eingesetzte
Störungen, Fehlmarkierungen und Iterationszahl. Bei Huber heißt „markiert“
ausschließlich Gewicht <0,25; dort wird kein Messwert ersetzt. Diese Zähler
sind deshalb nicht dieselbe Verarbeitung wie die Filtermarkierungen.

Medianwerte und gepaarte Gewinne/Verluste gegenüber LS sowie Huber-MAD werden
pro Szenario und Raster berichtet. Ein Gleichstand verwendet
1e−12 × max(1, |a|, |b|) als numerische Toleranz. Wiederholungen eines Szenarios
sind keine unabhängigen Funktionsfamilien und keine Wettbewerbsstichprobe.
Eine zweite identische Ausführung muss die vollständige Ergebnistabelle
bytegleich erzeugen. Das verlangt keine zufälligen Laufzeitmessungen.

Eine allgemeine Vorfilterung wird nur dann übernommen, wenn gegenüber dem
vorhandenen Huber-Verfahren zusätzlicher Nutzen belegt ist **und** die sauberen
Sprung-/Pulskontrollen keinen systematischen Schaden zeigen. Andernfalls bleiben
die Filter Forschungsinstrumente; Standard, SDK und Wettbewerbsprofile werden
nicht verändert. Schwellen werden nach Sichtung nicht nachoptimiert.

## Quellen

- [OpenCV, Sobel Derivatives](https://docs.opencv.org/4.13.0/d2/d2c/tutorial_sobel_derivatives.html):
  diskrete Ableitung, Kantensuche, Kombination mit Glättung. Eine große
  Ableitung klassifiziert ihre Ursache nicht als Messfehler.
- [MathWorks, hampel](https://www.mathworks.com/help/signal/ref/hampel.html):
  lokaler Median/MAD und explizites Beispiel, in dem kleine Fenster echte
  Extrema als Ausreißer markieren.
- [SciPy, least_squares](https://docs.scipy.org/doc/scipy/reference/generated/scipy.optimize.least_squares.html):
  robuste Residuenverluste und ihre Wirkung auf den Einfluss von Ausreißern.
- [Vorhandener Regelsuche-Vergleich](../robust-spectral-fitting/README.md):
  Huber/MAD/FFT, ursprüngliche Gegenkontrollen und Grenzen.

Die Filtervarianten sind eigene explizite Forschungsdefinitionen; insbesondere
`paired_sobel` ist kein behaupteter Standardalgorithmus aus diesen Quellen.
