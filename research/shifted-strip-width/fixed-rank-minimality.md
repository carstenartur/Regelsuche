# Exakte Minimalordnung bei festen Randrängen und ungerader Kopienzahl

Diese Ergänzung schließt die Lücke zwischen der bereits bewiesenen
[Ordnungsobergrenze für feste Randränge](rank-statistics.md) und dem
[Minimalordnungssatz für die ursprüngliche Streifenquelle](exact-height-order.md).
Sie verwendet den vorhandenen Pfadraum und den
[Untermodulsatz](refinement-submodules.md). Der neue Schritt ist ein
Positivitätsbeweis für die gröbste **gewichtete** Quellkoordinate.

## 1. Aussage und Voraussetzungen

Seien $a,b\ge1$ feste ganze Zahlen. Für jede Stichprobengröße $n\ge a+b$
seien $X=U_{(a)}$ und $Y=U_{(n-b+1)}$ die beiden Ordnungsstatistiken einer
Stichprobe aus einer gemeinsamen stetigen Verteilung. Für $m$ unabhängige
Kopien des Paares setze

$$
 s(z_1,\ldots,z_m)=\prod_{i<j}\operatorname{sgn}(z_j-z_i),\qquad
 B_m^{(n)}(a,n-b+1)=\mathbb E[s(X_1,\ldots,X_m)s(Y_1,\ldots,Y_m)].
$$

