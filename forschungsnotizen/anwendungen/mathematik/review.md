# Interne mathematische Gegenprüfung: Jacobsthal, Greedy-Wachstum und erste κ-Exponenten

Prüfdatum: 29. November 2026. Geprüft wurden die drei öffentlichen HTML-Fassungen vom 28. November 2026 aus `docs/forschungsnotizen/{jacobsthal,wachstum,primachsenrekord}/index.html` am Projektstand `2f50f20afea42e0a8a2f7555d52b9ed18f3cd8df`. Die verwendete OpenAI-Fassung ist unveränderlich auf Commit `adc7f1241b42e322a6451854ab7e4b4c146bf78a` festgelegt.

## Ergebnis und Reichweite

Die gezielte Gegenprüfung hat **keinen tragenden Fehler in den drei Hauptableitungen gefunden**. Der Wortlaut des benötigten OpenAI-Satzes, die Größenbereiche der zusätzlichen Siebe, die Inversion, die Greedy-Sperrargumente und beide Richtungen des Kettenbruchkriteriums tragen die angegebenen Ergebnisse. Eine begriffliche Lücke betrifft „erste Exponenten“ bei mehreren Gewinnerpaaren oder einer möglicherweise ausbleibenden Verbesserung; sie lässt sich ohne Abschwächung des bewiesenen Ergebnisses schließen.

Dies ist eine interne mathematische Prüfung mit KI-Unterstützung. Sie ist keine unabhängige fachliche Begutachtung. Insbesondere wurde der umfangreiche Beweis des importierten OpenAI-Satzes 1.2 nicht vollständig neu geprüft und dessen Lean-Abhängigkeitsbaum nicht gebaut. Auch wurde die historische Priorität der Projektfolgerungen nicht abschließend untersucht.

| Aussage | Befund dieser Prüfung | Genaue Grenze |
|---|---|---|
| \(h(k)\ll k^2/[(\log k)^\varepsilon(\log\log k)^2]\), ein absolutes \(\varepsilon>0\) | Ableitung aus [OAI, Satz 1.2] und dem oberen Sieb nachvollzogen; kein tragender Fehler gefunden | Keine numerische Wahl von \(\varepsilon\), der impliziten Konstante oder der Anfangsschwelle; keine eigene Lean-Verifikation dieser zusätzlichen Logarithmuspotenz |
| \(K_J(X),K_H(X)\gg\sqrt X(\log X)^{1+\delta}\) | Sperrargument für beide Mengen getrennt geprüft | Setzt denselben importierten Siebsatz voraus; setzt \(J=H\) nicht voraus und beweist diese Gleichheit nicht |
| Fast alle Primmoduln: viele Vertreter vor \(p^2/(\log p)^\eta\), ferner gleichmäßige TV-Schranke bis \(p^2\) | Parseval, Großsieb, Ausnahmeexponenten und dyadischer Übergang geprüft | Dichte-eins-Aussage; keine Aussage, dass an jeder einzelnen Primzahl alle zulässigen Klassen belegt sind |
| Fixbasis \(\{2,127\}\), erster neuer Exponent 31 für eine Primzahl in dem angegebenen Intervall | Rationale Zertifikatsungleichungen und Dusarts Intervallsatz passen zusammen; Reproduktion bestanden | Beweist Existenz und eine exakte Intervallbeschreibung; berechnet keine Dezimaldarstellung dieser sehr großen Primzahl |
| Unbeschränkte erste Exponenten genau bei unbeschränkten Teilquotienten von \(\log_p r\) | Beide Richtungen geprüft; Definition gemäß Abschnitt 5 ergänzen | Für \(\log_2 127\) wird die Unbeschränktheit nicht bewiesen; endlich viele Kettenbruchglieder entscheiden sie nicht |

## 1. Jacobsthal: importierter Satz und zusätzliche Logarithmuspotenz

