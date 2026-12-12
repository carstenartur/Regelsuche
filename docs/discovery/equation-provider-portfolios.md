# Typisierte Providerportfolios

Die optionalen Formelprovider werden im Mathematikkern ausgeführt. Discovery
verbindet ihre typisierten Grenzen mit dem bestehenden gemeinsamen Fitter und
den beiden internen Holdouts. SDK und CLI enthalten keine zusätzliche
mathematische Implementierung. Die bisherigen Suchprofile und Standards bleiben
erhalten; kein Profil aktiviert die Provider automatisch.

## Auswahl und Grenzen

`EquationProviderPlan.named(...)` akzeptiert `none`, `bidirectional`,
`projected-response`, `polynomial-modulation`, `additive-knots`, `log-integral`
sowie Kommalisten ohne Wiederholungen. `portfolio` wählt alle fünf Anbieter in
dieser Reihenfolge. Unbekannte Namen, leere Einträge und Wiederholungen werden
abgewiesen. Die Reihenfolge bleibt Teil der Konfiguration.

Die Namen `none` und `bidirectional` erzeugen weiterhin den unveränderten
dreikomponentigen `EquationProviderConfiguration`-Record mit seiner v1-Identität.
Die neuen Konfigurationen verwenden `EquationProviderPortfolio` und typisierte
Einträge `Bidirectional`, `ProjectedResponse`, `PolynomialModulation`,
`AdditiveKnots` und `LogIntegral`. Jeder Eintrag übernimmt den vollständigen
bestehenden `Limits`-Record des Kernanbieters.

| Anbieter | Eigene Standardgrenzen je Aufruf |
| --- | --- |
| Bidirektional | 96 Zeilen, je 512 Vorwärts-/Rückwärtsterme, Tiefe 3, 4.096 Matches, 32 Vorschläge, 5 Mio. instrumentierte Operationen |
| Projektionen | 64 Zeilen, 32 Nachbarn, 2 Richtungen, 512 Screenings, 2 Mio. Knotenauswertungen, 32 Vorschläge |
| Polynommodulation | 512 Zeilen, Phasengrad 4, Hüllengrad 2, 2 Modi, 9 Fenster, Frequenzgitter 128, je 24 Verfeinerungen/Iterationen, 8 Vorschläge, 300 Mio. lokale Arbeitseinheiten |
| Additive Knicke | 12 Knoten je Spalte, 4 Terme, 16 Vorschläge, 2 Mio. lokale Vorverarbeitungseinheiten |
| Log-Integral | 512 Zeilen, 64 Strukturen, 8 Vorschläge, 300.000 Vorverarbeitungseinheiten, 20.000 primitive Arbeitseinheiten, je 2 Mio. Knotenauswertungen und lineare Algebraeinheiten |

Der neue Portfolio-Standard stellt **gemeinsam** 768 Kandidaten und 150 Mio.
Fit-Knotenauswertungen bereit. Die Strukturobergrenzen sind 512 Knoten, Tiefe 24
und 32 Parameter; der Fitter erhält höchstens 24 Iterationen. Die Population
beträgt 64, die optionale rekursive Grenze 6 Generationen, der Seed 4721.
`FAIR` reserviert feste Anteile pro Anbieter und gegebenenfalls rekursiver Stufe;
ungenutzte Anteile werden nicht neu verteilt. Die breiteren Grenzen sind
ausdrücklich optional und werden vollständig serialisiert.

Die zusätzliche gemeinsame Generationszulage beträgt 20 Mio. Operationen der
Einheit `formula-nodes-and-scalar-transforms/v1`. Der bidirektionale Anbieter
instrumentiert diese Einheit. Die anderen Anbieter besitzen weiterhin ihre
eigenen begrenzten Vorverarbeitungsrechnungen; diese werden nicht in die
gemeinsame Generationszahl umetikettiert. Eine gemeinsame Generationszahl null
behauptet daher keine Vorverarbeitungsarbeit null. `withBudget(...)` verändert
den gemeinsamen Rahmen; lokale Grenzen bleiben explizit in den Einträgen.
Diese deterministischen Grenzen sind keine CPU- oder Wandzeitmessungen.

Modulation und Log-Integral erwarten einen einzelnen skalaren Graphen. Die
gruppierten SDK-Einstiege weisen diese Anbieter vor ihrem Aufruf ab. Für
ungeeignete ungruppierte Daten bleiben ihre bestehenden begrenzten
Abbruch-/Leerergebnisregeln erhalten.

## SDK und dauerhafter Transport

```java
var providers = EquationProviderPortfolio.named("projected-response,additive-knots");
var run = RegelsucheDiscovery.discoverConfiguredEquations(
        x, y, EquationSearchOptions.standard(), providers);
String identity = providers.canonical();
EquationProviderPlan replay = EquationProviderPlan.parse(identity);
```

Das strenge Format `equation-providers/v2` bindet Anbieterreihenfolge, sämtliche
lokalen Grenzen, den gemeinsamen Rahmen und ganzzahlige Schreibweisen. Der
Parser akzeptiert nur die vom Encoder erzeugte kanonische Darstellung. v1 wird
ohne Übersetzung eingelesen; alte v1-Identitäten bleiben bytegleich.

`ScientificSearchReportCodec.ConfiguredSnapshot` und `decodeConfigured(...)`
ergänzen den bestehenden `Snapshot`-/`decode(...)`-Vertrag. Der neue Leser nimmt
v1- und v2-Berichte an. v1 verwendet weiterhin RSQ1, Portfolios verwenden RSQ2.
Der alte Leser bleibt für seine v1-Berichte unverändert nutzbar. Vollständige
Providerkonfiguration und tatsächlich zugewiesene Restbudgets bleiben in den
Berichten erhalten; das Format des enthaltenen Law-Archivs ändert sich nicht.

## CLI

```text
--provider projected-response,additive-knots --selection parsimonious
--provider-config <kanonische-v1-oder-v2-Konfiguration>
```

Die Integration der Provider mit Kreuzvalidierung und der Python-Brücke folgt
in einem gesonderten Änderungsschritt. Dieser Stand erweitert den bereits
konfigurierbaren SDK-/CLI-Holdoutpfad.
