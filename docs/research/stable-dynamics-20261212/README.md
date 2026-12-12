# Stabile symbolische Eingangsdynamik

## Ergebnis und Reichweite

Ein begrenzter Hammerstein-Zweipolfilter ist jetzt im Mathematikkern und über
`RegelsucheDiscovery.fitStableInputDynamics` erreichbar. Der auf frischen
synthetischen Fällen vorab festgelegte Vergleich belegt einen Nutzen für
kubische und sättigende Eingangsanregungen. Für implizite kubische
Rückkopplung bleibt die vorhandene `PolynomialFeedback`-Familie deutlich
besser. Der neue Baustein ergänzt sie; kein Standardportfolio wurde geändert.

Der [Versuchsplan](PROTOCOL.md) wurde in `9b31c52` vor Implementierung und
Datenlauf festgelegt. Die ausgeführte Implementierung samt Treiber trägt
lokal die Kennung `e4d8ba4`. Diese lokalen Commitkennungen sind Provenienz;
der unten beschriebene Archiv-Replay benötigt diese Git-Objekte nicht.
Es wurden keine offiziellen Benchmarkdaten geladen. Die Zahlen
sind Entwicklungsbefunde auf bekannten synthetischen Familien mit
Validierungsauswahl, kein unabhängiger Test und keine Wettbewerbswertung.

## Modell, API und Anschluss

Die Familie beschreibt

`y[t] + a1*y[t-1] + a2*y[t-2] = sum_j beta[j]*phi[j](u[t])`.

Die Eingangsfunktionen sind vorhandene `ScientificFormula`-Bäume. Es findet
keine freie Suche nach beliebigen Nichtlinearitäten statt. Bei festem
Nenner bestimmt spaltenpivotiertes QR die Basisgewichte und zwei
Anfangszustände aus dem freien Simulationsfehler. Eine begrenzte Suche über
vier Koordinatennachbarn verbessert den Nenner. Der Start kommt aus
zeitlichem ARX-QR, ausdrücklich nicht aus einer Frequenzbereichs-BLA.

Der stabile Nenner entsteht aus zwei Schur-Koordinaten und einem expliziten
Radius `R<1`. Reelle, konjugierte und wiederholte Pole sind möglich. Eine
Koeffizientensumme größer als eins ist zulässig; ein pauschales L1-Kriterium
würde stabile Resonanzen ausschließen. Nach binärer Rundung werden die
tatsächlich gespeicherten Koeffizienten geprüft und gegebenenfalls radial
leicht verkleinert. Die Suchkonfiguration erlaubt höchstens `R=.999999`.
Der Fit im Panel verwendet unverändert `.999`.
`poleRadius()` und der Vergleich gegen `R` sind binary64-Berechnungen,
keine nach außen gerundete Intervallbescheinigung. Eine mathematisch exakte
Polwurzel kann den angegebenen Double-Radius im letzten Rundungsbereich
leicht überschreiten. Die separate strikte Einheitskreisprüfung und der
Abstand zu eins bleiben maßgeblich; die API-Kommentare benennen diese Grenze.

```java
var u = ScientificFormula.input(0);
var configuration = StableSecondOrderDynamics.Configuration.defaults(
        List.of(ScientificFormula.literal(1), u, u.multiply(u).multiply(u)));
var fit = RegelsucheDiscovery.fitStableInputDynamics(trainU, trainY, configuration);
var model = fit.estimate().orElseThrow().model();
var history = model.initialize(pastU, pastY, configuration.limits());
var forecast = model.simulate(futureU, history.state().orElseThrow(), configuration.limits());
double[] predicted = forecast.rollout().orElseThrow().outputs();
```

Anwendungen prüfen die Statuswerte und optionalen Ergebnisse vor dem
Zugriff. Ein Budgetende nach einem gültigen Fit erhält dessen beste endliche
Lösung. Ein Budgetende davor erzeugt kein Ersatzmodell. Die Rückgabe hält
außerdem den ersten ausgewerteten stabilen Fit und dessen Kosten fest.

