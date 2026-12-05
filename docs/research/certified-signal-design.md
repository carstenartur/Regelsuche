# Binäre Signale und zertifizierte Operatorapproximationen

## Zwei allgemeine Suchverträge

`BinarySignalSearch` erzeugt endliche Vorzeichenfolgen aus Längen- und
Constraint-Angaben. `PolynomialApproximationSearch` erzeugt rationale Polynome aus
dem Originalpolynom und einer expliziten endlichen Koeffizientensprache. Beide
Verfahren bezahlen Erzeugung, verworfene Versuche und unabhängige Prüfung. Die
Produktion enthält weder eine Tabelle bekannter Folgen noch fallspezifische
Antworten für Beispielmatrizen.

Die Eingänge und Zertifikate sind unveränderliche Snapshots. Die getrennten Prüfer
erhalten die Originalquelle vom Aufrufer. Arbeits-, Zellen-, Bit-, Zeit- und
Abbruchgrenzen gelten auch für verschachtelte Bernstein-Prüfungen; die dabei
behaltene Quelle, ein bisheriger Fund und das neue Belegobjekt werden gemeinsam
reserviert. Gemeldete Arbeit ist ein deterministisches Rechenmodell, keine
Laufzeit- oder Heapmessung.

## 1. Endliche binäre Signale

### Quelle, Ziel und Vollständigkeit

Die Anfrage enthält eine positive Länge `N`, optional die exakte signierte Summe
der Einträge und ein geschlossenes Intervall für die Zahl benachbarter
Vorzeichenwechsel. Das Wechselkriterium ist nicht zyklisch. Ein weiterer Parameter
bestimmt die dyadische Unterteilung für die Spektralschranke.

Für `a_j` aus `{-1,1}` berechnet die Suche exakt

\[
C_k=\sum_{j=0}^{N-k-1}a_ja_{j+k},\qquad
E(a)=\sum_{k=1}^{N-1}C_k^2.
\]

Sie minimiert `E`. Jeder vollständige Vorzeichenvektor zählt als Kandidat, auch
wenn er eine Nebenbedingung verletzt. Globale Negation und Umkehrung werden nicht
wegquotientiert. Dadurch benötigt diese erste Implementierung keine zusätzliche
Symmetrieannahme; insbesondere verändert eine signierte Summenvorgabe die Suche
nicht unbemerkt. Die vollständige Klasse besitzt `2^N` Elemente.

`COMPLETE_OPTIMUM` entsteht erst nach vollständiger Enumeration und einem zweiten,
unabhängigen Durchlauf über alle Vorzeichenvektoren. Der Prüfer benutzt
Ganzzahlmasken statt des Suchzählers und kontrolliert für jeden zulässigen Vektor,
dass seine Energie mindestens die des ausgegebenen Kandidaten beträgt.
`BEST_SO_FAR` enthält einen zuvor vollständig geprüften einzelnen Kandidaten ohne
Minimalitätsaussage. `UNAVAILABLE` bedeutet, dass vor dem Stopp kein solcher Beleg
vorlag. Nur eine erschöpfte Enumeration ohne zulässigen Vektor meldet
`NO_FEASIBLE_SEQUENCE`.

### Das ganze Frequenzkontinuum

Für `P(z)=sum a_j z^j` gilt

\[
|P(e^{it})|^2=N+2\sum_{k=1}^{N-1}C_kT_k(\cos t).
\]

Die Suche konstruiert die Koeffizienten der rechten Seite durch die
Chebyshev-Rekursion. Der Prüfer berechnet zuerst alle ganzzahligen Korrelationen in
anderer Summationsrichtung. Danach beweisen `N` exakte rationale Auswertungen die
Identität der beiden Polynome vom Grad höchstens `N-1`.

