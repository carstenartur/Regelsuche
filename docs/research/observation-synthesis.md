# Beobachtungen aus Sprungprozessen und Informationsquellen gewinnen

Stand: 4. Dezember 2026. `JumpObservationSearch` und `InformationSynthesis`
konstruieren ihre Beobachtungen aus den gelieferten Quellen. Die ersten
Bausteine in [cross-domain-certificates.md](cross-domain-certificates.md)
prüften Reaktionsrealisierungen beziehungsweise verglichen bereits
vorgegebene boolesche Funktionen. Die hier beschriebenen Suchverfahren
ergänzen eine ausdrücklich begrenzte Beobachtungsklasse und eine unabhängige
Prüfung der behaupteten Reichweite.

## Bezug und wissenschaftliche Grenze

Die methodischen Ausgangspunkte sind die Arbeiten
[Boundedness and persistence of weakly reversible mass-action systems](https://github.com/openai/math/blob/main/preprints/Boundedness-and-persistence-of-weakly-reversible-mass-action-systems-September-25-2026/paper.pdf)
aus Familie [149](https://github.com/openai/math/blob/main/lean/docs/149.md)
und
[Sharp binary-information contraction on the discrete cube](https://github.com/openai/math/blob/main/preprints/Sharp-binary-information-contraction-on-the-discrete-cube-September-24-2026/main.pdf)
aus Familie [119](https://github.com/openai/math/blob/main/lean/docs/119.md).
Die erste Arbeit betrifft deterministische Massenwirkungssysteme; die zweite
motiviert die Frage nach der besten booleschen Beobachtung. Die neuen
Programme verwenden weder Permanenzsätze noch einen allgemeinen
Optimalitätssatz für den diskreten Würfel als Suchregel oder Prüforakel.

Die Sprungprozess-API vergleicht Generatoren und beweist keine
Nichtexplosion, kein Erreichen eines Zustands aus einem zusätzlich
vorgegebenen Startzustand und keine Aussage über unbegrenzte Zeitmomente.
Die Informations-API erschöpft eine konkrete endliche Klasse für eine
konkrete rationale Quelle. Sie beweist keinen Satz für alle Dimensionen,
Quellen oder Rauschparameter.

## 1. Polynombeobachtungen für chemische Sprunggeneratoren

### Eingabe und genaue Semantik

`ChemicalJumpProcess` enthält eine geordnete Liste verschiedener
Speziesnamen und eine Liste von Reaktionen. Reaktanten und Produkte sind
Vektoren nichtnegativer ganzer Zahlen; die konstanten Raten sind
nichtnegative `ExactRational`-Werte. Für eine Reaktion (a\to b) mit Rate
(k) gilt auf (x\in\mathbb N_0^s):

\[
q_{a,b}(x)=k\prod_{i=1}^{s}(x_i)_{a_i},\qquad
(x)_r=x(x-1)\cdots(x-r+1),\quad (x)_0=1,
\]

\[
(Lf)(x)=\sum_{a\to b}q_{a,b}(x)\bigl(f(x+b-a)-f(x)\bigr).
\]

Die Konvention enthält **keinen Fakultätsdivisor**. Anwender müssen Raten
aus einer anderen Konvention entsprechend umrechnen. Bei unzureichenden
Reaktanten verschwindet die Intensität; der direkte Prüfer wertet dann
keinen unzulässigen Nachfolgezustand aus. Nullraten, parallele Reaktionen
und Reaktionen ohne Zustandsänderung sind erlaubt.

Ein `JumpObservationSearch.Request` bindet beide vollständigen Netze,
die gemeinsame Speziesreihenfolge und die `ObservationClass(D)`. Diese
Klasse enthält alle Monome (x^\alpha) mit (\sum_i\alpha_i\le D),
einschließlich der konstanten Eins. Der Zustandsraum ist das gesamte
nichtnegative ganzzahlige Gitter. Eine zusätzliche Erreichbarkeits- oder
Erhaltungsklassenbeschränkung gehört nicht zum Vertrag.

### Konstruktion und unabhängige Prüfung

Die Suche enumeriert schwache Exponentenkompositionen nach aufsteigendem
Gesamtgrad. Sie expandiert für jedes Monom die Differenz der Generatoren
mit exakter, begrenzter Polynomarithmetik. Die bestehende
`Monomial`-/`SparsePolynomial`-Darstellung mit `ExactRationalField`
wird wiederverwendet. Eine nichtverschwindende Differenz liefert über ein
endliches Gradgitter einen ganzzahligen Populationszeugen.

`JumpObservationVerifier` verwendet diese Expansion nicht. Für einen
Trennzeugen berechnet er die Intensitäten und beide Generatorwerte direkt
aus den ursprünglichen Reaktionen. Er prüft Spezieszahl, Nichtnegativität
der Population, Klassenzugehörigkeit des Monoms und die beiden
behaupteten Werte. Ein Trennbeleg behauptet keine minimale Gradzahl;
die Suche durchläuft zwar kleinere Grade zuerst, doch diese zusätzliche
Minimalität steht nicht im Trennbeleg.

Für eine behauptete vollständige Gleichheit enumeriert der Prüfer die
Monome mit einem eigenen Verfahren. Für ein Monom (x^\alpha) hat die
Generatorpolynom-Differenz in Koordinate (i) höchstens Grad

\[
d_i=\max_{r\text{ mit positiver Rate und nichtleerem Sprung}}
\bigl(a_{r,i}+\alpha_i\bigr).
\]

Der Prüfer wertet beide ursprünglichen Generatoren auf dem gesamten
Gitter (\prod_i\{0,\ldots,d_i\}) aus. Ein Polynom mit diesen
Koordinatengraden, das auf dem Gitter verschwindet, ist identisch null:
Dies folgt durch wiederholte univariate Interpolation. Die
Falling-Factorial-Formel stimmt auch an Randpunkten mit dem direkten
Generator überein, weil deaktivierte Reaktionen dort einen Nullfaktor
besitzen. Die Linearität des Generators überträgt die Monomaussage auf
alle Polynome bis zum vereinbarten Gesamtgrad.

### Drei getrennte Ergebnisse

| Ergebnis | Geprüfte Aussage |
| --- | --- |
| `SEPARATING_OBSERVABLE` | Ein zulässiges Monom und eine nichtnegative ganzzahlige Population liefern verschiedene Generatorwerte. |
| `EQUAL_THROUGH_DEGREE` | Beide Generatoren stimmen auf jedem Monom der angefragten Klasse an allen nichtnegativen ganzzahligen Populationen überein. |
| `INCOMPLETE` | Kandidaten-, Arbeits-, Zell-, Bit-, Zeit- oder Abbruchgrenze verhindert den vollständigen Such- und Prüfvertrag. |

Endliche Gradgleichheit wird niemals als Gleichheit sämtlicher
stochastischer Gesetze ausgegeben. Die Kandidatengrenze zählt auch die
Konstante und bereits begonnene Kandidaten. Ein ausgeschöpftes
Kandidatenbudget mit weiterem Suchraum ergibt `INCOMPLETE`.

### Zwei unterschiedliche Reaktionsfamilien

Bei (k=1,a=3,b=1) werden

\[
2A\xrightarrow{1}A+B,\quad A+B\xrightarrow{3}2A,\quad
A+B\xrightarrow{1}2B
\]

und das Ersatznetz (2A\xrightarrow{1}A+B\xrightarrow{2}2A)
verglichen. Die Sprungdrifts beider Netze stimmen überein:

\[
LA=-A(A-1)+2AB,\qquad LB=-LA.
\]

Eine vollständige Gradsuche bis eins bestätigt dies. Die Suche bis zwei
findet ohne vorgegebenen Beobachter (A^2). Bei ((A,B)=(1,1))
haben die Generatoren die Werte 8 und 6; allgemein beträgt die
Differenz für dieses Monom (2AB).

Eine zweite Familie vergleicht Einzellieferungen
(\varnothing\xrightarrow{2}X) mit Doppellieferungen
(\varnothing\xrightarrow{1}2X). Beide haben Drift 2. Die Suche findet
(X^2) und den Randzustand (X=0), an dem die Generatorwerte 2 und 4
sind. Weitere Tests decken Speziesumbenennung, Zweiteilchenverbrauch,
identische Generatoren mit verschiedenen Reaktionslisten, Nullraten,
Ressourcenstopps und manipulierte Belege ab.

## 2. Boolesche Informationssynthese

### Vollständige Klasse und Komplementsymmetrie

`InformationSynthesis.Request` enthält einen vorhandenen
`FiniteInformation.Source`, die Klasse `ALL_BOOLEAN_TRUTH_TABLES`, die
Zahl der rationalen Logarithmus-Reihenterme und ein rationales
(\varepsilon\ge0). Für eine Quelle mit (n) Atomen umfasst die Klasse
alle (2^n) Tabellen (f:\{0,\ldots,n-1\}\to\{0,1\}).
Die Quelle und der Kanal dürfen verzerrt, korreliert, asymmetrisch oder
mit Nullmassen belegt sein.

Die Suche erzeugt einen Binärzähler mit festem (f(0)=0). Sie enthält
keinen Katalog von Koordinaten-, Mehrheits- oder Paritätsfunktionen.
Für jedes (f) vertauscht (1-f) nur die beiden Zeilen der gemeinsamen
Verteilung; deshalb bleibt (I(f(X);Y)) gleich. Genau ein Vertreter jedes
Komplementpaars genügt. Die vollständige Suche hat daher
(2^{n-1}) Kandidaten, auch wenn (P(X=0)=0).

Die vorhandene `FiniteInformation`-Analyse konstruiert für jeden Kandidaten
die rationale gemeinsame Verteilung und garantierte Informationsintervalle
([\ell_f,u_f]). Ihr separater Prüfer rekonstruiert die Verteilung in
anderer Summationsordnung. Die analytische Restgliedschranke der
Logarithmusreihe ist im
[bestehenden Informationsvertrag](cross-domain-certificates.md#3-informationsvergleiche-mit-garantierten-intervallen)
angegeben.

### Optimalität, Gleichstände und unvollständige Klassen

Der ausgegebene Kandidat besitzt die größte bisher bestätigte untere
Schranke. Bei vollständiger Klasse enthält

\[
\left[\max_f\ell_f,\ \min\left(1,\max_f u_f\right)\right]
\]

den optimalen Informationswert der gesamten Klasse. Die allgemeine
Schranke (0\le I(f(X);Y)\le1) darf die Einschließung verschärfen.
Bei einem verifizierten unvollständigen Präfix bleibt die Obergrenze
für die gesamte angefragte Klasse **ein Bit**. Das Maximum der schon
besuchten Kandidaten allein ist keine Obergrenze für unbesuchte Tabellen.

`epsilonOptimal` ist genau dann bestätigt, wenn diese globale obere
Schranke minus der bestätigten unteren Schranke höchstens
`request.epsilon()` ist. Das kann sogar vor vollständiger Enumeration
gelingen, wenn bereits ein Kandidat ein Bit erreicht. Der
Abschlusszustand bleibt dann trotzdem `INCOMPLETE`.

`strictlyBestModuloComplement` verlangt eine vollständige Klasse und
eine untere Schranke des gewählten Kandidaten, die über jeder oberen
Schranke der anderen Vertreter liegt. Überlappende Intervalle oder
Gleichstände genügen nicht. Vollständigkeit garantiert umgekehrt keine
beliebig kleine Epsilon-Schranke: Eine zu grobe Logarithmusreihe kann
weiterhin offene Vergleiche lassen.

`InformationSynthesisVerifier` prüft die erwartete Quelle einschließlich
Kanal, Beobachtungsklasse, Reihentiefe und Epsilon. Er dekodiert jeden
Tabellenrang unabhängig vom Suchzähler, prüft alle Einzelbelege erneut
und rekonstruiert Vollständigkeit, Rangfolge und beide Optimalitätsflags.
Die Daten sind unveränderliche Snapshots. Ein geänderter Tabellenwert,
fehlender Kandidat, veränderter Kanal oder engeres erfundenes Intervall
wird nicht akzeptiert.

### Nachgerechnete Ergebnisse

Für den Bitkanal werden die drei Eingabebits unabhängig mit
Wahrscheinlichkeit (1/10) gekippt. Die latente Quelle entsteht aus einem
fairen gemeinsamen Bit mit unabhängigen privaten Fehlern (1/10).
Acht Reihenterme und (\varepsilon=10^{-5}) ergeben:

| Quelle | Vollständig geprüfte Vertreter | Gefundene Tabelle in Eingabereihenfolge | Optimalwert in Bit, nach außen gerundet | Strikt modulo Komplement |
| --- | ---: | --- | --- | --- |
| Drei unabhängige faire Bits | 128 | `01010101` | [0.53100440, 0.53100441] | Nein; Koordinatengleichstände |
| Latentes Bit mit privaten Fehlern | 128 | `00010111` | [0.70868738, 0.70868739] | Ja |
| Asymmetrischer Kanal auf drei Atomen | 4 | `011` | [0.42561786, 0.42561787] | Ja |

Die dritte Quelle hat Verteilung ((1/2,1/3,1/6)) und Kanalzeilen
((4/5,1/5,0)), ((1/10,3/5,3/10)), ((1/4,0,3/4)).
Sie setzt keine binäre Würfelstruktur voraus.

Eine separate Testreferenz enumeriert sämtliche 256, 256 beziehungsweise
8 Tabellen einschließlich beider Komplemente, baut die Verteilung selbst
auf und verwendet direkte `StrictMath.log`-Werte. Sie bestätigt die
gefundenen Werte bis (10^{-12}); diese Gleitkommakontrolle ist kein
Zertifikat. Ein zusätzlicher ausführbarer Vergleich enumeriert dieselben
vollständigen Tabellen über den vorhandenen exakten Einzelanalysator und
erhält dieselben rationalen Optimalintervalle.

## 3. Gemeinsame Ressourcen und gemessene Kosten

Alle exakten Rechenoperationen verwenden `CertificateWork` und dessen
Bitgrenze. Gleichzeitig gehaltene Eingaben, Zwischenpolynome, Tabellen
und Belege zählen gegen die Zellgrenze. Unteraufrufe erhalten das
Restbudget und reservieren weiter gehaltene Daten. Ihre bereits
verbrauchte Arbeit wird vor einer erneuten Abbruch- oder Zeitprüfung
zurückgebucht. Tests begrenzen die Gesamtarbeit auf eine Einheit unter
dem erfolgreichen Lauf und lösen Abbruch unmittelbar vor dessen Ende aus.
Auch die Prüfung der gelieferten Tabellenformen und Speziesnamen bezahlt
jeden Traversierungsschritt vor dem Zugriff. Ein Regressionstest mit
20.000 leeren Tabellenzeilen beziehungsweise 20.000 gelieferten Kandidaten
bestätigt den frühen Arbeitsstopp; Leerzeilen umgehen das Arbeitslimit nicht.

Die SDKs bilden `maximumWork`, `maximumStates`, `maximumCandidates`,
`timeoutMillis` und `CancellationToken` auf diese Verträge ab. Bei der
Informationssuche kann ein Kandidatenstopp noch einen geprüften
Präfixbeleg liefern. Ein arithmetischer, Zell-, Bit-, Zeit- oder
Abbruchstopp liefert keinen neu freigegebenen Gesamtbeleg.

Der reproduzierbare Consumer
[`ObservationDiscovery.java`](../../examples/external-consumers/checked-math-java25/src/main/java/example/ObservationDiscovery.java)
verwendet 100.000.000 Arbeitseinheiten, 100.000 Zellen, höchstens 128
Kandidaten und 60 Sekunden pro SDK-Aufruf. Die gemessenen Arbeitszähler
sind in [observation-synthesis-study.tsv](observation-synthesis-study.tsv)
gespeichert:

| Fall | Kandidaten | Suche einschließlich interner Prüfung | Zusätzliche eigenständige Prüfung | Alle Tabellen einzeln, einschließlich Komplemente |
| --- | ---: | ---: | ---: | ---: |
| Reaktionspaar, Grad eins | 3 | 3306 | 2341 | entfällt |
| Reaktionspaar, Grad zwei | 4 | 2335 | 239 | entfällt |
| Einzel- gegen Doppellieferung | 3 | 570 | 126 | entfällt |
| Unabhängige Drei-Bit-Quelle | 128 | 2372427 | 807640 | 3085556 |
| Latente Drei-Bit-Quelle | 128 | 2835707 | 969456 | 3648736 |
| Asymmetrischer Drei-Atom-Kanal | 4 | 13273 | 4510 | 17144 |

Die letzte Spalte summiert die Arbeitszähler der 256 beziehungsweise acht
Einzelanalysen mit ihren eigenen Prüfungen. Die äußere Enumeration dieses
Vergleichs wird dort nicht mitgezählt. Die automatische Suche zählt auch
ihre Enumeration und Rangbildung. Eine zusätzlich vom Consumer verlangte
Prüfung steht getrennt; sie ist nicht Teil der Suchkosten. Die Zahlen
belegen keine allgemeine Laufzeitverbesserung oder asymptotische
Beschleunigung.

## 4. Reproduktion und praktische Grenzen

Java 25 und Maven 3.9.9 oder neuer aus der 3.x-Linie:

```sh
mvn -pl regelsuche-math-algorithms,regelsuche-optimization-sdk -am verify
mvn -pl regelsuche-optimization-sdk,regelsuche-bom -am install
mvn -f examples/external-consumers/checked-math-java25/pom.xml clean verify
```

Anschließend im externen Consumer-Verzeichnis:

```sh
java -cp 'target/classes:target/dependency/*' example.ObservationDiscovery
```

Windows verwendet `;` als Classpath-Trenner. Die Klassen und ihre Kern-/SDK-
Tests sind von den strikten Maven-Compilerregeln `-Xlint:all -Werror`
erfasst. Die zusätzliche externe Testklasse ruft alle sechs Beispiele auf.

Die Monomzahl beträgt \(\binom{s+D}{D}\); sparse Expansion und das
unabhängige Interpolationsgitter können trotzdem groß werden. Die
Informationsklasse wächst bei (b) Eingabebits auf
(2^{2^b-1}) Komplementvertreter. Dies ist eine exakte kleine Referenzsuche;
eine größere Boolesche Programmgrammatik ist nicht implementiert.
Insbesondere benötigt der Vier-Bit-Fall bereits 32768 Vertreter und
überschreitet die gegenwärtige SDK-Kandidatengrenze von 1024. Keine dieser
Grenzen wird als mathematisches Nichtvorhandensein einer besseren
Beobachtung ausgelegt.