Die gemeinsame Verteilung und die Definition sind dieselben wie im
[Ausgangsmanuskript zur Rangkonkordanz](https://github.com/ipitchford/order-statistic-rank-concordance-shifted-strips/blob/61279a28e2b66a204d243d390acb61b1f0e714c2/manuscript.tex).
Die stetige Ausgangsverteilung beeinflusst das Funktional nicht; man darf
gleichverteilte Beobachtungen auf $[0,1]$ verwenden.

**Satz.** Ist $m\ge1$ ungerade, so hat die Folge
$n\mapsto B_m^{(n)}(a,n-b+1)$ minimale homogene lineare Rekurrenzordnung

$$
                              p_{\mathrm{odd}}(m)
$$

über $\mathbb Q(n)$. Dabei bezeichnet $p_{\mathrm{odd}}(m)$ die Anzahl
der Partitionen von $m$ in positive ungerade Teile. Die untere Schranke
gilt auch, wenn die Rekurrenz nur für alle hinreichend großen $n$ verlangt
wird. Insbesondere bleibt die volle Ordnung erhalten, wenn beide festen
Ränge von den Extremen ins Innere verschoben werden.

Hier sind $a,b,m$ fest; die Behauptung behandelt keine mit $n$ wachsenden
Randabstände. Für $m=1$ ist das Funktional konstant eins und seine
homogene Minimalordnung eins. Im Folgenden genügt deshalb $m\ge3$.

## 2. Der bereits vorhandene Differenzmodul

Setze $q=n-a-b\ge0$. Ohne den Dichtevorfaktor lautet die Quelle

$$
 I_{m,a,b}(q)=\int_{0<x_i<y_i<1}
 s(x_1,\ldots,x_m)s(y_1,\ldots,y_m)
 \prod_{i=1}^{m}x_i^{a-1}(y_i-x_i)^q(1-y_i)^{b-1}\,dx\,dy .
$$

Mit dem von null verschiedenen Polynom

$$
 C_{a,b}(q)=\frac{\prod_{h=1}^{a+b}(q+h)}{(a-1)!(b-1)!}
$$

gilt $B_m^{(n)}=C_{a,b}(q)^m I_{m,a,b}(q)$.

Für ungerades $k$ sei $J_k(q)$ das vorhandene alternierende Pfadmoment:
$z_0=0$, $z_k=1$, $0\le z_i\le1$,
$z_0\le z_1\ge z_2\le\cdots\le z_k$, und

$$
 g_i=(-1)^{i-1}(z_i-z_{i-1}),\qquad
 J_k(q)=\int\prod_{i=1}^{k}g_i^q\,dz_1\cdots dz_{k-1},\qquad J_1=1.
$$

Für eine ungerade Partition $\lambda$ von $m$ setze
$J_\lambda=\prod_{k\in\lambda}J_k$. Aus der
[gewichteten Projektion](rank-statistics.md) und der
[Unabhängigkeit der tatsächlichen Pfadfolgen](fence-algebra.md) folgt

$$
 I_{m,a,b}(q)=\sum_{\lambda\vdash_{\rm odd}m}
                  c_\lambda(q)J_\lambda(q),\qquad c_\lambda\in\mathbb Q(q).
$$

Diese rationale Darstellung ist eindeutig, auch für Folgen, die nur
schließlich verglichen werden. Der Raum
$V_m=\bigoplus_\lambda\mathbb Q(q)J_\lambda$ hat Dimension
$p_{\mathrm{odd}}(m)$ und ist unter $E:f(q)\mapsto f(q+1)$ stabil.

Der [Untermodulsatz](refinement-submodules.md) besagt genauer:
Die stabilen Unterräume sind genau die Koordinatenräume, deren
Partitionsmengen mit jeder Partition sämtliche Verfeinerungen enthalten.
Ein Vektor erzeugt daher genau dann ganz $V_m$, wenn seine Koordinate in
jeder gröbsten Partition ungleich null ist. Für ungerades $m$ gibt es
nur die gröbste Partition $(m)$. Zum Beweis des Satzes genügt somit

$$
                             c_{(m)}(q)\not\equiv0.
$$

Wir beweisen sogar $c_{(m)}(q)>0$ für jedes reelle $q\ge0$, für das die
hier beschriebenen rationalen Reduktionskoeffizienten ausgewertet werden.
Das ist eine Aussage über eine **Basiskoordinate**, nicht nur über die
Positivität des ursprünglichen Integrals.

## 3. Nur der volle offene Pfaffianweg ist relevant

In der [gepaarten Pfaffianentwicklung](odd-partition-theorem.md) werden
Intervallkanten $W$ mit Kern $(y-x)_+^q$ und Vergleichskanten $S$ mit Kern
$\operatorname{sgn}(z_{\rm next}-z_{\rm previous})$ zusammengesetzt.
Bei ungeradem $m$ besitzt jeder Term genau einen offenen Weg ungerader
Intervalllänge und eine Menge von Kreisen gerader Intervalllänge.
Die zusätzliche Dichte ist ein Produkt identischer lokaler
Koordinatengewichte; die Entwicklung und ihre Multiplizitäten ändern sich
deshalb nicht.

Jede Komponente projiziert auf Pfadprodukte gleichen Gesamtgewichts.
Ein Kreis gerader Größe liefert mindestens zwei ungerade Teile.
Damit kann nur der einzelne offene Weg mit allen $m$ Intervallkanten
die Koordinate $J_m$ erreichen. Seine signierte Multiplizität ist $m!$.
Man durchläuft ihn vom freien unteren zum freien oberen Ende:

$$
                         W\,S\,W\,S\,\cdots\,S\,W .
$$

Er besitzt $m-1$ Vergleichskanten. An jeder unteren Koordinate steht
$z^{a-1}$, an jeder oberen Koordinate $(1-z)^{b-1}$.

Sobald ein innerer Anschlag den Weg teilt, entstehen mindestens zwei
Komponenten mit je mindestens einer Intervallkante. Die Reduktion kann
diese Komponenten nicht wieder verbinden. Weil die Gesamtlänge ungerade
ist, entstehen am Ende mindestens drei ungerade Teile. Solche Zweige
tragen nicht zu $J_m$ bei. Dasselbe gilt für alle Quellen mit zusätzlichen
Kreisen. Im Folgenden betrachten wir daher ausschließlich die Zweige,
die den ganzen offenen Weg erhalten.

## 4. Gewichtete Eulerreduktion ohne negative Absenkungskoeffizienten

Wir halten sämtliche Gewichte in der Form

$$
              P(z)=\prod_v z_v^{\alpha_v}(1-z_v)^{\beta_v},
              \qquad \alpha_v,\beta_v\in\mathbb Z_{\ge0}.
$$

Hier ist keine Normierung durch Binomialkoeffizienten gemeint. Produkte,
Vergleichskontraktionen und überlebende Anschläge bleiben in dieser Form.
Bei $z=0$ verschwindet ein Gewicht mit $\alpha>0$, sonst ist es eins;
bei $z=1$ verschwindet es mit $\beta>0$, sonst ist es eins. Festgesetzte
Gewichte werden anschließend entfernt.

Wie im ursprünglichen Projektor dilatieren wir jede $W$-Komponente um
eins, wenn sie den festen oberen Endpunkt trägt, und sonst um null.
Für ihre Koordinaten gilt $V_v=z_v-c_v$, $c_v\in\{0,1\}$. Da ein
$W$-Kantenpaar dasselbe Zentrum besitzt, ist
$V\cdot\nabla g=g$. Das gilt auch auf dem Rand $g=0$; dort ist das Feld
tangential. Deshalb erzeugt $q=0$ keinen übersehenen Intervallrandterm.

Für einen einzelnen Gewichtsfaktor gilt genau

$$
 (z-c)\frac{d}{dz}\bigl(z^\alpha(1-z)^\beta\bigr)
 = (\alpha+\beta)z^\alpha(1-z)^\beta
   -\alpha c\,z^{\alpha-1}(1-z)^\beta
   -\beta(1-c)z^\alpha(1-z)^{\beta-1}.
$$

Mit $D$ freien Koordinaten, $k$ Intervallkanten und
$w=\sum_v(\alpha_v+\beta_v)$ lautet der Divisor folglich
$D+kq+w$. Nach Übertragen der letzten beiden Terme auf die rechte Seite
sind alle gewichtsabsenkenden Koeffizienten nichtnegativ: bei Zentrum eins
$\alpha_v$, bei Zentrum null $\beta_v$. Die Anschlagskoeffizienten sind
null oder eins. Beim Zusammenziehen einer Vergleichskante addieren sich
die beiden Paare $(\alpha,\beta)$.

Solange das obere Ende frei ist, liegen alle Zentren bei null.
Unter den den ganzen Weg erhaltenden Anschlägen ist nur dessen Festsetzen
auf eins möglich. Anschließend liegt genau am nächsten Vergleich links
der bereits erreichten Komponente das Zentrum null und rechts das Zentrum
eins. Der Vergleichskontraktionskoeffizient ist

$$
                            2(c_{\rm right}-c_{\rm left})=+2.
$$

Nach dieser Kontraktion wandert die Komponente mit Zentrum eins nach
links. Alle folgenden den Weg erhaltenden Vergleichskontraktionen haben
ebenfalls Koeffizient $+2$. Der untere Endpunkt kann erst dann bei null
festgesetzt werden, wenn diese Komponente ihn erreicht hat.
Die Entfernung eines Vergleichs neben einem festen Anker tritt auf
diesen ungeteilten Zweigen nicht auf: Die Endkanten sind stets $W$.
Jeder andere Anschlag ist ein bereits ausgeschlossener innerer Schnitt.

Damit sind alle Koeffizienten auf ungeteilten Zweigen vor dem letzten
reinen Pfad nichtnegativ. Die Divisoren sind für $q\ge0$ strikt positiv:
Ein noch zu reduzierender Zustand hat mindestens eine freie Koordinate;
ein vollständig verankerter reiner ungerader Pfad wird stattdessen im
nächsten Abschnitt behandelt. Gewichtsabsenkung senkt $w$, Anschläge und
Kontraktionen senken die freie Dimension. Die Rekursion terminiert.

## 5. Der letzte gewichtete Pfad: ein positiver Dirichlet-Momentfunktional

Es bleibt zu zeigen, dass ein reiner, beidseitig verankerter Pfad der
ungeraden Länge $k$ mit einem solchen Gewicht ebenfalls einen
nichtnegativen $J_k$-Koeffizienten hat. Dies folgt **nicht** allein aus der
Positivität seines Integranden: Bei einer Basisentwicklung sind negative
Koeffizienten grundsätzlich möglich.

Für $e=(e_1,\ldots,e_k)\in\mathbb Z_{\ge0}^k$ bezeichne $H_k(e)$ das
Pfadintegral mit Kantenexponenten $q+e_i$. Modulo Produkte echter
Verfeinerungen liefert die vorhandene
[Stokesreduktion](fence-algebra.md), angewandt auf eine Kante $e_j>0$,

$$
 [J_k]H_k(e)=
 \frac{(-1)^{j-1}(q+e_j)}{k(q+1)+|e|-1}
 [J_k]H_k(e-\mathbf e_j).
$$

Alle Randterme teilen den Pfad und verschwinden in diesem Quotienten.
Die Herleitung gilt unverändert für beliebige nichtnegative Überschüsse,
da auf der ausgezeichneten Gleichheitsfläche $g_j=0$ der Exponent
$q+e_j\ge1$ ist. Mit $[J_k]H_k(0)=1$ folgt induktiv

$$
 [J_k]H_k(e)=
 (-1)^{\sum_{j\,\mathrm{gerade}} e_j}
 \frac{\prod_{j=1}^{k}(q+1)_{e_j}}
      {(k(q+1))_{|e|}}.                                      \tag{1}
$$

Für $k=1$ gilt die Formel ebenfalls, weil $g_1=1$. Hier und im Folgenden
ist $(t)_r=t(t+1)\cdots(t+r-1)$ und $(t)_0=1$.

Sei nun $U=(U_1,\ldots,U_k)$ eine **Hilfsvariable** mit
Dirichletverteilung der Parameter $(q+1,\ldots,q+1)$. Ihre üblichen
Monommomente sind der vorzeichenlose Bruch in (1). Daher ist der lineare
Funktional, der den $J_k$-Koeffizienten eines Kantenpolynoms extrahiert,
gleich

$$
          R(g_1,\ldots,g_k)\longmapsto
          \mathbb E R(U_1,-U_2,U_3,\ldots,U_k).                \tag{2}
$$

Dies behauptet keine Dirichletverteilung der tatsächlichen Kantenlängen
im alternierenden Integrationsgebiet. Es ist eine Identität für den
rationalen **Koeffizientenfunktional** im Quotienten nach Verfeinerungen.

Weil $z_0=0$, $z_k=1$ und die alternierende Summe der $g_j$ gleich eins
ist, gilt

$$
 z_i=\sum_{j\le i}(-1)^{j-1}g_j,\qquad
 1-z_i=\sum_{j>i}(-1)^{j-1}g_j.
$$

Nach (2) wird der Koeffizient des Bernsteingewichts also zu

$$
 \mathbb E\prod_{i=1}^{k-1}
 (U_1+\cdots+U_i)^{\alpha_i}
 (U_{i+1}+\cdots+U_k)^{\beta_i}.                              \tag{3}
$$

Die Ankergewichte wurden bereits entfernt; ein dort verschwindendes
Gewicht trägt null bei. Für jeden überlebenden reinen Pfad ist (3)
strikt positiv, denn sämtliche inneren Teilsummen und Endstücke sind im
Inneren des Simplex positiv und die Dirichletparameter sind positiv.
Damit kann keine negative Endkoordinate einen positiven ungeteilten
Zweig aufheben.

## 6. Es existiert ein strikt positiver ungeteilter Zweig

Vor dem ersten Anschlag sind alle Zentren null. Man kann deshalb durch
die positiven $\beta$-Absenkungen zunächst alle $\beta_v$ auf null bringen.
Dann überlebt der Anschlag des oberen Endes bei eins. Nun kontrahiert man
die $m-1$ Vergleiche von diesem Ende aus nach links, jeweils mit Faktor
$+2$. Nachdem alle Koordinaten zur Komponente mit Zentrum eins gehören,
kann man alle noch vorhandenen $\alpha_v$ durch positive Absenkungen
entfernen. Der Anschlag des unteren Endes bei null überlebt daraufhin und
hinterlässt den ungewichteten Pfad $J_m$.

Jeder Schritt dieses Zweiges hat positiven Koeffizienten und positiven
Divisor. Nach Abschnitt 4 und 5 sind alle anderen Beiträge zur gleichen
Koordinate nichtnegativ. Für den vollen offenen Weg gilt daher
$[J_m]\, (\text{gewichteter Weg})>0$. Mit seiner positiven Multiplizität
$m!$ aus Abschnitt 3 erhalten wir

$$
                         c_{(m)}(q)>0\qquad(q\ge0).
$$

## 7. Schluss auf die Minimalordnung

Der Untermodulsatz zeigt nun, dass die Verschiebungen von $I_{m,a,b}$
ganz $V_m$ erzeugen. Ihre Dimension ist genau $p_{\rm odd}(m)$.
Die minimale Ordnung einer homogenen Rekurrenz einer Folge in diesem
Raum ist gerade die Dimension des von ihren Verschiebungen erzeugten
Raums: Die erste lineare Abhängigkeit liefert eine Rekurrenz, und eine
Rekurrenz der Ordnung $r$ würde sämtliche späteren Verschiebungen im
Raum der ersten $r$ halten.

Die Multiplikation mit $C_{a,b}(q)^m$ erhält diese Dimension, denn

$$
 E^j\bigl(C_{a,b}(q)^m I_{m,a,b}(q)\bigr)
       =C_{a,b}(q+j)^m E^j I_{m,a,b}(q),
$$

und sämtliche Faktoren sind von null verschiedene Elemente von
$\mathbb Q(q)$. Die Translation $n=q+a+b$ ersetzt nur die rationale
Grundvariable. Die Unabhängigkeit der vorhandenen Pfadfolgen gilt auch
schließlich; deshalb kann auch eine erst für große $n$ gültige Rekurrenz
keine kleinere Ordnung besitzen. Damit ist der Satz bewiesen. $\square$

## 8. Exakte Implementierung und überprüfbare gerade Fälle

[weighted_rank_projection.py](weighted_rank_projection.py) erweitert den
vorhandenen Projektor um Bernsteingewichte und beliebige nichtnegative
Kantenüberschüsse. Die Rechnung verwendet rationale Zahlen oder den
übergebenen rationalen Funktionenkörper. Der Prüfer
[verify_weighted_rank_projection.py](verify_weighted_rank_projection.py)
benötigt nur die Python-Standardbibliothek und die zwei vorhandenen
Dateien `strip_source_projection.py` und `fence_stokes.py`:

```sh
python3 -B -I verify_weighted_rank_projection.py
```

Er vergleicht 18 ungewichtete Projektionen mit dem bisherigen Projektor,
72 gewichtete Werte mit einer unabhängigen Ordnungs-Idealzählung der
Rangereignisse und 72 gespiegelte Quellen. 72 gezielt veränderte
Quellvektoren werden durch die unabhängige Zählung zurückgewiesen.
Die Zählung benutzt die Ereignisidentität des Ausgangsmanuskripts und
keine Integral- oder Projektionsrekursion.

Für gerade $m$ gibt es mehrere gröbste Zweiteilungen. Der eben bewiesene
Positivitätsbeweis eines einzelnen offenen Weges gilt dort nicht.
Der Prüfer liefert stattdessen exakte Nichtnullauswertungen **aller**
gröbsten Quellkoeffizienten für $m=2,4,6$ und
$(a,b)=(2,1),(2,2),(3,1)$. Zusammen mit dem Untermodulsatz zertifizieren
diese Auswertungen die Ordnungen $1,2,4$ für die betreffenden gesamten
Folgen. Die Fälle mit vertauschten $a,b$ folgen durch Spiegelung.
Eine reguläre rationale Auswertung ungleich null beweist, dass der
rationale Koeffizient nicht identisch null ist; hier wird keine
Rekurrenz aus einer endlichen Wertetabelle geraten.

Der allgemeine Satz für ungerades $m$ beruht auf dem Beweis in Abschnitt
3 bis 7, nicht auf den endlichen Prüffällen. Eine allgemeine Aussage für
gerade $m$ und beliebige feste $a,b$ wird hier nicht behauptet.

## 9. Einordnung und Grenzen

Der Fortschritt gegenüber dem bisherigen Stand ist die **exakte**
Ordnungsuntergrenze für sämtliche festen Randränge bei beliebiger
ungerader Kopienzahl; D-Finitheit und die obere Schranke waren bereits
vorhanden. Die Zahl der benötigten unabhängigen Pfadfolgen hängt damit
in diesen Fällen von $m$, aber nicht von $a,b$ ab. Die Größe und der Grad
der rationalen Koeffizienten können weiterhin mit den Randabständen
wachsen. Eine allgemeine Formel für deren minimalen Polynomgrad wird
hier nicht bewiesen.

Feste Randränge und beliebige feste Zeilenversätze sind verschiedene
Familien. Insbesondere liefern gleiche Zeilenversätze rechteckige
Tableaux mit einer hypergeometrischen Hakenlängenformel und Ordnung eins.
Die hier bewiesene volle Ordnung darf deshalb nicht unverändert auf
alle Versatzmuster übertragen werden.

Der nachgewiesene Ausgangsbezug ist das oben verlinkte Manuskript von
Evidence Press / `ipitchford`, DOI
[10.5281/zenodo.24724638](https://doi.org/10.5281/zenodo.24724638).
Dieser Bezug allein macht die Ergänzung nicht zu einem Folgeresultat
aus `openai/math`. Eine externe Prioritäts- oder Neuheitsbehauptung ist
mit dieser lokalen mathematischen Erweiterung nicht verbunden.
