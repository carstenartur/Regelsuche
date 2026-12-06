# Eine selbst gelernte Gleichung als Ausgangspunkt für ihre nächste Korrektur

Bei einer neuen Messreihe kann ein bisher gelerntes Gesetz nur einen Teil der
Antwort erklären. Vor der Änderung prüfte das SDK den bisherigen Ausdruck und
seine affine Nachkalibrierung. Für die anschließende Residualsuche musste der
Ausdruck sich zunächst gegen frisch angepasste Modelle an den neuen Daten
durchsetzen. Jetzt zählt der frühere SDK-Gewinner bei eingeschalteter
Residualsuche ausdrücklich zu deren Ausgangsmodellen. Eine Korrektur muss sich
weiterhin auf den beiden zurückgehaltenen Teilen der neuen Messreihe bewähren.
Die übrigen Modelle konkurrieren weiterhin um dieselbe Auswahl.

## Übertragung auf neue Familien

Das [vorher festgeschriebene Protokoll](protocol.md), Git-Commit
`45a7e17418d6cd364f54375fa11a9883a574cfe4`, bestimmt eine andere Quellfamilie, neue Zielgesetze und neue
Seeds als im [ersten Versuch](../learned-equation-transfer/README.md).
Aus 240 numerischen Beobachtungen gewinnt das SDK je Seed selbst die
Beziehung $g=a x y+\sin(z)$. Die drei Werte von $a$ sind verschieden.
Aus 36 neuen Messungen wählt jeder Arm genau ein Modell. Erfolg erfordert
höchstens 0,1 Fehler relativ zu $\max(1,|y|)$ an jedem von 512 externen
Punkten, die Hälfte davon jenseits des Trainingswürfels. Bei der Schwelle
$10^{-6}$ sind sämtliche Entscheidungen gleich. Die Zahlen zählen die
bestandenen von jeweils drei Ziehungen.

| Antwort der neuen Messung | Standard | Residualsuche ohne Wissen | Erworbene Formel, vorher | Erworbene Formel, nachher |
|---|---:|---:|---:|---:|
| Linearer Drift $g+0.55y$ | 0 | 0 | 0 | 3 |
| Quadratischer Hintergrund $g-0.4x^2$ | 0 | 0 | 0 | 3 |
| Rationale Störung $g+0.25z/(2.9+y)$ | 0 | 0 | 0 | 0 |
| Sättigung $\tanh(g)$ | 0 | 0 | 0 | 0 |
| **Vier neue Zielfamilien** | **0/12** | **0/12** | **0/12** | **6/12** |
| Neukalibrierung | 3 | 3 | 3 | 3 |
| Anderes unabhängiges Gesetz | 3 | 3 | 3 | 3 |
| Unabhängiges Rauschen | 0 | 0 | 0 | 0 |

Auf den sechs neu bestandenen Aufgaben beträgt der größte skalierte Fehler
auf beiden Testbereichen zusammen $4.68\times10^{-15}$. Bei festem Standard
und fester Residualsuche sind sämtliche Vorhersagen vor und nach der Änderung
bitgleich. Der Lernarm gewinnt durch die Kombination aus einer wirklich
erworbenen Teilform und einem handgeschriebenen allgemeinen Korrekturverfahren.
Die Auswahl der einen früheren Messreihe ist vorgegeben. Für die rationale
Störung und die Sättigung wählt auch der Lernarm kein hinreichendes Modell.

Je Arm und Seed gelten die gleichen Grenzen von acht SDK-Aufrufen, 45 Sekunden
Prozess-CPU und 180 Sekunden Wandzeit. Alle neun JVMs beider Läufe beenden den
Versuch innerhalb ihrer Grenzen. Über drei Seeds summiert beträgt die
Prozess-CPU nach der Änderung 3,15 s für die Basis, 3,45 s mit Residualsuche
und 4,41 s mit Wissen einschließlich Erwerb. Im früheren Lauf auf denselben
Daten fielen 3,01 s, 3,64 s und 4,38 s an. Die sechs zusätzlichen Lösungen
belegen damit einen Vorhersagegewinn auf zwei der vier neuen Konstruktionsfamilien.
Der Lernarm benötigte insgesamt mehr CPU-Zeit als die festen Kontrollen.
Die kontrollierten numerischen Beobachtungen ersetzen keine Messkampagne mit
unbekannter Physik.

## Nachrechnung

Die [Vorher-Ergebnisse](before.tsv) und [Nachher-Ergebnisse](after.tsv) enthalten
Ausdrücke, getrennte Erwerbs- und Anfragezeiten, Status und Vorhersage-Hashes.
Die Prüfpunkte, Zielwerte und alle drei Vorhersagen je Punkt stehen für
[vorher](before-observations.tsv.gz) und [nachher](after-observations.tsv.gz)
zur Verfügung. Die Grenze aus dem Protokoll wird im Java-Beobachter auf den
gesamten Prozess angewendet. Der unabhängige Python-Prüfer reproduziert aus den
veröffentlichten Koordinaten und den registrierten Seeds alle Zielwerte,
Vorhersage-Hashes, maximalen Fehler und Bestehensentscheidungen. In jedem Lauf
sind das 63 Zielentscheidungen an 10.752 unterschiedlichen Prüfpunkten.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificPriorTransferTest,ScientificLearnedTransferTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DlearnedTransferPanel=FOLLOW_UP \
  -DlearnedTransferOutput="$PWD/target/learned-residual.tsv"
python3 scripts/verify-learned-equation-transfer.py \
  target/learned-residual.tsv target/learned-residual.tsv.points.tsv.gz
```

Der kleine SDK-Test vergleicht die beiden öffentlichen Zugänge zu demselben
früher entdeckten Gesetz unmittelbar. Beim alten Anschluss verfehlt seine
ausgewählte Formel mit `withPrior` an einem äußeren Messpunkt den Wert 4,1795
und sagt 4,2575 voraus. Die explizite Modellverfeinerung bestand schon dort.
Mit dem Anschluss bestehen beide Wege auf allen 256 äußeren Punkten.

Um die ursprüngliche Vergleichsseite auch nach späteren SDK-Änderungen
auszuführen, kann man den Studienläufer aus diesem Commit in einen separaten
Checkout von `2812dd815e829fc5335f18d47d9e4f725b2ac8d6` übernehmen und dort nur `ScientificLearnedTransferTest`
mit denselben Optionen starten. Der alte Produktcode enthält alle dafür
erforderlichen öffentlichen SDK-Einstiege.
