---
title: Die kleinste wiederkehrende Primzahllücke
subtitle: Eine Umkehrformel für die Golomb–Keller-Konstante
author: Forschungsnotizen · Regelsuche und Primachsenraum
date: 8. Dezember 2026 · Fassung 1 zur fachlichen Prüfung
lang: de
---

Sei $p_n$ die $n$-te Primzahl. Der Limes superior $C=\limsup s_n/p_n$ des minimalen ganzzahligen Exponenten $s_n$ in der effektiven Golomb–Keller-Rekurrenz bestimmt die kleinste unendlich oft auftretende Lücke $D$ zwischen aufeinanderfolgenden Primzahlen. Die Umkehrformel lautet

$$ D=2\left\lfloor\frac{-\log(1-e^{-C})}{2C}\right\rfloor . $$

Ein bewiesenes Intervall für $C$ von höchstens $1/20\,000$ Breite würde $D$ eindeutig festlegen. Der Wert von $D$ bleibt offen. Alle Logarithmen sind natürlich.

## Von der Primzahllücke zur Exponentenkonstante

**Satz.** Für reelles $t\ge2$ sei $a(t)$ die eindeutige positive Lösung von $e^{-a}+e^{-ta}=1$. Mit $D=\liminf (p_{n+1}-p_n)$ gilt

$$ a(D+1)\le C\le a(D). $$

Der Satz von Polymath8b liefert $D\le246$ [2]. Die Primzahllücken sind ab der zweiten Primzahl gerade. Also ist $D$ eine gerade ganze Zahl, die als Lücke unendlich oft vorkommt. Ab einem gewissen Index sind alle Lücken mindestens $D$.

**Lokaler Vergleich.** Sei $q=p_{n+1}$ und $P_n=\prod_{i=1}^{n}p_i$. Für reelles $s>1$ setze

$$ S_n(s)=\sum_{\substack{m\ge q\\\gcd(m,P_n)=1}}m^{-s},\quad h_n(s)=S_n(s)^{-1/s},\quad F_n(s)=(q-1)^s S_n(s). $$

Wegen des Summanden $q^{-s}$ und der weiteren positiven Beiträge gilt $h_n(s)<q$. In $F_n(s)$ hat jeder Summand die Basis $(q-1)/m<1$. Die Summe fällt stetig und streng von unendlich auf null. Es gibt also genau ein $\tau_n>1$ mit $F_n(\tau_n)=1$. Für die gewöhnliche Aufrundung gilt

$$ \lceil h_n(s)\rceil=q\quad\Longleftrightarrow\quad h_n(s)>q-1\quad\Longleftrightarrow\quad F_n(s)<1\quad\Longleftrightarrow\quad s>\tau_n. $$

Am Rand gilt $h_n(\tau_n)=q-1$. Der kleinste zulässige ganzzahlige Exponent ist daher $s_n=\lfloor\tau_n\rfloor+1$ mit $0<s_n-\tau_n\le1$, auch bei ganzzahligem Schwellenwert. Dies entspricht Lemma 7 und Definition 8 bei Cloitre [1]. Wegen $q/p_n\to1$ folgt $C=\limsup\tau_n/q$.

Für $n=2$ gilt beispielsweise $P_n=6$ und $q=5$. Die Summen erfüllen $1/16<S_2(2)<1/9$ und $1/125<S_2(3)<1/64$. Das Aufrunden ergibt somit 4 für $s=2$ und 5 für $s=3$. Der Prüfer weist beide Vergleiche direkt anhand der definierenden Summe nach.

Für festes $c>0$ sei $x=e^{-c}$. Der Summand bei $m=q+h$ konvergiert für festes $h$ und wachsendes $q$ gegen $x^{h+1}$. In jedem festen Fenster $0\le h\le L$ sind die Beiträge schließlich sämtlich prim, denn zusammengesetzte zu $P_n$ teilerfremde Zahlen sind mindestens $q^2$. Für die restlichen Summanden liefert $\log(1+h/q)\ge h/(2q)$ für $h\le q$ und ein Integral für $h>q$ die Schranke

$$ \sum_{h>L}e^{-ch/2}+\frac{q\,2^{1-cq}}{cq-1}\qquad(q\text{ hinreichend groß}). $$

\newpage

