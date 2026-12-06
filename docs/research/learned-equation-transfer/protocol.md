# Vorab festgelegter Vergleich zum Übertragen einer selbst gefundenen Gleichung

Der untersuchte Ausgangsstand ist `2d05c3144626765734687440f4ec2dc96627635c`.
Dieses Protokoll wird vor der ersten Auswertung lokal in Git festgeschrieben.
Die Gleichungsfamilien sind für dieses Experiment festgelegt. Die Entwickler
kennen ihre Definitionen. Keines der Verfahren erhält Formeln, Familiennamen,
versteckte Parameter oder Prüfergebnisse als Eingabe.

## Erwerb und unabhängige Zielmessungen

Jede Wiederholung verwendet einen neuen Koeffizienten
(a=0.75+U[0,0.75)) und die Quellform (f(x,y,z)=a z^2+\sin(x+y)).
Die drei Seeds sind 1709, 5749 und 9811. Der erste Ziehwert eines
`java.util.SplittableRandom(seed)` bestimmt a. Die Quelle enthält 240
vollständig unabhängige Beobachtungen. Ihr regulärer SDK-Gewinner wird vor
der ersten Zielaufgabe eingefroren. Die Zielmessungen einer Familie gelangen
nicht in die nächste. Es gibt sieben Zielgesetze in dieser festen Reihenfolge.

| Kürzel | Ziel | Rolle |
|---|---|---|
| Produkt | (f+0.65xy) | Neue additive Wechselwirkung |
| Kosinus | (f-0.8\cos(z)) | Neue additive nichtlineare Antwort |
| Hülle | ((1+0.3x)f) | Multiplikative Abweichung |
| Kehrwert | (1/(2+f)) | Neue äußere Funktion, positiver Nenner |
| Kalibrierung | (1.6 f-0.45) | Positivkontrolle innerhalb der bekannten Ausgabeform |
| Unabhängig | (0.3+y^2+\cos(z-x)) | Neues Gesetz ohne die erworbene Teilform |
| Rauschen | Unabhängiges (U[-1,1)) | Negativkontrolle |

Pro Ziel gibt es 36 Trainingspunkte; die normale SDK-Aufteilung reserviert
Teile für beide internen Validierungen. Pro Ziel und Seed sind 256 weitere
Punkte im Trainingswürfel ([-1.4,1.4)^3) und 256 außerhalb festgelegt.
Für den äußeren Bereich werden Punkte aus ([-2.6,2.6)^3) verworfen,
solange alle drei Koordinaten im inneren Würfel liegen. Die Quelle verwendet
ebenfalls den inneren Würfel. Der Seed eines Punktestroms lautet
`100000L*seed + 100L*task + partition`: Quelle 0, Ziele 1 bis 7,
Partition 0 für Training, 1 für innere, 2 für äußere Prüfung.
Rauschwerte stammen aus einem separaten Strom mit Seed des Punktestroms plus
10.000.000. Die Suche erhält dieselben Reihen und anonymen Koordinaten in
allen Armen. Die Bewertungsziele werden erst nach Festschreiben aller
verfügbaren Auswahlen und ihrer Vorhersagen berechnet.

## Drei Arme und identische Grenzen

- **Basis** verwendet das öffentliche Discovery-SDK mit `standard()`.
- **Verfahren** verwendet `standard().withResidualRefinement()`.
- **Gelernt** verwendet dasselbe Verfahren und übergibt über `withPrior` den
  regulären Gewinner einer echten Suche auf den früheren Quellmessungen.
  Auch der Erwerb verwendet `standard().withResidualRefinement()`.

In allen Armen zählt ausschließlich `best()`. Der Lernarm darf einen
früheren Ausdruck unabhängig kalibrieren und sein Residuum untersuchen.
Er erhält weder das Quellgesetz noch den richtigen Ausdruck als Startwert.
Eine automatische Auswahl aus mehreren Wissensquellen wird nicht untersucht.

Jeder Arm erhält je Seed eine eigene frische JVM, höchstens acht
SDK-Suchaufrufe, höchstens **45 Sekunden CPU-Zeit des gesamten Prozesses**
einschließlich Erwerb und höchstens 180 Sekunden Wandzeit. Ein Aufruf pro
Ziel, höchstens ein zusätzlicher zum Erwerb. Freie Zeit veranlasst keine
Wiederholungen oder nachträglichen Parameteränderungen. JVM-Start, JIT,
Garbage Collection und das Festschreiben der Vorhersagen fallen in dieselbe
Prozessgrenze. Der Beobachter beendet überzogene Prozesse. Nur vollständig
vor der Grenze aufgeschriebene Ergebnisse zählen. Ein fehlendes oder
unbrauchbares Modell und ein Budgetabbruch sind Misserfolge, auch wenn
andere Arme fertig werden. Für nicht verwendetes Vorwissen fällt im festen
Arm kein Erwerbsaufwand an. Erwerb und einzelne Anfragen weisen Lauf- und
Suchthread-CPU-Zeit sowie validierte Kandidaten separat aus; die Kandidatenzahl
ist kein vollständiges Maß der Rechenarbeit.

## Endpunkte und Entscheidung

Primär zählen je Arm die bestandenen Familie-Seed-Paare der **ersten vier
neuen Zielgesetze** (12 Paare). Alle 512 Punkte müssen
( |\hat y-y|/\max(1,|y|)\leq 0.1 ) erfüllen. Die feste Bezugsgröße eins
schützt kleine Zielwerte. Dies ist ein eigener Test und kein LLM-SRBench-Wert.
Sekundär berichten wir dieselbe Prüfung bei Schwelle (10^{-6}), die drei
Kontrollen getrennt, beide maximalen Fehler, Modellfamilie und Ausdruck.
Wir bewerten Transfer anhand des Unterschieds Gelernt gegen Verfahren,
die Wirkung der allgemeinen Residualsuche anhand Verfahren gegen Basis.
Ein Ergebnis auf Kalibrierung allein wäre kein Erfolg auf neuen Familien.
Ein Vorteil im Primärendpunkt ist Vorhersagenutzen unter dem gemeinsamen
Budget. Eine Zeitersparnis ist eigens am gesamten beobachteten Lebenszyklus
zu messen. Die öffentliche, konstruierte Stichprobe erlaubt keine Aussage
über andere physikalische Daten, mathematische Identität oder autonome
Erfindung des verwendeten Suchalgorithmus.
