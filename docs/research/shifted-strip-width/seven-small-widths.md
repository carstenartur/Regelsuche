# Exakte Ausgangsfenster der Sieben-Zeilen-Quellidentität

Für **jeden positiven Startindex von 1 bis 256** ergeben die vollständigen ganzzahligen Zählwerte sowohl für die [Brückenrelation](seven-structure.md) als auch für den [Operator der Ordnung fünf](seven-rows.md) den Rest null. Dafür werden die Sechs-Zeilen-Werte der Breiten 1 bis 259 und die Sieben-Zeilen-Werte der Breiten 1 bis 261 aus den jeweiligen Pfaffian-Einsummen bestimmt. Nur die Auswertung der anschließenden Identitäten liest die Koeffizienten der beiden Kandidaten. Der [Prüfer](verify_seven_small_widths.py) gestattet jede positive Endbreite als Parameter.

Die Rechnung sichert damit eine endliche Ausnahmemenge ab. Der Nachweis einer Quellenidentität für alle positiven Breiten benötigt zusätzlich den algebraischen Teil sowie eine Begründung, dass alle weiteren Spezialisierungen regulär sind oder durch ihre Randformeln erfasst werden.

## Gemeinsame Ganzzahlnenner

Sei \(h\) die Höhe, \(n\ge2\) die Breite, \(m=n-1\), \(C=\binom{2m}{m}\) und \(L=\operatorname{kgV}(1,\ldots,hn)\). Die ganzzahlig skalierten Pfaffian-Gewichte sind \(w_0=C\) und \(w_r=2(-1)^r\binom{2m}{m-r}\) für \(1\le r\le m\). Alle benutzten Momente besitzen die Darstellung

$$
V(t)=C L H_m(t)=\sum_{r=0}^m w_r\frac{L}{t+r}.
$$

In beiden regulären Argumentbereichen sind die \(t+r\) von null verschieden und ihr Betrag beträgt höchstens \(hn\). Daher ist jedes \(V(t)\) ganzzahlig. Der Prüfer startet bei \(t=n\) mit \(V(n)=CL/[n(2n-1)]\) und bei \(t=-n\) mit der Definitionssumme. Er setzt die beiden Bereiche mit der [Momentenrelation](linear-source.md#herleitung-der-momentenrelationen) exakt fort. Der Rest jeder Division muss dabei null sein. Da \(t\) und \(t+1\) teilerfremd sind, teilt \(t(t+1)\) die gemeinsame Skalierung im benutzten regulären Bereich.

Für den verbleibenden Summationsindex \(s\) sei \(B_h(s)=\prod_j(s+jn)\), mit den in der Partialbruchzerlegung angegebenen Verschiebungen \(j\). Der Prüfer homogenisiert jedes Zählerpolynom in \(s,n\) und bringt dann alle Summanden auf den gemeinsamen positiven Nenner \(\operatorname{kgV}_{0\le s<n}|B_h(s)|\). Nach Multiplikation mit dem Fakultätenvorfaktor wird die gesamte Zählung durch eine einzige restlose Ganzzahldivision abgeschlossen. Der Prüfer verwendet die 15 aus der Sechs-Zeilen-Quelle hergeleiteten Pole und die [32 Sieben-Zeilen-Pole](seven-poles.tsv). Die Breite eins folgt der OEIS-Konvention.

Für jede Breite werden bei beiden Identitäten die vollständigen Größengleichheiten geprüft. Je eine gezielte Änderung um eins am konstanten Term von \(P_0\) bzw. \(p_0\) muss im ersten Fenster auffallen. Der SHA-256 der ASCII-Zeilen `n,A6(n),A7(n)`, jeweils mit LF und ohne Überschrift, lautet für den belegten Bereich `8dfb315976eb89b1aa58540765100e7d06a1de802d14395ca1164d68e857e67d`.

```sh
python3 -I docs/research/shifted-strip-width/verify_seven_small_widths.py 256
```
