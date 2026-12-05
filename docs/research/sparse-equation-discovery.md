# Weitere Gleichungen aus Messdaten gewinnen

Die erweiterte Regelsuche besteht im Hauptlauf **128 von 240 Aufgaben** des veröffentlichten LLM-SRBench-Datenstands. Der bisherige Java-Kern bestand 57. Bei Transform zählt der bereitgestellte Testbereich, bei den Synth-Aufgaben müssen beide Testbereiche bestehen. 72 Aufgaben kommen neu hinzu, eine früher gelöste Aufgabe geht verloren. Alle Verfahren laufen über denselben Aufruf `RegelsucheDiscovery.discoverEquations(x, y)` im Java-25-SDK.

Der [Folgeversuch mit gebundenen Koeffizienten](coefficient-relations.md) prüft die mathematische Struktur der Modelle auf denselben Aufgaben.

## Vergleich mit dem bisherigen Java-Kern

Training, Stichproben, Testpunkte, Auswahlregel und Fehlergrenze entsprechen dem [ersten Versuch](scientific-equation-discovery.md). Die Spalten mit einer einzelnen Ergänzung beginnen jeweils beim gleichen bisherigen Kern. Ein numerischer Treffer setzt an **jedem** Testpunkt höchstens zehn Prozent relativen Fehler voraus. Eine Null muss exakt vorhergesagt werden. Eine nichtendliche Vorhersage lässt den betreffenden Testbereich durchfallen.

| Verfügbare Kandidaten im Hauptlauf | Transform / 111 | Synth innen / 129 | Synth außen / 129 | Synth beide / 129 | Davon Oszillatoren / 44 |
|---|---:|---:|---:|---:|---:|
| Bisheriger Java-Kern | 41 | 18 | 49 | 16 | 0 |
| Mit elementaren Faktoren in Potenzprodukten | 45 | 20 | 50 | 18 | 0 |
| Mit additiven Modellen | 43 | 71 | 86 | 60 | 19 |
| Mit rationalen Modellen und deren Wurzeln | 55 | 56 | 70 | 50 | 2 |
| Mit allen drei Erweiterungen | **57** | **80** | **90** | **71** | **20** |

Auf Transform bleiben alle 41 früheren Treffer erhalten. Auf Synth bestehen 56 zusätzliche Aufgaben beide Bereiche. Beim Populationsmodell `bpg13` gewinnt im inneren Bereich eine Formel mit geringerem mittleren Fehler. Im äußeren Testbereich steigt ihr größter relativer Fehler von 6,26 % auf 122,68 %. Insgesamt bestehen bei Populationswachstum 11 statt 4, bei chemischen Reaktionsraten 27 statt 8, bei Materialmodellen 13 statt 4 und bei Oszillatoren 20 statt 0 Aufgaben beide Bereiche.

| Ziehung der Trainingspunkte | Transform bisher → jetzt | Synth beide bisher → jetzt | Oszillatoren beide bisher → jetzt |
|---|---:|---:|---:|
| 41871 | 41 → 57 | 16 → 71 | 0 → 20 |
| 121 | 43 → 56 | 18 → 68 | 1 → 21 |
| 2025 | 43 → 57 | 18 → 67 | 0 → 20 |
| 777 | 42 → 57 | 16 → 64 | 1 → 19 |

Die vier Ziehungen verwenden dieselben externen Testpunkte. Eine unabhängige Auswertung der 8.928.572 Vorhersagen bestätigte alle 1.476 Entscheidungen je Aufgabe und Testbereich. Die 45 nichtendlichen Werte des Hauptlaufs stammen aus zwei rationalen Modellen. Beide betroffenen Testbereiche sind als fehlgeschlagen erfasst. Eine zusätzliche Auswertung der gedruckten Formeln stimmt an allen nichtendlichen Stellen überein. Der größte endliche Unterschied, geteilt durch eins plus den Betrag der Java-Vorhersage, beträgt über vier Läufe 1,41 × 10⁻⁹ oder weniger. [Alle 240 Formeln und Einzelwerte](scientific-equation-discovery/sparse-results.tsv) · [Paarweiser Vergleich über vier Ziehungen](scientific-equation-discovery/sparse-seeds.tsv)

## Was der Kern zusätzlich lernen kann

- **Summen weniger nichtlinearer Terme.** Der Kern passt Polynome, Wechselwirkungen, trigonometrische und sättigende Funktionen gemeinsam an. Er entfernt Terme mit kleinem Beitrag und passt die verbleibenden Koeffizienten erneut an. Für eine periodische Anregung schätzt er die Kreisfrequenz zunächst auf höchstens 128 Anpassungspunkten und passt Sinus- und Kosinusanteil für die Phase an. Die Suche berücksichtigt bis zu sechs Eingangsgrößen, die Frequenzsuche bis zu vier. Ein ausgegebenes additives Modell enthält höchstens zehn ausgewählte Terme zuzüglich einer möglichen Konstanten.
- **Quotienten und Wurzeln.** Für eine Gleichung der Form $y=P(x)/Q(x)$ schätzt der Kern beide Polynome aus $P(x)-yQ(x)=0$. Er normiert den Nenner an einem Anpassungspunkt. So kann dessen konstanter Term auch null sein. Er prüft Polynomgrade bis drei innerhalb eines Budgets von 64 Regressionsspalten und passt kleine Termmengen auf allen Anpassungspunkten erneut an. Bei einheitlichem Vorzeichen prüft er auch $y=\pm\sqrt{P(x)/Q(x)}$. Der Prädiktor meldet numerisch unbestimmte Quotienten und unzulässige Wurzeln.
- **Elementare Faktoren in Potenzprodukten.** Eine einzelne Größe, Summe, Differenz, ein Produkt oder Quotient kann unter anderem in einen Sinus, Kosinus, Logarithmus oder eine Exponentialfunktion eingehen. Der Kern vergleicht solche Faktoren auf höchstens 96 Anpassungspunkten und passt die zwölf besten Strukturen auf allen Anpassungspunkten erneut an. Die Suche berücksichtigt bis zu acht Eingangsgrößen.