### Exakter Anschluss an die Quelle

[OAI, Satz 1.2] quantifiziert über **jedes hinreichend große reelle** \(z\) und **jede** Wahl genau einer verbotenen Klasse für jede Primzahl \(p\le z\). Seine Parameter sind

\[
 L=\log z,\quad Y=\lfloor z^2/L^2\rfloor,\quad
 w=L/(\log L)^2,\quad B=L/\log w,\quad
 V_0=\prod_{p\le w}(1-1/p),
\]

und er liefert mindestens \(cYV_0/B^2\) Überlebende. Die Projektanwendung verwendet somit tatsächlich den quantitativen Satz mit beliebigen Resten, keine bloße Positivitätsaussage und keinen Zufallssatz.

Für jede hinreichend große ganze Zahl \(Y\) ist \(z^2/(\log z)^2=Y\) bei \(z>e\) eindeutig lösbar: Die linke Seite ist dort streng wachsend und unbeschränkt. Die Abrundung im Quellsatz ergibt dann genau das vorgegebene \(Y\). Es gilt

\[
 z\sim\tfrac12\sqrt Y\log Y,\qquad
 \frac{YV_0}{B^2}\asymp\frac{Y\log\log Y}{(\log Y)^2}=D.
\]

Der Mertens-Schritt verwendet \(V_0\asymp1/\log w\) und \(\log w\asymp\log\log Y\). Die Konstanten sind unabhängig von Intervalllage und Restwahl. Eine globale Verschiebung und künstliche Klassen an noch fehlenden Primzahlen sind deshalb zulässig.

### Oberes Sieb und der Bereich \(z<q\le W\)

Für ein Intervall von \(H\) Parametern und eine verbotene Klasse an jeder Primzahl \(r\le H^{1/32}\) gilt

\[
 S(H)\ll H/\log H.
\]

Zum direkten Anschluss an [K, Satz 18.11(a)] kann man die beliebigen Klassen mittels CRT in Teilbarkeitsbedingungen übersetzen. Für ein quadratfreies Produkt \(d\) beträgt der Zählfehler höchstens eins. Die Siebdimension ist eins; bei Niveau \(H^{1/2}\) ist die Summe der Fehler \(O(\sqrt H)\), und das Mertens-Produkt liefert den Hauptterm \(O(H/\log H)\). Das Niveau entspricht mindestens dem festen Siebparameter 16. Weder eine unbewiesene Gleichverteilung noch eine vom Restsystem abhängige Konstante wird benötigt.

Setze \(W=z(\log Y)^\delta\), zunächst \(0<\delta\le1\). In einer gesperrten Klasse modulo \(q\in(z,W]\) schreibe \(n=a+qt\). Der Parameterblock hat Länge \(H=Y/q+O(1)\), gleichmäßig

\[
 H\asymp Y/q,\qquad \log H\asymp\log Y,
 \qquad H^{1/32}<z<q.
\]

Somit ist \(q\) an jeder kleinen Siebprimzahl invertierbar; pro \(q\) verschwinden höchstens \(CY/(q\log Y)\) der kleinen Überlebenden. Tschebyschow, dyadisch summiert, ergibt

\[
 \sum_{z<q\le W}\frac1q
 \ll\frac{1+\delta\log\log Y}{\log Y}.
\]

Der Gesamtverlust ist folglich \(C_3Y(1+\delta\log\log Y)/(\log Y)^2\), mit einem von \(0<\delta\le1\) unabhängigen \(C_3\). **Zuerst** wird ein festes positives \(\delta<c_0/(4C_3)\) gewählt, **danach** \(Y\) vergrößert. Dann überleben wenigstens \(c_0D/2\) Stellen. Eine von \(Y\) abhängige Wahl \(\delta(Y)\) wird nicht benötigt.

### Sehr große Primteiler und Inversion

