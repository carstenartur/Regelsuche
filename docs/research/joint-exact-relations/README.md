# Gemeinsame exakte Relationen und algebraische Reihen modulo Primzahlpotenzen

Stand: 10. Dezember 2026. Dieser Bericht beschreibt zwei ausdrückliche SDK-Optionen.
Die bestehenden Konstruktoren, Profile und Standardanbieter für Folgen bleiben unverändert.

## Hypothesen und Informationsgrenze

Eine einzelne implizite Gleichung kann zwei ganzzahlige nächste Werte zulassen.
Mehrere gleichzeitig geltende Gleichungen können deren Schnitt auf einen Wert
einschränken. Der bisherige Anbieter verwirft jede einzeln mehrdeutige Relation.
Der neue Anbieter behält exakt bestätigte Relationen auch in diesem Fall.

Eine vorgegebene algebraische erzeugende Funktion kann unter einer expliziten
Nichtsingularitätsbedingung in einen endlichen Automaten modulo einer
Primzahlpotenz umgewandelt werden. Ein solcher Automat erlaubt auch Indizes,
deren vorhergehendes Präfix nicht materialisiert werden kann.

Die Relationssuche erhält ausschließlich den Anpassungsblock. Der Aufrufer
übergibt mindestens fünf weitere Beobachtungen getrennt. Keine dieser
Beobachtungen verändert die Monomfront, Koeffizientenrekonstruktion oder
Relationsauswahl. Der Reihenpfad erhält ein explizites Polynom und einen
Anfangswert. Ein vorgeschlagenes Polynom wird anschließend separat gegen
unabhängige Beobachtungen geprüft. Eine endliche Übereinstimmung beweist keine
Identität für die Quelle dieser Beobachtungen.

## Implementierung und Grenzen der Relationssuche

`JointPolynomialSequenceRelations.fit` erweitert die Monomfront aus der
Konstante nur entlang modular unabhängiger Spalten. Abhängige Leitmonome sperren
ihre Vielfachen. Zwei Primkörper, rationale Rekonstruktion und eine separate
ganzzahlige Auswertung sämtlicher Anpassungsfenster werden aus dem bestehenden
mathematischen Kern wiederverwendet. Eine modulare Abhängigkeit ist ausschließlich
ein Vorschlag. Die begrenzte Front ist keine vollständige Gröbner-Basis des
Verschwindungsideals und keine Vollständigkeitsgarantie für kleine Relationen.

Der explizite Suchraum bleibt beim vorhandenen Datentyp: höchstens Ordnung sechs,
Gesamtgrad drei, Zielgrad zwei, acht Terme und Koeffizientenbetrag 256.
Ordnung, Grad, insgesamt besuchte Monome, Relationszahl, Aufwand und Bitlänge
sind zusätzlich konfigurierbar begrenzt. Es werden mindestens 20 Anpassungswerte
verlangt; maximal 65.536 Beobachtungs-/Prognoseeinträge und 65.536 Einträge eines
Eliminationspuffers sind zulässig. Eine Grenze liefert keinen partiellen Fit.

Zur gemeinsamen Fortsetzung werden Index und bekannte Vorgänger exakt
eingesetzt. Liegt eine lineare Gleichung vor, wird ihre mögliche ganzzahlige
Lösung gegen alle anderen Gleichungen geprüft. Andernfalls reduziert der
vorhandene `BuchbergerAlgorithm` die univariaten Quadrate; die gemeinsame
ganzzahlige Wurzelmenge wird exakt berechnet. Schritte und Paare sind beschränkt.
Der generische rationale Pfad belastet das Budget konservativ und verlangt
`32 * Eingangskoeffizientenbits + 64` als Zwischenwertgrenze. Diese Vorsicht kann
eine tatsächlich billigere Rechnung ablehnen. Der lineare Pfad benötigt diese
konservative Schranke nicht.

Die Ergebniszustände unterscheiden:

| Zustand | Bedeutung |
| --- | --- |
| `UNIQUE` | Jeder geforderte Schritt besitzt unter den gelieferten Gleichungen genau eine ganzzahlige Lösung. |
| `AMBIGUOUS` | Mehrere gemeinsame Wurzeln oder nur identisch verschwindende Bedingungen; auch keine gefundene Relation autorisiert keine Prognose. |
| `INCONSISTENT` | Eine reservierte Beobachtung widerspricht einer Gleichung oder es existiert keine gemeinsame ganzzahlige Lösung. |
| `BUDGET_EXHAUSTED` | Eine explizite Grenze verhindert den vollständigen Fit beziehungsweise die vollständige Prüfung. |

