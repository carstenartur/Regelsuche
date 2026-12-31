# Sensorkennlinien wählen und prüfen

Eine Kennlinie übersetzt einen Rohwert (x) in einen Referenzwert (y). Der
[Kalibrierkern](calibration.js) vergleicht Formeln und Stützstellentabellen im
Bereich der gemessenen Rohwerte. Bei einem Temperatursensor könnten zum Beispiel
eine absolute Abweichung von 0,1 °C und zusätzlich 1 % des Betrags des
Referenzwerts zulässig sein. Beide Werte sind anwendungsspezifisch.

## Messungen aufteilen

1. **Anpassung.** Beide Grenzen des späteren Einsatzbereichs und genügend
   Zwischenpunkte messen. Diese Zeilen bestimmen die Parameter, die Stützstellen
   und die automatische Einschätzung der Monotonie.
2. **Auswahl.** Weitere Eingaben zwischen den Grenzen verwenden, um die
   Kandidaten zu vergleichen. Bei Wiederholungen möglichst vollständige
   Messstufen zusammenhalten. Ein gemeinsamer Eingang in Anpassung und Auswahl
   löst eine Warnung aus.
3. **Prüfung.** Erst nach der Modellwahl die unabhängige Messreihe auswerten.
   Bei einer erneuten Wahl aufgrund dieser Prüfung braucht man zur Bestätigung
   neue Messungen. Für eine Aussage über andere Geräte oder die zeitliche
   Stabilität auch ganze Geräte oder Durchläufe zurückhalten.

Bei fehlenden nutzbaren Auswahlwerten liefert das Labor eine vorläufige Wahl
anhand des Anpassungsfehlers. Eine Tabelle kann dabei alle Stützstellen exakt
treffen und zwischen ihnen dennoch ungeeignet sein. Bei nur zwei Stützstellen
sollte man als Erstes einen unabhängigen Zwischenwert messen.

## Verfahren

| Kennlinie | Berechnung |
| --- | --- |
| Gerade, Parabel | Kleinste Quadrate in einer um den Messbereich zentrierten und skalierten Eingabe. Die Parabel benötigt mindestens drei verschiedene Eingaben und eine numerisch auflösbare Krümmungskomponente. |
| Gewichtete Gerade und Parabel | Bei relativer Toleranz zusätzliche Anpassungen mit Gewichten proportional zum Kehrwert des quadrierten Toleranzbands. |
| Lineare Tabelle | Zwischen benachbarten Messpunkten verläuft eine Gerade. Bei Wiederholungen dient der Mittelwert der Antworten als Stützstelle. |
| Logarithmische Tabelle | Lineare Interpolation von ln(y) und Rücktransformation. Ist einer der beiden Zielwerte null oder negativ, wird dieses Intervall linear interpoliert. |
| Adaptive Teilbereiche | Von den Randpunkten ausgehend fügt das Verfahren pro Intervall den Punkt mit der größten positiven Überschreitung des Toleranzbands ein. Dann prüft es beide Teilintervalle erneut. Das funktioniert mit linearer und logarithmischer Interpolation. Die Teilstücke treffen sich am selben Stützpunkt. |
| Isotone Tabelle | Bei einer Verletzung der gewählten Richtung fasst die isotone Regression benachbarte Gruppen zusammen. Die Zahl der Wiederholungen bestimmt ihr Gewicht. Anschließend begrenzt das Verfahren die Werte auf den zulässigen Zielbereich. Bei freier Richtung gewinnt die Projektion mit dem kleineren quadratischen Anpassungsfehler. |

Die adaptive Teilung bewertet die Mittelwerte je Stufe. Die anschließende
Fehlerrechnung verwendet alle Einzelmessungen. Die Teilung ist eine Heuristik.
Es kann eine kürzere Darstellung mit denselben Toleranzeigenschaften geben.

## Kreuzvalidierung

Die Option **Kreuzvalidierung nach Messstufe** (API `stable: true`) ergänzt
die separate Auswahl bei 6 bis 64 verschiedenen Eingaben der Anpassung.
Sie erfordert mindestens eine Auswahlstufe im Messbereich und getrennte
Eingaben für Anpassung und Auswahl.
Jede innere Anpassungsstufe wird mit allen Wiederholungen einmal weggelassen.
Für jede Kennlinie fließen die Vorhersagefehler der weggelassenen Messungen
und der separaten Auswahl gemeinsam in die Rangfolge ein. Jede Messung zählt
einmal. Fehlt ein zulässiges Modell in einem Teildurchgang, zählt die
Vorhersage als fehlend. Die ausgegebene Kurve bleibt auf den Anpassungsdaten
trainiert. Alle Teildurchgänge teilen dieselbe Zeitgrenze.

Als zusätzlicher Kandidat kombiniert die gemischte Tabelle die lineare
Interpolation und die Parabel zu gleichen Teilen. Sie speichert pro Intervall
vier Teilintervalle mit linearer Interpolation, höchstens 253 Stützstellen.
Die physikalischen Prüfungen und der Firmware-Export verwenden diese
Tabellenwerte. Eine größere Tabelle benötigt mehr Gerätespeicher.