Alle drei Erweiterungen bekommen ausschließlich anonyme Eingangsgrößen und Zielwerte des Anpassungsteils. Die Modellwahl verwendet dieselbe innere und dieselbe Randvalidierung wie im ersten Versuch. Ein getrenntes Benchmarkprogramm friert die Auswahl aller 240 Aufgaben vor dem Laden der Testdaten ein. Die neue Suche läuft auch in Projekten, die nur das Discovery-SDK als Maven-Abhängigkeit deklarieren.

## Ein wiedergefundenes Bewegungsgesetz

Für `po3` erhält der Kern Zeit $t$ und Geschwindigkeit $v$ als zwei numerische Spalten. Er schätzt, auf vier Nachkommastellen gerundet,

$$
\hat y(t,v)=0{,}1063\sin(t)-0{,}4842\sin(v)-0{,}9690v.
$$

Die separat angepasste additive Konstante hat den Betrag $1{,}1\cdot10^{-9}$ oder weniger. Der größte relative Fehler an den 500 inneren Testpunkten beträgt 0,00425 %, an den 500 äußeren 0,0557 %. Die erst nach Abschluss der Modellauswahl geprüfte Referenz lautet $F_0\sin(t)-\beta\sin(v)-2\beta v$. Regelsuche findet die drei Terme selbst. Die zwei Dämpfungskoeffizienten schätzt sie unabhängig. Ihre exakte Bindung durch den Faktor zwei ist in der ausgegebenen Formel nicht erzwungen.

## Wie oft ist die mathematische Struktur bestätigt?

Der algebraische Prüfer vergleicht die ausgewählte Transform-Formel mit der veröffentlichten Referenz unter den beobachteten Vorzeichenannahmen. Er akzeptiert einen konstanten, von null verschiedenen globalen Vorfaktor. Er prüft ausschließlich numerisch erfolgreiche Modelle und behandelt gedruckte Dezimalzahlen als exakt. Für die Standardauswahl sinkt die Zahl der bestätigten Strukturen von **21 auf 18**, für die sparsame Auswahl von **25 auf 22**. Pro Auswahl kommen vier Bestätigungen hinzu, sieben bisherige bleiben aus. Keine der aktuellen Bestätigungen ist eine exakte Identität einschließlich des Vorfaktors. Die Zahlen sind Untergrenzen. Frei geschätzte Koeffizienten und andere numerisch gute Darstellungen können eine formale Bestätigung verhindern. Dieser Prüfer unterscheidet sich vom symbolischen Bewerter der ICML-Veröffentlichung.

## Übertragung auf zuvor festgelegte Funktionen

Ein separater Versuch legt zehn Funktionen und ihre Stichproben vor der ersten Auswertung des erweiterten Kerns fest. Jede Funktion erhält 720 Anpassungs- und Validierungspunkte sowie 700 neue Punkte in jedem der beiden Testbereiche. Für den äußeren Bereich liegt mindestens eine Eingangsgröße außerhalb des Trainingsintervalls. Der alte Kern besteht auf beiden Bereichen 0 von 10 Aufgaben, der neue **8 von 10**. Darunter sind eine Schwingung mit unbekannter Frequenz und Phase sowie Quotienten mit gemischten Termen. Einer der acht Treffer approximiert ein verschobenes Potenzgesetz durch einen Quotienten. Eine verschachtelte Schwingung und eine Funktion mit zwei gekoppelten Sättigungstermen bleiben offen. Die Serie misst Übertragbarkeit auf diese zehn festgelegten Funktionen. [Funktionen, Stichproben und Auswertung im SDK-Test](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationTransferTest.java)

## Reproduktion

Der [erste Versuchsbericht](scientific-equation-discovery.md#reproduktion) dokumentiert die fixierte Datenrevision, den Download und den vollständigen Maven-Aufruf. Mit demselben Befehl erzeugt der aktuelle Checkout zusätzlich `previous`, `previous_plus_elementary`, `previous_plus_additive` und `previous_plus_rational` als Vergleichsvarianten. `full` ist der normale SDK-Sieger. Für die algebraische Kontrolle den dokumentierten Befehl getrennt mit `--variant full` und `--variant parsimonious` ausführen. Der Transfervergleich läuft ohne Datendownload.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificEquationTransferTest -Dsurefire.failIfNoSpecifiedTests=false
```
