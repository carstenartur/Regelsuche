# Typisierte Providerportfolios und vollständige CV-Bestände

Die [SDK- und Integrationsprüfung](sdk-integration-review-20261212.md)
beschreibt die Anbindung an aktive Messplanung, `domains experiment` und
den Streamingmonitor sowie deren unterschiedliche Budgetgrenzen.

Die optionalen Formelprovider werden im Mathematikkern ausgeführt. Discovery
verbindet ihre typisierten Grenzen mit dem bestehenden gemeinsamen Fitter und
den beiden internen Holdouts. SDK, CLI und Python enthalten keine zusätzliche
mathematische Implementierung. Die bisherigen Suchprofile und Standards bleiben
erhalten; kein Profil aktiviert die Provider automatisch.

## Auswahl und Grenzen

`EquationProviderPlan.named(...)` akzeptiert `none`, `bidirectional`,
`projected-response`, `polynomial-modulation`, `additive-knots`, `log-integral`,
`knot-interactions`, `dynamic-sparse`, `structure-reconstruction`, `recursive-structure`, `nested-decomposition`, `nested-chains`, `guarded-decomposition`, `coupled-subtrees`, `recursive-branches`, `shifted-factors`, `recursive-denominator`, `inverse-tree`, `adaptive-inverse`, `joint-blocks`, `phase-blocks` und `adaptive-branches` sowie Kommalisten ohne Wiederholungen. `portfolio` wählt
weiterhin die bisherigen fünf Anbieter in der genannten Reihenfolge, ohne
Knickprodukte, dynamisches Wörterbuch und die vier Anbieter zur Strukturrekonstruktion. Unbekannte Namen, leere Einträge und Wiederholungen werden
abgewiesen. Die Reihenfolge bleibt Teil der Konfiguration.

Die Namen `none` und `bidirectional` erzeugen weiterhin den unveränderten
dreikomponentigen `EquationProviderConfiguration`-Record mit seiner v1-Identität.
Die neuen Konfigurationen verwenden `EquationProviderPortfolio` und typisierte
Einträge `Bidirectional`, `ProjectedResponse`, `PolynomialModulation`,
`AdditiveKnots`, `LogIntegral`, `KnotInteractions`, `DynamicSparse`, `Reconstruction`, `RecursiveStructure`, `NestedDecomposition` und `NestedChains`. Mit Ausnahme der vier fest versionierten Anbieter zur Strukturrekonstruktion übernimmt jeder Eintrag den vollständigen
bestehenden `Limits`-Record des Kernanbieters.

| Anbieter | Eigene Standardgrenzen je Aufruf |
| --- | --- |
| Bidirektional | 96 Zeilen, je 512 Vorwärts-/Rückwärtsterme, Tiefe 3, 4.096 Matches, 32 Vorschläge, 5 Mio. instrumentierte Operationen |
| Projektionen | 64 Zeilen, 32 Nachbarn, 2 Richtungen, 512 Screenings, 2 Mio. Knotenauswertungen, 32 Vorschläge |
| Polynommodulation | 512 Zeilen, Phasengrad 4, Hüllengrad 2, 2 Modi, 9 Fenster, Frequenzgitter 128, je 24 Verfeinerungen/Iterationen, 8 Vorschläge, 300 Mio. lokale Arbeitseinheiten |
| Additive Knicke | 12 Knoten je Spalte, 4 Terme, 16 Vorschläge, 2 Mio. lokale Vorverarbeitungseinheiten |
| Knickprodukte | 6 Knoten je Spalte, 4 Produktterme, 8 QR-Vorauswahlen je Schritt, 8 Vorschläge, 2 Mio. lokale Vorverarbeitungseinheiten |
| Log-Integral | 512 Zeilen, 64 Strukturen, 8 Vorschläge, 300.000 Vorverarbeitungseinheiten, 20.000 primitive Arbeitseinheiten, je 2 Mio. Knotenauswertungen und lineare Algebraeinheiten |
| Strukturrekonstruktion | 16 bis 1.024 Beobachtungen, bis zu acht Eingaben, Chebyshev-Grad bis 18, QR-Designs mit maximal 48 Spalten, bis zu 16 Vorschläge |
| Rekursive Struktursuche | Ab 24 Fit-Zeilen, bis zu neun Zentren je Achse, Tiefe zwei bei Zieltransformationen, 48 QR-Spalten, maximal 16 Vorschläge |
| Verschachtelte Zerlegung | Ab 24 Fit-Zeilen, bis zu 96 Suchzeilen, 8 Stufen, 8 Pfade je Stufe, 1.536 Zustände, 12 Vorschläge |
| Umkehrketten | 24 Suchzeilen, 7 Schritte, maximal 65.536 Zustände und 12 Vorschläge |
| Dynamisches Wörterbuch | 96 Zeilen, 256 Spalten, 4 Sparse-Terme, 2 Wachstumsrunden, 24 Vorschläge, 5 Mio. instrumentierte Knotenoperationen und 20 Mio. getrennte dimensionsbasierte Algebraeinheiten |