`crossValidated` kennzeichnet einen vollständigen Durchgang. Dann enthält
`validation` je gültigem Modell die gemeinsamen Fehler. `selection` zeigt
weiterhin nur die separaten Auswahlfehler. Bei einem Zeitabbruch verwirft
die Auswahl unvollständige innere Ergebnisse. Die Option bleibt wegen der
[unterschiedlichen Ergebnisse je Gerät](calibration-study/README.md#kreuzvalidierung-nach-messstufe)
standardmäßig aus.

## Toleranzen und Rangfolge

Ein Wert erfüllt die Toleranz, wenn der absolute Fehler höchstens
`absolute + relative × |Referenzwert|` beträgt. Beim obigen Beispiel
entspricht das für −20 °C genau 0,3 °C und für 0 °C genau 0,1 °C.
Bei rein relativer Toleranz verlangt ein Referenzwert von null eine exakte
Vorhersage. Für die gewichtete Anpassung allein erhält ein verschwindendes
Band ein Tausendstel des kleinsten positiven Bands, damit die Division
definiert bleibt. Die anschließende Prüfung behält die exakte Nullgrenze.
Sind beide Einstellungen null, ist der Toleranzvergleich ausgeschaltet.

Unter den zugelassenen Modellen bevorzugt die Auswahl zuerst vollständige
Prognosen, dann weniger Fehler bei Bandbreite null und weniger
Toleranzüberschreitungen insgesamt. Danach entscheidet der quadratische
Mittelwert der absoluten Fehler geteilt durch die jeweilige Bandbreite
(RMSE der einzeln normierten Fehler). Ohne Toleranzen oder bei undefinierter
Normierung dient der RMSE in der Zieleinheit als Vergleich. Der größte
absolute Fehler entscheidet bei gleichem Ergebnis.

Bei praktisch gleichen Ergebnissen hat die kürzere Kennlinie Vorrang. Die
Größe zählt Polynomkoeffizienten oder beide Zahlen je Tabellenpunkt, bei
logarithmischer Interpolation zuzüglich eins. Die Gleichheitsschwelle beträgt
10⁻¹² der Spannweite der mittleren Anpassungswerte. Bei normierten Fehlern
wird diese Schwelle durch das größte Band der Mittelwerte geteilt und auf
höchstens 10⁻¹² begrenzt. Die Wahl bleibt auch bei Überschreitungen möglich.
Entscheidend für die Freigabe ist die unabhängige Prüfung einschließlich
Darstellungsfehlern auf der Zielhardware.

## Physikalische Bedingungen und nächste Messung

Die automatische Richtung verlangt eine durchgehend nicht fallende oder
nicht steigende Folge der mittleren Anpassungswerte. Bei einem Richtungswechsel
bleibt die Richtung frei. Bekannte physikalische Grenzen lassen sich explizit
vorgeben. Für Tabellen genügen die Knoten und die monotone Interpolation jeder
Strecke. Bei Parabeln prüft der Kern außerdem den inneren Scheitel und die
Ableitung an beiden Rändern. Numerische Rundung auf der Zielplattform ist
gesondert zu prüfen. Die Funktion extrapoliert nie.

Für bis zu drei Vorschläge prüft das Labor die Mitte jeder noch offenen
Lücke zwischen Anpassungs- und Auswahleingaben. Große Lücken und
unterschiedliche Vorhersagen erhöhen den Wert eines Vorschlags. Der Score
ist die Quadratwurzel des relativen Lückenanteils mal
`1 + Streuung / (Streuung + Maßstab)`. Streuung bezeichnet die Spannweite
der Prognosen aller gültigen Kandidaten. Als Maßstab dient das Toleranzband
der gewählten Prognose, ersatzweise die Spannweite der mittleren
Anpassungswerte. Bei identischen Prognosen entscheidet nur die Lücke. Diese
Vorschläge setzen voraus, dass die Eingaben am Prüfstand erreichbar sind.

## Lokale Verwendung und Tests

Im Verzeichnis `browser/formellabor` prüft `node calibration_test.js` unter
anderem die Bereichsgrenzen, die Trennung von Anpassung und Auswahl,
Wiederholungen, starke Grundwerte, sehr kleine Signale und die Nullwertregel.
Ein minimales Beispiel für Node.js folgt.

```js
const lab = require('./calibration.js');
const options = {absolute:0.1, relative:0.01, monotone:'up'};
const run = lab.train([[0,1],[1,3],[3,7]], [[2,5]], options);
if (run.selected >= 0) {
  const model = run.models[run.selected];
  console.log(model.id, lab.evaluate(model, 1.5));
  console.log(lab.metrics(model, [[1.5,4.1]], options));
  console.log(run.next, run.warnings);
}
```

- `train(fit, selection, options)` akzeptiert je Liste bis zu 1.024 Zahlenpaare
  mit Beträgen bis 10¹⁰⁰ und mindestens zwei verschiedenen Anpassungseingaben.
  `selected` ist der Index in `models` oder −1, falls alle Kandidaten ausscheiden.
  `valid` bezeichnet die Zulassung unter den Modell- und Bereichsvorgaben.
  Auch ausgeschlossene Kandidaten können für den Methodenvergleich vorliegen.
- `allowed` ist eine optionale Teilmenge von `LabCalibration.ids`.
  `monotone` unterstützt `auto`, `up`, `down` und `none`.
  `positive: true` verlangt nichtnegative Ausgaben. `minY` und `maxY`
  legen inklusive Grenzen fest.
- `cpuMillis` setzt eine kooperativ geprüfte Zeitgrenze zwischen 1 und
  2.000 ms, standardmäßig 1.500 ms. Grundmodelle, eine begonnene Rechnung
  und die abschließende Bewertung können die Grenze überschreiten.
  `timedOut` macht solche Durchläufe erkennbar.
- `evaluate(model, x)` liefert außerhalb des Anpassungsbereichs `NaN`.
  `metrics` zählt diese Fälle unter `missing` und berechnet die Fehler nur
  für die `n` gültigen Prognosen. `violations` zählt Überschreitungen,
  `zeroMisses` davon die Fehler bei Bandbreite null. `worst` und
  `normalized` bezeichnen Maximum und RMSE der normierten Fehler.
  Undefinierte Maßzahlen sind `null`.
