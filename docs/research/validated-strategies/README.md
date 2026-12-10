# Geprüfte Ergänzungen zur wissenschaftlichen Formelsuche

Die Untersuchung übernimmt zwei begrenzte Optionen und einen mathematischen
Baustein: logarithmische Integralrekonstruktion, feste faire Anbieterbudgets
und skalare Stammfunktionen. Erste/zweite Ableitungen, allgemeine direkte und
schwache Integralsuchen bleiben ausführbare Forschungsvarianten. Die
Standardstrategie und der Produktionsselektor bleiben unverändert.

Der [Ergebnisbericht](RESULTS.md) enthält Gewinne, Gegenbeispiele und Kosten;
die [Abdeckungsmatrix](COVERAGE.md) trennt vorhandene Teilmechanismen von noch
nicht reproduzierten vollständigen Konkurrenzverfahren. Die Vergleiche sind
kleine synthetische Studien, keine neue Wettbewerbsplatzierung.

Der [unabhängige Abschlussreview](REVIEW.md) ist bestanden. Die vier
[veröffentlichten PRs und ihre Integrationsreihenfolge](PUBLICATION.md)
bleiben von diesem lokalen Qualitätsurteil getrennt.

## Öffentliche SDK-Nutzung

```java
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.List;

var provider = RegelsucheDiscovery.logIntegralCandidateProvider();
var budget = new EquationCandidateBudget(
        128, 95, 16, 20, 16, 2_000_000, 32, 4, 6817);
var result = RegelsucheDiscovery.discoverEquationsWithOptions(
        measurements, values,
        EquationSearchOptions.standard().withOuterFunctions(),
        List.of(provider), budget);
var selected = result.best();
var innerWork = provider.lastResult();
```

`measurements` enthält genau eine Eingabespalte für einen skalaren Graphen.
Der neue Anbieter verlangt verschiedene Abszissen und von null verschiedene
Antworten mit gleichem Vorzeichen. Er sucht begrenzte Stammfunktionen für
`d(log(abs(y)))/dx`, rekonstruiert den Graphen und übergibt ihn dem gemeinsamen
Anpasser. Die vorhandenen unabhängigen internen Prüfgruppen bewerten die
Originalwerte. Es werden keine Messwertableitungen benötigt.

Eine Anbieterinstanz gehört zu einem sequentiellen Aufrufstrom. Für parallele
Aufrufe jeweils eine eigene Instanz verwenden. Gruppierte SDK-Aufrufe lehnen
diesen Anbieter vor seiner Ausführung ab; ein ungruppierter Aufrufer muss
selbst sicherstellen, dass seine Zeilen zu genau einem Graphen gehören.

Die inneren Grenzwerte lassen sich mit
`logIntegralCandidateProvider(LogIntegralEquationCandidates.Limits)` ändern.
Innere Vorverarbeitung, symbolische Arbeit, QR-Systeme und Auswertungen werden
separat gezählt. Das äußere Kandidatenbudget ist kein Zeitlimit und begrenzt
keine beliebige Callbackarbeit.

## Stammfunktionen wiederverwenden

```java
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

var integrated = RegelsucheDiscovery.integrateEquation(
        input(0).pow(literal(-2)), 2);
var primitive = integrated.primitive().orElseThrow();
var graph = primitive.formula(3, 0.5); // -log(abs(x)) + 3 + 0.5*x
```

Einmalige Integration ergänzt eine Konstante; zweimalige Integration ergänzt
`C0 + C1*x`. Das Ergebnis gilt auf geeigneten zusammenhängenden Intervallen.
Pole und reelle Definitionsbedingungen bleiben erhalten. Nicht unterstützte
Ausdrücke und erreichte Grenzen besitzen einen ausdrücklichen Status. Dieser
begrenzte Regelsatz ersetzt kein vollständiges Computeralgebrasystem.

Eine nachgelagerte freie Parameteranpassung ist ein neuer empirischer
Formelvorschlag. Sie beweist nicht weiter die ursprüngliche Differentialidentität.

## Anbieterbudgets optional reservieren

```java
var fair = budget.withAllocation(EquationCandidateBudget.Allocation.FAIR);
```

FAIR reserviert Kandidaten- und Auswertungsanteile für jeden Anbieter und die
gegebenenfalls zusätzlich aktivierte rekursive Stufe. Ungenutzte Anteile werden
nicht umverteilt. Alte Konstruktoren und die sequentielle Vorgabe bleiben
verfügbar. Der [Budgetversuch](portfolio/README.md) zeigt sowohl beseitigte
Verdrängung als auch verlorene Treffer bei umgekehrter Anbieterreihenfolge.

## Forschung lokal nachrechnen

Die zusätzlichen Referenzklassen werden ausschließlich als Testquellen im
Discovery-SDK zugeschaltet:

```bash
mvn -B -o '-P!product-reactor,calculus-research' \
  -pl regelsuche-discovery-sdk -am \
  -Dtest=CalculusStrategyStudyTest -Dcalculus.study=true \
  -Dsurefire.failIfNoSpecifiedTests=false test

mvn -B -o '-P!product-reactor,calculus-research' \
  -pl regelsuche-discovery-sdk -am \
  -Dtest=CalculusStrategyStudyTest -Dcalculus.study=true \
  -Dcalculus.panel=confirmation \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Java 25 und ein für diesen Maven-Stand gefüllter lokaler Cache sind erforderlich.
Die [vollständigen neuen Rohdaten und Logs](calculus-results/README.md) lassen
sich verlustlos wiederherstellen und mit `analyse.py` auswerten. Der
[Wiederherstellungsbericht](RECOVERY.md) trennt erhaltene Originaltexte,
rekonstruierte Quellen, verlorene historische Dateien und neue Ausführungen.