Für \(q>W\) enthält der Parameterblock höchstens \(1+Y/W\) Stellen. Ergänzung auf \(H=\lceil Y/W\rceil+2\) erlaubt dasselbe obere Sieb, da nach wie vor \(H^{1/32}<z<q\) gilt. Diese Ergänzung ist auch für \(q>Y\) legitim. Daher kostet jeder solche Primteiler höchstens

\[
 C_4Y/(W\log Y),
\]

ohne einen störenden additiven Einser. Der Ausdruck wächst selbst gegen unendlich; die Möglichkeit, dass ein riesiges \(q\) genau eine Stelle trifft, widerspricht der Schranke nicht.

Höchstens \(k\) Primteiler lassen somit mindestens \(c_0D/4\) Stellen frei, wenn

\[
 k\le c_1\sqrt Y(\log Y)^\delta\log\log Y.
\]

Für

\[
 Y=\left\lceil\frac{Ak^2}{(\log k)^{2\delta}(\log\log k)^2}\right\rceil
\]

ist \(\log Y\sim2\log k\) und \(\log\log Y\sim\log\log k\). Die rechte Seite des Kriteriums ist asymptotisch \(c_1\sqrt A\,2^\delta k\); ein genügend großes festes \(A\) genügt. Der Exponent ist korrekt \(\varepsilon=2\delta\). Der Entwurf beansprucht nur hinreichend große \(k\), weshalb keine künstliche Definition von \(\log\log k\) für kleine \(k\) benötigt wird.

Die beiden Zusatzfolgerungen halten ebenfalls: Beim Zufallsargument gilt \(1/P\gg(\log W)\varphi(m)/m\), weil der Produktfaktor über tatsächliche Primteiler bis \(W\) mindestens \(\varphi(m)/m\) ist. Im Überdeckungsargument sind \(k(1+Y^{1/4})=o(D)\) für \(k\le Y^{2/3}\) und \(Y/(\log Y)^2=o(D)\) die korrekt vernachlässigten Fehler. Eine positive Kehrwertmasse in einer dyadischen Gruppe erzwingt tatsächlich einen positiven Anteil ihrer Primzahlen.

## 2. Greedy-Wachstum und Verteilung

Bei \(J\) erfasst jede endgültig wirksame Sperrprimzahl genau eine dauerhaft freie Klasse. Vor der ersten Ablehnung aus dieser Klasse waren bereits \(s-1\) andere Klassen belegt; daher \(s-1\le K_J(X)\). Früher aufgenommene Werte lagen nicht in der späteren Sperrklasse, und später kann kein Wert dieser Klasse aufgenommen werden. Das rechtfertigt, dass die ungesperrten Kandidaten genau die aufgenommenen Werte sind.

Für \(H\) kommen die Klassen \(n\equiv0\pmod q\) bei \(q\equiv3\pmod4\), \(q\le\sqrt X\), hinzu. Wenn \(n\equiv1\pmod4\) einen solchen Primfaktor besitzt, ist die Gesamtzahl dieser Faktoren mit Vielfachheit gerade und positiv. Deshalb ist mindestens einer höchstens \(\sqrt n\). Die Zusatzsperren erfassen genau die unerlaubten Kandidaten und liegen für großes \(X\) unter \(z=\sqrt M\log M/4\).

Die kleine Siebung liefert in einem Teilintervall \(Y\sim M/4\) mindestens \(cD\) Überlebende, sofern alle Sperrprimzahlen unter \(z(\log M)^\delta\) liegen. Entweder ist daher \(K_S(X)\ge cD\), was stärker als die behauptete Wurzel-Logarithmus-Schranke ist, oder eine tatsächlich wirksame Primzahl erfüllt \(s>z(\log M)^\delta\). Dann folgt dieselbe Behauptung aus \(K_S(X)\ge s-1\). Die Wahl einer gemeinsamen kleineren positiven Konstante für beide Mengen ist möglich.