Die kontinuierliche Ungleichung folgt erst aus den Bernstein-Netzen: Sie bedecken
`[-1,1]` vollständig mit den angeforderten dyadischen Teilintervallen. Für jedes
Netz prüft `BernsteinPositivity.verifyBounds` seine Polynomidentität unabhängig.
Minimum und Maximum aller Kontrollkoeffizienten liefern eine globale Einhüllung.
Die untere Schranke darf zusätzlich auf null angehoben werden, weil die zuvor
geprüfte Identität ein Betragsquadrat darstellt. Damit gelten die Schranken für
jedes reelle `t`; ein Frequenzraster ersetzt diese Prüfung nicht.

### Reproduzierter Vergleich

`example.SignalDesign` verwendet zwei verschiedene Quellen. Die folgende Tabelle
enthält die Ausgaben des Programms; die Prüfkosten sind ein zusätzlicher Aufruf
des unabhängigen Prüfers. Die Suchkosten enthalten bereits die zur Freigabe
nötigen Prüfungen.

| Quelle | Energie | Potenzintervall für alle Frequenzen | Kandidaten / zulässig | Sucharbeit | Erneute Prüfung |
|---|---:|---|---:|---:|---:|
| Länge 7, ohne zusätzliche Constraints, Tiefe 3 | 3 | `[1, 787/80]` | 128 / 128 | 121947 | 15848 |
| Länge 6, Summe 0, 2–4 Wechsel, Tiefe 2 | 7 | `[0, 64/5]` | 64 / 16 | 12096 | 4598 |

Die Tests vergleichen für jede Länge von eins bis acht mit einer unabhängigen
vollständigen Referenz. Eine bekannte Barker-Folge der Länge sieben dient
ausschließlich als Testkontrolle. Weitere Tests prüfen die spektrale Identität
gegen direkte komplexe Auswertung, Quell- und Belegmutationen, falsche
Minimalitätsbehauptungen, fehlende Teilintervalle sowie Ressourcenstopps.

Die exponentielle Enumeration ist für kleine endliche Entwürfe gedacht. Die
Spektralschranken sind konservativ; minimiert wird die Korrelationsenergie, nicht
die maximale Spektralhöhe. Weder asymptotische Flachheit noch eine optimale
Konstruktion für beliebige Längen wird behauptet. Das SDK lässt höchstens 1024
Kandidaten pro Aufruf zu: Ohne Symmetriereduktion kann es deshalb nur bis Länge
zehn eine vollständige Suche abschließen. Längere SDK-Aufrufe bleiben ausdrücklich
partiell; die Kern-API besitzt einen separaten `long`-Kandidatenetat.

## 2. Rationale Polynomapproximationen für Operatoren

### Quelle und Vorschläge

Eine Quelle besteht aus einem rationalen Referenzpolynom `f`, einer rationalen
Fehlergrenze `epsilon >= 0` und einer quadratischen reellen `MatrixBox`. Jeder
Eintrag der Box ist ein geschlossenes rationales Intervall. Singleton-Intervalle
beschreiben eine einzelne Matrix. Sonst umfasst der Vertrag alle unabhängigen
Kombinationen der Einträge. Eine parametrische Familie darf durch diese Box
eingehüllt werden; dann gilt der Beleg sogar für die größere Box, ohne die
Parameterabhängigkeiten auszunutzen.

Die Suchklasse beschreibt einen maximalen Vorschlagsgrad, ein endliches Alphabet
rationaler Koeffizienten und zwei optionale Anbieter:

- Abschneiden der höheren Koeffizienten des gelieferten Referenzpolynoms.
- Exakte Newton-Interpolation an äquidistanten rationalen Knoten des reellen
  Einschließungsintervalls; Grad null benutzt dessen Mittelpunkt. Bei einem
  Singleton-Intervall liefert dieser Anbieter die konstante Auswertung dort.
- Vollständige Enumeration aller Koeffizientenwörter über dem Alphabet bis zum
  angegebenen Grad.

Der unveränderte direkte Horner-Plan ist der erste Kandidat. Doppelte Vorschläge
zählen erneut; alle Erzeugungsarbeit wird bezahlt. Ein Vorschlag mit nicht
geringerem Grad als der beste geprüfte Plan kann dessen explizite dichte
Horner-Kosten nicht verbessern und braucht deshalb keinen weiteren Fehlerbeweis.