Knickprodukte verbinden jeweils zwei verschiedene Eingangsachsen. Im
[konstruierten Vergleich](../research/knot-interactions-20261212/README.md)
steigt die numerische Trefferzahl nach der Reviewkorrektur bei gleichen
Obergrenzen von 18/48 auf 24/48; acht Gewinnen stehen zwei Verluste durch die
Konkurrenz um das begrenzte Budget
gegenüber. Das rechtfertigt eine ausdrückliche zusätzliche Option. Es ist kein
vollständiges Tensorverfahren und keine Qualifikation für neue Wettbewerbswerte.

Die [Strukturrekonstruktion](../research/structure-reconstruction-20261220/README.md)
verwendet einzeln das im Vergleich eingesetzte `EquationCandidateBudget.standard()`
mit 63 Knoten, Tiefe 12, 12 Parametern, 20 Iterationen und je 20 Millionen
Einheiten für Erzeugung und Fit. Über `--provider structure-reconstruction`
oder `EquationProviderPlan.named("structure-reconstruction")` wird nur diese
zusätzliche Quelle aktiviert. Die normale Suche läuft weiterhin. Die Messwerte
müssen zu einer Antwortfläche gehören. Gruppierte Aufrufe werden abgewiesen.

Die [rekursive Struktursuche](../research/recursive-structure-20261220/README.md)
lässt sich allein mit `--provider recursive-structure` oder zusammen mit der
ersten Quelle über `--provider structure-reconstruction,recursive-structure`
aktivieren. Beide Aufrufe verwenden dasselbe Standardbudget wie die erste
Quelle allein. Die kombinierte Suche verteilt dieses Budget sequenziell.

Die [verschachtelte Zerlegung](../research/nested-decomposition-20261221/README.md)
ist als `--provider nested-decomposition` verfügbar. Auch bei einer Kombination
nur aus den Quellen zur Strukturrekonstruktion gilt das Standardbudget.
Der Vergleich verwendet die Reihenfolge
`structure-reconstruction,recursive-structure,nested-decomposition`. Die erweiterte Variante hängt `nested-chains` an.

Die [gekoppelte Teilbaumsuche](../research/coupled-subtrees-20261221/README.md)
kombiniert zwei transformierte Ausdrücke. Für den geprüften Aufruf gilt
`--provider structure-reconstruction,recursive-structure,guarded-decomposition,nested-chains,coupled-subtrees`.
Die Variante `guarded-decomposition` ersetzt dabei `nested-decomposition`. Beide neuen
Quellen prüfen Vorschläge außerhalb des Anpassungsbereichs. Dabei können auch
richtige, stark wachsende Funktionen entfallen. Die Prüfung umfasst weder die
anderen Quellen noch die nachträglich angepassten Parameter.

Die [rekursive Zweigsuche](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/recursive-branches-20261221/README.md)
ist als `--provider recursive-branches` einzeln verfügbar. Im Vergleich folgt sie
als letzte Quelle auf `coupled-subtrees`. Sie schätzt innere Koeffizienten
gemeinsam mit den Gewichten der übrigen Zweige und prüft bis zu zwei Erweiterungen.
Auch hier gilt das gemeinsame Standardbudget der Strukturquellen.

Die [Suche mit freien Verschiebungen](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/shifted-factors-20261221/README.md)
wird über `--provider shifted-factors` aktiviert. Die Quelle schätzt Produkte
und Summen zweier transformierter Terme einschließlich innerer und äußerer
Verschiebungen. Die robuste Gewichtung betrifft nur die Vorschlagssuche.
Die anschließende gemeinsame Anpassung bleibt unverändert. Im Hauptvergleich
steht die Quelle hinter `recursive-branches` und verwendet das Restbudget.

