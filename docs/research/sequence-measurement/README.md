# Welche zusätzliche Beobachtung unterscheidet die verbliebenen Folgengesetze?

Für x=2 und die Beobachtungen 1,4 passen sowohl die skalierten Legendre-Polynome als auch die Hermite-Polynome. Der Nutzer kann den Wert am Index 2 ermitteln. Die beiden Quellen liefern dort 22 und 14. Das Discovery-SDK meldet beide Ausgänge, den zugehörigen Kandidaten und die Kosten der angebotenen Abfrage. Ein dritter beobachteter Wert schließt beide Hypothesen aus. [Verwendete DLMF-Rekurrenzen und Quellennachweise](../dlmf-recurrences/README.md)

```java
var fit = new PolynomialRecurrences.Limits(2, 1, 1, 1_000_000L, 1024);
var data = List.of(BigInteger.ONE, BigInteger.valueOf(4));
var exact = new RationalRecurrences.Sample(BigInteger.TWO, 0,
        data.stream().map(ExactRational::integer).toList());
var integerSite = new PolynomialRecurrences.Sample(BigInteger.TWO, 0, data);
var references = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(
        List.of(integerSite), fit, RecurrenceReferences.Sources.dlmfOnly());
var operators = RegelsucheDiscovery.discoverRationalPolynomialRecurrenceAlternatives(
        List.of(exact), fit, 12);
var generated = SequenceGenerators.discover(0, data, SequenceGenerators.Limits.standard());
var candidates = SequenceMeasurementPlanning.Candidates.combine(operators.models(),
        SequenceMeasurementPlanning.Candidates.generatorsAt(0, generated), Optional.of(references));
var choices = List.of(new SequenceMeasurementPlanning.Query(0, 2, 1));
var report = RegelsucheDiscovery.planSequenceMeasurement(List.of(exact), candidates, choices,
        new SequenceMeasurementPlanning.Limits(15, 64, 10_000L, 1024));
var plan = report.selected().orElseThrow();
var after22 = plan.compatibleWith(ExactRational.integer(22));
```

## Welche Modelle vergleichen wir?

Die optionale Operatorensuche setzt die bekannte Schleife über Ordnungen und Grade nach einem Treffer fort. Sie behält jeden unterschiedlichen, primitiven Koeffizientensatz, der denselben Rangtest und dieselben zurückgehaltenen Fenster besteht. Formale Nullmonome beeinflussen die Duplikatprüfung nicht. Alle Versuche belasten gemeinsam die vom Aufrufer angegebenen Suchgrenzen. Das Resultat unterscheidet eine vollständig durchlaufene Suche, eine Kandidatenobergrenze und eine erschöpfte Rechen- oder Bitgrenze. So bleiben beispielsweise für die Folge 1,2,3,… sowohl die Rekurrenz erster Ordnung mit Indexkoeffizienten als auch die konstante Rekurrenz zweiter Ordnung erhalten. Beide sagen für den beobachteten Verlauf dieselbe nächste Zahl voraus.

Ein Messort ist eine eindeutig adressierte Reihe mit ganzzahligem Parameter, Startindex und bereits vorliegenden exakten Werten. Zwei Reihen dürfen denselben Parameter und verschiedene Anfangsbedingungen besitzen. Eine Abfrage benennt die Position der Reihe, einen noch unbeobachteten absoluten Index und die Kosten einer einzelnen Beobachtung. Ein bisher ungemessener Parameter kann als eigener Ort mit leerem Präfix oder wenigen bekannten Startwerten angeboten werden.

Für einen polynomialen Operator prüft der Planer die bekannten Fenster am ausgewählten Ort und setzt die letzte vollständige Startbelegung mit exakten Brüchen fort. Ein singulärer oder unberechenbarer Schritt führt zu einer fehlenden Prognose. Bei den Quellen prüft er die Familie von ihren veröffentlichten Anfangswerten aus gegen alle vorhandenen Beobachtungen des Orts. Ein Generator ist an seine Eingabereihe gebunden. Die vollständige Präfixübereinstimmung und der Startindex gehören zu seiner Prüfung. Die Modellposition in jeder ausgegebenen Gruppe verweist auf den entsprechenden Eintrag der übergebenen Kandidatenliste.

