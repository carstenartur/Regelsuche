# Java Discovery SDK

Das Java-SDK lässt sich ohne Webanwendung, Spring oder Persistenz verwenden.
Es bietet einen Builder für eigene Suchdomänen. Wer zu gemessenen Eingangsgrößen und
Zielwerten eine Formel sucht, kann direkt die Gleichungssuche aufrufen.
[Wissenschaftliche Gleichungen aus Messreihen suchen](#wissenschaftliche-gleichungen-aus-messreihen-suchen)

## Verantwortungsgrenze

Für eine mit dem Builder definierte Domäne übernimmt Regelsuche:

- deterministische Best-First-Ausführung und kanonische Deduplizierung;
- harte Such- und Gegenbeispielbudgets;
- getrennte Erfolgs-, Widerlegungs-, Unentschiedenheits- und Budgetzustände;
- kanonische, content-addressed Evidence;
- ServiceLoader-basierte Auffindbarkeit externer Domänen.

Der Domänenautor definiert Zustände, legale Übergänge, mindestens eine
Invariante, Zielfunktion, Kandidatenbildung, Gegenbeispielsuche, unabhängigen
Evaluator und Zertifikat. Ein leerer Gegenbeispielfund ist niemals ein Beweis.

Weiterführend: [Release-Quickstart](java-sdk-quickstart.md), [Domain-Tutorial](java-sdk-domain-tutorial.md), [API-Vertrag und Release-Distributionsweg](java-sdk-api-policy.md), [typsichere Java-Integration](type-safe-java-integration.md).

## Abhängigkeit

Für veröffentlichte Discovery-Funktionen ist die Maven-Central-Koordinate
`io.github.carstenartur:regelsuche-discovery-sdk:0.5.5`. Die Java-Pakete beginnen mit
`de.regelsuche`. Der [SDK-Quickstart](java-sdk-quickstart.md) beschreibt die BOM und
den Betrieb aus einem vollständigen SDK-Archiv. Bei einem älteren Archiv gelten die
mitgelieferten Koordinaten, Javadocs und API-Revisionen.

Die wissenschaftliche Gleichungssuche ist im veröffentlichten SDK **0.5.5**
enthalten. Ein Consumer benötigt dafür keinen eigenen Regelsuche-Reaktorbuild.
Das [englische Gleichungs-Tutorial](tutorials/equation-discovery.md) zeigt einen
vollständigen, gegen veröffentlichte Artefakte ausführbaren Einstieg mit Java 25
und Maven 3.9.9 oder neuer aus der 3.x-Linie.

```xml
<dependency>
  <groupId>io.github.carstenartur</groupId>
  <artifactId>regelsuche-discovery-sdk</artifactId>
  <version>0.5.5</version>
</dependency>
```

Für spätere API-Änderungen an `main` gilt der Quellstand **0.5.6-SNAPSHOT**.
Die [aktuelle Übersicht](discovery-status.md) trennt diese Entwicklung vom
Release und von den Quellen historischer Versuche. Für ein erzeugtes
Erweiterungsprojekt, das ausdrücklich den aktuellen Quellstand benötigt,
installiert der folgende Befehl im Repository-Stamm dessen passende SDK-Module:

```bash
mvn -pl regelsuche-discovery-sdk,regelsuche-bom -am install
```

Dieser Quellbuild ist vom veröffentlichten Consumer-Pfad getrennt.
Die Consumer-Prüfung baut das Beispiel und den erzeugten Starter außerhalb des
Quellreaktors mit eigenen, anfangs leeren Maven-Caches. Sie prüft den
Runtime-Abhängigkeitsbaum und vergleicht die SHA-256-Werte der tatsächlich
verwendeten SDK-JARs mit denen im entpackten SDK-Archiv. Interne
Projektabhängigkeiten oder gleichnamige Artefakte können die geprüften
Archivbytes deshalb nicht unbemerkt ersetzen.

## Domäne definieren

Der Builder verdrahtet die portable `DiscoveryDomain`-Schnittstelle. Ein
domäneneigener Codec verbindet den fachlichen Java-Eingabetyp mit dem vorhandenen
Seed-Format; derselbe Codec wird im Generator und im typisierten Binding benutzt:

```java
DiscoveryInputCodec<Input> inputCodec = DiscoveryInputCodec.of(Input::payload, Input::parse);
var domain = DiscoveryDomainBuilder
    .<State, Candidate, Certificate>domain("my-domain", "v1")
    .generator(seed -> initialStates(inputCodec.decode(seed.payload())))
    .stateCodec(State::canonical)
    .invariant("valid-state", this::checkInvariant)
    .operator("next", this::successors)
    .objective(this::assess)
    .candidate(this::candidateFrom, Candidate::canonical)
    .counterexamples(this::findCounterexample)
    .evaluator(this::evaluateOnHoldout)
    .certificate(
        "MY_CERTIFICATE",
        Certificate::canonical,
        Certificate::canonical)
    .build();
var typedDomain = TypedDiscoveryDomain.of(domain, inputCodec);
```

`Input`, `payload`, `parse` und `initialStates(Input)` gehören zur jeweiligen
Domänendefinition. Die Strings bei `invariant`, `operator` und `certificate`
benennen neu definierte Beiträge; die übergebenen Methoden bestimmen deren
Verhalten. Sie wählen keine versteckten Verfahren über String-Konstanten aus.

Unvollständige Definitionen und doppelte Operator- oder Invariantenidentitäten
werden abgewiesen. Invariante, Gegenbeispielsuche, Evaluator und
Zertifikatsvertrag sind nicht optional. Die vollständige, ausführbare
Beispieldomäne liegt unter
`examples/external-consumers/geometric-sequence-domain-java25`.

## Lauf ausführen

```java
DiscoveryRun<Candidate, Certificate> run =
    RegelsucheDiscovery.forDomain(typedDomain)
        .campaign("my-campaign")
        .seed("seed-1", input, "student-example")
        .budget(DiscoveryBudgets.small())
        .run();
```

`input` muss zum Eingabetyp der gewählten Domäne passen. Eine fremde
Eingabeklasse oder ein roher String-Payload kompiliert an diesem Einstieg nicht.
Die ursprüngliche `forDomain(domain).seed(id, payload, source)`-Form bleibt als
explizite Text-/Kompatibilitätsgrenze verfügbar. Der Codec erhält die bisherigen
Payloadbytes, wenn bestehende Evidence-Identitäten unverändert bleiben sollen.

`DiscoveryRun` stellt Ergebniszustand, ausgewählten Kandidaten, Zertifikat,
Gegenbeispiele, verbrauchte Arbeit und kanonische Evidence getrennt bereit. Ein
zu kleines Budget endet `BUDGET_EXHAUSTED` ohne erfundenes Zertifikat; ein
widerlegter Kandidat endet `REFUTED`. Die öffentliche API bietet keinen
`DiscoveryRun`-Konstruktor; gewöhnliche Consumer erhalten Läufe über die
SDK-Fassade. Das ist keine Sicherheitsgrenze gegen Reflection oder absichtlich
erzeugte Split Packages. Maßgeblich bleiben die kanonische Evidence und ihre
unabhängige Prüfung.

## Ergebnisse verständlich prüfen

`DiscoveryRunAssertions` bietet eine kleine, von JUnit unabhängige
Assertionsschicht. Sie prüft ausschließlich die öffentliche Ergebnissicht und
wirft bei einer Abweichung einen `AssertionError` mit dem Evidence-Hash. Sie
verändert weder den Status noch die mathematische Bedeutung eines Laufs.

```java
import static de.regelsuche.sdk.discovery.DiscoveryRunAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

assertThat(run)
    .isConfirmed()
    .hasCounterexampleContaining("multiplier 1")
    .candidateSatisfies(candidate ->
        assertEquals(2, candidate.multiplier()))
    .certificateSatisfies(certificate ->
        assertEquals(2, certificate.multiplier()))
    .hasContentAddressedEvidence();
```

Die terminalen Zustände bleiben ausdrücklich verschieden:

```java
assertThat(refutedRun).isRefuted();
assertThat(inconclusiveRun).isInconclusive();
assertThat(shortRun).isBudgetExhausted();
```

`isConfirmed()` verlangt Kandidat und Zertifikat. Alle nicht bestätigten
Statusmethoden verlangen, dass keine ausgewählten Objekte veröffentlicht
werden. Domänenspezifische Aussagen bleiben normale Java-Assertions innerhalb
von `candidateSatisfies(...)` beziehungsweise `certificateSatisfies(...)`.
Weitere Prüfungen decken Gegenbeispielanzahl, ausgeführte Ressourcen,
Übergangsannahmen und die content-addressed Evidence ab.

## Wissenschaftliche Gleichungen aus Messreihen suchen

Der Aufruf ist im oben beschriebenen Java-25-Release 0.5.5 verfügbar. Jede Zeile enthält
die Eingangsgrößen einer Beobachtung. Der Zielvektor enthält pro Zeile einen Messwert.
Das Beispiel verwendet die Fassade `de.regelsuche.sdk.discovery.RegelsucheDiscovery`.

```java
var result = RegelsucheDiscovery.discoverEquations(trainingInputs, trainingTargets);
result.best().ifPresent(best -> {
    System.out.println(best.model().expression());
    double prediction = best.model().predict(new double[] {2.5, 4.0});
    System.out.println(prediction);
});
result.measurement().ifPresent(probe ->
    System.out.println(probe.inputs() + " -> " + probe.firstPrediction()
                       + " / " + probe.secondPrediction()));
```

Das Vorhersagebeispiel setzt zwei Eingangsgrößen in derselben Reihenfolge wie im Training voraus.
Mit `result.parsimonious()` erhält man eine nach dem gepaarten Validierungsvergleich ausgewählte
einfache Alternative. Die Suche gibt empirische Hypothesen, zwei Validierungsfehler und gegebenenfalls eine zusätzliche
Messung zurück. Wenn mehrere Beobachtungen zu einer Messreihe gehören, hält der Aufruf
`discoverEquations(trainingInputs, trainingTargets, seriesIds)` ganze Serien zurück.
Mit `result.coefficientComparisons()` lässt sich eine vermutete Beziehung zwischen Koeffizienten prüfen.
Jeder Eintrag enthält die eingeschränkte Formel und genau die frei angepasste Formel, aus der sie
abgeleitet wurde. Die Fehler beider Formeln stammen aus denselben zurückgehaltenen Messpunkten.
Die Liste folgt der Rangfolge der eingeschränkten Formeln. Ein Eintrag bleibt auch dann einsehbar,
wenn die Bindung auf einer Validierungsmenge zu größeren Fehlern führt.

```java
for (var vergleich : result.coefficientComparisons()) {
    var frei = vergleich.unrestricted();
    var gebunden = vergleich.restricted();
    System.out.printf("%s -> %s%n", frei.model().expression(), gebunden.model().expression());
    System.out.printf("Freie Parameter %d -> %d, Rand-NMSE %.4g -> %.4g%n",
            frei.model().fittedParameterCount(), gebunden.model().fittedParameterCount(),
            frei.edgeNmse(), gebunden.edgeNmse());
}
```

`withinInteriorStandardError()` und `withinEdgeStandardError()` vergleichen die paarweisen
Fehlerdifferenzen getrennt je Validierungsmenge. `withinOneStandardError()` verlangt beide Kriterien.
Der Vergleich beschreibt die Vorhersagen auf diesen Daten. Abhängige Messpunkte, die Zahl der
versuchten Beziehungen und die Wahl der Maßeinheiten beeinflussen seine Interpretation.

Für einen bestimmten Vergleich kann das SDK einen Messpunkt aus den tatsächlich erreichbaren Einstellungen
auswählen. `feasibleInputs` enthält dieselben Merkmale in denselben Einheiten wie beim Training.
Im Beispiel beträgt der maximale absolute Messfehler 0,02 Einheiten der Zielgröße.

```java
var plan = vergleich.designMeasurement(feasibleInputs, 0.02);
plan.ifPresent(messung -> {
    System.out.println(messung.inputs());
    System.out.println(messung.unrestrictedPrediction());
    System.out.println(messung.restrictedPrediction());
    // Nach der Messung am gewählten Punkt:
    System.out.println(messung.assess(beobachteterWert));
});
```

Bleibt `plan` leer, reichen die angebotenen Punkte bei dieser Genauigkeit für eine sichere Trennung
der Vorhersageintervalle nicht aus. Bei unterschiedlichen Gerätegenauigkeiten akzeptiert derselbe
Aufruf pro Zeile eine eigene absolute Fehlerschranke. Weicht die tatsächliche Genauigkeit von der
geplanten ab, berücksichtigt `assess(beobachteterWert, tatsaechlicheSchranke)` diese Änderung.
[Messplanung, Kontrollversuch und Oszillatorbeispiel](research/coefficient-measurements.md)

[Koeffizientenverhältnisse und Validierung](research/coefficient-relations.md) · [Datenvertrag und erstes Benchmarkprotokoll](research/scientific-equation-discovery.md) · [Additive, rationale und periodische Gleichungen mit Benchmarkergebnissen](research/sparse-equation-discovery.md)

### Vorhersagen für einen zulässigen Bereich auswählen

```java
var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.broadSearch());
// Ein Eingang zwischen 0 und 4, zulässige Antworten zwischen 0 und 10.
var bounded = result.selectForBox(new double[] {0}, new double[] {4}, 0, 10);
// Nur wenn der tatsächliche Einsatzbereich unbekannt ist.
var estimated = result.selectForExtrapolation(x, y);
```

`selectForBox` prüft alle Achsen gemeinsam über ihre geschlossenen Intervalle.
Eine Formel muss in der Intervallrechnung für jede Zwischenoperation endliche
Werte und am Ende den vorgegebenen Wertebereich liefern. Bleibt das unklar,
kann die Suche den Bereich bis zu achtmal entlang eines Pfades unterteilen.
Bei fehlender typisierter Auswertung oder unzureichender Eingrenzung wird die
Formel übersprungen. Eine leere Auswahl belegt daher keine Singularität.

Bei voneinander abhängigen Eingaben sind häufig nur bestimmte Kombinationen
zulässig. Dafür kann `selectForDomain` einzelne zulässige Punkte prüfen.
`selectForExtrapolation` erhält ausschließlich die ursprünglichen Beobachtungen
und schätzt einen erweiterten Bereich. Die Auswahl kann ungültige Stellen übersehen.
Alle drei Aufrufe lassen die Rangliste unverändert. Eine bestandene Prüfung sagt
nichts über die Genauigkeit an neuen Messpunkten aus.
[Vergleich mit der bisherigen Auswahl](research/guarded-formula-domains/README.md)

### Vorhersage und einfaches Gesetz am selben Messpunkt vergleichen

Der Aufruf gibt den regulären Validierungsgewinner und die einfachere, auf beiden Validierungsgruppen verträgliche Hypothese zurück. Der reguläre Rang berücksichtigt den Vorhersagefehler und einen Komplexitätszuschlag. Die einfache Alternative muss den gepaarten Ein-Standardfehler-Vergleich bestehen. Außerdem darf ihr mittlerer quadratischer Fehler in jeder Gruppe höchstens doppelt so groß sein wie der des Erstplatzierten, abgesehen von Rundungstoleranzen. Die Grenze verhindert, dass ein einzelner großer Fehler den eigenen Vergleichsmaßstab beliebig aufweitet. Die statistischen Angaben in `coefficientComparisons()` bleiben davon unabhängig. [Kontrollversuche und Grenzen der Auswahl](research/parsimonious-selection/README.md) Beide Angaben beschreiben empirische Modelle. Eine exakte Gesetzesidentität erfordert einen separaten Nachweis.

```java
var paar = result.comparePredictionAndLaw(feasibleInputs, 0.02);
paar.prediction().ifPresent(fit -> System.out.println("Vorhersage: " + fit.model().expression()));
paar.law().ifPresent(fit -> System.out.println("Einfache Gesetzeshypothese: " + fit.model().expression()));
paar.measurement().ifPresent(probe -> {
    System.out.println(probe.inputs());
    System.out.println(probe.predictions());
});
```

Die optionale Messung unterscheidet genau diese beiden Modelle, sofern ihre Vorhersageintervalle am angebotenen Punkt bei der angegebenen absoluten Fehlerschranke disjunkt sind. Mit einem leeren Menü erhält der Aufrufer beide Formeln ohne Messvorschlag. Gleiche Modelle dürfen in beiden Rollen erscheinen. Nach einer Messung gibt `probe.compatibleWith(messwert)` die noch verträglichen Modelle zurück. [Gemeinsamer Vergleich mit PySR und getrennte symbolische Prüfung](research/source-qualified-comparison/README.md)

### Zerlegbare Abhängigkeiten erkennen

Der normale SDK-Aufruf prüft auch Summen und Produkte zweier Teilfunktionen, die
verschiedene Messspalten verwenden. Eine Teilfunktion kann selbst zwei Spalten
verbinden. So lässt sich etwa $x_0^2+\sin(x_1+x_2)$ aus drei Messgrößen bestimmen.
Bei zwei bis sechs Eingangsgrößen und mindestens 24 Anpassungszeilen prüft der Kern
zunächst höchstens 48 dieser Zeilen. Für die aussichtsreichsten Formen passt er die
Koeffizienten auf allen Anpassungszeilen an. In `result.ranked()` kennzeichnen
`separable_additive` und `separable_product` die zurückgegebenen Modelle.
Die Rangfolge berücksichtigt ihre Fehler auf zurückgehaltenen Messreihen bzw. Punkten.
[Suchverfahren, Transferaufgaben und Vergleich](research/separable-equation-discovery.md)

### Eine Formel mit neuen Gliedern aufbauen

Die Vorwärtssuche beginnt mit dem Mittelwert. Sie ergänzt in jedem Schritt den Term, der den
verbliebenen Anpassungsfehler am stärksten senken kann, und schätzt die Koeffizienten der
gesamten Formel erneut. In diesem Beispiel stehen acht Ergänzungen zur Verfügung. Das
Anpassungsziel beträgt `1e-12` für den durch die Zielstreuung normierten quadratischen Fehler (NMSE).

```java
var optionen = EquationSearchOptions.standard().withForwardSearch(8, 1e-12);
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, serienIds, optionen);
for (var stufe : ergebnis.forwardPath()) {
    var formel = stufe.equation();
    System.out.printf("%d Glieder, innen %.3g, Rand %.3g, %s%n",
        stufe.terms(), formel.interiorNmse(), formel.edgeNmse(), formel.model().expression());
}
var ersteAusreichende = ergebnis.forwardAtValidationNmse(0.01);
```

`EquationSearchOptions` liegt im Java-Paket `de.regelsuche.math.algorithms.scientific`.
`forwardAtValidationNmse` gibt die erste Stufe zurück, die die angegebene Grenze auf **beiden**
zurückgehaltenen Validierungsmengen erreicht. Bei unerreichtem Ziel ist das Optional leer.
`best()` bewertet weiterhin alle zugelassenen Formeln. Eine NMSE von 0,01 beschreibt einen
mittleren quadratischen Fehler im Verhältnis zur Streuung. Einzelne Punkte können größere
relative Fehler haben. [Kontrollbeispiele und Benchmark](research/forward-equation-discovery.md)

Mit `withForwardSearch(10, 1e-12, 3)` verfolgt die Suche je Stufe drei konkurrierende
Termmengen. Zulässig sind Breiten von eins bis vier. `forwardPath()` enthält den bisherigen
verschachtelten Pfad. `forwardAlternatives()` liefert zusätzliche Formeln mit ihrer
Gliederzahl. `forwardAtValidationNmse(...)` berücksichtigt beide Listen und bevorzugt
bei gleicher Gliederzahl den ursprünglichen Pfad. Die Methode `best()` bewertet auch
die übrigen Modellfamilien.

Mit `withOuterFunctions()` kann die Suche eine ganze gefundene Summe in eine
Exponentialfunktion, einen Logarithmus oder einen Kehrwert einsetzen. Sie passt die Summe
auf der invers transformierten Zielgröße an und prüft die Vorhersage in den ursprünglichen
Einheiten. Der Definitionsbereich muss auf sämtlichen Anpassungszeilen gültig sein.
Die innere Summe verwendet einen einzelnen Vorwärtspfad mit dem konfigurierten Termbudget
und Anpassungsziel. Ohne weitere Konfiguration gelten zehn Glieder und `1e-12`.
[Messwerte auf unabhängigen Punkten und LLM-SRBench](research/scientific-equation-coverage.md)

### Einzelne Messausreißer beim Fitten schwächer gewichten

Bei vereinzelten Messfehlern kann die Suche zusätzliche robuste Kandidaten erzeugen.
Bei bekannten Termen liefert ein direkter Fit auch das Gewicht jedes Messwerts in der ursprünglichen Reihenfolge.

```java
var options = EquationSearchOptions.standard().withRobustFitting();
var search = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);

var t = ScientificFormula.input(0);
var fit = RegelsucheDiscovery.fitRobustEquation(x, y, 0, List.of(t, t.multiply(t)));
fit.ifPresent(r -> System.out.println(r.source() + " sigma=" + r.sigma()
        + " first weight=" + r.weights()[0]));
```

Der direkte Fit ergänzt einen konstanten Term. Er braucht mindestens acht Beobachtungen
und mindestens doppelt so viele Zeilen wie Koeffizienten. Bis zu 32 Terme sind möglich.
Das dritte Argument gibt die Spalte der Zeitachse an. Mit `-1` verwendet der Fit allein
die mediane absolute Abweichung (MAD). Bei einer geeigneten Achse prüft er ab 64 Messungen
auch die FFT der Restfehler. `EXACT` bedeutet hier Restfehler in Rundungsgröße.
Das Verfahren gewichtet Abweichungen oberhalb von 1,345 geschätzten Standardabweichungen
schwächer und löst die gewichtete Ausgleichsrechnung bis zu 30-mal neu.

Die freie Suche ergänzt pro variabler Achse Polynome bis Grad drei, gemeinsame lineare
Modelle und paarweise Wechselwirkungen. Sie berücksichtigt bis zu acht variable Achsen.
Bei aktivierter Signalanalyse passt sie auch Amplituden bei schon erkannten Frequenzen neu an.
Für mehrspaltige Eingaben verwendet die Suche MAD. Beide Validierungsgruppen und die
ursprünglichen Kandidaten bleiben erhalten.

Ein echtes kurzes Ereignis kann ebenfalls ein kleines Gewicht erhalten. Die
[Vergleichsversuche](research/robust-spectral-fitting/README.md) zeigen auch diesen Fehlerfall.

### Kurze Signalereignisse von isolierten Messfehlern unterscheiden

Wenn ein kurzer Ausschlag Teil des Signals sein kann, ergänzt die folgende Option
die robuste Suche um Kandidaten mit bis zu zwei lokalen Termen. Die freie Suche
verwendet dafür eine einzelne Zeitspalte ohne Gruppierung und polynomiale Grundverläufe
bis Grad drei. Die ursprünglichen Kandidaten und beide Validierungsgruppen bleiben erhalten.

```java
var options = EquationSearchOptions.standard().withTransientFitting();
var search = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);

var t = ScientificFormula.input(0);
var terms = List.of(t, t.multiply(t));
var fit = RegelsucheDiscovery.fitTransientEquation(x, y, 0, terms);
fit.ifPresent(result -> {
    System.out.println(result.events());
    System.out.println(result.fit().model().expression());
});
```

Der direkte Fit akzeptiert auch mehrere Eingabespalten. Das dritte Argument
bezeichnet die Zeitspalte. Die übrigen Terme werden vorgegeben, ein konstanter Term
kommt automatisch dazu. Bei doppelten Zeitstempeln, weniger als 24 Beobachtungen
oder unzureichendem zeitlichem Zusammenhang bleibt es beim robusten Grundmodell,
sofern dieses bestimmt werden kann. Die Ereignisse sind nach Zeitpunkt sortiert.
Die Gewichte in `result.fit().weights()` folgen der ursprünglichen Reihenfolge der Messungen.

Ein glatter Sensorfehler kann genauso aussehen wie ein kurzes Signal. Wenn zwei
unabhängige Sensoren dieselben Ereignisse auf derselben Zeitachse sehen müssen,
kann man nur übereinstimmende Ereignisse übernehmen.

```java
var reference = RegelsucheDiscovery.fitTransientEquation(otherX, otherY, 0, terms);
var confirmed = reference.flatMap(other ->
        RegelsucheDiscovery.fitConfirmedTransientEquation(x, y, 0, terms, other));
```

Abtastrate, Verstärkung und Polarität dürfen abweichen. Zeitursprung und Zeiteinheit
müssen übereinstimmen. Fehlt der Ausschlag in der zweiten Messung oder kommt er
dort verspätet an, kann die Prüfung einen echten Impuls verwerfen. Ein gemeinsamer
Sensorfehler kann sie bestehen. [Messwerte und Grenzen](research/robust-transient-candidates/README.md)

### Zeitversatz zwischen zwei Messkanälen bestimmen

Wenn die Referenz Ereignisse regelmäßig früher oder später sieht, kalibriert man
den Zeitversatz auf einem **separaten Messabschnitt** mit gemeinsamem Signal.
Die vier eindimensionalen Arrays enthalten die Zeitstempel und Werte der beiden
Sensoren. Beide Zeitachsen brauchen dieselbe Einheit und einen gemeinsamen
Zeitbezug. Im Beispiel ist die Einheit Sekunden, der Suchbereich beträgt ±0,1 s.

```java
var lag = RegelsucheDiscovery.estimateSensorLag(
        calibrationTime, calibrationY, otherCalibrationTime, otherCalibrationY, 0.1);
var aligned = lag.flatMap(delay -> reference.flatMap(other ->
        RegelsucheDiscovery.fitConfirmedTransientEquation(x, y, 0, terms, other, delay)));
```

Ein positives `delay.lag()` bedeutet, dass die Referenz später eintrifft.
Nur beim Vergleich der Ereigniszeiten wird dieser Wert abgezogen.
`correlation()` gibt die vorzeichenbehaftete Korrelation am Rasterpunkt an,
`overlap()` die Zahl der dort verwendeten gültigen Rasterpaare. Eine umgekehrte
Polarität ist zulässig. Die Messdaten, die Amplitude des Hauptkanals und die
automatische Formelsuche bleiben unverändert.

Bei unklarem Versatz bleibt `lag` leer. Das ist keine Schätzung von null.
Ein periodisches Signal, zu wenig Überlappung oder ein Maximum an der Grenze
können dafür ausreichen. Das Verfahren setzt einen konstanten Versatz voraus.
Es trennt Laufzeit und Uhrenfehler nicht. Ein Fehler, der beide Sensoren trifft,
kann wie ein echtes Ereignis aussehen. [Messreihen, Grenzen und Reproduktion](research/sensor-lag/README.md)

### Wachstum und periodische Komponenten untersuchen

Mit `withSignalDiagnostics()` prüft der mathematische Kern auf den Anpassungsdaten
verschobene Potenz- und Exponentialgesetze sowie einen quadratischen Trend mit einer
oder zwei Frequenzen. Alle Kandidaten werden auf den inneren und äußeren
Validierungspunkten in den ursprünglichen Zieleinheiten bewertet.

```java
var optionen = EquationSearchOptions.standard().withSignalDiagnostics();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, optionen);
for (var kandidat : ergebnis.signalDiagnostics()) {
    var anteil = kandidat.model().signalComponent().orElseThrow();
    System.out.printf("%s, x%d in [%.4g, %.4g], NMSE innen %.3g, Rand %.3g%n",
            kandidat.model().family(), anteil.coordinate(), anteil.minimum(), anteil.maximum(),
            kandidat.interiorNmse(), kandidat.edgeNmse());
    if (anteil instanceof SignalComponent.Periodic p) {
        for (double omega : p.angularFrequencies()) {
            System.out.printf("Periode %.6g Eingabeeinheiten%n", 2 * Math.PI / omega);
        }
    }
}
```

`SignalComponent` und `EquationSearchOptions` liegen im Paket
`de.regelsuche.math.algorithms.scientific`. Die Varianten `Power.exponent()` und
`Exponential.rate()` bezeichnen den geschätzten Exponenten bzw. die Rate je Eingabeeinheit.
Minima und Maxima beziehen sich auf die Anpassungsdaten. Auch konkurrierende Deutungen
derselben Messreihe können gültige Validierungswerte erhalten. Alle Modellfamilien
konkurrieren weiter in `best()` und `relativeErrorSelection()`.
[Verfahren, Gegenbeispiele und Vergleichsmessungen](research/scientific-signal-diagnostics.md)

### Gedämpfte Schwingungen und veränderliche Frequenzen

`withDynamicSignalDiagnostics()` aktiviert die Wachstums- und Frequenzsuche und prüft zusätzlich eine abklingende Amplitude, eine linear veränderliche Frequenz und bei hinreichendem Gewinn deren Kombination. Die Zeit darf unregelmäßig abgetastet sein. Das Ergebnis verwendet die Einheit der übergebenen Koordinate.

```java
var optionen = EquationSearchOptions.standard().withDynamicSignalDiagnostics();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, optionen);
for (var kandidat : ergebnis.signalDiagnostics()) {
    var anteil = kandidat.model().signalComponent().orElseThrow();
    if (anteil instanceof SignalComponent.DampedChirp welle) {
        double halbwertszeit = Math.log(2) / welle.decayRate();
        double periodeInDerMitte = 2 * Math.PI / welle.angularFrequencyAtMidpoint();
        double frequenzAenderung = welle.angularAcceleration() / (2 * Math.PI);
        System.out.printf("Halbwertszeit %.6g, Periode in der Mitte %.6g, "
                + "Frequenzänderung %.6g Zyklen pro Eingabeeinheit²%n",
                halbwertszeit, periodeInDerMitte, frequenzAenderung);
    }
}
```

`SignalComponent.Damped` liefert Kreisfrequenz und Abklingrate. `SignalComponent.Chirp` liefert die Kreisfrequenz in der Mitte des Anpassungsintervalls und die vorzeichenbehaftete Winkelbeschleunigung. Beide Größen sowie die Dämpfung stehen bei `SignalComponent.DampedChirp` zur Verfügung. `signalDiagnostics()` enthält konkurrierende Kandidaten. `best()` liefert die regulär ausgewählte Formel, `relativeErrorSelection()` die nach relativen Fehlern ausgewählte. [Messversuche und Verfahrensgrenzen](research/scientific-dynamic-harmonics.md)

### Mehrere Schwingungen gemeinsam bestimmen

`withJointFrequencies()` ergänzt die Kandidatensuche um Gruppen unabhängiger stationärer Schwingungen. `broadSearch()` aktiviert diese Suche. Jede Welle hat eine Amplitude, eine Kreisfrequenz in Radiant je Einheit der Eingangskoordinate und eine Kosinusphase in Radiant an ihrem eigenen angegebenen Bezugspunkt.

```java
var optionen = EquationSearchOptions.broadSearch();
var suche = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, optionen);
var modell = suche.best().orElseThrow().model();
if (modell.signalComponent().orElse(null) instanceof SignalComponent.Periodic wellen) {
    for (var ton : modell.tones()) {
        double frequenz = ton.angularFrequency() / (2 * Math.PI);
        double einzelbeitrag = ton.valueAt(neueMessung[wellen.coordinate()]);
        System.out.println(frequenz + " " + ton.amplitude() + " " + ton.phase()
                + " " + ton.reference() + " " + einzelbeitrag);
    }
}
double vorhersageMitHintergrund = modell.predict(neueMessung);
```

Die Initialisierung verwendet auf erkannten regelmäßigen Rastern eine FFT und behält die ursprünglichen Zeitkoordinaten bei. Fehlende Messungen haben Gewicht null. Für unregelmäßige Messungen verwendet sie die tatsächlichen Zeitpunkte. Frequenzen und Sinus-/Kosinuskoeffizienten werden anschließend gemeinsam auf den Anpassungszeilen geschätzt. Die Modellkandidaten treten in der üblichen Validierung gegen frühere Modelle an. Falls mehrere Aufnahmen vorliegen, hält der SDK-Aufruf mit `seriesIds` ganze Messreihen in den internen Validierungsgruppen zusammen.

### Gemeinsame Suche nach zwei inneren Termen

Mit `EquationSearchOptions.broadSearch().withJointCoordinatePairs()` prüft das SDK zusätzlich bis zu 48 feste Startkoordinaten zusammen mit ihren möglichen Partnern. Das hilft, wenn zwei Größen die Antwort erst gemeinsam erklären. Die bisherige Auswahl nach der stärksten Einzelkorrelation läuft parallel als eigenes Kandidatenportfolio. Die Option prüft auf den Anpassungszeilen außerdem innere Ausdrücke mit einer mehrfach verwendeten Teilformel sowie kleine rationale Koeffizienten. Die übrigen Koeffizienten werden bei einer solchen Bindung neu geschätzt. Beide internen Validierungsmengen müssen sie in den ursprünglichen Zieleinheiten stützen. Die [ERBench-Auswertung](research/erbench/README.md) zeigt einen exakten Rückgewinn und die Grenzen des Entwicklungslaufs.

Mit `withExactObservedPolynomials()` sucht das SDK für bis zu 16 Eingabespalten separat ein Polynom bis Grad sechs. Der Aufrufer kann diese Option auch unabhängig von der gemeinsamen Koordinatensuche verwenden. Der Kern interpoliert exakt beobachtete Werte mit rationalen Koeffizienten. Er prüft dafür zusätzliche verschiedene Trainingsstützstellen und beide zurückgehaltenen internen Teilmengen. Nach der Prüfung konkurriert der Kandidat unter denselben Auswahlregeln mit allen früheren Modellen. `prepareEquation` liefert einen ausführbaren Plan. Der [Vergleich mit klassischer Interpolation](research/erbench/exact-polynomial.md) zeigt die Wirkung auf zwei bereits untersuchten und einem weiteren vorab festgelegten Datensatz.

Mit `withExactMultivariatePolynomials()` prüft das SDK affine Gleichungen mit bis zu sechs aktiven Eingabespalten sowie Produkte und quadratische Terme in jeweils zwei Koordinaten. Das Verfahren verarbeitet ganze und dyadische Messwerte mit Betrag bis $2^{53}$ und Nenner bis $2^{16}$. Nullkoeffizienten fallen weg. Nur eindeutig bestimmte Modelle mit mindestens zwei verwendeten Koordinaten und exakter Bestätigung auf beiden internen Validierungsgruppen gelangen in die reguläre Modellwahl. Die Grenze des SDK von 1.024 intern ausgewählten Beobachtungen gilt auch hier. Die Formel kann wie bisher mit `prepareEquation` ausgewertet werden. [Kontrollen, Kosten und Anwendbarkeit](research/erbench/multivariate-exact.md) Nach der Suche liefert `result.observedPolynomialLaw()` das am höchsten regulär bewertete Polynom, dessen rationale Rekonstruktion die intern verwendeten Beobachtungen dieses Laufs erfüllt. `result.observedPolynomials()` macht konkurrierende Erklärungen sichtbar. Der [gepaarte Versuch](research/erbench/observed-law.md) prüft diese separate Auswahl und die reguläre Vorhersage auf denselben Daten.

### Vorhersagen an Prüfpunkten vergleichen

Mit `withRecombinedResponses()` kombiniert die Suche zwei nichtlineare
Antworten als Summe oder Produkt und passt ihre Parameter gemeinsam an.
`withExtrapolationSelection()` ergänzt die reguläre Rangliste um eine
separate Auswahl nach einem Stabilitätstest außerhalb des beobachteten Bereichs.
Beide Optionen lassen sich unabhängig voneinander verwenden.

```java
var options = EquationSearchOptions.broadSearch()
    .withRecombinedResponses()
    .withExtrapolationSelection();
var result = RegelsucheDiscovery.discoverEquationsWithOptions(
    trainingInputs, trainingTargets, options);
var prediction = result.extrapolationPrediction();
var checked = result.selectForDomain(probes, minimumResponse, maximumResponse);
```

`probes` ist ein `double[][]` mit je einer zulässigen Eingabe pro Zeile.
`selectForDomain` prüft zuerst die einfache Hypothese und danach Alternativen
aus der Rangliste, insgesamt höchstens 32 verschiedene Ausdrücke. Der erste
Kandidat mit endlichen Vorhersagen im geschlossenen Zielintervall an allen
Prüfpunkten wird zurückgegeben. Besteht keiner, bleibt das `Optional` leer.
Die Prüfung gilt nur an diesen Punkten. Sie lässt sich auch ohne die beiden
Suchoptionen aufrufen.

Die Versuche zur [Rekombination](research/recombined-response/README.md)
und zur [Stabilitätsauswahl](research/erbench/stable-selection/README.md)
zeigen, wann zusätzliche Kandidaten und eine andere Auswahl das Ergebnis ändern.

### Frühere Messgesetze aus einem Archiv auswählen

`EquationSearchOptions.withTransferArchive` aktiviert die budgetierte Auswahl aus früheren Gewinnern.
Die Zielsuche kann Spalten umordnen, weitere Messspalten überspringen und bekannte
Maßeinheiten mit verschiedenen Skalen und Nullpunkten umrechnen.
[Aufruf, Grenzen und Vergleich](research/measurement-law-archive/README.md)

Für strukturierte skalare Gewinner bieten `encodeLawArchive` und `decodeLawArchive` einen [versionierten Austausch zwischen JVM-Prozessen](research/measurement-law-archive/persistence.md).

### Zusammengesetzte Koordinaten hinter Potenzen und Quotienten

`EquationSearchOptions.broadSearch().withComposedCoordinateLaws()` prüft, ob sich eine gemessene Antwort nach Division durch eine einfache Funktion der Eingänge als Potenz, Kehrwert oder Exponentialfunktion weniger zusammengesetzter Größen beschreiben lässt. Beispielsweise können ein Quotient zweier Messspalten und der Kosinus einer Summe als innere Terme konkurrieren. Das Verfahren schätzt seine Koeffizienten auf den Anpassungszeilen. Die reguläre und die relative Auswahl beurteilen die vollständige Formel auf beiden Validierungsmengen in der ursprünglichen Zielgröße. Auch ein ausgewähltes Wurzelgesetz kann außerhalb seines reellen Definitionsbereichs `NaN` liefern.

```java
var optionen = EquationSearchOptions.broadSearch().withComposedCoordinateLaws();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(eingaenge, zielwerte, optionen);
var modell = ergebnis.relativeErrorSelection().orElseThrow().model();
var auswertung = RegelsucheDiscovery.prepareEquation(modell).newEvaluator();
double vorhersage = auswertung.applyAsDouble(neueMessung);
```

[Suchraum, Grenzen und externer Vergleich](research/composed-coordinate-laws.md)

### Gemeinsame Teilausdrücke schon bei der Suche verwenden

Mit `withSharedSubexpressions()` kann die Suche denselben Zwischenausdruck an mehreren Stellen der Formel einsetzen. Beispielsweise kommt in $y=a z\cos(z)+b\sqrt{u}+d$ der Ausdruck $z=\log(u)+v$ als Faktor und als Argument des Kosinus vor. Dem SDK genügen die Messspalten und die Zielwerte.

```java
var optionen = EquationSearchOptions.standard().withSharedSubexpressions();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(eingaenge, zielwerte, optionen);
var auswahl = ergebnis.parsimonious().or(ergebnis::best);
var plan = auswahl.map(treffer -> RegelsucheDiscovery.prepareEquation(treffer.model()));
```

Die Option ist standardmäßig ausgeschaltet. Sie ergänzt die Kandidatenliste und behält die normale Auswahl bei. Die Suche benötigt mindestens 36 Zeilen im Anpassungsteil der Daten und unterstützt bis zu acht Eingabespalten. Sie zielt auf nahezu exakte Beziehungen. Die ausgegebene Formel arbeitet mit den ursprünglichen Spalten. Beim Auswerten kann ein vorbereiteter Plan mehrfach benötigte Ergebnisse wiederverwenden.

[Messwerte, Laufzeiten und Grenzen der Suche](research/shared-subexpressions/README.md)

### Zwei Zwischenformen mit einem zusätzlichen Suchbudget anpassen

`withAdaptiveSearch` ergänzt die gewählten bisherigen Verfahren um eine Suche nach
zwei gemeinsam nützlichen Zwischenformen. Beide Formen gehen zusammen in einen
quadratischen Zähler und optional in einen affinen Nenner ein. Eine geringe
Einzelkorrelation schließt ihre Wechselwirkung deshalb nicht schon vor der
gemeinsamen Prüfung aus. Die Suche passt außerdem Skalierungen und Verschiebungen
innerhalb der beiden Funktionsargumente gemeinsam mit den äußeren Gewichten an.
Der mathematische Kern führt diese Arbeit aus; der SDK-Aufruf bleibt derselbe.

```java
var budget = new EquationSearchBudget(5_000, 256, 256, 3);
var optionen = EquationSearchOptions.broadSearch()
    .withSharedSubexpressions()
    .withAdaptiveSearch(budget)
    .withStableFormulaCandidates();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(
    eingaenge, zielwerte, optionen);
var auswahl = ergebnis.parsimonious().or(ergebnis::best);
var diagnose = ergebnis.diagnostics();
```

Die Option bleibt experimentell und standardmäßig ausgeschaltet. Im
[eingefrorenen öffentlichen Vergleich](research/adaptive-erbench/README.md)
steigt die Zahl erfolgreicher Auswahlen gegenüber `shared` nicht. Auf den 34
zuvor unbenutzten Ziehungen bleiben es zwölf Treffer; das gezeigte Budget benötigt
53,6 % mehr Anpassungs-/Exportzeit und führt zu einem zusätzlichen nichtendlichen
Vorhersagefall außerhalb der Anpassungsdaten. Der Versuch begründet deshalb
keinen Wechsel des üblichen Profils. Die Diagnose und die getrennten Optionen
ermöglichen weitere, unabhängig geprüfte Versuche.

Das Budget begrenzt Millisekunden, Modellanpassungen einschließlich der
Vorpriorisierung, vorgeschlagene Zwischenformen und Stufen. Die Präfixe umfassen zunächst bis zu 32, dann 96 und
zuletzt höchstens die angegebene Anzahl Zwischenformen. Alle Stufen teilen sich
das Anpassungsbudget. Eine gemeinsame quadratische Voranpassung priorisiert
Eingaben anhand derselben höchstens 96 Anpassungszeilen in jeder Stufe. Sie kostet
bei `d` Eingaben höchstens `d + 1` der gezählten Fits. Ein breiter erster Durchlauf
und eine aus den Eingabedaten abgeleitete kanonische Reihenfolge verhindern eine
Bevorzugung der zuerst gelieferten Spalten. Unterbestimmte Piloten verwenden die
breite Reihenfolge. Die inneren QR-Schritte beim Screening und Optimieren sind
keine zusätzlichen gezählten Modellstarts; Zeit- und Grammatikgrenzen gelten auch
für diese Arbeit. Spätere Stufen untersuchen neue Paare; bereits ausgeschiedene
Paare erhalten keine automatischen Wiederholungsversuche. Ohne ausdrücklich
genanntes Budget verwendet `withMultiCoordinateLaws()` 2.000 Millisekunden,
128 Anpassungsversuche, 192 Zwischenformen und drei Stufen und überspringt die
adaptive Entscheidung zum vorzeitigen Abschluss.

Die Zeit zählt ab dem Beginn der Gleichungssuche. Die bisherigen Verfahren werden
zu Ende geführt und ihre Kandidaten bleiben erhalten, auch wenn sie das Budget
bereits aufbrauchen. Die zusätzliche Suche prüft Zeit und Unterbrechung kooperativ;
der Aufruf ist keine harte Prozessfrist. Bei Unterbrechung bleibt der Interruptstatus
gesetzt. Die begrenzte Grammatik benötigt mindestens 36 Anpassungszeilen und
unterstützt bis zu acht Eingabespalten. Sie zielt auf nahezu exakte Beziehungen.

Die adaptive Entscheidung benutzt ausschließlich Anpassungsdaten: Fehlt eine
punktweise passende Erklärung oder widersprechen sich passende Kandidaten an
zusätzlichen Punkten innerhalb des beobachteten Eingabebereichs, darf die nächste
Stufe suchen. Die beiden internen Validierungsgruppen steuern diese Erweiterung
nicht. Neue Modelle konkurrieren anschließend nach den bisherigen Auswahlregeln.

### Fehlende Kandidaten und Rechenaufwand nachvollziehen

`withSearchDiagnostics()` schaltet die Diagnose auch ohne zusätzliche Suche ein.
Sie verändert die Kandidaten, Rangfolge und Auswahl der bisherigen Verfahren nicht.
`withAdaptiveSearch` aktiviert sie automatisch. `diagnostics().stages()` enthält
für die instrumentierten Koordinatengeneratoren und die Validierung unter anderem
Vorschläge, Modellanpassungen einschließlich der Vorpriorisierung, zugelassene Kandidaten, verworfene Kandidaten und
Laufzeiten. Die Ursachen unterscheiden nichtendliche Prüfwerte, frühe Filter,
gescheiterte Parameteranpassungen, Fehler der vollständig ausgewerteten Formel auf
Anpassungszeilen und spätere Validierungsfehler.

Die Zähler messen verschiedene Arbeitsschritte: Ein Koordinatenvorschlag kann
mehrere Paare erzeugen; ein Anpassungsversuch kann mehrere numerische Teilschritte
und verworfene Varianten umfassen. Sie bilden daher keine gemeinsame Prozentverteilung.
Nicht jeder ältere Generator besitzt eine interne Aufschlüsselung; seine
fertigen Kandidaten erscheinen weiterhin in der Validierungsstufe.

`TIME_LIMIT`, `REFIT_LIMIT` und `CANCELLED` machen einen begrenzten Abbruch sichtbar.
`COMPLETED` bezeichnet das Ende der vorgesehenen Arbeit, keine vollständige
Durchsuchung aller Formeln. `SUFFICIENT_FIT` bedeutet nur, dass die Heuristik keinen
weiteren Suchbedarf erkannt hat. Weder dieses Ergebnis noch ein kleiner
Validierungsfehler beweist ein vollständiges mathematisches Gesetz. Dafür sind
zusätzliche unabhängige Messungen oder eine symbolische Begründung erforderlich.
Der [integrierte Vergleich](research/adaptive-erbench/README.md) trennt deshalb
Kandidatenabdeckung, ausgewählte numerische Vorhersage, symbolische Recovery und
strenge Identität und weist Zeitüberschreitungen gesondert aus.

### Stabile Formeln als zusätzliche Kandidaten verwenden

`withStableFormulaCandidates()` ergänzt eng begrenzte, mathematisch äquivalente
Darstellungen. Beispielsweise kann `log(exp(v) * sin(u)) / v` in seinem reellen
Definitionsbereich als `(v + log(sin(u))) / v` ausgewertet werden. Das vermeidet
einen unnötigen Exponentialüberlauf. Negative Faktoren und die Polstelle bei
`v = 0` bleiben unzulässig; aus `sqrt(v*v)` wird `abs(v)`.

Der ursprüngliche Kandidat bleibt erhalten. Die Alternative muss alle
Anpassungszeilen bestehen und durchläuft danach die normale Validierung. Die
Zulassung prüft auch den umgebenden Ausdruck und die Grenzen des portablen
Formelbaums. Nicht abgesicherte Kontexte werden übersprungen. Vorbereitete
Auswertungspläne behalten ihren bisherigen Vertrag für `double`-Rechenoperationen.
[Abgedeckte Umformungen und Grenzfälle](research/stable-formula-candidates/README.md)

Die Option lässt sich auch mit dem kumulativen `translated`-Aufruf verbinden:

```java
var translated = EquationSearchOptions.broadSearch()
    .withJointCoordinatePairs().withSearchDiagnostics()
    .withRecombinedResponses().withExpandedCoordinateLaws()
    .withProjectedCoordinateLaws().withShortDecimalCoefficients()
    .withNestedCoordinateLaws().withInnerCoordinateCoefficients()
    .withSharedSubexpressions().withTranslatedResponses();
var optionen = translated.withStableFormulaCandidates();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(
    eingaenge, zielwerte, optionen);
var auswahl = ergebnis.parsimonious().or(ergebnis::best);
```

Im [isolierten Vergleich](research/translated-stability/README.md) auf 96 bewusst
angereicherten, bereits bekannten Entwicklungsfällen steigen strenge numerische Treffer
damit von 27 auf 30; nichtendliche Fälle sinken von 24 auf 21. Alle drei Gewinne stammen
aus einer bekannten Familie. Auf zwölf anschließend nach festem Protokoll konstruierten
Ziehungen steigen die Treffer von sechs auf neun, mit drei Gewinnen bei Wurzelquotienten
und unveränderten affinen sowie Rauschkontrollen. Die getrennte Unterlaufkorrektur des
äußeren Exponentialmodells ist in derselben Studie als eigener Faktor gemessen. Diese
Ergebnisse begründen die optionale Zusammensetzung, keine allgemeine Rangverbesserung
oder Änderung des Standardprofils.

### Eine entdeckte Formel mit neuen Messungen verfeinern

Ein früheres Discovery-Ergebnis lässt sich auch als Ganzes weitergeben. Die Kombination `options.withPrior(frueheresErgebnis).withResidualRefinement()` erprobt seinen früheren Gewinner als Ausgangspunkt für eine Korrektur. Auf den neuen Trainingsdaten konkurriert diese mit den frisch gefundenen Formeln. Der [Transfervergleich](research/learned-residual-transfer/README.md) erfasst den Aufwand für den Erwerb und die spätere Anpassung getrennt.

Die breite Suche kann Summen, Differenzen, Produkte und Quotienten von Messspalten als Argumente elementarer Funktionen erproben. Für das Modell mit dem kleinsten relativen Validierungsfehler prüft sie auch Varianten mit einfachen Konstanten. Bei Modellen unterschiedlicher Komplexität untersucht sie, ob ein zusätzlicher Term das vorzeichenbehaftete Residuum erklärt. Jede vollständige Formel wird wieder in der ursprünglichen Zielgröße bewertet. Die einzelnen Quellen sind über `withNestedArguments()`, `withSimpleConstants()` und `withResidualRefinement()` zuschaltbar.

Eine bereits gefundene Formel lässt sich dem SDK direkt übergeben. Der folgende Aufruf übernimmt die eingefrorene Ausgangsformel und passt Korrekturen auf frischen Kalibrierdaten an. Die Eingabespalten müssen dieselbe Reihenfolge, Bedeutung und Einheit haben wie bei der ursprünglichen Suche.

```java
var basis = ersterLauf.relativeErrorSelection().orElseThrow().model();
var vergleich = RegelsucheDiscovery.refineEquation(basis, kalibrierEingaenge, kalibrierZiele);
var gewaehlt = vergleich.relativeErrorSelection().orElseThrow().model();
var auswerten = RegelsucheDiscovery.prepareEquation(gewaehlt).newEvaluator();
double vorhersage = auswerten.applyAsDouble(naechsteMessung);
```

Bei zusammengehörigen Messreihen akzeptiert `refineEquation` die Serien-IDs als viertes Argument. Das SDK trennt Anpassung und Validierung auf den neuen Kalibrierdaten. Ein weiterer, späterer Datenblock eignet sich für die unabhängige Erfolgskontrolle. Bei einem eingehenden Strom kann derselbe vorbereitete Auswerter bis zur nächsten Modellentscheidung Messwert, Vorhersage und Differenz liefern.

### Schwingungen mit veränderlicher Amplitude und Grundverlauf

Mit `EquationSearchOptions.standard().withModulatedHarmonics()` sucht das SDK nach einer Schwingung, deren Stärke und Grundverlauf sich mit gemessenen Größen ändern. Es kann beispielsweise gleichzeitig bestimmen, wie sich ein Messsignal mit der Last verschiebt und wie stark dessen Schwingung bei dieser Last ausfällt. Die Spalten dürfen auch in jeder Zeile eine neue Versuchseinstellung enthalten.

Die Suche prüft einen linearen Grundverlauf und eine gemeinsame Frequenz. Die Koeffizienten vor Sinus und Kosinus dürfen unabhängig voneinander linear von mehreren Eingängen abhängen. Als weitere Möglichkeit prüft der Kern eine exponentielle Hüllkurve in einer Messgröße. Das Phasenargument kann aus einer Spalte oder einer arithmetischen Kombination mehrerer Spalten bestehen. Zur Auswertung des gefundenen Modells dient derselbe Aufruf `prepareEquation(modell).newEvaluator()` wie bei anderen strukturierten Formeln. [Vergleich, Einsatzgrenzen und Messwerte](research/joint-wave-response.md)

### Ein Frequenzgesetz über mehrere Versuchsbedingungen suchen

Jede Trainingszeile enthält die Zeit und die gemessenen oder eingestellten Größen derselben Beobachtung. Eine Serien-ID bezeichnet einen zusammenhängenden Versuch. Innerhalb eines Versuchs variiert die Zeitspalte, die anderen Spalten enthalten konstante Einstellungen. Die Spaltenreihenfolge ist frei. Bei der internen Prüfung bleiben Wiederholungen derselben Einstellung zusammen.

```java
var options = EquationSearchOptions.standard().withConditionFrequencyLaws();
var found = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, seriesIds, options);
var model = found.best().orElseThrow().model();
var prepared = RegelsucheDiscovery.prepareEquation(model);

// Ein Auswerter pro fortlaufendem Eingang. Der Registerpuffer wird wiederverwendet.
var predict = prepared.newEvaluator();
double prediction = predict.applyAsDouble(nextInputs);
double residual = observedValue - prediction;
```

`model.predict(row)` kann bereits direkt nach der Suche rechnen. `prepareEquation(model)` übergibt die verfügbare Ausdrucksstruktur an die gemeinsame Plansuche. Sie kann wiederholte Teilausdrücke einmal berechnen, feste Teilausdrücke auswerten und für Java-`double` gültige Identitäten anwenden. Die Auswahl vergleicht die Anzahl skalarer Operationen. `representation()`, `sourceOperations()` und `selectedOperations()` machen die Entscheidung sichtbar. Bei einer reinen Java-Auswertungsfunktion bleiben die Kostenangaben leer und das SDK ruft die vorhandene Funktion auf. Der Formeltext dient zur Anzeige. Das Anwendungsprogramm kann beliebig viele neue Modelle nacheinander verwenden, ohne dafür Java-Quelltext zu erzeugen.

`ScientificExpressionExport.inspect(model)` prüft den tatsächlich ausgeführten nativen Baum und meldet, ob seine Operationen in gleicher Reihenfolge als gewöhnliche `ScientificFormula` darstellbar sind. Guards, Logprodukte, fehlende Primitive und unbekannte Callbacks bleiben ausdrückliche Grenzen. Die optionale Fit-CLI-Ausgabe `--export-native true` sowie `RegelsucheRegressor(export_native=True).predict_native(X)` transportieren und verwenden den ausgewählten Prädiktor ohne Nachfit. Der Python-Aufruf `audit_native_export(X)` vergleicht native Vorhersagen mit Anzeige- und Exportformel ohne Zielwerte. Die [Transport- und Exportprüfung](research/native-export-20261212/README.md) beschreibt das Binärprotokoll, die stabile `log1p(abs(x))`-Korrektur, zusätzliche JVM-Kosten und die Grenzen gegenüber externen Formelprüfern.

Wenn die einzelnen Aufnahmen mit unterschiedlichen Phasen oder Amplituden beginnen, kann die Frequenz dennoch systematisch von der Einstellung abhängen. Hierfür gibt es einen eigenen Aufruf, dessen Ergebnis die nichtnegative **Kreisfrequenz in Radiant pro Einheit der Zeitspalte** vorhersagt.

```java
var law = RegelsucheDiscovery.discoverFrequencyLaw(x, y, seriesIds);
law.ifPresent(result -> {
    double omega = result.model().predict(nextInputs);
    System.out.println(omega + " rad pro Zeiteinheit");
    System.out.println("RMSE an Randbedingungen: " + result.edgeRmse());
});
```

Dieser Aufruf vergleicht die Frequenzprognose auf zwei zurückgehaltenen Gruppen von Einstellungen mit der konstanten mittleren Trainingsfrequenz. Er kann ein leeres Ergebnis liefern. [Versuchsaufbau und Resultate](research/condition-frequency-runtime.md) · [Messdatenmonitor starten](getting-started.md#messdatenmonitor)

Bei einer neuen Aufnahme können die ersten Winkelmessungen ihre Startphase, Amplitude und auf Wunsch einen konstanten Nullpunkt bestimmen. Die zuvor vorhergesagte Frequenz bleibt fest. Das zurückgegebene Modell gilt für diese einzelne Aufnahme. Alle Zeiten verwenden dieselbe Einheit und denselben Zeitursprung wie das Präfix.

```java
var wave = law.flatMap(result -> RegelsucheDiscovery.conditionWaveform(
        result.model().predict(nextInputs), prefixTimes, prefixAngles, true));
wave.ifPresent(fit -> {
    double nextAngle = fit.predict(nextTime);
    double initialPhase = fit.tone().phase(); // Radiant am ersten Zeitstempel
    double amplitude = fit.tone().amplitude();
});
```

Wenn die neue Aufnahme ihre eigene Frequenz liefern soll, sucht `RegelsucheDiscovery.fitWaveform(prefixTimes, prefixAngles, true, minimumOmega, maximumOmega, gridIntervals)` in einem vorgegebenen Frequenzband. Der Vergleich über fünf Pendellängen verwendet 0,5 bis 20 rad/s und 195 Rasterintervalle. Die Frequenzanpassung wertet jedes Rasterglied auf dem Präfix aus und verfeinert das beste lokale Minimum. Bei sehr kurzen Präfixen können mehrere Frequenzen ähnlich gut passen.

Mit `fitOffset=false` bleibt der Nullpunkt bei null. Zu wenige Messungen, unauflösbare Phasen oder eine unbestimmte Frequenz ergeben eine leere Auswahl. [Vergleich mit Einzelanpassung und klassischer Pendelform](research/pendulum-prefix/README.md)

### Eine unterscheidende Messung planen

Sind mehrere Modelle auf beiden internen Validierungsmengen ausreichend genau, kann das SDK zwischen erreichbaren Versuchsbedingungen wählen. Die aufrufende Anwendung gibt zulässige Koordinaten und eine absolute Fehlerschranke in der Zieleinheit vor. Der Vorschlag minimiert die größte Anzahl an Modellen, die nach einem möglichen Messwert noch zusammenpassen. Eine leere Auswahl zeigt an, dass die angebotenen Einstellungen bei der angegebenen Auflösung keine Trennung erlauben.

```java
var vorschlag = suche.designMeasurement(erreichbarePunkte, absoluteFehlerschranke, 0.01, 8);
vorschlag.ifPresent(plan -> {
    System.out.println(plan.inputs());
    System.out.println(plan.worstCaseRemaining());
});
// Nach der Messung am vorgeschlagenen Punkt
var verbleibend = vorschlag.map(plan -> plan.compatibleWith(gemessenerWert));
```

`validateOnBlocks(xNeu, yNeu, blockIds)` wertet die schon angepassten Formeln auf zusätzlich erhobenen Beobachtungen aus. Ein Block kann eine Versuchsbedingung, eine vollständige Messreihe oder ein späteres Zeitintervall sein. `BlockValidation.selectIncludingDiscovery(...)` berücksichtigt bei der Auswahl auch die vorherige interne Validierung. Für eine unabhängige Leistungsangabe sind anschließend weitere zurückgehaltene Beobachtungen erforderlich. [Mehrfrequenzversuche, Modellwahl und Vergleich mit PySR](research/joint-spectral-discovery.md)

### Erzwungene Schwingungen frei simulieren

`RegelsucheDiscovery.discoverFeedbackLaw` passt aus Eingang und Ausgang ein zeitdiskretes Modell an und prüft mögliche Formen auf einem zurückgehaltenen Trainingsabschnitt. Nach der Initialisierung benötigt `Model.simulate` nur den weiteren Eingang.

Die optionale Variante `discoverRefinedFeedbackLaw` ergänzt die lokale Nachoptimierung des freien Simulationsfehlers. Der Validierungsabschnitt entscheidet, ob die Nachoptimierung übernommen wird; erst danach passt der Kern das gewählte Modell auf allen übergebenen Trainingsdaten an. Diesen Aufruf verwendet die Silverbox-Methode aus dem [finalen Bericht v2.0](research/silverbox/technical-report-v2.md).

```java
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackRefinement;

var selection = RegelsucheDiscovery.discoverRefinedFeedbackLaw(
        trainingInputs, trainingOutputs, fittingPrefixLength, measuredWarmup,
        allowedShapes, 0.05, PolynomialFeedbackRefinement.Options.defaults())
        .orElseThrow();
var model = selection.refitted();
double[] simulated = model.simulate(nextInputs, measuredPrefix);
```

`trainingInputs` und `trainingOutputs` enthalten ausschließlich die Trainingspartition. `fittingPrefixLength` trennt Anpassung und chronologische Validierung, `measuredWarmup` gibt die Zahl der gemessenen Startwerte an und `allowedShapes` die erlaubten Modellstrukturen. `nextInputs` enthält den vollständigen Eingang der neuen Simulation, `measuredPrefix` nur ihre gemessenen Startausgänge. `refinementSelected()` beschreibt die Validierungsentscheidung; `refittingRefinement()` enthält den Status der anschließenden Vollfit-Nachoptimierung einschließlich eines möglichen QR-Fallbacks. `refitted()` liefert das tatsächlich verwendbare Endmodell. Die Standardgrenzen gelten getrennt für Präfix- und Vollfit-Nachoptimierung. [API-Vertrag und Grenzen](discovery/feedback-refinement.md)

Für periodische Versuche liefert `discoverOscillatorLaw` die Koeffizienten einer kontinuierlichen Bewegungsgleichung aus Grundton und optional dritter Harmonischer. `predictOscillator` simuliert eine Anregung aus dem vorigen Endzustand. `planOscillatorMeasurement` wählt bei angegebenem Fehlerbudget eine trennende Anregung aus einem erreichbaren Menü. [Silverbox-Messreihe, Resonanzdurchläufe und reproduzierbarer SDK-Aufruf](research/silverbox/README.md)

### Gekoppelte Messgrößen und implizite Potenzbeziehungen

Der wissenschaftliche Suchkern kann die Beschleunigung als Funktion von Ort und Geschwindigkeit oder eine andere Antwort aus mehreren Messgrößen schätzen. Die Spaltenreihenfolge legt die Bedeutung von `x0`, `x1` usw. fest. Jede Zeile von `x` enthält eine Beobachtung, `y` die zugehörigen Zielwerte.

```java
var optionen = EquationSearchOptions.broadSearch();
var ergebnis = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, optionen);
var formel = ergebnis.relativeErrorSelection().orElseThrow().model();
double prognose = formel.predict(neueMessung);
```

- `withCoupledTerms()` erprobt bei zwei bis vier Eingängen Produkte einer Messgröße mit einer nichtlinearen Funktion einer weiteren Messgröße. Die Faktoren umfassen beispielsweise Sinus, Kosinus, Bruchpotenzen des Betrags und exponentielle Dämpfung. Die Suche vergleicht kurze Summen, wenn mehrere Terme dasselbe Verhalten erklären könnten.
- `withImplicitPowerRelations()` erprobt für einheitliches Zielvorzeichen eine Beziehung zwischen dem Quadrat der Zielgröße und Potenzprodukten der Eingänge. Ein zweiter Suchlauf passt bis zu acht Eingänge durch eine Summe zweier Potenzprodukte oder deren Kehrwert an. Beide Modellformen werden in der ursprünglichen Einheit validiert. Division durch null und negative Radikanden können eine Vorhersage außerhalb des reellen Definitionsbereichs ergeben.
- `withFactoredResponses()` prüft, ob eine Messgröße eine gemeinsame Amplitude bildet. Die Suche untersucht die Abhängigkeit des Quotienten von einer zweiten Messgröße und schätzt Exponenten, Frequenzen oder einen exponentiellen Trend mit überlagerter Schwingung. So kann sie eine unbekannte Frequenz auch dann lernen, wenn die beobachtete Amplitude von Zeile zu Zeile variiert.
- `withSimpleExponentHypotheses()` vergleicht geschätzte Potenzexponenten mit benachbarten einfachen Brüchen. Auch bei gerundeten Messwerten lassen sich so reelle ungerade Wurzeln über positive und negative Eingaben hinweg auswerten.

Das Profil `broadSearch()` kombiniert diese vier Optionen mit drei konkurrierenden Vorwärtspfaden, äußeren Funktionen und dynamischer Signalanalyse. Für ein kleineres Rechenbudget lassen sich die Optionen einzeln mit `standard()` kombinieren.

Für mehrere Messreihen steht derselbe Aufruf mit `seriesIds` vor den Optionen zur Verfügung. Damit bleiben alle Beobachtungen einer Serie bei der internen Validierung zusammen. `relativeErrorSelection()` und `best()` verwenden unterschiedliche Fehlermaße und wählen jeweils ein Modell aus derselben Kandidatenliste. [Messungen zu Treffern, Extrapolation und Rechenaufwand](research/coupled-equation-discovery.md)

### Exakte ganzzahlige Folgen auf einem regelmäßigen Raster

```java
var spektrum = RegelsucheDiscovery.discoverSequenceSpectrum(
        List.of(2L, 3L, 7L, 17L, 33L, 57L, 99L, 177L, 321L, 593L, 1123L, 2169L), 6)
        .orElseThrow();
var rekurrenz = spektrum.recurrence();
var polynom = spektrum.characteristic();
var faktorisierung = spektrum.factorization();
```

Jeder Eintrag bezeichnet den nächsten Schritt derselben Reihe. Die Grenze für die Ordnung
kann zwischen eins und acht liegen. Das Ergebnis enthält die kleinste innerhalb der Grenze
eindeutig angepasste homogene lineare Rekurrenz mit rationalen konstanten Koeffizienten.
Der bestehende native Faktorisierer bearbeitet ihr charakteristisches Polynom über den
rationalen Zahlen mit begrenztem Arbeitsbudget. Der Prüfbericht enthält den erreichten
Nachweis. Ein Präfix ohne eindeutig passende Rekurrenz liefert ein leeres Optional.
[Herleitung und Zahlenbeispiel](research/scientific-signal-diagnostics.md#ein-gemeinsames-prinzip-für-exakt-abgetastete-folgen)

### Indexabhängige exakte Rekurrenzen und Kettenbrüche

`RegelsucheDiscovery.discoverPolynomialRecurrence(reihen, grenzen)` bestimmt eine gemeinsame Rekurrenz mit polynomialen Koeffizienten im Folgenindex und einem optionalen ganzzahligen Parameter. Neben dem gewählten Modell gibt das Ergebnis einen Status und die verbrauchte Arbeit an. [API, Catalan-Beispiel und Grenzen](research/index-recurrences/README.md)

Für Bruchwerte nimmt `discoverRationalPolynomialRecurrence` Reihen aus `ExactRational` entgegen. Das gefundene Modell prognostiziert mit `predictRational` weitere exakte Brüche. [Laguerre-Beispiel und Ressourcengrenzen](research/rational-recurrences/README.md)

`RegelsucheDiscovery.proveContinuedFractionConvergence(a,b)` prüft ein hinreichendes Konvergenzkriterium für ganzzahlige polynomiale Teilnenner und Teilzähler. Ein Beleg liefert rationale Intervalle und einen für alle positiven Indizes gültigen Verkleinerungsfaktor. [Beweis und Anwendung auf die Ramanujan Challenge](research/ramanujan-recurrences/README.md)

Mit `discoverContinuedFractionIdentity(a,b,grenzen)` kann das SDK zusätzlich nach einem positiven Integral suchen, das dieselbe Rekurrenz erfüllt. Ein Beleg liefert den exakten Grenzwert als Quotienten zweier Ausdrücke der Form A+Bπ und lässt sich mit `verifyContinuedFractionIdentity` erneut prüfen. [Beweisverfahren und unabhängiger Transfer](research/positive-moment-identities/README.md)

Für eine Suche mit Quellen ruft die Anwendung `RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(reihen, grenzen, quellen)` auf. Mit `RecurrenceReferences.Sources.dlmfOnly()` prüft das SDK drei bekannte DLMF-Familien an den beobachteten Werten und gibt für jede passende Familie die nächste Prognose aus. Zusätzlich kann der Aufrufer einen lokalen OEIS-Katalog übergeben. Die Treffer enthalten A-Nummer und passenden Index. Der Bericht liefert auch das unabhängig aus den Daten ermittelte Modell und dessen exakte Übereinstimmungen mit DLMF-Operatoren. [Beispiel mit zwei unterschiedlichen Prognosen](research/dlmf-recurrences/README.md#bekannte-quellenhypothesen-vor-der-blinden-suche-prüfen) · [OEIS-Import und Indexsuche](research/oeis-recurrences/README.md)

Für Kettenbrüche kann ein lokaler LIReC-Export nach benannten Konstanten durchsucht werden, deren Werteintervall mit der berechneten Einschließung überlappt. [LIReC-Abgleich und Genauigkeit](research/ramanujan-recurrences/lirec.md)

Für ganzzahlige Reihen probiert `discoverSequenceLaws` auch Ziffernautomaten, erzeugende Produkte und Teilermengen. Das Ergebnis zeigt alle Vorschläge und deren Folgeprognosen. [Beispiel und Grenzen](research/sequence-generators/README.md)

Mit `planSequenceMeasurement` bestimmt das SDK aus zugelassenen Indizes, Parameterreihen und Kosten die Abfrage, die konkurrierende Wiederholungsregeln am stärksten trennt. [Beispiel und Grenzen](research/sequence-measurement/README.md)

### Vorwissen aus einer anderen Messreihe prüfen

Mit `EquationSearchOptions.standard().withPrior(frueheresErgebnis)` lässt sich der Sieger
einer unabhängigen Messreihe als zusätzliche Hypothese einsetzen. Eingangsgrößen,
Spaltenreihenfolge und Einheiten müssen zusammenpassen. Auf dem Anpassungsteil des neuen
Datensatzes können Skala und Achsenabschnitt der Zielgröße neu geschätzt werden. Die
Validierung vergleicht die ursprüngliche Formel, ihre Anpassungen und die neu gefundenen
Modelle. Quelle und Ziel müssen für eine unabhängige Auswertung disjunkte Beobachtungen
verwenden. Der Aufrufer wählt das frühere Ergebnis aus.

Mit `withSeparableConstraints()` lassen sich zusätzlich für zerlegbare Formeln ein
Achsenabschnitt von null und Steigungen mit Betrag eins prüfen. Die übrigen Parameter werden
neu angepasst. Die Gegenüberstellung freier und gebundener Modelle steht im Ergebnis unter
`coefficientComparisons()`. Mehrere Optionen können bei einem Aufruf kombiniert werden.
[Ergebnisse zur sparsamen Auswahl und zum Transfer](research/forward-equation-discovery.md)

### Nach relativen Fehlern auswählen

Wenn auch kleine Zielbeträge zuverlässig vorhergesagt werden müssen, liefert
`result.relativeErrorSelection()` eine zusätzliche Wahl aus denselben angepassten
Modellen. Für jedes Modell geben `interiorRelativeTailError()` und
`edgeRelativeTailError()` an, wie es an den schwierigsten Punkten der inneren
bzw. randnahen Validierungsmenge abschneidet. Beide Mengen stammen aus den
übergebenen Trainingsdaten. Bei der Variante mit `seriesIds` bleiben die
Beobachtungen einer Messreihe auf derselben Seite jeder Validierungsgrenze.

Die Punktabweichung ist der absolute Vorhersagefehler geteilt durch den
größeren Betrag von Vorhersage und Messwert. Sind beide null, ist sie null.
Bei jeweils $n$ Validierungspunkten wird der Mittelwert der größten
$\lceil\sqrt{n}\rceil$ Abweichungen gebildet. Die Auswahl minimiert den größeren
der beiden Mittelwerte. Der normale Sieger ist weiterhin über `best()` abrufbar.
[Transferprüfungen und LLM-SRBench-Vergleich](research/separable-equation-discovery.md)

### Welche Teile andere Verfahren mitverwenden

Der Benchmark und ein externes Java-Projekt rufen beide `RegelsucheDiscovery.discoverEquations`
auf. Die Fassade delegiert über `ScientificEquationDiscovery` im Modul `regelsuche-discovery`
an `ScientificEquationSearch` in `regelsuche-math-algorithms`. Dort werden die Formeln
angepasst, auf zurückgehaltenen Beobachtungen verglichen und für zusätzliche Messungen
ausgewertet. So verwendet die Zerlegung in Teilfunktionen dieselben elementaren
Faktoren wie die Potenzproduktsuche und denselben Kleinste-Quadrate-Löser wie die
rationale und additive Regression. Änderungen an diesen gemeinsamen Routinen erreichen
die betreffenden Suchfamilien bei der nächsten Nutzung des aktualisierten SDK.
[SDK-Fassade](../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java) ·
[Mathematischer Kern](../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java) ·
[Externer Aufruf für Änderungsraten](../examples/external-consumers/finite-difference-domain-java25/src/test/java/example/MeasurementRateTest.java) ·
[Benchmark-Aufruf](../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationBenchmark.java)

Eine direkte Verbindung zum Lernmodul besteht bei Formeln in einer Variablen.
`UnivariateEquationSearch` verwendet für jede Messspalte dieselbe `ScalarTemplateRegression.fit`
wie das Lernmodul für Zahlenpaare aus erfolgreichen Umformungspfaden. Eine verbesserte
Anpassung einer gemeinsamen Formelvorlage wie `a*x+b` kommt so beiden Anwendungen zugute.
Für mehrdimensionale Formeln und ihre Rangfolge ruft die Gleichungssuche eigene
Verfahren auf. Sie arbeitet pro Datensatz auf den übergebenen Zahlen und lädt dabei
keine Regelbestände aus früheren Läufen. Das Lernen neuer Umformungsregeln oder eine
verbesserte E-Graph-Suche allein ändern deshalb die Gleichungsvorschläge dieses SDK-Aufrufs nicht.
[Skalare Vorlagen](../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateRegression.java) ·
[Verwendung je Messspalte](../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearch.java) ·
[Verwendung im Lernmodul](../regelsuche-learning/src/main/java/de/regelsuche/mining/DefaultTemplateSymbolicRegressionBackend.java)

### Wurzel- und Quadratmodelle zusätzlich prüfen

Bei einer Zielgröße mit fachlich begründetem Vorzeichen können eine Wurzel oder ein Quadrat
zweier oder mehrerer additiver Terme infrage kommen. Die beiden öffentlichen Aufrufe lassen sich
mit denselben Trainingsdaten vergleichen.

```java
var standard = RegelsucheDiscovery.discoverEquations(trainingInputs, trainingTargets);
var erweitert = RegelsucheDiscovery.discoverEquationsWithOutputPowers(trainingInputs, trainingTargets);
standard.best().ifPresent(m -> System.out.println(m.model().expression()));
erweitert.best().ifPresent(m -> System.out.println(m.model().expression()));
```

Beide Ergebnisse enthalten die Validierungsfehler auf der ursprünglichen Zielskala. Der erweiterte
Aufruf akzeptiert auch `seriesIds` als drittes Argument, um ganze Messreihen zusammenzuhalten.
Beim Materialfall `matsci11` reicht der zusätzliche Kandidat in zwei Trainingsziehungen aus,
um beide Testbereiche zu bestehen. Bei anderen Aufgaben bevorzugte das Verfahren gelegentlich
eine schlechter extrapolierende Formel. [Kontrollversuch und alle geänderten Benchmarktreffer](research/output-powers.md)

## Externe Provider

Eine Bibliothek registriert Domänen über `DiscoveryDomainProvider`:

```java
public final class MyProvider implements DiscoveryDomainProvider {
    public String id() {
        return "my-provider";
    }

    public Collection<DiscoveryDomain<?, ?, ?>> domains() {
        return List.of(MyDomain.domain());
    }
}
```

Der vollständig qualifizierte Providername steht in

```text
META-INF/services/de.regelsuche.sdk.discovery.DiscoveryDomainProvider
```

`RegelsucheDiscovery.loadDomains()` lädt den Katalog. Doppelte Provider-IDs,
doppelte Kombinationen aus Domain-ID und Revision sowie mehrdeutige
Komponentenidentitäten werden abgewiesen. Die Auffindbarkeit eines Providers ist
keine Aussage über Artefaktvertrauen, mathematische Korrektheit, Proof oder
Promotion. Die registrierte Domäne bindet Provider-ID, API-Revision und den SHA-256 der beobachteten Provider-Artefaktbytes in `sdk.provider.*`-Eigenschaften der Evidence. `forRegistration(...)` führt genau diese Domäne aus; eine neu konstruierte Instanz über `forDomain(...)` behauptet keine Providerregistrierung.

Ein dynamisch geladenes Providerregister ist eine explizite Textgrenze:
`forRegistration(...)` erhält weiterhin serialisierte Seeds. Das Folgenbeispiel
kodiert dort ein `Input`-Objekt mit dem domäneneigenen Codec und erhält die
host-beobachtete Registration. Statische Java-Consumer verwenden bevorzugt
`forDomain(GeometricSequenceDomainProvider.typedDomain())`.

## Eigenständiges Starterprojekt erzeugen

Der Checkout enthält einen kleinen Generator, der das tatsächlich in der
Consumer-CI gebaute Beispiel als Vorlage verwendet:

```bash
python3 scripts/create-student-discovery-domain.py \
  --output ../my-first-regelsuche-domain \
  --package org.example.discovery \
  --project-name my-first-regelsuche-domain \
  --domain-id my-first-domain \
  --provider-id my-first-provider
```

Der Generator

- überschreibt kein vorhandenes Ziel, auch keinen symbolischen Link;
- validiert Java-Paket und stabile IDs vor dem Schreiben;
- erzeugt ein eigenständiges Java-25-Projekt mit Maven-POM;
- registriert den Provider über `META-INF/services`;
- enthält positive, widerlegte und budgeterschöpfte Tests mit
  `DiscoveryRunAssertions`;
- schreibt die gewählten Identitäten und den Maven-Vertrag nach
  `regelsuche-starter.json` im Format `regelsuche.student-discovery-starter/v2`.

Auch `--package example` und `--package example.student` sind zulässig.
Gewählte IDs bleiben unverändert, selbst wenn sie Text der Vorlage enthalten.
Der Generator benötigt keine Wrapper-Dateien. Eine fehlende oder ungültige
Maven-Vorlage, ein interner Parent, falsche Java-/SDK-Koordinaten und symbolische
Links in der Vorlage werden vor dem Anlegen des Zielverzeichnisses abgewiesen.
Der Starter enthält weder Gradle-Builddateien noch einen Gradle-Wrapper.

Nach der [lokalen Maven-Installation des Quell-SDK](#abhängigkeit) lässt sich
das erzeugte Projekt mit Maven 3.9.9 oder neuer aus der 3.x-Linie bauen. Für den
aktuellen Entwicklungsstand werden Version, Repository-URI und Snapshot-Freigabe
ausdrücklich angegeben:

```bash
cd ../my-first-regelsuche-domain
mvn --batch-mode --no-transfer-progress clean verify \
  -Dregelsuche.repository="file://${HOME}/.m2/repository" \
  -Dregelsuche.version=0.5.6-SNAPSHOT \
  -Dregelsuche.snapshots.enabled=true
java -cp "target/classes:target/dependency/*" org.example.discovery.GeometricSequenceExample
```

Unter Windows trennt `;` die Classpath-Einträge. Ein aus einem SDK-Archiv
erzeugter Starter behält dessen SDK-Version und Release-/Snapshot-Einstellung.
Für ein solches Archiv genügt der absolute `file:`-URI seines entpackten
`repository/` als Override. JDK 25, Maven und das SDK-Repository sind
Voraussetzungen; Maven lädt die weiteren Abhängigkeiten beim ersten Build.

Die autoritative Consumer-CI erzeugt zusätzlich ein Projekt mit von der Vorlage
abweichenden Paket-, Domain- und Provider-IDs, startet es mit einem eigenen
leeren Maven-Cache und führt alle neun registrierten Domain-/Typed-Input-Tests
sowie den Java-Einstieg aus. Sie verweigert interne Projektabhängigkeiten,
unerwünschte Runtime-Module und SDK-JARs, deren Bytes vom ausgepackten Archiv
abweichen.

## Bestehende Gesamt-Consumerprüfung

Die Maven-CI prüft die Byte- und Metadatenparität des Java- und
Python-SDK-Packagers und anschließend die echten Consumer. Alle acht gelieferten
Consumer und der zusätzlich erzeugte Starter verwenden Maven. Neu erzeugte
SDK-Archive enthalten keinen Gradle-Wrapper; die angepassten und ursprünglichen
Gradle-Rezepte des gepinnten Primachsenraum-Beispiels bleiben als Quellenbelege
enthalten, nicht als erforderlicher aktueller Buildweg. Der autoritative
[CI-Workflow](https://github.com/carstenartur/Regelsuche/blob/main/.github/workflows/gradle.yml)
enthält die Maven-Archiv- und Consumerqualifikation. Der historische
Kompatibilitätsaufruf im Quellcheckout lautet:

```bash
./gradlew --no-daemon --no-configuration-cache \
  verifyStudentJavaSdkConsumer
```

Die aktuelle Maven-Qualifikation installiert SDK und innere Laufzeitabhängigkeiten
in ein isoliertes Repository, baut und testet die gelieferten Consumer sowie einen
frisch erzeugten Starter mit getrennten isolierten Dependency-Caches, kontrolliert
Sources- und Javadoc-JARs, SHA-256-Werte sowie die Runtime-Abhängigkeitsbäume.

Die schnellen Generator-Regressionstests sind über
`verifyStudentDiscoveryStarter` eine Voraussetzung derselben Consumer-Prüfung
und können auch ohne Java-Build ausgeführt werden:

```bash
python3 -B -m unittest discover -s scripts \
  -p 'test_student_discovery_starter.py' -v
```

Diese Dateisystemtests verwenden eine kleine Maven-Vorlage.
Sie ersetzen nicht den separaten echten Java-25-Build des generierten Projekts.

## Noch nicht enthalten

- eine vollständige Attestation aller externen Provider-Abhängigkeiten;
- eine automatische Freigabe von externem Provider-Code;
- allgemeine Pareto- oder Optimalitätssuche;
- eine fertige mathematische Objektbibliothek;
- automatische Korrektheit beliebiger Erweiterungen.

## Installierte SPI-v2-Domänen ausführen (aktueller Quellstand)

Die App bietet zusätzlich zum bisherigen Classpath-Einstieg diese beiden Befehle:

```text
domains installed --config /absolute/package-config.json list
domains installed --config /absolute/package-config.json run provider-id domain-id@revision campaign-id seed.txt evidence.json [small|tiny]
```

`--config` steht unmittelbar nach `installed`. Die Datei ist dieselbe streng
validierte `regelsuche.plugin-package-config/v1`-Konfiguration wie für
[`plugins package`](plugin-checkpoint-transactions.md); `sources` und `selection`
dürfen für die Aktivierung null sein. Eine vorher authentifiziert installierte
Closure muss für SPI `2` und Host-Core `1.0.0` aufgelöst sein. Der Befehl installiert
oder lädt keine Pakete herunter und benötigt weiterhin die aktuelle externe
Authority. Ein Fehler führt nicht zu einem Classpath-Fallback.

`list` zeigt die ausgewählte Installationsidentität sowie Provider-ID/-Version,
exakte Domänenrevision, Contribution-ID, Contributor-Artefakt und Trust-Evidence.
`installation=NONE (pre-genesis)` bedeutet noch keine Installation; nach einem
committeten Entfernen bleibt dessen Installationshash sichtbar. `run` selektiert
exakt **Provider-ID und Domänenrevision**, nicht den Java-Klassennamen. Die alten
`domains list [provider.class]` und `domains run provider.class ...` bleiben erhalten.

Eine Ausführung liest genau einen aktuellen Authority-Snapshot und hält dessen
Runtime bis zum Ende des kanonischen Evidence-Exports offen. Erst danach werden
Classloader/Staging und anschließend der Package-Transport geschlossen. Der
nächste Aufruf sieht Updates oder Entfernung. Seeds bleiben strikt UTF-8 und auf
1 MiB begrenzt; Evidence wird mit `CREATE_NEW` niemals überschrieben. Die bestehenden
Budgets `small` (Standard) und `tiny` gelten unverändert. Exitcodes: `0` CONFIRMED,
`2` REFUTED, `3` BUDGET_EXHAUSTED, `4` INCONCLUSIVE, `5` UNSUPPORTED, `6` INVALID_SEED;
Konfigurations-, Authority-, Aktivierungs-, Provider-, Eingabe- und Exportfehler
sind `1`. Fehlermeldungen enthalten Kategorie und Fehlerklasse, keine vertraulichen
Konfigurations-/JDBC-/Providertexte. Vom SDK intern als Code 1 gemeldete Fehler
erscheinen als `DiscoveryRequestFailure`.

Der Standardpunkt ist `DiscoveryExtensionPoints.DOMAIN_PROVIDERS`
(`discovery.domain-provider`, Vertrag `DiscoveryDomainProvider.class`).
Die Evidence enthält unter `sdk.provider.extension.` die Felder `pointId`,
`contributionId`, `sourceKind`, `sourceId`, `sourceVersion`, `sourceReference`,
`artifactSha256`, `trustEvidenceSha256` und `catalogSha256`. Sie sind wie alle
`sdk.provider.*`-Felder gegen Überschreiben durch Domänen geschützt.
`sdk.provider.artifactSha256` bezeichnet die tatsächliche Provider-Implementierung;
`sdk.provider.extension.artifactSha256` den beitragenden Plugin-Code. Bei einem
Provider aus einer zugelassenen Abhängigkeit können die Hashes verschieden sein.
Der Trust-Evidence-Hash bindet die ausgewählte Installation mit ihrer Closure.

Signierter Java-Code behält Prozessprivilegien. Die explizite Liste freigegebener
Discovery-Vertragstypen ist keine Sandbox, und Suchbudgets erzwingen keine harte
CPU-/Speicherunterbrechung beliebiger Callbacks. `sdk.provider.authority` bleibt
`NOT_EVALUATED`; eine Signatur ist kein mathematischer Beweis. Workbench-/HTTP-
Transformationen, v1-PluginRuntime und reine Regel-/Wissenspakete sind nicht migriert.
Dies ist eine Quellstand-Funktion, keine nachträgliche Erweiterung des SDK-ZIP 0.5.2.