Man lässt zuerst $q$, dann $L$ wachsen. Bleibt die lokale Masse $\sum x^{h+1}$ jedes hinreichend späten Fensters unter einer gemeinsamen Schranke $A<1$, folgt schließlich $F_n(cq)<1$ und damit $C\le c$. Umgekehrt genügt eine endliche, unendlich oft wiederkehrende Gruppe von Offsets mit Masse größer eins für $C\ge c$.

**Beweis der Umkehrformel.** Bei den unendlich vielen Paaren im Abstand $D$ liefern die Offsets $0,D$ die Masse $x+x^{D+1}$. Sie übersteigt eins für $c<a(D+1)$. Für die Gegenrichtung liegt die $j$-te Primzahl nach jeder hinreichend großen Anfangsprimzahl frühestens bei Offset $jD$. Die Masse wird daher durch $x/(1-x^D)$ beschränkt. Für $c>a(D)$ ist diese Schranke kleiner als eins. Der lokale Vergleich und der Grenzübergang in $c$ ergeben beide Ungleichungen des Satzes.

Die Funktion $a$ ist streng fallend. Ihre Umkehrung in diesem Bereich lautet $J(c)=-\log(1-e^{-c})/c$. Also gilt $D\le J(C)\le D+1$. Weil $D$ gerade ist, bleibt $\lfloor J(C)/2\rfloor=D/2$ einschließlich beider Randpunkte.

Die Tabelle zeigt für die ersten drei möglichen Lücken die notwendige Einschließung aus dem Satz und ihre nach außen gerundeten Grenzen.

| $D$ | Exaktes Intervall | Gerundete äußere Grenzen |
|---:|:---|:---|
| 2 | $[a(3),a(2)]$ | $0{,}382245<C<0{,}481212$ |
| 4 | $[a(5),a(4)]$ | $0{,}281199<C<0{,}322285$ |
| 6 | $[a(7),a(6)]$ | $0{,}227472<C<0{,}250914$ |

## Welche Genauigkeit würde den Abstand bestimmen?

Die beiden möglichen Werte $D$ und $D+2$ liefern getrennte Intervalle für $C$. Ihre Distanz ist $a(D+1)-a(D+2)$. Implizite Differentiation ergibt für $2\le t\le246$

$$ -a'(t)=\frac{a(t)}{t+1/(e^{a(t)}-1)}>\frac{1}{64\cdot310}>\frac{1}{20\,000}. $$

Dazu genügt $a(t)\ge a(246)>1/64$. Bei $s=1/64$ gelten $e^{-s}>1-s$ und $e^{-246s}>e^{-4}>1/64$. Ihre Summe übersteigt eins. Aus $e^{a(t)}-1>a(t)$ folgt die Abschätzung des Nenners. Integration über eine Strecke der Länge eins liefert den angegebenen Abstand für jedes Paar benachbarter Intervalle. Die Genauigkeitsangabe erfordert eine Schranke für den Limes superior selbst. Endlich viele gemessene Verhältnisse $s_n/p_n$ liefern sie für sich genommen nicht.

## Die Alternative für Primzahlzwillinge

Bei unendlich vielen Zwillingen gilt $D=2$ und $C\ge a(3)=0{,}382245085840\ldots$. Den Zusammenhang dieser Richtung mit der supergoldenen Zahl untersuchte Cloitre [1]. Bei nur endlich vielen Zwillingen sind alle hinreichend späten Lücken mindestens vier. Die geometrische Abschätzung in [3] gibt $C\le a(4)=0{,}322284615971\ldots$ und damit das frühere Trennkriterium $C>\log(10/7)$. Die Zulässigkeit der lokalen Muster verschärft diese obere Schranke.

Eine bei null beginnende Offsetmenge heißt *zulässig*, wenn für jede Primzahl mindestens eine Restklasse fehlt. Eine solche Menge enthält ausschließlich gerade Offsets. Konstruiere $G_4$ von null an, indem jeder folgende Offset aufgenommen wird, sobald die Aufnahme die Zulässigkeit und einen Abstand von mindestens vier zum Vorgänger erhält. Die Folge beginnt mit $0,4,10,16,22,30,34,42,46,52,60$. Jeder Präfix mit $m$ Elementen erlaubt weitere Offsets. Jedes genügend große Vielfache des Produkts der Primzahlen bis $m+1$ trifft bei diesen nur die schon belegte Nullklasse. Für größere Primzahlen reichen $m+1$ Elemente zum Besetzen aller Klassen nicht aus. Die Vereinigung ist zulässig, weil eine Verletzung schon endlich viele Zeugen hätte.