Für die Verteilung setze \(X=\lfloor P^2/[10(\log P)^\eta]\rfloor\), \(K=K_S(X)\). Dann

\[
 K\gg P(\log P)^{1+\delta-\eta/2},\qquad
 \sum_{P/2<p\le P}V_p\le\frac{X+P^2}{K},
 \quad V_p=\frac p{K^2}\sum_a(N_{p,a}-K/p)^2.
\]

Die zweite Ungleichung folgt exakt durch Parseval und [LS, Satz 16.1]; die verschiedenen nichttrivialen Brüche \(b/p\) sind gekürzt und \(P^{-2}\)-getrennt. In beiden relevanten Primzahlgruppen gibt es \(\asymp P/\log P\) Moduln. Der mittlere Wert von \(V_p\) ist also \(O((\log P)^{-\delta+\eta/2})\).

Mehr als \(p/(\log P)^\eta\) Klassen mit weniger als \(K/(2p)\) Werten erzwingen \(V_p>1/[4(\log P)^\eta]\). Der Ausnahmeanteil ist folglich

\[
 O((\log P)^{-\delta+3\eta/2})=o(1)
 \quad\text{für }0<\eta\le\delta/5.
\]

Zugleich übertrifft \(K/(2p)\) für großes \(P\) die geforderten \((\log p)^{1+\eta}\). Die gemeinsame Grenze \(X\) liegt bei jedem \(p>P/2\) unter \(p^2/(\log p)^\eta\). Vereinigung über beide Mengen und dyadische Fenster bewahrt Dichte eins; auch die relative Dichte in \(p\equiv3\pmod4\) ist damit belegt.

Für die gleichmäßige TV-Schranke liefert Cauchy–Schwarz \(4d(p,T)^2\le V_p\). Mit geometrisch markierten Präfixgrößen, Schrittweite \(\epsilon=(\log P)^{-\beta}\), gilt \(\sum_j1/K_j\ll1/(\epsilon K_0)\). Markov über alle Marken gibt den Ausnahmeanteil

\[
 O((\log P)^{-\delta+\eta/2+3\beta}),
\]

der bei \(\eta/2+3\beta<\delta\) verschwindet. Zwischen zwei Marken verändert sich die empirische Verteilung in TV um höchstens den Anteil der neu hinzugefügten Werte, also \(\epsilon+1/K_0\). Der letzte unmarkierte Rest besitzt dieselbe Schranke. Die Quantoren „für fast alle Primzahlen zugleich für beide Folgen und alle angegebenen Grenzen“ werden daher tatsächlich erreicht.

## 3. Fixbasis: beide Richtungen des Kettenbruchkriteriums

Alle Normen sind euklidisch; logarithmische Abstände werden zur Basis \(p\) normiert. Der gemeinsame Faktor \(\ln p\) ändert keinen Rekordvergleich.

### Unbeschränkte Teilquotienten

Fixiere die Basis und \(n\ge2\). Nach den üblichen Konvergentenabschätzungen [CF] gibt es vollständig gekürzte \(a/b\) mit \(b\to\infty\) und \(b\varepsilon\to0\), \(\varepsilon=|b\alpha-a|\). Für \(h=\lceil\sqrt{b/\varepsilon}\rceil\) gilt

\[
 h/b\to\infty,\qquad h\varepsilon\to0,\qquad h^{-2}=O(\varepsilon/b).
\]

Aus \(\gcd(a,b)=1\) erhält man \(s,\ell\in\{0,\ldots,n-1\}\) mit \(bs+a\ell\equiv1\pmod n\). Setze \(m=nh+s\) und \(H=(m+\ell\alpha)/n=h+O(1)\). Dusart [D] gibt für die kleinste Primzahl \(q>p^H\)

\[
 0<\theta=\log_pq-H
 \le\frac1{25(\ln p)^3H^2}
 =O(\varepsilon/b)=o(\varepsilon).
\]