Der Portfolio-Standard für alle übrigen Kombinationen stellt **gemeinsam** 768 Kandidaten und 150 Mio.
Fit-Knotenauswertungen bereit. Die Strukturobergrenzen sind 512 Knoten, Tiefe 24
und 32 Parameter; der Fitter erhält höchstens 24 Iterationen. Die Population
beträgt 64, die optionale rekursive Grenze 6 Generationen, der Seed 4721.
`FAIR` reserviert feste Anteile pro Anbieter und gegebenenfalls rekursiver Stufe;
ungenutzte Anteile werden nicht neu verteilt. Die breiteren Grenzen sind
ausdrücklich optional und werden vollständig serialisiert. `INTERACTIVE` ist
eine zusätzliche ausdrückliche Zuteilung: Jeder Anbieter läuft einmal in der
festgelegten Reihenfolge, bekommt einen Anteil der tatsächlich verbleibenden
Arbeit und sieht ein begrenztes Archiv der zuvor auf Fitdaten angepassten
Formeln. Weder Validierungsdaten noch Validierungswerte steuern dieses Archiv.
Details und Grenzen stehen im [Interaktionsvertrag](../research/hybridsr-interaction-20261212/README.md).

Die zusätzliche gemeinsame Generationszulage beträgt 20 Mio. Operationen der
Einheit `formula-nodes-and-scalar-transforms/v1`. Der bidirektionale Anbieter
und das dynamische Wörterbuch instrumentieren diese Einheit. Die Strukturrekonstruktion reserviert konservative Kontingente für Ausdrücke und skalare Transformationen. Die begrenzten QR-Zerlegungen werden separat durch die Dimensionen beschränkt. Die anderen Anbieter besitzen weiterhin ihre
eigenen begrenzten Vorverarbeitungsrechnungen; diese werden nicht in die
gemeinsame Generationszahl umetikettiert. Eine gemeinsame Generationszahl null
behauptet daher keine Vorverarbeitungsarbeit null. `withBudget(...)` verändert
den gemeinsamen Rahmen; lokale Grenzen bleiben explizit in den Einträgen.
Diese deterministischen Grenzen sind keine CPU- oder Wandzeitmessungen.

Das [dynamische Wörterbuch](../research/dynamic-sparse-20261212/README.md) ergänzt
die bestehenden festen Sparse-Grammatiken durch wiederholte Erweiterung aus
angepassten Ausdrücken und ausgewählten Termen. `maxRounds=0` liefert dieselbe
Anfangsbasis ohne Wachstum für direkte Ablationen. Logarithmische Produkte
setzen ein einheitliches beobachtetes Vorzeichen voraus; undefinierte Terme
werden verworfen. Alle Vorschläge laufen durch den gemeinsamen Formel-Fitter
und dieselben Holdouts. Der Anbieter ist keine vollständige HybridSR-Portierung.

`DynamicSparseEquationCandidates.Limits.withBeam(4, 8)` aktiviert zusätzlich
eine explizite begrenzte Suche über vier Sparse-Trägermengen und je acht
Korrelationsvorschläge pro Erweiterung. Tatsächlicher QR-Anpassungsfehler
entscheidet zwischen diesen Vorschlägen. Jeder Probe-Fit belastet denselben
lokalen Algebraetat. Die Grenzen sind höchstens 16 Trägermengen und 32
Vorschläge. Die bisherige Greedy-Konfiguration und ihre kanonischen Bytes
bleiben die Vorgabe. Der [gesonderte Vergleich](../research/dynamic-sparse-beam-20261212/README.md)
unterscheidet Rohvorschlagsabdeckung, gemeinsame Fits und ausgewählte Modelle.

Modulation und Log-Integral erwarten einen einzelnen skalaren Graphen. Die
gruppierten SDK-Einstiege weisen diese Anbieter vor ihrem Aufruf ab. Für
ungeeignete ungruppierte Daten bleiben ihre bestehenden begrenzten
Abbruch-/Leerergebnisregeln erhalten.

## SDK und dauerhafter Transport

```java
var providers = EquationProviderPortfolio.named("projected-response,additive-knots");
var configuration = new EquationSearchConfiguration(EquationSearchOptions.standard(), providers);
var run = RegelsucheDiscovery.discoverConfiguredEquations(
        x, y, configuration);
String identity = providers.canonical();
EquationProviderPlan replay = EquationProviderPlan.parse(identity);
```

