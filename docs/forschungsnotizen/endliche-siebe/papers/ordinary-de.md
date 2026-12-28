# Drei größere Lücken zwischen teilerfremden Zahlen bei Primorialen

*Regelsuche · Forschungsnotiz 1 · Begutachtungsfassung 1 · 28. Dezember 2026*

## Zusammenfassung

Sei $P_n$ das Produkt der ersten $n$ Primzahlen ab 2. Wir geben für $n=100,150,200$ jeweils zwei aufeinanderfolgende zu $P_n$ teilerfremde Zahlen mit Abstand 2058, 3562 und 5190 an. Damit steigen die von Weeks angegebenen Untergrenzen um 4, 4 und 18. Je eine ganze Zahl und ein kurzer Test genügen zur Prüfung. Um den Beitrag der geänderten Überdeckung zu untersuchen, prüfen wir auch jede Zuordnung der fünf Reserveprimzahlen in den drei veröffentlichten Beispielen.

## 1. Aussage

Sei $h(n)$ die kleinste positive Zahl $u$, für die jedes Intervall von $u$ aufeinanderfolgenden ganzen Zahlen mindestens eine zu $P_n$ teilerfremde Zahl enthält. Wegen der Periodizität entspricht dies dem größten Abstand zwischen zwei aufeinanderfolgenden zu $P_n$ teilerfremden Zahlen.

**Satz 1.** Es gelten die folgenden Untergrenzen. Die dritte Spalte enthält die Konstruktionen aus [1, S. 33–34], die auch in [2, S. 19] aufgeführt sind.

| $n$ | $p_n$ | Weeks | Diese Arbeit | Ausgeschlossene innere Stellen |
|---:|---:|---:|---:|---:|
| 100 | 541 | 2054 | 2058 | 2057 |
| 150 | 863 | 3558 | 3562 | 3561 |
| 200 | 1223 | 5172 | 5190 | 5189 |

Die Zeilen sind voneinander unabhängig.

**Beweis.** Sei $A$ die in Anhang A angegebene positive Zahl und $B$ die neue Untergrenze der betreffenden Zeile. Mit dem euklidischen Algorithmus erhält man

$$
\{t\in\{0,\ldots,B\}:\gcd(A+t,P_n)=1\}=\{0,B\}.
$$

Anhang A enthält die vollständige Rechnung. In den drei Intervallen liegen insgesamt 10 807 innere Stellen. Die $B-1$ aufeinanderfolgenden Zahlen ab $A+1$ sind sämtlich nicht teilerfremd zu $P_n$. Folglich ist $h(n)>B-1$. Beide Endpunkte sind teilerfremd zu $P_n$, also hat die konkrete Lücke genau die Länge $B$. $\square$

## 2. Suche nach den Zeugen

Ausgangspunkt ist der ungerade linke Endpunkt $A_0$ einer veröffentlichten Lücke der Länge $B_0$. Alle ungeraden Abstände von $A_0$ erfasst die Primzahl 2. Für gerade Abstände schreiben wir $A_0+2(t+1)$. Eine ungerade Primzahl $p$ erfasst genau die Klasse

$$
t\equiv -(A_0+2)\,2^{-1}\pmod p.
$$

Für $0\le t<B_0/2-1$ zählen wir je Primzahl die Stellen, die ausschließlich diese Primzahl erfasst. Eine Primzahl mit höchstens zwei solchen Stellen darf ihre Klasse wechseln. Diese Einteilung bleibt bei zwei vorab gewählten Änderungen bestehen. Im ersten Beispiel ändern wir die Klasse für 193 von 42 auf 29, im zweiten die für 271 von 205 auf 99.

Sei $U$ die Menge der Stellen im Zielintervall, die von den festen Primzahlen nicht erfasst werden. Jede bewegliche Primzahl bleibt in Reserve oder erhält eine Klasse, die mindestens zwei Stellen von $U$ trifft. Von $m$ beweglichen Primzahlen seien $c$ zugeteilt und $z$ Stellen noch offen. Wir minimieren

$$
F=z-(m-c).
$$

**Kriterium für die Vervollständigung.** Für $F\le0$ können wir jeder offenen Stelle eine eigene der $m-c$ freien Primzahlen zuordnen und deren Klasse passend wählen. Umgekehrt lassen sich aus einer vollständigen Überdeckung bei unveränderten festen Klassen alle beweglichen Klassen herausnehmen, die höchstens eine Stelle von $U$ treffen. Dabei entstehen höchstens so viele Lücken wie Klassen entfernt wurden. Die Darstellung erhält also die Lösbarkeit.

Ein Zufallsschritt ersetzt die Klasse einer beweglichen Primzahl oder gibt sie frei. Trefferzähler erlauben es, die Änderung von $F$ allein aus den beiden betroffenen Klassen zu ermitteln. Ein Teil der Vorschläge wählt zuerst eine offene Stelle. Verbesserungen und neutrale Schritte werden akzeptiert, eine Verschlechterung um $\Delta$ mit Wahrscheinlichkeit $\exp(-\beta\Delta)$. Der Prüfcode legt den Verlauf von $\beta$ fest. Ein erfolgloser begrenzter Lauf beweist keine Unmöglichkeit.

Anschließend verlängern wir die Überdeckung in beide Richtungen bis zu den ersten freien Stellen. Für das maximale überdeckte Intervall $[\ell,u)$ und die Klassen $r_p$ lösen wir

$$
A\equiv 1\pmod 2,\qquad A\equiv -2(r_p+1-\ell)\pmod p.
$$

Der chinesische Restsatz ist wegen der paarweise teilerfremden Moduli anwendbar. Die Lücke beträgt $2(u-\ell+1)$. Der abschließende ggT-Test benötigt keine Informationen über den Suchweg.

