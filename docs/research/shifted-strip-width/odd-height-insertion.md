# Echte Zählwerte bei ungerader Höhe aus einem gewichteten Pfaffian gerader Höhe

Für jede gerade Höhe \(s\ge2\) und Breite \(n\ge2\) lässt sich die tatsächliche Zählformel für Höhe \(s+1\) als Erwartung über genau \(s\) geordnete Gleichverteilungen schreiben. Das verbindet insbesondere die Zählquellen für sechs und sieben Zeilen, unabhängig von einer geratenen Breitenrekurrenz.

Seien \(t_1<\dots<t_s\) die Ordnungsstatistiken von \(s\) unabhängigen Gleichverteilungen auf \((0,1)\). Setze \(t_0=0,\ t_{s+1}=1\) und

$$
W_s(t)=\sum_{k=0}^s(-1)^k(t_{k+1}-t_k)
      =1+2\sum_{i=1}^{s}(-1)^{i-1}t_i.
$$

Mit \(K_{s,n}(t)\) bezeichnen wir den bedingten Pfaffian der Paarsignale aus der [Matchingformel, Proposition 6.4](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex#L411). Hier sind die Zeilenmaxima \(Y_i=t_i^{1/n}\). Für den tatsächlichen Tableauzählwert \(A_s(n)\) gilt

$$
A_s(n)=\frac{(sn)!}{s!\,(n!)^s}\,\mathbb E_s[K_{s,n}(t)],\qquad
\frac{A_{s+1}(n)}{\binom{(s+1)n}{n}}
  =\frac{(sn)!}{s!\,(n!)^s}\,\mathbb E_s[W_s(t)K_{s,n}(t)].
$$

**Beweis.** Bei ungerader Höhe erweitert die Matchingformel die schiefe Matrix um einen letzten Hilfsindex, dessen Spalteneinträge eins sind. Die Entwicklung nach dieser Spalte wählt die ungepaarte Zeile \(i\) mit Vorzeichen \((-1)^{i-1}\). Der zugehörige Pfaffian enthält nur die übrigen \(s\) Maxima und stimmt exakt mit deren gerader Quelle überein. Nach Entfernen des ungepaarten Wertes wird dessen Integrationsintervall zu \((t_{i-1},t_i)\), mit \(t_{s+1}=1\) am rechten Rand. Die Dichte der geordneten \(s+1\) Maxima nach der Transformation ist \((s+1)!\). Die Summe über alle möglichen Positionen ergibt gegenüber der Dichte \(s!\) der verbleibenden Werte den Faktor \((s+1)W_s\). Einsetzen der Normierung \(((s+1)n)!/[(s+1)!(n!)^{s+1}]\) ergibt die zweite Formel.

## Direkt auswertbare rationale Momente

Die aufeinanderfolgenden Quotienten \(v_h=t_h/t_{h+1}\), einschließlich \(v_s=t_s\), sind unabhängig mit Dichte \(h v^{h-1}\). Beim Ausmultiplizieren eines Matchings mit Potenzen \(r_e\in\{0,\ldots,n-1\}\) sei \(A_h\) die Summe der Potenzen aller Paare, die Schnitt \(h\) überspannen. Es gilt \(A_s=0\). Die zugehörigen Gewichte sind

$$
c_0=1,\qquad c_r=2(-1)^r
\frac{\binom{2n-2}{n-1-r}}{\binom{2n-2}{n-1}}\quad(r>0).
$$

Da \(Y_i/Y_j=(t_i/t_j)^{1/n}\), ergibt jeder Kontraktionsterm im gewöhnlichen geraden Pfaffian den Momentenfaktor

$$
M_0=\prod_{h=1}^s \frac{hn}{hn+A_h}.
$$

Für einen zusätzlichen Faktor \(t_i=\prod_{h=i}^s v_h\) lautet er

$$
M_i=\prod_{h<i}\frac{hn}{hn+A_h}\,
    \prod_{h\ge i}\frac{hn}{(h+1)n+A_h}.
$$

Die gewichtete Quelle verwendet folglich \(M_0+2\sum_{i=1}^s(-1)^{i-1}M_i\). Alle Nenner sind auf dem vollständigen Summationsbereich positiv. Für sieben Zeilen reichen die 15 Matchings der sechs gepaarten Indizes und der zusätzliche Momentenfaktor. Das erlaubt einen direkten Nachlauf mit gemeinsamer ganzzahliger Nennerbeseitigung.

Die [unabhängige Auswertung](verify_odd_insertion.py) stimmt bei den Höhen 3, 5, 7 und 9 jeweils für Breiten 1 bis 6 mit der direkten Zählung zulässiger Zeilenfolgen überein. Breite 1 folgt der OEIS-Konvention. Bei Höhe 7 und Breite 31 stimmt die gesamte 141-stellige Zahl mit dem externen Pfaffian-Prüfer überein. Ihr SHA-256 einschließlich LF ist `cd1223a71531095c143c1a01174478655bbad2169904153e3af770ce6ed1e10b`.

Eine zusätzliche Gegenrechnung bei sieben Zeilen und Breite 45 reproduziert alle 220 Dezimalstellen der Kandidatenrekurrenz. Der SHA-256 der Dezimalschreibweise mit LF ist `53e865edceed5ab6ade7ee34995ca77f23e686d009586e7570388cb85cca9e38`.

Die Formel für \(W_s\) beweist eine Verbindung der tatsächlichen Zählquellen bei derselben Breite. Die [algebraische polynomiale Verbindung](seven-structure.md) für aufeinanderfolgende Siebenerbreiten und vier Sechserbreiten erfordert noch die Reduktion dieser gewichteten Momente.

```sh
python3 -I docs/research/shifted-strip-width/verify_odd_insertion.py
python3 -I docs/research/shifted-strip-width/verify_odd_insertion.py 7 31 | sha256sum
```