Die alten Vergleichswerte \(p^a,r^b\) liegen für großes \(b\) bereits unter \(q\), weil \(H/b\to\infty\). Vor \(q\) gibt es keine Paare mit neuer Primachse.

Für \(0<|e|<n\) hat der rationale Ausdruck

\[
 i+ja/b+e(m+\ell a/b)/n
\]

den Nenner \(nb\) und einen Zähler, der modulo \(n\) gleich \(e\) ist. Sein Betrag ist mindestens \(1/(nb)\). Die Störung ist \(O(H\varepsilon/b)+n\theta=o(1/b)\), und die Norm ist \(O(H)\). Solche Paare haben Wert \(O(Hb)\), während das schon verfügbare alte Paar Wert \(\gg b/\varepsilon\) hat. Da \(H\varepsilon\to0\), ist die frühere Verbesserung ausgeschlossen.

Unter den alten Endpunkten bis \(q^n\) beträgt jeder nichttriviale Abstand mindestens \(\varepsilon\): Bei verschwindendem rationalen Gitterwert ist der Differenzvektor ein nichtnulliges Vielfaches von \((-a,b)\); andernfalls ist der Abstand mindestens \((1-O(H\varepsilon))/b>\varepsilon\).

Am Ziel steht \(p^mr^\ell<q^n\), mit Abstand \(n\theta\) und Wert mindestens \(m/(n\theta)\). Jeder andere alte Partner von \(q^n\) hat Abstand mindestens \(\varepsilon-n\theta\), alle alten Paarwerte sind \(O(H/\varepsilon)\), und \(\theta/\varepsilon\to0\). Das Zielpaar gewinnt somit eindeutig. Ein Paar mit \(|e|=n\) ist vor \(q^n\) nicht verfügbar; am Endpunkt muss sein Endpunkt mit hoher q-Potenz genau \(q^n\) sein. Bei \(e=0\) kürzt man die gemeinsame q-Potenz und erhält einen alten Vergleichswert. Die Konstruktion zeigt daher sogar \(E_{p,r}(q)=\{n\}\). Weil \(H\to\infty\), entstehen unendlich viele verschiedene Primzahlen.

### Beschränkte Teilquotienten

Nach [CF] existiert \(c>0\) mit \(|i+j\alpha|\ge c/|j|\) für \(j\ne0\). Für alte Paare bis \(p^T\), \(T\ge1\), folgt

\[
 K_{\{p,r\}}(p^T)\le CT^2,
 \qquad C=\max\{1,\sqrt{1+\alpha^{-2}}/(c\alpha)\}.
\]

Dies umfasst \(j=0\), dessen normierter Wert eins ist. Für eine ganze feste Zahl \(E\ge2\), \(B=\lceil E\beta\rceil\), sind die \((B+1)(E+1)\) Punkte \(j\alpha+e\beta\pmod1\) paarweise verschieden: Eine Gleichheit widerspräche der eindeutigen Primfaktorzerlegung von \(p,r,q\). Zwei benachbarte Kreispunkte liefern einen nichtnulligen Vektor \(d=(i,j,e)\) mit

\[
 0<\Delta=|i+j\alpha+e\beta|<1/(BE),\quad
 \|d\|_2\le C_0B,\quad C_0=\alpha+4.
\]

Für \(E>1/c\) ist \(e\ne0\); der Fall \(e=0,j=0\) ist wegen \(0<\Delta<1\) ebenfalls ausgeschlossen. Die positiven und negativen Vektorkoordinaten bilden zwei zulässige glatte Endpunkte. Ihre größere logarithmische Höhe erfüllt

\[
 T\le |i|+\alpha|j|+\beta|e|
 \le2(|i|+\alpha|j|)+1
 \le C_1\|d\|_2,
 \quad C_1=2\sqrt{1+\alpha^2}+1.
\]