`State` ist der Filterzustand unmittelbar vor der nächsten Eingabe.
`initialize(pastU,pastY,limits)` löst mit zwei Beobachtungsspalten ausschließlich
den Anfangszustand am Beginn der Vergangenheit und propagiert ihn bis zu
deren Ende. Der Fitfehler dieser Vergangenheit und seine Arbeit bleiben
sichtbar. `simulate(futureU,state,limits)` hat kein Argument für zukünftige
Zielwerte. Alternativ sind ein expliziter Nullzustand oder der Zustand aus
zwei vergangenen Ausgaben möglich. Das Verfahren ist kein gelernter
SUBNET-Encoder und beansprucht keine allgemeine diskrete Zustandsarchitektur.

Dieser zeitliche Vertrag gehört weder in einen zustandslosen `EquationModel`
noch in die tabellarische CV. Auch kontinuierliches RK4-Multiple-Shooting
ist kein Ersatz. Deshalb ist die Implementierung ein konkreter Kernbaustein
mit dünnem SDK-Aufruf. Die symbolische Eingangsfunktion bleibt als reine
Formel zugänglich; der dynamische Gesamtzustand wird nicht als statische
Formel oder als algebraischer Suchkeim ausgegeben.

Lineare Polstabilität garantiert keine gültige Eingangsfunktion. `log(u)`,
Divisionen oder Überläufe können eine Simulation weiterhin ungültig machen.
Es gibt keine globale Stabilitätsbehauptung für nichtlineare Rückkopplung.
Samples, gleichzeitig reservierte dichte Zellen, Arbeit, Basisbreite und
Formelgröße sind begrenzt; Abbruchsignale werden weitergereicht.

## Vollständiger Vergleich

48 Fälle entstehen aus sechs Familien, vier frischen Seeds und zwei
Rauschstärken. Jeder Fall hat 512 Fitwerte sowie eine unabhängige
Validierungszeitreihe mit 64 verfügbaren Vergangenheitswerten und 256
bewerteten Zukunftswerten. Alle Methoden sehen dieselbe Vergangenheit.
Drei neue Basen und fünf vorhandene Feedbackformen sind vorab festgelegt.

Die folgende Tabelle zeigt den Median des **gemessenen** Validierungs-RMSE
über jeweils vier Seeds bei Messrauschen mit Standardabweichung 2% der
sauberen Trainingsantwort. Jede Methode wählt ihre Basis/Form über diese
Validierung, daher sind die ausgewählten Fehler keine unabhängigen Tests.

| Erzeugende Familie | Bisheriges Feedback-QR | Erster stabiler QR-/VarPro-Fit | Neuer begrenzter Fit |
| --- | ---: | ---: | ---: |
| Lineare komplexe Pole | 0,089239 | 0,067346 | 0,019721 |
| Zwei reelle Pole | 0,007837 | 0,007597 | 0,007576 |
| Kubische Eingangsanregung | 1,005277 | 0,134956 | 0,048992 |
| Tanh-Eingangsanregung | 0,320147 | 0,146107 | 0,046601 |
| Wiener-Mismatch | 0,547986 | 0,539612 | 0,342457 |
| Implizite kubische Rückkopplung | **0,011261** | 0,091400 | 0,090774 |

Ohne Rauschen liegen die passenden neuen Eingangsfamilien im Bereich
`1e-14` bis `1e-13`, während das bisherige Feedbackmodell dort die
Eingangsnichtlinearität nicht unmittelbar darstellen kann. Beide Verfahren
treffen die linearen Kontrollen bis auf Rundungsfehler. Umgekehrt trifft
das alte implizite Feedback die passende Gegenprobe mit ungefähr `1e-15`;
der neue Filter bleibt bei ungefähr `0,09`. Die Wiener-Kontrolle bleibt
trotz kleinerem Fehler deutlich falsch: Ein besserer Näherungsfehler
belegt keine Wiedergewinnung dieser anderen Architektur.