Reservierte Beobachtungen werden zuerst vollständig auf exaktes Verschwinden
geprüft. Dadurch bleibt ein später Widerspruch sichtbar, selbst wenn eine frühere
Vorhersage mehrdeutig war. Danach muss jeder reservierte Wert ohne Kenntnis seines
Werts eindeutig vorhergesagt werden. Die Prognose ist weiter bedingt auf die
Gültigkeit der aus endlichen Daten vorgeschlagenen Gleichungen.

## Algebraische Reihen und Cartier-Zustände

`AlgebraicModularSeries` akzeptiert das vorhandene exakte `Polynomial` in den
Variablen `x` und `y`, ganzzahlige Koeffizienten, einen expliziten ganzzahligen
Anfangswert `c`, eine Primzahl `p` und einen positiven Exponenten `alpha`.
Voraussetzungen sind exakt `P(0,c)=0` und `P_y(0,c) != 0 mod p`. Singuläre
Polynome, nichtganzzahlige Koeffizienten, andere Variablen oder zusammengesetzte
Basen werden als `INVALID_PREREQUISITE` gemeldet.

Nach der Verschiebung `Q(x,y)=P(x,y+c)` werden die gewöhnlichen bivariaten
Polynome

\[
D(x,y)=Q(xy,y)/y,\qquad
N(x,y)=yQ_y(xy,y)+cD(x,y)
\]

gebildet. Wegen `Q(0,0)=0` hat `D` keine negativen Exponenten, und sein
konstanter Koeffizient ist eine Einheit modulo `p`. Für `k=p^(alpha-1)` ist
der Anfangszustand `S0=N*D^(k-1)`. Die Transition für die Ziffer `r` lautet

\[
S\longmapsto\Lambda_{r,r}\left(SD^{(p-1)k}\right)\pmod {p^\alpha}.
\]

`Lambda` behält nur Monome, deren beide Exponenten modulo `p` gleich `r`
sind, und teilt die verbleibenden Exponenten nach Abzug von `r` durch `p`.
Jeder Zustand repräsentiert dieselbe rationale Nennerpotenz `D^k`.
Seine Ausgabe ist der konstante Koeffizient von `S` geteilt durch den
konstanten Koeffizienten von `D^k` modulo `p^alpha`.

Eine Breitensuche schließt sämtliche erreichbaren Zustände unter allen
Zifferntransitionen ab. Die resultierenden unveränderlichen Zustände enthalten
ihre exakten modularen Zählerpolynome, Transitionen und Ausgaben. Indizes werden
von der niedrigsten zur höchsten Basis-p-Ziffer gelesen. Diese Konstruktion
lernt keine Ziffernmuster aus einem endlichen Präfix.

Es handelt sich um die expandierte Cartier-Konstruktion, nicht um die kompakte
Basis-p/Q-Darstellung oder den asymptotischen Optimierungsalgorithmus der
Referenz. Minimale Automaten werden nicht behauptet. Die Standardgrenzen sind
Modulus 65.536, 4.096 Zustände, 16.384 Terme je temporärem Polynom,
1.000.000 gespeicherte Zustands-/Transitionseinträge, Gesamtgrad 2.048,
30.000.000 gezählte Operationen und 4.096 Bits für exakte Eingaben und
Voraussetzungsrechnungen. Kopien der begrenzten Tabellen und einzelne temporäre
Polynome können gleichzeitig vorliegen; die Eintragsgrenze ist kein Bytezähler.
Eine ausgeschöpfte Grenze liefert keinen unvollständigen Automaten. Bereits vor
der Variablenprüfung begrenzt die konstante Termzahlabfrage das Eingabepolynom.
Jede anschließend belastete Termprüfung weist Variablenkarten mit mehr als zwei
Einträgen unmittelbar zurück und prüft höchstens die beiden Namen `x` und `y`.
Eine globale Variablenmenge aus beliebig großen Monomen wird nicht aufgebaut.

Die Koeffizienten müssen nur p-adisch ganzzahlig sein. Sie müssen keine ganzen
Zahlen in Z sein: `2*y-x-y^2` mit Anfangswert null ist beispielsweise für `p=3`
unterstützt. Die Auswertung liefert ausschließlich Restklassen.
`reconstructBounded` rekonstruiert eine vorzeichenbehaftete ganze Zahl nur bei
einer vom Aufrufer unabhängig gerechtfertigten Schranke `|a| <= B` und
`Modulus > 2*B`. Der Aufruf beweist die behauptete Schranke nicht.

## Gemessener Vergleich und Gegenproben

Das eingefrorene kleine Mechanismenpanel verwendet 25 Anpassungswerte, fünf
reservierte Beobachtungen und zehn anschließend verlangte Werte. Beide Arme
haben denselben Gesamtdeckel von 2.000.000 gezählten Arbeitseinheiten inklusive
Fit, reservierter Prüfung und aller Prognosen. Der Vergleichsarm ruft den
unveränderten `PolynomialSequenceRelations.learn` auf und verlangt einstimmige
vollständige Prognosen aller bestätigten Einzelrelationen. Der neue Arm verlangt
die gemeinsame Erfüllung seiner bestätigten Gleichungen. Die Zähler sind
deterministische Recheneinheiten, keine CPU-Zeitmessungen.