Der Wert des neuen Paares übertrifft \(CT^2\), sobald \(E>CC_1^2C_0\), denn \(\Delta\|d\|_2<C_0/E\). Diese Wahl hängt nur von der alten Basis ab. Für jede neue Primzahl existiert daher eine erste Verbesserung, und **jedes** dabei gewinnende Paar besitzt

\[
 |e|\le T/\beta\le C_1C_0(E+1).
\]

Die Schlussfolgerung ist gleichmäßig in \(q\). Damit sind beide Richtungen, einschließlich der stärkeren Quantoren aus der unbeschränkten Richtung, abgesichert.

## 4. Exakte Reproduktion des Exponenten 31

Folgende Prüfungen wurden auf dem angegebenen Projektstand tatsächlich ausgeführt:

```text
python fixed_basis_grid.py
  first_exponent: 31
  denominator_digits: 177
  unique_partner: 2^m

python test_first_exponent.py
  Ran 3 tests ... OK
```

Die zweite Datei umfasst das Beispiel \(q=191\) mit 706 glatten Zahlen, also 248.865 Paaren, sowie die vorgesehenen manipulierten Zertifikatsdaten. Der Intervallsatz und die schriftliche Gitterargumentation sind dabei mathematische Voraussetzungen, keine von diesen drei Tests bewiesenen allgemeinen Sätze.

Zusätzlich wurden die logarithmischen Schranken mit einer **anderen Reihenentwicklung** rekonstruiert: \(-\log(1-u)=\sum_{k\ge1}u^k/k\), für \(u=1/2\) mit 1.300 Termen und \(u=1/128\) mit 190 Termen, jeweils mit rationaler geometrischer Restschranke. Das bestätigt unabhängig von der im Projekt verwendeten atanh-Reihe

\[
 \frac1{2952b}<|b\log_2 127-a|<\frac1{2950b}.
\]

396 Kettenbruchglieder sind durch dieses rationale Intervall eindeutig bestimmt; die gelieferten ganzen Zahlen sind genau der Konvergente mit Index 351, bei Index null für den ganzzahligen Anteil. Für den kritischen Vergleich kleinerer neuer Exponenten ergab sich exakt

\[
 \frac{N/D}{a/\varepsilon_+}<\frac23
 \quad\text{(numerisch etwa }0{,}61404279796120933543\text{)}.
\]

Die Trennung dieses Vergleichs ist somit nicht lediglich ein Rundungseffekt.
Die unabhängige arithmetische Gegenrechnung ist als [check_review.py](check_review.py) mit Python-Standardbibliothek wiederholbar:

```text
python check_review.py
  status: PASS
  continued_fraction_index: 351
  certified_common_continued_fraction_terms: 396
  smaller_exponent_comparison_exact_bound: (N_bound/D)/(a/epsilon_plus) < 2/3
```

## 5. Übernommene Präzisierung und verbleibender Prüfstand

Die [Fassung 2 der Primachsenrekord-Notiz](../../primachsenrekord/index.html) definiert nun ausdrücklich die Menge aller neuen Exponenten der Paare, die an der ersten Verbesserungsgrenze den alten Rekord übertreffen. Ohne Verbesserung ist diese Menge leer. Satz 2 betrifft die Unbeschränktheit der Vereinigung über alle neuen Primzahlen. Der beschränkte Fall erfasst jedes gewinnende Paar; die Konstruktion im unbeschränkten Fall liefert eine einelementige Menge. Die Aussagen und Zertifikatszahlen bleiben damit unverändert, während mehrdeutige Gewinner und die Existenzfrage sauber erfasst sind.

Die erste PDF-Fassung vom 28. November bleibt unverändert verfügbar. Das [zusätzliche Prüfprogramm](check_review.py) verwendet ausschließlich die Python-Standardbibliothek und die oben beschriebene alternative Logarithmusreihe:

```bash
python3 check_review.py
```