Alle 816 Kandidaten-/Initialisierungszeilen stehen in
[candidates.csv](run-01/candidates.csv). 144 neue Fits liefern einen
endlichen Bestwert und erreichen das vorab gesetzte Limit von 64
Nennerauswertungen. `RESOURCE_LIMIT` behauptet deshalb keine lokale
Konvergenz. 64 der 240 bisherigen QR-Kandidaten liefern kein Modell;
keiner dieser Fälle wurde entfernt. Der rohe Treiberstatus
`NO_IDENTIFIABLE_FIT` bezeichnet hier nur das leere `Optional` des
vorhandenen Fitters; dieser kann auch wegen einer unzulässigen negativen
impliziten Kubik ablehnen. Der Treiber bestimmt den Ablehnungsgrund nicht.

## Nachoptimierung und Initialzustand getrennt betrachten

Bei allen 72 verrauschten Kombinationen aus Fall und neuer Basis ist der
Fehler gegen die saubere erzeugende Zukunft nach dem begrenzten Fit kleiner
als nach seinem eigenen ersten stabilen Fit; das mediane Verhältnis ist
0,54064. Diese saubere Zukunft geht ausschließlich in die nachträgliche
Analyse ein, nicht in Fit oder Auswahl. Der experimentelle Vorteil bleibt
an die festgelegten Familien und das höhere Rechenbudget gebunden.

Der History-QR-Zustand verbessert dagegen nur 50 dieser 72 Vergleiche gegen
die letzten zwei gemessenen Ausgaben und verschlechtert 22; das mediane
Fehlerverhältnis ist 0,95505. Betrachtet man nur die über gemessene
Validierung gewählte Basis je Fall, verbessert er 19 von 24 und
verschlechtert fünf; das Verhältnis ist dann 0,53137. Die zweite Zahl ist
durch die Auswahl beeinflusst und wird nicht als allgemeine Wirkung
ausgegeben. History-QR bleibt eine explizite Initialisierungsmöglichkeit.
Ein Nullzustand ist bei den vorab festgelegten nichtnull Startzuständen
meist schlechter; auch seine vier Verluste im vollständigen verrauschten
Basisvergleich bleiben erhalten.

## Kosten und Verifikation

Ein Fall kostet für drei neue Basen zusammen 192 Nennerauswertungen und
195 QR-Aufrufe einschließlich der drei ARX-Starts. Die reservierte
Fitarbeit beträgt 1.791.337 Einheiten. Die drei History-Initialisierungen
benötigen weitere drei QR-Aufrufe und 2.700 Einheiten, die drei Forecasts
3.840 Einheiten. Diese Zahlen beschreiben den Hauptarm mit bestem Modell
und History-Initialisierung. Der vollständige tatsächlich ausgeführte
Treiber enthält zusätzlich die drei Initialmodelle und die Last-two-/Zero-
Kontrollen: zusammen sechs History-QRs mit 5.400 Einheiten sowie zwölf
Forecasts mit 15.360 Einheiten pro Fall. Über alle 48 Fälle sind das 288
History-QRs und 576 Forecasts. Die Fitkosten werden dabei einmal gezählt;
der Initialfit ist bereits im Bestfit enthalten.
Der alte Vergleich verwendet fünf QR-Versuche mit 510
Zeilen und 4, 5, 8, 5 beziehungsweise 10 Spalten. Seine freien
Trainings-/Validierungsschritte werden separat berichtet. Die Einheiten
sind kein FLOP-Modell und begründen keinen Vergleich bei gleichem Aufwand.

13 Kern- und ein SDK-Test bestehen im sauberen 12-Modul-Maven-Lauf.
Produktionscode und Testtreiber werden mit `-Xlint:all -Werror` kompiliert.
Die Tests decken unter anderem Polränder, Zustandsfortsetzung, kausale
Initialisierung, singuläre Basen, undefinierte Anregung, Budgetende vor/nach
dem ersten Fit, Ausdrucksgrenzen und Abbruch ab. Der erste fehlgeschlagene
Polrandtest und die technische Korrektur bleiben dokumentiert:
[NUMERICS.md](NUMERICS.md), [roter Lauf](first-test-failure.log),
[sauberer grüner Lauf](clean-maven.log).