| Panelzeile | Einzelrelationen | Gemeinsames System | Arbeit einzeln | Arbeit gemeinsam |
| --- | --- | --- | ---: | ---: |
| Alternierende Rampe `(-1)^n*(n+1)` | 10/10 richtig | 10/10 richtig | 117.000 | 126.091 |
| Somos-5, Anfangswerte eins | 10/10 richtig | 10/10 richtig | 608.572 | 591.830 |
| `a_n=2*a_(n-1)+n^3`, `a_0=1` | 10/10 richtig | 10/10 richtig | 322.874 | 312.267 |
| Unabhängige Zufallsfolge 1 | Enthaltung | Enthaltung | 667.852 | 638.937 |
| Unabhängige Zufallsfolge 2 | Enthaltung | Enthaltung | 667.890 | 638.655 |
| Unabhängige Zufallsfolge 3 | Enthaltung | Enthaltung | 667.830 | 638.817 |

Die Zufallskontrollen verwenden den festen Java-Seed `0x4a4f494e54` und
gleichverteilte ganze Zahlen aus `[-1.000.000, 1.000.000]`. Das Panel belegt
keinen Genauigkeitsgewinn: beide Arme treffen drei Signalfolgen und enthalten
sich auf drei Kontrollen. Die Kosten steigen bei der alternierenden Rampe und
sinken bei den übrigen Zeilen. Die Familien prüfen bekannte Mechanismen und
sind kein unabhängiger öffentlicher Rangvergleich.

Der separat festgelegte Algebrafall `z^2-4=0` und `z^2-5z+6=0` besitzt jeweils
zwei ganzzahlige Lösungen, gemeinsam aber ausschließlich `z=2`. Der bestehende
Einzelrelationspfad enthält sich für beide Gleichungen; das gemeinsame System
liefert dreimal den Wert zwei. Weitere Tests halten Mehrdeutigkeit,
Widersprüche, nichtganzzahlige und nichtreelle Lösungen sowie bei Null
verschwindende Bedingungen auseinander. Die adaptive Anpassung behält auf
der alternierenden Rampe mindestens eine einzeln mehrdeutige Gleichung. Eine
Änderung der letzten reservierten Beobachtung ändert den Fit nicht und wird
als Widerspruch gemeldet.

Für die vorgegebene Catalan-Gleichung `y-1-x*y^2=0`, Anfangswert eins,
werden 128 unabhängig mit der ganzzahligen Quotientenformel berechnete
Koeffizienten geprüft:

| Modulus | Erreichbare Zustände | Konstruktionsarbeit | Abweichungen unter 128 Koeffizienten |
| ---: | ---: | ---: | ---: |
| 2 | 5 | 143 | 0 |
| 4 | 6 | 464 | 0 |
| 8 | 15 | 5.315 | 0 |
| 9 | 26 | 12.091 | 0 |
| 5 | 8 | 781 | 0 |

Weitere unabhängige Faltungsrechnungen prüfen 48 Koeffizienten von
`y=1+x*y^3` modulo vier und 64 Motzkin-Koeffizienten modulo neun. Ein
Catalan-Präfix wird vom Motzkin-Automaten verworfen. Getestet werden außerdem
zwei verschiedene Anfangszweige desselben Polynoms, ein Gradabfall modulo der
Primzahl, ein p-adisch ganzzahliger Zweig mit nichtganzzahligen rationalen
Koeffizienten, Indizes `2^4096-1` und `2^4096`, Invarianz unter führenden
Nullziffern sowie ungültige Voraussetzungen und sämtliche Konstruktionsgrenzen.
Eine geänderte 30. Beobachtung wird separat als modularer Widerspruch erkannt.

### Ein früherer begrenzter Pfad scheiterte

Der erste Implementierungslauf schickte auch bereits linear spezialisierte
Systeme durch die konservativ begrenzte rationale Gröbner-Rechnung. Dabei
scheiterte die Somos-5-Prognose im Zwei-Millionen-Panel an einer Grenze,
während der vorhandene Anbieter sie löste. Der lineare Fast Path prüft jetzt
die einzige mögliche Lösung direkt gegen alle Gleichungen. Die obige Tabelle
enthält den nach dieser Änderung vollständig erneut ausgeführten Vergleich.
Diese Änderung betrifft die Rechnung, nicht die Auswahl der Panelzeilen.

## Öffentliche SDK-Aufrufe