`SEARCH_COMPLETE` heißt ausschließlich, dass das endliche Vorschlagsinventar
durchlaufen wurde. Auch dann können Bernstein-Versuche unentschieden geblieben
sein. Das Ergebnis ist der günstigste tatsächlich freigegebene Vorschlag, keine
globale oder allgemeine rationale Minimalitätsbescheinigung. Bei Ressourcen- oder
Kandidatenstopp bleibt ein zuvor verifizierter Plan als `BEST_SO_FAR` erhalten.

### Ein Matrixpunkt: exakte Normbedingung

Für eine feste Matrix konstruiert die Suche den rationalen Rest
`R=f(A)-p(A)` durch Matrix-Horner-Auswertung und eine rationale Zerlegung

\[
\epsilon^2 I-R^TR=LDL^T,\qquad D\ge 0.
\]

Der Prüfer berechnet `R` unabhängig als Summe der Matrixpotenzen und multipliziert
die vollständige rechte Seite aus. Die Identität und die nichtnegative Diagonale
beweisen `||R||_2 <= epsilon`. Nullrest und singuläre PSD-Zeugen sind zugelassen.
Ein solcher Punktbeleg wird bei jeder nichttrivialen Eintragsbox zurückgewiesen.

### Eine ganze Box: numerischer Wertebereich und Positivität

Für jede Matrix aus der Box werden Gershgorin-Einschließungen der hermiteschen
Teile `(A+A^T)/2` und `(A-A^T)/(2i)` berechnet. Sie liefern ein rationales Rechteck
`Q`, das den numerischen Wertebereich jeder dieser Matrizen enthält. Suche und
Prüfer akkumulieren diese Schranken in unterschiedlicher Rechenreihenfolge und
verlangen dieselbe vollständige Einschließung.

Für `r=f-p` expandiert die Suche Real- und Imaginärteil von `r(x+iy)` mit dem
Binomialsatz. Ein Bernstein-Beleg zeigt

\[
\frac{4\epsilon^2}{25}-|r(x+iy)|^2\ge0
\quad\text{auf ganz }Q.
\]

Singleton-Achsen werden algebraisch eingesetzt. Die unabhängige Prüfung
rekonstruiert die skalare komplexe Horner-Auswertung und prüft auf einem exakten
Interpolationsgitter die vollständige Polynomidentität vom angegebenen Grad.
Anschließend prüft sie die gesamte Bernstein-Unterteilung. Das Gitter beweist nur
die algebraische Identität; die Bernstein-Positivität beweist die Ungleichung auf
dem Kontinuum.