Die unveränderte Komplexitätsanalyse aus `ai-knowledge-extractor` v0.1.10
(`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`) erfasst in ihrem regulären
Dateimodus nur Methoden äußerer Typen. Sie meldet hier maximal 7 kognitive
und 7 zyklomatische Punkte. Ein ausdrücklich ergänzender Durchlauf verwendet
dieselbe ursprüngliche `analyzeMethod`-Funktion auf allen JDT-
`MethodDeclaration`-Knoten, einschließlich innerer Klassen und Records:
45 Methoden, höchstens 8 kognitive und 9 zyklomatische Punkte. `Solver.run`
liegt bei 6/5, `evaluate` bei 8/8. Keine Policy oder Baseline wurde gelockert.
Beide Reichweiten bleiben in [äußerer Messung](complexity-outer-methods.json)
und [ergänzender vollständiger Traversierung](complexity-nested-methods.json)
sichtbar; letzteres ersetzt keinen vollständigen Repository-CI-Lauf.

Die [Zusammenfassung](run-01/summary.json) wird ausschließlich aus der
vollständigen CSV mit [summarize.py](summarize.py) erzeugt.

## Reproduktion ohne lokale Git-Objekte

JDK 25 verwenden. [source-bindings.json](source-bindings.json) bindet sechs
unverändert archivierte numerische Quellen und den Treiber sowie sämtliche
244 ursprünglichen Core-Quellen in [core-source.zip](source/core-source.zip).
Der Replay kompiliert davon nur die benötigte Core-Abhängigkeitshülle.
Er verwendet keine Klassen aus einem möglicherweise inzwischen geänderten
Checkout. Die Core-Abhängigkeitshülle benötigt zum Kompilieren Jackson
Annotations 2.23 sowie Core und Databind 2.23.0; ihre SHA-256-Werte werden
ebenfalls geprüft. Die drei Artefakte lassen sich bei Bedarf über die
transitiven Abhängigkeiten von Databind mit Maven beziehen:

```sh
mvn dependency:get -Dartifact=com.fasterxml.jackson.core:jackson-databind:2.23.0
python docs/research/stable-dynamics-20261212/reproduce.py \
  --java-home /path/to/jdk25 \
  --maven-repository /path/to/maven/repository \
  --output /tmp/stable-dynamics-replay
python docs/research/stable-dynamics-20261212/summarize.py \
  /tmp/stable-dynamics-replay/results/candidates.csv
```

Das Skript verweigert ein nichtleeres Ausgabeverzeichnis, prüft alle
Quellhashes, kompiliert die numerischen Quellen mit `-Xlint:all -Werror`
und vergleicht die komplette CSV mit dem ursprünglichen Lauf. Der
Archiv-Replay wurde in einem frischen Verzeichnis ausgeführt; alle 816
Zeilen sind bytegleich. [replay-check.json](archived-replay/replay-check.json)
und die zugehörigen Compile-/Lauflogs dokumentieren diese Prüfung.

Der aktuelle produktive Quellstand und SDK-Zugang können zusätzlich im
regulären Reactor geprüft werden:

```sh
mvn '-P!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=StableSecondOrderDynamicsTest,StableInputDynamicsDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false clean test
```

Eingaben werden durch den festgelegten Java-RNG erzeugt.
[runtime.txt](run-01/runtime.txt) und [manifest.json](manifest.json) binden
die ursprüngliche lokale Ausführung und ihre Artefakte. Die Quell- und
Abhängigkeitsarchive machen deren Reproduktion auch nach thematischem
Publishing unter anderen Commitkennungen möglich.
Die Primärquellen und die ausdrücklich nicht übernommenen Teile von
dynoNet, SUBNET und NL-LFR stehen im eingefrorenen Protokoll.
