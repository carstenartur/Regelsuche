# Gemeinsame Koeffizienten aus Messdaten erkennen

Bei gleichbleibender numerischer Trefferzahl erhöht die Suche nach Beziehungen zwischen Koeffizienten die Zahl algebraisch bestätigter Transform-Formeln im LLM-SRBench-Hauptlauf von **18 auf 39**. Unter den 39 sind **15 Identitäten einschließlich des Vorfaktors**. Der bisherige Stand erreichte ausschließlich Proportionalität. Die sparsame Auswahl steigt von 22 auf 43 bestätigte Formeln, darunter 20 Identitäten. In allen vier Trainingsziehungen bleiben für beide Auswahlregeln sämtliche zuvor bestätigten Formeln erhalten.

## Gleiche Aufgaben, unterschiedliche Erfolgskriterien

Die Studie übernimmt den [Datenstand und das Protokoll des ersten Versuchs](scientific-equation-discovery.md#benchmarkprotokoll). Verglichen wird mit der [bisherigen additiven und rationalen Suche](sparse-equation-discovery.md) auf identischen Trainingspunkten und identischen äußeren Testdaten. Die Java-Suche sieht ausschließlich Eingangsgrößen und Zielwerte des Anpassungsteils. Die Auswahl aller 240 Aufgaben wird vor dem Laden der externen Testdaten eingefroren.

Für einen numerischen Treffer darf kein einzelner Testpunkt mehr als zehn Prozent relativen Fehler aufweisen. Null muss exakt getroffen werden. Zur algebraischen Kontrolle vergleicht ein separater Prüfer die ausgegebene Formel mit der Referenz. Zur Spalte „bestätigt“ zählt ein unter den geprüften Vorzeichenannahmen konstanter, endlicher und von null verschiedener Quotient. Ein Quotient von exakt eins ergibt eine Identität. Der Prüfer behandelt alle gedruckten Dezimalzahlen als exakt, berücksichtigt nur numerisch erfolgreiche Transform-Aufgaben und verwendet 20 Sekunden pro Formel. Die ICML-Veröffentlichung verwendet einen anderen symbolischen Bewerter.

| Ziehung | Standardauswahl bestätigt, vorher → jetzt | Davon jetzt Identitäten | Sparsame Auswahl bestätigt, vorher → jetzt | Davon jetzt Identitäten | Numerisch Transform, vorher → jetzt | Synth beide Bereiche, vorher → jetzt |
|---|---:|---:|---:|---:|---:|---:|
| 41871 | 18 → **39** | **15** | 22 → **43** | **20** | 57 → 57 | 71 → 71 |
| 121 | 18 → 37 | 16 | 24 → 42 | 22 | 56 → 56 | 68 → 65 |
| 2025 | 25 → 44 | 17 | 28 → 46 | 22 | 57 → 57 | 67 → 68 |
| 777 | 22 → 43 | 15 | 29 → 49 | 20 | 57 → 57 | 64 → 67 |

Die 39 bestätigten Transform-Aufgaben im Hauptlauf entstammen 26 verschiedenen Ausgangsgleichungen, zuvor waren es 15. Die 15 Identitäten betreffen zehn Ausgangsgleichungen. Für die sparsame Auswahl verteilen sich die 43 Bestätigungen auf 28 Ausgangsgleichungen und die 20 Identitäten auf zwölf. Die vier Ziehungen verwenden dieselben externen Testpunkte. Eine unabhängige Prüfung hat für die vier Läufe 8.928.572 einzelne Vorhersagen erneut ausgewertet und die Entscheidungen über die 1.476 Testbereiche nachgerechnet. [Alle ausgewählten Formeln, algebraische Einstufungen und numerischen Einzelwerte des Hauptlaufs](scientific-equation-discovery/coefficient-results.tsv) · [Zugewinne, Verluste und erhaltene Treffer über vier Ziehungen](scientific-equation-discovery/coefficient-seeds.tsv)

Im Hauptlauf bestehen weiterhin 128 von 240 Aufgaben das gemeinsame Kriterium aus Transform-ID und Synth-ID∩OOD. Innerhalb des Synth-Bereichs bleiben es 80 von 129, außerhalb sinkt die Trefferzahl von 90 auf 89. Auf beiden Bereichen kommen die Reaktionsaufgabe `crk8` sowie die Oszillatoren `po2` und `po25` hinzu. Weg fallen `bpg20`, `crk14` und `po17`. Bei den Oszillatoren bestehen jetzt 21 von 44 beide Bereiche, zuvor waren es 20. In den drei weiteren Ziehungen bestehen ebenfalls jeweils 21 Oszillatoraufgaben beide Bereiche.

## Wie Regelsuche die Hypothese prüft

- Für eine additive Formel sucht der Kern kleine vorzeichenbehaftete Verhältnisse zwischen frei geschätzten Koeffizienten. Bei einem Verhältnis nahe 2 kann beispielsweise ein gemeinsamer Parameter beide Terme als $a(f_1+2f_2)$ beschreiben. Mehrere unabhängige Gruppen sind möglich. Zähler und Nenner der vorgeschlagenen Verhältnisse sind im Betrag auf zwölf begrenzt. Das additive Verfahren prüft Verhältnisse innerhalb einer relativen Abweichung von 0,5 %. Es passt die Gruppenamplituden und gegebenenfalls den Achsenabschnitt neu an. Ein auf null gesetzter Achsenabschnitt ist eine eigene Einschränkung.
- Bei Quotienten und ihren Quadratwurzeln transformiert der Kern die Polynome zunächst aus der internen Skalierung in die übergebenen Messkoordinaten. Er prüft die Bindung nur, wenn die umgerechnete Form im Raum des frei angepassten Modells darstellbar ist. Gruppen in Zähler und Nenner werden gemeinsam neu angepasst. Ein einfacher rationaler Gesamtfaktor wird ebenfalls als Hypothese geprüft. Ein Kandidat mit undefinierten Vorhersagen auf einer Validierungsmenge scheidet aus der Rangliste aus.
- Zu jeder auswertbaren Paarung liefert das SDK die freie Ausgangsformel, die eingeschränkte Formel, die Zahl ihrer frei geschätzten Parameter und die Fehler beider Modelle. Je Validierungsmenge vergleicht es die quadrierten Fehler **paarweise auf denselben Punkten**. Die eingeschränkte Formel erfüllt das Kriterium, wenn ihre mittlere Fehlerzunahme einen geschätzten Standardfehler der Differenzen nicht übersteigt. Die Rangfolge der normalen Suche folgt weiterhin dem komplexitätsgewichteten Fehler. Eine von der Rangfolge bevorzugte Formel kann daher den zusätzlichen Paarvergleich verfehlen. Die Paarprüfung ist eine beschreibende Auswahlhilfe. Besonders bei korrelierten Messreihen und vielen geprüften Beziehungen bedarf die Deutung weiterer Daten.

Die Koeffizientenverhältnisse beziehen sich auf die verwendeten Maßeinheiten. Über alle vier Ziehungen enthält die exportierte Evidenz 62.188 Paare mit validierbaren Vorhersagen beider Modelle. In jedem Paar hat die eingeschränkte Alternative mindestens einen freien Parameter weniger. Mehrere Suchpfade können dieselbe algebraische Beziehung vorschlagen. Das Erzeugen und Prüfen dieser Alternativen kostet Rechenzeit. Bei einem lokalen Lauf mit Java 25 über die 240 bereits im Speicher vorliegenden Trainingsmatrizen stieg die Anzahl rangierter Kandidaten von 23.139 auf 39.070. Der Median aus drei Durchläufen nach einem Warmlauf lag bei rund 4,45 gegenüber 7,99 Sekunden. Zeiten hängen von Rechner und Laufbedingungen ab. [SDK-Aufruf und Auswertung](../java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen)

## Zwei nachvollziehbare Fälle

**Transform `II.37.1_0_0`.** Das frei verschobene Potenzprodukt des Vorgängers enthielt im Nenner $x_2+1{,}0000000918$ und einen Gesamtfaktor von rund $1{,}0000000299$. Es bestand den numerischen Test bereits. Die neue reguläre Auswahl gibt $x_0/(x_1x_2+x_1)$ aus. Durch Ausklammern von $x_1$ erhält man exakt $x_0/[x_1(x_2+1)]$. Der normierte quadratische Testfehler beträgt rund $4{,}98\cdot10^{-15}$. Der algebraische Prüfer bestätigt die Identität einschließlich des Vorfaktors.

**Oszillator `po3`.** Aus dem zuvor gewählten freien Modell mit vier Parametern leitet der Kern im Hauptlauf unter anderem das Modell mit zwei Parametern

$$
\widehat{\dot v}(t,v)=0{,}106256918\sin(t)-0{,}484397012\,[\sin(v)+2v]
$$

ab. Die Referenz hat die Struktur $F_0\sin(t)-\beta[\sin(v)+2v]$. Die Werte in der Anzeige sind gerundet. Für die volle Java-Formel liegt der maximale relative Fehler an 500 äußeren Testpunkten bei rund **0,0512 %**, beim früheren freien Modell bei **0,0556 %**. Im paarweisen Vergleich mit diesem freien Modell erfüllt die Zweiparameterform im Hauptlauf das Randkriterium. Im Inneren verfehlt sie das Kriterium knapp. Dieselbe Bindung mit zusätzlich geschätztem Achsenabschnitt von rund $-1{,}1\cdot10^{-9}$ besteht im Hauptlauf beide Paarvergleiche. Als Standardsieger wählt Regelsuche eine Formel ohne Achsenabschnitt mit weiterhin unabhängigen Dämpfungskoeffizienten. Die sparsame Auswahl liefert im Hauptlauf die gebundene Zweiparameterform. Das gilt auch für die Ziehungen 121 und 2025. Bei 121 gewinnt sie zugleich die Standardauswahl. Damit lassen sich Vorschlag, Validierung und automatische Auswahl getrennt nachprüfen.

## Vierzehn vorab festgelegte Kontrollfunktionen

Der zusätzliche Test enthält neun Gesetze mit vorgegebenen Koeffizientenbeziehungen und fünf Gegenbeispiele mit unabhängigen Parametern oder täuschend ähnlichen Verhältnissen. Funktionsfamilien, Messpunkte, Rauschbedingungen und Kriterien wurden vor der Auswertung des erweiterten Kerns festgelegt. Beide Suchstände bestehen bei allen 14 Gesetzen die numerischen Tests in beiden Testbereichen.

Die Standardauswahl erkennt nun bei **3 von 9** positiven Funktionen die vollständige verlangte Struktur, die sparsame Auswahl bei **5 von 9**, zuvor jeweils bei keiner. Bei allen neun findet sich eine strukturell richtige eingeschränkte Formel unter den Kandidaten, die den Paarvergleich mit ihrer jeweiligen freien Ausgangsformel auf beiden Validierungsmengen bestehen. Das gilt auch für die vier rationalen Kontrollfunktionen. Deren vollständige Beziehungen werden in diesem Test von keiner der beiden automatischen Auswahlen gewählt. Unter den fünf negativen Kontrollen findet der unabhängige Strukturprüfer keine der vorab bezeichneten falschen Bindungen bei einer ausgewählten oder beidseitig kompatiblen Formel. Der Test untersucht diese konkreten Kontrollen. [Ausgewählte Formeln und Prüfergebnisse](scientific-equation-discovery/coefficient-transfer.tsv) · [Funktionen und SDK-Aufruf](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificCoefficientTransferTest.java) · [Unabhängiger algebraischer Prüfer](../../scripts/audit-scientific-coefficient-transfer.py)

Für genau ein solches Paar lässt sich jetzt prüfen, welche erreichbare Messung die Vorhersagen bei einer gegebenen Gerätegenauigkeit trennen könnte. [Messplanung und Nachprüfung des Oszillators `po3`](coefficient-measurements.md)

## Reproduktion

Der [Maven-Aufruf für die 240 Aufgaben und der symbolische Prüfer](scientific-equation-discovery.md#reproduktion) verwenden den gleichen vorbereiteten Datenstand. Der neue Java-Lauf exportiert zusätzlich `coefficient-comparisons.tsv` mit beiden Formeln, Fehlern, Parameterzahlen und den zwei Validierungsentscheidungen. Die Auswahl `sparse_unrestricted` verwendet die bisherigen Kandidaten. Die Varianten `without_linked_additive` und `without_linked_rational` lassen jeweils eine Erweiterung weg.

Für die 14 Kontrollfunktionen ist kein Benchmarkdownload nötig. Das Beispiel verwendet die im Benchmarkprotokoll genannten Python-Abhängigkeiten für die unabhängige Strukturprüfung.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificCoefficientTransferTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DscientificCoefficientTransferOutput="$PWD/target/coefficient-panel.tsv"
python scripts/audit-scientific-coefficient-transfer.py \
  --predictions target/coefficient-panel.tsv \
  --comparisons target/coefficient-panel.tsv.comparisons.tsv \
  --output target/coefficient-panel-audit.tsv
```