Es verlangt das rationale Fehlerfenster, den Konvergenten mit Index 351 und den exakten Vergleich unter 2/3. Die ausgegebenen Dezimalzahlen sind nur diagnostische Näherungen; die Entscheidungen verwenden Brüche.

Die interne Prüfung bestätigt den Anschluss an den importierten Siebsatz und die dargestellten Folgerungen im genannten Umfang. Ein konkreter numerischer Exponent, numerische Anfangsschwellen, eine eigene formale Verifikation und unabhängige fachliche Begutachtung bleiben offen. Endlich viele Teilquotienten entscheiden nicht, ob die gesamte Folge für log₂ 127 unbeschränkt ist. Die Gegenprüfung belegt auch keine historische Priorität der Projektresultate.

## Quellen und überprüfte Fundstellen

- **[OAI]** OpenAI, *A quadratic bound for Jacobsthal’s function*, Fassung vom 25. September 2026, Commit `adc7f1241b42e322a6451854ab7e4b4c146bf78a`, Sätze 1.1 und 1.2. [Exakter LaTeX-Wortlaut](https://github.com/openai/math/blob/adc7f1241b42e322a6451854ab7e4b4c146bf78a/preprints/A-quadratic-bound-for-Jacobsthals-function-September-25-2026/build/sections/introduction.tex). Der Primärquelltext wurde am angegebenen Commit gelesen; Blob-SHA `9fbc0cb6a34f8b13f6973fe5e281a9f3f55b2dae`.
- **[Lean]** Derselbe Commit, [IteratedLogBound.lean](https://github.com/openai/math/blob/adc7f1241b42e322a6451854ab7e4b4c146bf78a/lean/OAI/NumberTheory/Jacobsthal/Conclusions/IteratedLogBound.lean), insbesondere `erdos_970_iterated_log`. Quelltext gelesen, nicht neu kompiliert; Blob-SHA `d7b81c60e98754a66c81e0439bd18711ccb54277`. Die dort bezeichnete Folgerung ist die iterierte Logarithmusschranke, nicht die zusätzliche Projektpotenz von \(\log k\).
- **[K]** Dimitris Koukoulopoulos, *The Distribution of Prime Numbers*, Autorenfassung, Satz 18.11(a), gedruckte S. 190, PDF-Seite 201; außerdem Kapitel 12. [Autorenfassung](https://dms.umontreal.ca/~koukoulo/documents/publications/primes.pdf#page=201). Der angeführte Satz gestattet die verwendete Fehlerbilanz mit \(\sum_{d\le y^u}|r_d|\).
- **[LS]** Kiran S. Kedlaya, *Notes on analytic number theory*, [Satz 16.1](https://kskedlaya.org/ant/chap-largesieve2.html). Geprüft ist die additive Ungleichung mit Konstante \(Q^2+N-1\) für reduzierte Brüche.
- **[D]** Pierre Dusart, *Estimates of Some Functions Over Primes without R.H.*, arXiv:1002.0442, Proposition 6.8, S. 8. [Primärquelle](https://arxiv.org/pdf/1002.0442#page=8). Geprüft ist das Intervall \((x,x(1+1/(25\ln^2x))]\) für \(x>396738\).
- **[CF]** Alan Haynes, *Notes on Diophantine approximation and aperiodic order*, 24. Juni 2016, Abschnitt 1.2, besonders S. 11–12: Konvergentenabschätzungen und Äquivalenz von schlechter Approximierbarkeit und beschränkten Teilquotienten. [Autorenskript](https://www.math.uh.edu/~haynes/files/AperiodicNotes.pdf#page=11).

Webabrufe der Autorenquellen und GitHub-Abgleich: 29. November 2026. Diese Quellen werden für die angegebenen externen Werkzeuge verwendet; die darüber hinausgehenden Rechnungen in den Abschnitten 1–3 sind die hier überprüften Projektableitungen.
