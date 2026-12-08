# Minimale Breitenordnungen für die Höhen 1 bis 24

Für jede der Höhen $m=1,\ldots,24$ beträgt die minimale Ordnung einer homogenen linearen Rekurrenz der tatsächlichen Tableaux-Zählfolge $A_m(n)$ über $\mathbb Q(n)$ genau $p_{\rm odd}(m)$, die Zahl der Partitionen von $m$ in ungerade Teile. Die untere Schranke gilt auch für eine erst bei einer späteren Breite beginnende Rekurrenz.

| Höhe | Kleinste Ordnung |
|---|---|
| 1–6 | 1, 1, 2, 2, 3, 4 |
| 7–12 | 5, 6, 8, 10, 12, 15 |
| 13–18 | 18, 22, 27, 32, 38, 46 |
| 19–24 | 54, 64, 76, 89, 104, 122 |

Der allgemeine Beweis der oberen Schranke schreibt die Zählung für $q=n-2$ als rationalen Zeilenvektor $c(q)$ in der Basis der Produkte $J_\lambda(q)$, multipliziert mit $F_m(n)=(mn)!/[m!((n-2)!)^m]$. Sei $T(q)$ die aus den Stokes-Identitäten der Pfade gebildete Matrix mit $J(q+1)=T(q)J(q)$. Für jeden Lag $s\ge0$ hat $A_m(n+s)/F_m(n)$ in der Ausgangsbasis die Zeile

$$
v_s(n)=\frac{F_m(n+s)}{F_m(n)}c(q+s)T(q+s-1)\cdots T(q).
$$

Die leere Matrixfolge bei $s=0$ ist die Identität. Setze $r=p_{\rm odd}(m)$. Die ersten $r$ Zeilen bilden eine quadratische Matrix über $\mathbb Q(n)$. Für ihren Test sind die Partitionen zuerst nach fallender Teilezahl, dann lexikographisch nach ihren aufsteigenden Teilen geordnet. Der [Prüfer](cyclic_width_witness.py) setzt in die Quellprojektion und sämtliche Stokes-Schritte direkt $n=23$ im Primkörper mit $p=1000000007$ ein. Alle verwendeten Divisoren sind darin invertierbar. Der Skalierungsquotient folgt schrittweise aus

$$
F_m(n+1)/F_m(n)=\frac{\prod_{i=1}^{m}(mn+i)}{(n-1)^m}.
$$

Jede Determinante in der [vollständigen Tabelle](cyclic-width-witnesses.tsv) ist modulo $p$ von null verschieden. Also ist die ursprüngliche rationale Determinante keine Nullfunktion. Die Zeilen $v_0,\ldots,v_{r-1}$ sind unabhängig über $\mathbb Q(n)$. Weil auch die tatsächlichen Momentprodukte $J_\lambda(q)$ über diesem Körper selbst bei beliebig spätem Start unabhängig sind, gilt dasselbe für die $r$ verschobenen Zählfolgen. Die $r+1$ ersten Zeilen liegen dagegen in Dimension $r$ und sind abhängig. Für etwaige endliche Ausnahmebreiten kann man die polynomialen Koeffizienten mit einem gemeinsamen Polynom multiplizieren, das dort verschwindet. Die Existenz und die Mindestordnung sind damit festgelegt. Die Tabelle bestimmt keine minimalen Polynomgrade.

Höhe 18 zeigt, wie die algebraische Ordnung über die Anzahl verschiedener charakteristischer Wachstumsraten hinausgehen kann. Die Partitionen $(3,3,3,3,3,3)$ und $(9,1,1,1,1,1,1,1,1,1)$ ergeben beide $18^{18}/3^{18}$. Es gibt 45 verschiedene Raten und 46 unabhängige Verschiebungen. Der Determinantenrest beträgt 732006270. Eine zusätzliche Gegenrechnung bei $n=31$ und $p=998244353$ ergibt 88098706. Bei Höhe 24 stehen 117 verschiedene Raten 122 unabhängigen Verschiebungen gegenüber, mit Determinantenrest 846770405.

Für die Höhen 7, 8, 9, 10 und 18 enthält die Tabelle zusätzlich den zweiten Auswertungspunkt. Derselbe Prüfer rekonstruiert alle Zeilen aus den beiden ursprünglichen Verfahren und vergleicht jeden Determinantenrest mit der Datei. Ohne Höhenargument werden sämtliche Einträge geprüft.

~~~sh
python3 -I cyclic_width_witness.py 8 9 18 24
~~~