| $n$ | Zielintervall $[\ell,u)$ | Startwert | Erste vollständige Belegung im Wiederholungslauf |
|---:|---:|---:|---:|
| 100 | $[-1,1026)$ | 12345 | 124633 |
| 150 | $[0,1780)$ | 12345 | 117275 |
| 200 | $[-1,2591)$ | 17192 | 92437 |

Die drei erfolgreichen Suchwege wurden nach der Erkundung ausgewählt. Sie erlauben keine Schätzung von Erfolgswahrscheinlichkeit oder relativer Laufzeit.

## 3. Beitrag der geänderten Überdeckung

Weeks [1] verwendet zunächst $n-5$ Primzahlen und verteilt fünf weitere auf fünf offene Stellen. Wir rekonstruieren die drei gedruckten Beispiele für ihre ursprünglichen Ziellängen. Die Abstände beziehen sich auf das ganzzahlige Intervall vor der Kompression.

| $n$ | Ziellänge | Offene Stellen nach $n-5$ Primzahlen | Größte Lücke nach Permutation |
|---:|---:|---|---:|
| 100 | 2048 | 456, 774, 1238, 1284, 1580 | 2054 |
| 150 | 3550 | 1792, 1938, 2238, 3142, 3304 | 3558 |
| 200 | 5170 | 1602, 1660, 1738, 1756, 1840 | 5172 |

Bei jeder Reserveprimzahl haben die fünf Stellen verschiedene Reste. Jede vollständige Zuteilung ist daher bijektiv. Für jede der $5!$ Zuordnungen verlängern wir das Intervall nach beiden Seiten bis zur nächsten teilerfremden Zahl. Unter den insgesamt 360 Zuordnungen erreichen wir jeweils den gedruckten Abstand und überschreiten ihn bei festgehaltener Grundüberdeckung nie. Die Abstände aus Satz 1 liegen darüber. Andere Grundüberdeckungen und die Gesamtheit der 44 in [1] erwähnten Zwischenstände wurden in diesem Vergleich nicht geprüft.

Der Beitrag besteht in der konkreten Verbesserung gegenüber [1,2]. Überdeckungen, Reserveprimzahlen und die Rekonstruktion mittels chinesischem Restsatz finden sich bereits in [1]. Exakte Funktionswerte, neue asymptotische Abschätzungen und weltweite Priorität werden nicht beansprucht.

## Anhang A. Vollständige Zeugen und unabhängige Prüfung

Python 3 verbindet benachbarte Zeichenketten. Die Prüfung benötigt aktivierte Assertions. Probedivision erzeugt die Primzahlliste.

```python
from math import gcd, isqrt, prod

primes = [p for p in range(2, 1224)
          if all(p % q for q in range(2, isqrt(p) + 1))]
assert (primes[99], primes[149], primes[199]) == (541, 863, 1223)
rows = [
    (100, 2058, int(
        "174865956736966494729465105122395828063062122778423990461189"
        "630411906082238505331108293981093292165273575684142338495422"
        "150947386476731006579041900002657465862616081440597359530027"
        "1787820036080992408483534450786584337879"
    )),
    (150, 3562, int(
        "639530168534351108754343413347301179520005813618792944607740"
        "474595673124978507297560253565645675728762055638831538821906"
        "937769669193870339124355696735397182250653233025181615744078"
        "411439745718869315680982683763703118612549684799972270766257"
        "355266001994375309382493779331951787039160643355931582037596"
        "171200012511950676302529865525437754720223983921503146562580"
        "99"
    )),
    (200, 5190, int(
        "853991810270181164164819188686392885567812042719627588651887"
        "529981049852055342589334669788335803311574693888544497021877"
        "947529654728609645311006664050932235704579262044174751283674"
        "774614620364511058261427696950895587219851295397989844342157"
        "307765376489213936562179179815199372417579279848114962889694"
        "667881975436674150850835192905549797696427286556306776152165"
        "280241444259246667862500392890318006128632536566265418407551"
        "833155040510715527716786580779454690153730961854975772844243"
        "34317958448929239367799793738919"
    )),
]
for n, B, A in rows:
    P = prod(primes[:n])
    units = [t for t in range(B + 1) if gcd(A + t, P) == 1]
    assert units == [0, B], (n, units)
    print(n, B, len(units))
```

Das [unabhängige Sieb](review/verify.js) liest die Ziffern aus der englischen Parallelfassung, erzeugt die Primzahlen mit dem Sieb des Eratosthenes und streicht arithmetische Folgen von Abständen. Der [ggT-Prüfer mit Suchwiederholung](../jacobsthal.js) und der [Kontrollversuch](review/controls.js) laufen mit Node.js. Die [Lean-Datei](../lean/PrimorialGaps.lean) prüft mit `native_decide` die inneren Stellen und leitet die Untergrenzen für jede Länge mit der geforderten Intervalleigenschaft her. Das setzt Vertrauen in Compiler und Laufzeit voraus. Der Endpunkttest oben bestätigt zusätzlich die genaue Länge der einzelnen Lücken.

## Literatur

1. Alben Weeks, [*Computing Jacobsthal's Function on Primorials. Exact Values and Constructive Bounds*](https://hexagonmath.org/pdf/2610.00660v1#page=33), 2610.00660v1, S. 33–34, 2026.
2. Alben Weeks, [*Explicit Polynomial Bounds for Jacobsthal's Function*](https://hexagonmath.org/pdf/2611.01459v1#page=19), 2611.01459v1, S. 19, 2026.

*Transparenzhinweis.* Suche, Berechnungen, Formalisierung und Text entstanden mit erheblicher KI-Unterstützung. Eine unabhängige fachliche Begutachtung steht aus.
