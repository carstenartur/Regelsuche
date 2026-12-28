# Erweiterung einer paarweisen Jacobsthal-Überdeckung bis zur Primzahl 79

*Regelsuche · Forschungsnotiz 2 · Kurzmitteilung zur Begutachtung · 28. Dezember 2026*

## Zusammenfassung

Eine von Ziller und Morack veröffentlichte Überdeckung für die ersten 21 Primzahlen lässt sich für die ersten 22 Primzahlen zu einer Lücke der Länge 2742 erweitern. Wir geben beide Startzahlen und eine direkte Prüfung an. Für jedes der zwei veröffentlichten komprimierten Muster bestimmen wir zudem die längste Erweiterung, die das ursprüngliche Intervall enthält und alle alten Klassen beibehält. Dazu genügen die drei nächsten offenen Stellen auf jeder Seite.

## 1. Welche Funktion wird betrachtet?

Sei $P_n$ das Produkt der ersten $n$ Primzahlen. Wie bei Ziller und Morack [1] bezeichnet $h_2(n)$ das kleinste $u$, für das zu allen ganzen Zahlen $a,b$ mit $2\mid b-a$ ein Schritt $1\le t\le u$ existiert, sodass

$$
\gcd(a+t,P_n)=\gcd(b+t,P_n)=1.
$$

Beide Koordinaten müssen beim selben Schritt teilerfremd sein. Die Differenz darf variieren. Weeks [3, Tabelle 4] unterscheidet diese Funktion vom Fall $b-a=2$. In der Zeile $n=22$ gehört der Eintrag 1710 zur festen Differenz. Die Spalte für die hier untersuchte Funktion ist leer. Der Wert 2622 aus [1] betrifft $n=21$.

**Aussage 1.** Es gilt $h_2(22)\ge2742$.

**Direkter Beweis.** Wir verwenden die beiden folgenden positiven ungeraden Zahlen $a,b$. Von den 2743 Schritten von 0 bis einschließlich 2742 erfüllen genau der erste und der letzte die Bedingung. Die vollständige Rechnung in Python 3 lautet

```python
from math import gcd, prod

P = prod([2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37,
          41, 43, 47, 53, 59, 61, 67, 71, 73, 79])
a = 982249842008152545676093917041
b = 2343853933904899158900567516529
assert P == 3217644767340672907899084554130
assert (b - a) % 2 == 0
good = [t for t in range(2743) if gcd(a+t, P) == gcd(b+t, P) == 1]
assert good == [0, 2742]
```

Somit erfüllt kein $u\le2741$ die definierende Eigenschaft. $\square$

## 2. Herleitung aus den veröffentlichten Mustern

Für jede Primzahl $p\ge5$ betrachten wir zwei verbotene Klassen der ganzzahligen Koordinate $s$. Im Anhang [2] nehmen wir die beiden Zeilen unter $n=21$. Aufeinanderfolgende Paare bezeichnen die beiden Klassen einer Primzahl in aufsteigender Reihenfolge von 5 bis 73. Beide Zeilen überdecken $[1,436]$ und lassen 0 und 437 frei. Alle Intervalle enthalten beide Randpunkte.

In der ersten Zeile sind 0 und 437 die einzigen offenen Stellen in $[-17,438]$. Sie haben die Reste 0 und 42 modulo 79. Mit diesen beiden zusätzlichen Klassen ist das ganze Intervall überdeckt. Addieren wir zu jeder Klasse 18 modulo ihrer Primzahl, verschiebt sich das Intervall auf $[1,456]$. Die neuen Klassen modulo 79 sind 18 und 60.

Seien $(u_p,v_p)$ die verschobenen Klassen. Nach dem chinesischen Restsatz wählen wir $a,b$ gemäß der Tabelle.

| Modul | $a$ | $b$ |
|---|---:|---:|
| 2 | 1 | 1 |
| 3 | $-1$ | $-2$ |
| $p\ge5$ bis 79 | $-6u_p$ | $-6v_p$ |

Jeder ungerade Schritt scheitert modulo 2. Jeder durch 3 nicht teilbare Schritt scheitert in mindestens einer Koordinate modulo 3. Für die verbleibenden Schritte $t=6s$ erzwingt jede überdeckte Stelle $s$, dass $a+t$ oder $b+t$ durch die zugehörige Primzahl teilbar ist. Das erfasst alle Schritte $1\le t<6(456+1)$. Die kleinsten nichtnegativen Lösungen sind genau die Zahlen aus Aussage 1.