Das strenge Format `equation-providers/v2` bindet Anbieterreihenfolge, sämtliche
lokalen Grenzen, den gemeinsamen Rahmen und ganzzahlige Schreibweisen. Der
Parser akzeptiert nur die vom Encoder erzeugte kanonische Darstellung. v1 wird
ohne Übersetzung eingelesen; alte v1-Identitäten bleiben bytegleich.

`ScientificSearchReportCodec.Snapshot` und `decode(...)` verwenden denselben
Vertrag für v1- und v2-Berichte. v1 verwendet weiterhin RSQ1, Portfolios RSQ2;
die Bytes beider Formate bleiben unverändert. Vollständige
Providerkonfiguration und tatsächlich zugewiesene Restbudgets bleiben in den
Berichten erhalten; das Format des enthaltenen Law-Archivs ändert sich nicht.

## Kreuzvalidierung und Kandidatenbestand

```java
var validated = RegelsucheDiscovery.validateConfiguredEquations(
        x, y, configuration,
        RepeatedEquationValidation.Mode.REGULARIZED);
var detailed = validated.validation();
var selected = detailed.candidates().get(detailed.selectedIndex() - 1);
```

`Mode.SYMBOLIC`, `LINEAR`, `STABLE` und `REGULARIZED` entsprechen den bisherigen
CLI-Auswahlen `cv_symbolic`, `cv`, `cv_stable`, `cv_regularized`. Jeder der sechs
Folds und die abschließende Suche erhält neue Provider und den vollständigen
deklarierten Rahmen. Das ist eine Grenze je Suche, insgesamt höchstens sieben
solche Suchbudgets. Die kumulative `ConfiguredEquationSearch.Session` für aktive
Experimente behält dagegen ihren bestehenden Vertrag über mehrere Refits.

`RepeatedEquationValidation.Result` behält seine Record-Form und seine Felder.
`DetailedResult` hält zusätzlich den vollständigen abschließenden symbolischen
Suchbestand und anschließend die verfügbaren aktivierten Referenzfits in der
Reihenfolge `linear`, `ridge`, `interaction`, `quadratic`. Nicht erzeugbare
Familien bekommen keinen künstlichen Eintrag. Verfügbare abschließende Refits
bleiben auch dann sichtbar, wenn ihre Auswahlregel im Fold- oder Stabilitätstest
ausgeschieden ist. Kein Fold-Modell gelangt in den finalen Export.

Der ausgewählte Referenzfit hat wie bisher symbolischen Rang und Kandidatenzahl
null. Sein **Poolindex** ist davon getrennt und einsbasiert. Der Export enthält
für jeden Eintrag Herkunft und tatsächlichen symbolischen Rang; Referenzen
haben Rang null. Für den Export findet kein zusätzlicher Fit statt.

## CLI und Python

```text
--provider projected-response,additive-knots --selection cv --export-candidates true
--provider-config <kanonische-v1-oder-v2-Konfiguration>
```

```python
est = RegelsucheRegressor(
    provider="portfolio", selection="cv_regularized", export_candidates=True,
    max_time=45,
).fit(X, y)
pool = candidates(est, X)
selected = pool[est.selected_pool_index_ - 1]
identity = est.provider_configuration_
```

`provider_config=identity` transportiert eine vollständige Konfiguration anstelle
eines Namens. `provider` muss dann bei `none` bleiben. Die Parameter sind mit
`sklearn.clone` kompatibel. Ein neuer Fit löscht vorherige Modelle, Kandidaten
und Provider-/CV-Diagnosen, auch wenn der neue Fit scheitert. `max_time` gilt für
den gesamten Adapter-Fit einschließlich aller CV-Aufrufe und des Exports.

Im CV-Drahtformat ergänzen `POOL_SIZE`, `POOL_SELECTED_INDEX`,
`POOL_SYMBOLIC_COUNT`, `POOL_SOURCE_i` und `POOL_SYMBOLIC_RANK_i` die bisherigen
skalaren Felder. `CANDIDATE_i` enthält weiterhin den Ausdruck. Providerberichte
besitzen eindeutige Indizes, Foldberichte Präfixe `CV_SEARCH_i_`; doppelte skalare
Schlüssel bleiben ein Fehler. Der Python-Adapter überprüft vollständige
Nummerierung, Provenienz und ausgewählte Formel, bevor er Fitted-State setzt.