```java
var limits = JointPolynomialSequenceRelations.Limits.standard();
var result = RegelsucheDiscovery.discoverJointSequenceRelations(
        0, fittingTerms, independentReservedTerms, 10, limits);
// result.fit(): vorgeschlagene, exakt angepasste Relationen
// result.continuation(): UNIQUE / AMBIGUOUS / INCONSISTENT / BUDGET_EXHAUSTED

var x = Polynomial.variable("x");
var y = Polynomial.variable("y");
var polynomial = y.subtract(Polynomial.constant(Rational.ONE))
        .subtract(x.multiply(y.pow(2)));
var construction = RegelsucheDiscovery.algebraicSeriesModuloPrimePower(
        polynomial, BigInteger.ONE, 2, 3, AlgebraicModularSeries.Limits.standard());
var automaton = construction.automaton().orElseThrow();
var coefficientModEight = automaton.evaluate(BigInteger.valueOf(1000), 1000);
var finiteEvidence = automaton.validatePrefix(independentTerms, 100_000);
```

Der gesonderte SDK-Einstieg `ExactSequenceDiscovery.validateAlgebraicSeries`
verbindet Konstruktion und unabhängige Präfixprüfung über den Discovery-Dienst.
Er erhält beide Ergebnisse getrennt, sodass auch bei einer falschen
Sequenzhypothese erkennbar bleibt, welches Polynom tatsächlich berechnet wurde.
Es gibt keine automatische Übernahme in die bestehenden Standardportfolios.

## Reproduktion

Java 25 und Maven 3.9.9 oder neuer aus der 3.x-Reihe sind erforderlich.
Die Qualifikation benötigt ausschließlich bereits lokal verfügbare Abhängigkeiten:

```bash
export JAVA_HOME=/workspace/scratch/946b115cffd4/runtime/jdk25-qualified
export PATH="$JAVA_HOME/bin:/workspace/scratch/946b115cffd4/runtime/apache-maven-3.9.16/bin:$PATH"
mvn -B -o \
  -Dmaven.repo.local=/workspace/scratch/946b115cffd4/runtime/m2-sdk-general-1 \
  -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=PolynomialSequenceRelationsTest,JointPolynomialSequenceRelationsTest,AlgebraicModularSeriesTest,ExactSequenceDiscoveryTest,PolynomialSequencePortfolioTest \
  test
java regelsuche-core/src/test/java/de/regelsuche/docs/StrategyCodeReferences.java --check
```

Die neuen mathematischen Klassen und Tests, der Discovery-Dienst und die
SDK-Fassaden werden zusätzlich mit `-Xlint:all -Werror` im Maven-Lebenszyklus
übersetzt. Die Panelzeilen und Automatenzahlen erscheinen im Testprotokoll.
Ein externer OEIS-/MoadeeB-Wettbewerbslauf wurde hier nicht ausgeführt.

Die finale reguläre SDK-Reaktorprüfung bestand mit 27 Tests ohne Fehler oder
übersprungene Tests. Die unveränderte native Komplexitätsentscheidung bestand
mit 17 vorhandenen Hotspot-Identitäten und ohne Ausnahmen. Zwei zunächst zu
große Methoden wurden in die fachlichen Schritte Voraussetzung, Vorbereitung,
Zustandsabschluss beziehungsweise Frontausbau und exakte Aufnahme zerlegt.
Die [Qualifikationsquittung](qualification.md) hält Befehle, Testausgaben,
Methodenmessungen und Quellhashes fest.

## Quellen und erlaubte Schlussfolgerung

- B. Gec, S. Džeroski und L. Todorovski, [Discovery of Exact Equations via Computing the Gröbner Basis](https://link.springer.com/article/10.1007/s10994-026-07112-z), 2026, insbesondere Abschnitt 3.2. Die Arbeit motiviert die Suche nach mehreren exakten Gleichungen über Verschwindungsideale. Die begrenzte modulare Front dieser Änderung ist kein vollständiger MoadeeB-Port.
- E. Rowland und R. Yassawi, [Algebraic power series and their automatic complexity modulo prime powers](https://arxiv.org/html/2408.00750v4), Version 4, 25. Juni 2026, insbesondere Satz 4, Proposition 5 und Abschnitt 2. Die hier verwendete ungescherte Diagonalform ist dieselbe Cartier-Identität vor der Laurent-Scherung. Die stärkeren asymptotischen Zustandsgrenzen und die kompakte Basis-p/Q-Darstellung werden nicht implementiert.

Die Tests belegen eine zusätzliche exakte gemeinsame Lösungsoperation und
einen algebraisch konstruierten modularen Auswertungspfad. Sie belegen weder
einen allgemeinen Gewinn der gelernten Prognose noch eine gültige
Ganzzahlrekonstruktion ohne unabhängig gerechtfertigte Schranke.