## 3. Scharfe Grenze bei festen alten Klassen

**Lemma.** Eine feste Überdeckung enthalte $[1,m]$. Die drei nächsten offenen Stellen links seien $L_1>L_2>L_3$, rechts $R_1<R_2<R_3$. Die sechs Reste modulo einer neuen Primzahl $q$ seien paarweise verschieden. Fügt man höchstens zwei Klassen modulo $q$ hinzu, so hat das längste überdeckte Intervall, das $[1,m]$ enthält, die Länge

$$
\max_{i=0,1,2}\bigl(R_{3-i}-L_{i+1}-1\bigr).
$$

**Beweis.** Jede neue Klasse erfasst höchstens eine der sechs offenen Stellen. Für eine Erweiterung über die ersten $i$ Stellen links und $j$ Stellen rechts gilt somit $i+j\le2$. Um die Länge zu maximieren, können wir $j=2-i$ setzen und die Reste genau dieser Stellen wählen. Die nächsten offenen Stellen sind $L_{i+1}$ und $R_{3-i}$. Zwischen ihnen liegen die in der Formel gezählten ganzen Zahlen. $\square$

**Aussage 2.** Für beide Zeilen aus [2] beträgt die größte solche Länge bei $q=79$ genau 456.

Die Tabelle entsteht durch Prüfung der alten Klassen in der Umgebung des Intervalls. Eine Stelle ist offen, wenn keine der 38 Kongruenzen zutrifft.

| Zeile | $L_1,L_2,L_3$ | $R_1,R_2,R_3$ | Längen für $i=0,1,2$ |
|---:|---|---|---|
| 1 | $0,-18,-20$ | $437,439,444$ | $443,456,456$ |
| 2 | $0,-2,-7$ | $437,455,457$ | $456,456,443$ |

In jeder Zeile sind die sechs Reste modulo 79 verschieden. Damit greift das Lemma. Die [Kontrollrechnung](review/controls.js) prüft unabhängig davon je Muster alle $\binom{79}{2}=3081$ ungeordneten Paare verschiedener Klassen. Die Wiederholung einer Klasse kann die Überdeckung nicht verbessern.

| Feste Zeile | Neue Reste vor Verschiebung | Intervall mit $[1,436]$ |
|---:|---|---|
| 1 | $0,42$ | $[-17,438]$ |
| 1 | $0,61$ | $[-19,436]$ |
| 2 | $0,42$ | $[-1,454]$ |
| 2 | $42,60$ | $[1,456]$ |

Bei veränderlichen alten Klassen oder einem anderen Kernintervall erweitert sich der Suchraum. Aussage 2 liefert daher keine Obergrenze für $h_2(22)$.

## 4. Prüfung und Einordnung

Das [Sieb](review/verify.js) liest die beiden Zahlen aus der englischen Parallelfassung und schließt Schritte aus, die in einer der Koordinaten scheitern. Das [Rekonstruktionsprogramm](../jacobsthal.js) prüft das erste Muster, berechnet beide positiven Startwerte und kontrolliert die Endpunkte. Mit der Originaldatei [2] prüft es außerdem alle 80 Zeilen bis $n=21$. Der Satz `paired22` in [PrimorialGaps.lean](../lean/PrimorialGaps.lean) überprüft die 2741 inneren Schritte mit `native_decide` und beweist daraus die Untergrenze. Aussage 2 beruht auf dem separaten elementaren Argument.

Diese Notiz dokumentiert eine kurze Folgerung aus [2]. Ihr Beitrag ist der explizite Nachweis bei der nächsten Primzahl. In [1–3] fanden wir keinen exakten Wert bei 22. Die Priorität für die Untergrenze bleibt ungeklärt.

## Literatur

1. Mario Ziller and John F. Morack, [*A short note on the computation of the generalised Jacobsthal function for paired progressions*](https://arxiv.org/abs/1706.03668), 2017.
2. Ziller and Morack, [ancillary data, remainders_2.txt](https://arxiv.org/src/1706.03668v1/anc/remainders_2.txt), Version 1, letzter Abschnitt, $p_n=73$.
3. Alben Weeks, [*Explicit Polynomial and Rankin–Selberg Bounds for the Two-Residue and Twin Jacobsthal Functions*](https://hexagonmath.org/pdf/2611.01457v1#page=22), 2611.01457v1, Tabelle 4, 2026.

*Transparenzhinweis.* Suche, Berechnungen, Formalisierung und Text entstanden mit erheblicher KI-Unterstützung. Eine unabhängige fachliche Begutachtung steht aus.
