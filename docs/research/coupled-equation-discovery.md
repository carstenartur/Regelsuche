# Welche zusätzlichen Gesetze findet die gekoppelte Gleichungssuche?

Die Zahlen unten gehören zum beschriebenen Versuch. Den Vergleich des breiten Profils vom 6. Dezember mit der anschließenden zuschaltbaren Sucherweiterung enthält der [Bericht zur Koordinatensuche](composed-coordinate-laws.md).

`EquationSearchOptions.broadSearch()` aktiviert das breite Suchprofil im Java-Discovery-SDK. Die Vergleichskonfiguration verwendet drei parallele Vorwärtspfade, äußere Funktionen sowie stationäre und dynamische Signalanalyse. Beide erhalten dieselben anonymisierten Zahlenmatrizen. [SDK-Aufruf](../java-discovery-sdk.md#gekoppelte-messgrößen-und-implizite-potenzbeziehungen) · [Vorheriger Messstand](scientific-dynamic-harmonics.md#llm-srbench)

## Suche im mathematischen Kern

| Verfahren | Hypothese aus den Messwerten | Begrenzung und Prüfung |
|---|---|---|
| Gekoppelte Terme | Eine Summe von Polynomen, elementaren Funktionen und Produkten einer Koordinate mit einer nichtlinearen Funktion kann eine Zustandsänderung erklären. | Zwei bis vier Eingänge. Vorwärtsschritte, Reduktion von Termmengen und Austausch einzelner Glieder erzeugen Kandidaten. Die Anpassung prüft auch einen begrenzten relativen Gewichtungsansatz. |
| Implizite Potenzbeziehungen | Eine Wurzel kann in der quadrierten Zielgröße eine kurze Summe von Potenzprodukten ergeben. | Bis zu sechs Eingänge. Der Fit bestimmt den Vorzeichenzweig, prüft bis zu vier Laurent-Terme und vergleicht Kombinationen aus bis zu drei Achsen- und Quotientenquadraten. Die Validierung erfolgt nach der Rücktransformation. |
| Zwei Potenzprodukte | Viele umgestellte Gesetze lassen sich als $y=A+B$ oder $1/y=A+B$ mit zwei Potenzprodukten $A,B$ schreiben. | Zwei bis acht Eingänge. Aus logarithmierten Beträgen werden mögliche Exponentenrichtungen geschätzt. Bis zu 144 Punkte und 48 gedämpfte Gauss–Newton-Schritte liefern Vorschläge für ganzzahlige Exponenten bis zum Betrag vier. Die beiden Koeffizienten werden anschließend auf allen Anpassungspunkten per QR-Zerlegung neu geschätzt. Der Start in logarithmierten Koordinaten benötigt von null verschiedene Eingaben und erlaubt höchstens eine vorzeichenwechselnde Koordinate. |
| Gemeinsamer Faktor | Für zwei Messgrößen kann die Zielgröße die Form $y=x_j h(x_i)$ haben. Der Quotient kann eine Wachstumsrate oder eine Schwingung mit unbekannter Frequenz zeigen. | Unter höchstens sechs Eingängen werden die zwei glattesten brauchbaren Koordinatenpaare profiliert. Nullmultiplikatoren mit Nullantwort tragen keine Information über $h$ bei. Eine Nichtnullantwort an dieser Stelle verwirft das Paar. |
| Einfache Exponenten | Durch Messrundung kann die frei angepasste Potenz knapp neben einem einfachen Bruch liegen. | Zwei Toleranzen (0,002 und 0,025 in Exponenteneinheiten) liefern Vergleichskandidaten mit Nennern bis sechs. Vorzeichen, reelle ungerade Wurzeln und Polstellen werden berücksichtigt. |

Ein Beispiel für eine Mehrgrößenbeziehung ist $\dot v=F_0\sin(t)-\beta v\sin(x)$. Der zweite Term beschreibt, wie der Einfluss der Geschwindigkeit mit dem Ort variiert. Bei $E_n^2=\mu^2(B_x^2+B_y^2+B_z^2)$ kann eine kurze Gleichung in $B_x^2$ den gesuchten Zweig für $B_x$ liefern. Drei Transform-IDs vertauschen hier nur die Achsennamen. In der Hauptziehung sind ihre anonymisierten Eingangs- und Zielmatrizen identisch. Der Zugewinn durch diese drei Aufgaben entspricht einer Grundgleichung.


Die frühere reine Vorwärtssuche kann in korrelierten Messungen eine Variable als Stellvertreter wählen. Die Austauschsuche behält je Stufe höchstens drei Termmengen und prüft bis zu zwei Austauschrunden. Sie verwendet höchstens acht Terme aus bis zu 128 Spalten einschließlich Konstante. Die veröffentlichten Koeffizienten werden über eine spaltenpivotierte QR-Zerlegung nachgeschätzt. Das größere Wörterbuch für vier Eingänge steht weiterhin für Vorwärtsschritte und Reduktion zur Verfügung.


## Auswertung

Die Formelfamilien wurden unter anderem anhand des veröffentlichten Gleichungskatalogs entwickelt. Beim Aufruf des SDK stehen weder Referenzformeln noch Aufgabennamen oder Fachgebiete zur Verfügung. Die vier Trainingsziehungen (41871, 121, 2025, 777) verwenden dieselben Aufgaben und externen Prüfdaten. Damit messen sie Empfindlichkeit gegenüber der Wahl der Trainingspunkte. Der zusätzliche Versuch verwendet eigenständig erzeugte Gesetze.

Die Auswahl ist vor Zugriff auf die externen Prüfwerte festgeschrieben. Der Test wiederholt die Anpassung und vergleicht die geordnete Kandidatenliste anhand einer Prüfsumme. Eine Aufgabe besteht, wenn der Fehler an **jedem** externen Punkt höchstens 10 % des Zielbetrags beträgt. Bei einem Zielwert null ist eine exakt nullwertige Prognose erforderlich. Bei LSR-Synth muss dieselbe Formel sowohl im Trainingsbereich (ID) als auch außerhalb (OOD) bestehen. Die 111 Transform-Aufgaben haben nur ID-Prüfdaten. Die fixierte Datenfassung umfasst 240 Aufgaben, die ICML-Arbeit nennt 239. Die externe numerische Trefferquote und die im Paper zusätzlich bewertete symbolische Identität beantworten unterschiedliche Fragen. [ICML-Paper](https://proceedings.mlr.press/v267/shojaee25a.html) · [Fixierte Datenfassung](https://huggingface.co/datasets/pkuHaowei/llm-srbench/tree/f4101e201952bb35cab8332b6dcf337b6df02aa8)

| Teilgebiet | Aufgaben | Regulär, vorher → breit | Relativ, vorher → breit | Kandidatenbestand, vorher → breit |
|---|---:|---:|---:|---:|
| Umgestellte Physik | 111 | 60 → 72 | 62 → 74 | 62 → 74 |
| Oszillatoren | 44 | 23 → 44 | 24 → 43 | 27 → 44 |
| Materialmodelle | 25 | 13 → 22 | 13 → 22 | 15 → 24 |
| Populationsmodelle | 24 | 12 → 16 | 14 → 18 | 15 → 19 |
| Reaktionskinetik | 36 | 28 → 26 | 29 → 30 | 31 → 33 |
| Gesamt | 240 | 136 → 180 | 142 → 187 | 150 → 194 |

Für die relative Auswahl ergeben sich im Hauptlauf 46 Gewinne und ein Verlust gegenüber den vorher erzeugten und ausgewählten Formeln. Regulär sind es 47 Gewinne und 3 Verluste. Bei 46 Aufgaben enthält selbst die erweiterte Kandidatenliste keinen Treffer. Bei sieben weiteren Aufgaben enthält sie eine erfolgreiche Formel, die der relative Selektor übersieht.

| Trainingsziehung | Regulär | Relativ | Mindestens ein passender Kandidat |
|---:|---:|---:|---:|
| 41871 | 136 → 180 | 142 → 187 | 150 → 194 |
| 121 | 126 → 177 | 136 → 184 | 146 → 192 |
| 2025 | 128 → 173 | 135 → 180 | 149 → 184 |
| 777 | 132 → 181 | 135 → 184 | 144 → 188 |

Die über alle 960 Aufgaben-Ziehungs-Paare summierten Anpassungszeiten betragen 229,5 s für den Vergleich und 227,3 s für das breite Profil. Diese Paarzeiten enthalten die Modellerzeugung und die interne Auswahl je Aufruf. Das externe Durchrechnen aller Kandidaten wird getrennt ausgeführt. Die mediane Zeit je Anpassung stieg von 79,37 auf 143,86 ms. Die summierten Zeiten schwanken mit der Auslastung des gemeinsam genutzten Rechners. Für eine Kapazitätsplanung ist ein separater Zeitversuch erforderlich.

[Alle 240 Aufgaben im Hauptlauf](scientific-equation-discovery/coupled/primary.tsv) · [Gewinne und Verluste je Aufgabe](scientific-equation-discovery/coupled/changes.tsv) · [Alle Teilgebiete und Ziehungen](scientific-equation-discovery/coupled/benchmark.tsv) · [Anpassungszeiten und Kandidatenzahlen](scientific-equation-discovery/coupled/timing.tsv)

Über alle vier Ziehungen bestehen dieselben **172 Aufgaben** mit der relativen Auswahl (vorher 127). Bei 181 Aufgaben enthält jede Ziehung mindestens einen Treffer (vorher 140). Für 43 Aufgaben findet keine der vier Ziehungen eine passende Formel. [Treffer je Aufgabe über vier Ziehungen](scientific-equation-discovery/coupled/stability.tsv)

## Was bis zur vollständigen numerischen Abdeckung fehlt

Im Hauptlauf entfallen 37 der 46 Aufgaben ohne passenden Kandidaten auf 21 physikalische Transform-Grundgleichungen. Eine disjunkte Zuordnung nach der publizierten Referenz ergibt 18 trigonometrische Formeln, sieben weitere Exponential- oder Logarithmusformeln, elf weitere Wurzelformen und eine rein rationale Formel (`II.36.38_3_0`). Verschachtelte Argumente bleiben ein Engpass. Die Aufgabe `III.9.52` enthält beispielsweise den Faktor $1-\cos(t(\omega-\omega_0))$. Hier muss die Suche zuerst die Differenz zweier Eingänge finden, sie mit einem dritten multiplizieren und das Ergebnis innerhalb eines Kosinus verwenden.

Außerhalb der Transform-Physik bleiben fünf Populationsmodelle, drei Chemieaufgaben und ein Materialmodell ohne Treffer im Hauptlauf. Bei `crk33` und `crk34` überschritt bereits die nachträgliche Anpassung an die Referenzstruktur die relative Schranke bei sehr kleinen Zielbeträgen. Sieben weitere Aufgaben haben beim relativen Selektor einen Auswahlfehler, darunter `po25`. Dort enthält die Kandidatenliste eine erfolgreiche Formel mit gebundenen Koeffizienten. Der reguläre Selektor löst die Aufgabe. [Referenzen des Datenexports](https://huggingface.co/datasets/pkuHaowei/llm-srbench/tree/f4101e201952bb35cab8332b6dcf337b6df02aa8)

## Wiedergewinnung und Übertragung auf neue Gesetze

Bei `po21` liefert der reguläre Selektor im Kontrolllauf des erweiterten Profils vor Hinzunahme der Zweiproduktsuche in allen vier Ziehungen die beiden Referenzglieder $0{,}767518\sin(t)-0{,}263896v\sin(x)$. Die maximale Abweichung über die vier Ziehungen liegt innerhalb des Trainingsbereichs bei 0,0293 % und außerhalb bei 0,0393 %. Die relative Auswahl benötigt drei bis acht Terme und hält dieselbe numerische Schwelle von 10 % ebenfalls ein.

Bei `po43` braucht die expandierte Referenz fünf Glieder: $\sin(t)$, $v\sin(x)$, $v$, $x^2v$ und $x\exp(-|x|)$. Der reguläre Gewinner des Hauptlaufs enthält sie alle sowie einen weiteren Term $-6{,}37\cdot10^{-7}v\exp(-|x|)$. Die maximale Abweichung beträgt 0,0693 % auf ID und 0,1775 % auf OOD. Bei der Trainingsziehung 2025 überschreiten beide Selektoren mit rund 11,66 % den Grenzwert an einem ID-Punkt. Diese Einzelprüfungen zeigen den Unterschied zwischen genauer Vorhersage und symbolischer Rekonstruktion.

Der separate [Transfervergleich](scientific-equation-discovery/coupled/transfer.tsv) verwendet vier verschiedene Trainingsziehungen je neuer Aufgabe, je 448 Trainingspunkte, 256 unabhängige Prüfpunkte im Trainingsbereich und 256 im erweiterten Bereich. Auf den ersten 32 Fällen steigen beide Selektoren von 8 auf 20 Treffer. Für die abschließende Erweiterung wurden vier weitere Aufgabenformen vor der ersten Bewertung festgelegt. Auf diesen 16 Fällen steigt die Zahl von 4 auf 8. Die neuen Treffer betreffen eine Kombination von Wurzel, Logarithmus, Produkt und quadratischem Hintergrund. Ein Kosinus mit gemischtem Argument bleibt viermal offen. Vier absichtlich vom Eingang unabhängige Rauschantworten bestehen in keinem der beiden Portfolios. Insgesamt ergeben sich 28 von 44 Fällen mit deterministischer Erzeugerformel sowie null von vier Rauschkontrollen. Alle drei Auswertungen (regulär, relativ, Kandidatenliste) ergeben hier dieselben Treffer.

## Reproduktion

Die [Datenaufbereitung](separable-equation-discovery.md#reproduktion-mit-java-25) überprüft die Quelldateien und legt für jede Trainingsziehung ein Verzeichnis mit anonymisierten numerischen Matrizen an. Für die Teilversuche ist Java 25 erforderlich.

```bash
daten="$PWD/target/srbench"
ziehungen="$daten/41871:$daten/121:$daten/2025:$daten/777"
mvn -pl regelsuche-discovery-sdk -am test \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dtest=ScientificBeamBenchmarkTest,ScientificCoupledTransferTest \
  -DscientificCoupledData="$ziehungen" \
  -DscientificCoupledOutput="$PWD/target/kopplung" \
  -DscientificCoupledTransfer="$PWD/target/kopplung"
```
