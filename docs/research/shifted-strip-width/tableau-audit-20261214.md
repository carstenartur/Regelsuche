# Fokussierte Prüfung der Tableau-Minimalordnung — 14. Dezember 2026

## Ergebnis und Umfang

Der bestehende Beweis der exakten Rekurrenzordnung
$p_{\rm odd}(m)$ für die ursprüngliche verschobene Streifenquelle hält
den hier getrennt nachvollzogenen Prüfungen stand. Insbesondere macht
die Kollision charakteristischer Grenzwerte bei Höhe 18 die untere
Ordnungsgrenze nicht unwirksam: Die zugehörigen rationalen
Differenzmoduln bleiben verschieden.

Auf dieser Grundlage ergänzt
[fixed-rank-minimality.md](fixed-rank-minimality.md) einen neuen Schritt:
Für jede ungerade Kopienzahl $m$ und alle festen positiven Randabstände
$a,b$ hat auch $B_m^{(n)}(a,n-b+1)$ exakt Ordnung $p_{\rm odd}(m)$.
Der vorherige Stand enthielt für diese gewichteten Quellen nur die obere
Schranke. Die Ergänzung beweist die notwendige Nichtnullkoordinate
allgemein und implementiert den gewichteten Projektor.

Dies ist eine fokussierte interne Prüfung mit einem ausformulierten
Beweis und unabhängigen exakten Kontrollrechnungen. Eine externe
fachliche Begutachtung oder vollständige Prioritätsrecherche wird damit
nicht behauptet.