Der srbf-Worker verwendet dieselbe Brücke und bewahrt bestätigte Konfiguration,
Arbeitsdiagnostik, SDK-Rang und Poolindex. Externe Prüfpunkte und Katalogmetadaten
beeinflussen den Fit weiterhin nicht. Diese Integrationsverträge belegen keinen
neuen Wettbewerbsrang oder allgemeinen Qualitätsgewinn.

### Adaptive Verteilung zwischen Zweigsuchen

`--provider adaptive-branches` kombiniert eine kurze Suche nach transformierten Paaren
mit rekursiven Zweigen und verschobenen Faktoren. Im [Vergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/adaptive-20261221/README.md)
ersetzt der Eintrag die beiden letzten Anbieter `recursive-branches,shifted-factors`.
Die übrigen Anbieter und die globale Budgetverteilung bleiben unverändert.

### Nenner und Extrapolation

`--provider recursive-denominator` erzeugt Quotienten mit rekursiven Nennertermen.
Im [Vergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/extrapolation-20261221/README.md) steht diese Quelle vor
`adaptive-branches`. Die optionale Java-Auswertung
`ExtrapolationAudit.assess(result, x, y)` verarbeitet die ursprünglichen ungegliederten
Trainingsdaten in derselben Reihenfolge. Sie gibt Alternativen und Diagnosen zurück.
Der Aufrufer entscheidet, welche Auswahl er verwendet. Die Diagnose beansprucht
zusätzliche Arbeit außerhalb der Suchfrist. Die Standardauswahl bleibt unverändert.

### Rekursive Suche mit Umkehrschritten

`--provider inverse-tree` sucht auf mindestens 24 Fitzeilen mit bis zu acht Eingabespalten.
Aus 16 verteilten Fitzeilen entstehen bis zu zwei Umkehrschritte und zwei rekursiv transformierte Koordinaten.
Die Suche prüft quadratische Modelle in diesen Koordinaten in mehreren äquivalenten Schreibweisen.
Sie liefert höchstens einen Kandidaten nach Vorwärtsprüfung auf allen Fitzeilen und Bereichsproben.
Das Limit von vier Millionen Erzeugungseinheiten zählt gegen die gemeinsame Zuteilung.
Die Standardauswahl bleibt unverändert. Siehe [Versuchsaufbau](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/inverse-tree-20261221/README.md).

### Adaptive Inverssuche

`--provider adaptive-inverse` nutzt 24 Anpassungszeilen und bis zu sechs Eingabespalten.
Die Suche prüft affine Phasen mit verschiedenen Umkehrzweigen sowie unbekannte Summanden
und Faktoren in Kombination mit äußeren Funktionen. Der Zwischenspeicher gilt für genau
einen Aufruf. Der Anbieter erhält bis zu drei Millionen Einheiten aus dem gemeinsamen
Budget und liefert höchstens einen Vorschlag. Auch angenäherte Lösungen sind möglich.
Die Standardauswahl bleibt unverändert. Siehe [Paarvergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/adaptive-inverse-20261221/README.md).

### Gemeinsame Blockgleichungen

`--provider joint-blocks` erprobt Quotienten, Produkte und tanh eines Quotienten
zweier unbekannter affiner Teilbäume. Der CLI-Anbieter nutzt die feste Reihenfolge.
Für eine gelernte Reihenfolge nimmt `new JointBlockCandidates(sources)` je unabhängiger
Quellaufgabe eine mit `learn(fitting, check)` geprüfte Regel entgegen. Das Budget
beträgt bis zu 2,4 Millionen Erzeugungseinheiten pro Zielaufgabe. Das separate Lernen
ist zusätzlich zu bilanzieren. Mit `.withGenerationLimit(120_000)` lässt sich für
einen frühen Aufruf eine kleinere Obergrenze festlegen. `FamilyShortlist.from(result)` arbeitet nach der Suche
auf der vorhandenen Rangliste. Siehe [Paarvergleich](../research/joint-grammar-20261221/README.md).

### Optionale Phasen- und Bruchsuche

`--provider phase-blocks` prüft mehrere Kosinus-Umkehrzweige und Produkte
zweier affiner Faktoren über einem dritten affinen Term. Die Prüfung aller
Anpassungspunkte setzt nahezu rauschfreie Daten voraus. Die Obergrenze von
240.000 Generierungseinheiten gilt innerhalb des gemeinsamen Budgets.
