# Begrenzte skalare Integration im Mathematikkern und SDK

Dieser Produktionszugang stellt einen wiederverwendbaren Stammfunktionsbaustein
und einen optionalen logarithmischen Integralvorschlagsgeber bereit. Der gemeinsame
Originaldatenfitter und beide unabhängigen internen Prüfgruppen bewerten weiterhin
die zurückgegebenen Graphen.

Die begleitende [vollständige Studie und Gegenbeispiele](https://github.com/carstenartur/Regelsuche/blob/feature/validated-scientific-strategies-20261210/docs/research/validated-strategies/RESULTS.md)
werden separat dokumentiert. Gegenüber dem vorhandenen inversen Antwortpfad
verbessert der zusätzliche Anbieter zwei verrauschte Exponentialkubik-Ziehungen
um Faktor 41,31 und 343,06 im größeren der beiden externen NMSEs. Die saubere
Wiedergewinnung bleibt bei 7/12; eine allgemeine Überlegenheit ist damit nicht
belegt. Die Standardstrategie wird nicht geändert.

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