Der Satz von Crouzeix und Palencia liefert
`||r(A)||_2 <= (1+sqrt(2)) max_{z in W(A)} |r(z)|`. Die Implementation benutzt die
sichere rationale Konstante `5/2 >= 1+sqrt(2)`. Aus dem Beleg folgt deshalb die
gewünschte Operatorfehlergrenze für jede Matrix der Box. Grundlage ist
[Crouzeix–Palencia, *The numerical range as a spectral set* (2017)](https://arxiv.org/abs/1702.00668),
auch [SIAM Journal on Matrix Analysis and Applications, DOI 10.1137/17M1116672](https://doi.org/10.1137/17M1116672).
Eine schärfere Konstante zwei wird nicht vorausgesetzt.

### Ausführung und Kosten

Nur `PolynomialApproximationVerifier.prepare` erzeugt einen `RationalHornerPlan`.
Jede Anwendung kopiert Matrix und Vektor, prüft alle Matrixeinträge gegen die
Originalbox und berechnet `p(A)v` exakt rational. Damit gilt
`||f(A)v-p(A)v||_2 <= epsilon ||v||_2`. Ein Aufrufer kann die Matrix innerhalb der
ganzen zertifizierten Box verändern; eine Matrix außerhalb der Box wird vor der
Anwendung zurückgewiesen.

Für Dimension `n` und Grad `d` verwendet das dichte Programm `d` Matrix-Vektor-
Produkte, `d*n*n + (d+1)*n` skalare Multiplikationen und `d*n*n` Additionen. Auch
Null- und Einskoeffizienten durchlaufen dieses Programm; Kosten und Ausführung
stimmen dadurch ohne implizite Optimierung überein. Aufwand für Bereichsprüfung,
Snapshots und rationale Bitgrößen erscheint zusätzlich in der Arbeitsmessung.

`example.OperatorApproximation` liefert folgende Vergleiche:

| Quelle | Gefundener Plan | Kandidaten | Suche / Prüfung | Direkte / gewählte Skalaroperationen (Multiplikation, Addition) | Direkte / gewählte Anwendungsarbeit |
|---|---|---:|---:|---|---:|
| `A=[[2,7],[0,2]]`, `f(x)=x^3`, Fehler 0 | `12x-16` | 13 | 4020 / 578 | `(20,12)` / `(8,4)` | 145 / 65 |
| Eintragsbox unten, `f(x)=1+x+x^2`, Fehler 1 | `1` | 11 | 12924 / 10594 | `(14,8)` / `(2,0)` | 105 / 25 |
| Dieselbe Box und dasselbe `f`, Fehler 0 | Original | 11 | 24312 / 46 | `(14,8)` / `(14,8)` | 105 / 105 |

Die Box ist `A_00,A_11 in [-1/10,1/10]`, `A_01 in [0,1/10]` und `A_10=0`.
Für den Matrixpunkt liefern Original und linearer Plan am Vektor `(3,-2)` beide
`(-144,-16)`. Für den im Beispiel gewählten Boxpunkt liefert das Original
`(313/100,-91/50)` und der angenäherte konstante Plan `(3,-2)`.

Zusätzlich zu diesen Beispielen testen zwölf erzeugte dichte nichtnormale Matrizen
die exakte Entdeckung eines annihilierenden Restpolynoms. Die Tests verändern
Quellen, Fehlertoleranzen, Boxen, Kosten, Residuen, LDL-Faktoren und
Bernstein-Belege. Konstanten, Nullpolynome, eine degenerierte imaginäre Achse,
teilweise Suchläufe und alle Ressourcenklassen besitzen Gegenkontrollen.

Es gibt keinen Gleitkommafehlervertrag. Der Beleg vergleicht mit dem gelieferten
Referenzpolynom; ein zusätzlicher Fehler zwischen diesem Polynom und einer
analytischen Funktion gehört zu einem anderen Vertrag. Die Suchkosten können
gegenüber einer einzelnen Anwendung erheblich sein. Wiederholte Anwendungen
können die einmaligen Such- und Prüfkosten amortisieren; eine gemessene
Laufzeitersparnis oder eine optimale Koeffizientensuche wird nicht behauptet.

## Reproduktion und öffentliche Einstiege

```bash
mvn -pl regelsuche-optimization-sdk -am \
  -Dtest='BinarySignal*Test,PolynomialApproximation*Test' \
  -Dsurefire.failIfNoSpecifiedTests=false test
mvn -pl regelsuche-optimization-sdk -am test
```

Die externen Programme liegen im bestehenden Java-25-Consumer
`examples/external-consumers/checked-math-java25`. Nach dessen regulärem Build:

```bash
java -cp 'target/classes:target/dependency/*' example.SignalDesign
java -cp 'target/classes:target/dependency/*' example.OperatorApproximation
```

Die SDK-Einstiege heißen `de.regelsuche.sdk.optimization.signals.BinarySignalSdk`
und `de.regelsuche.sdk.optimization.approximation.PolynomialApproximationSdk`.
Sie reichen den vorhandenen `OptimizationBudget` und `CancellationToken` an den
mathematischen Kern weiter. Die Implementierung benötigt keine neue
Laufzeitabhängigkeit.