Die Zusammenführung übernimmt auch DLMF-Hypothesen mit unvollständiger Quellenprüfung. `unresolvedReferences()` nennt die Originalprüfung, den Status und die Zahl der dort verglichenen Werte. Solche Kandidaten behalten ihre Position in `references()` und melden bis zur vollständigen Prüfung auf den ursprünglichen Daten eine fehlende Prognose. Bei x=1 und dem Präfix 1,2 erreicht Legendre unter einer Zwei-Bit-Grenze für die nächste Prognose 4 das Limit. Hermite liefert 2. Erst die vollständige Wiederholung des Quellenabgleichs mit ausreichender Bitgrenze erlaubt die Trennentscheidung zwischen 4 und 2.

Wiederholt übergebene identische DLMF-Familien, dieselbe Operatorinstanz oder dasselbe Generatormodell für denselben Ort zählen je einmal. Unterschiedliche mechanistische Beschreibungen können für alle angebotenen Messpunkte dieselben Werte liefern. Die Gruppen führen diese Beschreibungen einzeln auf. Eine Häufigkeitsinterpretation setzt zusätzliche Annahmen voraus.

## Wie wird die Messung gewählt?

Für jede erreichbare Abfrage gruppiert der Planer die Hypothesen nach exakt gleichem vorhergesagtem Wert. Von den trennenden Abfragen wählt er diejenige, bei der im ungünstigsten Fall die wenigsten Kandidaten übrig bleiben. Bei Gleichstand entscheiden die geringeren Messkosten, danach die Reihenposition und der Index. Bei x=0 und dem Präfix 1,0 erklären zunächst alle drei DLMF-Familien die Beobachtungen. Eine weitere Abfrage am selben Parameter bei n=2 trennt Tschebyscheff mit −1 von Legendre und Hermite mit jeweils −2. Beim neuen Messort x=2, n=2 sind alle drei Werte verschieden, nämlich 7, 22 und 14. Die vollständige Trennung hat Vorrang, soweit sie im vorgegebenen Kostenrahmen liegt.

Eine Abfrage ohne Wert für mindestens einen Kandidaten erhält `MISSING_PREDICTION` mit den betroffenen Hypothesen. Sie erhält weder eine geschätzte Gruppengröße noch einen Platz in der Auswahl. Sind alle Menüpunkte zu teuer, unzulässig, unvollständig oder einstimmig, folgt `NO_SEPARATING_QUERY`. Das Auswahlkriterium bezieht sich stets auf die angegebenen Kandidaten. Die Gruppen sind keine Wahrscheinlichkeiten.

Die Grenzen umfassen den Höchstpreis einer einzelnen Messung, die Arbeitsschritte für eine einzelne Prognose, alle reservierten Prognoseschritte gemeinsam und die Bitlänge der beobachteten beziehungsweise zurückgegebenen Werte. Zur Bestätigung des Messorts werden beobachtete Fenster oder Präfixglieder mitgezählt. Jeder eigentliche Operator- bzw. Generatoraufruf behält zusätzlich seine ursprünglichen Rechengrenzen. Bei erschöpftem Gesamtbudget folgt `LIMIT_REACHED` ohne Auswahl. Die Grenze umfasst höchstens 256 Kandidaten, 1.024 Menüeinträge und 1.024 Messorte. Der Planer benutzt ausschließlich die vom Aufrufer angebotenen Daten und Abfragen.

[SDK-Integrationstests](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SequenceMeasurementPlanningTest.java)

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=SequenceMeasurementPlanningTest,RationalRecurrenceDiscoveryTest,SequenceGeneratorsTest -Dsurefire.failIfNoSpecifiedTests=false
```