\newpage

**Extremale Masse.** Schreibe $M_H(x)=\sum_{h\in H}x^{h+1}$. Für $0<x\le3/4$ maximiert $G_4$ die Masse eindeutig unter allen normalisierten zulässigen Mengen mit Mindestabstand vier. Am ersten abweichenden Offset $d$ muss $G_4$ den Offset enthalten. Hätte der Algorithmus $d$ abgelehnt, würde derselbe endliche Verstoß jede Menge mit gemeinsamem früheren Präfix ausschließen. Der konkurrierenden Menge fehlt somit der Beitrag $x^{d+1}$. Ihre späteren Einträge beginnen frühestens bei $d+2$ und liegen mindestens vier auseinander. Bezogen auf den fehlenden Beitrag ergeben sie höchstens

$$ \frac{x^2}{1-x^4}\le\frac{144}{175}<1. $$

Die Gleichung $M_{G_4}(r)=1$ hat genau eine Lösung in $(0,1)$, denn die Masse steigt dort stetig von null auf unendlich. Schon die ersten vier Summanden ergeben bei $3/4$ den Wert $17816499651/17179869184>1$, also ist $r<3/4$. Die zugehörige Grenze $b=-\log r$ ist scharf für die kombinatorische Klasse. Die Wurzeln endlicher Greedy-Präfixe mit mindestens zwei Elementen fallen gegen $r$, wie die Monotonie und die Konvergenz der Massensummen bei jedem festen $x<1$ zeigen.

Für festes $L$ ist ein an einer Primzahl $q>L+1$ verankertes Primzahlfenster zulässig. Bei jeder Primzahl bis zur Zahl der Offsets fehlt die Klasse $-q$, da alle Werte $q+h$ größere Primzahlen sind. Bei größeren Primmoduln gibt es mehr Restklassen als Offsets. Bei endlich vielen Zwillingen besitzt jedes hinreichend späte Fenster auch Mindestabstand vier. Für $c>b$ gilt $M_{G_4}(e^{-c})<1$ gleichmäßig als Schranke für alle diese Fenster. Der lokale Vergleich liefert $C\le b$.

Das Prüfprogramm klammert $b$ zwischen $0{,}30339910734628192908$ und $0{,}30339910734628206453$ ein. Damit ist das offene Intervall $(b,a(3))$ für $C$ ausgeschlossen. Insbesondere gilt **$C>0{,}31$ genau dann, wenn es unendlich viele Primzahlzwillinge gibt**. Die unbekannte Wiederkehr der kombinatorischen Extremalmuster ist für diese Implikation entbehrlich.

## Herkunft und Reproduktion

Aus Polymath8b [2] folgt $C\ge a(247)=0{,}0166210010\ldots$. Übernimmt man die Schranke $D\le176$ des Preprints von Song und Yue [4], folgt $C\ge a(177)=0{,}02170167756807772614\ldots$. Der Siebsatz stammt von diesen Autoren. Hier wird seine Konsequenz für die Exponentenkonstante bestimmt. Die übrigen Resultate dieser Notiz verwenden für die Endlichkeit und Genauigkeit nur $D\le246$.

[1] B. Cloitre, [*An effective analytic recurrence for prime numbers*, v2, Lemma 7, Definition 8 und Satz 15](https://arxiv.org/html/2508.02690v2), 2025. [2] D. H. J. Polymath, [*Variants of the Selberg sieve, and bounded intervals containing many primes*](https://doi.org/10.1186/s40687-014-0012-7), 2014.

[3] Primachsenraum und Regelsuche, [Golomb–Keller, Review-Entwurf v6](../golomb-keller/Golomb_Keller_v6_Review_Draft.pdf), 20. November 2026, insbesondere die Abschnitte zum lokalen Transfer und zur Zwillingsdichotomie. [4] Z. Song und S. Yue, [*Bounded Gaps Between Primes: An Upper Bound of 176*, v1](https://arxiv.org/abs/2612.03693v1), 2. Dezember 2026.

[Prüfprogramm](verify.py) · [Reproduktionsanleitung](README.md). Die neuen Folgerungen und das Prüfprogramm entstanden mit erheblicher KI-Unterstützung. Unabhängige fachliche Begutachtung und Klärung der Literaturpriorität stehen aus.