**Geprüfter Repository-Stand:**
[`carstenartur/Regelsuche@f7f57246bfe2d676bea578476c8393296b8643f1`](https://github.com/carstenartur/Regelsuche/tree/f7f57246bfe2d676bea578476c8393296b8643f1/docs/research/shifted-strip-width).
Die vorgeschlagene Ergänzung überschreibt weder die veröffentlichte
Datei `shifted-strips-v1.pdf` noch deren ursprünglichen TeX-Quelltext.

## 1. Was am bestehenden Minimalitätsargument geprüft wurde

| Beweisstelle | Nachvollzogener entscheidender Punkt | Ergebnis |
| --- | --- | --- |
| Stokesreduktion | Die ausgezeichnete Kante hat positiven Überschuss; ihr Gewicht verschwindet auch bei $q=0$ auf dem einzigen nicht tangential behandelten Gleichheitsrand. | Kein fehlender Randterm an $q=0$ gefunden. |
| Polband | Beim ungewichteten Verschiebungssystem entstehen Nullstellen der Divisoren nur in $(-2,-1]$. Gerade Teilwege behalten mindestens eine überschüssige Kante. | Das für das rationale Polargument benötigte halboffene Band ist begründet. |
| Rationale Unterscheidbarkeit | Die größte ungerade Teilgröße mit unterschiedlicher Multiplizität besitzt einen eigenen Polorbit. | Keine Voraussetzung paarweise verschiedener Grenzwerte nötig. |
| Nichtspaltbarkeit | Die möglichen äußersten Pole einer rationalen Lösung würden zwei Divisornullstellen im Abstand mindestens eins verlangen; danach schließt das Verhalten im Unendlichen auch polynomiale Lösungen aus. | Der inhomogene rationale Lösungsfall ist ausgeschlossen. |
| Tatsächliche Pfadfolgen | Die Induktion über die Dreiecksmatrix verwendet den Polbeweis und eine polynomiale untere Schranke positiver Pfadintegrale. | Die Argumentation betrifft tatsächliche Folgen, auch modulo endlich vieler Anfangswerte. |
| Untermodulsatz | Die einfachen Faktoren sind paarweise verschieden und kommen je einmal vor; ein fehlender unmittelbarer Nachfolger würde eine nichtspaltbare Zweischicht-Erweiterung spalten. | Der Schritt von Quellkoordinaten zur vollen Minimalordnung ist begründet. |
| Ursprüngliche Quelle | Bei ungeradem $m$ trägt der volle offene Weg bei; bei geradem $m$ sind alle gröbsten Zweiteilungen als rationale Funktionen ungleich null. | Endliche Nullstellen einzelner Koeffizienten widersprechen der Minimalität nicht. |

Die zugrunde liegenden Beweistexte sind
[fence-algebra.md](fence-algebra.md),
[fence-covers.md](fence-covers.md),
[refinement-submodules.md](refinement-submodules.md) und
[exact-height-order.md](exact-height-order.md).

### Die Grenzwurzelkollision bei Höhe 18 explizit

Für einen ungeraden Teil $k$ lautet der Diagonalmultiplikator

$$
 r_k(q)=\frac{(-1)^{(k-1)/2}}{k^k}
        \frac{(q+1)^{k-1}}
             {\prod_{t=1}^{k-1}(q+1+t/k)}.
$$

Die beiden Partitionen $(9,1^9)$ und $(3^6)$ haben denselben positiven
Grenzwert $3^{-18}$. Trotzdem gilt

$$
 \frac{r_9(q)}{r_3(q)^6}
 =\frac{(q+4/3)^5(q+5/3)^5}
 {(q+1)^4(q+10/9)(q+11/9)(q+13/9)(q+14/9)(q+16/9)(q+17/9)}.
$$

Im Verschiebungsorbit $-1/9+\mathbb Z$ besitzt dieser Quotient genau einen
einfachen Pol und keine Nullstelle. Die Summe der Divisorordnungen ist
also $-1$. Für einen rationalen Shiftquotienten $t(q+1)/t(q)$ ist diese
Summe auf jedem Orbit null, weil die Beiträge teleskopieren. Die beiden
eindimensionalen Differenzmoduln sind somit nicht isomorph.

Für zwei beliebige Partitionen benutzt man genauso die größte Teilgröße
mit unterschiedlicher Multiplizität. Größere Teile heben sich auf;
kleinere Teile haben auf dem betreffenden Orbit keinen Pol. Die
Grenzwurzelkollision ist daher kein Gegenbeispiel zur Minimalordnung.

### Warum die Nichtspaltbarkeit auch eine rationale Hebung ausschließt

Für eine unmittelbare Dreifachverfeinerung $\mu\lessdot\lambda$ ist
$A_{\lambda\mu}\ne0$. Eine spaltende Gerade würde eine rationale Lösung
von

$$
 r_\mu(q)f(q+1)-r_\lambda(q)f(q)=A_{\lambda\mu}(q)
$$

erfordern. Nach Beseitigung der Nenner liegen alle Nullstellen der
beiden Koeffizientenpolynome in $(-2,-1]$. Hätte $f$ im selben Orbit einen
ersten Pol $z$ und einen letzten Pol $z+d$, müssten die Koeffizienten
bei $z-1$ beziehungsweise $z+d$ verschwinden. Ihr Abstand $d+1\ge1$
passt nicht in dieses halboffene Band. Also wäre $f$ ein Polynom.

Unter einer echten Verfeinerung steigt der Betrag des nichtverschwindenden
Diagonalgrenzwerts strikt, da für eine Zerlegung $k=a_1+\cdots+a_s$
mit $s\ge2$ die Ungleichung $\prod_i a_i^{a_i}<k^k$ gilt. Die linke Seite
der ursprünglichen Gleichung hätte damit für $f\ne0$ den Grad von $f$,
während die rechte Seite gegen null geht. Auch $f=0$ ist wegen
$A_{\lambda\mu}\ne0$ unmöglich. Die entscheidende Ungleichheit der
Grenzwerte wird hier nur zwischen einer Partition und einer echten
Verfeinerung verwendet; die oben kollidierenden Partitionen sind kein
solches Paar.

## 2. Der neue Beweisschritt und seine Kontrolle

Die bisherige gewichtete Reduktion bewies die Zugehörigkeit zur
$p_{\rm odd}(m)$-dimensionalen Basis. Sie bewies noch nicht, dass die
gewichtete Quelle sämtliche nötigen gröbsten Koordinaten trifft.

Die Ergänzung hält die endpointbezogenen Gewichte als
$\prod z_v^{\alpha_v}(1-z_v)^{\beta_v}$. Das Eulerfeld erzeugt dann
nichtnegative Gewichtsabsenkungen. Bei ungeradem $m$ ist die einzige
gröbste Koordinate die des vollen offenen Weges; jede den Weg erhaltende
Vergleichskontraktion hat bei festgehaltener Orientierung den Faktor
$+2$. Der verbleibende gewichtete Pfad hat als gröbsten Koeffizienten
einen strikt positiven Dirichlet-Momentfunktional. Diese letzte Aussage
verhindert die sonst mögliche Aufhebung durch negative Koeffizienten
der abschließenden Stokesreduktion. Ein expliziter positiver Zweig
garantiert schließlich die strikte Positivität der gesamten Koordinate.

Das Argument wird in der neuen Notiz mit dem unveränderten
Untermodulsatz verbunden. Die tatsächliche neue Aussage lautet
**alle festen Randabstände, alle ungeraden Kopienzahlen**. Sie ist keine
neue Herleitung der schon bekannten D-Finitheit.

Die beigefügte Prüfausgabe `weighted-rank-verification.txt` enthält:

- 18 exakte Vergleiche mit dem bisherigen ungewichteten Projektor;
- 72 Vergleiche gewichteter Integralwerte mit einer unabhängigen
  Ordnungs-Idealzählung der Rangereignisse;
- 72 Vergleiche nach Vertauschen der beiden Randabstände;
- 72 verworfene, gezielt um eine Basiskoordinate veränderte Quellen;
- rationale Nichtnullzeugen sämtlicher gröbster Koordinaten für
  $m=2,\ldots,6$ und $(a,b)=(2,1),(2,2),(3,1)$.

Die letzten Zeugen beweisen für die genannten geraden Fälle ebenfalls
die volle Ordnung für **alle** Stichprobengrößen: Der Projektor berechnet
eine wohldefinierte rationale Koeffizientenfunktion, deren reguläre
Nichtnullauswertung ihr identisches Verschwinden ausschließt. Es wird
keine Folge aus endlich vielen Werten extrapoliert. Umgekehrt würde
eine einzelne Nullauswertung keine Identität beweisen. Schon bei der
ursprünglichen ungewichteten Höhe acht verschwindet die Koordinate
$(3,5)$ an $q=0$, aber nicht identisch.

## 3. Abgrenzung der Herkunft

Das gelesene Ausgangsmanuskript ist
[`ipitchford/order-statistic-rank-concordance-shifted-strips@61279a28e2b66a204d243d390acb61b1f0e714c2`](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex),
DOI [10.5281/zenodo.24724638](https://doi.org/10.5281/zenodo.24724638),
veröffentlicht über
[Evidence Press](https://www.evidencepress.org/releases/order-statistic-rank-concordance-shifted-strips/).
Es enthält bereits die Rangereignisidentität, D-Finitheit bei fester
Zeilenzahl und die Behandlung beliebiger fester Zeilenversätze.
Diese Resultate sind nicht neu durch die vorliegende Ergänzung.

Im gelesenen Inhaltsverzeichnis von
[`openai/math@0a7d702ba75db81ba09de7600adeefcd637588c1`](https://github.com/openai/math/blob/0a7d702ba75db81ba09de7600adeefcd637588c1/CONTENTS.md)
wurde kein direkter Eintrag zu diesem Tableau- oder Rangkonkordanzprojekt
gefunden. Das ist keine umfassende negative Herkunftsbehauptung.
Es reicht jedoch nicht als Grundlage dafür, diese konkrete Erweiterung
als Folgeresultat eines Manuskripts aus `openai/math` einzureichen.
Zunächst gehört die Ergänzung zum vorhandenen Regelsuche-Nachweis und
zu dem tatsächlich belegten Ausgangsmanuskript. Eine spätere externe
Mitteilung sollte sich auf einen ausdrücklich identifizierten
Ausgangssatz und die dortige Annahmepraxis beziehen.

## 4. Offene Punkte und echte Grenzen

Für gerade Kopienzahl und beliebige feste Randabstände enthält diese
Ergänzung keinen allgemeinen Nichtverschwindungssatz. Dort gibt es
mehrere gröbste Zweiteilungen und bereits in der ungewichteten Quelle
subtraktive Beiträge. Die neuen endlichen Quellenzertifikate dürfen nicht
als Lösung sämtlicher gerader Fälle dargestellt werden.

Die minimale Ordnung für beliebige feste Zeilenversätze ist eine andere
Frage. Eine pauschal unveränderte Ordnung $p_{\rm odd}(m)$ wäre falsch:
Gleiche Versätze ergeben rechteckige Tableaux, deren Hakenlängenformel

$$
 f^{(n^m)}=(mn)!\prod_{i=0}^{m-1}\frac{i!}{(n+i)!}
$$

einen rationalen Shiftquotienten und damit Ordnung eins besitzt.
Für ungerades $m\ge3$ ist $p_{\rm odd}(m)>1$. Welche Versatzklassen
welche Koordinaten erzeugen, benötigt eine eigene Quellprojektion.

Ein allgemeiner minimaler Polynomgrad der Rekurrenzkoeffizienten wurde
hier nicht bestimmt. Auch ein kleiner Basisrang garantiert keine kleinen
ganzzahligen Koeffizienten. Der konkrete algorithmische Fortschritt ist
ein reproduzierbarer exakter gewichteter Projektor auf der bereits
vorhandenen Pfadbasis, nicht eine neue allgemeine Leistungsbehauptung
über beliebige Tableauformen.
