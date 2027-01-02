# Implizite Potenzreihen mit Zyklenindizes

## Einsatzbereich

`ImplicitSeries.solve` wertet eine vorgegebene Gleichung
$B=F(x,B(x),B(x^2),\ldots)$ mit ganzzahligen Koeffizienten aus. Beim
Berechnen von $b_n$ dürfen nur Koeffizienten mit kleinerem Index abgefragt
werden. Die Ausgabefunktion erhält anschließend auch $b_n$. Damit kann sie
etwa $A(x)=H(x,B(x),B(x^2),\ldots)$ bilden. Ein Zugriff auf einen noch
unbekannten Koeffizienten führt zum Abbruch. Negative Indizes ergeben null.

Die gemeinsame Rechenbasis unterstützt Produkte als zwischengespeicherte
Potenzen, die Substitution $x\mapsto x^k$ und Zyklenindizes der Diedergruppen.
Die beiden Anwendungen verwenden `BigInteger` und prüfen bei jeder Division,
dass kein Rest bleibt. Der höchste Grad ist 256. Die Ausführung überprüft
ihr Budget mindestens einmal je Grad.

## Graphen mit planarem Quadrat

Für [OEIS A381961](https://oeis.org/A381961) verwenden wir die Formel von
Vladeta Jovovic vom 7. Dezember 2026. Sei $B_j=B(x^j)$, $P=(B_1^2+B_2)/2$
und $Q=(B_1^3+3B_1B_2+2B_3)/6$. Die Ausgabe ist

$$
H=B_1+B_2+x^4+(x^3+x^4-1)P+xQ+\sum_{k\ge 2} x^{2k} Z(D_{2k}).
$$

Die Bedingung $\partial H/\partial B_1=0$ wird vor der Substitution
umgestellt. Für die geraden Vielecke tragen nur die Identität und die
Spiegelungen an zwei gegenüberliegenden Ecken zur Ableitung bei. Das ergibt

$$
B_1=1+(x^3+x^4)B_1+xP+\sum_{k\ge 2}x^{2k}
\frac{B_1^{2k-1}+B_1 B_2^{k-1}}{2}.
$$

Damit ist $B(0)=1$ festgelegt. Alle Terme mit unbekannten Koeffizienten
rechts enthalten einen positiven Faktor in $x$. Für den Zyklenindex in
$H$ fasst das Programm Rotationen nach der Länge ihrer Zyklen zusammen.
Es gewichtet jede Länge $d$ mit der Eulerschen Funktion $\varphi(d)$ und
ergänzt die Beiträge beider Spiegelungstypen.

## Unbeschriftete Wurzelbäume

[OEIS A000081](https://oeis.org/A000081) beschreibt Wurzelbäume als eine
Wurzel mit einer ungeordneten Multimenge von Teilbäumen. Die logarithmische
Ableitung von $T=x\exp(\sum_{k\ge 1} T(x^k)/k)$ ergibt mit $t_0=0$ und $t_1=1$

$$
(n-1)t_n=\sum_{d=1}^{n-1} d\,t_d\sum_{j\ge 1,\ jd<n} t_{n-jd}.
$$

## Exakte Kontrollen am 2. Januar 2027

Die Referenzen für die Grade 0 bis 135 entstanden vor der Java-Implementierung
in einer getrennten Ganzzahlrechnung. Keine Referenzzahl ging als Eingabe
in den Löser ein.

- Für die Graphen wurden alle Rotationen und Spiegelungen als Permutationen
  der Ecken $i\mapsto j\pm i\pmod m$ durchlaufen. Ihre tatsächlichen
  Zyklenlängen bestimmen das Monom, das mit Gewicht $1/(2m)$ in die Summe
  eingeht. Ebenso wurden die symmetrischen Gruppen auf zwei und drei
  Elementen aufgezählt. Zur partiellen Ableitung wurde je Monom ein
  Einerzyklus entfernt und mit der Zahl seiner möglichen Positionen
  multipliziert. Faltungen der Monome liefern die Koeffizienten.
- Für die Bäume wurde das Produkt $x\prod_{k\ge1}(1-x^k)^{-t_k}$ schrittweise
  aufgebaut. Nach Bestimmung von $t_k$ hat der neue Faktor bei Grad $jk$
  den Koeffizienten $\binom{t_k+j-1}{j}$.

| Folge | Aus dem OEIS-Eintrag geprüft | Vergleich mit getrennter Rechnung für Grad 36 bis 135 |
| --- | ---: | ---: |
| A381961 | 0 bis 35 | 100 von 100 exakt |
| A000081 | 0 bis 31 | 100 von 100 exakt |

Die vollständigen OEIS-Wertetabellen waren beim Abruf nicht zugänglich.
Der Vergleich der 100 weiteren Werte erfolgte direkt zwischen den beiden
Rechenwegen. `ImplicitSeriesTest` hält die Referenzen getrennt für Grad
0 bis 35 und Grad 36 bis 135 per SHA-256 fest. Die Darstellung enthält
je Koeffizient seine dezimale ASCII-Schreibweise und ein LF, auch am Ende.
Der Test prüft ebenfalls die Catalan-Gleichung und eine ungerade
Diedergruppe. Der Befund betrifft die Auswertung vorgegebener Gleichungen.
Das automatische Finden der Gleichungen aus Präfixen und der kombinatorische
Beweis bleiben offen.
