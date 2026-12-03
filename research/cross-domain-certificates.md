# Exakte Zertifikate für Reaktionen, Transport, Information und Spektrallücken

Stand: 2. Dezember 2026. Die vier Verfahren sind allgemeine Java- und SDK-
Bausteine im Quellstand `0.5.5-SNAPSHOT`. Ihre Beispiele laufen im
[eigenständigen Maven-Consumer](../../examples/external-consumers/checked-math-java25/README.md).
Sie benötigen weder einen externen numerischen Solver noch neue Bibliotheken.

## Bezug zu den Arbeiten und Umfang

| Ausgangspunkt in openai/math | Nutzbarer Vertrag in Regelsuche | Reichweite |
| --- | --- | --- |
| [149: schwach reversible Massenwirkungssysteme](https://github.com/openai/math/blob/main/lean/docs/149.md) | Äquivalente affine Reaktionsraten auf einer Parameterbox und ein unabhängig geprüftes schwach reversibles Netz | Endlicher vorgegebener Komplexpool; keine automatische Aussage über unbekannte chemische Mechanismen |
| [373: Gegenbeispiel zum Monge-Ansatz](https://github.com/openai/math/blob/main/lean/docs/373.md) | Endlicher optimaler Mehrmarginaltransport mit primalem Plan, dualen Potentialen und vollständigem Vergleich deterministischer Zuordnungen | Endliche rationale Kosten; keine Diskretisierung wird als Beweis des kontinuierlichen Coulomb-Problems ausgegeben |
| [119: binäre Informationskontraktion](https://github.com/openai/math/tree/main/preprints/Sharp-binary-information-contraction-on-the-discrete-cube-September-24-2026) | Garantierte Intervalle für den Informationsgehalt einer booleschen Beobachtung bei beliebiger endlicher rationaler Quelle | Vergleich der angegebenen Beobachtungen und Kanäle; keine universelle Optimalität über unbekannte Funktionen |
| [269: Fock-Raum-Ungleichung und Laughlin-Lücke](https://github.com/openai/math/tree/main/preprints/A-Fock-space-inequality-and-the-Laughlin-spectral-gap-September-24-2026) | Exakte PSD-Zeugen für eine endliche reelle rationale Matrix und ihr Lückenpolynom | Endliche Matrix; kein thermodynamischer Grenzübergang und keine vollständige fermionische Algebra |

Diese Zuordnung bezeichnet den methodischen Anlass. Die Implementierungen
beanspruchen weder neue Beweise der genannten Arbeiten noch neue Resultate
über die jeweiligen physikalischen oder biologischen Modelle.

## Gemeinsamer Prüfvertrag

Die öffentlichen Eingaben und Belege sind unveränderliche Daten. Die
Rechenwege verwenden `ExactRational`. Jeder Prüfer erhält die vom Aufrufer
erwartete Quelle zusätzlich zum Beleg und prüft beide auf Übereinstimmung.
Anschließend rechnet er die behauptete Eigenschaft auf dieser Quelle nach.
Ein gültiger Beleg für ein anderes Netzwerk, andere Marginalverteilungen,
einen anderen Kanal oder eine andere Matrix ist keine Freigabe.

`IterationLimits` begrenzt Arbeit, gleichzeitig gehaltene Zellen und Zeit.
`CertificateWork` prüft zusätzlich die bestehende rationale Bitgrenze und
Abbruchsignale. Unteraufrufe bezahlen ihre Arbeit und berücksichtigen die
Daten, die der Aufrufer währenddessen behalten muss. Die SDK-Fassaden bilden
`OptimizationBudget` und `CancellationToken` auf diese Verträge ab.

Ein Ressourcenstopp liefert keinen mathematischen Befund. Insbesondere
bedeutet eine erfolglose begrenzte Suche weder, dass keine Realisierung
existiert, noch dass eine Spektrallücke fehlt. Die ausgewiesene Arbeit ist
deterministisch belastete Rechenarbeit; sie ist keine JVM-Laufzeitmessung.

## 1. Parametrische Reaktionsnetze

`reactions.MassActionSdk.discover(network, maxEdges, budget, cancellation)`
enumeriert gerichtete Kantenteilmengen eines vorgegebenen Komplexpools nach
aufsteigender Kantenzahl. Die Kandidatengrenze zählt auch leere und verworfene
Träger. `search` akzeptiert alternativ einen expliziten Katalog von Trägern.
Es werden keine zusätzlichen chemischen Komplexe erfunden.

Ein Komplex ist ein Vektor nichtnegativer ganzzahliger Exponenten. Für
Parameter \(\theta\) auf einer geschlossenen rationalen Box hat jede Rate die
Form \(a_0+\sum_j a_j\theta_j\). Die Ausgangsraten müssen auf der Box
nichtnegativ sein. Die realisierten Kanten besitzen einen gemeinsamen,
streng positiven rationalen Mindestwert.

Für einen festen Träger löst der vorhandene exakte LP-Kern die
Koeffizientengleichungen der Massenwirkungs-ODE. Hilfsvariablen unter beiden
Endpunktprodukten einer Steigung liefern die exakte Positivitätsbedingung
auf der ganzen Box; eine Enumeration aller Boxecken ist dafür unnötig.
Der gemeinsame Mindestwert wird nach oben bei eins begrenzt. Diese
Normalisierung begrenzt das Suchziel, nicht die zulässigen Reaktionsraten.

`MassActionVerifier` prüft unabhängig:

- sämtliche Koeffizienten der ursprünglichen und vorgeschlagenen
  Polynom-Vektorfelder;
- den Mindestwert jeder vorgeschlagenen affinen Rate;
- einen gerichteten Rückweg für jede vorgeschlagene Kante;
- die Gleichheit der stöchiometrischen Spannräume durch rationale Elimination.

Der Quellenraum enthält ursprüngliche Kanten, deren Rate irgendwo auf der
Box positiv ist; identisch verschwindende Raten tragen keine Richtung bei.
Der Beleg nennt damit einen formalen Spannraum über der Box. Er listet keine
parameterweise aktiven Ausgangsgraphen auf. Auch bei entarteten Intervallen
wird die vollständige affine Koeffizientenidentität verlangt; dieser
konservative Vertrag kann Realisierungen übersehen, die nur auf der
entarteten Box gleich sind.

### Nachgerechnetes Beispiel

Für \(k\in[1,2],a\in[3,4],b\in[1,2]\) wird aus

\[
2A\xrightarrow{k}A+B,\qquad
A+B\xrightarrow{a}2A,\qquad
A+B\xrightarrow{b}2B
\]

automatisch der Träger

\[
2A\mathrel{\mathop{\rightleftarrows}^{k}_{a-b}}A+B
\]

gefunden. Beide liefern
\(\dot A=-kA^2+(a-b)AB\) und \(\dot B=-\dot A\).
Die realisierten Raten sind auf der gesamten Box mindestens eins.
Ein zusätzlicher dreispeziesiger Zyklus, ein unterbestimmtes Ratensystem
mit Mindestwert \(1/2\), Randnullen und manipulierte Quellen sind getrennte
Kontrollen. Der Fund setzt keine Messdaten oder chemische Mechanismen gleich.

## 2. Endlicher Mehrmarginaltransport

`transport.FiniteTransportSdk.search` erhält rationale
Wahrscheinlichkeitsmarginalen sowie die ausdrücklich erlaubten Tupel mit
rationalen Kosten. Fehlende Tupel sind verboten, doppelte Tupel ungültig;
negative Kosten und Atome mit Nullmasse sind erlaubt.

Die Suche löst das duale LP

\[
\max_u \sum_{j,a}\mu_j(a)u_j(a),\qquad
\sum_j u_j(t_j)\leq c(t)\quad\text{für jedes erlaubte }t.
\]

Seine Variablen liefern die Potentiale, seine nichtnegativen
Zeilenmultiplikatoren den Transportplan. Der eigene Transportprüfer benutzt
die ursprünglichen Tupel: Er kontrolliert jede Marginale, die
Nichtnegativität des Plans, jede duale Ungleichung einschließlich unbenutzter
Tupel und die Gleichheit beider Zielfunktionswerte. Schwache Dualität macht
dieses Paar zu einem Optimalitätsbeleg.

`compareDeterministic` prüft zuerst diesen Beleg erneut. Dann enumeriert es
vollständig, welches erlaubte Tupel jedes positive Atom der ersten
Marginalen erhält. Jede Zuordnung muss die übrigen Marginalen exakt
erzeugen. Ein verifiziertes leeres Minimum bedeutet, dass im angegebenen
endlichen Träger keine solche Zuordnung existiert. Ein Abbruch lässt die
Frage offen. Die Anzahl der Zuordnungen kann exponentiell wachsen.

### Mischung ist strikt besser als jede deterministische Zuordnung

Alle drei Marginalen sind gleichverteilt auf \(\{0,1\}\). Alle acht Tupel
sind erlaubt. Die Kosten betragen null bei gerader und eins bei ungerader
Parität. Der gefundene optimale Plan legt jeweils \(1/4\) auf
\(000,011,101,110\) und hat Kosten null.

Eine deterministische Zuordnung der beiden Atome der ersten Marginalen muss
zwei komplementäre Tupel wählen, um auch die anderen Marginalen zu erfüllen.
Bei drei Bits haben diese verschiedene Parität: Die Kosten sind stets
\(1/2\). Die allgemeine Enumeration bestätigt das über alle 16 erlaubten
Tupelzuordnungen. Eine weitere Kontrolle mit konstanten Kosten zeigt, dass
ein aufgeteilter Plan auch mit einem deterministischen Optimum gleichziehen
kann; Aufteilung allein beweist keinen Vorteil.

Zusätzliche Tests vergleichen 25 vorzeichenbehaftete 2×2-Kostenprobleme mit
einer unabhängig hergeleiteten Endpunktformel sowie einen dünnen
3×2×1×3-Träger mit erzwungenem Plan und Kosten \(1/4\).

## 3. Informationsvergleiche mit garantierten Intervallen

`information.FiniteInformationSdk.analyze` erhält eine endliche
Quellenverteilung \(P(X)\), einen Kanal \(P(Y\mid X)\), eine boolesche
Beobachtung \(f(X)\) und die gewünschte Zahl von Reihentermen. Die Quelle
darf korreliert oder verzerrt sein. Zunächst entsteht die exakte gemeinsame
Verteilung von \(f(X)\) und \(Y\). Nullwahrscheinlichkeiten tragen null bei.

Für jeden nichtverschwindenden Summanden von

\[
I(f(X);Y)=\sum_{b,y}p(b,y)\log_2\frac{p(b,y)}{p(b)p(y)}
\]

wird das Argument als \(2^k u\), \(1\le u<2\), geschrieben. Mit
\(z=(u-1)/(u+1)\) und \(n\) Reihentermen gilt

\[
2\sum_{j=0}^{n-1}\frac{z^{2j+1}}{2j+1}
\le\ln u\le
2\sum_{j=0}^{n-1}\frac{z^{2j+1}}{2j+1}
+\frac{2z^{2n+1}}{(2n+1)(1-z^2)}.
\]

Der Nenner \(\ln 2\) erhält ebenfalls ein positives rationales Intervall.
Die Intervallarithmetik erhält obere und untere Grenzen. Der separate
Prüfer rekonstruiert die gemeinsame Verteilung spaltenweise aus der
Originalquelle und überprüft die ausgegebene Einschließung.

`compare` meldet eine strikte Ordnung nur bei getrennten Intervallen.
Überlappung ergibt `UNDECIDED`; ein Ressourcenstopp ergibt `UNAVAILABLE`.
Ein Gleichstand wird nicht als strikte Ordnung ausgegeben. Die Methode
vergleicht die angefragten Beobachtungen, sie enumeriert keine vollständige
Klasse boolescher Funktionen.

### Die Quellenkorrelation kehrt die Rangfolge um

Der Kanal kippt jedes von drei Bits unabhängig mit Wahrscheinlichkeit
\(1/10\). Verglichen werden \(f(X)=X_1\) und die Mehrheit der drei Bits.
Bei der korrelierten Quelle wird ein latentes faires Bit unabhängig an jeder
Koordinate mit Wahrscheinlichkeit \(1/10\) gekippt. Acht Reihenterme liefern
die folgenden konservativ gerundeten Einschließungen in Bit:

| Quelle | Koordinate | Mehrheit | Bewiesener Vergleich |
| --- | --- | --- | --- |
| Drei unabhängige faire Bits | [0.53100, 0.53101] | [0.45724, 0.45725] | Koordinate größer |
| Latentes Bit mit privaten Fehlern | [0.64704, 0.64705] | [0.70868, 0.70869] | Mehrheit größer |

Es geht hier um Information über die gesamte Kanalausgabe \(Y\), nicht um
eine Vorhersagegüte für das latente Bit. Exakte 0-/1-Bit-Kontrollen,
verzerrte Quellen und ein unabhängiger ganzzahliger Entropievergleich
ergänzen das Beispiel.

## 4. Endliche Spektrallücken

`positivity.FiniteSpectralGapSdk.certify` konstruiert rationale
LDL-Faktorisierungen für eine symmetrische Matrix \(H\) und
\(H^2-\gamma H\), \(\gamma>0\). Der unabhängige Prüfer multipliziert die
gelieferten Einheitsdreiecksmatrizen und nichtnegativen Diagonalgewichte
aus und vergleicht beide Identitäten mit der ursprünglich angefragten Matrix
und Schranke. Er führt die LDL-Suche nicht erneut aus.

Aus \(H\succeq0\) und \(H^2-\gamma H\succeq0\) folgt für jeden Eigenwert
\(\lambda\): \(\lambda\ge0\) und
\(\lambda(\lambda-\gamma)\ge0\). Damit liegt kein Eigenwert in
\((0,\gamma)\). Die nichtverschwindenden Diagonalgewichte geben wegen der
invertierbaren Einheitsdreiecksfaktoren zugleich den exakten Rang an.
Ein Nulloperator wird ausdrücklich als solcher ausgewiesen; seine Aussage
über positive Eigenwerte ist leer. Eine positiv definite Matrix hat keinen
Nullgrundzustand.

`search` testet eine endliche vorgegebene Liste positiver rationaler
Schranken und liefert deren größten vollständig geprüften Erfolg. Ein
Kandidaten- oder Arbeitsabbruch liefert keine Behauptung über das Maximum.
Das externe Beispiel verwendet den Graph-Laplacian eines Viererzyklus mit
Spektrum \(\{0,2,2,4\}\): Aus den Kandidaten 1, 2, 3 wird 2 bestätigt,
mit drei positiven und einem verschwindenden Eigenwert. Die Kerntests
verwenden zusätzlich den Dreierpfad und eine Familie rationaler Matrizen
mit unabhängig bekannten Spektren.

## Vorhandene Bausteine und offene Übertragungen

Die Reparaturideen der Fourier-Arbeit werden bereits durch
[`OperatorPlanSdk`, `SpectralBatchSdk` und `ComposedBilinearSdk`](spectral-matrix-composition.md)
ausführbar abgedeckt. Die Beispiele behalten ihre direkten Kontrollen:
spektrale Reparatur kann teurer sein und wird dann verworfen. Der vorhandene
[Matrixzentren-Vergleich](rational-formula-realization.md) deckt einen
allgemeinen Teil der nichtkommutativen Identitätsfragen ab. Eine zusätzliche
Implementierung derselben endlichen Operationen wäre kein neuer Befund.

Für unendliche Baumkapazitäten fehlen hier zertifizierte unendliche Flüsse
und Reihenschranken. Für globale Gitteroptimalität fehlen vollständige
Potentialklassen und kontrollierte unendliche Restsummen. Für die
Laughlin-Aussage fehlen die Fock-Raum-Relationen und ein gleichmäßiger
Übergang über Systemgrößen. Die vier neuen endlichen APIs lösen diese
zusätzlichen Beweispflichten nicht.

## Reproduktion

Der lokale Maven-Lauf vom 2. Dezember 2026 gegen die frisch installierten
`0.5.5-SNAPSHOT`-JARs lieferte folgende belastete Arbeitszähler. Die Beispiele
verwenden 20.000.000 Arbeitseinheiten, 100.000 Zellen und höchstens 64
Kandidaten pro SDK-Aufruf; die Informationsreihe verwendet acht Terme.

| Beispiel / SDK-Aufruf | Suche oder Vergleich einschließlich interner Prüfungen | Zusätzliche eigenständige Belegprüfung | Vollständiger deterministischer Vergleich |
| --- | ---: | ---: | ---: |
| Reaktionsrealisierung | 226387 | 854 | entfällt |
| Paritätstransport | 23456 | 404 | 1143 |
| Information, unabhängige Quelle | 20672 | im Beispiel nicht separat ausgewiesen | entfällt |
| Information, korrelierte Quelle | 24422 | im Beispiel nicht separat ausgewiesen | entfällt |
| Viererzyklus, drei Lückenkandidaten | 4839 | 975 | entfällt |

Der Transportvergleich enthält seine erneute Prüfung des optimalen Plans.
Jeder Informationsvergleich enthält die Konstruktion und interne Prüfung
beider Beobachtungen. Die Informations-CLI ruft danach noch beide
eigenständigen Prüfer auf; deren zusätzliche Zähler sind nicht Teil der
angegebenen Vergleichskosten. Die Tabelle behauptet somit keine vollständig
gemessene CLI-Laufzeit oder einen Geschwindigkeitsgewinn. Die Programme geben
ihre aktuellen Zähler bei jeder erneuten Ausführung aus.

Java 25 und Maven 3.9.9 oder neuer aus der 3.x-Linie:

```sh
mvn -pl regelsuche-math-algorithms,regelsuche-optimization-sdk -am test
mvn -pl regelsuche-optimization-sdk,regelsuche-bom -am install
mvn -f examples/external-consumers/checked-math-java25/pom.xml clean verify
```

Nach dem ersten Lauf können bei gefülltem Maven-Cache dieselben Befehle mit
`-o` offline laufen. Die neuen Kern-/SDK-Klassen und ihre Tests werden im
regulären Maven-Lebenszyklus zusätzlich mit `-Xlint:all -Werror` kompiliert.
Der externe Consumer verwendet ausschließlich seine aufgelösten JARs; er
besitzt keine Abhängigkeit auf Reactor-Quellverzeichnisse.
