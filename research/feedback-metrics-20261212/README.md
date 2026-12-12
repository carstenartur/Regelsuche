# Skalenfeste Fehlerbewertung für Feedbackmodelle

## Hypothese und reproduzierter Defekt

Die bisherige Validierung summierte unskalierte Fehlerquadrate. Ein endlicher
Fehler um `1e200` wurde dadurch unendlich; ein Fehler um `1e-200` wurde null.
Damit konnte die Modellwahl entweder sämtliche Kandidaten verwerfen oder einen
unvollkommenen Fit als fehlerfrei bewerten. Die beiden neuen öffentlichen
`selectFitted`-Regressionen scheitern am Ausgangsstand `bed4f9a`:
[ursprünglicher Fehlerlauf](feedback-metrics-red.log).

## Umsetzung im wiederverwendbaren Kern

`numeric.RootMeanSquareError.compute(observed, predicted, fromIndex)` bewertet
einen gemeinsamen, nichtleeren Suffix in den ursprünglichen Antwort-Einheiten.
Beide Feedback-Auswahlpfade verwenden denselben Kernbaustein. Ein ausgeschlossener
Warm-up-Präfix wird nicht bewertet; die Eingabearrays werden nicht verändert.

Die Normierung richtet sich nach dem größten **Restfehler**, nicht nach der
Antwortamplitude. Eine sehr große exakt vorhergesagte Beobachtung kann daher
einen unabhängigen winzigen Restfehler nicht auslöschen. Ein überlaufender
Einzelunterschied wird vor der Subtraktion halbiert; der RMS kann trotzdem
endlich sein, wenn genügend weitere Werte vorhanden sind. Die normierte
Quadratsumme verwendet kompensierte Addition. Nichtendliche bewertete Eingaben
und tatsächlich nicht darstellbare Gesamtergebnisse bleiben unendlich.

Ein unabhängiges Review fand einen weiteren Grenzfall: Die Wiederherstellung
der Skala konnte unmittelbar unter `Double.MAX_VALUE` irrtümlich zu Infinity
runden. Der [separate rote Reviewtest](feedback-metrics-review-red.log) hält dies
fest. Ergebnisse in der oberen Hälfte des Double-Wertebereichs verwenden jetzt
eine exakte Dezimal-Quadratsumme der binären Eingabewerte und einen exakten
Vergleich mit der Überlauf-Rundungsgrenze. Erst danach wird die Wurzel mit 80
Dezimalstellen ausgewertet. Das ist keine pauschale Begrenzung auf MAX_VALUE;
ein tatsächlich überlaufendes Ergebnis bleibt Infinity.

## Befunde und Grenzen

- [27 gezielte Java-Tests](feedback-metrics-review-green.log) bestehen mit Java
  25 und strikter Compilerprüfung: acht Numerikkontrollen, zwei Skalenregressionen,
  sieben Auswahltests und zehn Nachoptimierungstests; keine Auslassung.
- Das [unabhängige 84-Fälle-Review](independent-review/README.md) prüft benachbarte
  Eingabebits an der Überlaufgrenze gegen einen Dezimal-Oracle mit 1.200 Stellen.
  Alle 84 Endlichkeitsentscheidungen stimmen überein. Acht endliche Ergebnisse
  unterscheiden sich um genau ein ULP; diese Abweichungen bleiben dokumentiert.
  Eine allgemein korrekt gerundete RMSE-Funktion wird ausdrücklich nicht behauptet.
- Eine reine [Silverbox-Trainingswiederholung](feedback-metrics-silverbox.log)
  erhält beide Modellstrukturen, die Auswahlentscheidung und alle gespeicherten
  Präfix-/Vollfit-Koeffizienten bytegleich. Die [Vergleichstabelle](feedback-metrics-silverbox-comparison.json)
  enthält nur Validierungs-Rundungsunterschiede bis `9.77e-15` mV.
  Dieser Lauf erfolgte vor dem ausschließlich im extremen Zahlenbereich aktiven
  Review-Fallback. Der unveränderte gewöhnliche Rechenpfad liegt weit darunter.
- Es wurde dafür kein offizieller Test erneut zur Auswahl oder Anpassung benutzt.
  Die eingefrorenen Silverbox-Modelle und ihre früheren Quellenbindungen bleiben
  historische Belege. Dies ist eine numerische Korrektur, kein neuer Wettbewerbswert.

Der normale Ablauf benötigt zwei lineare Durchgänge und konstanten Zusatzspeicher.
Der seltene Grenzpfad ist wegen der exakten Dezimalrechnung teurer. Die vorhandenen
Algorithmen behalten ihre eigenen Stichproben- und Ressourcenbegrenzungen.

## Reproduktion

Aus dem Repository mit Java 25 und Maven:

```sh
mvn -B -ntp -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=RootMeanSquareErrorTest,FeedbackValidationScaleTest,PolynomialFeedbackSelectionTest,PolynomialFeedbackRefinementTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Das unabhängige Review hat seinen eigenen quellgebundenen Runner. Verwende ein
neues Ausgabeverzeichnis; vorhandene Rohbelege werden nicht überschrieben.
Quell- und Artefakthashes stehen in `manifest.json`; das unveränderte Reviewarchiv
hat zusätzlich sein eigenes Manifest, einschließlich seiner zwei kleinen
kompilierten Prüfklassen.
