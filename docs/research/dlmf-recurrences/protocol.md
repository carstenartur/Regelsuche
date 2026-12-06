# Protokoll für drei DLMF-Polynomfamilien

Vor dem ersten Lauf der gemeinsamen Suche am 6. Dezember 2026 festgelegt. Stand der Referenz ist die [NIST Digital Library of Mathematical Functions, Ausgabe 1.2.8 vom 15. September 2026](https://dlmf.nist.gov/). NIST, Gleichung 18.9.1 und Tabelle 18.9.1 liefern den späteren symbolischen Vergleich. Die Suche erhält weder Namen noch Referenzkoeffizienten. In allen drei Aufgaben bezeichnet n den Index des ersten Werts im Rekurrenzfenster.

| Aufgabe | Unabhängige Berechnung der gegebenen und der zurückgehaltenen Werte | Geprüfte Konvention |
| --- | --- | --- |
| Tschebyscheff erster Art | [18.5.1](https://dlmf.nist.gov/18.5.E1), beide konjugierten Potenzen binomisch ausmultipliziert | T₀=1 und T₁=x |
| Legendre | [Rodrigues 18.5.5](https://dlmf.nist.gov/18.5.E5), [Tabelle 18.5.1, Zeile P](https://dlmf.nist.gov/18.5.T1), Ableitung von (x²−1)ⁿ gliedweise | Qₙ=2ⁿPₙ hat ganzzahlige Koeffizienten, Q₀=1 und Q₁=2x |
| Hermite in der physikalischen Konvention | Endliche Fakultätensumme [18.5.13](https://dlmf.nist.gov/18.5.E13) | H₀=1 und H₁=2x |

Jede Familie wird einzeln mit derselben SDK und denselben Grenzen gesucht. Training bei x aus {−3,−1,0,2,4}, je n=0,…,11. Grenzen sind Ordnung 2, Grad 2 in n, Grad 1 in x, 100 Millionen Arbeitseinheiten und 32768 Bit. Alle Rechnungen benutzen ganze Zahlen beliebiger Genauigkeit. Weder Reihenentwicklung mit einem numerischen Konvergenzradius noch Gleitkommanäherung ist erforderlich. Die Tests treten bei exakt ganzzahligen Parametern auf; die symbolischen Referenzen sind Polynomidentitäten in x.

- Jede der fünf Trainingsreihen frei bis n=22 fortsetzen. Das ergibt 55 zusätzliche Werte je Familie.
- Drei unbekannte Parameter x aus {−4,1,3} mit ausschließlich den Quellwerten zu n=0,1 starten. Alle weiteren 21 Werte je Parameter frei vorhersagen, also 63 Werte je Familie. In beiden Teilen gehen nur vorhergesagte Werte in die nächsten Fenster ein.
- Für jede Formel sämtliche Koeffizienten in allen Verschiebungen mit der nachträglich aufgeschlagenen DLMF-Gleichung [18.9.1](https://dlmf.nist.gov/18.9.E1) und den zugehörigen [Tabellenzeilen](https://dlmf.nist.gov/18.9.T1) vergleichen. Reihenfolge und Orientierung folgen dem SDK. Der Vergleich verlangt die primitive Form mit derselben Orientierung und erfasst auch zusätzliche Monome und höhere Grade. Das ist eine exakte Gleichheitsprüfung gegen eine publizierte Identität. Mit passenden beiden Anfangswerten bestimmt die Rekurrenz die jeweilige Folge, sofern der höchste Koeffizient für n≥0 nie verschwindet.
- Als Negativkontrolle alle sechs falschen Zuordnungen von gefundenem Modell zu Referenz zurückweisen. In jeder Familie außerdem den Referenzwert bei einem unbekannten Parameter an Position 13 um eins ändern und eine Abweichung melden. Die Änderung gelangt weder in den Fit noch in folgende Prognosefenster.
- Alle drei Familien und beide Arten von Holdouts getrennt ausweisen. Fehlschläge gehören zum Ergebnis. Dieser kleine vorab ausgewählte Bestand ist kein repräsentativer Querschnitt des Handbuchs. Die drei früheren Einzelanpassungen an Tschebyscheff-Werten hatten festes x und dienten der Auswahl der neuen Aufgabe.

Reproduktion aus dem Wurzelverzeichnis mit Java 25 und Maven:

```sh
mvn -pl regelsuche-discovery-sdk -am -Dtest=DlmfPolynomialRecurrenceTest -Dsurefire.failIfNoSpecifiedTests=false test
```
