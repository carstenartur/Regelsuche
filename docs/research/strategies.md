# Strategien für Suche, Lernen und Rechenpläne

Dieser Index hält Hypothesen, Befunde und Entscheidungen aus der Entwicklung
fest. Die Versuchsdokumente enthalten Protokoll, Auswertung und Rohdaten.
Die Codeverweise führen zum aktuellen Checkout. Commit-Links halten
historische Berichte und Rohdaten unverändert auffindbar. Den Quellstand
eines Versuchs nennt sein Protokoll. Das [wissenschaftliche Manuskript](../../paper/README.md)
führt die belegten Aussagen und ihre Reproduktion.

Für die Aufrufpfade in Java, Workbench und SDK gibt es einen eigenen Abschnitt
in der [Architekturübersicht](../architecture.md#suche-lernen-und-geprüfte-rechenpläne).

Der **Umsetzungsstand** beschreibt, wo eine Strategie ausführbar ist. Der
**Befund** beschreibt die Wirkung im genannten Versuch und unter dessen
Bedingungen. Beide Angaben bei einer Änderung im selben PR aktualisieren.
Bei wiederaufgenommenen Strategien bleiben frühere Befunde über ihre
Versuchslinks auffindbar. Die [Pflegeanleitung](../documentation-conventions.md#codeverweise-im-strategien-index)
erklärt, wie sich die Zeilenverweise neu erzeugen lassen.

## Aktueller Arbeitsumfang

Stand: **15.12.2026**. Die allgemeinen Ausbauaufträge
[#661](https://github.com/carstenartur/Regelsuche/issues/661),
[#662](https://github.com/carstenartur/Regelsuche/issues/662),
[#748](https://github.com/carstenartur/Regelsuche/issues/748),
[#750](https://github.com/carstenartur/Regelsuche/issues/750),
[#874](https://github.com/carstenartur/Regelsuche/issues/874),
[#1020](https://github.com/carstenartur/Regelsuche/issues/1020) und
[#1066](https://github.com/carstenartur/Regelsuche/issues/1066) werden nicht
weitergeführt. Die implementierten begrenzten Fähigkeiten bleiben verfügbar;
weitergehende, bisher unerfüllte Kriterien gelten dadurch nicht als erfüllt.

Die [begrenzte Verbraucherprüfung zu #750](https://github.com/carstenartur/Regelsuche/issues/750#issuecomment-7751452901)
fand keinen fehlenden Anschluss: Das R2-Rewrite-Szenario, der exakte
Sharing-Auswerter und der lineare Produktlöser rufen ihre Verbraucher bereits
auf. Der erneut ausgeführte [FPBench-Varianzfall](external-sharing-v1/results.md)
liefert in allen drei Armen dieselben vier exakten Ergebnisse: Sharing benötigt
14 statt 18 Rechenoperationen des expandierten Baums, vollständiges CSE ebenfalls
14. Das Original besitzt die Mittelwertbindung bereits. Ohne zusätzlich
benannten Produktbedarf folgt daraus kein Auftrag für einen allgemeinen
Bridge-Adapter.

Die nächste Arbeit richtet sich nach konkreten Problemen und ausführbaren
Anwendungsfällen:

| Issue | Aktiver Umfang |
| --- | --- |
| [#696](https://github.com/carstenartur/Regelsuche/issues/696) | Einen reproduzierten Suchengpass messen und unter vergleichbaren Arbeitsgrenzen beheben. |
| [#669](https://github.com/carstenartur/Regelsuche/issues/669) | Radar-Auswahl zugänglich machen ([#1733](https://github.com/carstenartur/Regelsuche/pull/1733)), Proof-Artefakte der gewählten Auswahl zuordnen ([#1735](https://github.com/carstenartur/Regelsuche/pull/1735)) und den integrierten unterstützten Cockpit-Ablauf prüfen. |
| [#749](https://github.com/carstenartur/Regelsuche/issues/749) | Aktive Tests und Routinepfade von Gradle-Dateien lösen; überholte Build-Dateien nach bestätigter Maven-Parität entfernen. |

Zusätzliche Produkt- oder Domänenadapter benötigen einen benannten Verbraucher
und einen eigenen begrenzten Auftrag. Unabhängige Python-Referenzen im Container
bleiben fachliche Gegenprüfungen; sie begründen keinen pauschalen Auftrag zur
Migration nach Java.

Weitere Arena-, E-Graph-, Polynom- oder Beweiserweiterungen werden aus solchen
Fällen abgeleitet. Historische Protokolle und Teilberichte behalten ihre
damaligen Ziele und Befunde. Ihre Verweise auf die beendeten Sammelaufträge
beschreiben die Herkunft; sie begründen keinen weiteren allgemeinen Ausbau.

## Invertierte Residuen und zusammengesetzte Konstanten

- **Hypothese.** Kleine Restfehler können einen systematischen Zusammenhang mit einer ausgelassenen Eingabe zeigen. Kurze Konstantenausdrücke können gerundete Koeffizienten ersetzen.
- **Umsetzungsstand.** Zwei zusätzliche Stufen im Profil `SYMBOLIC_REGRESSION` prüfen Vorschläge getrennt von der Anpassung. Die Automatik berücksichtigt die verbleibende Zeit. Exakte Interpolation auf ganzzahligen Daten verkürzt die Polynomprüfung.
- **Befund.** In der [gepaarten Auswertung](inverse-refinement-20261229/README.md) gelangen mit einer gemeinsamen CPU-Sekunde zwei zusätzliche Treffer pro Reihe ohne Verlust. Bei den individuellen Grenzen schwanken die Ergebnisse. Nach der Speicheroptimierung gewannen wir zwei, zwei und einen Treffer und verloren je einen. Die beiden untersuchten Polynome brauchten im Median 19 % und 16 % weniger CPU-Zeit. [Messwerte und Prüfweg](inverse-refinement-20261229/README.md#messwerte-und-prüfweg)
- **Folgerung.** Die neuen Stufen bleiben im Standardprofil ausgeschaltet. Stark verrauschte Restfehler rechtfertigen keine Ersetzung.

- [`InverseResidual.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseResidual.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseResidual.java | final class InverseResidual { -->
- [`CompositeConstants.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositeConstants.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositeConstants.java | final class CompositeConstants { -->
- [`IntegralInterpolation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IntegralInterpolation.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IntegralInterpolation.java | final class IntegralInterpolation { -->
- [`FormulaFamily.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaFamily.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaFamily.java | public record FormulaFamily(ScientificFormula representative, List<ScientificFormula> forms) { -->
- [`RefinementPolicy.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementPolicy.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementPolicy.java | final class RefinementPolicy { -->
- [`InverseResidualTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseResidualTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseResidualTest.java | class InverseResidualTest { -->
- [`CompositeConstantsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositeConstantsTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositeConstantsTest.java | class CompositeConstantsTest { -->
- [`RefinementPolicyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RefinementPolicyTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RefinementPolicyTest.java | class RefinementPolicyTest { -->
- [`RefinementRepresentationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RefinementRepresentationTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RefinementRepresentationTest.java | class RefinementRepresentationTest { -->

## Automatische Auswahl und Kosten der Nachbearbeitung

- **Hypothese.** Der Ausdrucksbaum und die Fehler auf den Anpassungsdaten erlauben es, ungeeignete Verfahren früh auszulassen. Kurze Brüche können zusätzliche symbolische Treffer liefern.
- **Umsetzungsstand.** Die Automatik entscheidet je Baum. Das Suchergebnis enthält CPU-Zeit, Kandidatenzahlen und den Beitrag zur Auswahl. Der Standard prüft gemeinsame Skalierung, symbolische Konstanten und rationale Koeffizienten.
- **Befund.** Bei gleicher Obergrenze von einer CPU-Sekunde und derselben Bereichszusage gewann die symbolische Regression in jeder der drei gespeicherten Reihen 20 Aufgaben ohne Verlust, davon 18 aus den 1.111 historischen Fehlern. Das interne Blindpanel blieb unverändert. Der [Messbericht](adaptive-refinement-20261229/README.md) trennt gemeinsame Budgets, individuelle Zeitgrenzen und die Kontrollen zur Formelschreibweise.
- **Folgerung.** Die reelle Normalisierung bleibt in den beiden regulären Profilen ausgeschaltet. Die nächste Prüfung sollte die zwölf Fälle mit messbarem Einfluss ausgelassener Variablen isolieren.

- [`RefinementPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementPlan.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementPlan.java | record RefinementPlan(Set<SearchCapability> enabled, Map<SearchCapability, String> skipped) { -->
- [`SearchCosts.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchCosts.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchCosts.java | public final class SearchCosts implements AutoCloseable { -->
- [`RationalRefinement.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RationalRefinement.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RationalRefinement.java | final class RationalRefinement { -->
- [`RealFormulaNormalization.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RealFormulaNormalization.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RealFormulaNormalization.java | public final class RealFormulaNormalization { -->
- [`AdaptiveRefinementTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveRefinementTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveRefinementTest.java | class AdaptiveRefinementTest { -->
- [`SearchCostsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchCostsTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchCostsTest.java | class SearchCostsTest { -->
- [`RealFormulaNormalizationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RealFormulaNormalizationTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RealFormulaNormalizationTest.java | class RealFormulaNormalizationTest { -->

## Gemeinsame Profile der wissenschaftlichen Formelsuche

- **Hypothese.** Mit derselben Auswahl und denselben Bereichszusagen liefern Profil und explizite Verfahrensauswahl auf gespeicherten Formeln dieselben Ergebnisse wie die bisherige eingeschränkte Regel.
- **Umsetzungsstand.** Der [Katalog](scientific-capabilities.md) verbindet Profile, einzelne Verfahren, Datenvoraussetzungen, Budget, Diagnose und Nachbearbeitung in Java. SDK, CLI und Workbench nutzen dieselbe Auswahl.
- **Befund.** Beide Zugänge reproduzierten alle 33.456 gespeicherten Zeilen aus drei Messreihen. Bei unveränderter Bereichszusage gab es keine Gewinne und keine Verluste. Ohne die Zusage entfielen die vier Gewinne der Logarithmusregel je ERBench-Lauf. [Vergleich und kleine unabhängige Suchen](search-architecture-20261229/README.md).
- **Folgerung.** Die positive reelle Domäne bleibt eine ausdrückliche Angabe. Der gespeicherte Vergleich belegt die Nachbearbeitung. Die Messung einer vollständigen Neusuche unter gleichem CPU-Budget bleibt davon getrennt.

- [`ScientificSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java | public final class ScientificSearch { -->
- [`SearchCapability.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchCapability.java#L6) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchCapability.java | public enum SearchCapability { -->
- [`SearchRegistry.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchRegistry.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchRegistry.java | final class SearchRegistry { -->
- [`RefinementArchive.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementArchive.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementArchive.java | final class RefinementArchive { -->
- [`FormulaRefinement.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaRefinement.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaRefinement.java | public final class FormulaRefinement { -->
- [`ScientificSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificSearchTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificSearchTest.java | class ScientificSearchTest { -->
- [`FormulaRefinementTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaRefinementTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaRefinementTest.java | class FormulaRefinementTest { -->

## Inselstrategie und Validierung bei wiederholten Zielwerten

- **Hypothese.** Eine sortierte Elternliste, ein wiederverwendeter Vorhersagevektor und das Verwerfen aussichtsloser Bewertungen reduzieren den Aufwand. Wenige verschiedene Zielwerte liefern kaum Evidenz für eine komplexere Umschreibung.
- **Umsetzungsstand.** IslandSearch verwirft Eltern, deren Teilfehler bereits die Aufnahmeschwelle erreicht. ValidationGuidedSearch akzeptiert bei einem maximalen skalierten Fehler bis 1e-10 und weniger als acht Zielwerten nur Normalisierungen mit weniger Operationen. Die Schwelle ist eine Heuristik.
- **Befund.** Bei zehn festen Runden ergaben beide Fassungen dieselben Vorschläge für 10.000 ERBench-Aufgaben und 1.152 interne Kontrollfälle. Die Suchfenster auf ERBench benötigten 45,55 und 44,33 CPU-Sekunden. Im isolierten Vergleich mit der ersten [Weglassprobe](search-stages-20261227/er-ablation.csv) unterdrückte die engere Regel 51 Normalisierungen. 26 Exporte änderten sich. Zwei symbolische Treffer kamen hinzu, keiner ging verloren. Numerische Treffer und Extremfehler blieben bei 4.510 und 503. Im Kontrollpanel änderte sich kein Export.
- **Folgerung.** Beide Treffer betreffen rauschfreie Daten. Der isolierte Vergleich verwendet gespeicherte Folgestufen und belegt keinen stabilen Vorteil bei identischem CPU-Verbrauch. Eine pauschale Sperre der Verfeinerung bei wenigen Zielwerten verwerfen.

## Ergänzende Suchstufen für symbolische Rekonstruktion

- **Hypothese.** Eine aus separat gelösten Aufgaben gelernte Reihenfolge und die Rekonstruktion aus Differenzen und lokalen Ableitungen können zusätzliche Formeln innerhalb desselben CPU-Limits finden.
- **Umsetzungsstand.** Optionale Java-Bausteine für Fortsetzung an Stufengrenzen, gemeinsame Parameterschätzung, regionale Separierbarkeit und sechs Suchpfade. Die Vergleichssteuerung bleibt experimentell.
- **Befund.** Gegen die bisherige Validierung im Restbudget wurden in drei lokalen Durchgängen fünf bis sechs zusätzliche symbolische Treffer auf 10.000 ERBench-Aufgaben und 30 bis 36 auf 1.152 internen Blindaufgaben gemessen. Keine paarweisen symbolischen Verluste. Die Simulation gleicher tatsächlicher Einzelzeit ergibt auf ERBench nur null bis einen zusätzlichen Treffer.
- **Folgerung.** Keine pauschale Aktivierung. Zuerst selektive Vorauswahl und ein während der Suche durchgesetztes identisches Einzelbudget prüfen. [Versuchsbericht und aggregierte Messungen](search-stages-20261227/README.md).

- [`StageLedger.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StageLedger.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StageLedger.java | public final class StageLedger<T> { -->
- [`LearnedSearchPolicy.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LearnedSearchPolicy.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LearnedSearchPolicy.java | public final class LearnedSearchPolicy { -->
- [`JointTreeFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointTreeFit.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointTreeFit.java | public final class JointTreeFit { -->
- [`RegionalLaws.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RegionalLaws.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RegionalLaws.java | public final class RegionalLaws { -->
- [`StageLedgerTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StageLedgerTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StageLedgerTest.java | class StageLedgerTest { -->

## Symbolische Nachbearbeitung gelernter Konstanten

- **Hypothese.** Eine kurze exakte Darstellung von Koeffizienten kann numerisch richtige Ausdrücke symbolisch rekonstruieren.
- **Umsetzungsstand.** Optionale Wörterbuchsuche, Umformung unter Definitionsbereichsbedingungen, Kandidatenprüfung und getrennte Analyse ausgelassener Variablen.
- **Befund.** In drei archivierten Läufen auf je 10000 Aufgaben kamen dieselben neun symbolischen Treffer ohne paarweise Verluste hinzu. Auf dem früheren Blindpanel blieb die Wertung gleich. [Verfahren und Grenzen](constant-refinement-20261228/README.md).
- **Folgerung.** Die konservative Variante separat weiterprüfen. Die weitergehenden Umformungen bleiben explorativ.

- [`ConstantDictionary.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConstantDictionary.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConstantDictionary.java | final class ConstantDictionary { -->
- [`SymbolicRefinement.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SymbolicRefinement.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SymbolicRefinement.java | public final class SymbolicRefinement { -->
- [`OmittedInputAudit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OmittedInputAudit.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OmittedInputAudit.java | public final class OmittedInputAudit { -->
- [`SymbolicRefinementTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SymbolicRefinementTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SymbolicRefinementTest.java | class SymbolicRefinementTest { -->

## Gemeinsame Skalierung und Logarithmen in gespeicherten Formeln

- **Hypothese.** Gemeinsame Koeffizienten und kürzere Logarithmusdarstellungen können numerisch passende Formeln symbolisch erkennbar machen.
- **Umsetzungsstand.** Optionale Nachbearbeitung mit getrennten Vorschlägen und Diagnosen. Der Aufrufer legt den zulässigen Definitionsbereich fest.
- **Befund.** Die breite Variante verliert 578 bisherige ERBench-Treffer je Lauf. Beschränkt auf gemeinsame Skalierung und vorhandene Kehrwerte gewinnt das Verfahren in drei gespeicherten Läufen je sieben Treffer ohne Verluste. Sechs davon gehören zu den 20 Kandidaten. [Vergleich und Grenzen](recovery-20261229/README.md).
- **Folgerung.** Keine pauschale Logarithmusumformung aktivieren. Die eingeschränkte Variante bei gesicherten positiven reellen Argumenten auf unabhängigen Familien prüfen.

- [`RecoveryAlternatives.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryAlternatives.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryAlternatives.java | public final class RecoveryAlternatives { -->
- [`RecoveryDiagnostics.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnostics.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnostics.java | public final class RecoveryDiagnostics { -->
- [`RecoveryDiagnosticsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnosticsTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecoveryDiagnosticsTest.java | class RecoveryDiagnosticsTest { -->

## Verteilung der Suchzeit bei symbolischer Rekonstruktion

- **Hypothese.** Wenn ausreichend verschiedene Messpunkte vorliegen, kann die Suche das CPU-Budget der Inselstrategie für eine genauere Formel verwenden, ohne bisherige Lösungen zu verlieren.
- **Umsetzungsstand.** Optionale Java-Klassen entscheiden über die Inselstufe, prüfen archivierte Kandidaten und erproben eine schwache Oszillatorgleichung, Potenzen und konkurrierende Teilbäume. Eine Schutzregel prüft die Trainingsfehler der ausgewählten Formeln. Die Versuchssteuerung misst die Thread-CPU-Zeit je Aufgabe und untersucht die Einzelbeiträge durch Weglassen.
- **Befund.** In der Vorserie kamen gegenüber der frischen Kontrolle vier symbolische ERBench-Treffer je Durchgang hinzu. Auf den Blindaufgaben ging einmal ein bisheriger Treffer verloren. Der [Messbericht](search-windows-20261227/README.md) trennt diese Beobachtung von der Kontrollserie mit vorab festgelegter Schutzregel.
- **Folgerung.** Die Erweiterungen bleiben optional. Die lokale Messung mit kooperativen Fristen und gemeinsam ausgeführten Teilschritten belegt keine identische Gesamtlaufzeit eigenständiger Prozesse.

- [`BudgetedReconstruction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BudgetedReconstruction.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BudgetedReconstruction.java | public final class BudgetedReconstruction { -->
- [`IncumbentGuard.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IncumbentGuard.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IncumbentGuard.java | public final class IncumbentGuard { -->
- [`RecoveryWindow.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryWindow.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecoveryWindow.java | public final class RecoveryWindow { -->
- [`IncumbentGuardTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/IncumbentGuardTest.java#L6) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/IncumbentGuardTest.java | class IncumbentGuardTest { -->
- [`RecoveryWindowTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecoveryWindowTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecoveryWindowTest.java | class RecoveryWindowTest { -->

## Abgeschlossene Formelkandidaten unter einer kooperativen Laufzeitgrenze erhalten

- **Hypothese.** Eine ausdrücklich gewählte Laufzeitgrenze vor dem externen Prozesslimit kann bereits gefundene Formeln erhalten, wenn die vollständige gewöhnliche Kandidatenpalette zu lange dauert. Das bisherige adaptive Budget begrenzt nur zusätzliche Arbeit und löst diese Aufgabe nicht.
- **Umsetzungsstand.** Ein eigener aufrufbezogener Deadline-Wert steuert Familiengrenzen sowie das gemeinsame Provider-/Fittingbudget. Discovery, SDK, CLI und Python reichen denselben Wert durch; alle CV-Folds teilen ihn. Fertige Kandidaten behalten beide Holdoutprüfungen, Abbruch und geprüfter Mittelwert-Fallback sind sichtbar. Der bisherige vollständige Standardlauf und das harte Python-Prozesslimit bleiben erhalten.
- **Befund.** Die [abgegrenzte Prüfung](search-deadline-20261212/README.md) besteht mit 34 Java- sowie 63 Python-Tests und 22 Subtests. Drei synthetische Vollsuchen behalten ihre Portfolio-Fingerprints. Auf zwei konstruierten Fällen mit acht Eingaben und 1.024 Zeilen beendet ein ausdrückliches 1.000-ms-Budget die Suche nach 1,138 beziehungsweise 1,261 Sekunden und erhält die bisherige approximative beziehungsweise exakte Vorhersage. Die vollständigen Vergleichsläufe brauchen 3,796 und 4,108 Sekunden. Kein historischer ERBench-Fall wurde erneut gewertet.
- **Folgerung.** Die neue Option behebt die fehlende kooperative Rückgabe fertiger Kandidaten, beschleunigt aber nicht dieselbe vollständige Arbeit. Laufende Familien, Callbacks und Schlussprüfung können die Zulage überschreiten; ein externer Wächter bleibt nötig. Weniger Sucharbeit kann gute spätere Kandidaten verlieren. Der Ursprung der historischen 45-Sekunden-Ausfälle und ein zusätzlicher Wettbewerbserfolg sind damit nicht nachgewiesen; `NOT_QUALIFIED` bleibt bestehen.

- **Taildiagnose.** Der [vorab festgelegte Vergleich zweier gespeicherter Timeoutfälle](erbench/tail-timeout-diagnosis-20261212/RESULTS.md) verwendet nur Trainingsinputs, den aktuellen vollständigen Modus und 30 Sekunden kooperative Zulage bei unverändertem 45-Sekunden-Prozesslimit. Vier erste Exportfehler durch fehlende Harness-Abhängigkeiten bleiben separat erhalten. Nach vollständigem synthetischem Codec-Preflight und neuer Vorabdeklaration bestehen alle vier Such-/Export-/Rückprüfungsprozesse in 2,525–3,077 Sekunden. Je Fall bleiben alle 327 beziehungsweise 437 Kandidaten und Trainingsvorhersage-Fingerprints gleich. Die 30-Sekunden-Grenze wird nie erreicht: keine beobachtete Rettung, kein reproduzierter Tail unter diesen isolierten Bedingungen und keine Erklärung der historischen Ausfälle.

- [`EquationSearchDeadline.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchDeadline.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchDeadline.java | public final class EquationSearchDeadline { -->
- [`EquationSearchDeadlineTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/EquationSearchDeadlineTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/EquationSearchDeadlineTest.java | class EquationSearchDeadlineTest { -->

## Gemeinsamen Abbruch und Verbraucherfähigkeiten an den Ausführungsgrenzen durchreichen

- **Hypothese.** Ein gemeinsamer Abbruchwert und ausdrückliche Verbraucherfähigkeiten können verhindern, dass Adapter nach einem erkannten Stopp weitere Arbeit beginnen oder einen darstellbaren Ausdruck als Gleichwertigkeitsnachweis behandeln. Dies ist eine Vertragshypothese, keine zusätzliche Suchstrategie.
- **Umsetzungsstand.** `EquationSearchDeadline` erkennt auch ohne Zeitlimit Unterbrechung und ausdrücklichen Abbruch. Provider-Generierung, Feedback, konfigurierter HTTP-Transport, optionale Schlussvergleiche und aktive Messgrenzen erhalten dieselbe Zulage. Fertige Fits behalten beide unabhängigen Holdouts; CLI und Python erhalten den Stoppgrund. `EquationModel.capabilities()` unterscheidet strukturierte Familienformel, begrenzte Archivformel, nativen Prädiktor und geordneten Ausdruck. Ein optionaler ausdrücklich benannter Python-Verbrauchercheck hält Fehler und nicht endliche Werte fest; ohne ihn bleibt Verbraucheräquivalenz `NOT_CHECKED`.
- **Befund.** Die [Implementierungskontrollen mit Quellbundle und allen Laufprotokollen](execution-contract-20261213/README.md) reproduzieren am Ausgangsstand zwei Kernfehler und am unveränderten aktiven Messloop einen weiteren Messaufruf nach bereits erkanntem Abbruch. Nach der Korrektur bestehen 103 unterschiedliche Java- und 94 Python-Tests. Eine deterministische TIME_LIMIT-Grenze unmittelbar vor optionalem Feedback erhält den fertigen Kandidaten, seine Vorhersagebits, beide Holdoutwerte und nativen Transport bei null Feedback-Aufrufen. Ein konstruierter äußerer Exponentialausdruck zeigt weiterhin drei Endlichkeitswechsel im tatsächlichen SymPy-/NumPy-Verbraucher, obwohl die geordnete Ausgabe übereinstimmt; die neue Diagnose hält diesen Unterschied sichtbar. Drei OS-beendete Maven-Läufe und der anfänglich fehlende Python-Modulalias bleiben getrennt erhalten.
- **Nachprüfung des Verbrauchervertrags.** Die [erste Reviewkorrektur](execution-contract-complex-consumer-20261213/README.md) reproduziert 30 fälschlich erfolgreiche komplexe Verbraucherfälle und besteht danach mit 128 Python-Tests. Die erneute Prüfung findet einen weiteren Bypass über verschachtelte Objektarrays. Die [separate Folgekorrektur](execution-contract-object-consumer-20261213/README.md) beschränkt Objektarray-Einträge auf reelle numerische Skalare, lehnt verschachtelte und zyklische Container ohne rekursive Suche ab und behandelt jede NumPy-`ComplexWarning` des Verbrauchers oder der Konvertierung als Fehler. Reelle Skalare, Brüche, Dezimalwerte und nichtendliche reelle Werte behalten ihre Vergleichssemantik. Der neue, separat quellgebundene Lauf besteht mit 158 Python-Tests einschließlich dreier Zykluskontrollen. Beide früheren Quellbindungen und Testprotokolle bleiben unverändert erhalten.
- **Folgerung.** Konkrete Implementierungsgrenzen sind korrigiert, ohne Modellarithmetik, Fehlermaße, Schwellen, Splits oder Nenner umzuschreiben. Laufende Familien, nicht kooperierende Callbacks und verpflichtende Abschlussvalidierung bleiben außerhalb einer harten Zeitgarantie. Kein historischer ERBench-Fall wurde erneut gewertet; allgemeine Laufzeitverbesserung, zusätzliche Wettbewerbserfolge oder eine Qualifikation des neuen Heads sind nicht belegt. `joint`/`parsimonious` und `NOT_QUALIFIED` bleiben unverändert.

- [`EquationModelCapabilities.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationModelCapabilities.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationModelCapabilities.java | public record EquationModelCapabilities(Optional<ScientificFormula> structuredFormula, -->
- [`EquationModelCapabilitiesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/EquationModelCapabilitiesTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/EquationModelCapabilitiesTest.java | class EquationModelCapabilitiesTest { -->
- [`regressor.py`](../../research/srbench/experiment/methods/regelsuche/regressor.py#L326) <!-- strategy-code: research/srbench/experiment/methods/regelsuche/regressor.py | def audit_native_export(self, X, *, consumer=None, consumer_name=None): -->
- [`test_native_export.py`](../../research/srbench/test_native_export.py#L246) <!-- strategy-code: research/srbench/test_native_export.py | def test_nested_array_consumer_predictions_are_rejected_before_float_coercion(monkeypatch, imaginary, shape): -->
- [`test_native_export.py`](../../research/srbench/test_native_export.py#L289) <!-- strategy-code: research/srbench/test_native_export.py | def test_cyclic_object_consumer_elements_are_rejected_without_recursive_validation(monkeypatch, cycle): -->
- [`test_native_export.py`](../../research/srbench/test_native_export.py#L309) <!-- strategy-code: research/srbench/test_native_export.py | def test_lossy_consumer_warning_becomes_failure_even_when_caller_ignores_it(monkeypatch): -->
- [`test_native_export.py`](../../research/srbench/test_native_export.py#L334) <!-- strategy-code: research/srbench/test_native_export.py | def test_supported_numeric_object_consumer_predictions_retain_their_comparison(monkeypatch, values, compared_finite): -->

## Numerische Formelkondition als begrenzte optionale Diagnose

- **Hypothese.** Ein EIC-inspiriertes Modell unabhängiger lokaler Baumstörungen kann empfindliche innere Operationen erkennen, die Fitfehler und Ausdruckslänge nicht erklären. Ob seine Verwendung die Modellwahl verbessert, bleibt eine eigene Hypothese.
- **Umsetzungsstand.** `ScientificFormulaConditioning` verwendet den tatsächlich ausgeführten nativen Trace und einen begrenzten Postorderplan. Knoten- und Stichprobengrenzen gelten vor der Auswertung; Varianzen werden im Lograum akkumuliert. Guards, Spezialoperationen, opaque Quellen und singuläre oder nicht endliche Zwischenwerte ergeben ausdrücklich `UNKNOWN` ohne partiellen Score. Die freiwillige Kern-API erhält ausschließlich Eingaben und ändert weder Vorhersage noch Standardranking. Wiederholte Baumvorkommnisse werden unabhängig behandelt; korrelierte DAG-Fehler sind nicht modelliert.
- **Befund.** Die [konstruierte Prüfung mit Rohdaten](conditioning-diagnostic-20261212/README.md) besteht mit 22 gezielten Java-Tests, darunter zehn neue Diagnosekontrollen, ohne Fehler oder Auslassung. Unabhängig konstruierte äquivalente Auslöschungs-, `log1p`- und Exponential-/Logarithmuspaare sowie analytische Einzeloperationsvarianzen bestätigen den Diagnosevertrag. Überlauf der Varianzakkumulation wird im Lograum vermieden. Eine einzelne warme Kostenbeobachtung benötigt 0,063–0,389 ms für je 128 Eingaben; die Kosten liegen hier deutlich über reiner Vorhersage und sind kein allgemeiner Laufzeitbeleg.
- **Folgerung.** Die numerische Struktur lässt sich zusätzlich untersuchen, ohne eine Formel allein wegen eines großen oder unbekannten Scores auszusortieren. Eine Verwendung zur Auswahl oder zur Verringerung von Extremfehlern erfordert neue Familien und einen Vergleich unter gleichem Gesamtzeitbudget einschließlich Diagnose. Historische Benchmarkurteile und `NOT_QUALIFIED` bleiben unverändert. Der [Primärquellenbericht](time-budget-research-20261212.md) priorisiert weitere Ansätze, ohne Literaturgewinne als Regelsuche-Ergebnisse zu übernehmen.

- [`ScientificFormulaConditioning.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConditioning.java#L27) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConditioning.java | public final class ScientificFormulaConditioning { -->
- [`ScientificFormulaConditioningTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConditioningTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConditioningTest.java | class ScientificFormulaConditioningTest { -->
- [`ScientificConditioningOverheadProbe.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificConditioningOverheadProbe.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificConditioningOverheadProbe.java | public final class ScientificConditioningOverheadProbe { -->

## Ausgeführten Prädiktor und numerisch stabilen Formelexport getrennt prüfen

- **Hypothese.** Der tatsächlich ausgeführte native Operationsbaum kann Transport und Exportdiagnose steuern. Die ausdrückliche nichtnegative Funktion `log1p(abs(x))` lässt sich mit einer stabilen reellen Identität in die vorhandene Exportgrammatik übertragen, ohne kleine positive Ergebnisse zu null zu runden.
- **Umsetzungsstand.** Die gekoppelte Wörterbuchfamilie druckt die ausgeführte `log1p`-Operation. Der Textexport verwendet nur für ein ausdrückliches `abs`-Argument die äquivalente `asinh`-Form. `ScientificExpressionExport` projiziert unterstützte reine Operationsbäume in gleicher Reihenfolge und meldet Guards, Logprodukte, fehlende Primitive und opaque Quellen ausdrücklich. Optionale CLI-/Python-Ausgabe speichert den ausgewählten nativen Prädiktor; Replay und Exportaudit erhalten keine Zielwerte und führen keinen Nachfit aus.
- **Befund.** Die [vorab protokollierte Prüfung](native-export-20261212/README.md) hält alle 4.204 konstruierten Binär64-Grenzwerte fest: Der alte Ausdruck verliert 2.044 positive Ergebnisse zu null, der korrigierte keines. Die maximale relative Abweichung zur nativen Funktion beträgt 1,602e-16; zehn unabhängige 800-stellige Dezimalkontrollen und ein SymPy-/NumPy-Verbraucher bestehen ebenfalls. 23 gezielte Java- und 52 Python-Tests sind grün; darunter 66 bitweise native CLI-Rückspielvorhersagen mit kanonisierten NaNs. Die unabhängige Review fand anschließend einen relativen Auditüberlauf auf Plattformen ohne erweiterten `longdouble`-Bereich; die Regression reproduziert den alten Fehler unter simulierter Binär64-Begrenzung, danach bestehen erneut alle 52 Python-Tests. Fehlgeschlagene beziehungsweise unvollständige Erstläufe bleiben mit ihren Ursachen oder unbekannter Ursache dokumentiert.
- **Folgerung.** Ein konkreter Kleinstargumentfehler und die CLI-/Python-Transportlücke sind behoben. Die korrigierte Schreibweise kann lexikalische Gleichstandsentscheidungen neuer Suchen verändern. Native Guards, beliebige signed-`log1p`-Argumente, äußere Symbolvereinfachung und extreme Extrapolationsfehler haben weiterhin eigene Grenzen; der historische ERBench-Status `NOT_QUALIFIED` bleibt unverändert. Transport ist kein Ersatz für die echte Autoren-Formelprüfung und kein Nachweis zusätzlicher Wettbewerbspunkte.
- **Anschlussprüfung.** Der [vollständige technische Nachlauf](erbench/native-author-followup-20261212/RESULTS.md) bindet Produktstand `68012a87` und alle 768 gespeicherten Fälle: 752 erfolgreiche Fits, 16 feste Zeitüberschreitungen, 742 bitweise bestätigte native Transporte und zehn opaque Prädiktoren. Native beziehungsweise tatsächliche Autorenprüfung erreichen 298/768 und 297/768 strenge numerische Treffer; eine Trefferentscheidung und acht Endlichkeitsmasken unterscheiden sich. Unabhängige Reviews bestätigen sämtliche Inventare und die getrennte Bilanz von beobachteten Extremen, fehlenden Vektoren und UNKNOWN. Dies schließt den fehlenden Vollnachlauf, erzeugt aber keine unabhängige Bestätigung oder Einreichungsfreigabe; `NOT_QUALIFIED` bleibt bestehen.

- [`ScientificExpressionExport.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificExpressionExport.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificExpressionExport.java | public record ScientificExpressionExport(Optional<ScientificFormula> orderedFormula, Set<Limitation> limitations) { -->
- [`ScientificExpressionExportTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificExpressionExportTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificExpressionExportTest.java | class ScientificExpressionExportTest { -->
- [`EquationPredictCli.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationPredictCli.java#L11) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationPredictCli.java | public final class EquationPredictCli { -->

## Fehlende native Familienbeschreibungen bei direkter Vorhersage ergänzen

- **Hypothese.** Typisierte Beschreibungen der bekannten separablen, profilierten Wachstums-, Faktor- und Spektralfamilien schließen Transportlücken, ohne direkte Auswerter oder algebraische Suchkeime auszutauschen.
- **Umsetzungsstand.** Fünf versiegelte familieninterne Deskriptoren bewahren die direkten Auswerter einschließlich Residualkomposition und additiver Rekalibrierung. Ein typisierter Spektralkonstruktor ergänzt eine geordnete reine Expansion. Native `EXPM1`-Operation, typisierte Spaltenbindung und konservative Exportgrenzen sind im Kern implementiert; übergroße oder opaque Beschreibungen bleiben optional. Trace-Zähler messen Replayarbeit, nicht die Arbeit optimierter Quellschleifen.
- **Befund.** Der [konstruierte Vergleich](native-coverage-20261212/README.md) gegen `64850fc5` hält bei 43 Modellen und 3.314 Vorhersagen alle bisherigen Modell-/Seed-Metadaten und Binär64-Ergebnisse gleich, bei kanonisierten NaNs; native Verfügbarkeit steigt von 0 auf 43. 56 gezielte Java- und acht Python-Tests bestehen ohne Auslassung. Der erste Baum-Auswerter verursachte im kleinen Pilot deutliche Mehrkosten und wurde verworfen. Direkte Auswerter beseitigen den systematischen mehrfachen Traversierungsaufwand im finalen Panel, behalten aber kleinere Vorhersageregressionen und messbare Metadatenkosten: reine Spektralmodellkonstruktion steigt von rund 0,24–0,25 auf 1,33–2,79 ms.
- **Folgerung.** Die belegten Mechanismen sind transportierbar; die gespeicherten zehn historischen opaque Fälle wurden nicht neu gewertet. Weder allgemeine Beschleunigung noch zusätzliche Wettbewerbspunkte oder Einreichungsfreigabe sind nachgewiesen. `EXPM1`, Guards und externe Symbolvereinfachung behalten eigene Exportgrenzen; `NOT_QUALIFIED` bleibt bestehen.

- [`ScientificNativeProgram.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificNativeProgram.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificNativeProgram.java | public final class ScientificNativeProgram implements ToDoubleFunction<double[]> { -->
- [`NativeCoverageCompletionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NativeCoverageCompletionTest.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NativeCoverageCompletionTest.java | class NativeCoverageCompletionTest { -->

## Strukturierter Polynomgewinner zwischen Suche, Archiv und inverser Rechnung

- **Hypothese.** Der vorhandene normalisierte Horner-Auswerter kann seine einmalige Koordinatenauswertung behalten und zugleich die tatsächlich ausgeführte Formel für Speicherung und symbolische Weiterrechnung offenlegen.
- **Umsetzungsstand.** Die native univariate Polynomfamilie verwendet einen typisierten Horner-Konstruktor mit kopierten Koeffizienten und unveränderter Multiply/Add-Reihenfolge. Allgemeine direkte Callbacks und darin verwendete opaque Koordinaten bleiben ohne portable Autorität. Die zentrale SDK-Fassade verbindet Ableitungsvorbereitung, exakte Darboux-Analyse und unabhängig nachgerechneten inversen Entwurf; mathematische Implementierungen bleiben im Kern.
- **Befund.** Zwei neue Kernkontrollen vergleichen 7.860 Eingaben über Grade 1–3 und fünf Normierungen bitweise beziehungsweise nach NaN-Klasse mit der ursprünglichen Horner-Arithmetik und dem wiederhergestellten Formelbaum. Der SDK-Kompositionstest entdeckt eine Quadratik, transportiert den tatsächlich ausgewählten Gewinner, bildet seine Ableitungen und akzeptiert den ratenbeschränkten Entwurf auf einem unabhängigen Raster. Die erste Prüfung belegte die vorherige Archivlücke; ein weiterer Testfehler korrigierte einen fälschlich exakt vorgegebenen Anfangszustand auf den tatsächlichen Start der gelernten Zielkurve, ohne den Initialzustandsvertrag zu lockern.
- **Folgerung.** Eine konkrete Wiederverwendungslücke ist geschlossen. Der [Gesamtbericht](three-approach-integration-20261212.md) unterscheidet diese Verbindung von zusätzlicher Erkennungsqualität oder Wettbewerbsgewinnen. Die analytische Weiterrechnung macht eine gelernte Kurve nicht zu einem exakten physikalischen Gesetz.

- [`ScientificFormula.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormula.java#L120) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormula.java | static ScientificFormula horner(ScientificFormula coordinate, double[] coefficients) { -->
- [`ResearchWorkflowCompositionTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResearchWorkflowCompositionTest.java#L33) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResearchWorkflowCompositionTest.java | class ResearchWorkflowCompositionTest { -->

## Normierungskosten bei der Auswahl univariater Polynome berücksichtigen

- **Hypothese.** Wenn numerisch gleichwertige Formeln am Fehlerboden verglichen werden, darf eine normalisierte Horner-Formel ihre tatsächlich ausgeführte Zentrierung und Skalierung nicht als kostenlose Operationen behandeln.
- **Umsetzungsstand.** Die Komplexität der bestehenden Least-Squares-Polynomfamilie zählt die direkten Operationen einschließlich einmaliger Normierung sowie die bereits gezählten `degree + 1` Koeffizienten. Bei gleichem Auswahlwert und gleicher Komplexität entscheidet ergänzend der tatsächliche Validierungsfehler vor dem Ausdrucksnamen; der nachfolgende Eintrag beschreibt diesen separat gefundenen Gleichstand. Kandidatenerzeugung, Vorhersagearithmetik, Parameterzahl, Fehlerboden, Parsimony- und ULP-/Vorzeichenschutz sowie die ausdrücklich gewählte `nmseSelection(errorFloor)` bleiben erhalten.
- **Befund.** Auf 32 konstruierten Punkten von `2*x+3` mit der vorhandenen Trainingsaufteilung wählt der unveränderte Ausgangsstand die aufwendigere normalisierte Grad-1-Formel; nach der Kostenkorrektur gewinnt die bereits vorhandene affine Formel. Ein zweiter konstruierter Fall mit verschobenen, verrauschten Fitpunkten behält den normalisierten Allpunktfit als Gewinner auf beiden getrennten sauberen Holdouts. Der gezielte JUnit-Lauf reproduziert zunächst genau den Auswahlfehler und besteht danach mit sieben Tests. Die gemeinsame fokussierte Maven-Nachprüfung mit der nachfolgenden Gleichstandskorrektur besteht mit 102 einschlägigen Tests, einschließlich des unveränderten SDK-Extrapolationsvertrags, Horner-Transport, Parsimony, ULP-/Vorzeichenschutz und optionaler Koeffizientenrückgewinnung; keine Fehler oder Auslassungen.
- **Folgerung.** Dies korrigiert die Kostenmetadaten einer vorhandenen Kandidatenfamilie. Die eingefrorene Baseline-Regression und ihre Ergebnisse bleiben ein anderer Produktstand; zusätzliche ERBench-Erfolge oder ein allgemeiner Qualitätsgewinn sind damit nicht belegt.

- [`UnivariateEquationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearch.java | final class UnivariateEquationSearch { -->
- [`UnivariateEquationSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearchTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearchTest.java | class UnivariateEquationSearchTest { -->

## Validierungspräzision vor Ausdrucksnamen bei gleichem Auswahlwert

- **Hypothese.** Bei identischem Auswahlwert und gleicher Komplexität soll der schon gemessene Validierungsfehler entscheiden, bevor die Schreibweise einer Formel den Ausschlag gibt.
- **Umsetzungsstand.** Die reguläre Rangfolge vergleicht weiterhin zuerst Auswahlwert und Komplexität, bei Gleichstand dann den größeren tatsächlichen NMSE der beiden Validierungsgruppen und zuletzt den Ausdrucksnamen. Fehlerboden, Auswahlwert, Kandidaten, Vorhersagen, Parsimony- und Koeffizientenschutz bleiben unverändert. Die getrennte Auswahl `nmseSelection(errorFloor)` behält ihre ausdrücklich vom Aufrufer gesetzte Auflösung und ihre bisherige Gleichstandsregel.
- **Befund.** Die vollständige [SDK-Prüfung auf dem Stand mit korrigierten Polynomkosten](https://github.com/carstenartur/Regelsuche/actions/runs/49884469648/job/153730524093) fand auf 80 konstruierten Punkten von `2*x+3` einen zuvor verdeckten Gleichstand. Unter 57 tatsächlich erzeugten Kandidaten gewann ein angenähertes verschobenes Potenzprodukt ausschließlich über seinen Namen gegen die vorhandene exakte affine Formel; beide hatten Kosten fünf und bitgleiche Auswahlwerte. Bei `x=15` ergab es `32.999999989629266` und verfehlte die bestehende SDK-Toleranz. Zwei neue Kernkontrollen reproduzieren die lexikalische Fehlentscheidung; weitere Kontrollen erhalten die Komplexitätspräferenz und die lexikalische Ordnung bei wirklich gleichem Validierungsfehler. Nach der Korrektur bestehen diese Kontrollen und die unveränderte SDK-Prüfung im regulären Maven-Reaktor; die gemeinsame Nachprüfung umfasst die oben genannten 102 Tests.
- **Folgerung.** Die Korrektur nutzt vorhandene unabhängige Validierungsevidenz innerhalb eines bestehenden Gleichstands. Sie erweitert weder die Suche noch eine Fehlertoleranz und belegt für sich keinen zusätzlichen ERBench-Treffer. Die eingefrorene Baseline bleibt unverändert.

- [`ModelValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java | static final Comparator<RankedEquation> ORDER = Comparator.comparingDouble(RankedEquation::selectionScore) -->
- [`ModelValidationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ModelValidationTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ModelValidationTest.java | class ModelValidationTest { -->
- [`ExtrapolationSelectionTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ExtrapolationSelectionTest.java#L17) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ExtrapolationSelectionTest.java | class ExtrapolationSelectionTest { -->

## Nativer Prädiktortransport und Quelldiagnose über das SDK

- **Hypothese.** Der vorhandene native Ausführungsvertrag lässt sich über die zentrale SDK-Fassade und vorbereitete Prädiktoren verwenden, ohne algebraische Suche oder Vorhersage umzudeuten.
- **Umsetzungsstand.** `encodeNativeProgram` und `decodeNativeProgram` delegieren an den begrenzten RNP1-Codec. `PreparedEquation` hält optional die Beschreibung der ursprünglichen Quelle und bietet `traceSource` an. Ein ausgewählter gemeinsamer Registerplan bleibt davon getrennt; unbekannte Callbacks und übergroße Beschreibungen bleiben ohne Metadaten ausführbar.
- **Befund.** Die [SDK-Prüfung](../discovery/sdk-integration-review-20261212.md#native-prädiktoren-im-sdk) besteht mit neun SDK- und zwei Codec-Tests ohne Fehler oder Auslassung. Die konstruierten Kontrollen prüfen Vorhersage- und Tracebits bei signierter Null, Unter-/Überlauf und Guards, kanonischen Transport, begrenzte Ereignisretention, opaque Fallback sowie den Unterschied zwischen Quelloperationen und ausgewähltem Registerplan. Ein anfänglich falsch großgeschriebener Operationsname in der Testkontrolle wurde korrigiert; die Auswertungsimplementierung blieb unverändert.
- **Folgerung.** Diagnose und Transport sind über den zentralen Einstieg zugänglich. Neue Suchkeime, algebraische Archiveinträge oder zusätzliche Wettbewerbsgewinne folgen daraus nicht.

- [`PreparedEquation.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/PreparedEquation.java#L58) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/PreparedEquation.java | public Optional<ScientificNativeProgram> sourceNativeProgram() { return sourceProgram; } -->
- [`NativePredictorDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/NativePredictorDiscoveryTest.java#L16) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/NativePredictorDiscoveryTest.java | class NativePredictorDiscoveryTest { -->

## Einheitliche Suchkonfiguration und vollständiger Anschluss der Provider

- **Hypothese.** Ein gemeinsamer typisierter Konfigurationswert und ein einziger aktiver Ergebnisvertrag verhindern getrennte Ausführungspfade, ohne den mathematischen Suchraum oder die Budgetvergabe zu ändern.
- **Umsetzungsstand.** `EquationSearchConfiguration` bindet Suchoptionen und `EquationProviderPlan` für Einzelsuche, Kreuzvalidierung und aktive Messplanung. Die zentrale SDK-Fassade verwendet die Discovery-Typen direkt; doppelte aktive SDK-Records und v1-spezifische Überladungen entfallen gemäß ausdrücklicher Freigabe zur API-Vereinheitlichung. `domains experiment` und `domains monitor` verstehen v1 und v2. Ein Report-Snapshot und ein Decoder erhalten beide bisherigen Binärformate.
- **Befund.** Die [Architekturprüfung](../discovery/sdk-integration-review-20261212.md) dokumentiert die drei vorher fehlenden Portfolio-Anschlüsse und die bewusste Trennung von API-Migration und historischen Daten. Der saubere Neubau im Maven-Reaktor bis zur Anwendung besteht mit 49 gezielten Tests ohne Fehler oder Auslassung: darunter kumulative aktive Budgets, frische CV-Budgets, bestätigte Beobachtungen ohne Nachfit, Angebotsidentität, kanonischer Berichtstransport, Strategie-Codeverweise und Streaming mit veränderten späteren Zielwerten. Der erste Integrationsversuch enthielt eine falsche Testannahme über Generierungsberichte uninstrumentierter Provider; die Kontrollen prüfen nun deren tatsächliche Stage-/Fit-Evidenz, ohne zusätzliche Arbeitseinheiten zu erfinden.
- **Folgerung.** Provider sind über die vorhandenen Produktpfade erreichbar. Standardprofile, mathematische Auswahl und historische Berichte bleiben erhalten; aktuelle Java-Verbraucher migrieren auf numerische SDK-Revision 2. Die Integrationsprüfung behauptet keinen zusätzlichen Wettbewerbsscore. Diskrete Zustandsencoder und stabile dynamische Blöcke benötigen eigene zeitliche Modellverträge unterhalb des SDK.

- [`EquationSearchConfiguration.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationSearchConfiguration.java#L12) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationSearchConfiguration.java | public record EquationSearchConfiguration(EquationSearchOptions options, EquationProviderPlan providers) { -->
- [`ActiveProviderPortfolioTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/ActiveProviderPortfolioTest.java#L16) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/ActiveProviderPortfolioTest.java | class ActiveProviderPortfolioTest { -->
- [`ScientificMonitorCommandTest.java`](../../app/src/test/java/de/regelsuche/cli/ScientificMonitorCommandTest.java#L20) <!-- strategy-code: app/src/test/java/de/regelsuche/cli/ScientificMonitorCommandTest.java | class ScientificMonitorCommandTest { -->

## Maßstabstreue Skalartemplates und ausdrückliche NMSE-Auflösung

- **Hypothese.** Nichtnullwertige kleine Koeffizienten und in anderen Einheiten gemessene Antworten dürfen nicht allein durch eine absolute Rundungs- oder Supportschwelle verloren gehen. Eine gesonderte Auswahloption kann außerdem Unterschiede unterhalb des bisherigen NMSE-Floors untersuchen.
- **Umsetzungsstand.** Die Legacy-Templates behalten endliche Nichtnullkoeffizienten; nur exakte Ganzzahlen, Nullen und Einsen werden vereinfacht dargestellt. Support und Residuen werden am tatsächlich ausgeführten Ausdruck geprüft, mit `max(abs(y))` als gemeinsamer Antwortskala und unveränderten ursprünglichen Zeilenindizes. Eingabekoordinaten und numerischer Rang besitzen getrennte Regeln. `nmseSelection(errorFloor)` ist eine zusätzliche Auswahl vorhandener Modelle; Standardranking, gespeicherte Scores und proportionale Fehlerauswahl bleiben erhalten.
- **Befund.** Zwölf von zwanzig neuen Skalarkontrollen scheitern am vorherigen Code. Nach der Korrektur bestehen 55 gezielte Kerntests einschließlich zehn NMSE-Auswahlkontrollen und sechs Learning-Kompatibilitätstests. Der vollständige betroffene Maven-Reaktor bis einschließlich Learning besteht nach Aktualisierung der zunächst veralteten Strategie-Codeverweise: 5.652 erfasste Tests, davon 35 ausdrücklich übersprungen, ohne Fehler. Die [historische Skalierungsdiagnose](translated-stability/followup-scale/README.md) bleibt unverändert. Kein Wettbewerbsdatensatz wurde zur Behauptung eines zusätzlichen Gewinns erneut gewertet.
- **Folgerung.** Die Korrektur entfernt belegte Antwortmaßeinheitenfehler. Ein niedrigerer NMSE-Floor bleibt eine bewusste Aufruferentscheidung und liefert weder einen Rauschschätzer noch fehlende Information aus bereits konstant gespeicherten Trainingswerten. Allgemeine Eingabekonditionierung und ein externer Leistungsgewinn bleiben gesondert nachzuweisen.

- [`ScalarTemplateRegression.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateRegression.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateRegression.java | public final class ScalarTemplateRegression { -->
- [`EquationSearchResult.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchResult.java#L202) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchResult.java | public Optional<RankedEquation> nmseSelection(double errorFloor) { -->
- [`ScalarTemplateScaleTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateScaleTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateScaleTest.java | class ScalarTemplateScaleTest { -->
- [`NmseSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NmseSelectionTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NmseSelectionTest.java | class NmseSelectionTest { -->

## SIGTERM bei verschachtelten Prüfprozessen

- **Hypothese.** Der Eltern-Tod-Schutz darf nur den ursprünglichen Guard zum Töten seiner Prozessgruppe berechtigen; ein vom unveränderten Autorenprüfer erzeugtes Fork-Kind muss sein eigenes reguläres SIGTERM erhalten.
- **Umsetzungsstand.** Die getrennt geprüfte Korrektur bindet den Handler an die ursprüngliche PID. Fork-Nachfahren stellen SIG_DFL wieder her und signalisieren ausschließlich sich selbst. Der ursprüngliche eingefrorene Bestätigungstreiber und sein Vorabplan bleiben unverändert erhalten.
- **Befund.** Die [Ursachenanalyse mit Laufbelegen](erbench/symbolic-signal-guard-20261212/REPORT.md) reproduziert den Gruppenabbruch am ursprünglichen Guard mit Exitcode −9. Mit dem PID-Guard bestehen alle 20 konstruierten Kontrollen einschließlich vollständigem Elterntod-Gruppencleanup und dem echten Autorenprüfer auf `x_0 + 1`, ohne Fehler oder Auslassung. Ein erster Kandidatenlauf fand eine `/proc`-Beobachtungsrace im neuen Test; dieser Fehlversuch bleibt dokumentiert. Die endgültige Testdatei scheitert erneut am ursprünglichen Guard. Der kontrollierte Mechanismus erklärt nicht automatisch jeden historischen SIGKILL.
- **Folgerung.** Die Infrastrukturkorrektur ist durch die getrennten Laufkontrollen belegt. Der ursprüngliche Lauf, seine UNKNOWN-Ergebnisse und unabhängigen Exportzertifikate bleiben erhalten. Die Korrektur verändert keine Modelle, Zeitbudgets, Auswertungsregeln oder Benchmarkdaten und autorisiert keine Wiederholung bereits gestarteter öffentlicher Fälle.

- [`confirmation.py`](../../scripts/erbench/confirmation.py#L508) <!-- strategy-code: scripts/erbench/confirmation.py | def parent_guard(expected_parent, group_cleanup=False): -->
- [`test_confirmation.py`](../../scripts/erbench/test_confirmation.py#L148) <!-- strategy-code: scripts/erbench/test_confirmation.py | def test_fork_child_terminate_preserves_guarded_parent(self): -->
- [`test_confirmation.py`](../../scripts/erbench/test_confirmation.py#L202) <!-- strategy-code: scripts/erbench/test_confirmation.py | def test_parent_death_kills_guard_and_fork_descendant(self): -->

## Getrennter Diagnoseaudit der eingefrorenen Symbolik

- **Hypothese.** Der korrigierte SIGTERM-Guard kann unbekannte symbolische Urteile auf bereits eingefrorenen Modellen erklären, ohne neue Fits oder eine neue Wettbewerbswertung zu erzeugen.
- **Umsetzungsstand.** Ein eigener Treiber hat alle 1.181 ursprünglichen Ausdrucksjobs mit 1.536 Armzuordnungen in einem neuen, vor dem ersten Job quellen- und laufzeitgebundenen Verzeichnis einmalig bilanziert. Ressourcenlimits und Autorenoperationen blieben erhalten; begonnene Versuche wurden nicht wiederholt. Gebundene Quellen und Diagnoseplan blieben während des Laufs unverändert.
- **Befund.** Auf die [46 vorangehenden Kontrollen](erbench/symbolic-signal-guard-20261212/DIAGNOSTIC_CONTROLS.md) folgt der [vollständig abgeschlossene Diagnoseaudit](erbench/symbolic-guard-diagnostic-20261212/README.md). Die 301 ursprünglichen Signal-9-Abbrüche treten im neuen Lauf nicht auf. Insgesamt wechseln 249 ursprüngliche Workerabbrüche zu vollständigen und 52 zu partiellen Urteilen; ein Fall endet mit Exit 1 nach dokumentiertem MemoryError und TimeoutError. Insgesamt verbleiben 89 Jobs mit partiellen Urteilen. Die Recovery-UNKNOWN-Zahlen sinken bei submitted-joint von 259 auf 1 und bei translated von 217 auf 1; Identitäts-UNKNOWN sinkt von 290 auf 78 beziehungsweise 238 auf 61. Beide vollständigen Inventare, alle 1.181 Exportvektoren und 1.536 nativen Vektoren sowie sämtliche Tabellen und Aggregate wurden unabhängig geprüft. Der erste zusätzliche Read-only-Prüfer stoppte wegen eines Path-Aufruftyps; seine unveränderten Fehlerbelege bleiben neben der korrigierten, vollständig erfolgreichen Prüfung erhalten.
- **Folgerung.** Die positiv bestätigten Recovery-/Identitätszahlen bleiben 55/45 bei submitted-joint und 172/158 bei translated. Sämtliche alten und neuen Exportvektoren sind bytegleich; die ursprünglichen Native-/Exportabweichungen bleiben bestehen. Die verbleibenden offenen Urteile sind mit ihren Ressourcenfehlern dokumentiert. Das ursprüngliche **NOT_QUALIFIED** und seine unveränderten Ergebnisse bleiben erhalten; die getrennte Diagnose ist **DIAGNOSTIC_ONLY** ohne Einreichungsfreigabe. Der [Vorabplan](erbench/symbolic-signal-guard-20261212/DIAGNOSTIC_PLAN.md) wurde nicht nachträglich geändert.

- [`diagnose_symbolic_guard.py`](../../scripts/erbench/diagnose_symbolic_guard.py#L78) <!-- strategy-code: scripts/erbench/diagnose_symbolic_guard.py | def plan(original, output): -->

## Vollständige Zustandsidentität für gewöhnliche BestFirst-Fortsetzungen

- **Hypothese.** Mathematischer Wert und ungeordnete Anwendungsmenge reichen für syntax- oder pfadabhängige Fortsetzungen nicht aus.
- **Umsetzungsstand.** Der gewöhnliche BestFirst-Einstieg verwendet `EXACT_STATE_V1` mit der Wertgleichheit des unveränderlichen Suchzustands. Identische noch ausstehende Zustände werden ohne weiteren Kandidatenplatz erkannt. Die beiden historischen V1-Richtlinien und ihre drei festgelegten Vergleichskontrollen bleiben ausdrücklich reproduzierbar.
- **Befund.** Der [endliche Quellen- und Controllervergleich](exact-search-state.md) reproduziert auf dem vorherigen Hauptzweig einen verlorenen Syntaxpfad und erhält ihn mit der neuen Identität. Eine zweite Kontrolle erhält unterschiedliche pfadabhängige Fortsetzungen am gleichen Ausdruck. Bereits eingeplante identische Kandidaten verdrängen den folgenden eindeutigen Kandidaten nicht. Der öffentliche Sophie-Germain-Brückenfall bleibt beim neuen Standard innerhalb von 1.000 Zuständen negativ; der ausdrücklich gewählte zustandslokale Quotient und strukturelle Diversität erreichen die Faktorform. Der laufende Atlas hält diesen Budgetnachteil sichtbar. Drei weitere registrierte historische Vergleiche erhalten ihre bytegleichen Originalresultate durch eine ausdrücklich gewählte historische Identität; der allgemeine Autopilot-Aufruf bleibt beim aktuellen Standard, während `runPinned` die registrierte historische Kampagne wiedergibt. Beide Varianten werden mit jeweils zwölf direkten Suchläufen gegengeprüft.
- **App-Verbraucher.** Auch der registrierte Track-C-Vergleich und die ursprüngliche Algebra-Galerie besitzen ausdrückliche historische Replay-Einstiege; ihre normalen Adapter und Generatoren bleiben beim exakten Standard. Die aktuellen Budgetnachteile beim symbolischen Sophie-Germain-Fall und bei der bekannten binomischen Endform bleiben als negative Kontrollen sichtbar. Wiederverwendete Macro-Baselines sind an ihre Suchidentität gebunden. [Verbraucher und Beleggrenzen](exact-search-state.md#nachgelagerte-app-verbraucher)
- **Öffentliche Vergleichsartefakte.** Der eingefrorene Publikationsaufruf wählt historische BestFirst-, AStar-, Beam- und Shared-Fragment-Verträge ausdrücklich. Normale Vergleichsaufrufe behalten ihre aktuellen Standards und unterscheiden deren Herkunft in Konfigurationshash beziehungsweise `pathIdentity`. Budgets und eingefrorene Ergebnisdateien bleiben unverändert. [Arbeitsunterschiede und vollständiger Replay](exact-search-state.md#eingefrorene-vergleichspublikation)
- **Aktuelle Capability-Evidenz.** Die laufende Capability-Matrix bindet die frisch erzeugte Release-Qualifikation des aktuellen Controllers. Ihre erneuerten Release-Hashes stimmen mit der unabhängigen Hosted-Ausführung überein; alle 14 Status-, Claim- und Blocker-Angaben sowie die Domain-Bindungen bleiben gleich. [Regeneration und Beleggrenzen](exact-search-state.md#aktuelle-capability-bindungen)
- **Folgerung.** Konservative Zustandsidentität erhält die verfügbaren Fortsetzungsinformationen. Mehr Speicher oder Pfade sind möglich; allgemeiner Geschwindigkeitsgewinn, vollständige mechanische Arbeitsrechnung und kompakte Quotienten für weitere Controller sind damit nicht nachgewiesen.

- [`BestFirstSyntaxContinuationTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/BestFirstSyntaxContinuationTest.java#L19) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/BestFirstSyntaxContinuationTest.java | class BestFirstSyntaxContinuationTest { -->
- [`BestFirstIdentityTradeoffTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/BestFirstIdentityTradeoffTest.java#L22) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/BestFirstIdentityTradeoffTest.java | class BestFirstIdentityTradeoffTest { -->
- [`MacroSearchIdentityCompatibilityTest.java`](../../app/src/test/java/de/regelsuche/benchmark/MacroSearchIdentityCompatibilityTest.java#L31) <!-- strategy-code: app/src/test/java/de/regelsuche/benchmark/MacroSearchIdentityCompatibilityTest.java | class MacroSearchIdentityCompatibilityTest { -->
- [`ComparativeHistoricalPublicationTest.java`](../../regelsuche-benchmarks/src/test/java/de/regelsuche/benchmarks/ComparativeHistoricalPublicationTest.java#L31) <!-- strategy-code: regelsuche-benchmarks/src/test/java/de/regelsuche/benchmarks/ComparativeHistoricalPublicationTest.java | class ComparativeHistoricalPublicationTest { -->
- [`SharedFragmentHistoricalPublicationTest.java`](../../regelsuche-benchmarks/src/test/java/de/regelsuche/benchmarks/SharedFragmentHistoricalPublicationTest.java#L23) <!-- strategy-code: regelsuche-benchmarks/src/test/java/de/regelsuche/benchmarks/SharedFragmentHistoricalPublicationTest.java | class SharedFragmentHistoricalPublicationTest { -->

## Gelernte Projektionen für verschachtelte Antworten

- **Hypothese.** Lokale Gradientenprodukte liefern unbekannte gewichtete Eingangsrichtungen, auf denen kurze elementare Verschachtelungen gezielter als durch viele einzelne Baumänderungen vorgeschlagen werden können.
- **Umsetzungsstand.** `ProjectedResponseCandidates` liegt im Mathematikkern und erhält ausschließlich Anpassungsdaten. Die zentrale SDK-Fabrik delegiert an ihn; der gemeinsame Fitter und beide bestehenden Holdouts bleiben zuständig. Vorverarbeitung besitzt eigene Grenzen. Die ausprobierten ausgewogeneren rekursiven Mutationen und die Parametervererbung bleiben im Forschungs-/Testbereich.
- **Befund.** Im [eingefrorenen Vergleich](scientific-capabilities/composition/README.md) verbessert der Provider die Standardstrategie von 0/16 auf 15/16 externe numerische Treffer. Gegen das stärkere bestehende `shared`-Profil auf denselben bereits exponierten Fällen steigt die Auswahl von 4/16 auf 15/16, mit zusätzlichen Treffern in drei Kompositionsfamilien und keinem verlorenen Schwellentreffer. Die rekursiven Varianten verschlechtern den historischen Vergleich von 9/18 auf 7/18 beziehungsweise 6/18. Ein verrauschter Fall und die extreme Skalierung bleiben offene Grenzen.
- **Folgerung.** Nur die Projektionssuche wird als zusätzliche Option angeboten. Das Ergebnis ist weder eine offizielle Wettbewerbsrangfolge noch eine beliebig tiefe Kompositionsfähigkeit. Die ursprünglichen Daten und separat ergänzten Review-/Komplexitätsbelege bleiben erhalten.

- [`ProjectedResponseCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedResponseCandidates.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedResponseCandidates.java | public final class ProjectedResponseCandidates implements EquationCandidateProvider { -->
- [`ProjectionDirections.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectionDirections.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectionDirections.java | final class ProjectionDirections { -->
- [`ProjectedResponseCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ProjectedResponseCandidatesTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ProjectedResponseCandidatesTest.java | class ProjectedResponseCandidatesTest { -->
- [`ProjectedResponseDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ProjectedResponseDiscoveryTest.java#L14) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ProjectedResponseDiscoveryTest.java | class ProjectedResponseDiscoveryTest { -->

## Kurze Summen und exponentiell gedämpfte Messreihen

- **Hypothese.** Das Herausrechnen einer exponentiellen Hüllkurve und der Vergleich weniger Summanden können bei der Extrapolation zuvor fehlende Formeln erschließen.
- **Umsetzungsstand.** `AdaptivePortfolio.sparse` teilt das Kontingent der gemeinsamen Vorauswahl mit `SparseEnvelope`. `selectSparse` prüft sehr kleine Zielwerte zusätzlich relativ. Die Standardsuche bleibt unverändert.
- **Befund.** Im [Vergleich der 444 historischen Fälle](feature-discovery-20261222/README.md) bleiben alle 38 bisherigen strengen numerischen Treffer erhalten. 22 neue Treffer schließen acht der 25 Extremfälle ein.
- **Folgerung.** Die untersuchten Familien haben den Entwurf der Bausteine beeinflusst. Das optionale Profil braucht eine Bestätigung auf neuen Familien.

- [`AdaptivePortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java#L45) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java | public static AdaptivePortfolio sparse(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) { -->
- [`SparseEnvelope.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseEnvelope.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseEnvelope.java | final class SparseEnvelope { -->
- [`SparseEnvelopeTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SparseEnvelopeTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SparseEnvelopeTest.java | class SparseEnvelopeTest { -->

## Grenzwerte und Wachstum außerhalb der Messdaten

- **Hypothese.** Zusätzliche Richtungsproben und die Komplexität einer Alternative können die verbliebenen extremen Fehler reduzieren, ohne passende Formeln zu verdrängen.
- **Umsetzungsstand.** `TailSelection` ergänzt die optionale Domänenprüfung. `ConditionedFormula` trennt reelle Identitäten von Grenzwerten. `AsymptoticOrder` bestimmt für einen Teil der eindimensionalen Ausdrücke die Potenzordnung und das Vorzeichen des führenden Terms.
- **Befund.** Im [gepaarten Versuch](tail-selection-20261221/README.md) sinkt die Zahl extremer Exportfehler auf den 444 historischen Problemfällen von 27 auf 25. Alle 38 bisherigen numerischen Treffer bleiben erhalten.
- **Folgerung.** Die Erweiterung bleibt optional. Einzelne andere Fehler nehmen zu. Zusätzliche öffentliche Daten sind für eine Bestätigung erforderlich.

- [`AsymptoticOrder.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AsymptoticOrder.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AsymptoticOrder.java | public record AsymptoticOrder(int order, int sign) { -->
- [`ConditionedFormula.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionedFormula.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionedFormula.java | public final class ConditionedFormula { -->
- [`TailSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TailSelection.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TailSelection.java | public record TailSelection(EquationModel original, EquationModel selected, int checks, -->
- [`TailSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TailSelectionTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TailSelectionTest.java | class TailSelectionTest { -->

## Definitionsbereiche und numerische Stabilität

- **Hypothese.** Eine Prüfung außerhalb des Trainingsbereichs kann extreme Fehler reduzieren, wenn die Alternative ähnlich gute Validierungswerte erreicht.
- **Umsetzungsstand.** `RealFormulaEvaluation` unterscheidet Definitionsfehler, numerische Grenzen und nicht unterstützte Ausdrücke. `DomainSelection` prüft optional die bestehende Rangliste. Ein Prädikat kann unzulässige Eingaben ausschließen.
- **Befund.** Im [gepaarten Versuch](domain-selection-20261221/README.md) bleiben alle 398 numerischen Treffer erhalten. Die Zahl der Extremfälle sinkt im Zusatzpanel von elf auf neun und bleibt im Entwicklungspanel bei 28.
- **Folgerung.** Beide Verfahren bleiben optional. Eine künstliche Probe belegt weder den tatsächlichen Definitionsbereich noch die Gültigkeit einer Ersatzformel.

- [`RealFormulaEvaluation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RealFormulaEvaluation.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RealFormulaEvaluation.java | public final class RealFormulaEvaluation { -->
- [`DomainSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DomainSelection.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DomainSelection.java | public record DomainSelection(EquationModel original, EquationModel selected, Warning warning, -->
- [`DomainSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DomainSelectionTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DomainSelectionTest.java | class DomainSelectionTest { -->

## Robuste Umkehrung und dynamische Residuen

- **Hypothese.** Robuste Parameterschätzung nach einer Umkehrung und zeitverzögerte Residuenmodelle verbessern Vorhersagen bei Messfehlern.
- **Umsetzungsstand.** Die optionale Methode `AdaptivePortfolio.robust` bezahlt inverse Kandidaten aus dem Erzeugungsbudget. `DynamicResidualSearch` kombiniert gelernte Eingangsfilter, verzögerte Terme, freie Simulation, Spektralfehler und Störtests.
- **Befund.** Im [Vergleich vom 21. Dezember](dynamic-residual-20261221/README.md) erreicht die robuste Suche wie die affine Variante 356/768 strenge numerische Treffer. Die nichtlineare Korrektur senkt den Silverbox-Fehler gegenüber v2 in drei Abschnitten. Eine längere lineare Filterung ist in beiden Wiener-Hammerstein-Versuchen stärker.
- **Folgerung.** Beide Zugänge bleiben optional. Die Störprobe gilt nur für den beobachteten Zeitraum. Vor einer Einreichung sind unabhängige Bestätigung und die Prüfung des Rechenaufwands nötig.

- [`AdaptivePortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java#L76) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java | public static AdaptivePortfolio robust(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) { -->
- [`RobustInverse.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustInverse.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustInverse.java | final class RobustInverse { -->
- [`DynamicResidualSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicResidualSearch.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicResidualSearch.java | public final class DynamicResidualSearch { -->
- [`DynamicResidualSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicResidualSearchTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicResidualSearchTest.java | class DynamicResidualSearchTest { -->

## Rückwärtssuche mit indizierten Teilausdrücken

- **Hypothese.** Bei 423 von 424 historischen Fehlschlägen fehlt ein externer Treffer in der Rangliste. Über Umkehroperationen erschlossene Teilausdrücke könnten diese Lücke verkleinern. Quotienten von Differenzen erlauben die Suche nach unbekannten Faktoren und Verschiebungen.
- **Umsetzungsstand.** `AdaptivePortfolio.reversible` kombiniert numerisch indizierte Paare mit Rückwärtsschritten und prüft Vorschläge vorwärts auf allen Anpassungspunkten. Die Suche erhält innerhalb des rekursiven Budgets höchstens 4 % des Erzeugungslimits. Davon sind fünf Achtel für die ursprüngliche Suche vorgesehen.
- **Befund.** Der [erste Stand](reversible-join-20261221/README.md) erreicht 38 statt 20 von 444 historischen Treffern, verliert aber drei frühere logarithmische Nennerketten. Die [neue Verteilung und affine Suche](affine-join-20261221/README.md) stellen diese drei Treffer wieder her. Historisch bleibt es bei 38. Auf 60 neuen Aufgaben gelingen mit dem affinen Schritt 48 und ohne ihn 46 Treffer.
- **Folgerung.** Optional weiterführen. Den Vorteil bei freien Parametern getrennt vom historischen Ergebnis bewerten. Messrauschen und ungünstige Stützpunkte können die Zuordnung verhindern.

- [`AdaptivePortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java#L83) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java | public static AdaptivePortfolio reversible(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) { -->
- [`ReversibleJoin.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ReversibleJoin.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ReversibleJoin.java | final class ReversibleJoin { -->
- [`ReversibleJoinTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ReversibleJoinTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ReversibleJoinTest.java | class ReversibleJoinTest { -->

## Signalabhängige Budgetverteilung

- **Hypothese.** Eine Vorprüfung der Messwerte kann die Nachteile einer pauschalen Kürzung der Nennersuche vermeiden und dennoch Schwingungen und umkehrbare Verkettungen erkennen.
- **Umsetzungsstand.** `AdaptivePortfolio.signalAware` bezahlt die Diagnose aus dem bisherigen Spielraum, prüft kurze Umkehrketten und reserviert bei zusammenhängenden Schwingungen einen von der Rauheit abhängigen Anteil.
- **Befund.** Im [Paarvergleich](signal-allocation-20261221/README.md) erreicht die adaptive Variante auf den 444 historischen Aufgaben wieder 20 Treffer gegenüber 19 mit fester Reservierung und 20 in der Referenz. Auf den 192 bekannten synthetischen Fällen erreicht sie 109 gegenüber 79 mit Restbudget und 38 in der Referenz.
- **Folgerung.** Als Option für gemischte Aufgaben erproben. Kein Wechsel der Standardstrategie. Messaufwand und Fehler bei verrauschten Daten gesondert beachten.

- [`AdaptivePortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java#L90) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java | public static AdaptivePortfolio signalAware(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) { -->
- [`SignalAllocation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SignalAllocation.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SignalAllocation.java | record SignalAllocation(long spent, long reserve, int crossings, ScientificFormula exact) { -->
- [`SignalAllocationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SignalAllocationTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SignalAllocationTest.java | class SignalAllocationTest { -->

## Rekursive Umkehrungen und verschachtelte Phasen

- **Hypothese.** Auf einer geschätzten inneren Funktion lassen sich einfachere Ausdrücke finden. Die gemeinsame Anpassung an die ursprünglichen Daten kann Fehler der ersten Umkehrung korrigieren.
- **Umsetzungsstand.** Im mathematischen Kern erzeugt `InverseCompositionCandidates` portable Formeln. `AdaptivePortfolio.recursiveModulated` nutzt wahlweise das Restbudget oder reserviert vor der Nennersuche einen Anteil. Die bisherige Standardstrategie bleibt unverändert.
- **Befund.** Beim [Paarvergleich](inverse-composition-20261221/README.md) mit dem FM-Portfolio von PR #1780 steigen die Treffer bei erweitertem Formellimit auf den 60 FM-Aufgaben von 38 auf 47. Die 444 historischen Aufgaben zeigen keinen allgemeinen Leistungssprung. Eine feste Reservierung kann frühere Lösungen verdrängen.
- **Folgerung.** Beide Varianten bleiben optional. Bei verrauschten Daten ist die Güte separat zu messen. Die Schätzung der Phasenunsicherheit ist eine lokale Diagnose.

- [`InverseCompositionCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseCompositionCandidates.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseCompositionCandidates.java | public final class InverseCompositionCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`RecursivePhase.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursivePhase.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursivePhase.java | final class RecursivePhase { -->
- [`InverseCompositionCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseCompositionCandidatesTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseCompositionCandidatesTest.java | class InverseCompositionCandidatesTest { -->

## Polynomialartige Amplituden- und Frequenzmodulation

- **Hypothese.** Lokale Frequenzspuren, integrierte Phasenpolynome und gemeinsam angepasste Hüllen erzeugen Kandidaten für stärker modulierte Signale, die die vorhandene stationäre beziehungsweise begrenzte Chirpsuche verfehlt.
- **Umsetzungsstand.** `PolynomialModulationCandidates` erzeugt bis zu zwei gemeinsam angepasste Komponenten mit begrenzten Phasen bis Grad vier und Hüllen bis Grad zwei. Vorhandene QR-/VarPro-Bausteine und der gemeinsame Formel-Fitter werden verwendet. Der skalare Provider lehnt gruppierte Serien vor dem Callback ab; SDK und Diagnostik delegieren.
- **Befund.** Gegen die breite Signalsuche steigen im [festgelegten Panel](scientific-capabilities/modulation/README.md) ausgewählte Treffer von 10/52 auf 23/52, verfügbare von 11/52 auf 26/52. 14 Gewinne stehen einem echten verrauschten Chirp-Auswahlverlust gegenüber. Periodische/exponentielle Phasen und zwei ungleiche modulierte Komponenten bleiben im Panel ungelöst. Mehr Vorverarbeitung und Fits sind erforderlich. Die korrigierten Budgetprüfungen erhalten diese Ergebnisse; die zusätzlich gezählte Vorprüfung wird separat ausgewiesen.
- **Folgerung.** Optionale Fähigkeit für belegte Klassen, kein Standardwechsel und keine allgemeine Zerlegungsgarantie. Die ursprünglichen und korrigierten Replays samt Komplexitätsbegleitdaten bleiben getrennt erhalten.

- [`PolynomialModulationCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialModulationCandidates.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialModulationCandidates.java | public final class PolynomialModulationCandidates implements EquationCandidateProvider { -->
- [`ScientificFormulaFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java#L53) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java | public static StructuralAssessment assessStructure(ScientificFormula proposal, int featureCount, -->
- [`PolynomialModulationCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PolynomialModulationCandidatesTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PolynomialModulationCandidatesTest.java | class PolynomialModulationCandidatesTest { -->
- [`PolynomialModulationDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/PolynomialModulationDiscoveryTest.java#L16) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/PolynomialModulationDiscoveryTest.java | class PolynomialModulationDiscoveryTest { -->

## Additive Knicke aus Anpassungsdaten vorschlagen

- **Hypothese.** Adaptive Quantilknoten und eine kleine additive Vorwärtsauswahl schließen eine Kandidatenlücke für kontinuierliche Knicke mit unbekannter Lage.
- **Umsetzungsstand.** `AdditiveKnotCandidates` verwendet affine und abs-Spalten, die vorhandene QR-Profilierung und den gemeinsamen Fitter. Die SDK-Fabrik enthält keine Mathematik. Es handelt sich um einen kleinen von MARS motivierten additiven Spezialfall, ohne Interaktionsprodukte oder allgemeinen Lazy-Branch-Operator.
- **Befund.** Im [eingefrorenen Bestätigungspanel](scientific-capabilities/hinges/README.md) steigen ausgewählte Treffer von 14/48 auf 28/48, verfügbare von 16/48 auf 30/48. Die drei vorgesehenen Knickfamilien steigen von 0/12 auf 12/12. Es gibt 14 Schwellengewinne und keinen Verlust. Knickprodukte, enge Pulse und Wellenpakete bleiben 0/4. Die zwei Sprungtreffer sind Näherungen an endlichen Prüfpunkten. Die [Darstellbarkeitszuordnung](scientific-capabilities/hinges/REPRESENTABILITY.md) trennt Sprache, Diagnose, Kandidaten und Auswahl.
- **Folgerung.** Als zusätzliche begrenzte Option übernehmen, mit gesonderter Vorverarbeitungsrechnung und offenen Klassen. Die kurze Laufzeitmessung begründet keinen Geschwindigkeitsgewinn.

- [`AdditiveKnotCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidates.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidates.java | public final class AdditiveKnotCandidates implements EquationCandidateProvider { -->
- [`AdditiveKnotCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidatesTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidatesTest.java | class AdditiveKnotCandidatesTest { -->
- [`AdditiveKnotDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/AdditiveKnotDiscoveryTest.java#L15) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/AdditiveKnotDiscoveryTest.java | class AdditiveKnotDiscoveryTest { -->

## Begrenzte Produkte eindimensionaler Knickmerkmale

- **Hypothese.** Eine spärliche Summe separierbarer Produkte kann unbekannte Wechselwirkungen zweier Eingangsachsen erzeugen, die im additiven Knickwörterbuch fehlen. Die Idee stammt aus Tensor-Produkt-Merkmalen; ein vollständiges CP-/TT-/ALS-Verfahren wird damit nicht implementiert.
- **Umsetzungsstand.** `KnotInteractionCandidates` verwendet ausschließlich Anpassungsdaten, Quantilknoten, residualbasierte Vorauswahl, vorhandenes QR und den gemeinsamen portablen Fitter. Strukturprüfung, Screening und QR besitzen eine lokale Arbeitsgrenze. Der explizite typisierte Anbieter `knot-interactions` wird über SDK, CLI und Python weitergereicht. Die bisherigen Profile und das fünfteilige `portfolio` bleiben unverändert.
- **Befund.** Im [eingefrorenen Vergleich und getrennten Review-Replay](knot-interactions-20261212/README.md) steigt die aktuelle ausgewählte und verfügbare Recovery bei gleichen gemeinsamen Obergrenzen und insgesamt zwei Millionen lokalen Einheiten von 18/48 auf 24/48. Acht Gewinne bei positiven und absoluten Knickprodukten stehen zwei additiven Verlusten gegenüber, weil sich beide Anbieter das Budget teilen. Der frühere Befund 32/48 beruhte auf ungezählten Strukturprüfungen und bleibt ausschließlich historisch dokumentiert. Die Reviewkorrektur ist mit roter und grüner Budgetkontrolle belegt. Die getrennte [Integration auf SDK-Revision 2](knot-interactions-20261212/sdk-v2-integration/README.md) besteht mit 69 Java- und 13 realen Python-Java-Transporttests; mathematische Quellen und historische Paneldateien bleiben bytegleich. Keine Wettbewerbsdaten wurden ausgewertet.
- **Folgerung.** Als ausdrücklich wählbare Fähigkeit übernehmen; keine allgemeine Überlegenheit, kein Standardwechsel und kein Geschwindigkeitsgewinn. Unter der korrigierten engen Zuteilung bleiben affine Knickprodukte, mehrere entgegengesetzte Produkte, lokale Pulse und Dreifachinteraktionen offen. Die ursprünglichen Befunde und Rohdaten werden nicht überschrieben.

- [`KnotInteractionCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/KnotInteractionCandidates.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/KnotInteractionCandidates.java | public final class KnotInteractionCandidates implements EquationCandidateProvider { -->
- [`KnotInteractionCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/KnotInteractionCandidatesTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/KnotInteractionCandidatesTest.java | class KnotInteractionCandidatesTest { -->
- [`KnotInteractionProviderTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/KnotInteractionProviderTest.java#L17) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/KnotInteractionProviderTest.java | class KnotInteractionProviderTest { -->
- [`KnotInteractionDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/KnotInteractionDiscoveryTest.java#L14) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/KnotInteractionDiscoveryTest.java | class KnotInteractionDiscoveryTest { -->

## Ausführbare native Vorhersagen begrenzt speichern und verfolgen

- **Hypothese.** Eine eigenständige Beschreibung der tatsächlich ausgeführten Binär64-Rechnung macht native Schutzregeln und nichtendliche Zwischenwerte prüfbar, ohne sie durch algebraisch ähnliche Formeln zu ersetzen oder neue Suchstarts zu erzeugen.
- **Umsetzungsstand.** `ScientificNativeProgram` beschreibt geordnete Operationen, Endlichkeitsprüfungen, Lograumprodukte und die beiden bestehenden rationalen Nennerregeln. `EquationModel.nativeProgram()` liefert diese optionale Sicht. Der begrenzte Codec und Trace verwenden dieselbe Ausführung; `formula()` und `archiveFormula()` behalten ihre bisherige Eignung. Bei mehr als 64 Eingabespalten oder zu großer Beschreibung bleibt der bestehende Callback verfügbar. [Vertrag, Grenzen und Reproduktion](native-evaluation-programs/README.md).
- **Befund.** 43 gezielte Tests bestehen. Ein unabhängiger Review fand zwei zunächst rot reproduzierte Kompatibilitätsfehler bei 65 Spalten und einer Residualkomposition über der Strukturgrenze; beide sind behoben. Der konstruierte Vorher-/Nachher-Vergleich umfasst 80 Stufen, 3.550 Modellvorkommen, 1.306 portable Seed-Vorkommen und 294.650 Vorhersagen. Metadaten, Ranking, bisherige Suchstarts und alle nicht-NaN-Bits sind identisch; NaNs werden für diesen Vergleich kanonisiert. Ursprünglicher Code, Klassen, Aufrufe und beide TSVs sind durch Hashes gebunden.
- **Folgerung.** Die entsprechenden Erzeugungspfade der historischen 11/5/3 Opazitätsgruppen sind jetzt beschreibbar. Alte opake Artefakte wurden nicht nachträglich ersetzt. Andere Callbacks bleiben möglicherweise opak; die gedruckte Formel und ihr externer Prüfer haben weiterhin einen getrennten Vertrag. Trace-Ereignisse sind keine rückwirkend vergleichbaren Arbeitszähler. Kein Geschwindigkeits-, Recovery- oder Wettbewerbsgewinn wird behauptet.

- [`ScientificNativeProgram.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificNativeProgram.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificNativeProgram.java | public final class ScientificNativeProgram implements ToDoubleFunction<double[]> { -->
- [`ScientificNativeProgramCodec.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ScientificNativeProgramCodec.java#L15) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ScientificNativeProgramCodec.java | public final class ScientificNativeProgramCodec { -->
- [`NativeFamilyProgramTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NativeFamilyProgramTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NativeFamilyProgramTest.java | class NativeFamilyProgramTest { -->

## Native Wörterbuchformeln portabel weiterverwenden

- **Hypothese.** Konstruktiv typisierte native Terme beseitigen eine Wiederverwendungslücke bei Formelseeds, Archiven und den mathematischen Verbrauchern.
- **Umsetzungsstand.** Vorhandene Sparse-Dictionary-Spalten, gelernte Harmonische und gekoppelte Koeffizientenblöcke werden direkt als `ScientificFormula` aufgebaut. `atan` und `sign` werden über gemeinsame Evaluation, konservative Domänen und den begrenzten JSON-Transport unterstützt; keine Anzeigenamen werden geparst.
- **Befund.** Die [native Vorher/nachher-Qualifikation](scientific-capabilities/portable/README.md) erhält 36 Captures mit 4.074 Features/Modellen und 338.142 Vorhersagewerten exakt, einschließlich Reihenfolge, Rankings, vorzeichenbehafteter Null und nichtendlicher Proben. NaN-Payload und -Vorzeichen sind dabei kanonisiert. Im gemeinsamen Quellenstand sinkt die bestehende optionale rekursive Referenz dagegen von 1/16 auf 0/16 Treffer: zusätzliche portable Startformeln verändern ihren Ablauf unter gleichem Budget. Native Referenz und neuer Projektionsgenerator behalten 4/16 beziehungsweise 15/16 Treffer. Die Portabilität ist damit ein Architekturgewinn mit offengelegtem Suchkompromiss, keine monotone Qualitätssteigerung aller optionalen Profile.
- **Folgerung.** Gemeinsame Darstellung übernehmen, numerische Verträge erhalten. Nichtkonstante atan/sign-Stammfunktionen bleiben im getrennten Calculus-Stand ausdrücklich unsupported.

- [`ScientificFormula.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormula.java#L212) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormula.java | public ScientificFormula atan() { return unary(Op.ATAN); } -->
- [`PortableScientificUnaryTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortableScientificUnaryTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortableScientificUnaryTest.java | class PortableScientificUnaryTest { -->
- [`PortableSparseDictionaryTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortableSparseDictionaryTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortableSparseDictionaryTest.java | class PortableSparseDictionaryTest { -->

## Automatische rationale Singularitäten für die exakte Darboux-Analyse

- **Hypothese.** Eine begrenzte exakte Singularitätenbestimmung schließt die Eingabelücke vor C1, ohne einen allgemeinen algebraischen Löser vorzutäuschen.
- **Umsetzungsstand.** Getrennte quadratische und bilineare planare Felder werden durch rationale Nullstellen beziehungsweise quadratische Elimination behandelt. Alle gefundenen Punkte werden in beide ursprünglichen Komponenten eingesetzt. Explizite automatische Operationswerte im vorhandenen Analysevertrag teilen das Budget mit C1 und Integralaufbau. Gespeicherte Polynome und Zwischenkopien werden vor der Verifikation gemeinsam reserviert.
- **Befund.** Die [quellengebundene Folgeprüfung](darboux-extensions-20261212/automatic-singularities/README.md) erreicht die vier logistischen Faktoren ohne übergebene Punkte und prüft unabhängig rationale Verschiebungen, Skalierungen, affine und mehrfache Nullstellen. Der Räuber-Beute-Fall bleibt nach erfolgreicher Punktbestimmung rangdefizient. 54 gezielte Maven-Tests bestehen ohne Fehler oder Auslassung; ein eng begrenzter Ableitungs-Replay endet korrekt am Speicherlimit. Eine [anschließende Methodenzerlegung](darboux-extensions-20261212/automatic-singularities/refactor-qualification/README.md) besteht 21 fokussierte Prüfungen und wiederholt den automatischen Vierpunktfall unverändert mit 11.977 Arbeitseinheiten.
- **Folgerung.** Unterstützte Felder sind direkt aus dem exakten Modell ausführbar. Vollständigkeit betrifft rationale Punkte der deklarierten Klassen; algebraische Punkte, nichtisolierte Mengen und allgemeine Flächenfamilien werden dadurch nicht gelöst. Ein allgemeiner Laufzeit- oder Wettbewerbsgewinn wird nicht behauptet.

- [`DarbouxRationalSingularities.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxRationalSingularities.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxRationalSingularities.java | public final class DarbouxRationalSingularities { -->
- [`DarbouxRationalSingularitiesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/dynamics/DarbouxRationalSingularitiesTest.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/dynamics/DarbouxRationalSingularitiesTest.java | class DarbouxRationalSingularitiesTest { -->

## Exakte logarithmische Integrale und rationale spektrale Kofaktoren

- **Hypothese.** Geprüfte Darboux-Faktoren erschließen nichtpolynomiale erste Integrale; vollrangige lokale Spektralbedingungen ersetzen ein handgewähltes rationales Koeffizientengitter.
- **Umsetzungsstand.** `DarbouxIntegrals` löst den endlichen Polynom-plus-Logarithmus-Ansatz und prüft die ursprüngliche totale Ableitung unabhängig. Reine Logarithmusrelationen liefern zusätzlich faktorisierte rationale Produkte. `DarbouxSpectralSearch` setzt Korollar 4.4 und Closure C1 aus Duarte et al. exakt über Q um. Die optionale Domäne `darboux-analysis@v1` komponiert beide Kerne, bindet vollständige und partielle Evidence und hält ein gemeinsames Arbeitsbudget ein. Getrennte Validatoren prüfen Operationsform, Spektralrang, Arbeitszähler und Quellenbindung; die Zusammenführung der Teilbudgets ist überlaufsicher.
- **Befund.** Der [quellengebundene Vergleich](darboux-extensions-20261212/README.md) ergänzt beim Räuber-Beute-Feld ein nichtpolynomiales Integral gegenüber null polynomialen Treffern. Beim rational skalierten logistischen Feld liefert C1 vier Faktoren gegenüber null Treffern des vorherigen Gitters; drei weitere rationale Skalierungen erhalten diese Reichweite. Der Räuber-Beute-Fall bleibt für C1 rangdefizient. 46 gezielte Maven-Tests einschließlich tatsächlicher CLI, unveränderter Altverfahren, Gegenkontrollen und unabhängiger Rückspielprüfung bestanden ohne Fehler oder Auslassung. Eine [gesonderte Vertragsprüfung](darboux-extensions-20261212/evidence-validation/README.md) reproduziert und schließt einen Überlauf manipulierter Teilzähler; das exakt ausgeschöpfte zulässige Budget bleibt transportierbar.
- **Folgerung.** Zwei konkrete Reichweitenlücken sind geschlossen. Gültigkeit gilt im deklarierten exakten Feld und für Log-/Produktformen auf jeder Zusammenhangskomponente ohne Nullstellen der aufgeführten Faktoren. Aus den konstruierten Fällen folgt kein allgemeiner Zeit- oder Wettbewerbsgewinn. Vollständige Flächenfamilien und algebraische Closure bleiben gesondert offen.

- [`DarbouxIntegrals.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxIntegrals.java#L27) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxIntegrals.java | public final class DarbouxIntegrals { -->
- [`DarbouxIntegralVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxIntegralVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxIntegralVerifier.java | public final class DarbouxIntegralVerifier { -->
- [`DarbouxSpectralSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxSpectralSearch.java#L27) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxSpectralSearch.java | public final class DarbouxSpectralSearch { -->
- [`DarbouxAnalysisWorkflow.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/darboux/DarbouxAnalysisWorkflow.java#L13) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/darboux/DarbouxAnalysisWorkflow.java | public final class DarbouxAnalysisWorkflow { -->
- [`DarbouxAnalysisRunEvidence.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/darboux/DarbouxAnalysisRunEvidence.java#L9) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/darboux/DarbouxAnalysisRunEvidence.java | public record DarbouxAnalysisRunEvidence(DarbouxAnalysisRequest request, DarbouxSpectralSearch.Result spectral, -->
- [`DarbouxAnalysisWorkflowTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/darboux/DarbouxAnalysisWorkflowTest.java#L22) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/darboux/DarbouxAnalysisWorkflowTest.java | class DarbouxAnalysisWorkflowTest { -->
- [`DarbouxAnalysisCliTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/DarbouxAnalysisCliTest.java#L18) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/DarbouxAnalysisCliTest.java | class DarbouxAnalysisCliTest { -->

## Vorgegebene Kofaktoren für exakte Darboux-Polynome

- **Hypothese.** Der verschobene Newton-Körper und exakt geprüfte lokale Spektralbedingungen schließen unmögliche Kofaktoren aus, bevor die verbleibenden Polynomkoeffizienten linear gelöst werden.
- **Umsetzungsstand.** `DarbouxPolynomials` nutzt die gemeinsame rationale Polynomdarstellung und `ExactRrefSolver`. Vorgegebene Kofaktoren, erste Integrale mit `q=0`, polynomiale inverse integrierende Faktoren mit `q=div(D)` und eine begrenzte rationale Kofaktor-Gittersuche sind verfügbar. Der getrennte `DarbouxVerifier` prüft jede ursprüngliche Identität innerhalb desselben Arbeitsbudgets. Die typisierte [Plattformdomäne `darboux-planar@v1`](../discovery/darboux-planar.md) bindet Anfrage, Feld, Grad/Gitter, Pruning, Grenzen, Arbeit, Abbruch und sämtliche Zertifikate in kanonischer Evidence; auch leere und unvollständige Läufe bleiben exportierbar. Der hostaktivierte Provider erreicht die gewöhnliche CLI und Workbench. Die mathematischen Bausteine stammen aus [Duarte et al. (2026), SCoPe v1](https://arxiv.org/abs/2612.09890v1), der ursprüngliche Newton-Träger aus [Chèze (2014), Proposition 6](https://doi.org/10.1016/j.jde.2014.04.012). Vollständige Flächenfamilien-Verzweigung und Closure aus Algorithmus 5.2 fehlen.
- **Befund.** Im [ursprünglichen gepaarten exakten Vergleich](scope-prescribed-cofactors/README.md), gebunden an [das Messartefakt bei ac764857](https://github.com/carstenartur/Regelsuche/blob/ac764857d0144f09f69492a1dbadd8c612c30c1c/docs/research/scope-prescribed-cofactors/results.csv), liefern beide Verfahren auf jeweils demselben Gitter die gleichen fünf Zertifikate. Die Zahl linearer Probleme sinkt beim dünn besetzten quadratischen Feld von 125 auf 15 und beim Räuber-Beute-Feld von 125 auf 19. Die ausgewiesene Arbeit sinkt von 126.720 auf 11.641 beziehungsweise 130.201 auf 35.158 Einheiten. Unabhängige duale Auswertung prüft die Identitäten. Neue Integrationsprüfungen decken den tatsächlichen Katalog-/CLI-Pfad, exakte und gefälschte Identitäten, Anfrageänderungen, leere Ergebnisse, gültige Teilbasen und gemeinsame Replay-Grenzen ab; sie sind keine neuen Laufzeitmessungen.
- **Folgerung.** Die Domäne bleibt eine optionale Forschungsfähigkeit für begrenzte rationale planare Felder. Zertifikatsgültigkeit, Suchvollständigkeit und Wahrheit eines aus Messungen angepassten Feldmodells sind getrennte Aussagen. Die beiden konstruierten Fälle belegen die Reduktion linearer Probleme in ihrem deklarierten Bereich, keine allgemeine Laufzeit- oder Wettbewerbsüberlegenheit, automatische vollständige Singularitätssuche oder Vollständigkeit außerhalb des Gitters und Gradlimits.

- [`DarbouxPolynomials.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxPolynomials.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxPolynomials.java | public final class DarbouxPolynomials { -->
- [`DarbouxVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/DarbouxVerifier.java | public final class DarbouxVerifier { -->
- [`DarbouxPolynomialsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/dynamics/DarbouxPolynomialsTest.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/dynamics/DarbouxPolynomialsTest.java | class DarbouxPolynomialsTest { -->
- [`DarbouxDiscovery.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/DarbouxDiscovery.java#L19) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/DarbouxDiscovery.java | public final class DarbouxDiscovery { -->
- [`DarbouxWorkflow.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/darboux/DarbouxWorkflow.java#L11) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/darboux/DarbouxWorkflow.java | public final class DarbouxWorkflow { -->
- [`DarbouxWorkflowTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/darboux/DarbouxWorkflowTest.java#L19) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/darboux/DarbouxWorkflowTest.java | class DarbouxWorkflowTest { -->
- [`DarbouxDomainCliTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/DarbouxDomainCliTest.java#L26) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/DarbouxDomainCliTest.java | class DarbouxDomainCliTest { -->

## Begrenzte Stammfunktionen und logarithmische Integralrekonstruktion

- **Hypothese.** Eine einfacher beschreibbare Ableitung oder logarithmische Ableitung kann über Stammfunktionen zusätzliche Originalgraphen liefern; direkte Integralrekonstruktion kann die numerische Differentiation verrauschter Beobachtungen vermeiden.
- **Umsetzungsstand.** `RegelsucheDiscovery.integrateEquation` delegiert skalare Stammfunktionen erster und zweiter Ordnung an den Mathematikkern. `logIntegralCandidateProvider` liefert einen optionalen, begrenzten Anbieter für vorzeichenkonsistente skalare Graphen. Optionale Seeds behalten Vorrang bei Einzelversuchen; die anschließende kanonische Paarbasis ist unabhängig von ihrem Präfix. Zusätzliche Seedpaare nutzen nur verbleibende, weiterhin gezählte Arbeit. Der gemeinsame Originaldatenfitter und beide Holdouts bleiben entscheidend. Explizit gruppierte Aufrufe werden vor der skalaren Anbieterarbeit abgewiesen. Die übrigen Ableitungs-, direkten und schwachen Integralvarianten liegen ausschließlich im optionalen Forschungsprofil `calculus-research`.
- **Befund.** In [Panel A und dem zusätzlichen Vergleich B](validated-strategies/RESULTS.md) steigt die saubere Wiedergewinnung gegenüber dem Standard mit logarithmischen Verfahren von 12/16 auf 14/16. Gegenüber dem bereits vorhandenen inversen Antwortpfad bleibt die saubere Auswahl bei 7/12; seine Ergänzung durch Log-Integral verbessert aber zwei verrauschte Exponentialkubik-Ziehungen um Faktor 41,31 beziehungsweise 343,06 im größeren der beiden externen NMSEs, ohne weiteren materiellen Verlust. Die erste Ableitung erhöht nach dem numerischen Fix die verrauschte Oracleabdeckung auf 14/16, aber nicht die ausgewählten 7/16 Treffer. Die zweite Ableitung verliert zwei verrauschte Treffer. Alle 540 Kalkülzeilen sind zweimal ausgeführt; die neue vollständige [Evidenz](validated-strategies/calculus-results/README.md) und die [Wiederherstellungsgrenzen](validated-strategies/RECOVERY.md) bleiben erhalten. Die [Integrationsprüfung vom 12. Dezember](log-integral-closure-20261212/README.md) reproduziert den Seed-bedingten SDK-Ausfall: Im konstruierten Acht-Seed-Fall verschiebt sich die benötigte Paarung auf Versuch 74 außerhalb des unveränderten 64er-Budgets. Nach der begrenzten Korrektur bestehen 26 gezielte Kontrollen; die historischen Studienwerte bleiben unverändert.
- **Folgerung.** Nur die begrenzte Stammfunktion und der belegte Log-Integralweg erhalten einen neuen Produktionszugang; die anderen Modi bleiben Forschung. Die Optionen ändern keinen Standard und begründen keine allgemeine Wettbewerbsüberlegenheit. Mehr Seed-Einzelversuche lassen bei gleichem Gesamtbudget weniger Paarversuche zu; eine monotone Erhaltung aller bisherigen Treffer wird nicht behauptet. Integration erhält zunächst eine Differentialidentität auf geeigneten Intervallen; nach freier numerischer Anpassung muss der neue Graph empirisch validiert werden.

- [`ScientificAntiderivatives.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificAntiderivatives.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificAntiderivatives.java | public final class ScientificAntiderivatives { -->
- [`LogIntegralEquationCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LogIntegralEquationCandidates.java#L26) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LogIntegralEquationCandidates.java | public final class LogIntegralEquationCandidates implements EquationCandidateProvider { -->
- [`LogIntegralEquationCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LogIntegralEquationCandidatesTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LogIntegralEquationCandidatesTest.java | class LogIntegralEquationCandidatesTest { -->
- [`LogIntegralDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/LogIntegralDiscoveryTest.java#L16) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/LogIntegralDiscoveryTest.java | class LogIntegralDiscoveryTest { -->

## Typisierte Portfolios der vorhandenen Formelanbieter

- **Hypothese.** Bereits getrennt geprüfte Kandidatenquellen müssen mit expliziter Reihenfolge, vollständigen lokalen Grenzen und gemeinsamer Fittingzulage über denselben konfigurierten Pfad erreichbar sein, damit Vergleiche ihre tatsächlichen Fähigkeiten erfassen können.
- **Umsetzungsstand.** `EquationProviderPlan` und das unveränderliche `EquationProviderPortfolio` ergänzen bidirektionale Suche, gelernte Antwortprojektionen, polynomiale Modulation, additive Knicke und Log-Integral. Die v2-Identität umfasst jede Grenze und die Reihenfolge; unbekannte oder doppelte Einträge werden verworfen. Die bestehende v1-Konfiguration, öffentliche Record-Form und Berichtbytes bleiben erhalten. SDK und CLI delegieren an die vorhandenen Kerne. [Konfiguration und Grenzen](../discovery/equation-provider-portfolios.md).
- **Befund.** Die gezielten Portfolio-, Codec- und CLI-Kontrollen prüfen echte Aufrufe aller fünf Quellen, kanonischen Transport, lokale Abschaltung und gruppierte Datengrenzen. Eine gegen den ursprünglichen Codec erzeugte v1-Fixture bleibt bytegleich. Die unabhängige Reviewprobe bestätigt zusätzlich 1.003 unveränderte Bytes eines nichtleeren v1-Berichts einschließlich Generatorbelegen und verbrauchter Arbeit. Die frühere Qualitätsbelege der einzelnen Quellen werden nicht zu einem neuen gemeinsamen Leistungswert addiert.
- **Folgerung.** Explizite optionale Integration. Das neue Portfolio besitzt ein gemeinsames Fitlimit von 150 Millionen Knotenbewertungen; lokale Vorverarbeitungseinheiten bleiben getrennt. Bestehende `none`- und `bidirectional`-Standards ändern sich nicht. Größere Strukturgrenzen und zusätzliche Quellen benötigen eigene Qualitäts- und Kostenvergleiche.

- [`EquationProviderPortfolio.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationProviderPortfolio.java#L39) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationProviderPortfolio.java | public record EquationProviderPortfolio(List<Entry> entries, EquationCandidateWorkBudget budget) -->
- [`EquationProviderPortfolioTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/EquationProviderPortfolioTest.java#L27) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/EquationProviderPortfolioTest.java | class EquationProviderPortfolioTest { -->

## Strukturrekonstruktion aus lokalen Reihen und gemischten Ableitungen

- **Hypothese.** Eine lokale Reihe kann die Form einer Gleichung eingrenzen, bevor die gemeinsame Parameterschätzung und Validierung beginnen.
- **Umsetzungsstand.** Der optionale Anbieter `structure-reconstruction` kombiniert Chebyshev-Approximation, Padé, Zweigpunkte, eine Koeffizientenrekursion, Gitterfolgen und mehrdimensionale lokale Modelle. Die bisherigen Profile bleiben unverändert.
- **Befund.** Im [gepaarten Versuch](structure-reconstruction-20261220/README.md) mit dem breiten Suchprofil steigt die Zahl strenger Treffer auf rauschfreien synthetischen Fällen von 43 auf 48 von 60. Bei 20 Fällen mit Trainingsrauschen besteht keine Variante. Auf 64 weiteren öffentlichen ERBench-Familien lösen beide Varianten dieselben 38 von 128 Fällen.
- **Folgerung.** Nur explizit zuschalten. Eine bessere Anpassung auf den Trainingsdaten kann eine korrekte Extrapolation verdrängen.

- [`LocalPowerSeries.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LocalPowerSeries.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LocalPowerSeries.java | public record LocalPowerSeries(double center, double radius, double[] coefficients) { -->
- [`LocalQuadratic.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LocalQuadratic.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LocalQuadratic.java | public final class LocalQuadratic { -->
- [`StructureReconstructionCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureReconstructionCandidates.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureReconstructionCandidates.java | public final class StructureReconstructionCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`StructureReconstructionCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructureReconstructionCandidatesTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructureReconstructionCandidatesTest.java | class StructureReconstructionCandidatesTest { -->

## Suche auf lokalen Koeffizienten und transformierten Beobachtungen

- **Hypothese.** Mehrere lokale Reihen, geschätzte Differentialgesetze und umkehrbare Transformationen können bisher fehlende Formeln liefern.
- **Umsetzungsstand.** `recursive-structure` ergänzt fünf einzeln prüfbare Verfahren als optionale Quelle für die gemeinsame Anpassung.
- **Befund.** Im [gepaarten Versuch](recursive-structure-20261220/README.md) erreicht die zusätzliche Quelle isoliert 33 von 45 rauschfreien synthetischen Fällen nach Validierung. Bei den 444 früheren Fehlschlägen findet sie einen Treffer, den die Vergleichsvariante bereits löst.
- **Folgerung.** Die Quelle bleibt optional. Die isolierte Rangliste genügt für eine Aussage zur Endauswahl nicht.

- [`RecursiveStructureCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveStructureCandidates.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveStructureCandidates.java | public final class RecursiveStructureCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`RecursiveStructureCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecursiveStructureCandidatesTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecursiveStructureCandidatesTest.java | class RecursiveStructureCandidatesTest { -->

## Verschachtelte mehrdimensionale Zerlegung und Umkehrketten

- **Hypothese.** Der Fehler einer nur teilweise invertierten Antwort ist ein unzuverlässiges Ausschlusskriterium. Getrennte Suchpfade und eine systematische Suche nach äußeren Funktionsketten könnten zusätzliche innere Formeln erreichen.
- **Umsetzungsstand.** Die optionalen Quellen `nested-decomposition` und `nested-chains` rekonstruieren portable Formelbäume auf der ursprünglichen Antwortskala.
- **Befund.** Im [gepaarten Versuch](nested-decomposition-20261221/README.md) liefert die getrennte Suche bei den 444 bisherigen Problemfällen sieben passende Rohvorschläge auf Fallebene. Nach dem gemeinsamen Fit bleiben fünf Fälle. Die Kettensuche erreicht auf einem zusätzlichen synthetischen Test auch sieben äußere Operationen.
- **Folgerung.** Beide Verfahren bleiben explizit zuschaltbar. Die Tiefenangabe begrenzt die Suche und garantiert keine vollständige Zerlegung.

- [`NestedDecompositionCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedDecompositionCandidates.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedDecompositionCandidates.java | public final class NestedDecompositionCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`NestedDecompositionCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NestedDecompositionCandidatesTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NestedDecompositionCandidatesTest.java | class NestedDecompositionCandidatesTest { -->

## Gekoppelte Teilbäume und Stabilität am Rand

- **Hypothese.** Zwei unabhängig transformierte Eingangsblöcke können gemeinsam vor einer äußeren Funktion rekonstruiert werden. Eine Prüfung jenseits der beobachteten Achsenextrema kann explosive Fortsetzungen erkennen.
- **Umsetzungsstand.** `coupled-subtrees` sucht gewichtete Summen und Produkte, auch bei gemeinsamen Variablen. `guarded-decomposition` aktiviert dieselbe Bereichsprüfung für die gemischte Zerlegung.
- **Befund.** Im [Vergleich gegen #1769](coupled-subtrees-20261221/README.md) erzeugte die isolierte Teilbaumsuche für 11 der 444 Fälle Vorschläge ohne externen Schwellentreffer. Die abschließende Bereichsprüfung verwarf in 13 Fällen Vorschläge und erhielt alle sieben Fälle mit passenden Rohformeln. Die kombinierte Auswahl steigt auf gezielten Paaren von 7 auf 28 aus 32. Auf 128 neuen ERBench-Ziehungen steigt sie allein durch die Stabilitätsvariante von 57 auf 58.
- **Folgerung.** Beide Quellen bleiben optional. Starke echte Wachstumsraten können ebenfalls abgewiesen werden.

- [`CoupledSubtreeCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledSubtreeCandidates.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledSubtreeCandidates.java | public final class CoupledSubtreeCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`CoupledSubtreeCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CoupledSubtreeCandidatesTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CoupledSubtreeCandidatesTest.java | class CoupledSubtreeCandidatesTest { -->

## Rekursive Zweige mit freien inneren Koeffizienten

- **Hypothese.** Eine Verzweigung kann erst zusammen mit ihrem Folgeausdruck einen messbaren Teil des Restfehlers erklären.
- **Umsetzungsstand.** `recursive-branches` bestimmt innere und äußere Gewichte gemeinsam und erprobt zusätzliche Funktionen früherer Zweige. Eine gemeinsame Projektion prüft je zwei aufeinanderfolgende Ebenen vor dem Verwerfen.
- **Befund.** In der [Untersuchung](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/recursive-branches-20261221/README.md) erzeugt der Anbieter in einer abschließenden Stichprobe mit zwei abhängigen Erweiterungen für drei von 24 Fällen einen passenden Rohkandidaten.
- **Folgerung.** Die Grammatik ist begrenzt. Die Quelle bleibt explizit zuschaltbar.

- [`RecursiveBranchCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveBranchCandidates.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveBranchCandidates.java | public final class RecursiveBranchCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`RecursiveBranchCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecursiveBranchCandidatesTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecursiveBranchCandidatesTest.java | class RecursiveBranchCandidatesTest { -->

## Produkte, freie Verschiebungen und Messrauschen

- **Hypothese.** Eine gemeinsame nichtlineare Anpassung beider Faktoren kann unbekannte Argumente samt Ursprüngen finden. Eine zusätzliche Prüfung mit zurückgehaltenen Anpassungszeilen kann bei Messrauschen sinnvolle Kandidaten zulassen.
- **Umsetzungsstand.** `shifted-factors` prüft Summen und Produkte, schätzt Verschiebungen der Argumente und der Antwort und erprobt eine robuste Nachanpassung. Die gemeinsame Endanpassung bleibt unverändert.
- **Befund.** In der [Vergleichsmessung](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/shifted-factors-20261221/README.md) entsteht kein zusätzlicher Treffer auf 444 historischen und 96 neuen ERBench-Fällen. Vor der rekursiven Suche gewinnt die Quelle 27 synthetische Treffer, verdrängt jedoch 31 von 47 früheren Erfolgen. Mit doppeltem Generierungsbudget und später Ausführung bleiben alle 47 erhalten.
- **Folgerung.** Die Quelle bleibt optional. Vor einer Standardaktivierung muss die Budgetverteilung bei gleichen Kosten geprüft werden.

- [`ShiftedFactorCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShiftedFactorCandidates.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShiftedFactorCandidates.java | public final class ShiftedFactorCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`ShiftedFactorCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ShiftedFactorCandidatesTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ShiftedFactorCandidatesTest.java | class ShiftedFactorCandidatesTest { -->

## Adaptive Entscheidung über den Ausbau von Teilbäumen

- **Hypothese.** Der Anpassungsfehler der Eltern kann anzeigen, wann das verbleibende Budget eher für verschobene Faktoren genutzt werden sollte.
- **Umsetzungsstand.** `adaptive-branches` prüft zunächst Brüche und quadratische Wechselwirkungen zweier transformierter Merkmale. Danach folgt bei Bedarf die fehlerabhängige Entscheidung zwischen Ausbau und Wechsel.
- **Befund.** Im [Vergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/adaptive-20261221/README.md) werden acht von acht neuen Produktfällen gelöst. Unter den 96 neuen ERBench-Ziehungen bleibt die Auswahl bei 50 Treffern.
- **Folgerung.** Die Strategie bleibt optional. Extrapolation und Verlust früherer Treffer sind bei jeder Änderung der Reihenfolge separat zu prüfen.

- [`AdaptiveBranchCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveBranchCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveBranchCandidates.java | public final class AdaptiveBranchCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`AdaptiveBranchCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveBranchCandidatesTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveBranchCandidatesTest.java | class AdaptiveBranchCandidatesTest { -->

## Abhängige Nenner und gemeinsame Zwischenwerte

- **Hypothese.** Wiederverwendete Kehrwerte können verkettete und verzweigte Brüche unter einem gemeinsamen Arbeitslimit zugänglich machen.
- **Umsetzungsstand.** Optionaler Aufruf über AdaptivePortfolio.linked mit gemeinsamem QR-System und vollständiger Vorwärtsprüfung.
- **Befund.** Im [Paarvergleich](linked-denominators-20261221/README.md) bleiben 20 von 444 historischen Treffern und 163 von 228 früheren unabhängigen Treffern erhalten. Bei 48 gezielten Strukturtests steigt die Zahl der Treffer von 9 auf 34.
- **Folgerung.** Nicht standardmäßig zuschalten. Vor einer Übernahme auf zusätzlichen ungezielten Aufgaben prüfen.
- [`LinkedDenominators.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedDenominators.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedDenominators.java | final class LinkedDenominators { -->
- [`LinkedDenominatorsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LinkedDenominatorsTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LinkedDenominatorsTest.java | class LinkedDenominatorsTest { -->

## Rekursive Rekonstruktion einer Modulationsfunktion

- **Hypothese.** Rekursive Zeitfenster und lokale Phasendifferenzen können eine explizite Funktion des Frequenzhubs liefern.
- **Umsetzungsstand.** Separater Java-Aufruf für gleichmäßig abgetastete reelle Einzelträger. Das Ergebnis enthält eine auswertbare Frequenzformel und eine kalibrierte Modulationsfunktion.
- **Befund.** Auf [108 Prüfkurven](linked-denominators-20261221/README.md) erreicht die FFT-Halbierung 72 Treffer. Die rekursive und die feste Kombination erreichen jeweils 96. Beide scheitern bei allen zwölf überlagerten Trägern.
- **Folgerung.** Zuerst Träger trennen. Für die Kombination ist kein Vorteil allein durch rekursive Teilung nachgewiesen.

- [`ModulationLawSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulationLawSearch.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulationLawSearch.java | public final class ModulationLawSearch { -->
- [`ModulationLawSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ModulationLawSearchTest.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ModulationLawSearchTest.java | class ModulationLawSearchTest { -->

## Freie Skalen und rekursiv erweiterte Nenner

- **Hypothese.** Frei angepasste Skalen und ein dritter Nennerterm erschließen weitere Quotienten. Die getrennte Prüfung beider Ränder könnte die Auswahl verbessern.
- **Umsetzungsstand.** Optionaler Portfolioaufruf mit gemeinsamer Parameterschätzung, robuster Nachanpassung und separater Intervallauswahl.
- **Befund.** Im [Paarvergleich](profiled-ratios-20261221/README.md) stieg die historische Trefferzahl von 18 auf 20 von 444. Die Randprüfung brachte keinen zusätzlichen historischen Treffer. Bei gleichen Obergrenzen stieg der Anpassungsaufwand um 36,5 %.
- **Folgerung.** Optional belassen. Vor einer Übernahme große Fehler begrenzen und die Kosten der zusätzlichen Fits reduzieren.

- [`ProfiledRatios.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProfiledRatios.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProfiledRatios.java | final class ProfiledRatios { -->
- [`IntervalSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IntervalSelection.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/IntervalSelection.java | public record IntervalSelection(EquationModel selected,int windows,int checks) { -->
- [`ProfiledRatiosTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ProfiledRatiosTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ProfiledRatiosTest.java | class ProfiledRatiosTest { -->

## Gemeinsame Teilbäume in Zähler und Nenner

- **Hypothese.** Gemeinsam angepasste Transformationen und höhere Rechengenauigkeit können bei knappen Fehlschlägen helfen.
- **Umsetzungsstand.** Optionale Quotienten- und Wurzelsuche mit dezimaler Nachrechnung und Interpolation auf diskreten Achsen.
- **Befund.** Im [Paarvergleich](shared-ratios-20261221/README.md) stieg die historische Trefferzahl von 14 auf 18 von 444. Auf 120 bisherigen Kontrollen blieben 85 Treffer erhalten. Auf 48 gezielt erzeugten Aufgaben stieg die Zahl von 6 auf 30.
- **Folgerung.** Optional belassen. Die historischen Gewinne beschränken sich auf zwei bekannte Familien.

- [`PreciseProjection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PreciseProjection.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PreciseProjection.java | final class PreciseProjection { -->
- [`SharedRatioSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedRatioSearch.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedRatioSearch.java | final class SharedRatioSearch { -->
- [`SharedRatioSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SharedRatioSearchTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SharedRatioSearchTest.java | class SharedRatioSearchTest { -->

## Extrapolation und Strukturdiagnose

- **Hypothese.** Eine punktweise Prüfung kann ungültige Vorhersagen begrenzen und gleichzeitig gültige Werte bewahren.
- **Umsetzungsstand.** Optionale Modellwahl und Vorhersage mit ausgewiesener Herkunft jedes Ersatzwertes.
- **Befund.** Im [Vergleich](stability-20261221/README.md) blieben alle 14 historischen Treffer erhalten. Der Wachstumsschutz senkte das 95. Perzentil des relativen Normfehlers von 10,75 auf 2,00, verschlechterte aber fünf Fälle. Von 430 ungelösten Aufgaben enthalten 317 variable Nenner.
- **Folgerung.** Formelauswahl unverändert lassen. Prognoseabsicherung je nach Einsatzzweck getrennt zuschalten.

- [`ExtrapolationGuard.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationGuard.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationGuard.java | public final class ExtrapolationGuard { -->
- [`ExtrapolationGuardTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ExtrapolationGuardTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ExtrapolationGuardTest.java | class ExtrapolationGuardTest { -->

## Adaptive Teilbaumsuche und Erhalt ursprünglicher Formeln

- **Hypothese.** Eine gute Formel kann durch erneute Anpassung verloren gehen.
- **Umsetzungsstand.** Optionale Kombination mit gemeinsamer Parameterschätzung, adaptiver Vertiefung und Validierung vor der Kürzung.
- **Befund.** Im [Paarvergleich](adaptive-portfolio-20261221/README.md) stieg die Zahl historischer Treffer von 10 auf 14 von 444. Auf 120 neuen Aufgaben blieb sie bei 85. Die Zahl nicht endlicher relativer Normfehler stieg historisch von 10 auf 11.
- **Folgerung.** Optional belassen und die Extrapolation absichern.

- [`AdaptivePortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolio.java | public final class AdaptivePortfolio implements EquationCandidateProvider.SingleSeries { -->
- [`ResidualBlocks.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualBlocks.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualBlocks.java | public final class ResidualBlocks { -->
- [`AdaptivePortfolioTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolioTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptivePortfolioTest.java | class AdaptivePortfolioTest { -->

## Mehrdeutige Phasen und drei gekoppelte Blöcke

- **Hypothese.** Mehrere Umkehrzweige und ein gemeinsam bestimmter Nenner können zusätzliche Formelstrukturen erschließen.
- **Umsetzungsstand.** `phase-blocks` prüft zwei freie Phasenkoeffizienten und faktorisierbare Zähler über einem dritten Block.
- **Befund.** Die [isolierte Prüfung](phase-blocks-20261221/README.md) liefert 56 von 96 synthetischen Treffern und keinen der 444 historischen Fälle. Im gemeinsamen Vergleich steigen die synthetischen Treffer von 48 auf 64. Auf den historischen Fällen bleiben beide Varianten bei 10.
- **Folgerung.** Nur explizit zuschalten. Eine Verbesserung über das gesamte Spektrum ist nicht belegt.

- [`PhaseBlockCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PhaseBlockCandidates.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PhaseBlockCandidates.java | public final class PhaseBlockCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`PhaseBlockCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PhaseBlockCandidatesTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PhaseBlockCandidatesTest.java | class PhaseBlockCandidatesTest { -->

## Gemeinsame Blockgleichungen und familienweise Kandidatenauswahl

- **Hypothese.** Eine aus früheren Treffern gelernte Reihenfolge kann bei fester Arbeit mehr passende Teilbäume erreichen. Die Auswahl soll den besten Validierungskandidaten vor der Kürzung berücksichtigen.
- **Umsetzungsstand.** `joint-blocks` bestimmt zwei affine Blöcke über eine gemeinsame Gleichung. FamilyShortlist prüft den vollständigen Rang und reserviert Plätze je Modellfamilie.
- **Befund.** Der [Paarvergleich](joint-grammar-20261221/README.md) trennt Auswahl, Grammatiktransfer und Kandidatengewinn.
- **Folgerung.** Beide Verfahren bleiben explizit zuschaltbar. Häufigkeiten dürfen nur aus unabhängigen früheren Aufgaben stammen.

- [`JointBlockCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointBlockCandidates.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointBlockCandidates.java | public final class JointBlockCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`JointBlockCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/JointBlockCandidatesTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/JointBlockCandidatesTest.java | class JointBlockCandidatesTest { -->
- [`FamilyShortlist.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FamilyShortlist.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FamilyShortlist.java | public record FamilyShortlist(List<RankedEquation> entries, RankedEquation selected, int eligibleFamilies) { -->

## Verschachtelte Phasen und Messrauschen

- **Hypothese.** Eine transformierte Eingangsgröße und eine robuste Anpassung an die Messwerte können falsche Phasenzweige bei verschachtelten Schwingungen ausschließen.
- **Umsetzungsstand.** `AdaptivePortfolio.reversible(learned, sources, AdaptiveInverseCandidates.nestedPhase())` aktiviert die Erweiterung im bisherigen Budget. Sie erprobt Sinus, Kosinus und tanh für jeweils eine Koordinate und verfeinert die Parameter mit bis zu fünf gewichteten Gauss-Newton-Schritten.
- **Befund.** Im [Vergleich bei gleichen Obergrenzen](../../research/benchmarks/nested-phase/RESULTS.md) lösen alle drei Varianten dieselben 38 von 444 historischen Aufgaben. Auf 360 synthetischen Fällen steigen die strengen numerischen Treffer von 130 über 164 mit zwei Ankern auf 220. Bei verrauschtem Training erreichen 101 statt 4 von 120 Fällen einen RMSE bis 0,0001. Keiner erfüllt die strenge Punkttoleranz.
- **Folgerung.** Für passende Schwingungen optional einsetzen. Andere Amplituden und Rauschstärken sind offen. Die historische Bilanz rechtfertigt keine neue Einreichung.

## Adaptive Inverssuche mit alternativen Zweigen

- **Hypothese.** Wiederverwendete Projektionen erlauben mehr Teilbaumpaare und eine robuste Gewichtung berücksichtigt die Fehlerverstärkung einer Umkehrung.
- **Umsetzungsstand.** `adaptive-inverse` prüft unbekannte Summanden und Faktoren, alternative Zweige und lokal gewichtete Fits. `AdaptiveInverseCandidates.dualAnchors()` teilt die 196 Phasenpaare auf weit und eng liegende Messpunkte auf.
- **Befund.** Der [Paarvergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/adaptive-inverse-20261221/README.md) trennt externe Treffer, Fehler und isolierte Beiträge. Im [Vergleich der Phasenanker](../../research/benchmarks/dual-phase-anchors/RESULTS.md) gewinnt die ausgewählte Formel bei gleichem Budget 35 von 240 neuen Aufgaben hinzu. Bei den 444 historischen Aufgaben bleiben im untersuchten Suchprofil dieselben sieben Treffer erhalten.
- **Folgerung.** Die Strategie bleibt optional. Bereichsproben und die Validierung auf zurückgehaltenen Daten bleiben erforderlich.

- [`AdaptiveInverseCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveInverseCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveInverseCandidates.java | public final class AdaptiveInverseCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`AdaptiveInverseCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveInverseCandidatesTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveInverseCandidatesTest.java | class AdaptiveInverseCandidatesTest { -->

## Rekursive Eingaben und inverse Zielpfade

- **Hypothese.** Umkehrbare äußere Operationen können eine nichtlineare Suche auf ein lineares Koeffizientenproblem reduzieren.
- **Umsetzungsstand.** `inverse-tree` kombiniert zwei rekursiv erzeugte Eingaben, quadratische Terme, inverse Pfade und alternative Klammerungen.
- **Befund.** Der [Paarvergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/inverse-tree-20261221/README.md) trennt Kandidatengewinn und Auswahl.
- **Folgerung.** Nur explizit zuschalten. Der Hauptzweig einer Umkehrfunktion deckt keine beliebigen Verzweigungen ab.

- [`InverseTreeCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseTreeCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseTreeCandidates.java | public final class InverseTreeCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`InverseTreeCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseTreeCandidatesTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseTreeCandidatesTest.java | class InverseTreeCandidatesTest { -->

## Rekursive Nenner und Extrapolation

- **Hypothese.** Zusätzliche Nennerterme können fehlende Kandidaten liefern. Die Prüfung mehrerer innerer Bereiche und äußerer Fortsetzungen soll zwischen ähnlich passenden Formeln unterscheiden.
- **Umsetzungsstand.** `recursive-denominator` erzeugt gekoppelten Zähler und Nenner. `ExtrapolationAudit` untersucht Wiederanpassung, Wachstum, mögliche Pole und Uneinigkeit der Vorhersagen.
- **Befund.** Im [Vergleich](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/extrapolation-20261221/README.md) steigen die synthetischen Treffer von 20 auf 66. Alle drei zusätzlichen ERBench-Treffer entstehen schon bei der einfachen Validierungsauswahl.
- **Folgerung.** Beide Komponenten bleiben optional. Numerische Proben allein belegen keine Identität.

- [`RecursiveDenominatorCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveDenominatorCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveDenominatorCandidates.java | public final class RecursiveDenominatorCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`RecursiveDenominatorCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecursiveDenominatorCandidatesTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RecursiveDenominatorCandidatesTest.java | class RecursiveDenominatorCandidatesTest { -->
- [`ExtrapolationAudit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationAudit.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationAudit.java | public final class ExtrapolationAudit { -->
- [`ExtrapolationAuditTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ExtrapolationAuditTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ExtrapolationAuditTest.java | class ExtrapolationAuditTest { -->

## Anpassungsbasierter Austausch zwischen Formelanbietern

- **Hypothese.** Ein begrenztes gemeinsames Größen-/Fehlerarchiv und die Weitergabe ungenutzter Arbeit können die Zusammenarbeit komplementärer Anbieter ermöglichen, ohne Validierungsdaten zur Suchsteuerung zu verwenden.
- **Umsetzungsstand.** Die ausdrückliche Zuteilung `INTERACTIVE` führt jeden Anbieter einmal in Aufruferreihenfolge aus. Nach jeder Stufe erhalten folgende Anbieter bereits auf Anpassungsdaten gefittete portable Formeln. Tatsächlich verbleibende Kandidaten-, Fit- und instrumentierte Generierungsbudgets werden unter den verbleibenden Stufen geteilt; alle Abbuchungen erreichen dasselbe globale Konto. Die bisherigen beiden Modi bleiben unverändert. [Vertrag und Reproduktion](hybridsr-interaction-20261212/README.md).
- **Befund.** Die anfänglichen 23 gezielten Maven-Tests und die nachfolgende Kontrolle zur überlaufenden Pareto-Front bestehen unter Java 25. Sie prüfen tatsächliche Formelweitergabe, unveränderliche Snapshots, alle drei Restbudgets, globale Grenzen, getrennte Reservierungsmodi, unveränderte Archive bei geänderten Holdouts, Anbieterfehler und Abbruch. Die bisherigen FAIR-/SEQUENTIAL-Kontrollen bestehen unverändert. Im anschließenden [eingefrorenen Vergleich](dynamic-sparse-20261212/README.md) mit 252 Suchen bleiben alle sieben Arme bei 10/18 sauberen numerischen Treffern. INTERACTIVE verbraucht in Vorwärtsreihenfolge rund 51% mehr Fit-Knotenarbeit als FAIR, ohne hier bessere ausgewählte Modelle.
- **Folgerung.** Der neue explizite Modus schließt eine Interaktionslücke, belegt aber keinen allgemeinen Qualitätsvorteil. Reihenfolge- und Kosteneffekte bleiben in den Rohdaten sichtbar; Standards werden unverändert beibehalten. Es handelt sich nicht um vollständige adaptive HybridSR-Orchestrierung oder eine Wandzeitgrenze.

- [`FittingFormulaArchive.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FittingFormulaArchive.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FittingFormulaArchive.java | final class FittingFormulaArchive { -->
- [`InteractiveProviderPipelineTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InteractiveProviderPipelineTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InteractiveProviderPipelineTest.java | class InteractiveProviderPipelineTest { -->

## Wachsendes Sparse-Wörterbuch aus angepassten Formeln

- **Hypothese.** Wiederholte Erweiterung einer begrenzten Termbibliothek aus angepassten Formeln und ausgewählten Teilstrukturen kann Ausdrucksklassen erreichen, die eine unveränderte Anfangsbasis verfehlt. Grundlage ist [HybridSR, arXiv:2612.12051v1, §3.1](https://arxiv.org/abs/2612.12051v1); bestehende Sparse-Fitter werden wiederverwendet.
- **Umsetzungsstand.** `DynamicSparseEquationCandidates` erzeugt sparse Summen und Produkte im Lograum über portable Bäume. Greedy Vorauswahl, vorhandenes pivotiertes QR, endliche Kompositionen, Originalskalen-Replay sowie getrennte Generierungs-/Algebragrenzen halten jede Suche begrenzt. `maxRounds=0` ist die feste Ablation. `dynamic-sparse` ist über die vollständige typisierte Konfiguration und die echte binäre CLI erreichbar. Alle Vorschläge durchlaufen den vorhandenen gemeinsamen Fitter und dieselben Holdouts.
- **Befund.** 44 gezielte Kern-/Konfigurations-/Codec-/CLI-Tests bestehen unter Java 25 mit strenger Kompilierung. Der [vorab eingefrorene Vergleich](dynamic-sparse-20261212/protocol.md) umfasst 36 Fälle und sieben Arme: alle erreichen 10/18 saubere numerische Wiedergewinnungen und 14/36 Fälle unter 1% externer NMSE. Kein ausgewählter Qualitätsgewinn; Wachstum erhöht die Arbeitszähler. Die direkte Fähigkeitskontrolle zeigt bessere Vorschläge für eine konstruierte Exponentialkomposition. Die getrennte 72-Läufe-Stufendiagnose reproduziert alle Auswahlen, findet keine verlorenen exakten Rohvorschläge und behält einen negativen Abdeckungseffekt: ein fixer <=1%-Providerfall geht unter Wachstum verloren, während der native Gewinner exakt bleibt.
- **Folgerung.** Begrenzte experimentelle Zusatzoption, kein neuer Standard und kein Wettbewerbsbeleg. Der Engpass liegt hier überwiegend bereits in der eingeschränkten/greedy Vorschlagssuche; neue exakte Klassen fehlen vor der gemeinsamen Anpassung. Der folgende separate QR-/Beam-Vergleich setzt den daraus abgeleiteten Suchschritt um; diese spätere Änderung wird den ursprünglichen Ergebnissen nicht rückwirkend zugerechnet. CV-/Extrapolationsauswahl benötigt weiterhin getrennte Qualifikation.

- [`DynamicSparseEquationCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationCandidates.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationCandidates.java | public final class DynamicSparseEquationCandidates implements EquationCandidateProvider { -->
- [`DynamicSparseEquationRun.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationRun.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationRun.java | final class DynamicSparseEquationRun { -->
- [`DynamicSparseEquationStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationStudyTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparseEquationStudyTest.java | class DynamicSparseEquationStudyTest { -->
- [`DynamicSparsePipelineDiagnosisTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparsePipelineDiagnosisTest.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparsePipelineDiagnosisTest.java | class DynamicSparsePipelineDiagnosisTest { -->

## Begrenzte QR-Auswahl alternativer Sparse-Trägermengen

- **Hypothese.** Korrelierte Ersatzterme können die greedy Auswahl nützlicher kleiner Trägermengen verdecken. Eine endliche Korrelationsvorauswahl mit tatsächlichen QR-Probe-Fits und wenigen alternativen Trägermengen kann diese verfrühte Festlegung teilweise beheben.
- **Umsetzungsstand.** `Limits.withBeam(width, shortlist)` ergänzt die dynamische Termbibliothek explizit. Probe-Fits belasten denselben lokalen Algebraetat; kanonisch sortierte Spaltenmengen verhindern mehrfache Prüfung von Permutationen. Maximal 16 Mengen und 32 Erweiterungen je Schritt sind zulässig. Die bisherige 1/1-Konfiguration, Standards und kanonischen Bytes bleiben erhalten. [Mechanismus und Grenzen](dynamic-sparse-beam-20261212/README.md).
- **Befund.** Der neue vorab eingefrorene Vergleich führt 192 Suchen auf sechs Korrelations-/Maskierungsfamilien mit neuen Seeds, Rauschen und Wachstumsgrenzen 0/2 durch. Je Wachstumsstratum steigt die numerische Roh-/Common-Fit-/Provider-Abdeckung von 0/24 auf 2/24 für 1/8-QR und 4/8-Beam; die exakte ausgewählte Trefferzahl bleibt in allen Armen 10/24, weil die starke native Referenz diese Fälle bereits löst. Im Providerteilbestand stehen bei 4/8 gegen Greedy 24 verbesserten Fehlern neun Verschlechterungen gegenüber. Die Frequenz-Negativklasse bleibt ungelöst. 47 aktuelle gezielte Tests plus die neue Panelprüfung bestehen unter Java 25; die ursprünglichen 252/72 Rohdaten und Quellstände bleiben separat erhalten.
- **Folgerung.** Konkrete beschränkte Abdeckungslücke geschlossen, ohne allgemeinen oder ausgewählten Leistungsgewinn zu behaupten. 1/8 erreicht hier dieselben Trefferschwellen mit deutlich weniger Arbeit als 4/8. Beide bleiben ausdrückliche Optionen; größere Breite kann schwächere Extrapolation oder Budgetverdrängung erzeugen und begründet keinen Standardwechsel.

- [`DynamicSparseSupportBeam.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseSupportBeam.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicSparseSupportBeam.java | final class DynamicSparseSupportBeam { -->
- [`DynamicSparseSupportBeamTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparseSupportBeamTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparseSupportBeamTest.java | class DynamicSparseSupportBeamTest { -->
- [`DynamicSparseBeamStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparseBeamStudyTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DynamicSparseBeamStudyTest.java | class DynamicSparseBeamStudyTest { -->

## Feste faire Reservierungen für optionale Formelanbieter

- **Hypothese.** Gleichmäßig reservierte Kandidaten- und Auswertungsanteile verhindern, dass ein früher Anbieter die gesamte gemeinsame Erweiterungszulage verbraucht.
- **Umsetzungsstand.** `EquationCandidateBudget.withAllocation(FAIR)` reserviert feste Anteile pro Anbieter und optionaler rekursiver Stufe. Reste werden anhand stabiler Kennungen verteilt, ungenutzte Anteile nicht neu vergeben. Alte Konstruktoren und die sequentielle Vorgabe bleiben erhalten. Instrumentierte Generatoroperationen besitzen eine getrennte Reservierung; sie werden nicht zu den Baumauswertungen des gemeinsamen Fitters addiert. Uninstrumentierte Callbackarbeit bleibt außerhalb dieser Zähler.
- **Befund.** Im [eingefrorenen Vergleich](validated-strategies/portfolio/README.md) steigt die saubere Wiedergewinnung bei Potenzen zuerst von 0/6 auf 4/6; bei umgekehrter Reihenfolge fällt sie von 6/6 auf 4/6. Alle Arme besitzen gleiche Obergrenzen. Zwei neue Läufe mit jeweils 126 Suchen bestätigen alle fünf historischen Rohdatenprüfsummen und sämtliche deterministischen Replayfelder. Die alternativen Auswahlregeln rechtfertigen keinen neuen Produktionsselektor.
- **Folgerung.** FAIR ist eine ausdrückliche Option gegen Verdrängung, kein allgemein besserer Standard. Der Leistungsvergleich erhält beide Reihenfolgen, verlorene Treffer, ungenutzte Reserven und sämtliche Arbeitszähler.

- [`EquationCandidateBudget.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidateBudget.java#L55) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationCandidateBudget.java | public EquationCandidateBudget withAllocation(Allocation mode) { -->
- [`FairProviderBudgetTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FairProviderBudgetTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FairProviderBudgetTest.java | class FairProviderBudgetTest { -->

## Allgemeine Discovery für geordnete Programmpläne

- **Hypothese.** Geprüfte Potenz-, Scalar-, Scratch-, Effekt- und Bytefolgenkerne können über denselben registrierten Discovery-Zugang allgemeine Originalprogramme verbessern, ohne offene Aufruferpflichten als erfüllt zu behandeln.
- **Umsetzungsstand.** `program-plan@v1` erzeugt Zielpläne aus typisierten Originalregionen, prüft sie unabhängig und vergleicht ihre Strukturkosten mit dem Original. Der bestehende Katalog, Runner, CLI-Aufruf und die Web-Domain-Workbench mit expliziter Host-Allowlist werden verwendet. `OPEN` bleibt `INCONCLUSIVE`; ausdrückliche Annahmen bleiben `CALLER_CONTRACT`, ohne Java-Apply-Berechtigung.
- **Befund.** Die [unabhängigen Programmfamilien](program-plan-discovery.md) prüfen geordnete Zustandsmaschinen, Statistik-Folds, Codec-Puffer, Parser-Effekte und Serialisierung. Veränderte Effekte, Alias-Konflikte, Snapshot-Versionen, Reset-Mengen und Chunk-Verträge werden verworfen. 25 zusätzliche direkte Kerntests prüfen dieselben Familien ohne SDK-Adapter; eine damit gefundene stille Abrundung von JSON-Zählern und Exponenten ist behoben. Die Kosten sind Strukturmaße, keine Laufzeitmessungen.
- **Folgerung.** Die bisherigen Kerne sind damit über einen allgemeinen Programmplan-Zugang auffindbar. Java-Quellprojektion, konkrete Ownership-Belege und gemessene Backend-Auswahl bleiben getrennte Aufgaben; die untypisierte algebraische Domain erhält keine impliziten Speicherverträge.

- [`ProgramPlanPlanner.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/program/ProgramPlanPlanner.java#L17) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/program/ProgramPlanPlanner.java | public final class ProgramPlanPlanner { -->
- [`ProgramPlanTransport.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/program/ProgramPlanTransport.java#L11) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/program/ProgramPlanTransport.java | static void check(ProgramPlan source) { -->
- [`ProgramPlanCosts.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/program/ProgramPlanCosts.java#L75) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/program/ProgramPlanCosts.java | static Cost cost(Region source, Target target, CertificateWork work) { -->
- [`ProgramPlanDomainProvider.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ProgramPlanDomainProvider.java#L11) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ProgramPlanDomainProvider.java | public final class ProgramPlanDomainProvider implements DiscoveryDomainProvider { -->
- [`ProgramPlanDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ProgramPlanDiscoveryTest.java#L24) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ProgramPlanDiscoveryTest.java | class ProgramPlanDiscoveryTest { -->

- [`ProgramPlanTransportTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/program/ProgramPlanTransportTest.java#L19) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/program/ProgramPlanTransportTest.java | class ProgramPlanTransportTest { -->

## Explizit konfigurierte externe Formelvorschläge

- **Hypothese.** Ein explizit angebundenes Modell kann aus Anpassungsdaten zusätzliche Formelstrukturen liefern, die anschließend durch denselben Anpasser und dieselben Holdouts wie lokale Kandidaten geprüft werden. Ein Nutzen für die Entdeckung muss gesondert verglichen werden.
- **Umsetzungsstand.** `RegelsucheDiscovery.configuredFormulaProvider` delegiert an die SDK-Fabrik `ConfiguredFormulaProposals.create` und verbindet eine vollständig vorgegebene Chat-Completions-URI, Modellkennung und Authorization-Supplier mit der bestehenden Anbieterschnittstelle. Zeilen, Anfrage- und Antwortbytes, Anfrageslots, Formelstruktur und Zeit für die vollständige HTTP-Antwort sind begrenzt. Nur typisierte JSON-Bäume werden angenommen; mathematische Auswertung und Anpassung bleiben im Kern.
- **Befund.** Elf lokale HTTP- und SDK-Tests bestehen einschließlich Chunked-Überlauf, langsamem Body nach erfolgreichen Headern, Redirect-Verweigerung, Schemafehlern und gemeinsamer Parameteranpassung. Die strenge Kompilierung ist erfolgreich. Es wurde kein externer Modelldienst aufgerufen. [Vertrag, Grenzen und Reproduktion](configured-formula-proposals.md).
- **Folgerung.** Der Zugang bleibt ausdrücklich optional. Die Tests belegen die Integration und ihre Grenzen, keinen Qualitätsgewinn. Ein vorab festgelegter Vergleich mit unabhängigen Familien und einem konkreten Modell steht aus.

- [`ConfiguredFormulaProvider.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ConfiguredFormulaProvider.java#L36) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ConfiguredFormulaProvider.java | public final class ConfiguredFormulaProvider implements EquationCandidateProvider, AutoCloseable { -->
- [`ConfiguredFormulaProposals.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ConfiguredFormulaProposals.java#L8) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ConfiguredFormulaProposals.java | public final class ConfiguredFormulaProposals { -->
- [`ConfiguredFormulaProviderTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/ConfiguredFormulaProviderTest.java#L31) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/ConfiguredFormulaProviderTest.java | class ConfiguredFormulaProviderTest { -->
- [`ConfiguredFormulaProposalsTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ConfiguredFormulaProposalsTest.java#L17) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ConfiguredFormulaProposalsTest.java | class ConfiguredFormulaProposalsTest { -->

## Rekursive Formelentwicklung mit gemeinsamer Parameteranpassung

- **Hypothese.** Wiederholte Änderungen beliebiger Teilbäume können Strukturen erreichen, die bei einmaligen Antwortschablonen fehlen, wenn innere Parameter und äußere affine Koeffizienten gemeinsam aus Anpassungsdaten geschätzt werden.
- **Umsetzungsstand.** `withRecursiveFormulaSearch` aktiviert begrenzte Mutation, Beschneidung und Rekombination portabler Formelbäume. Eigene Anbieter erhalten über denselben öffentlichen SDK-Pfad ausschließlich unveränderliche Anpassungsdaten und ein explizites Budget. Ein gemeinsamer Anpasser und die bisherigen beiden Holdouts prüfen die Kandidaten. Bestehende Profile und Konstruktoren bleiben erhalten.
- **Befund.** Die lokale Maven-Qualifikation besteht 35 Tests einschließlich dreier Review-Regressionen, zweier SDK-Tests und des [vorab festgelegten gepaarten Vergleichs](recursive-formula-search/README.md). Bei gleichen Kandidaten- und Auswertungsobergrenzen fällt die vollständige Wiedergewinnung gegenüber einmaligen Wurzelerweiterungen von 6/12 auf 3/12 Signalziehungen; die Kandidatenabdeckung fällt ebenso. Alle drei Ziehungen einer weiteren verschachtelten Familie erhalten kleinere Fehler, erreichen aber den strengen Grenzwert nicht. Affine Kontrollen bleiben bei 3/3, unabhängiges Rauschen bei 0/3. Die rekursive Suche verbraucht 351,96 statt 313,96 Millionen Baumauswertungen. Alle 36 Einzelzeilen bleiben nach der Aufteilung in Hilfsmethoden außerhalb der Wandzeit exakt reproduzierbar.
- **Folgerung.** Die Erweiterung bleibt ausdrücklich optional. Der negative Primärbefund begründet keinen Standardwechsel. Weitere Suchsteuerung benötigt neue unabhängige Aufgaben; eine externe Wettbewerbsrangfolge wird nicht behauptet.

- [`RecursiveFormulaSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveFormulaSearch.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecursiveFormulaSearch.java | public final class RecursiveFormulaSearch implements EquationCandidateProvider { -->
- [`ScientificFormulaFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java | public final class ScientificFormulaFit { -->
- [`EquationCandidatePipelineTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/EquationCandidatePipelineTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/EquationCandidatePipelineTest.java | class EquationCandidatePipelineTest { -->

## Regularisierte Gleichungen für kleine Stichproben

- **Hypothese.** Eine schwache Dämpfung linearer Terme und eine stärkere Dämpfung von Produkten und Quadraten können bei kleinen Stichproben besser vorhersagen als die bisherige stabile Auswahl.
- **Umsetzungsstand.** `cv_regularized` passt bis zu drei weitere Modelle in jedem Trainingsfold an. Die konkurrierende lineare Regression, die symbolischen Regeln und die Prüfung des endgültigen Fits bleiben erhalten.
- **Befund.** Im [gepaarten Versuch](../../research/srbench/REGULARIZED.md) steigt das Test-R² auf 26 weiteren Vineyard-Zeilen von 0,5031 auf 0,7250. Auf 20 Aufteilungen der kleinen Tabelle sinkt der Median von 0,5942 auf 0,3681. Auf vier weiteren Tabellen ergeben sich sechs Verbesserungen, vier Gleichstände und zwei Verschlechterungen gegenüber `cv_stable`.
- **Folgerung.** Die Erweiterung bleibt optional. Gerade bei geringer Streuung der Testziele können trotz niedriger interner Fehler einzelne Vorhersagefehler das R² stark verschlechtern.

- [`RegularizedResponseSurfaces.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RegularizedResponseSurfaces.java#L25) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RegularizedResponseSurfaces.java | public static Map<String, EquationModel> fit(double[][] x, double[] y) { -->
- [`RepeatedEquationValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java#L138) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java | public static Result fitRegularized(double[][] x, double[] y, EquationSearchOptions options) { -->
- [`RegularizedResponseSurfacesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RegularizedResponseSurfacesTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RegularizedResponseSurfacesTest.java | class RegularizedResponseSurfacesTest { -->

## Stabilität der neu angepassten Gleichung

- **Hypothese.** Der Vergleich des letzten Fits mit den sechs Teilmodellen erkennt instabile Extrapolationen, die eine gute interne Bewertung der Auswahlregel verdeckt.
- **Umsetzungsstand.** Die Option `cv_stable` verlangt an allen Trainingszeilen und an vorzeichenerhaltend verschobenen Randpunkten die Unterstützung von mindestens vier Teilmodellen derselben Regel. Der Adapter meldet verworfene Regeln samt ursprünglichen Validierungsfehlern.
- **Befund.** In der [vollständigen Nachrechnung](../../research/srbench/REFIT_STABILITY.md) steigen zwei von 50 Test-R²-Werten, einer sinkt und 47 bleiben gleich. Bei Vineyard mit Seed 8 steigt das R² von −24,7846 auf −0,1235. Bei Seed 10 fällt es von −0,4022 auf −1,3308. Auf 26 zuvor ungesehenen Vineyard-Eingaben erreichen beide CV-Verfahren 0,5031 und PySR 0,5202.
- **Folgerung.** Die Prüfung reduziert einen schweren Einzelfehler, bietet aber keine Garantie für die neue Formel. Sie bleibt optional.

- [`RefitStability.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefitStability.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefitStability.java | final class RefitStability { -->
- [`repeats.py`](../../research/srbench/repeats.py#L45) <!-- strategy-code: research/srbench/repeats.py | def split_input(name, x, y, columns, seed, cache): -->

## Wiederholte Kreuzvalidierung für die Gleichungssuche

- **Hypothese.** Wiederholte interne Vorhersagen und eine konkurrierende lineare Regression verringern Fehler der Modellauswahl bei kleinen Stichproben.
- **Umsetzungsstand.** Der Mathematikkern vergleicht vier symbolische Regeln mit optionaler linearer Regression in zwei dreifachen Kreuzvalidierungen. CLI, SDK und CAVA bieten `cv_symbolic`, `cv`, `cv_stable` und `cv_regularized` an. `ConfiguredEquationValidation` erzeugt sechs frische Folds und einen frischen endgültigen Suchlauf mit jeweils derselben vollständigen Providerzulage. Der alte `Result` bleibt unverändert; `DetailedResult` enthält zusätzlich die endgültige symbolische Rangliste und verfügbare vollständige Referenzfits. Der [Maven-Vergleich](../../research/srbench/README.md#wiederholte-kreuzvalidierung) dokumentiert die ursprünglichen Varianten.
- **Befund.** Auf 20 zusätzlichen Vineyard-Aufteilungen steigt das mediane Test-R² von −0,3478 auf 0,5942. In 15 Fällen gewinnt intern die lineare Regression. Der schlechteste Wert bleibt −24,7846. Auf Shear Flow bleibt das R² bei 1,0000. Auf zwölf weiteren PMLB-Aufteilungen liegt die neue Auswahl neunmal gleichauf mit OLS und dreimal darunter. [Ergebnisse und Gegenbeispiel](../../research/srbench/CROSS_VALIDATION.md)
- **Folgerung.** Beide Varianten bleiben optional. Die nach der Auswahl erneut angepasste Formel kann außerhalb des Trainingsbereichs stark abweichen.

- [`RepeatedEquationValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java | public final class RepeatedEquationValidation { -->
- [`RepeatedEquationValidationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidationTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidationTest.java | class RepeatedEquationValidationTest { -->

## Vollständige Formelkandidaten über srbf und CAVA transportieren

- **Hypothese.** Der vorhandene Java-25-SDK-Solver lässt sich ohne zweite mathematische Implementierung an die originalen Benchmark-Schnittstellen anbinden, wenn Installation, endgültiger Kandidatenbestand und Ausdruckssemantik überprüfbar bleiben.
- **Umsetzungsstand.** Die optionale CLI-Ausgabe `--export-candidates true` liefert die vollständige endgültige Rangliste und den bisherigen Auswahlrang. Der neue srbf-Worker verwendet die bestehende CAVA-Brücke; externe Punkte und Katalogmetadaten gelangen nicht in den Fit. Beide Installationen prüfen Java-Version, Quellen und Artefakte. Die srbf-spezifische Schreibweise für `sign` erhält die IEEE-Ergebnisse einschließlich beider Nullvorzeichen und lässt die Standardengine unverändert. Der vollständige CV-Export ist jetzt für alle vier Auswahlregeln verfügbar: symbolische Rangliste gefolgt von verfügbaren linearen, Ridge-, Interaktions- und quadratischen Referenzfits. Poolindex, symbolischer Rang und Herkunft bleiben getrennt. Python bestätigt die kanonische Providerkonfiguration und löscht alte Fitdaten vor einem neuen Versuch.
- **Befund.** Die [gebundene Qualifikation](../../research/srbf/qualification.json) dokumentiert 14 Python- und elf gezielte Java-Tests, zwölf offline installierte Maven-Module, einen echten Socket-Lauf mit 94 finalen Kandidaten und den unveränderten srbf-Kompatibilitätscheck: alle 14 Schritte bestehen, alle 195 beziehungsweise 156 Kandidaten der zwei neu gezogenen Nguyen-Aufgaben werden gelesen. Fünf Ausdrücke an je 4.208 Grenzwerten bestehen im originalen Judge die `sign`-Kontrolle. Eine unabhängige Prüfung ergänzt 90 Grenzkontrollen. Die beiden Framework-Aufrufe vor und nach der Korrektur verwenden neue Samples und sind kein gepaarter Leistungsvergleich.
- **Ergänzender Integrationsbefund vom 12. Dezember.** 40 gezielte Java-Tests und 63 Python-Tests mit 47 Subtests bestehen, einschließlich tatsächlicher Java-Providerfits, aller vier CV-Auswahlen und eines echten srbf-Workers. Eine unabhängige Nachprüfung bestätigt zusätzlich 20 Transporttests. Die Kontrollen prüfen sieben frische Zulagen, Referenzgewinner mit symbolischem Rang null, vollständige finale Pools, eindeutige Diagnosefelder, Clone-/Refit-Verhalten und dass externe Validierungsdaten oder Metadaten nicht in den Fit gelangen. Dies ist ein Schnittstellen- und Kompatibilitätsnachweis.
- **Anschließende Vollqualifikation.** Die [vorab abgegrenzte Nachprüfung](../../research/srbf/receipts/2026-12-12-complete-qualification/README.md) findet und schließt die fehlende Python-Freigabe des bereits registrierten `dynamic-sparse`-Providers. Das Standardportfolio bleibt unverändert. Nach den Native-Export-Korrekturen und der unabhängigen Umfangsprüfung bestehen alle acht Testdateien mit 130 Python-Tests und 47 Subtests, alle sieben Provider über SDK und Worker, alle vier CV-Regeln mit `INTERACTIVE` sowie erneut der originale Socket-Runner. Alle originalen Upstream-pre-commit-Hooks bestehen. Die vollständige unveränderte SRBF-Suite meldet 2.298 bestandene, 15 fehlgeschlagene, zehn übersprungene und einen erwarteten XFAIL-Fall. Die 15 Fehler sind ausschließlich die lokale `AF_UNIX`-Sperre. Alle 951 gespeicherten Fixture-Tests bestehen mit den veröffentlichten Paket- und SIMD-/BLAS-Pins; die ursprünglichen Fehler bleiben als eigene Umgebungsstände erhalten. Die Replays sind Framework-Qualifikation und werden nicht als Regelsuche-Trainingsdaten oder Optimierungsfeedback verwendet. 32 abschließende Java-/Workflow-/Timeout-Kontrollen prüfen den neuen lokalen Maven-Einstieg, seine vollständige Fallinventur und die zusätzliche reguläre CAVA-Adapterphase; der anschließende [Hosted-Framework-Nachweis](../../research/srbf/receipts/2026-12-12-complete-qualification/README.md#vollständiger-hosted-framework-nachweis) auf `95ea27347dd378a42e3ffb490cc36ae745f6d678` besteht mit 2.313 bestandenen Fällen, genau zehn optionalen Skips und einem erwarteten XFAIL. Alle 2.324 Collection-Namen sind genau einem JUnit-Fall zugeordnet, alle 951 Fixtures und vier Hooks bestehen. Der unabhängige Review bindet Originalrun, Artefakt, Pins und Gatequellen.
- **CLI-Strukturkontrolle.** Die [getrennte Fit-/Ausgabeverantwortung](equation-cli-complexity-20261212/README.md) reduziert den frisch reproduzierten Komplexitätsblocker in `fit` von 39/26 auf 2/3 (kognitiv/zyklomatisch); der vollständige Hotspot-Gate besteht mit unveränderter Policy. 29 CLI-/CV-/Providerkontrollen und sechs Qualitätskontrollen bestehen. 49 tatsächliche CLI-Aufrufe liefern vor und nach der Änderung bytegleiche 4.003 Ausgabezeilen einschließlich vollständigem Pool, Referenzgewinnern und Providerbelegen; daraus folgt kein neuer Wettbewerbsvorteil.
- **Installationsvertrag vom 13. Dezember.** Die [abgegrenzte Installerkontrolle](cava-installer-contract-20261213/README.md) reproduziert den CAVA-Abbruch des Produktstands `03c20410`: Der Quellen-Guard verlangt noch direkte Validierungsaufrufe und weist den inzwischen gemeinsamen SDK-Pfad vor Maven zurück. Der korrigierte Guard verlangt dafür beide richtigen CV-Moduszuordnungen zusammen mit dem gemeinsamen Aufruf; alle übrigen Pflichtmarker bleiben erhalten. Elf echte Shell-Kontrollen und zwölf bestehende Maven-Qualifikationsverträge bestehen. Die Shell-Kontrollen stoppen absichtlich an der Maven-Prozessgrenze; sie belegen Quellenkompatibilität, keine vollständige Installation oder mathematische Funktion. Die vollständige CAVA-Qualifikation des korrigierten Veröffentlichungsstands bleibt erforderlich.
- **Folgerung.** Die konkreten Schnittstellenlücken sind geschlossen; die bisherigen CLI-/CAVA-Standards bleiben erhalten. Die längere `sign`-Schreibweise kostet beim originalen Judge zusätzliche Komplexität und Laufzeit. Ein vollständiger neuer Katalogvergleich bleibt offen. Die unveränderte Upstream-Suite ist jetzt auf der gebundenen `AF_UNIX`-fähigen Hosted-Laufzeit vollständig grün qualifiziert; die früheren 15 lokalen Umgebungsfehler bleiben erhalten. Dieser Frameworklauf lädt keinen Regelsuche-SDK-Klassenpfad. Die Produkt-CI auf `95ea` scheitert am Log-Integral-SDK-Test und erreicht die neue CAVA-Phase nicht; der korrigierte Produktstand benötigt einen eigenen SDK-/CAVA-Nachweis. Der getrennte [gehostete CAVA-Containerlauf](../../research/srbench/README.md#ergänzender-stand-vom-12-dezember-2026) hat den dort gebundenen früheren Commit qualifiziert; die neue Portfolio-/CV-/Native-Erweiterung wird davon nicht rückwirkend erfasst. Allgemeine Gleichheit nativer Modell-Schutzregeln und gedruckter Formeln, eine Wettbewerbseinreichung oder ein Ranggewinn folgen aus diesen Integrationstests nicht. [Details und Reproduktion](../../research/srbf/README.md)

- [`worker.py`](../../research/srbf/worker.py#L108) <!-- strategy-code: research/srbf/worker.py | def fit(x, y, *, x_val, variables, meta, options, state): -->
- [`EquationFitCli.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java#L164) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java | public static void main(String[] args) throws Exception { -->
- [`install.sh`](../../research/srbench/algorithms/regelsuche/install.sh#L39) <!-- strategy-code: research/srbench/algorithms/regelsuche/install.sh | supports_cv_validation() { -->
- [`test_installation.py`](../../research/srbench/test_installation.py#L50) <!-- strategy-code: research/srbench/test_installation.py | def test_current_cli_reaches_build_without_obsolete_direct_validation_calls(install_attempt, copied_adapter): -->
- [`test_installation.py`](../../research/srbench/test_installation.py#L78) <!-- strategy-code: research/srbench/test_installation.py | def test_missing_surface_or_validation_route_stops_before_build(install_attempt, before, after): -->

## CAVA SRBench mit getrennten Suchprofilen und Auswahlregeln

- **Hypothese.** Zusätzliche Formeln und eine Prüfung aller Trainingsvorhersagen können instabile Modelle bei wenigen Validierungszeilen erkennen, ohne den nichtlinearen Shear-Flow-Fall zu verschlechtern.
- **Umsetzungsstand.** Die Grundstudie trennt neun kumulative Profile von sechs Auswahlregeln. Der [Maven-Vergleich](../../research/srbench/README.md) prüft 28 Konfigurationen, darunter PySR und sieben scikit-learn-Verfahren.
- **Befund.** Auf Vineyard mit Seed 42 steigt das Test-R² von −1,7384 auf 0,8084, bei Shear Flow von 0,9667 auf 1,0000. Bei 20 zusätzlichen Vineyard-Splits ist kein Unterschied zum Standard messbar. Auf zwölf PMLB-Splits gewinnt `robust/bounded` einmal gegen den Standard und verliert dreimal. [Messwerte, Gegenbeispiele und Vergleichsbedingungen](../../research/srbench/RESULTS.md)
- **Folgerung.** Beide Erweiterungen bleiben optional. Die Folgestudie oben untersucht kleine Trainingsmengen mit wiederholter interner Validierung und einer linearen Referenz.

- [`EquationFitCli.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java#L30) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java | enum Profile { -->
- [`EquationFitCliTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/cli/EquationFitCliTest.java#L27) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/cli/EquationFitCliTest.java | class EquationFitCliTest { -->
- [`compare.py`](../../research/srbench/compare.py#L154) <!-- strategy-code: research/srbench/compare.py | def execute(output, suite, jobs): -->

## Zwei nichtlineare Teilformeln kombinieren und gemeinsam anpassen

- **Hypothese.** Eine Summe oder ein Produkt zweier nichtlinearer Eingangsantworten kann ein fehlendes Gesetz beschreiben, wenn beide inneren Raten und die äußeren Koeffizienten gemeinsam aus dem Anpassungsfold geschätzt werden.
- **Umsetzungsstand.** Das optionale SDK-Profil `withRecombinedResponses()` erzeugt Kombinationen aus Sinus, Kosinus, Exponentialfunktion und Tangens hyperbolicus. Für bis zu vier Spalten prüft es auf höchstens 40 Anpassungszeilen die Startwerte und verfeinert acht Strukturen auf dem vollständigen Anpassungsfold. Die normalen Validierungsfolds entscheiden anschließend über die Modelle.
- **Befund.** Auf drei vorab festgelegten synthetischen Familien mit je drei Ziehungen steigt die Zahl der numerisch wiedergewonnenen Gesetze von 0/9 auf 9/9. Auf drei unabhängigen Rauschkontrollen bestehen beide Profile 0/3. In einer Rauschziehung wählt das neue Profil ein schlechter extrapolierendes Modell. [Versuchsaufbau, Kosten und alle Einzelwerte](recombined-response/README.md).
- **Folgerung.** Im [vorab festgelegten öffentlichen ERBench-Vergleich](recombined-response/erbench/README.md) liefern beide Profile dieselben 16 ausgewählten Formeln und 0/16 symbolische Treffer. Unter 128 zusätzlichen Kandidaten besteht keiner die numerische Extrapolation. Die Erweiterung bleibt zuschaltbar.

- [`RecombinedResponseSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecombinedResponseSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RecombinedResponseSearch.java | final class RecombinedResponseSearch { -->
- [`RecombinedResponseStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RecombinedResponseStudyTest.java#L13) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RecombinedResponseStudyTest.java | class RecombinedResponseStudyTest { -->

## Verschachtelte Koordinaten und gemischte Faktoren als Formelkandidaten

- **Hypothese.** Wenn die passende Formel schon in der Rangliste fehlt, können verschachtelte Funktionen, gemischte Produkte und Quotienten sowie die gemeinsame Prüfung zweier zuvor übergangener Terme die Abdeckung erhöhen.
- **Umsetzungsstand.** Die SDK-Option `withExpandedCoordinateLaws()` ergänzt die bisherige Suche um bis zu 768 Koordinaten und 16 Strukturen für die erneute Anpassung. Der mathematische Kern prüft die neuen Kandidaten auf denselben beiden Validierungsmengen. Die bisherigen Formeln bleiben im Vergleich.
- **Befund.** In [zwei getrennt festgelegten öffentlichen ERBench-Stichproben](expanded-candidates/README.md) mit 128 Familien und je zwei Ziehungen steigt die Zahl der Ziehungen mit passender Formel gegenüber `recombined` von 31 auf 59. Die reguläre Auswahl erzielt 58 statt 30 numerische und 29 statt 10 symbolische Treffer. Die gemessene Zeit für Anpassung und Export steigt insgesamt von 40,7 auf 51,4 Sekunden.
- **Folgerung.** Die Suche bleibt zuschaltbar. In 197 von 256 Ziehungen fehlt weiterhin eine numerisch passende Formel. Für den nächsten Versuch sind neue Familien erforderlich. Die nachträglich erprobte Stabilitätsprüfung braucht eine eigene Bestätigung.

- [`ComposedCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ComposedCoordinateSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ComposedCoordinateSearch.java | final class ComposedCoordinateSearch { -->
- [`ExpandedCoordinateLawsTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ExpandedCoordinateLawsTest.java#L11) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ExpandedCoordinateLawsTest.java | class ExpandedCoordinateLawsTest { -->

## Gemeinsame Terme vor der Suche nach Wechselwirkungen herausrechnen

- **Hypothese.** Wenn mehrere einfache Glieder einen großen Teil der Messwerte erklären, kann eine gemeinsame Projektion zwei weitere Wechselwirkungen sichtbar machen. Lineare Abhängigkeiten zwischen Funktionen der Eingaben und ihren Produkten mit dem Messwert können zudem Quotienten liefern.
- **Umsetzungsstand.** Die SDK-Option `withProjectedCoordinateLaws()` ergänzt die Suche um Mehrtermsummen und Quotienten. Die QR-Zerlegung für vollrangige Systeme mit expliziter Konstantenspalte zieht die erklärten Anteile auch von den Zielwerten ab. Die Prüfung wertet den rekonstruierten Quotienten direkt aus.
- **Befund.** Auf [zwei neuen öffentlichen ERBench-Stichproben](projected-candidates/README.md) mit 256 Ziehungen steigt die Zahl der Aufgaben mit passender Formel gegenüber `expanded` von 72 auf 77. Die reguläre Auswahl erzielt 68 statt 64 numerische Treffer. Die symbolische Wertung bleibt bei 29. Anpassung und Export dauern 14,6 % länger. Der Bericht enthält auch die Kontrollfälle und den anfänglichen Fehlschlag der QR-Anpassung.
- **Folgerung.** Die Erweiterung bleibt zuschaltbar. Zwei symbolische Treffer gehen durch geringfügig veränderte Dezimalkoeffizienten verloren. Kürzere Dezimalvarianten sollten in einem eigenen Versuch auf bisher ungenutzten Familien geprüft werden.

- [`ProjectedCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedCoordinateSearch.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedCoordinateSearch.java | final class ProjectedCoordinateSearch { -->
- [`ProjectedCoordinateLawsTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ProjectedCoordinateLawsTest.java#L10) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ProjectedCoordinateLawsTest.java | class ProjectedCoordinateLawsTest { -->

## Verschachtelte Ausdrücke und kurze Dezimalkoeffizienten

- **Hypothese.** Wenn zwei Teilformeln gemeinsam den Messwert erklären, können ihre verbleibenden Anteile nach Projektion auf die zum Messwert senkrechte Ebene übereinstimmen. Kurze Dezimalvarianten können zudem Rundungsfehler der Koeffizientenschätzung beheben.
- **Umsetzungsstand.** Die SDK-Option `withShortDecimalCoefficients()` prüft nahe Dezimalwerte auf allen drei Datenanteilen und behält die ursprüngliche Formel. `withNestedCoordinateLaws()` sucht auf den Anpassungsdaten nach Summen, Produkten und Quotienten verschachtelter Ausdrücke. Beide Optionen sind unabhängig zuschaltbar.
- **Befund.** Auf 256 neuen öffentlichen ERBench-Ziehungen ändern die Dezimalvarianten allein keine Trefferzahl. Die verschachtelte Suche verbessert die Abdeckung von 76 auf 86, die numerisch richtige Auswahl von 70 auf 80 und die symbolische Wiedergewinnung von 28 auf 37. Anpassung und Export dauern zusammen 13,3 % länger als bei `projected`. Auf den 256 früheren Ziehungen gewinnen die Dezimalvarianten sechs symbolische Treffer zurück. Bei der verschachtelten Suche gehen dort drei zuvor richtige Auswahlen verloren. [Versuchsaufbau und Einzelwerte](nested-recovery/README.md).
- **Folgerung.** Beide Verfahren bleiben optional. Bei der Auswahl sollten einzelne Vorzeichenfehler und numerisch instabile Umformungen gezielt geprüft werden.

- [`ShortDecimalCoefficients.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShortDecimalCoefficients.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShortDecimalCoefficients.java | final class ShortDecimalCoefficients { -->
- [`NestedCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedCoordinateSearch.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedCoordinateSearch.java | final class NestedCoordinateSearch { -->

## Wiederaufnehmbare Bewertung eingefrorener ERBench-Formeln

- **Hypothese.** Getrennte Prüfprozesse und dauerhaft gespeicherte Einzelergebnisse verhindern, dass ein einzelner Prozessabsturz alle bisherigen symbolischen Bewertungen verwirft.
- **Umsetzungsstand.** Ein [separat festgelegter Audit](erbench/continuation-20261211/PROTOCOL.md) bewertet die unveränderten fünf historischen Modelltabellen. Syntaxumwandlung, Autorenauswerter und Identitätsdiagnose laufen in begrenzten Kindprozessen. Die Wiederaufnahme bindet Eingaben, Quellen, Protokoll, Abhängigkeiten und Checkpoints. Vorhandene native Ergebnisse bleiben unverändert; vom Wrapper erkannte symbolische Ausfälle werden ausdrücklich als unbekannt geführt. Die eigene interne Zwei-Sekunden-Grenze des unveränderten Autorenauswerters kann dagegen regulär einen nicht erfolgreichen Recovery-Test liefern; daraus folgt kein mathematischer Gegenbeweis.
- **Befund.** 14 konstruierte Kontrollen prüfen Absturz, tödliches Signal, Zeitlimit, fehlende oder beschädigte Ausgaben, vollständige Armzuordnung, unveränderte native Daten und sichere Wiederaufnahme. Der [abgeschlossene getrennte Audit](erbench/continuation-20261211/README.md) erfasst alle 1.252 unterschiedlichen Jobs und 3.840 Arm-/Ziehungs-Zuordnungen. Gegenüber dem eingereichten Stand steigen beim kumulativen Profil `translated` bestätigte Identitäten von 20 auf 141 und erfolgreiche offizielle Recovery-Tests von 23 auf 152; offene begrenzte Urteile bleiben ausgewiesen. Alle 3.835 verfügbaren numerischen Export-/Native-Trefferentscheidungen stimmen überein, ohne einen Nachweis bitgleicher Vektoren. Ein geteilter Job scheitert mit erhaltenem Fehlerbeleg; alle übrigen Ergebnisse bleiben erhalten. Ein identischer Resume-Aufruf verändert keinen der 1.257 Belege, auch keine Änderungszeit. Dies ist ein öffentlicher nachträglicher Audit, keine neue geheime Wettbewerbswertung.
- **Folgerung.** Die Infrastruktur verhindert den belegten Verlust von bereits abgeschlossenen Einzelergebnissen. Sie verbessert weder die Formelsuche noch historische Trefferzahlen und erklärt nicht nachträglich die unbekannte Ursache des ursprünglichen Worker-Absturzes. Die [gesonderte Risikodiagnose](erbench/continuation-20261211/risk-diagnosis/REPORT.md) trennt fehlende Ausgabe, Definitionsverletzung, Überlauf, native Exp-Schutzregeln und große endliche Extrapolationsfehler; sie verändert keine Modelle und belegt keinen Nutzen von Messausreißerfiltern. Der alte Versuch und seine No-go-Entscheidung bleiben erhalten. Die [Folgeentscheidung für translated](erbench/continuation-20261211/CONFIRMATION.md) verlangt einen eigenen Bestätigungsversuch.

- [`isolated_score.py`](../../scripts/erbench/isolated_score.py#L487) <!-- strategy-code: scripts/erbench/isolated_score.py | def audit(args): -->

## Vorab gebundene translated-Bestätigung

- **Hypothese.** Der unveränderte kumulative Kandidat `d6187057` mit Profil `translated` könnte auf dem bereits festgelegten, vom ersten Panel getrennten öffentlichen Familienpanel mehr streng richtige native Formeln als die historische Referenz `b5b450ac` auswählen, ohne die festgelegten Prozess-, Nichtendlichkeits- und Extremfehlerrisiken zu verschlechtern.
- **Umsetzungsstand.** Der [eigene Zweiarm-Ausführungsplan](erbench/confirmation-20261212/EXECUTION.md) setzt die unveränderte Mitgliedschaft mit 256 Familien und 768 gepaarten Ziehungen um. Ein vor Beobachtungen veröffentlichter Runtime-Freeze bindet Originalquellen, tatsächliche Klassen, geordnete Classpaths, Auswahl und Analysepakete. Atomare Einzelbelege verhindern Wiederholungen fehlgeschlagener Fits. Native Vektoren, begrenzte Symbolik und tatsächlich erfasste Exportvektoren bleiben getrennte Befunde. Alle Referenzfälle werden auditiert; die zusätzliche symbolische und Exportfreigabe betrifft den vorgesehenen Kandidaten.
- **Befund.** Der [vollständige ursprüngliche Abschluss](erbench/confirmation-20261212/completed/RESULTS.md) umfasst 1.536 erfolgreiche Fits und native Rekonstruktionen: 161/768 strenge native Treffer der Referenz gegenüber 304/768 des Kandidaten, netto +18,6198 Prozentpunkte (familienweises 95%-Bootstrapintervall +14,1927 bis +23,1771). Extreme Fälle sinken von 47 auf 41, darunter sieben neu entstandene Fälle; beide p99-Werte bleiben unendlich. Alle 1.181 symbolischen Jobs besitzen erste terminale Belege, aber unbekannte Urteile bleiben bestehen. Beim Kandidaten unterscheiden sich zwei Export-/Native-Trefferentscheidungen und acht Endlichkeitsmasken. Die unabhängige Nachprüfung bestätigt alle 28.010 gebundenen Originaldateien und 24.794 Runtime-Dateien sowie sämtliche nativen und Exportvektoren, ohne neue Versuche.
- **Folgerung.** Das ursprüngliche Urteil bleibt **NOT_QUALIFIED**, ohne Einreichungsfreigabe. Der numerische Zugewinn ist auf diesem öffentlichen Panel belegt; er ersetzt weder das unentschiedene p99-Gate noch die fehlgeschlagenen Symbolik-/Exportbedingungen. Spätere Guard- oder numerische Korrekturen erhalten eigene Quellen und eigene Ergebnisse. Originalplan, ursprüngliche Unknown-Belege und alle ersten Versuche bleiben unverändert.

- [`confirmation.py`](../../scripts/erbench/confirmation.py#L186) <!-- strategy-code: scripts/erbench/confirmation.py | def freeze_source(args): -->
- [`confirmation_audit.py`](../../scripts/erbench/confirmation_audit.py#L235) <!-- strategy-code: scripts/erbench/confirmation_audit.py | def diagnostic_phase(args, symbolic): -->
- [`confirmation_metrics.py`](../../scripts/erbench/confirmation_metrics.py#L132) <!-- strategy-code: scripts/erbench/confirmation_metrics.py | def summarize_numerical(rows): -->
- [`test_confirmation.py`](../../scripts/erbench/test_confirmation.py#L21) <!-- strategy-code: scripts/erbench/test_confirmation.py | class Receipts(unittest.TestCase): -->

## Bidirektionale Formelsuche über reversible Antwortpfade

- **Hypothese.** Mehrere aufeinanderfolgende invertierbare Transformationen der beobachteten Antwort können Eingangsformulierungen erreichen, die direkte Aufzählung und einmalige inverse Antwortmodelle bei gleichem Suchrahmen verfehlen. Grundlage ist [Voigt, Wenig, Habeck und Giesen, HybridSR, arXiv:2612.12051v1, §§3.1–3.2](https://arxiv.org/abs/2612.12051v1).
- **Umsetzungsstand.** `BidirectionalEquationCandidates` verbindet einen begrenzten Eingangsbaumvorrat und vorhandene Anpassungsseeds über einen semantischen Hashindex mit reversiblen Zieltransformationen. Vorzeichenäste, Nullfaktoren und nichtendliche Transformationen werden geprüft; jeder Treffer wird auf der ursprünglichen Antwortskala rekonstruiert. `EquationProviderConfiguration` erreicht dieselbe Pipeline über SDK, `EquationFitCli --provider bidirectional`, Monitor und aktive Experimente. Kanonische Einstellungen und unveränderliche, aufrufgebundene Generatorbelege bleiben im Ergebnis und portablen Suchbericht erhalten. Bestehende FAIR-Reservierungen zählen Generatoroperationen getrennt von Fit-Baumauswertungen; aktive Refits teilen eine Zulage. Gemeinsamer Fitter und beide Holdouts bleiben zuständig, bestehende Profile unverändert.
- **Befund.** Im [vorab festgelegten Panel](hybridsr/RESULTS.md) steigen ausgewählte und verfügbare numerische Treffer gegenüber dem bestehenden kumulativen `translated`-Profil von 16/20 auf 20/20; dieselbe Vorwärtssuche ohne Rückwärtspfade bleibt bei 16/20. Vier Gewinne aus zwei Familien stehen keinem Verlust gegenüber. Affine Kontrollen bleiben 2/2, unabhängiges Rauschen 0/2. Der Grenzwert beträgt `1e-10` auf beiden externen Bereichen; die bisherigen Quotienten-Exponentialmodelle lagen bereits nahe bei `1e-9`. Der Vorverarbeitungsaufwand steigt gegenüber der Vorwärtsablation von 5.770.458 auf 7.346.943 Einheiten. Die kurze geordnete Wandzeitmessung begründet keinen Geschwindigkeitsgewinn.
- **Integrationsbefund.** Die [Plattformkontrollen](hybridsr/PLATFORM.md) reproduzieren zunächst die fehlende CLI-Auswahl und eine ungemeldete Vorwärtsfrontier-Sättigung. Danach prüfen sie den realen binären CLI-Aufruf, getrennte Belege für zwei Aufrufe, FAIR-Generierungsanteile, geteilte aktive Refitbudgets, unveränderte Standardpfade, Holdout-Isolation und kanonischen Berichtstransport mit unveränderten Archivbytes. Diese Kontrollen ergänzen den historischen Fähigkeitsvergleich, ohne dessen Rohdaten umzudeuten.
- **Breiterer Prüfplan.** Eine [separat vorab festgelegte ERBench-Vorqualifikation](hybridsr/erbench-prequalification/PROTOCOL.md) vergleicht den eingereichten historischen Solver und vier aktuelle Varianten auf 256 öffentlichen, bereits früher untersuchten Familien mit jeweils drei neuen Ziehungen. Methoden, Budgets, Auswahl, praktische Gewinnschwellen und familienweise Auswertung sind vor den Beobachtungen gebunden. Die Kontrollen prüfen insbesondere getrennte native Fehlerzustände, tatsächlich gelesene eingefrorene Dateien und die vollständige Behandlung ausgefallener Ziehungen. Versuchsplan und erfolgreiche Kontrollen sind noch kein Leistungsbefund und erteilen keine Einreichungsfreigabe.
- **Folgerung.** Als zusätzliche begrenzte Option übernehmen. Der Befund betrifft ein gezieltes rauschfreies Fähigkeitspanel und numerische Wiedergewinnung; kein symbolischer Beweis, allgemeiner Wettbewerbsrang oder vollständiger Nachbau des HybridSR-Portfolios folgt daraus. Der spätere [Portfolio-/CV-Vertrag](../discovery/equation-provider-portfolios.md) erlaubt Provider auch in Kreuzvalidierung mit sieben voneinander unabhängigen Suchzulagen; aktive Experimente behalten ihre kumulativ verbrauchte Session. Das belegt keine SRBench-Qualitätssteigerung. Die Arbeitszähler sind keine CPU-Sandbox.

- [`BidirectionalEquationCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationCandidates.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationCandidates.java | public final class BidirectionalEquationCandidates implements EquationCandidateProvider { -->
- [`BidirectionalEquationCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationCandidatesTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationCandidatesTest.java | class BidirectionalEquationCandidatesTest { -->
- [`BidirectionalEquationStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationStudyTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BidirectionalEquationStudyTest.java | class BidirectionalEquationStudyTest { -->
- [`BidirectionalEquationDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/BidirectionalEquationDiscoveryTest.java#L14) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/BidirectionalEquationDiscoveryTest.java | class BidirectionalEquationDiscoveryTest { -->
- [`EquationProviderConfiguration.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationProviderConfiguration.java#L17) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/EquationProviderConfiguration.java | public record EquationProviderConfiguration(Provider provider, BidirectionalEquationCandidates.Limits limits, -->
- [`BidirectionalInvocationEvidenceTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BidirectionalInvocationEvidenceTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BidirectionalInvocationEvidenceTest.java | class BidirectionalInvocationEvidenceTest { -->
- [`ConfiguredEquationSearchTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/ConfiguredEquationSearchTest.java#L18) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/scientific/ConfiguredEquationSearchTest.java | class ConfiguredEquationSearchTest { -->
- [`EquationFitProviderCliTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/cli/EquationFitProviderCliTest.java#L17) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/cli/EquationFitProviderCliTest.java | class EquationFitProviderCliTest { -->

## Nichtlineare Antworten mit unbekanntem Ausgangsoffset entdecken

- **Hypothese.** Ein unbekannter Ausgangsoffset kann die Inversion einer sonst einfachen nichtlinearen Funktion einer affinen Eingabekombination verhindern.
- **Umsetzungsstand.** `withTranslatedResponses()` schätzt verschobene signierte Wurzeln und Exponentialfunktionen mit bis zu acht Eingaben. Die Wurzelvariante linearisiert die quadratische Antwortrelation; die Exponentialvariante passt bei jedem begrenzten Offsetversuch alle inneren Gewichte neu an. Nur Anpassungsdaten werden verwendet, bisherige Kandidaten und Validierung bleiben erhalten.
- **Befund.** Im [vorab festgelegten Vergleich](translated-responses/README.md) steigt die strenge numerische Extrapolationsabdeckung auf zwölf konstruierten Signalziehungen von 0/12 auf 12/12; alle zwölf werden auch ausgewählt. Bei zehn Prozent Toleranz steigt die Auswahl von 9/12 auf 12/12. Affine Kontrollen bleiben bei 3/3, unabhängiges Rauschen bei 0/3. Die Familien sind auf die untersuchte Fähigkeit zugeschnitten. Auf 482 anschließend wiederholten historischen ERBench-Ziehungen gewinnt die neue Antwortfamilie keinen numerischen Treffer und keine nachgewiesene exportierte Kandidatenabdeckung. Im [historischen SRBench-Transfer](../../research/srbench/formula-transfer/README.md) auf vier Tabellen mit je drei Aufteilungen liefert `translated/cv_regularized` dieselben zwölf Formeln und Vorhersagevektoren wie `shared/cv_regularized`; alle Fits sind gültig. Ein externer Ranggewinn ist nicht gemessen.
- **Folgerung.** Die Erweiterung bleibt optional. Der gezielte Fähigkeitsgewinn überträgt sich auf diese historischen ERBench-Aufgaben und vier CAVA/PMLB-Tabellen nicht. Die Nullbefunde rechtfertigen keinen Standardwechsel; neue unabhängige Familien und Tabellen müssen Transfer, Kosten und mögliche Auswahlverluste prüfen.

- [`TranslatedResponseSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TranslatedResponseSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TranslatedResponseSearch.java | final class TranslatedResponseSearch { -->
- [`TranslatedResponseSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TranslatedResponseSearchTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TranslatedResponseSearchTest.java | class TranslatedResponseSearchTest { -->

## Kurze rationale Koeffizienten nach allen Formelkandidaten rekonstruieren

- **Hypothese.** Eine diskrete Reparatur nach kontinuierlicher Anpassung kann einfache rationale Koeffizienten auch in später hinzugekommenen Formelstrukturen wiedergewinnen.
- **Umsetzungsstand.** `withSymbolicCoefficientRecovery()` schlägt nahe Null-, Ganzzahl- und Bruchwerte mit Nenner bis 16 vor, erhält ganze Exponenten-Teilbäume und ursprüngliche Kandidaten und prüft jede Anpassungs- und Validierungszeile. Nur die qualifizierte Variante der ohnehin ausgewählten Formel darf bevorzugt werden. Der historische Laufzeitbaum ist nach der semantikerhaltenden CI-Extraktion durch eine [vollständige Quellenüberlagerung](translated-responses/source-snapshot/README.md) reproduzierbar; 482 native Wiederholungen bleiben bytegleich.
- **Befund.** In [24 vorab festgelegten Rekonstruktionskontrollen](symbolic-coefficients/README.md) werden 24 exakte Formelbäume zurückgewonnen; vor der Reparatur ist keiner der gezielt gestörten Bäume identisch. Alle 129 externen Kontrollpunkte pro Fall stimmen danach exakt überein. 13 gezielte Tests prüfen außerdem die Gesamtsucheinbindung und Gegenfälle. Dies sind keine 24 neu entdeckten Gesetze. Im anschließend eingefrorenen historischen Vergleich auf 482 ERBench-Ziehungen kommen vier bestätigte algebraische Identitäten auf gemeinsamem Definitionsbereich aus zwei Familien und ein Recovery-Treffer hinzu, bei unveränderten numerischen Treffern. Eine globale Gleichheit der Definitionsbereiche folgt daraus nicht. Zwölf veränderte ausgewählte Formeln wurden ohne neue Anpassung aus eingefrorenen portablen ASTs nativ nachvollzogen. Im [historischen SRBench-Transfer](../../research/srbench/formula-transfer/README.md) liefert `recovered/cv_regularized` auf allen zwölf Aufteilungen dieselben ausgewählten Formeln und Vorhersagen wie `translated/cv_regularized` und `shared/cv_regularized`.
- **Folgerung.** Der Baustein bleibt optional. Der kleine historische Gewinn bei der ERBench-Identität belegt keine allgemeine Rangverbesserung; auf den vier historischen CAVA/PMLB-Tabellen entsteht kein zusätzlicher Nutzen. Ein Vorteil in LLM-SRBench ist nicht gemessen. Fehlende Strukturen kann die Koeffizientenreparatur nicht ergänzen.

- [`SymbolicCoefficientRecovery.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SymbolicCoefficientRecovery.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SymbolicCoefficientRecovery.java | final class SymbolicCoefficientRecovery { -->
- [`SymbolicCoefficientRecoveryTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SymbolicCoefficientRecoveryTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SymbolicCoefficientRecoveryTest.java | class SymbolicCoefficientRecoveryTest { -->

## Koeffizienten in Funktionsargumenten und gewichteten Summen bestimmen

- **Hypothese.** Wenn ein passender Funktionsbaum wegen einer unbekannten Skalierung, Verschiebung oder gewichteten Teilsumme fehlt, kann die gemeinsame Anpassung der inneren und äußeren Koeffizienten die Abdeckung erhöhen.
- **Umsetzungsstand.** Die SDK-Option `withInnerCoordinateCoefficients()` variiert innere Frequenzen, Raten und Verschiebungen und schätzt bei jedem Schritt die äußeren Gewichte neu. Für Produkte und Brüche projiziert der mathematische Kern gemeinsame Faktoren heraus und prüft die rekonstruierten Ausdrücke direkt. Die übrigen Suchverfahren und die Auswahl bleiben unverändert.
- **Befund.** Auf 256 neuen öffentlichen ERBench-Ziehungen steigt die Abdeckung von 82 auf 88. Die Auswahl gewinnt sechs numerische Treffer und verliert einen, insgesamt steigt sie von 78 auf 83. Die symbolische Wertung steigt von 48 auf 54. Anpassung und Export dauern 16,6 % länger. Fünf der sechs neu abgedeckten Fälle stammen aus gewichteten Produkten oder Brüchen. [Versuchsaufbau und Einzelwerte](inner-coefficients/README.md).
- **Folgerung.** Die Erweiterung bleibt zuschaltbar. 168 Ziehungen enthalten weiterhin keine passende Formel, in fünf weiteren scheitert die Auswahl. Gemeinsame Teilausdrücke über mehrere Terme hinweg und die Stabilität bei der Extrapolation sind getrennt zu prüfen.

- [`InnerCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InnerCoordinateSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InnerCoordinateSearch.java | final class InnerCoordinateSearch { -->
- [`InnerFactorSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InnerFactorSearch.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InnerFactorSearch.java | final class InnerFactorSearch { -->
- [`InnerCoordinateSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InnerCoordinateSearchTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InnerCoordinateSearchTest.java | class InnerCoordinateSearchTest { -->
- [`InnerFactorSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InnerFactorSearchTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InnerFactorSearchTest.java | class InnerFactorSearchTest { -->

## Gemeinsame Teilausdrücke bei der Formelsuche wiederverwenden

- **Hypothese.** Ein Zwischenausdruck kann als Faktor, Funktionsargument oder Teil eines Nenners wichtig sein, auch wenn er allein die Messwerte schlecht erklärt.
- **Umsetzungsstand.** Mit `withSharedSubexpressions()` prüft der mathematische Kern mehrere Verwendungen eines Ausdrucks gemeinsam. Er verwirft fast vollständig gegeneinander aufgehobene Terme und prüft die verbleibenden Formeln auf allen Anpassungszeilen. Die Modellwahl bleibt unverändert.
- **Befund.** Auf 192 neuen öffentlichen ERBench-Ziehungen steigt die Zahl der Fälle mit einer passenden Formel von 84 auf 91, die Zahl der numerisch richtigen Auswahlen von 80 auf 87 und die symbolische Wertung von 36 auf 39. Die sieben zusätzlichen numerischen Treffer stammen aus fünf Familien der zweiten Stichprobe. [Vergleich und Prüfdaten](shared-subexpressions/README.md)
- **Folgerung.** Die Erweiterung bleibt bei 22,4 % mehr Zeit für Anpassung und Export zuschaltbar. In 101 Fällen fehlt weiterhin eine passende Formel. In vier weiteren Fällen gelangt sie nicht auf den ersten Platz der Auswahl.

- [`SharedCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedCoordinateSearch.java#L28) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedCoordinateSearch.java | final class SharedCoordinateSearch { -->
- [`SharedCoordinateSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SharedCoordinateSearchTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SharedCoordinateSearchTest.java | class SharedCoordinateSearchTest { -->

## Ursachen verworfener Formelkandidaten messen

- **Hypothese.** Eine größere Kandidatenmenge hilft nur, wenn sichtbar wird, ob frühe Filter, Parameteranpassung oder spätere Validierung den Fortschritt begrenzen.
- **Umsetzungsstand.** `withSearchDiagnostics()` zeichnet die ausgeführten Koordinaten- und Validierungsstufen mit unveränderlichen Zählern und Laufzeiten auf. Budget- und Unterbrechungskontrollen begrenzen die zusätzliche Suche; die bisherigen Suchentscheidungen bleiben gleich.
- **Befund.** Gezielte Kontrollen bestätigen getrennte Diagnosen je Aufruf, unveränderliche Momentaufnahmen, Budgetgrenzen und Erhalt des Interruptstatus. Zusätzlich reproduzieren `joint` und `shared` auf jeweils 448 Ziehungen die gewählten Formeln und sämtliche geordneten Ausdrucks-/Familienlisten des unabhängig eingefrorenen bisherigen `main`. Das belegt keine getrennte Bitgleichheit seiner nativen Vorhersagen. Die Zähler messen verschiedene Arbeitsschritte und dürfen nicht zu einer einzigen Erfolgsquote addiert werden. [Vergleich und Prüfdaten](adaptive-erbench/README.md)
- **Folgerung.** Die Diagnose ist eine Voraussetzung für die Bewertung zusätzlicher Suche; sie belegt für sich keinen höheren ERBench-Score.

- [`SearchDiagnostics.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchDiagnostics.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchDiagnostics.java | final class SearchDiagnostics { -->


## Budgetierte Suche nach zwei gemeinsam angepassten Zwischenformen

- **Hypothese.** Zwei einzeln schwache Zwischenformen können gemeinsam eine Antwort erklären. Ein begrenzter zusätzlicher Suchaufwand soll solche Beziehungen entdecken, wenn die bisherigen Kandidaten auf den Anpassungsdaten unzureichend oder widersprüchlich sind.
- **Umsetzungsstand.** `withAdaptiveSearch` ergänzt schrittweise Koordinatenpaare, einen quadratischen Zähler und optional einen affinen Nenner. Innere Skalierungen und Verschiebungen werden gemeinsam mit den äußeren Gewichten angepasst. Ein gemeinsames Zeit- und Arbeitsbudget begrenzt die Stufen; die bisherige Suche und Auswahl bleiben erhalten. `withSearchDiagnostics` zeichnet tatsächlich ausgeführte Filter, Anpassungen und Validierungsschritte auf. Die zusätzliche Suche verwendet ausschließlich Anpassungsdaten.
- **Befund.** Gezielte Kontrollen prüfen zusammengesetzte polynomiale und rationale Gesetze, widersprechende Anpassungszeilen, Rauschen, Zieleinheiten, Budgetgrenzen und Unterbrechung. Im [eingefrorenen Vergleich](adaptive-erbench/README.md) bleibt die numerische Erfolgszahl gegenüber `shared` bei 76/96 konstruierten Kontrollen, 179/448 bisherigen und 12/34 frischen öffentlichen Ziehungen. Kandidatenabdeckung, Recovery und bestätigte Identität gewinnen ebenfalls keinen Fall. Auf bisherigen Daten verschwinden zwei nichtendliche Ausfälle derselben Familie, ohne strikten Treffer; auf den frischen Daten kommt ein nichtendlicher Ausfall hinzu. Das primäre Profil benötigt 23,1 %, 57,1 % beziehungsweise 53,6 % mehr Zeit für Anpassung und Export. Alle drei Budgets behalten diese kategorialen Ergebnisse.
- **Folgerung.** Der Versuch rechtfertigt keinen Wechsel vom bisherigen `shared`-Profil. Die Erweiterung bleibt ein optionales Verfahren. Auf den frischen Daten fehlt in 22/34 Fällen bereits ein passender Kandidat; zusätzliche Zeit allein behebt das nicht. Zwei dieser Fälle besitzen allerdings ausschließlich konstante Eingabespalten in den Anpassungsdaten. Die neue nichtendliche Vorhersage trotz `SUFFICIENT_FIT` zeigt außerdem die Grenze einer Entscheidung ausschließlich aus Anpassungsdaten. Ein kleiner interner Fehler belegt keine Formelidentität und keinen gültigen externen Definitionsbereich.

- [`MultiCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/MultiCoordinateSearch.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/MultiCoordinateSearch.java | final class MultiCoordinateSearch { -->
- [`SeparableCoordinateFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SeparableCoordinateFit.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SeparableCoordinateFit.java | final class SeparableCoordinateFit { -->
- [`AdaptiveCoordinateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveCoordinateSearch.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveCoordinateSearch.java | final class AdaptiveCoordinateSearch { -->
- [`AdaptiveSearchDecision.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveSearchDecision.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveSearchDecision.java | final class AdaptiveSearchDecision { -->


## Gerundete Null bei äußeren Exponentialmodellen

- **Hypothese.** Ein Vorhersagepfad darf einen endlichen Exponential-Unterlauf nicht künstlich in eine ungültige Vorhersage verwandeln.
- **Umsetzungsstand.** Äußere `exp`- und `-exp`-Modelle erhalten gerundete Null und subnormale Werte. Nichtendliche innere Werte und Überlauf bleiben ungültig; die inverse Transformation beim Fit eines äußeren Logarithmus bleibt streng positiv.
- **Befund.** Zwei neue Regressionen reproduzieren am vorherigen Stand künstliche NaNs statt positiver beziehungsweise negativer Null. Nach der Korrektur bestehen drei Grenzfalltests und die vorhandenen stabilen Formel- und SDK-Außenfunktionsprüfungen. [Ursache, Reproduktion und Grenzen](exponential-underflow/README.md).
- **Folgerung.** Die Änderung korrigiert den numerischen Vorhersagevertrag. Sie ist kein zusätzlicher symbolischer Wiedergewinnungsnachweis und ändert keine eingefrorenen historischen Ergebnisse.

- [`OuterFunctionSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OuterFunctionSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OuterFunctionSearch.java | final class OuterFunctionSearch { -->
- [`OuterFunctionUnderflowTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/OuterFunctionUnderflowTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/OuterFunctionUnderflowTest.java | class OuterFunctionUnderflowTest { -->

## Stabile mathematische Darstellungen als zusätzliche Kandidaten

- **Hypothese.** Ein mathematisch geeigneter Ausdruck kann wegen unnötiger Exponential- oder Quadrat-Zwischenwerte in `double` überlaufen. Eng begrenzte äquivalente Darstellungen können das vermeiden, ohne Polstellen und Vorzeichenbedingungen zu entfernen.
- **Umsetzungsstand.** `withStableFormulaCandidates` ergänzt separat geprüfte Umformungen für Exponential-/Logarithmusketten und Quadratwurzeln. Der ursprüngliche Kandidat und der Vertrag vorbereiteter Auswertungspläne bleiben erhalten. Quelle und Ausgabe müssen die Grenzen des portablen Formeldecoders bestehen. Nicht abgesicherte umgebende Operationen werden konservativ übersprungen. Die dokumentierte Kombination mit dem kumulativen `translated`-Aufruf nutzt diese bestehende SDK-Option; Standardprofile bleiben unverändert.
- **Befund.** Kontrollen reproduzieren den Überlauf, negative Faktoren, Polstellen, Wurzelvorzeichen, unzulässige Zusammensetzungen, übergroße Formelbäume und subnormale Zielwerte. Die [Dokumentation](stable-formula-candidates/README.md) nennt die genaue Zulassung und ihre Grenzen. Der ältere [integrierte ERBench-Vergleich](adaptive-erbench/README.md) gewinnt keinen zusätzlichen numerischen Treffer und isoliert die stabilen Umformungen nicht. Im neuen [vorab fixierten 2×2-Vergleich](translated-stability/README.md) auf 96 gezielt angereicherten, bereits bekannten Entwicklungsziehungen gewinnt allein `translated + stable` drei strenge numerische Treffer aus einer Familie (27→30), senkt nichtendliche Fälle von 24 auf 21 und Extremfälle von 41 auf 38, ohne Trefferverlust. Die getrennte Forward-exp-Unterlaufkorrektur ergibt 29/18/36; beide Änderungen zusammen ergeben 32/15/33. Auf zwölf nach Protokollfixierung konstruierten Discovery-Ziehungen gewinnt die stabile Option drei Wurzelquotienten-Fälle (6→9 Treffer), bei unveränderten affinen und Rauschkontrollen; nichtendliche Fälle sinken von drei auf null. 48 gelieferte-Formel-Komponentenfälle bestehen nach der Umformung alle 6.144 Stresspunkte, 104 geprüfte echte Domainverletzungen bleiben nichtendlich und 24 Prüfungen ausgeschlossener Kontexte werden abgelehnt. Alle 432 neuen SDK-Fits sowie 96 historische native Baseline-Vektoren wurden geprüft. Das ist keine neue 768er-Gesamtquote und kein offizieller Rang.
- **Folgerung.** Der isolierte Befund stützt die zuschaltbare Kombination für die geprüften Mechanismen. Numerische Stabilität ersetzt weder den Nachweis des Definitionsbereichs noch die externe Prüfung eines entdeckten Gesetzes. Die Alternative konkurriert in der normalen Validierung; weitere unbekannte Familien und die verbleibenden endlichen Extremfehler benötigen eine eigene vorab fixierte Prüfung. Die getrennte lesende [Skalenanalyse](translated-stability/followup-scale/README.md) unterscheidet drei bereits konstant gespeicherte von acht variierenden Trainingssätzen unter elf Fällen am Berichtsskalenboden. Sie belegt eine absolute Legacy-Template-Toleranz und eine separate NMSE-Rankingsättigung neben bereits vorhandener automatischer Normalisierung. Eine Korrektur oder ein zusätzlicher Benchmarkgewinn daraus ist noch nicht geprüft.

- [`StableFormulaCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StableFormulaCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StableFormulaCandidates.java | final class StableFormulaCandidates { -->

## Den zulässigen Fehler einfacherer Formeln begrenzen

- **Hypothese.** Eine einzige große Abweichung kann den gepaarten Standardfehler so weit erhöhen, dass eine deutlich schlechtere, einfachere Formel den Erstplatzierten verdrängt.
- **Umsetzungsstand.** Bei `parsimonious()` begrenzt der mittlere quadratische Fehler des Erstplatzierten den zulässigen Mehrfehler jeder Alternative. Innen- und Randgruppe müssen die Grenze und den gepaarten Vergleich jeweils bestehen. Die Rangfolge und der beschreibende Koeffizientenvergleich bleiben unverändert.
- **Befund.** Auf 448 früheren Ziehungen sinkt die Zahl extremer Fehler von 28 auf 22. Sieben verschwinden und einer kommt hinzu. Auf 256 separat gezogenen Fällen steigt die Zahl numerischer Treffer von 100 auf 102 und die der symbolischen Treffer von 48 auf 49. Die Extremfehler sinken von 16 auf 12. [Vergleich, Gegenbeispiel und Prüfdaten](parsimonious-selection/README.md)
- **Folgerung.** Die Grenze behebt die Fehlentscheidung bei SynEq 3275. Bei SynEq 81 liefert die neue Auswahl außerhalb des beobachteten Bereichs teilweise keine reellen Werte. Bekannte Einsatzgrenzen lassen sich separat mit `selectForDomain()` prüfen.

- [`ModelValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java#L107) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java | private record PairedLoss(boolean withinOneError, boolean allowsSimplification) { -->
- [`ParsimoniousEquationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ParsimoniousEquationTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ParsimoniousEquationTest.java | class ParsimoniousEquationTest { -->

## Asymptotische Koeffizienten aus der Zählformel

- **Hypothese.** Bei fester Zeilenzahl kann die Determinantenformel für verschobene Streifen höhere asymptotische Koeffizienten liefern und einen gefundenen Rekurrenzoperator unabhängig prüfen.
- **Umsetzungsstand.** Die Forschungsprüfer berechnen die rationale Momentenentwicklung. Durch Reduktion auf die Länge einer Partition bestimmen sie auch Koeffizienten als symbolische Funktionen der Höhe.
- **Befund.** Über die erste im Referenzmanuskript angegebene Korrektur hinaus ergeben sich geschlossene Terme der Ordnungen zwei bis fünf für jede feste Höhe ab zwei. Bei sieben Zeilen liefern die unabhängigen Koeffizienten bis zur zehnten Ordnung zwölf verschwindende formale Residuen des zuvor gefundenen Kandidaten. Der Kontrollfall mit Catalan-Zahlen ergibt ebenfalls die richtige Entwicklung. [Satz, Fehlerabschätzung, Nachrechnung und Operatorvergleich](strip-asymptotics/README.md)
- **Höhenabhängigkeit.** Für jede Tiefe $d$ ist $m^d c_d(m)$ ein Polynom vom exakten Grad $4d$. Die drei höchsten und niedrigsten Koeffizienten sind bestimmt. Gegenüber der separaten Entwicklung bei jeder Höhe reichen $4d+1$ exakte Höhenauswertungen zur Rekonstruktion einer ganzen Familie. Die vollständigen Polynome liegen bis Tiefe zehn vor. [Beweis, Polynomdaten und Gegenrechnungen](strip-asymptotics/hoehenpolynome.md).
- **Folgerung.** Die Rechnung prüft den dominanten asymptotischen Zweig. Für eine Rekurrenz, die an jeder Breite gelten soll, bleibt auch der Beitrag kleinerer Exponentialterme zu kontrollieren.

## Eine Vorhersage und ihre einfachere Gesetzeshypothese vergleichen

- **Hypothese.** Die reguläre Vorhersage und eine auf beiden Validierungsgruppen verträgliche einfache Alternative können unterschiedliche wissenschaftliche Zwecke erfüllen.
- **Umsetzungsstand.** Das SDK zeigt beide ausgewählten Modelle an und plant aus den erlaubten Einstellungen eine Messung genau für dieses Paar.
- **Befund.** Auf 111 Physikumstellungen erreicht das breite SDK-Profil regulär 76 numerische Treffer und 20 exakte Identitäten, die einfache Alternative 73 und 25. Bei gemeinsamer Auswahlregel für die Solver bestehen 77 breite Java-Modelle und eines der 111 PySR-Modelle mit 12.000 Fitnessauswertungen. [Vergleichsregeln, Zeit und Einzelwerte](source-qualified-comparison/README.md).
- **Folgerung.** Für den vorgesehenen Einsatz sollten Vorhersagefehler und Identität getrennt betrachtet werden. Eine unterscheidende Messung setzt ausreichend weit auseinanderliegende Vorhersagen voraus.

## Gemessene Rückkopplung und erzwungene Schwingungen

- **Hypothese.** Eine automatisch gewählte implizite Spannungsrückkopplung kann gemessene Ausgangswerte über einen ganzen unbekannten Anregungsverlauf vorhersagen. Harmonie und Versuchsplanung lassen sich an separat erzeugten Resonanzdurchläufen kontrollieren.
- **Umsetzungsstand.** Der mathematische Kern passt zeitdiskrete Feedbackmodelle per QR und Oszillatorgesetze per Fourierprojektion an. Das Discovery-SDK stellt Modellwahl, Simulation und Auswahl einer unterschiedlichen Anregung bereit.
- **Befund.** Bei der realen Silverbox erreicht die gewählte kubische Rückkopplung im vollständigen Arrow-Test 0,326365 mV, die lineare Kontrolle 14,389203 mV. Bei vier synthetischen Testdurchläufen findet das kubische Gesetz beide ausgeprägten Sprünge. Die zusätzliche dritte Harmonische erhöht den Amplitudenfehler geringfügig. Die ausgewählte zusätzliche Messung unterscheidet beide Hypothesen, eine gleichverteilte Wahl gelingt in vier von acht Menüeinträgen. [Messwerte, Methoden und Maven-Reproduktion](silverbox/README.md) · [Abgleich aller drei Testsegmente mit dem offiziellen Python-Auswerter](silverbox/submission.md) · [Eigenständiger technischer Bericht, v1.0](https://doi.org/10.5281/zenodo.25021937) · [PDF](silverbox/technical-report-v1.pdf)
- **Folgerung.** Das Ergebnis rechtfertigt eine unabhängige physische Prüfung an weiteren Schaltungen. Die kubische Modellfamilie enthält physikalisches Vorwissen.

- [`PolynomialFeedback.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedback.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedback.java | public final class PolynomialFeedback { -->
- [`OscillatorBalance.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OscillatorBalance.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OscillatorBalance.java | public final class OscillatorBalance { -->
- [`SilverboxStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxStudyTest.java#L20) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxStudyTest.java | class SilverboxStudyTest { -->
- [`OscillatorStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/OscillatorStudyTest.java#L21) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/OscillatorStudyTest.java | class OscillatorStudyTest { -->

## Begrenzte Nachoptimierung frei simulierter Feedbackmodelle

- **Hypothese.** Ein vorhandener QR-Fit nach Gleichungsfehler kann durch Nachoptimierung des freien Simulationsfehlers genauer werden, ohne seine Struktur oder spätere Messwerte als Rückkopplung zu verwenden. Die Motivation und weitere Teilnehmerideen sind im [Primärquellenvergleich](participant-methods-20261212/README.md) dokumentiert.
- **Umsetzungsstand.** `PolynomialFeedbackRefinement` liegt im Mathematikkern; `RegelsucheDiscovery.refineFeedbackLaw` delegiert. Analytisch rekursive Sensitivitäten, der vorhandene QR-Löser, spaltenrelative Dämpfung und projizierte nichtnegative implizite Kubik erzeugen strikt verbessernde endliche Versuche. Messwertzahl, Speicher, Zielfunktionsversuche und gezählte Arbeit sind begrenzt. Zurückgegeben wird die beste akzeptierte endliche Lösung; ohne Verbesserung bleibt der Start erhalten. Die Standardauswahl wird nicht geändert.
- **Befund.** Zehn Kernkontrollen sowie SDK-Delegation und bestehende Dynamiktests bestehen. Ein anfänglicher Ableitungsfehler und zwei unabhängig reproduzierte Reviewbefunde wurden durch getrennte Regressionen geschlossen. Im [vorab festgelegten Panel](participant-methods-20261212/PROTOCOL.md) mit 24 Fällen, bekannten Strukturen und unabhängigen Anpassungs-, Validierungs- und externen Zeitreihen verbessert die rohe Nachoptimierung 22 externe rauschfreie Fehler und verschlechtert zwei. Die ausschließlich über Validierung gewählte Variante verbessert 21, verschlechtert keinen und behält drei Starts. Gegen neue verrauschte Beobachtungen beträgt der Median des Fehlerverhältnisses 0,9832, gegen die erzeugende Kurve 0,5311. Ursprünglicher Lauf und Wiederholung nach Review bleiben separat erhalten.
- **Folgerung.** Optionaler lokaler Parameterfit mit begründetem weiteren Qualifikationsbedarf. Bekannte Strukturen, kleiner Entwicklungsumfang und zusätzliche Rechenzeit begrenzen den Befund. Keine globale Stabilitäts- oder Konvergenzgarantie, keine vollständige NL-LFR-/SUBNET-Implementierung und keine neue Silverbox-Wertung.

- [`PolynomialFeedbackRefinement.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackRefinement.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackRefinement.java | public final class PolynomialFeedbackRefinement { -->
- [`PolynomialFeedbackRefinementTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackRefinementTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackRefinementTest.java | class PolynomialFeedbackRefinementTest { -->
- [`RegelsucheDiscovery.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java#L389) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java | public static PolynomialFeedbackRefinement.Result refineFeedbackLaw(PolynomialFeedback.Model seed, -->

## Validierungsgebundene Nachoptimierung von Feedbackgesetzen

- **Hypothese.** Der vorhandene freie Parameterfit lässt sich nach der unveränderten QR-Strukturwahl nur dann übernehmen, wenn er auf dem chronologischen Validierungsteil gewinnt; die Entscheidung und der anschließende Vollfit benötigen getrennte Belege.
- **Umsetzungsstand.** `PolynomialFeedback.selectFitted` hält das nur am Anpassungspräfix geschätzte gewählte Modell fest. `PolynomialFeedbackSelection` vergleicht genau dessen optionale Nachoptimierung auf dem Validierungsteil und refittet erst nach der Armwahl alle erlaubten Trainingswerte. Der neue SDK-Einstieg `discoverRefinedFeedbackLaw` delegiert, ohne bestehende Standards zu ändern. Ergebnisobjekte behalten Präfixfit, beide Validierungsfehler, Armwahl, Vollfit-Start und den tatsächlichen Vollfit samt möglichem Fallback; die Zulage gilt getrennt pro Nachoptimierung. [API-Vertrag](../discovery/feedback-refinement.md).
- **Befund.** 21 gezielte Kern-/SDK-/Dynamikkontrollen bestehen einschließlich Validierungsablehnung, exakter Bindungen, fehlender Rückwirkung späterer Validierungsantworten auf den Präfixfit und eines erst beim größeren Vollfit erschöpften Ressourcenlimits. Im [vorab festgeschriebenen Silverbox-Vergleich](silverbox/refinement-20261212/README.md) sinkt der ausschließlich auf Trainingsvalidierung gemessene RMSE bei unveränderter 20-Koeffizienten-Struktur von 0,237721 auf 0,221227 mV (6,94 %), die lineare Kontrolle von 6,167801 auf 6,117672 mV. Präfix- und Vollfit stoppen lokal nach jeweils zehn kubischen Iterationen innerhalb der festen Grenzen. Zwei Läufe sind außerhalb der Zeitangaben identisch; ein unabhängiger analytischer Simulator reproduziert alle zwölf gespeicherten Trainings-/Validierungsfehler bis auf höchstens 2,85·10⁻¹⁴ mV. Die offiziellen Testzeilen bleiben außerhalb dieses Trainingsversuchs. Eine [anschließend getrennt eingefrorene Testauswertung](silverbox/refinement-20261212/official-evaluation/README.md) verwendet ausschließlich die gespeicherten Vollfit-Koeffizienten und den unveränderten Autorenauswerter: kubisch 0,225626 / 0,290589 / 0,239058 mV gegenüber 0,246541 / 0,326365 / 0,251528 mV. Die lineare Kontrolle verschlechtert Arrow vollständig um 0,135 %. Alle zwölf endlichen Vektoren stimmen mit der unabhängigen analytischen Simulation bis auf 3,61·10⁻¹⁶ V überein.
- **Folgerung.** Wiederverwendbare optionale Verbindung von Strukturwahl, lokalem Fit und Validierungsentscheidung mit moderatem realem Validierungsgewinn. Der eingefrorene kubische Kandidat verbessert alle drei offiziellen Testsegmente in lokaler Auswertung, darunter Arrow vollständig um 10,96 %. Die Ergebnisse wurden am 12. Dezember 2026 als [Version 2 eingereicht](silverbox/submission-v2.md); die [Formularbestätigung](silverbox/submission-v2-receipt-20261212.md) belegt den Eingang. Kuratorenannahme und Ranglistenveröffentlichung sind noch nicht bestätigt. Der Befund begründet keine allgemeine Stabilitäts- oder Überlegenheitsgarantie. Der negative lineare Kontrollfall bleibt erhalten; höhere Iterationsbudgets sind durch den lokal konvergierten Trainingslauf nicht begründet.

- [`PolynomialFeedbackSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackSelection.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackSelection.java | public final class PolynomialFeedbackSelection { -->
- [`PolynomialFeedbackSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackSelectionTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackSelectionTest.java | class PolynomialFeedbackSelectionTest { -->
- [`SilverboxRefinementStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxRefinementStudyTest.java#L23) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxRefinementStudyTest.java | class SilverboxRefinementStudyTest { -->

- **Reproduktionsprüfung vom 14. Dezember.** Der [Bericht v2.1](silverbox/technical-report-v2.1.md) erhält die v2-Methode und alle Ergebniswerte. Die [Quellprüfung](silverbox/reproduction-audit-20261214/README.md) bestätigt den historischen v1-Lauf, die numerische Übereinstimmung auf Release 0.5.5, sämtliche v2-Koeffizienten am geprüften Main-Stand und alle zwölf eingefrorenen Testvektoren. Zwei Korrekturen betreffen ausschließlich die dokumentierte Python-Abhängigkeit und den fehlenden Fehlerexit des Auswerters. Die [vollständige Anleitung](silverbox/reproduction-addendum-20261214.md) bindet den öffentlich verfügbaren, tatsächlich geprüften Quellstand; ein zusätzlicher Wettbewerbserfolg wird nicht behauptet.

## Skalenfeste Validierungsfehler für Feedbackmodelle

- **Hypothese.** Unskalierte Fehlerquadrate können gültige Modelle bei großen Antwortwerten verlieren und bei sehr kleinen Antworten falsche Perfektion melden.
- **Umsetzungsstand.** Beide Feedback-Auswahlpfade nutzen den gemeinsamen numerischen Kern `RootMeanSquareError`. Restfehlerskalierung, kompensierte Addition und eine exakte Überlaufentscheidung an der oberen Double-Grenze erhalten den Zahlenbereich; nichtendliche Beobachtungen und nicht darstellbare Gesamtergebnisse bleiben unendlich.
- **Befund.** Beide Skalenregressionen scheitern am ursprünglichen Stand. Nach einer zusätzlich im unabhängigen Review gefundenen Grenzkorrektur bestehen 27 gezielte Java-Tests. Der unabhängige 84-Fälle-Oracle bestätigt sämtliche Endlichkeitsentscheidungen; acht endliche Werte unterscheiden sich um ein ULP. Die Trainingswiederholung erhält sämtliche eingefrorenen Silverbox-Modelle bytegleich. Die getrennte [Integration mit SDK-Revision 2 und Knickinteraktionen](feedback-metrics-20261212/sdk-v2-integration/README.md) besteht mit 100 gezielten Tests; 123 historische Quell- und Belegdateien bleiben bytegleich. [Fehlerläufe, Quellenbindungen und Nachprüfung](feedback-metrics-20261212/README.md).
- **Folgerung.** Die wiederverwendbare Numerikkorrektur verhindert skalenbedingte Fehlentscheidungen. Sie garantiert keine allgemein korrekt gerundete RMSE, beseitigt keine Definitionslücken eines Vorhersagemodells und begründet allein keinen neuen Wettbewerbswert.

- [`RootMeanSquareError.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/numeric/RootMeanSquareError.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/numeric/RootMeanSquareError.java | public final class RootMeanSquareError { -->
- [`RootMeanSquareErrorTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/numeric/RootMeanSquareErrorTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/numeric/RootMeanSquareErrorTest.java | class RootMeanSquareErrorTest { -->
- [`FeedbackValidationScaleTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FeedbackValidationScaleTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FeedbackValidationScaleTest.java | class FeedbackValidationScaleTest { -->

## Stabile Zweipolfilter mit symbolischer Eingangsanregung

- **Hypothese.** Ein stabiler linearer Filter mit symbolischer Eingangsanregung ergänzt Ausgangsfeedbackmodelle; freier Simulationsfit und Zustandsinitialisierung aus Vergangenheit können Messrauschen besser behandeln.
- **Umsetzungsstand.** `StableSecondOrderDynamics` verbindet vorhandene `ScientificFormula`-Basen mit einem auf tatsächlichen Koeffizienten geprüften Zweipolnenner. Begrenzte variable Projektion nutzt pivotiertes QR für Basisgewichte und zwei Zustände. `initialize` schätzt nur aus Vergangenheit; `simulate` akzeptiert keine Zukunftszielwerte. Ein dünner SDK-Aufruf ergänzt die bestehende Dynamik, ohne tabellarische Provider oder RK4 zu überladen.
- **Befund.** Im [vorab eingefrorenen synthetischen Panel](stable-dynamics-20261212/README.md) mit 48 Fällen sinkt der mediane gemessene Validierungsfehler bei 2% Rauschen für kubische Eingangsanregung von 1,00528 auf 0,04899 und für Tanh von 0,32015 auf 0,04660. Die passende implizite Feedbackkontrolle bleibt beim bisherigen Modell besser: 0,01126 gegenüber 0,09077. History-QR verbessert gegenüber zwei vergangenen Messwerten 50/72 verrauschte Basisvergleiche und verschlechtert 22. Alle 816 Kandidaten-/Ablationszeilen bleiben erhalten; 14 gezielte Kern-/SDK-Tests bestehen.
- **Folgerung.** Optionaler konkreter Dynamikbaustein mit belegtem Nutzen auf den passenden Entwicklungsfamilien, bei 195 statt fünf QR-Versuchen pro Fall. Feste bekannte Basislisten, Validierungsauswahl und zusätzlicher Aufwand begrenzen den Befund. Keine neue Wettbewerbszahl, kein allgemeiner Zustandsencoder und keine globale Stabilitätsgarantie für nichtlineare Rückkopplung oder undefinierte symbolische Anregungen.

- [`StableSecondOrderDynamics.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StableSecondOrderDynamics.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StableSecondOrderDynamics.java | public final class StableSecondOrderDynamics { -->
- [`StableSecondOrderDynamicsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StableSecondOrderDynamicsTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StableSecondOrderDynamicsTest.java | class StableSecondOrderDynamicsTest { -->
- [`StableDynamicsQualification.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StableDynamicsQualification.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StableDynamicsQualification.java | public final class StableDynamicsQualification { -->

## Lokale Ableitungsfilter für eindimensionale Messausreißer

- **Hypothese.** Lokale Medianabweichungen und entgegengesetzte Ableitungsausschläge können isolierte Messspitzen vor der Anpassung erkennen.
- **Umsetzungsstand.** Ein Forschungs-/Testtreiber vergleicht LS, die vorhandenen Huber/MAD- und AUTO-Fits sowie Hampel, direkte Sobel-Betragsschwellen und eine Sobel-Paarheuristik. Nur Anpassungsdaten werden gefiltert; unregelmäßige Raster führen bei Sobel zur Enthaltung. Keine produktive Vorfilterung oder neue SDK-Option.
- **Befund.** Im [vorab festgelegten Mechanismusvergleich](one-dimensional-outliers/README.md) mit vorgegebenen Basistermen entstehen 1.296 Fits auf 216 Datensätzen. Bei regelmäßigen Polynom-Messspitzen sinkt der mediane RMSE von 0,064024 (LS) auf 0,001451 (vorhandenes Huber/MAD); die Paarheuristik erreicht 0,001524. Beim echten schmalen Puls mit vorhandenem richtigem Term erreicht Huber 0,001813, die Paarheuristik 0,090362 und Hampel 0,103233. Beide Filter verlieren 10/12 Paarvergleiche dieser Kontrolle gegen Huber. Zwei vollständige Läufe sind bytegleich; acht gezielte Maven-Tests bestehen.
- **Folgerung.** Keine allgemeine Vorfilterung übernehmen. Messspitzen, echte kurze Signale, fehlende Modellterme und Definitionsfehler von Vorhersagen sind unterschiedliche Ursachen. Der Versuch ist keine freie Formelsuche und kein neuer ERBench-Leistungsbefund.

- [`OneDimensionalOutlierStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/OneDimensionalOutlierStudyTest.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/OneDimensionalOutlierStudyTest.java | public class OneDimensionalOutlierStudyTest { -->

## Messausreißer beim Anpassen von Formelkandidaten schwächer gewichten

- **Hypothese.** Der spektrale Rauschpegel der Restfehler kann die Schwelle für eine robuste Gewichtung besser bestimmen als die mediane absolute Abweichung (MAD).
- **Umsetzungsstand.** Die optionale Huber-Anpassung verwendet nur die Anpassungsdaten. Bei hinreichend dichtem Zeitraster und breitbandigem Spektrum schätzt sie die Streuung per FFT. Sonst verwendet sie MAD. Die unabhängigen Prüfgruppen behalten ihre bisherigen Fehlermaße.
- **Befund.** Beide robusten Verfahren verbessern alle 72 Anpassungen mit starken Ausreißern und vorgegebenen Termen. Bei weißem Rauschen sinkt der mediane relative Fehler der Streuungsschätzung von 6,51 % auf 5,21 %. Die FFT verbessert die Vorhersage gegenüber MAD in 62 von 120 Anwendungen und verschlechtert sie in 58. [Prüfdaten und Reproduktion](robust-spectral-fitting/README.md)
- **Folgerung.** Die robuste Anpassung bleibt wählbar. Bei einem echten kurzen Impuls verschlechtern sich alle 24 Anpassungen mit vorgegebenen Termen. Geringes Gewicht ist kein Nachweis eines Messfehlers.

- [`RobustEquationFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustEquationFit.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustEquationFit.java | public final class RobustEquationFit { -->
- [`SpectralNoise.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SpectralNoise.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SpectralNoise.java | public final class SpectralNoise { -->
- [`RobustCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustCandidates.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustCandidates.java | final class RobustCandidates { -->
- [`RobustEquationFitTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RobustEquationFitTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RobustEquationFitTest.java | class RobustEquationFitTest { -->

## Kurze zusammenhängende Ausschläge als eigene Formelterme prüfen

- **Hypothese.** Mehrere zeitlich benachbarte Abweichungen mit erkennbarem Anstieg und Abfall können auf einen fehlenden Term hinweisen. Dessen Aufnahme in die Formel kann den Ausschlag erhalten, während isolierte Störwerte weiterhin geringes Gewicht bekommen.
- **Umsetzungsstand.** Die optionale Suche passt Gauß- und Lorentzprofile an die Restfehler einer robusten Grundformel an. Sie schätzt die Lage und Breite auf den Anpassungsdaten und passt alle linearen Koeffizienten anschließend gemeinsam an. Der direkte Fit kann zusätzlich eine zweite, synchronisierte Messreihe verlangen.
- **Befund.** In einem [synthetischen Vergleich mit vorab festgelegten Fällen](robust-transient-candidates/README.md) sinkt der Fehler der freien Suche in 64 von 72 Impulsfällen, bleibt siebenmal gleich und steigt einmal. Bei den 72 Kontrollen bleibt er gleich. Ein glatter Sensorfehler mit demselben Verlauf wie ein echter Impuls verschlechtert alle 24 Fits mit vorgegebenen Basistermen.
- **Folgerung.** Die Zusatzsuche ist für zeitlich aufgelöste Ereignisse vorgesehen. Eine zweite Messung hilft bei einseitigen Störungen, kann aber echte Ereignisse unterdrücken, wenn die Sensoren verschiedene Vorgänge sehen oder zeitlich versetzt messen.

- [`TransientEquationFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TransientEquationFit.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TransientEquationFit.java | public final class TransientEquationFit { -->
- [`TransientSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TransientSearch.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TransientSearch.java | final class TransientSearch { -->
- [`TransientEquationFitTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TransientEquationFitTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TransientEquationFitTest.java | class TransientEquationFitTest { -->
- [`TransientEquationDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/TransientEquationDiscoveryTest.java#L15) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/TransientEquationDiscoveryTest.java | class TransientEquationDiscoveryTest { -->

## Kurze Ereignisse mit zeitversetzten Sensoren bestätigen

- **Hypothese.** Ein vorab gemessener relativer Zeitversatz kann verhindern, dass die Bestätigung durch einen zweiten Sensor echte Impulse verwirft.
- **Umsetzungsstand.** Die optionale Kalibrierung berechnet die normierte Kreuzkorrelation per FFT. Sie begrenzt den Einfluss von Spitzen und lässt mehrdeutige Zuordnungen offen. Bei mäßiger Korrelation müssen beide Fensterhälften den Versatz stützen. Nur der Vergleich der Ereigniszeiten verwendet die Korrektur.
- **Befund.** In 120 synthetischen Fällen mit echtem verzögertem Impuls sank der Vorhersagefehler, in 60 Fällen mit gemeinsamem Sensorfehler stieg er. Auf sechs weiteren realen Aufnahmen mit zusätzlichen Störspitzen ergaben sich bei verschobenen Kopien 69 von 72 Treffern gegenüber 46 mit einfacher Korrelation. Bei unterschiedlichen Kanälen ohne Zusatzstörung waren es 45 gegenüber 68. [Versuchsaufbau und Ergebnisse](sensor-lag/README.md)
- **Folgerung.** Nur mit separatem Kalibrierfenster und begründeter Annahme eines festen Versatzes anwenden. Gleichartige Störungen beider Sensoren bleiben von echten Impulsen ununterscheidbar.

- [`SensorLag.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SensorLag.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SensorLag.java | public final class SensorLag { -->
- [`SensorLagTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SensorLagTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SensorLagTest.java | class SensorLagTest { -->
- [`SensorLagDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SensorLagDiscoveryTest.java#L11) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SensorLagDiscoveryTest.java | class SensorLagDiscoveryTest { -->

## Einfache Konstanten in gefundenen Formeln

- **Hypothese.** Ein geschätzter Parameter nahe einem einfachen Bruch kann eine kürzere Gesetzesform ergeben, wenn die Messungen beide Varianten zulassen.
- **Umsetzungsstand.** Die breite SDK-Suche vergleicht die gebundene Variante mit der freien Formel auf zwei zurückgehaltenen Teilen der Trainingsdaten. Die freie Formel bleibt als Kandidat verfügbar.
- **Befund.** Über vier Trainingsziehungen steigen die algebraisch bewiesenen Identitäten auf Transform von 5/6/5/7 auf 25/22/21/31. Alle 2.952 numerischen Bestehensentscheidungen auf den einzelnen Testbereichen für die reguläre und die relative Auswahl bleiben gleich. [Einzelmessungen und Reproduktion](simple-constant-discovery.md)
- **Folgerung.** Die alternative Bindung verbessert die Gesetzeserkennung bei gleicher numerischer Aufgabenabdeckung im isolierten Versuch. Die Validierung muss messbare Abweichungen von einfachen Parametern schützen.

- [`SimpleConstantSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SimpleConstantSearch.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SimpleConstantSearch.java | final class SimpleConstantSearch { -->

## Kostenbegrenzte Versuchsreihen mit erneuter Modellanpassung

- **Hypothese.** Nach einer unterscheidenden Messung können sich Koeffizienten und Kandidaten ändern. Gezielte Folgeversuche können bei gleichem Kostenbudget den Vorhersagefehler auf unabhängigen Einstellungen senken.
- **Umsetzungsstand.** Der gemeinsame Discovery-Dienst kauft Messungen aus einem vorgegebenen Menü und wiederholt die Gleichungssuche. Informationsgewinn pro Kosteneinheit und gepoolte Wiederholungsstreuung liegen im Mathematikmodul. Das Java-SDK delegiert unter Beibehaltung seiner öffentlichen Typen. Der interne Befehl `domains experiment` verwendet denselben Dienst mit bereitgestellten Beobachtungen und zeigt vor dem Kauf eingefrorene Prognosen an. Der DiscoverPhysics-Adapter passt effektive Teilchenkräfte an verrauschte Bahnen an und exportiert ausführbare Vorhersagen samt Erklärung. Die [öffentliche Vergleichsauswertung](active-equation-experiments/public-suite.md) verwendet die Testfälle und Weltvarianzen des Veranstalters.
- **Befund.** In acht kollinearen Sensorkalibrierungen sinkt der unabhängige mittlere absolute Fehler von 1,543207 bei Zufallswahl auf unter 0,000001. Auf vier öffentlichen Teilchenwelten wird bei fünf Trajektorien pro Lauf der Fehler durch gezielte Auswahl in 21 von 32 Testvergleichen kleiner. Bei jedem der vier Budgets von zwei bis fünf Experimenten erreichen beide Strategien dieselben 24 von 32 Trajektorien mit lokal normiertem Fehler unter 0,1. Bei einem Abbruch nach einer einzelnen bezahlten Bestätigung sparen die beiden Auswahlverfahren auf den zwei zusätzlichen Starts acht beziehungsweise elf von 40 Käufen und verlieren jeweils einen von 25 bestandenen externen Tests. Mit zwei bezahlten Bestätigungen und sechs Starts spart gezielte Auswahl acht von 120 Käufen bei unverändert 73 von 96 externen Treffern. Zufallswahl spart 13 Käufe und verliert zwei Treffer. [Protokoll, Einzelwerte und Vergleichsverfahren](active-equation-experiments/README.md). Auf den acht unterstützten öffentlichen Welten mit fünf Prozent Rauschen erreichen bei je zwei Starts drei von 16 gezielten und vier von 16 zufälligen Anpassungen die Trajektoriengrenze 0,1. Drei weitere Welten bleiben als nicht unterstützte Eingabeformate erfasst. [Veranstalter-Testfälle und 44 Einzelergebnisse](active-equation-experiments/public-suite.md#ergebnis-mit-fünf-käufen) Der [separate Java-SDK-Vergleich](active-equation-experiments/sdk-public-tapes.md) verwendet dieselben Messbänder mit getrennten Seeds. Bei sechs Zweiteilchenwelten liegen 21 von 24 SDK-Prognosen näher an den Testmessungen als geradlinige Bewegung und 13 näher als das Python-Kraftmodell.
- **Reguläre Anpassung.** Gemeinsame Abstandsgeometrie und Normalgleichungssummen liefern auf 16 bezahlten Bändern bei allen 5.376 geprüften Rangplätzen dieselben Modelle und Exporte. Die mediane CPU-Zeit des vollständigen Fits sinkt von 121,54 auf 64,22 ms. [Ranglisten und Streuung der gemessenen Zeiten](active-equation-experiments/cloud-field/README.md#wiederverwendung-im-regulären-fitter)
- **Feldgeometrie.** Auf denselben 16 Bändern mit je fünf Käufen verschlechtert ein anhand der sichtbaren Punktwolke geformtes zweites Feld 63 von 64 externen Bewertungen gegenüber dem radialen Schwerpunktfeld. Auf den zwei neuen Starts kippen zwei von 16 Tests über die Fehlerschwelle. [Vergleich der beiden Modellfamilien](active-equation-experiments/cloud-field/README.md)
- **Folgerung.** Der Nutzen hängt von der Variation im angebotenen Menü und angemessenen Modellklassen ab. Für das geprüfte Fehlerziel bringt die aktive Strategie auf diesem Panel keine Ersparnis an Experimenten. Bereits die beiden gemeinsamen Kalibrierungen reichen für drei Welten. In der Welt mit beweglichen unsichtbaren Quellen verfehlen alle geprüften Budgets die lokale Fehlerschwelle.

- [`ActiveEquationExperiments.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ActiveEquationExperiments.java#L21) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ActiveEquationExperiments.java | public final class ActiveEquationExperiments { -->
- [`OfferSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OfferSelection.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OfferSelection.java | public final class OfferSelection { -->
- [`ActiveExperimentCommand.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/cli/ActiveExperimentCommand.java#L19) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/cli/ActiveExperimentCommand.java | public final class ActiveExperimentCommand { -->
- [`ActiveEquationExperimentsTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ActiveEquationExperimentsTest.java#L15) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ActiveEquationExperimentsTest.java | class ActiveEquationExperimentsTest { -->

## Vollständige Evidenz für aktive Physikvergleiche

- **Hypothese.** Ein vor der Erhebung festgelegtes Panel und überprüfte Ergebnisartefakte verhindern, dass fehlgeschlagene Läufe oder uneinheitliche Budgets einen vermeintlichen Vorteil erzeugen.
- **Umsetzungsstand.** Der öffentliche DiscoverPhysics-Lauf friert Protokoll, Quellenhashes und Umgebung vor der ersten Messung ein. Ein Auditor verlangt alle deklarierten Welt-Seed-Auswahl-Kombinationen, passende Normalisierung und unveränderte Gesetze, Erklärungen und Messbänder. Gewöhnliche Fehler bleiben mit Diagnose im Nenner.
- **Befund.** Alle 25 Adaptertests bestehen, darunter 14 Evidenztests. Diese weisen unter anderem ausgelassene Zeilen, manipulierte Artefakte, verkürzte neu gehashte Messbänder und nichtendliche vermeintlich gültige Fehler zurück. Der Lerner und die historischen 44 Ergebnisse bleiben unverändert. [Vertrag und lokale Reproduktion](active-equation-experiments/public-suite.md#eingefrorene-evidenz-und-vollständiger-nenner)
- **Folgerung.** Das verbessert die Prüfbarkeit weiterer Vergleiche, nicht die Trefferquote. Die [Quellenprüfung vom 10. Dezember](frontier-2026-12-10.md) priorisiert allgemeinere Kandidaten, schwache Dynamikformen und exakte implizite Beziehungen; jede mathematische Änderung benötigt einen eigenen Vergleich.

- [`evidence.py`](../../scripts/discover_physics/evidence.py#L82) <!-- strategy-code: scripts/discover_physics/evidence.py | def freeze(output, upstream, revision, worlds, seeds, budget, variances, learner): -->
- [`test_evidence.py`](../../scripts/discover_physics/test_evidence.py#L15) <!-- strategy-code: scripts/discover_physics/test_evidence.py | class EvidenceTest(unittest.TestCase): -->

## Mehrteilchenkräfte aus integralen Geschwindigkeitsbilanzen

- **Hypothese.** Vollständige Mehrteilchenbahnen, sichtbare Massen und ganze zurückgehaltene Trajektorien können gemeinsame oder unterschiedliche Quellengewichte ohne numerische zweite Ableitung identifizieren.
- **Umsetzungsstand.** Ein begrenzter Java-Kern vergleicht radiale Kräfte, Massenexponenten und affine Körperfelder. Beobachtete unbewegte Teilchen sind eine konkurrierende, zusätzlich bestrafte Hypothese. Das einheitliche SDK liefert unveränderliche ausführbare Gesetze; eine eingeschränkte Variante erlaubt denselben Vergleich ohne einzelne Quellengewichte und Körperfeld. Die optionale schwache Positionsform verwendet denselben Fitter und den gemeinsam geprüften Bilanzbaustein; die reguläre Geschwindigkeitsform bleibt unverändert. Der [Dreiarm-Folgeversuch](integral-particle-dynamics/public-protocol-v2.md) ist vor der Ausführung festgelegt.
- **Befund.** Neun Partikeltests, fünf Tests des schwachen Bilanzbausteins und ein SDK-Test bestehen; ein mobiler Transferfall behält bei massiv verfälschten Geschwindigkeiten exakt denselben Positionsfit. Auf 48 vorab festgelegten synthetischen Testzuständen ist der ursprüngliche volle Kern genauer als ballistische Bewegung; gegenüber gemeinsamen Quellen ohne Körperfeld gewinnt er auf 32 Zuständen und liefert auf 16 dieselben Fehler. Alle 96 Modellprognosen sind endlich. Schon Rauschen von 10⁻⁴ verhindert jedoch die strenge Fixpunkterkennung und erhöht dort den Fehler von 1,28 × 10⁻⁸ auf 0,00621. [Protokoll, Vergleichsverfahren, Einzelwerte und Grenzen](integral-particle-dynamics/README.md)
- **Qualitätserhaltung.** Die anschließende Methodenzerlegung hält das bestehende Komplexitätsgate ein; 30/30 Fits auf den erhaltenen öffentlichen Messbändern bleiben ohne numerische Toleranz identisch. Historische Solverquellen und Laufartefakte bleiben getrennt wiederherstellbar. [Refaktor und exakter Vergleich](integral-particle-dynamics/refactor-validation.md)
- **Folgerung.** Im separat eingefrorenen [Originallauf](integral-particle-dynamics/public-v1.md) liefern inzwischen alle drei neuen Verträge endliche Prognosen: Ringfall 4/4 unter der Trajektoriengrenze, beide massenbehafteten Welten jeweils 0/4. Jede Strategie erreicht 2/6; aktive Auswahl ist zweimal genauer, zweimal gleich und zweimal schlechter. Damit existieren ausführbare Adapter für alle elf öffentlichen Verträge, jedoch weder allgemeine Physiküberlegenheit noch offizielle Wertung. Im [anschließenden Vergleich identischer neuer Messbänder](integral-particle-dynamics/public-v2.md) erreichen V2 und V8 jeweils 2/6 Treffer, W8 1/6. Trotz vier kleineren Fehlern je Vergleich verliert W8 einen bisherigen Treffer und bleibt opt-in; der Default bleibt unverändert.

- [`ParticleDynamics.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ParticleDynamics.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ParticleDynamics.java | public final class ParticleDynamics { -->
- [`ParticleDynamicsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ParticleDynamicsTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ParticleDynamicsTest.java | class ParticleDynamicsTest { -->
- [`ParticleDynamicsDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ParticleDynamicsDiscoveryTest.java#L9) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ParticleDynamicsDiscoveryTest.java | class ParticleDynamicsDiscoveryTest { -->

## Gemeinsame Anpassung von Schwingung und Grundverlauf

- **Hypothese.** Ein veränderlicher Grundverlauf oder eine Amplitude mit wechselndem Vorzeichen kann eine Schwingung in einer Messgröße verdecken. Die gemeinsame Anpassung von Grundverlauf und Quadraturen kann die Frequenz trotzdem sichtbar machen.
- **Umsetzungsstand.** Der mathematische Kern prüft arithmetische Phasenkoordinaten mit einem affinen Grundverlauf und unabhängig veränderlichen Sinus- und Kosinuskoeffizienten. Zusätzlich prüft er eine exponentielle Hülle. Über `withModulatedHarmonics()` erhält das SDK die ausführbaren Formeln samt Validierung.
- **Befund.** Auf den sechs bekannten zusammengesetzten Familien steigt die externe Trefferzahl von 4 auf 15 bei 24 Ziehungen. In einer zusätzlichen vorab festgelegten Studie steigt sie von 2 auf 11 bei 12 Ziehungen. Auf den 240 öffentlichen LLM-SRBench-Aufgaben bleibt die Menge der automatisch gelösten Aufgaben in vier Trainingsziehungen gleich. [Versuch, Kontrollen und Laufzeit](joint-wave-response.md)
- **Folgerung.** Modulation und Grundverlauf lassen sich bei einigen unbekannten Schwingungen gemeinsam bestimmen. Für die verbliebenen Physikumstellungen des öffentlichen Benchmarks sind weitere Ausdrucksformen oder eine andere Auswahl erforderlich.

- [`ModulatedHarmonicSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulatedHarmonicSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulatedHarmonicSearch.java | final class ModulatedHarmonicSearch { -->
- [`ModulatedHarmonicFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulatedHarmonicFit.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModulatedHarmonicFit.java | final class ModulatedHarmonicFit { -->

## Gemeinsame Koordinatenpaare und rational angepasste Gesetze

- **Hypothese.** Ein Paar gemeinsam nützlicher Koordinaten kann trotz schwacher Einzelkorrelationen wiedergefunden werden. Kleine Brüche können eine numerisch gute Formel zu einer exakten Identität machen.
- **Umsetzungsstand.** Die zuschaltbare SDK-Suche behält das gierige Portfolio bei, prüft zusätzliche Paare und gemeinsam verwendete Zwischenterme. Sie bindet kleine rationale Koeffizienten auf dem Anpassungsfold, schätzt verbleibende Parameter neu und prüft beide internen Validierungsgruppen.
- **Befund.** In acht öffentlichen ERBench-Strukturfamilien mit zwei Ziehungen steigt die offizielle symbolische Recovery gegenüber dem bisherigen Koordinatenprofil von 0/16 auf 2/16. Beide zusätzlichen Identitäten stammen von derselben Familie. Beide Profile bestehen vier numerische Extrapolationen. PySR und UDFS erzielen je 0/16 symbolische und numerische Treffer bei den festgelegten Budgets. Ein vollständiger PySR-Wiederholungslauf liefert 16/16 Ausdrücke und bestätigt diese Trefferzahlen. Auf den nächsten 24 vorab festgelegten Familien erreichen beide Java-Profile dieselben 4/48 Identitäten. Die numerische Extrapolation steigt von 16/48 auf 17/48. [Einzelwerte, Vergleichsverfahren und Reproduktion](erbench/README.md).
- **Folgerung.** Der symbolische Pilotgewinn wiederholt sich auf den 24 zusätzlichen Familien nicht. In einer ihrer Ziehungen verbessert sich die numerische Extrapolation. Die Erweiterung bleibt zuschaltbar.

- [`RationalCoordinateFit.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RationalCoordinateFit.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RationalCoordinateFit.java | final class RationalCoordinateFit { -->

## Den Definitionsbereich der gesamten Formel vor der Extrapolation prüfen

- **Hypothese.** Stichproben können Polstellen oder schmale Bereiche mit ungültigen Wurzeln verfehlen. Ein größerer vermuteter Bereich kann zugleich korrekte Gesetze verwerfen.
- **Umsetzungsstand.** `selectForBox` prüft typisierte Ausdrücke mit Intervallen einschließlich der Randpunkte und Zwischenwerte. Für unbekannte Einsatzgrenzen prüft `selectForExtrapolation` zusätzlich eine ganze beobachtete Spannweite. Der zusätzliche Bereich ist eine Annahme. Der Vergleich beider Validierungsfehler begrenzt den Austausch von Formeln.
- **Befund.** Auf 704 bekannten Ziehungen sinkt die Zahl extremer Fehler mit dem in main verfügbaren Suchprofil von 39 auf 30 mit der halben und auf 29 mit der zusätzlichen ganzen Spannweite. Beide Bereichsprüfungen verlieren zwei der ursprünglich 126 Treffer. [Versuchsaufbau, Gegenbeispiele und Prüfdaten](guarded-formula-domains/README.md)
- **Folgerung.** Wenn ein fachlich zulässiger Bereich bekannt ist, diesen direkt angeben. Die heuristische Wahl und die strenge Intervallprüfung bleiben getrennte Optionen.

- [`FormulaDomain.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaDomain.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaDomain.java | final class FormulaDomain { -->
- [`EquationSearchResult.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchResult.java#L76) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchResult.java | public Optional<RankedEquation> selectForBox(double[] lower, double[] upper, -->
- [`GuardedDomainTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/GuardedDomainTest.java#L17) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/GuardedDomainTest.java | class GuardedDomainTest { -->

## Gezielte Gegenbeispiele bei unentschiedenen Formelintervallen

- **Hypothese.** Eine durch Intervalle geführte Unterteilung findet schmale Definitionslücken, die feste Proben verfehlen, ohne unentschiedene Intervalle allein zur Ablehnung zu verwenden.
- **Umsetzungsstand.** Die optionale Extrapolationsauswahl ergänzt ihre bestehende Stichprobenkontrolle um höchstens 256 Teilbereiche bis Tiefe 64. Jede zusätzliche Ablehnung verlangt eine tatsächlich ausgewertete nichtendliche Vorhersage. Schutzregeln für exakte Gesetze und interne Validierungsqualität bleiben erhalten.
- **Befund.** In einem vorab festgelegten Mechanismustest werden 128/128 konstruierte Definitionslücken erkannt, gegenüber 0/128 durch die bisherigen festen Proben. Alle 128 gültigen Kontrollen bleiben erhalten. Auf 34 bereits bekannten öffentlichen ERBench-Ziehungen bleiben alle 34 Modellauswahlen identisch; dort entsteht kein Vorhersagegewinn. Die konstruierten Kontrollen belegen keinen externen Benchmarkgewinn. [Protokoll, Einzelwerte und Grenzen](adaptive-domain-witnesses/README.md)
- **Folgerung.** Die gezielte Prüfung schließt eine belegte Lücke der optionalen Heuristik. Für bekannte fachliche Grenzen bleibt die strenge Bereichsprüfung vorgesehen; eine erfolglose Gegenbeispielsuche ist kein Gültigkeitsnachweis.

- [`FormulaDomainWitness.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaDomainWitness.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaDomainWitness.java | final class FormulaDomainWitness { -->
- [`FormulaDomainWitnessTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaDomainWitnessTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaDomainWitnessTest.java | class FormulaDomainWitnessTest { -->

## Extreme Extrapolationsfehler vor der Modellwahl erkennen

- **Hypothese.** Zusätzliche Eingaben aus einem erweiterten Trainingsbereich können erkennen lassen, wann eine gefundene Formel außerhalb der Messdaten instabil wird.
- **Umsetzungsstand.** Ein öffentlich reproduzierbarer Forschungsversuch prüft die eingefrorenen Formeln des Java-Profils `joint` an 1.024 Halton-Punkten und ersetzt auffällige Formeln versuchsweise durch den Trainingsmedian. Zusätzlich prüft `withExtrapolationSelection()` die sparsame Hypothese und anschließend bis zu insgesamt 32 verschiedene validierte Ausdrücke. Auf 1.024 festen Proben muss jede Vorhersage endlich sein. Ihr Abstand zum Trainingsmedian darf höchstens das Millionenfache der größten beobachteten Abweichung vom Median betragen (Skalenuntergrenze 10⁻¹²). Die Proben erweitern jede Achse um eine halbe Spannweite. Bei einseitigen Messungen behalten sie das beobachtete Vorzeichen. Überschreitet die Erweiterung null, liegt die neue Grenze auf halbem Abstand zwischen dem nächsten Messwert und null. `selectForDomain` verwendet stattdessen die fachlich zulässigen Punkte und Antwortgrenzen des Aufrufers. Leere Auswahl bedeutet Enthaltung. Der ERBench-Adapter `stable` liefert dann den Trainingsmedian.
- **Befund.** In zwei getrennten ERBench-Stichproben sinkt die Zahl extrem großer oder nichtendlicher Fehler von 8 auf 4 bei 64 Ziehungen und von 6 auf 3 bei 128 weiteren. Bei allen neun Änderungen aus sieben Familien sinkt der externe skalierte RMSE. Die symbolische Recovery bleibt bei diesen neun Paaren null. Eine zusätzliche Gegenprobe umfasst sechs bekannte Gesetze und zwei Ziehungen pro Gesetz. Auf 129 neuen positiven Punkten je Ziehung bestehen die reguläre und die Auswahl mit vorgegebenem positivem Bereich 12/12. Die [erste automatische Auswahl](https://github.com/carstenartur/Regelsuche/commit/9e2f95f67cdc56ead0422b640479f6d952dbeeeb) besteht 8/12: Bei Logarithmus und Wurzel prüft sie negative Eingaben. Mit erhaltener Achsenseite besteht die automatische Auswahl 12/12. Der erlaubte Wertebereich außerhalb der Stichprobe bleibt eine fachliche Annahme. [Versuchsaufbau, Grenzen, Rohdaten und Reproduktion](erbench/extrapolation-stress/README.md).
- **Historische Zusatzanalyse.** Auf den beiden bereits bekannten Panels erzielt die SDK-Auswahl dieselben Extremfallzahlen wie der Median-Ersatz (4/64 und 3/128). Gegenüber dem Median ist ihr skalierter RMSE achtmal kleiner, dreimal größer und 181-mal gleich. Auf dem vorab festgelegten frischen Panel wählt sie 64/64 dieselben Formeln wie die reguläre Auswahl. [Rohdaten, Reproduktion und Abgrenzung](erbench/stable-selection/historical.md)
- **Folgerung.** Die Probe kann auf instabile Vorhersagen hinweisen. Sie übersieht zwei nichtendliche Fälle und einen Fehler von 2,76 × 10¹⁹⁹. Für eine automatische Auswahl wäre nachzuweisen, dass auch gültige, stark wachsende Gesetze erhalten bleiben.

- [`ExtrapolationSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationSelection.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationSelection.java | final class ExtrapolationSelection { -->
- [`audit.py`](erbench/extrapolation-stress/audit.py#L36) <!-- strategy-code: docs/research/erbench/extrapolation-stress/audit.py | def freeze(train, models, output): -->

## Exakte Polynomkoeffizienten aus Beobachtungen

- **Hypothese.** Ein in rationaler Arithmetik bestimmtes Polynom kann aus numerisch ungenauen Koeffizienten eine überprüfbare Formel machen, wenn die beobachteten Zahlen das zulassen.
- **Umsetzungsstand.** `withExactObservedPolynomials()` lernt für einzelne Spalten bis Grad sechs. Die Schätzung verwendet die Fit-Gruppe. Beide internen Validierungsgruppen müssen das rationale Gesetz für jede Zeile bestätigen.
- **Befund.** Im bekannten Folgepanel steigen exakte Identitäten von 4/48 auf 6/48 und strenge Extrapolationen von 17/48 auf 18/48. Die zusätzlichen Identitäten betreffen dieselbe Familie. Auf 48 weiteren Ziehungen wurden identische Formeln ausgewählt. Bei nochmals 192 frischen Ziehungen erfüllten sechs die vorab festgelegten Eingangskriterien. Alle sechs Verfahren erzielten dort null Treffer. [Vergleich, Anwendbarkeit und Kontrollen](erbench/exact-polynomial.md)
- **Folgerung.** Die zuschaltbare Rekonstruktion ist für exakt beobachtete univariate Polynome qualifiziert. In den vorliegenden frischen Wettbewerbsfamilien ist kein zusätzliches Gesetz nachgewiesen.

- [`ExactObservedPolynomial.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactObservedPolynomial.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactObservedPolynomial.java | final class ExactObservedPolynomial { -->

## Exakte mehrdimensionale Polynome

- **Hypothese.** Rationale lineare Algebra kann exakte Koeffizienten für affine Zusammenhänge, paarweise Interaktionen und Quadrate aus mehreren geeigneten Messgrößen bestimmen.
- **Umsetzungsstand.** Ein zuschaltbares SDK-Profil prüft höchstens 61 Basisansätze, den eindeutigen rationalen Rang sowie alle internen Fit- und Validierungszeilen.
- **Befund.** Auf 48 separat generierten Fällen steigt die Zahl strenger Identitäten von 6 auf 29. Alle 187 verglichenen externen ERBench-Ziehungen liefern mit beiden Profilen dieselbe Formel. Die unabhängige affine Referenz löst alle zwölf affinen Kontrollen exakt. [Einzelwerte, Nenner und Vergleichszeiten](erbench/multivariate-exact.md)
- **Folgerung.** Der nachgewiesene Gewinn betrifft vor allem exakt beobachtete bivariate Produkte und Quadrate im kontrollierten Versuch. Für die zusätzlichen externen Familien ist der Wettbewerbsstand unverändert. Die separate Rangwahl eines auf den Beobachtungen rational nachgerechneten Polynoms erreicht auf denselben Kontrollen 36/48 Identitäten und 42/48 strenge Extrapolationen. Auf weiteren 32 externen Ziehungen hatten beide exakten Verfahren ungeeignete Zielwerte und beide Modellwahlen lieferten dieselben Ausdrücke. [Paarvergleich mit den Positionen im Ranking](erbench/observed-law.md)

- [`ExactMultivariateSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactMultivariateSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExactMultivariateSearch.java | final class ExactMultivariateSearch { -->

## Einfache rationale Koeffizienten bei gerundeten Messungen

- **Hypothese.** Rationale Koeffizienten können auf unabhängigen Teilen eines gerundeten Datensatzes stabil bleiben.
- **Umsetzungsstand.** Zwei disjunkte Teilanpassungen müssen dieselben Koeffizienten ergeben. Sämtliche intern untersuchten Beobachtungen müssen innerhalb ihres Zielintervalls liegen.
- **Befund.** Ein kontrolliertes gerundetes Produkt liefert die erzeugenden Brüche. Beide Profile wählen auf 16 frischen öffentlichen ERBench-Ziehungen dieselben Formeln. [Paarvergleich](scientific-source-portfolio/README.md)
- **Folgerung.** Das Ergebnis ist eine empirische, auf den angegebenen Rundungsradius bedingte Erklärung. Ein zusätzlicher externer Treffer steht aus.

- [`RoundedRationalLaws.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RoundedRationalLaws.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RoundedRationalLaws.java | final class RoundedRationalLaws { -->

## Budgetierte Suche nach Koordinaten unter Potenzen, Wurzeln und Quotienten

- **Hypothese.** Eine arithmetische Zwischenkoordinate kann gemeinsam mit einer äußeren Funktion und einem messbaren Vorfaktor neue Gesetze erklären.
- **Umsetzungsstand.** Das zusätzliche SDK-Profil prüft ein begrenztes Wörterbuch, passt aussichtsreiche Kombinationen gemeinsam an und kontrolliert den vollständigen Ausdruck.
- **Befund.** Im Vier-Ziehungen-Versuch steigen die numerischen Treffer bei relativer Auswahl. Beide zusätzlichen Transform-Aufgaben der Hauptziehung stammen von derselben Ursprungsgleichung. Die algebraische Identitätsquote sinkt. [Vier Ziehungen und Kandidatenablation](composed-coordinate-laws.md).
- **Folgerung.** Das Verfahren bleibt zuschaltbar. Im [separaten Versuch auf acht weiteren Familien und Kontrollen](composed-coordinate-transfer/README.md) zahlen sich zusätzliche Hypothesen bei der automatischen Auswahl bislang nicht aus.

## Verschachtelte Messgrößen und Residuen ausführbarer Formeln

- **Hypothese.** Eine Kombination von Spalten kann als Funktionsargument geeignet sein, auch wenn der Zwischenausdruck selbst die Zielwerte kaum erklärt. Die Residuen einer bereits gefundenen Formel können auf eine weitere Abhängigkeit hinweisen.
- **Umsetzungsstand.** Das breite Suchprofil bildet innere Koordinaten aus bis zu drei Spalten und prüft unter anderem eine freie Frequenz auf diesen Koordinaten. Die Residualsuche kann Basismodelle unterschiedlicher Komplexität verfeinern. Das SDK nimmt dazu auch eine eingefrorene Formel direkt entgegen.
- **Befund.** Im Vergleich zu #1492 gewinnt die relative Auswahl in jeder der vier LLM-SRBench-Trainingsziehungen netto drei Aufgaben. Der verfügbare Kandidatenbestand im Hauptlauf erreicht 198 von 240. Die automatische Auswahl löst 190. Bei einem zusätzlichen vorab festgelegten Test steigt die Zahl erfolgreicher Anpassungen auf sechs zusammengesetzten Familien von 0/24 auf 4/24. Die vier Treffer gehören zu einer Familie. [Benchmark, Unterschiede je Aufgabe und Reproduktion](compositional-equation-discovery.md) · [Familientest und Gegenproben](held-out-expression-discovery/results.md)
- **Folgerung.** Der neu entdeckte Kosinus einer Zeit mal Frequenzdifferenz und die Übertragung auf die Schwingung eines Summenquotienten stützen die Suche nach Zwischenkoordinaten. Die übrigen fünf Transferfamilien brauchen zusätzliche Hypothesen. Im erweiterten Bestand wählt das auf Vorhersagefehler ausgerichtete Profil seltener eine exakte Identität als die isolierte Konstantenbindung.

- [`NestedArgumentSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedArgumentSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NestedArgumentSearch.java | final class NestedArgumentSearch { -->
- [`ResidualEquationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualEquationSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualEquationSearch.java | final class ResidualEquationSearch { -->
- [`ScientificHeldOutExpressionStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificHeldOutExpressionStudyTest.java#L21) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificHeldOutExpressionStudyTest.java | class ScientificHeldOutExpressionStudyTest { -->

## Wissenschaftliche Gleichungen aus mehreren Messgrößen

- **Hypothese.** Die gemeinsame Suche nach Potenzprodukten, kleinen Summen und Quotienten von Funktionen kann Messdaten aus mehreren Disziplinen erklären. Konkurrierende empirische Formeln können eine nächste Messung begründen. Zwei getrennte Variablengruppen können zusammengesetzte Modelle erklären. Eine an kleinen Zielbeträgen orientierte Auswahl könnte proportionalen Vorhersagefehler verringern. Auch wenn viele Terme zur Wahl stehen, können wenige schrittweise anhand der Residuen gewählte Glieder genügen. Mehrere konkurrierende Termmengen und eine äußere Funktion um eine gefundene Summe könnten weitere Gesetze darstellen. Wachstumsraten und Frequenzen in den Residuen könnten zusätzliche Termfamilien identifizieren.
- **Umsetzungsstand.** Das Discovery-SDK delegiert an den mathematischen Kern. Dieser schätzt Potenzprodukte, additive Wechselwirkungen, Frequenzen und rationale Funktionen. Für gemeinsam oder ganzzahlig gebundene Koeffizienten vergleicht das SDK jede eingeschränkte Formel mit ihrer freien Ausgangsformel auf zwei zurückgehaltenen Trainingsmengen. Für jedes Vergleichspaar kann es aus erreichbaren Einstellungen den Messpunkt mit dem größten Abstand zwischen den Vorhersageintervallen auswählen. Ein eigener SDK-Aufruf erweitert die Suche bei einheitlichem Zielvorzeichen um Wurzeln und Quadrate additiver Modelle. Die reguläre Suche prüft Funktionen von zwei disjunkten Variablenblöcken. Jedes Ergebnis bietet mit `relativeErrorSelection()` eine weitere Entscheidung anhand innerer und äußerer Validierungsdaten. Die optionale Vorwärtssuche liefert jede validierbare Stufe vom Mittelwert bis zum Termbudget. Frühere Modelle lassen sich auf unabhängigen Zielmessreihen prüfen. Das SDK kann bis zu vier parallele Termmengen sowie eine Exponentialfunktion, einen Logarithmus oder einen Kehrwert um schrittweise angepasste Summen zulassen. Eine weitere SDK-Option erzeugt Wachstums- und Frequenzhypothesen und gibt den geschätzten Parameter samt gemessenem Eingabebereich zurück. Für exakt abgetastete ganzzahlige Folgen verbindet der SDK-Aufruf `discoverSequenceSpectrum` die vorhandene Rekurrenzsuche mit der unabhängig geprüften Faktorisierung des charakteristischen Polynoms.
- **Befund.** Im früheren Versuch zu Koeffizientenbeziehungen blieben 57 von 111 Transform-Aufgaben numerisch gelöst. Die Zahl algebraisch bestätigter regulärer Formeln steigt von 18 auf 39, darunter 15 Identitäten einschließlich des Faktors. Auf Synth bestehen unverändert 71 von 129 beide Bereiche, mit drei Gewinnen und drei Verlusten. Bei neun unabhängigen positiven Kontrollfunktionen enthält die Kandidatenliste jeweils eine beidseitig kompatible Formel mit den gewünschten Beziehungen. Die Standardauswahl wählt drei davon. In 48 simulierten Kalibrierungen unterscheidet eine gezielte Zusatzmessung jeweils die zutreffende der beiden Formeln, eine gleichverteilte Einzelmessung in rund 57 % der Fälle. Beim Oszillator `po3` reicht selbst die engste vorab festgelegte Fehlerschranke auf keinem der 1.000 angebotenen Punkte zur Trennung aus. [Messplanung und Kontrollversuch](coefficient-measurements.md) · Die zuschaltbare Wurzelsuche löst die Materialaufgabe `matsci11` in zwei von vier Trainingsziehungen, die Standardauswahl in keiner. Über alle vier Ziehungen gewinnt und verliert die zusätzliche Suche jeweils drei Aufgaben-Ziehungs-Paare. [Gewinne, Verluste und Reproduktion](output-powers.md) [Koeffizientenvergleiche und Einzelwerte](coefficient-relations.md) · [Erweiterung auf dynamische Systeme](sparse-equation-discovery.md) · [Erster Versuch und Gegenmessung](scientific-equation-discovery.md) Der [Vergleich der zerlegbaren Formeln und der relativen Auswahl](separable-equation-discovery.md) ergibt im Hauptlauf 132 von 240 für die neue Standardauswahl und 135 für die relative Auswahl auf demselben Bestand. Die Standardauswahl bewahrt alle 15 algebraischen Identitäten des vorherigen Hauptlaufs. Die relative Auswahl findet fünf. Auf acht zusätzlichen Kontrollgesetzen steigt der reguläre Trefferstand von drei auf vier. Die [Vorwärts- und Transferversuche](forward-equation-discovery.md) dokumentieren die Stufen einer aus 48 Beobachtungen rekonstruierten Gleichung und die Ergebnisse auf LLM-SRBench. Bei drei parallelen Termmengen steigt im Hauptlauf die relative Auswahl von 136 auf 141 und mit äußeren Funktionen auf 142. Für 150 der 240 Aufgaben findet sich dann ein Treffer irgendwo im Ergebnis. [Paarvergleiche und offene Aufgaben](scientific-equation-coverage.md) Aus zwölf ganzzahligen Folgengliedern unterscheidet die neue Rekurrenzdiagnose einen quadratischen, einen geometrischen und einen periodischen Anteil und sagt die nächsten 18 Werte exakt voraus. Bei acht neuen Ziehungen zweier überlagerter Töne steigt die Zahl der auf beiden externen Bereichen erfolgreichen Standardmodelle von null auf acht. Auf allen vier LLM-SRBench-Trainingsziehungen bleibt die Menge der numerisch gelösten Aufgaben bei regulärer und relativer Auswahl sowie im Kandidatenbestand gleich. [Signalanalyse und Gegenproben](scientific-signal-diagnostics.md)
- **Folgerung.** Die Wahl zwischen bereits erzeugten, ähnlich gut vorhersagenden Erklärungen ist bei geteilten Parametern entscheidend. Für die Nachprüfung sind unabhängig veränderbare Eingangsgrößen und eine begründete absolute Fehlerschranke entscheidend. Für relative Vorhersagegenauigkeit und algebraische Rekonstruktion ergeben sich unterschiedliche Entscheidungen. Die reguläre und die relative Auswahl stehen deshalb getrennt zur Verfügung. Ein Genauigkeitsziel lässt sich anhand des ersten ausreichenden Schritts auf zwei internen Validierungsmengen prüfen. Im damaligen Hauptlauf fehlten bei 90 Aufgaben geeignete Formeln. Das [breite Profil vom 6. Dezember](joint-wave-response.md) schließt die Lücke bis auf 42 Aufgaben. Die neuere [zuschaltbare Koordinatensuche](composed-coordinate-laws.md) berichtet ihre Abdeckung separat. Rekursive Zerlegungen sind der nächste Suchversuch. Die äußeren Funktionen bleiben nach gemischten Auswahlgewinnen zuschaltbar. Unterschiedliche Modelle können dieselben endlichen Daten fast gleich gut erklären. Unabhängige Bereiche und die Prüfung von Residuen unterscheiden diese Fälle besser als ein einzelner Frequenzpeak.

- [`ScientificEquationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEquationSearch.java | public final class ScientificEquationSearch { -->
- [`ModelValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java | final class ModelValidation { -->
- [`ScientificEquationDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationDiscoveryTest.java#L9) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationDiscoveryTest.java | class ScientificEquationDiscoveryTest { -->
- [`SparseAdditiveSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseAdditiveSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseAdditiveSearch.java | final class SparseAdditiveSearch { -->
- [`SparseRationalSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseRationalSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SparseRationalSearch.java | final class SparseRationalSearch { -->
- [`ScientificEquationTransferTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationTransferTest.java#L12) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificEquationTransferTest.java | class ScientificEquationTransferTest { -->
- [`LinkedAdditiveSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedAdditiveSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedAdditiveSearch.java | final class LinkedAdditiveSearch { -->
- [`LinkedRationalSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedRationalSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedRationalSearch.java | final class LinkedRationalSearch { -->
- [`CoefficientMeasurement.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoefficientMeasurement.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoefficientMeasurement.java | public record CoefficientMeasurement(CoefficientComparison comparison, int candidateIndex, List<Double> inputs, -->
- [`ScientificMeasurementDesignTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificMeasurementDesignTest.java#L24) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificMeasurementDesignTest.java | class ScientificMeasurementDesignTest { -->
- [`OutputPowerSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OutputPowerSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OutputPowerSearch.java | final class OutputPowerSearch { -->
- [`ScientificOutputPowerBenchmarkTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificOutputPowerBenchmarkTest.java#L24) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificOutputPowerBenchmarkTest.java | class ScientificOutputPowerBenchmarkTest { -->
- [`SeparableEquationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SeparableEquationSearch.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SeparableEquationSearch.java | final class SeparableEquationSearch { -->
- [`ScientificCompositionBenchmarkTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificCompositionBenchmarkTest.java#L28) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificCompositionBenchmarkTest.java | class ScientificCompositionBenchmarkTest { -->
- [`ScientificCompositionTransferTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificCompositionTransferTest.java#L17) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificCompositionTransferTest.java | class ScientificCompositionTransferTest { -->
- [`ForwardEquationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ForwardEquationSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ForwardEquationSearch.java | final class ForwardEquationSearch { -->
- [`ScientificForwardTransferTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificForwardTransferTest.java#L18) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificForwardTransferTest.java | class ScientificForwardTransferTest { -->
- [`OuterFunctionSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OuterFunctionSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OuterFunctionSearch.java | final class OuterFunctionSearch { -->
- [`ScientificBeamBenchmarkTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificBeamBenchmarkTest.java#L30) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificBeamBenchmarkTest.java | class ScientificBeamBenchmarkTest { -->
- [`GrowthProfileSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GrowthProfileSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GrowthProfileSearch.java | final class GrowthProfileSearch { -->
- [`ResidualSpectrumSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualSpectrumSearch.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualSpectrumSearch.java | final class ResidualSpectrumSearch { -->
- [`ExactSequenceSpectrum.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ExactSequenceSpectrum.java#L24) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ExactSequenceSpectrum.java | public final class ExactSequenceSpectrum { -->

### Mehrere Frequenzen und unterscheidende Messungen

- **Hypothese.** Unter einer einzelnen breiten Spektralspitze können zwei unabhängige Frequenzen liegen. Ein gemeinsamer Vorschlag kann die schwächere Schwingung für die Suche erschließen. Eine neue Messung unter einer gezielt gewählten Bedingung kann zuvor gleich gut passende Formeln trennen.
- **Umsetzungsstand.** Die mathematische Bibliothek schätzt Gruppen von Frequenzen und ihre Quadraturen. Über das Discovery-SDK sind Amplitude, Phase und Bezugszeit einzeln verfügbar. Derselbe SDK-Einstieg liefert Messvorschläge aus zulässigen Einstellungen und wertet eingefrorene Formeln auf neuen Zeit- oder Bedingungsblöcken aus.
- **Befund.** In den acht bestehenden verrauschten Schwebungsversuchen sagt die reguläre Wahl erstmals bei allen acht die zurückgehaltenen Punkte innerhalb und außerhalb des Trainingsbereichs innerhalb der Schwelle voraus. Neue Zeitblöcke verbessern bei bereits angepassten Chemiemodellen die Auswahl, wenn die bisherige Validierung weiterhin berücksichtigt wird. Der Versuch mit nur einer zusätzlichen Messung zeigt im Mittel über die geprüften Chemieaufgaben keinen Vorteil gegenüber einer zufällig angebotenen Messstelle. [Mehrfrequenzsuche und Benchmark](joint-spectral-discovery.md) · [Messplanung und Blockvalidierung](scientific-model-discrimination.md)
- **Anschluss an native Prädiktoren.** Die bestehende Messplanung gruppiert nun nach kanonischen nativen Bäumen einschließlich Reihenfolge, Guards und Literalbits; opake Auswerter teilen nur bei gleicher Objektidentität eine Gruppe. Gleiche Anzeigetexte dürfen unterschiedliche Vorhersagen nicht entfernen, andere Namen dürfen identische native Programme nicht mehrfach gegen das Kandidatenlimit zählen. Sechs neue Regressionen scheitern am vorherigen Produktstand; nach der Korrektur bestehen 28 gezielte Maven-Tests einschließlich der vorhandenen nativen und experimentellen Nachbarprüfungen. Der separate Offline-Einrichtungsfehler bleibt erhalten. [Quellenbindung, rote/grüne Läufe und Vertragsgrenzen](scientific-model-discrimination.md#prädiktoridentität-am-13-dezember-2026). Die historischen Chemie- und DiscoverPhysics-Auswertungen wurden nicht neu gewertet; ein zusätzlicher empirischer Auswahlgewinn ist nicht belegt.
- **Folgerung.** Das Modellwahlverfahren richtet sich nach dem vorgesehenen Einsatz und den tatsächlich verfügbaren unabhängigen Beobachtungen. Für die Wiederentdeckung der Referenzform ist eine zusätzliche symbolische Prüfung erforderlich.

Code und Tests

- [`JointFrequencySearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointFrequencySearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/JointFrequencySearch.java | final class JointFrequencySearch { -->
- [`DiscriminatingMeasurement.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DiscriminatingMeasurement.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DiscriminatingMeasurement.java | public final class DiscriminatingMeasurement { -->
- [`DiscriminatingMeasurementTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DiscriminatingMeasurementTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DiscriminatingMeasurementTest.java | class DiscriminatingMeasurementTest { -->
- [`ScientificJointSpectrumTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificJointSpectrumTest.java#L11) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificJointSpectrumTest.java | class ScientificJointSpectrumTest { -->
- [`ScientificPairedComparisonTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificPairedComparisonTest.java#L22) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificPairedComparisonTest.java | class ScientificPairedComparisonTest { -->

<a id="l16-residualkalibrierung"></a>

### Empirischer Modellfehler bei aktiver Messplanung

- **Hypothese.** Der größte Fehler eines eingefrorenen Prädiktors auf zusätzlichen zurückgehaltenen Messungen kann dessen Modellabweichung sichtbar machen. Ein kandidatenspezifischer Zusatz zur zukünftigen Messunsicherheit kann dadurch vorschnelle Ausschlüsse verhindern. Eine Abdeckungsgarantie an ungesehenen Punkten folgt aus dieser Kalibrierung nicht.
- **Umsetzungsstand.** `ResidualCalibration` kopiert und prüft die vom Aufrufer getrennt gehaltenen Beobachtungen. `CalibratedMeasurementDesign` berechnet die maximalen Residuen einmal pro Fit nach denselben ausführbaren Identitäten, Validierungsfiltern, Rang- und Kandidatengrenzen wie die vorhandene Planung. Unterschiedlich breite geschlossene Intervalle werden anhand exakter Binary64-Endpunkte verglichen; überlaufende oder undefinierte Rivalen verhindern einen trennenden Vorschlag. Das SDK reicht die Option durch den bestehenden aktiven Dienst. Jede Runde speichert individuelle Vorhersageradien; Kosten, Explorationskauf und Bestätigungstoleranz behalten ihren bisherigen Vertrag. Ohne Kalibrierung bleibt die Auswahlrechnung erhalten.
- **Befund.** 35 fokussierte Kernprüfungen und acht SDK-Prüfungen bestehen. Sie enthalten 80 unabhängige exhaustive Intervallvergleiche und Kontrollen zu Eingabekopien, einmaliger Residualvorbereitung, eingefrorenen Prognosen sowie der Trennung von Kalibrierung, Fits und Käufen. Der [vorab festgelegte kleine Vergleich](measurement-residual-calibration-20261214/protocol.md) führt alle sieben Fälle in beiden Armen mit insgesamt 28 Käufen aus. Bei repräsentativ kalibrierter Modellabweichung sinkt die Zahl unvereinbarer Beobachtungen von drei unter drei vorhandenen Forecasts auf null unter zwei; eine zusätzliche Enthaltung bleibt sichtbar. Die externen Fehler bleiben in sechs Paaren gleich und verschlechtern sich in einem von 0,327802 auf 0,432906 MAE. Unzureichende Kalibrierung bleibt bei drei unvereinbaren Beobachtungen unter drei Forecasts; beim bekannten Pendelbestand entstehen in beiden Armen keine trennenden Pläne. [Ergebnis, vollständige Einzelzeilen und Reproduktion](measurement-residual-calibration-20261214/README.md).
- **Folgerung.** Die Erweiterung liefert empirische, pro Prädiktor prüfbare Fehlerradien. Wiederholte adaptive Nutzung ist keine konforme Überdeckung; unrepräsentative Kalibrierung kann den zukünftigen Fehler verfehlen. Die historischen 70 unvereinbaren Beobachtungen bei 77 Chemieempfehlungen und alle 144 damaligen Chemiefälle bleiben unverändert dokumentiert. Ein allgemeiner Auswahlgewinn oder eine neue externe Messkampagne wird daraus nicht abgeleitet.

- [`ResidualCalibration.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualCalibration.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualCalibration.java | public record ResidualCalibration(double[][] inputs, double[] targets) { -->
- [`CalibratedMeasurementDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CalibratedMeasurementDesign.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CalibratedMeasurementDesign.java | public final class CalibratedMeasurementDesign { -->
- [`CalibratedMeasurementDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CalibratedMeasurementDesignTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CalibratedMeasurementDesignTest.java | class CalibratedMeasurementDesignTest { -->
- [`ResidualCalibrationExperimentTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResidualCalibrationExperimentTest.java#L12) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResidualCalibrationExperimentTest.java | class ResidualCalibrationExperimentTest { -->
- [`ResidualCalibrationStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResidualCalibrationStudyTest.java#L20) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ResidualCalibrationStudyTest.java | class ResidualCalibrationStudyTest { -->

### Frequenzen über Versuchsbedingungen und direkte Formelauswertung

- **Hypothese.** Eine Reihe unterschiedlicher Versuchseinstellungen kann die Abhängigkeit der Kreisfrequenz von den Stellgrößen sichtbar machen. Bei einem strukturiert gespeicherten Modell kann dieselbe entdeckte Formel unmittelbar an die Plansuche übergeben und anschließend bei jeder neuen Beobachtung ausgewertet werden.
- **Umsetzungsstand.** Der Kern schätzt den dominanten stationären Ton je Versuch. Über Wiederholungen derselben Einstellung bildet er den Median. Getrennte Einstellungen prüfen eine Frequenzfunktion und unabhängig davon die Vorhersage des vollständigen Signals. Ein binäres Gleitkommamodell der gemeinsamen Plansuche teilt wiederholte Teilausdrücke und prüft Umformungen unter Java-`double`-Semantik. Der Messdatenmonitor verwendet den ausgewählten Prädiktor auf eintreffenden Daten.
- **Befund.** Bei vier generierten Gesetzen und drei Trainingsziehungen wird die Wellenform auf ausgelassenen Einstellungen genauer. Bei den 45 Laboraufnahmen sinkt der Frequenzfehler gegenüber dem Mittelwert der anderen Pendellängen. Die Auswahl für den vollständigen Winkelverlauf liefert bei jeder ausgelassenen Länge den Mittelwert. [Versuch, stärkere Vergleichsrechnung und Grenzen](condition-frequency-runtime.md)
- **Folgerung.** Für einen absoluten Verlauf unter neuen Startbedingungen müssen Phase und Amplitude bekannt sein oder am neuen Versuch kalibriert werden. Mit 1,5 Sekunden Kalibrierung erreicht die übernommene Frequenz 0,4720 rad Winkelfehler, die auf derselben einzelnen Aufnahme angepasste Frequenz 0,1304 rad. Bei 0,75 Sekunden liegt das aus anderen Längen kalibrierte klassische Pendelgesetz vorn. [Präfixkalibrierung auf 45 Aufnahmen](pendulum-prefix/README.md) Die Operationszahl eines Plans und seine Wandzeit haben unterschiedliche Einheiten.

- **Hypothese zur Präfixkalibrierung.** Ein Frequenzprior aus anderen Aufnahmen kann große Prognosefehler instabiler Einzelfits auf kurzen Anfangsstücken verringern.
- **Umsetzungsstand.** Das SDK delegiert die Schätzung von Frequenz, Phase, Amplitude und Nullpunkt mit einer Frequenzstrafe an `ConditionedWaveform` im Mathematikmodul. Die Stärke ergibt sich aus der vom Aufrufer angegebenen Frequenzunsicherheit, der Winkelauflösung und dem Fehler des freien Präfixfits.
- **Befund.** Bei Xu ist mit fünf sichtbaren Winkeln die feste Frequenz am genauesten, ab zehn Punkten liegen freier und kombinierter Fit nahezu gleichauf. Auf 23 Encoderfenstern sinkt bei 20 sichtbaren und 20 vorhergesagten Punkten der gepoolte Fehler von 0,12529 auf 0,03148 rad. Eine der vier auswertbaren Aufnahmen erklärt den Vorteil.
- **Folgerung.** Den Zusatznutzen gegen feste und freie Frequenz auf ganzen ausgelassenen Aufnahmen prüfen. [Zwei reale Quellen, Störkontrolle und alle Fensterfehler](pendulum-frequency-prior/README.md)

- [`ScientificFrequencyPriorStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificFrequencyPriorStudyTest.java#L25) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificFrequencyPriorStudyTest.java | class ScientificFrequencyPriorStudyTest { -->
- [`ScientificPendulumPrefixTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificPendulumPrefixTest.java#L22) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificPendulumPrefixTest.java | class ScientificPendulumPrefixTest { -->
- [`ConditionedWaveform.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionedWaveform.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionedWaveform.java | public record ConditionedWaveform(double offset, SignalComponent.Tone tone) { -->
- [`ConditionFrequencySearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionFrequencySearch.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ConditionFrequencySearch.java | final class ConditionFrequencySearch { -->
- [`ScientificEvaluationPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEvaluationPlan.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificEvaluationPlan.java | public final class ScientificEvaluationPlan implements ToDoubleFunction<double[]> { -->
- [`ScientificConditionTransferStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificConditionTransferStudyTest.java#L24) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificConditionTransferStudyTest.java | class ScientificConditionTransferStudyTest { -->

### Gekoppelte Terme und gemeinsame Faktoren

- **Hypothese.** Für Wechselwirkungen können wenige Produkte einer Eingangsgröße mit einer Funktion einer anderen Größe genügen. Bei einer gemeinsamen Amplitude kann die Division durch eine Messgröße eine unbekannte Frequenz sichtbar machen. Potenzbeziehungen können nach dem Quadrieren der Zielgröße einfacher werden.
- **Umsetzungsstand.** Die gekoppelten und impliziten Terme, gemeinsamen Faktoren und einfachen rationalen Exponenten erzeugen zuschaltbare Kandidaten im gemeinsamen mathematischen Kern. Das SDK bewertet sie in der ursprünglichen Zieleinheit auf den beiden bestehenden Validierungsmengen.
- **Befund.** Im Hauptlauf steigt die relative Auswahl von 142 auf 187 von 240 Aufgaben, der Kandidatenbestand von 150 auf 194. Die reguläre Auswahl löst 44 von 44 Oszillatoraufgaben. Bei 48 generierten Kontrollfällen steigen beide Selektoren von 12 auf 28. [Gepaarte Ergebnisse auf LLM-SRBench und unabhängige Kontrollgesetze](coupled-equation-discovery.md).
- **Folgerung.** Für den praktischen Einsatz zählen die automatisch gewählten Modelle und ihr Fehler im vorgesehenen Messbereich. Die Treffer irgendwo in der Kandidatenliste messen zusätzlich, wie viele geeignete Formeln der Suchraum enthält.

- [`CoupledTermSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledTermSearch.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledTermSearch.java | final class CoupledTermSearch { -->
- [`ImplicitPowerSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ImplicitPowerSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ImplicitPowerSearch.java | final class ImplicitPowerSearch { -->
- [`FactoredResponseSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FactoredResponseSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FactoredResponseSearch.java | final class FactoredResponseSearch { -->
- [`TermExchangeSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TermExchangeSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TermExchangeSearch.java | final class TermExchangeSearch { -->
- [`TwoPowerProductSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TwoPowerProductSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TwoPowerProductSearch.java | final class TwoPowerProductSearch { -->

## Externe Abnahme an Kameraaufnahme und rationalem SOS-Beleg

- **Hypothese.** Derselbe öffentlich aufrufbare Kern kann an einer fremden Kameraaufnahme eine Dämpfung entdecken und ein extern erzeugtes rationales Zertifikat prüfen.
- **Umsetzungsstand.** Die beiden Maven-Tests lesen fixierte Messwerte und exakte Matrixdaten. Der SOS-Prüfer erhält das unabhängig aus dem Manuskript definierte Polynom.
- **Befund.** Die Dämpfungsrate liegt in der publizierten Unsicherheit. Beim Zeitblock war der einfache Referenzfit genauer. Der Prüfer erkennt sowohl die gültige Identität als auch die manipulierte, weiterhin positiv semidefinite Matrix. [Messwerte und Reproduktion](external-source-validation/README.md).
- **Folgerung.** Für die Oszillatorprognose bleibt der einfache Referenzfit ein geeigneter Vergleich. Die eigenständige SOS-Synthese erreichte das vorab festgelegte Arbeitslimit.

## Gedämpfte und frequenzveränderliche Schwingungen in Messreihen

- **Hypothese.** Wenn eine Schwingung im Zeitverlauf leiser oder schneller wird, lässt sich das nächste Formelglied aus den Residuen ableiten. Ein begrenztes gemeinsames Modell kann beide Effekte unterscheiden.
- **Umsetzungsstand.** Das Discovery-SDK delegiert an die Spektralsuche im mathematischen Kern. Es prüft eine Exponentialhülle und eine quadratische Phase zunächst einzeln. Bei ausreichend kleinerem Fehler werden beide gemeinsam angepasst und mit der besten einfacheren Erklärung verglichen.
- **Befund.** Bei je acht neu gezogenen gedämpften oder linear frequenzveränderlichen Kontrollgesetzen steigen die erfolgreichen Vorhersagen je Klasse von null auf acht. Bei allen 45 unabhängigen Pendelaufnahmen sinkt der RMSE der regulären Prognose, im Median von 0,15761 auf 0,03566 rad. Auf allen vier LLM-SRBench-Ziehungen bleibt jede numerische Trefferentscheidung gleich. [Kontrolldaten, Laboraufnahmen und LLM-SRBench](scientific-dynamic-harmonics.md)
- **Folgerung.** Eine vorgeschlagene Modellfamilie lässt sich an einem ganzen späteren Zeitfenster prüfen. Schwebungen enger Frequenzen und stärker gekrümmte Frequenzverläufe liefern Gegenproben.

- [`DynamicHarmonicSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicHarmonicSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DynamicHarmonicSearch.java | final class DynamicHarmonicSearch { -->
- [`ChirpFrequencySeeds.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ChirpFrequencySeeds.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ChirpFrequencySeeds.java | final class ChirpFrequencySeeds { -->
- [`HighFrequencySearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/HighFrequencySearch.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/HighFrequencySearch.java | final class HighFrequencySearch { -->

## Private Arbeitspuffer über aufeinanderfolgende Aufrufe wiederverwenden

- **Hypothese.** Ein einmal angelegter, ausschließlich lokal verliehener Puffer kann wiederholte Blattallokationen ersetzen, wenn jede möglicherweise gelesene Zelle vor dem Lesen überschrieben wird oder über alle Aufrufe unverändert null bleibt.
- **Umsetzungsstand.** `ScratchReuse` sucht die nötigen Nullsetzungen aus begrenzten Folgen sicherer Schreibzugriffe und konservativer Lesemengen. Der unabhängige Prüfer spielt den vorgeschlagenen Resetplan gegen sämtliche entliehenen Operationen nach. Das SDK delegiert an denselben Kern. Nichtüberlappende Lebensdauern, fehlende Referenzbeobachtung und Quellaktualität bleiben explizite Pflichten des Java-Consumers. [Vertrag und Gegenproben](scratch-reuse.md).
- **Befund.** Alle 4.096 sechsstelligen Zugriffsspuren auf zwei Zellen werden unter jeder der vier Resetmengen mit unabhängiger wiederholter Ausführung verglichen. Weitere Kontrollen prüfen verschiedene Entleiher, permanente Nullzellen, eine vor dem Lesen fehlende Initialisierung, ungültige Pläne, Arbeits-/Speichergrenzen und Abbruch. Die HQC-förmige 16-Zellen-Initialisierung benötigt im Modell keine Nullsetzung.
- **Folgerung.** Speicherinitialisierung lässt sich unabhängig von Algorithmusnamen nachprüfen. Ein Java-Adapter muss zusätzlich jede tatsächliche Referenzverwendung und den privaten synchronen Aufrufgraphen belegen. Vermiedene Arrays oder Modellarbeit sind keine Laufzeitmessung; eine Beschleunigung verlangt Messungen des vollständigen Consumers.

- [`ScratchReuse.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/ScratchReuse.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/ScratchReuse.java | public final class ScratchReuse { -->
- [`ScratchReuseTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/ScratchReuseTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/ScratchReuseTest.java | class ScratchReuseTest { -->

## Private Akkumulatorarrays durch geordnete skalare Reduktion ersetzen

- **Hypothese.** Eine Blockschleife mit lokalen Akkumulatoren kann ein temporäres Array beseitigen, wenn die Reihenfolge sämtlicher Updates je Ausgabezelle erhalten bleibt und Eingaben während des Aufrufs stabil sowie Ausgaben exklusiv sind.
- **Umsetzungsstand.** `OrderedScalarReduction` beschreibt Skalarbreite, Blockbreite, Schleifenachsen und Speicherform. Der unabhängige Prüfer verlangt exakt die erlaubte Umordnung und sämtliche Caller-Guards; das SDK reicht Budget und Abbruch weiter. Der Beleg bleibt bedingt und beweist keine Java-Ownership. [Vertrag und Gegenproben](ordered-scalar-reduction.md)
- **Befund.** Beide Ausführungsordnungen werden über 784 kleine Formen mit leeren Achsen, bis zu acht Zellen je Block und nichtkommutativen überlaufenden Updates verglichen. Mutierte Breite, Speicherform, Achsen und fehlende Guards werden abgewiesen. Aktuelle MLKEM-/MLDSA-Koeffizientenarrays sind veränderlich und ihre Getter teilweise virtuell; ein Längen-/Aliastest allein berechtigt nicht zur Anwendung. Eine Laufzeit- oder Allokationsmessung dieser Kandidaten liegt nicht vor.
- **Folgerung.** Initialisierungswiederverwendung und Eliminierung unabhängiger Akkumulatorzellen benötigen unterschiedliche Beweise. Ein allgemeiner Mathematikschalter darf den zusätzlichen Vertrag über stabile Eingaben und exklusive Ausgabe nicht implizieren.

- [`OrderedScalarReduction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/OrderedScalarReduction.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/OrderedScalarReduction.java | public final class OrderedScalarReduction { -->
- [`OrderedScalarReductionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/OrderedScalarReductionTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/OrderedScalarReductionTest.java | class OrderedScalarReductionTest { -->
- [`OrderedScalarReductionSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/OrderedScalarReductionSdk.java#L7) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/OrderedScalarReductionSdk.java | public final class OrderedScalarReductionSdk { -->

## Fensterketten für öffentliche feste Exponenten

- **Hypothese.** Weniger allgemeine Feldmultiplikationen können die Allokation im vollständigen Wurzelaufruf senken.
- **Umsetzungsstand.** Das Mathematikmodul sucht eine begrenzte Additionskette und prüft sie mit einem unabhängigen Exponentenprüfer. Das Optimization-SDK delegiert an diese gemeinsame Implementierung. Derselbe verifizierte Compiler und Ausführer wird im vollständigen PowerTrial-Verbraucher und im expliziten modularen Aufruf `evaluateWithFixedPowers` verwendet. Der modulare Aufrufer kann außerdem eine zuvor erfolgreich berechnete Inverse wiederverwenden. Ein Profil bindet die gemessene Fensterbreite an Backend, Exponenten und beteiligten Ausführungscode. [Zuständigkeiten und Grenzen](../shared-mathematical-capabilities.md)
- **Befund.** Auf drei unabhängigen Stapeln mit je 64 öffentlichen Feldelementen spart Breite fünf gegenüber Bouncy Castle 1.85.2 zwischen 26,58 und 26,61 % Allokation je vollständiger Wurzel. Alle Rückgaben, einschließlich der Wurzelauswahl, stimmen überein. [Rohdaten, Einrichtungskosten und Reproduktion](../../research/benchmarks/bilinear-integer-selection/consumer/public-power/README.md)
- **Folgerung.** Für die untersuchte Java-25-Ausführung reichen bereits zwei Wurzeln, um die beim Profil-Laden allokierten Bytes einzusparen. Die Schulung selbst erfordert 868–942 Wurzelaufrufe zur Amortisation nach Bytes.

### Allgemeines Kostenportfolio für feste Potenzen

- **Hypothese.** Eine explizite Gewichtung von Multiplikationen, Quadrierungen, Schritten und lebenden Wertzellen kann für unterschiedliche Backends einen geeigneten Plan aus einem begrenzten Portfolio auswählen.
- **Umsetzungsstand.** `searchBest` vergleicht den binären Referenzplan und Fensterbreiten bis sechs innerhalb eines gemeinsamen Arbeits-, Zustands- und Zeitbudgets. Jeder Kandidat durchläuft den unabhängigen Exponentenprüfer. Der dünne SDK-Einstieg übernimmt denselben Vertrag. [Kostenmodell und API](fixed-power-portfolio.md)
- **Befund.** Ausführbare Kontrollen vergleichen Restklassen modulo 35 einschließlich Nicht-Einheiten, nichtkommutative Matrixmultiplikation und String-Konkatenation mit unabhängigen Referenzen. Operations- und Zellzahlen stimmen mit dem separaten Compiler überein. Das Modell kann je nach Gewichten den Fensterplan oder die binäre Referenz bevorzugen; ein Gleichstand behält die Referenz. Budgetabbrüche liefern ausschließlich zuvor vollständig geprüfte Kandidaten.
- **Folgerung.** Die wiederverwendbare Auswahl benötigt ein nachgewiesenes Monoid und geeignete Backendgewichte. Ein niedrigerer Modellwert ist keine Laufzeitmessung. Die historischen Bouncy-Castle-Werte oben bleiben an den dort geprüften Quellstand gebunden.

Der [gewöhnliche Computation-Einstieg](computation-fixed-powers.md) gewinnt diese
Ketten jetzt aus vorhandenen reinen modularen Multiplikationsausdrücken. Der
unabhängige Normalformprüfer bleibt die Aufnahmeprüfung. Kontrollen über den
regulären Einstieg prüfen mehrere Ausgaben, Nicht-Einheiten modulo 35, 0/1,
veränderte Ziele und Belege, Originalbeibehaltung, Budget und Abbruch. Größere
opake `BigInteger.modPow` werden daraus nicht automatisch expandiert; für sie
ist keine Laufzeitverbesserung belegt.

- [`FixedPowerComputationTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/FixedPowerComputationTest.java#L14) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/FixedPowerComputationTest.java | class FixedPowerComputationTest { -->

- [`FixedPowerPortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/FixedPowerPortfolio.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/FixedPowerPortfolio.java | final class FixedPowerPortfolio { -->
- [`FixedPowerPortfolioTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/power/FixedPowerPortfolioTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/power/FixedPowerPortfolioTest.java | class FixedPowerPortfolioTest { -->
- [`FixedPowerPortfolioSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/power/FixedPowerPortfolioSdkTest.java#L10) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/power/FixedPowerPortfolioSdkTest.java | class FixedPowerPortfolioSdkTest { -->

- [`FixedPowerOptimizer.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/FixedPowerOptimizer.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/FixedPowerOptimizer.java | public final class FixedPowerOptimizer { -->
- [`CompiledPower.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/CompiledPower.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/CompiledPower.java | public final class CompiledPower { -->
- [`UnitInverseReuseVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/UnitInverseReuseVerifier.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/UnitInverseReuseVerifier.java | public final class UnitInverseReuseVerifier { -->
- [`FixedPowerProfile.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/FixedPowerProfile.java#L15) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/FixedPowerProfile.java | public record FixedPowerProfile(String backendDigest, List<BigInteger> exponents, int width) { -->
- [`WindowedPowerTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/power/WindowedPowerTest.java#L11) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/power/WindowedPowerTest.java | class WindowedPowerTest { -->

### Feste Exponenten bei beobachtbaren Operationen

- **Hypothese.** Sind nur die Exponenten öffentlich und konstant, kann eine Spezialisierung der binären Schleifensteuerung die Bitabfragen entfernen, ohne ein Feldgesetz, reine Methoden oder unveränderliche Operanden vorauszusetzen.
- **Umsetzungsstand.** `OrderedPowerTrace` fasst benachbarte gleiche Bits in feste Schleifen zusammen. Ein unabhängiger Prüfer verbraucht den ursprünglichen ganzzahligen Exponenten und bestätigt jedes Multiply/Square-Ereignis, einschließlich der abschließenden, zahlenmäßig unbenutzten Quadrierung. Das dünne SDK reicht Budget und Abbruch weiter. Der Consumer muss Schleifenquelle, Identitätslesung, Aufrufe, Operanden und ursprünglichen Rückfall gesondert binden.
- **Befund.** Vollständige Spuren für alle Exponenten von 0 bis 4095 stimmen mit der binären Referenz überein. Veränderte Quellen und fehlende, zusätzliche oder vertauschte Iterationen werden verworfen. Tests prüfen exakte Budgetgrenzen, Abbruch, Zustandsgrenzen und die unveränderliche Ausgabe. Dieser Befund ist eine Kontrollflussäquivalenz; er enthält keine Laufzeitmessung.
- **Folgerung.** Für mutable, aliasierende, werfende oder nichtassoziative Wertoperationen kann zuerst die unveränderte Aufruffolge spezialisiert werden. Eine Fensterkette mit weniger Multiplikationen bleibt eine eigene Optimierung und benötigt weiterhin ihren tatsächlichen Algebra- und Effektnachweis.

- [`OrderedPowerTrace.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/OrderedPowerTrace.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/power/OrderedPowerTrace.java | public final class OrderedPowerTrace { -->
- [`OrderedPowerTraceTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/power/OrderedPowerTraceTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/power/OrderedPowerTraceTest.java | class OrderedPowerTraceTest { -->
- [`OrderedPowerSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/OrderedPowerSdk.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/OrderedPowerSdk.java | public final class OrderedPowerSdk { -->

## Gekoppelte Wurzelprogramme mit exakter Beobachtung

- **Hypothese.** Gemeinsame Potenzen und eine endliche Suche über signierte Koordinatenpermutationen können ein ursprüngliches Wurzelprogramm verbessern, wenn Normrelation, Verzweigung und gemeinsame Vorzeichenwahl unabhängig geprüft werden.
- **Umsetzungsstand.** `QuadraticRootSearch` gewinnt Potenzanforderungen aus dem ausführbaren Original, normalisiert neutrale Registerdarstellungen und prüft Alternativen aus `SharedPowerSearch`. Das Portfolio behält vollständig geprüfte Programme für die Kostenbewertung des Consumers; die Einzelauswahl verlangt eine Verbesserung gegenüber dem vollständigen Original. Eine erfolglos abgeschnittene Paarsuche meldet `CANDIDATE_LIMIT`, ein bereits vollständig geprüfter Fund bleibt auch bei kleinem Suchraum verwendbar. `QuadraticRootVerifier` rekonstruiert beide Programme in einer begrenzten Laurent-Normalform über vier Charakterfälle. Exakte Primzahlbelege sind eigene, unabhängig geprüfte Daten; ein Provider und ein begrenzter SDK-JSON-Import nehmen weitere Belege entgegen. Ein ausschließlich nach erfolgreicher Prüfung erzeugter, unveränderlicher Auswertungsplan vermeidet wiederholte Belegprüfung und behält die konkreten Bereichsprüfungen. Die allgemeine Jacobi-Auswertung kombiniert Subtraktion mit Restreduktion ab 32 Bit Operandenabstand und einem positiven nativen Restpfad; beide Operanden müssen vor der Konvertierung höchstens 63 Bit besitzen. Anfangsreduktion und jede Mehrwort- oder native Runde bezahlen ihren begrenzten Etat und prüfen Abbruch. Das SDK delegiert; `EXACT_PAIR` und gemeinsame Negation bleiben verschiedene Verträge.
- **Befund.** Der Vergleich mit dem Original umfasst 2228 gültige nichtreelle Tripel über fünf kleinen Primkörpern und zwölf 381-Bit-Stichproben. Für das geprüfte 381-Bit-Original entsteht auf beiden Zweigen eine Potenzierung ohne Inversion; nur der Ungleichheitszweig benötigt die exakte Jacobi-Normalisierung. Bei Gewichten `(1,1,10)` und 64 Paarvorschlägen enthält das erweiterte Portfolio vier Programme; der vollständige Strukturwert fällt von 1855 auf 1235. Die frisch reproduzierten Such- und Prüfwerte bleiben bei 1003408 beziehungsweise 421108 modellierten Arbeitseinheiten, gegenüber den historischen 504157 beziehungsweise 421099 im Einzelplanverfahren. Die vollständig belastete Jacobi-Auswertung erhöht die vorbereiteten negativen Normfälle für 43, 61 Bit und 381 Bit von 28/87/14093 auf 30/89/14107 Einheiten; Vorbereitung und positiver Normfall bleiben unverändert. Unabhängige Euler- und Faktorisierungsorakel prüfen die allgemeine Auswertung bis 4096 Bit sowie Übergänge, Nicht-Einheiten, Fehlerreihenfolge und Budgetabbruch. Die zusätzlichen Varianten sind bezahlte Suche; Modellwerte und geänderte Belastung sind keine Laufzeit- oder Allokationsmessung. [Vertrag, Primzahlargument und Reproduktion](quadratic-root-programs.md)
- **Folgerung.** Die gekoppelte Ausgabe im mathematischen Kern prüfen und Quellcode-, Identitäts-, Effekt- und Runtime-Bedingungen beim Consumer binden. Weitere große Moduli können über unabhängig geprüfte Eingabebelege bereitgestellt werden; der Import ist kein allgemeiner Primzahlbeweiser. Vorbereitete Auswertung ersetzt keine Aktualitätsprüfung einer Compiler-Quelle. Die begrenzte Programmfamilie und ein verfügbarer Primzahlbeleg sind Voraussetzungen; unbekannte Programme oder unvollständig geprüfte Kandidaten erzeugen keine Freigabe.

- [`QuadraticRootSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootSearch.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootSearch.java | public final class QuadraticRootSearch { -->
- [`QuadraticRootVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootVerifier.java | public final class QuadraticRootVerifier { -->
- [`PrimeEvidenceVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PrimeEvidenceVerifier.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PrimeEvidenceVerifier.java | public final class PrimeEvidenceVerifier { -->
- [`PrimeEvidenceProvider.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PrimeEvidenceProvider.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PrimeEvidenceProvider.java | public interface PrimeEvidenceProvider { -->
- [`QuadraticCharacter.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticCharacter.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticCharacter.java | public final class QuadraticCharacter { -->
- [`QuadraticCharacterTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticCharacterTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticCharacterTest.java | class QuadraticCharacterTest { -->
- [`QuadraticRootWorkModelTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootWorkModelTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootWorkModelTest.java | class QuadraticRootWorkModelTest { -->
- [`QuadraticRootPreparedTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootPreparedTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootPreparedTest.java | class QuadraticRootPreparedTest { -->
- [`PrimeEvidenceJsonTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/power/PrimeEvidenceJsonTest.java#L19) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/power/PrimeEvidenceJsonTest.java | class PrimeEvidenceJsonTest { -->
- [`QuadraticRootTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootTest.java | class QuadraticRootTest { -->
- [`QuadraticRootSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/QuadraticRootSdk.java#L16) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/QuadraticRootSdk.java | public final class QuadraticRootSdk { -->

## Exakte Ausgabe nach gemeinsamer Vorzeichenwahl

- **Hypothese.** Verschiedene Zwischenwurzeln desselben Wurzelprogramms können nach einer quellgebundenen Vorzeichenwahl exakt dieselbe geordnete Ausgabe haben.
- **Umsetzungsstand.** `QuadraticRootNormalization` bindet den Wurzelbeleg an den unabhängig rekonstruierten Normalisierervertrag. Der Prüfer spielt den vollständigen Wurzelbeleg nach und verlangt an den acht Nichtnull-Zellen der Paritätstabelle jeweils einen Bitwechsel unter gemeinsamer Negation. Für das Nullpaar sind beide Ausgänge gleich.
- **Befund.** Direkte Auswertung aller 512 Wähler über allen Paaren modulo 3 und beiden Zielbits bestätigt genau die 32 akzeptierten Tabellen. Bei allen 464 zulässigen nichtreellen Eingabetripeln über 3, 7, 11 und 19 stimmen die normierten Ausgaben der ursprünglichen Zweigformel und des geprüften Kandidaten für beide Koordinatenprioritäten, beide Zielbits und alle Multiplikationsfaktoren überein. [Beweis und Reproduktion](quadratic-root-programs.md#exakte-beobachtung-nach-gemeinsamer-vorzeichenwahl)
- **Folgerung.** Der Consumer kann die gelockerte Suche verwenden, sobald er Zielbit, Normalisierer, Zwischenschritte und Beobachtungen aus tatsächlichem Quellcode belegt. Die endliche Prüfung liefert eine Gleichheitsaussage. Ein Laufzeitvergleich hängt vom jeweiligen erzeugten Programm ab.

Ein opaker Beobachter kann die beiden quellgebundenen Repräsentanten für
dieselbe Eingabe getrennt verarbeiten. Der Guard fordert vollständige
Übereinstimmung und fällt bei Abweichung auf das Original zurück. Alle 464
Tripel bestätigen die Übereinstimmung beim normalisierenden Beobachter und
lösen beim zusätzlich beobachteten Rohwert den Rückfall aus.
[Laufzeitvertrag und Pflichten des Quelladapters](quadratic-root-programs.md#laufzeitprüfung-für-einen-opaken-beobachter)

- [`QuadraticRootObservation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootObservation.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootObservation.java | public final class QuadraticRootObservation { -->
- [`QuadraticRootNormalization.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootNormalization.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/QuadraticRootNormalization.java | public final class QuadraticRootNormalization { -->
- [`QuadraticRootNormalizationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootNormalizationTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/QuadraticRootNormalizationTest.java | class QuadraticRootNormalizationTest { -->

## Gemeinsame Potenzen unter expliziten Ausgabebeobachtungen

- **Hypothese.** Mehrere Potenzen derselben Gruppenbasis können gemeinsame Zwischenergebnisse verwenden, wenn die Quelle exakte Gleichheit oder ausdrücklich Gleichheit nach einer weiteren Potenz verlangt.
- **Umsetzungsstand.** `SharedPowerSearch` vergleicht exakte und beobachtungsreduzierte Exponenten mit denselben begrenzten Wiederverwendungsregeln. `SharedPowerVerifier` rekonstruiert Exponenten und prüft jede Beobachtung unabhängig unter `x^n=1`. Der modulare Adapter prüft diese konkrete Voraussetzung; das SDK delegiert.
- **Befund.** Im [sechsteiligen Strukturvergleich](../../research/benchmarks/shared-power-relations/README.md) sinkt die explizite Modellarbeit des Quadratpaares modulo 1019 von 22 auf 14 und des Kubikpaares modulo 103 von 7 auf 2. Exakte benachbarte Potenzen bleiben bei 19; bei p31 mit günstiger Inversion gewinnt der exakte Vergleich. Sämtliche Such- und Prüfarbeit wird ausgewiesen. Die Tests vergleichen außerdem 864 Feldbasen und prüfen 3528 nichtreelle Fp43-Wurzeln einschließlich beider Normvorzeichen. [Vertrag und zusätzliche Consumer-Pflichten](shared-power-relations.md)
- **Folgerung.** Gemeinsame Potenzen und freigegebene Beobachtungen im Kern wiederverwenden. Die endliche Suche liefert keine globale Minimalität oder gemessene Laufzeitersparnis. Einzelne Quadratbeobachtungen ersetzen keine Korrelation mehrerer Vorzeichen und keine kanonische Normalisierung des vollständigen Consumers.

- [`SharedPowerSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/SharedPowerSearch.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/SharedPowerSearch.java | public final class SharedPowerSearch { -->
- [`SharedPowerVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/SharedPowerVerifier.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/SharedPowerVerifier.java | public final class SharedPowerVerifier { -->
- [`SharedPowerSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/SharedPowerSearchTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/SharedPowerSearchTest.java | class SharedPowerSearchTest { -->
- [`SharedPowerSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/SharedPowerSdk.java#L13) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/power/SharedPowerSdk.java | public final class SharedPowerSdk { -->

## Exakte lokale boolesche Constraints zählen

- **Hypothese.** Die Elimination lokaler Faktoren kann exakte Gesamt- und bedingte Anzahlen mit einer nachrechenbaren Spur liefern, ohne jede globale Belegung einzeln aufzuzählen.
- **Umsetzungsstand.** `FiniteConstraintCounter` summiert Produkte nichtnegativer ganzzahliger Faktoren in einer kostenpflichtig bestimmten Reihenfolge. Der Standard verwendet Min-Degree. Min-Fill und aufsteigende IDs sind feste Kontrollen. Eine aus früheren Läufen trainierte Auswahl berücksichtigt die Struktur des konditionierten Problems. `FiniteConstraintVerifier` konditioniert die Originaltabellen unabhängig, rekonstruiert jeden vollständigen Bucket, prüft alle lokalen Summen und den positiven Zeugen. Das SDK delegiert Quellen, Limits und Abbruchsignal.
- **Befund.** Siebzig zufällig erzeugte kleine Faktorsysteme stimmen mit unabhängiger vollständiger Belegungsaufzählung überein. Die Ausschlüsse `a && b` und `b && c` ergeben 5 Belegungen, unter `b=true` eine und unter `b=false` vier. Auf dem öffentlichen axTLS-Modell erreicht die ursprüngliche Reihenfolge das Tabellenlimit. Beide Graphheuristiken liefern 428.726.493.299.198.656.512 Belegungen. Im getrennten [Projektvergleich](../../research/benchmarks/constraint-planning-transfer/README.md) lösten feste und gelernte Graphplanung zwei der drei Evaluationsfälle. Die feste Planung benötigte insgesamt weniger Arbeit. [Vertrag, ausführbares Beispiel und Grenzen](finite-constraint-counting.md)
- **Folgerung.** Für endliche lokale Faktoren mit bezahlbarer induzierter Breite einsetzen. Arbeits-, Speicher- oder Zeitabbruch bleibt `UNAVAILABLE` ohne Anzahlangabe; daraus folgt keine Nullanzahl oder allgemeine Komplexitätsbehauptung.

- [`FiniteConstraintCounter.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCounter.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCounter.java | public final class FiniteConstraintCounter { -->
- [`FiniteConstraintPlanLearning.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintPlanLearning.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintPlanLearning.java | public final class FiniteConstraintPlanLearning { -->
- [`FiniteConstraintPlanner.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintPlanner.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintPlanner.java | public final class FiniteConstraintPlanner { -->
- [`FiniteConstraintVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintVerifier.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintVerifier.java | public final class FiniteConstraintVerifier { -->
- [`FiniteConstraintCounterTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCounterTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCounterTest.java | class FiniteConstraintCounterTest { -->
- [`FiniteConstraintSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/FiniteConstraintSdk.java#L15) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/FiniteConstraintSdk.java | public final class FiniteConstraintSdk { -->

## Bedingte Anzahlen in geprüfte Rangintervalle übersetzen

- **Hypothese.** Exakte bedingte Anzahlen zerlegen eine endliche gewichtete Quelle in Rangintervalle und ermöglichen daraus eine nachvollziehbare Stichprobenspur.
- **Umsetzungsstand.** `ConditionalCountSampler` nutzt den vorhandenen Zähler und dessen unabhängigen Prüfer für beide Kinder jedes Präfixes. Der eigene Prüfer bindet Quelle, Intervalle, Endgewicht und Rejektionsspur. Gradgraphen und explizit beschränkte Marginaltabellen werden unabhängig in boolesche Faktoren übersetzt.
- **Befund.** Vollständige kleine Rang- und Partitionsorakel, achtzehn erzeugte Faktorsysteme, Graphgrade, Tabellen, Mutationen und Ressourcenstopps bestehen. Die 2×2-Tabelle mit allen Randsummen zwei hat drei zulässige Belegungen. Kodierung, Sampling samt interner Prüfung und separates Dekodieren/Prüfen kosten im Consumer 1.394, 107.141 und 40.001 Arbeitseinheiten. [Vertrag und Reproduktion](constrained-sampling-networks.md)
- **Folgerung.** Der Beleg bestätigt Zulässigkeit und Spur. Das Zielgesetz folgt nur unter fairen unabhängigen Bits und unzensierter vollständiger Ausführung; rangabhängige Ressourcenabbrüche können die erfolgreichen Rückgaben verzerren.

- [`ConditionalCountSampler.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/ConditionalCountSampler.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/ConditionalCountSampler.java | public final class ConditionalCountSampler { -->
- [`ConditionalCountVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/ConditionalCountVerifier.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/ConditionalCountVerifier.java | public final class ConditionalCountVerifier { -->
- [`ConditionalCountSamplerTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sampling/ConditionalCountSamplerTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sampling/ConditionalCountSamplerTest.java | class ConditionalCountSamplerTest { -->
- [`ConstraintAdaptersTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sampling/ConstraintAdaptersTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sampling/ConstraintAdaptersTest.java | class ConstraintAdaptersTest { -->

## Regelwahl in der endlichen Nullverteilung wiederholen

- **Hypothese.** Derselbe vollständige Regelvergleich auf jeder Nullkonfiguration berücksichtigt den Selektionsschritt innerhalb einer deklarierten endlichen Klasse.
- **Umsetzungsstand.** Signierte ganzzahlige boolesche Monomsummen bilden die feste Regelklasse. Ein unabhängiger Prüfer rekonstruiert die vollständige gewichtete Nullverteilung in umgekehrter Reihenfolge. Unvollständige Läufe geben keinen exakten p-Wert aus; gelieferte Stichproben ergeben nur eine empirische Häufigkeit.
- **Befund.** Im Zweiregelvergleich steigt der exakte Tail von 1/4 im festen Einzelregel-Kontrolltest auf 7/16 für das erneut gewählte Maximum. Die Arbeit einschließlich unabhängiger Prüfung beträgt 641 beziehungsweise 969 Einheiten. Ties, gewichtete Quellen, negative Koeffizienten und Quellmutationen sind geprüft. [Vertrag und Reproduktion](constrained-sampling-networks.md)
- **Folgerung.** Korrektheit gilt für die gebundene Klasse und Nullquelle; zusätzliche nicht modellierte Auswahl der Klasse oder zensierte Stichproben bleiben außerhalb.

- [`SelectionAwareNullTest.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/SelectionAwareNullTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/SelectionAwareNullTest.java | public final class SelectionAwareNullTest { -->
- [`SelectionAwareNullVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/SelectionAwareNullVerifier.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sampling/SelectionAwareNullVerifier.java | public final class SelectionAwareNullVerifier { -->
- [`SelectionAwareNullTestTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sampling/SelectionAwareNullTestTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sampling/SelectionAwareNullTestTest.java | class SelectionAwareNullTestTest { -->

## Reguläre Topologien mit exakten Spektralbelegen synthetisieren

- **Hypothese.** Gradbedingungen, erlaubte Kanten, rationale Kosten und eine exakte Spektralrestriktion definieren eine vollständig prüfbare endliche Designklasse.
- **Umsetzungsstand.** Gradgeprüfte Enumeration, exaktes LDL für `Bᵀ(sI−A²)B`, eigener Adjazenz-/Kosten-/Faktorisierungsprüfer und unabhängige vollständige Optimalitätsenumeration. Abbruch bewahrt nur bereits geprüfte Zulässigkeit.
- **Befund.** Ein unabhängiges Teilmengen-/Determinantenorakel bestätigt auf sechs Knoten 70 kubische Graphen, 60 strikte Spektralkandidaten und Kostenminimum −1. Suche samt internen Prüfungen kostet 304.678 Arbeitseinheiten, die separate Optimalitätsprüfung 151.241. Weitere Grade, verbotene Kanten, Randfälle und winziger positiver Spielraum sind geprüft. [Vertrag und Reproduktion](constrained-sampling-networks.md)
- **Folgerung.** Eine endliche Klasse kann vollständig optimiert werden; Größe, Kantenmenge und strikte beziehungsweise inklusive Spektralbedingung bleiben Teil des Vertrags. Kein allgemeiner großer-Netze- oder asymptotischer Anspruch.

- [`RegularGraphSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/networks/RegularGraphSearch.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/networks/RegularGraphSearch.java | public final class RegularGraphSearch { -->
- [`RegularGraphVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/networks/RegularGraphVerifier.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/networks/RegularGraphVerifier.java | public final class RegularGraphVerifier { -->
- [`RegularGraphSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/networks/RegularGraphSearchTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/networks/RegularGraphSearchTest.java | class RegularGraphSearchTest { -->

## Zyklische Energiespiele durch lokale Kreditinvarianten prüfen

- **Hypothese.** Nichtnegative Kredite und eine positionsabhängige Max-Strategie lassen sich durch lokale Kantenungleichungen für beliebig lange Pfade absichern.
- **Umsetzungsstand.** `EnergyGame` hebt Kredite monoton innerhalb einer expliziten Schranke. `EnergyGameVerifier` bindet den ganzen Graphen, verlangt einen abgeschlossenen Bereich und prüft die gewählte Max-Kante sowie sämtliche Min-Kanten. Parallele Kanten behalten ihre Identität.
- **Befund.** Hundert zufällige kleine Spiele stimmen mit unabhängiger vollständiger Enumeration beschränkter Kreditvektoren und Bereiche überein. Das Zweizustandsbeispiel liefert die Kredite `(2,0)` und die Max-Kante mit Gewicht `-2`. Negative Zyklen, alternative Min-Kanten, 180-Bit-Gewichte, Quellwechsel und unvollständige Bereiche sind geprüft. [Induktionsargument, Beispiel und Grenzen](energy-game-certificates.md)
- **Folgerung.** Ein gültiger lokaler Zeuge garantiert nichtnegative Energie unter dem ausgewiesenen Startkredit. Ein erfolgloser beschränkter Suchlauf liefert keine unbeschränkte Verlustbescheinigung; der vollständige Mean-Payoff-Algorithmus wird nicht behauptet.

- [`EnergyGame.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/EnergyGame.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/EnergyGame.java | public final class EnergyGame { -->
- [`EnergyGameVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/EnergyGameVerifier.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/EnergyGameVerifier.java | public final class EnergyGameVerifier { -->
- [`EnergyGameTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/EnergyGameTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/EnergyGameTest.java | class EnergyGameTest { -->
- [`EnergyGameSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/EnergyGameSdk.java#L10) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/EnergyGameSdk.java | public final class EnergyGameSdk { -->

## Rationale SOS-Zeugen und polynomielle Potentiale suchen

- **Hypothese.** Exakte Koeffizientengleichungen und begrenzte rationale Gitter können prüfbare Ungleichungszeugen und Potentiale aus einer vorgegebenen Basis finden.
- **Umsetzungsstand.** `SosSynthesis` löst Gram-Koeffizientengleichungen einschließlich polynomialer Nichtnegativitätsprämissen und signierter Gleichungsmultiplikatoren. `SosVerifier` rekonstruiert die vollständige Identität und prüft alle PSD-Blöcke. `PolynomialPotential` sucht zusätzlich beide Ungleichungen für eine simultane Transition; das SDK delegiert.
- **Befund.** Alle 144 binären quadratischen Fälle stimmen mit dem unabhängigen Determinantenkriterium überein: 72 erhalten einen Zeugen, darunter elf singuläre; 72 bleiben offen. Weitere Prüfungen decken freie Gram-Koordinaten, drei Variablen, nichtlineare Transitionen, unveränderte Rahmenvariablen und verfälschte Quellen ab. Das ausführbare Beispiel findet `V=x²` für `x -> x-1` auf `x>=1`. [Vertrag, Tests und Reproduktion](sos-synthesis.md)
- **Folgerung.** Für kleine explizite Basis- und Gitterräume einsetzen. Ein Suchabbruch widerlegt keine Ungleichung. Eine Terminierungsfolgerung setzt den bestätigten aktiven Bereich und tatsächlichen Übergang voraus.

- [`SosSynthesis.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/SosSynthesis.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/SosSynthesis.java | public final class SosSynthesis { -->
- [`SosVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/SosVerifier.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/SosVerifier.java | public final class SosVerifier { -->
- [`PolynomialPotential.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/PolynomialPotential.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/PolynomialPotential.java | public final class PolynomialPotential { -->
- [`SosSynthesisTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/SosSynthesisTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/SosSynthesisTest.java | class SosSynthesisTest { -->
- [`PolynomialPotentialTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/PolynomialPotentialTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/PolynomialPotentialTest.java | class PolynomialPotentialTest { -->
- [`SosSynthesisSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/positivity/SosSynthesisSdk.java#L11) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/positivity/SosSynthesisSdk.java | public final class SosSynthesisSdk { -->

## Eingefrorene Gleichungssuche im ERBench-Wettbewerbsformat

- **Hypothese.** Die Ausgabe des regulären Java-Solvers lässt sich unverändert als vollständige Antwort auf einen anonymen numerischen Aufgabensatz verwenden.
- **Umsetzungsstand.** Die [Probe auf öffentlichen Daten](erbench/frozen-competition/README.md) verwendet die Ein- und Ausgabepfade des Wettbewerbs und bindet jede Antwort an die numerische Matrix.
- **Befund.** 16 von 16 Antworten wurden erzeugt, zwei Identitäten derselben Familie bestätigt und vier Extrapolationen bestanden. Zwei symbolische Nachprüfungen erreichten das Zeitlimit. Der anschließende offizielle Blindlauf erzielte 433/4.000 Recovery-Treffer und Rang 2/9. Der rohe Pareto-Score erreichte Rang 7/9, die normalisierte Variante Rang 4/9. [Veranstalterwertung und Vergleichswerte](erbench/frozen-competition/README.md)
- **Folgerung.** Die offiziellen Rohfehler zeigen, dass die numerische Extrapolation trotz vergleichsweise hoher Wiedererkennung eine Schwäche bleibt.

## Gemeinsame bilineare Programme finden, begrenzen und wiederverwenden

- **Hypothese.** Ein gemeinsames rationales Tensorprogramm kann mehrere Ausgaben mit weniger variablen Multiplikationen berechnen, wenn die Suche geeignete Linearformen aus den Koeffizienten ableitet oder auf einer früheren Aufgabe gefundene Produkte mit neuen Ausgabegewichten wiederverwenden kann.
- **Umsetzungsstand.** `BilinearProgramSearch` enumeriert Produktmengen und löst die Ausgabegewichte gemeinsam durch exakte Elimination. `BilinearProgramVerifier` prüft Katalogzugehörigkeit und jeden Tensorkoeffizienten. Ohne vorgegebenen Katalog generiert der Kern Linearformen aus den Eingabekoeffizienten. Nichtverschwindende Minoren liefern quellengebundene Untergrenzen. Über das SDK lassen sich eine Suche, ein gemeinsamer Nachweis der Grenzen und die Wiederverwendung trainierter Produkte ausführen.
- **Befund.** Zweiterm-Faltung verwendet drei statt vier variable Produkte, vier statt einer Addition, zwei explizite Vorzeichenfaktoren und fünf temporäre Skalarplätze. Alle 81 ternären Eingaben stimmen direkt überein. Zwei dichte rationale Ausgaben wurden auf 64 rationalen Eingabepaaren unabhängig kontrahiert; asymmetrische Dimensionen und manipulierter Quell-/Programmstand sind abgedeckt. [Vertrag, Kosten und Reproduktion](bilinear-program-search.md)
- **Folgerung.** Die drei Produkte der Faltung sind im rationalen bilinearen Modell optimal. Der historische Minoren-Nachweis ließ bei komplexer Multiplikation die Lücke zwei bis drei offen. Der unten dokumentierte rationale Determinantenbüschel-Nachweis schließt sie im neuen Quellstand auf drei. Der [Transfervergleich](../../research/benchmarks/bilinear-form-transfer/product-reuse.md) misst die Kosten neuer Ausgabegewichte und des Erwerbs. Die [Java-Messung](../../research/benchmarks/bilinear-form-transfer/README.md) vergleicht die Laufzeit der ausführbaren Pläne.

- [`BilinearProgramSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearProgramSearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearProgramSearch.java | public final class BilinearProgramSearch { -->
- [`BilinearProductLearning.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearProductLearning.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearProductLearning.java | public final class BilinearProductLearning { -->
- [`BilinearRankBound.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearRankBound.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearRankBound.java | public final class BilinearRankBound { -->
- [`BilinearFormDiscovery.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearFormDiscovery.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearFormDiscovery.java | public final class BilinearFormDiscovery { -->
- [`BilinearProgramVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearProgramVerifier.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearProgramVerifier.java | public final class BilinearProgramVerifier { -->
- [`BilinearProgramSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearProgramSearchTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearProgramSearchTest.java | class BilinearProgramSearchTest { -->
- [`BilinearProgramSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/algebra/BilinearProgramSdk.java#L23) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/algebra/BilinearProgramSdk.java | public final class BilinearProgramSdk { -->

## Ganzzahlige bilineare Programme nach Operandenbreiten auswählen

- **Hypothese.** Bei gleichem Quelltensor kann sich ein zusätzliches Produkt lohnen, wenn es breite Summen oder zusätzliche Ergebnisobjekte vermeidet.
- **Umsetzungsstand.** Der Kern erstellt aus jeder geprüften ganzzahligen Zerlegung eine geordnete Folge von Operationen. Das SDK liefert den nach Wortarbeit bevorzugten Plan und eine zweite Auswahl, die beide modellierten Allokationsgrenzen der direkten Rechnung einhält. Derselbe Einstieg arbeitet auf den Koeffizienten und Betragsbreiten der jeweiligen Eingabe. [SDK-Vertrag](bilinear-program-search.md#ausführungspläne-für-ganzzahlige-operanden)
- **Befund.** Bei unverändertem Faltungstensor wählt der Kern für das 256-Bit-Profil vier direkte und für 2048 bzw. 8192 Bit drei gemeinsame Produkte. Bei 8192 Bit sinkt der JMH-Mittelwert gegenüber der direkten Faltung von 82.961 auf 64.682 ns. Bei der 381-Bit-Feldrechnung spart die neue Zerlegung gegenüber dem Ersttreffer 88 B pro Aufruf. Der direkte Rechenweg benötigt weitere 160 B weniger, die Laufzeitintervalle überlappen. [Dreifacher JVM-Vergleich mit JMH und Allokationsmessung](../../research/benchmarks/bilinear-integer-selection/)
- **Folgerung.** Für die 381-Bit-Feldrechnung spricht die Allokationsmessung für den direkten Plan. Bei 8192 Bit überschätzt die Allokationsgrenze den Nachteil der Drei-Produkt-Faltung. Innere Allokationen der JVM-Multiplikation sind im Modell offen. Eine Anwendung kann einen geprüften Plan über viele Eingaben seines Größenbereichs ausführen und die einmalige Suche getrennt bezahlen.

Der [Vergleich mit der kanonischen Darstellungsgröße](../../research/benchmarks/bilinear-integer-selection/README.md#wählt-der-kanonische-platzbedarf-einen-günstigen-java-rechenweg) spart durch Wahl des kleineren Ausdrucks beim Java-Feldkern 160 B pro Aufruf. Bei der 8192-Bit-Faltung bevorzugt dieselbe Regel einen langsameren Rechenweg mit 58.337 B zusätzlicher Allokation. Die Bitbreite bleibt für die Laufzeitauswahl erforderlich.

Eine optionale [Auswahl nach gemessener Allokation](../../research/benchmarks/bilinear-integer-selection/README.md#auswahl-mit-gemessener-java-allokation) prüft beide SDK-Pläne auf einem repräsentativen Eingabestapel. In drei JVMs traf sie auf zwei getrennten Teststapeln bei sieben unterschiedlichen Planpaaren jeweils den sparsameren Arm. Beim achten Profil waren die Pläne gleich. Die Kalibrierung kostete bis zu 640 zusätzliche Kernaufrufe je Profil.

Bei der [vollständigen Feldquadratwurzel](../../research/benchmarks/bilinear-integer-selection/consumer/README.md) spart die direkte Bibliotheksimplementierung rund 63.750 Byte je Aufruf gegenüber dem statischen SDK-Plan. Die einmalige Messung wählt in drei JVMs das Original.

### Gepaarte Auswahl über beliebige geprüfte Kandidaten

- **Hypothese.** Derselbe konservative Vergleich kann bereits geprüfte Potenz-, Tabellen- oder andere Programme auswählen, ohne an bilineare Kandidatentypen gebunden zu sein.
- **Umsetzungsstand.** `PairedAllocationSelection` enthält die bestehende Regel von fünf alternierenden Paaren und mindestens vier strikten Siegen. Die bisherige bilineare API delegiert dorthin. `PairedAllocationSdk` ergänzt einen gemeinsamen Etat, Abbruch, Frist und einen kooperativen Messcallback mit Restlimits und Arbeitsbericht. [Vertrag und Reproduktion](paired-allocation-selection.md)
- **Befund.** Deterministische Callback-Tests prüfen Aufrufreihenfolge, Referenzwahl bei Gleichstand oder drei Siegen, Vorschlagwahl bei vier Siegen, fehlende Messwerte und Ressourcenabbrüche. Identische Pläne benötigen keine Proben. Ein abgebrochener Vergleich stellt keinen Gewinner aus. Die bisherige bilineare Regression bleibt unverändert erfolgreich.
- **Folgerung.** Die Erweiterung macht die vorhandene empirische Regel wiederverwendbar; sie ist weder ein Gleichwertigkeitsbeweis noch ein neuer Performancebefund. Der Aufrufer muss repräsentative, gleichwertige Eingaben und eine passende Backendmessung liefern.

- [`PairedAllocationSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/PairedAllocationSelection.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/PairedAllocationSelection.java | public final class PairedAllocationSelection { -->
- [`PairedAllocationSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/PairedAllocationSelectionTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/PairedAllocationSelectionTest.java | class PairedAllocationSelectionTest { -->

- [`BilinearIntegerPortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearIntegerPortfolio.java#L28) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearIntegerPortfolio.java | public final class BilinearIntegerPortfolio { -->
- [`BilinearIntegerSchedule.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearIntegerSchedule.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearIntegerSchedule.java | public final class BilinearIntegerSchedule { -->
- [`BilinearIntegerObservationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearIntegerObservationTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearIntegerObservationTest.java | class BilinearIntegerObservationTest { -->

## Rationale nichtkommutative Formeln auf Matrizen auswerten

- **Hypothese.** Eine affine Matrixrealisierung kann den Wert eines rationalen Formelbaums und die Definitionsbedingungen aller ursprünglichen Inversen für eine konkrete Belegung erhalten.
- **Umsetzungsstand.** Der Kern konstruiert die Realisierung $uL^{-1}v$ für geordnete Produkte, Summen und Inverse. Der Prüfer kontrolliert Pencil-Einträge, Selektoren und Inversenvorkommen gegen den Quellbaum. Für eine Matrixbelegung vergleicht er die exakte Lösung des linearen Gleichungssystems mit einer direkten Baumauswertung.
- **Befund.** Für $(X^{-1})^{-1}+I$ bleibt eine singuläre Matrix $X$ außerhalb des Definitionsbereichs. Für die invertierbare obere Dreiecksmatrix aus dem Beispiel ergibt sich $X+I$. Die Tests prüfen außerdem die Produktreihenfolge an nichtkommutierenden Matrizen und eine Inverse in einem mit null multiplizierten Zweig. [Realisierung, Kontrollfälle und Grenzen](rational-formula-realization.md)
- **Folgerung.** Das Zertifikat eignet sich für die exakte Auswertung auf vorgegebenen rationalen Matrizen. Ein allgemeiner Identitätstest für rationale Formeln erfordert zusätzlich eine belegte Auswahl von Prüfpunkten.

- [`RationalFormula.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormula.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormula.java | public sealed interface RationalFormula { -->
- [`RationalFormulaRealization.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaRealization.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaRealization.java | public final class RationalFormulaRealization { -->
- [`RationalFormulaVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaVerifier.java#L30) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaVerifier.java | public final class RationalFormulaVerifier { -->
- [`RationalFormulaRealizationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaRealizationTest.java#L35) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaRealizationTest.java | class RationalFormulaRealizationTest { -->
- [`RationalFormulaSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/noncommutative/RationalFormulaSdk.java#L14) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/noncommutative/RationalFormulaSdk.java | public final class RationalFormulaSdk { -->

## Dynamische Auswertung in quadratfreien Quotientenalgebren

- **Hypothese.** Ein ggT am erreichten Nulltest oder Inversen kann eine Rechnung auf den Komponenten mit gleichem Verhalten fortsetzen und alle undefinierten Komponenten erhalten.
- **Umsetzungsstand.** Der Kern zerlegt einen aktuellen Modul $M$ am gemeinsamen Teiler mit dem Operanden. Der Prüfer kontrolliert das Produkt aller Endfaktoren, ihre Teilerfremdheit und für jede erreichte Entscheidung eine Nullgleichheit oder ein Inversenprodukt. Anschließend vergleicht er auf jedem Endfaktor den Wert mit der ursprünglichen Formel.
- **Befund.** Über $\mathbb F_5$ ist $1/(T-1)$ modulo $T-1$ undefiniert und modulo $T+1$ gleich 2. Direkte skalare Auswertungen bestätigen alle Werte und Definitionsentscheidungen der verglichenen Bäume über vier kleinen Primkörpern. Ein weiterer Fall prüft eine quadratische irreduzible Komponente. [Kontrollen, Reproduktion und Zellreserve](dynamic-algebra-evaluation.md)
- **Folgerung.** Das Verfahren wertet konkrete Ausdrücke über dem vorgegebenen quadratfreien Quotienten aus. Endfaktoren dürfen mehrere irreduzible Komponenten mit denselben erreichten Entscheidungen zusammenfassen.

- [`DynamicAlgebraEvaluation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraEvaluation.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraEvaluation.java | public final class DynamicAlgebraEvaluation { -->
- [`DynamicAlgebraBranches.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraBranches.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraBranches.java | final class DynamicAlgebraBranches { -->
- [`DynamicAlgebraVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraVerifier.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraVerifier.java | public final class DynamicAlgebraVerifier { -->
- [`DynamicAlgebraEvaluationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraEvaluationTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/DynamicAlgebraEvaluationTest.java | class DynamicAlgebraEvaluationTest { -->
- [`DynamicAlgebraSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/polynomial/DynamicAlgebraSdk.java#L13) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/polynomial/DynamicAlgebraSdk.java | public final class DynamicAlgebraSdk { -->

## Native bedingte Skalarsättigung

- **Hypothese.** Native AC-Multimengen und bestätigte Nichtnullbedingungen können in einem endlichen rationalen Fragment Darstellungen erschließen, die eine geordnete Pfadsuche aus derselben Quelle verfehlt.
- **Umsetzungsstand.** Ein gemeinsamer E-Graph hält n-stellige Operatoren und monotone Klassenfakten, begrenzt die Sucharbeit je Regel und extrahiert zwei Ziele mit unabhängig geprüften Beweis-DAGs. Der native Matcher bindet doppelte Summanden auch innerhalb einer größeren Multimenge und bewahrt die übrigen Vorkommen. Die Annahmenprüfung trennt die exakte, symbolgebundene Prämissenerkennung von der Faktenvereinigung. Die Quelle und die Ergebnisse lassen sich mit der Produkt-CLI erneut prüfen. Das Fünf-Fälle-Panel zählt die strukturelle Arbeit beider Zeitpläne von der Quellvorprüfung bis zur geprüften Extraktion. Zeit- und Allokationsdiagnostik sowie die anschließende Belegwiederholung bleiben separat.
- **Befund.** Beide historischen #620-Faktoren erreichten alle drei Verfahren. Beim Kontrollausdruck mit entgegengesetzten Faktorrollen fand BestFirst innerhalb des deklarierten Budgets keine Faktorisierung, während die native Sättigung und SymPy 1.14.0 sie erreichten. Ohne Nichtnullbeleg gab kein Arm die Kürzung frei. Beide nativen Zeitpläne verdoppeln ein Paar gleicher Produktterme in einer viergliedrigen Summe. Der Empfänger weist einen Ausdruck mit fehlendem drittem Produktvorkommen ab. Kontrollen prüfen alle elf zugelassenen Prämissenformen, veränderte Aussagen und Symbolbereiche sowie die reihenfolgeunabhängige Erkennung widersprüchlicher Fakten.

Der abgelöste Prüfer kann in derselben Ableitung AC-Vertauschung, eine Kürzung unter `a ≠ 0`, eine voraussetzungsfreie Polynomidentität und Funktionskongruenz nachrechnen. Der Empfänger bindet den Polynomschritt an den äußeren Kontext. Gegenproben verändern die Regel, die Vertauschung, den Backendbeleg und den Kongruenzschritt und berechnen die Datei-Prüfsummen neu. [Geprüftes Beispiel und Archivvertrag](native-scalar-saturation.md)

- **Folgerung.** Die zusätzliche Erreichbarkeit betrifft die geprüften Faktorisierungs- und Summenfälle. Für einen Effizienzvergleich sind vollständig vergleichbare Arbeitsmaße und tiefere Quellfälle nötig.

Der additive Budgetpfad teilt einen versionierten Vorrat zwischen
Quellenprüfung, Matching, Graph-/Klassenarbeit, Guards und geprüfter Extraktion.
Er verweigert den nächsten deklarierten Vorgang vor dessen Ausführung und
veröffentlicht bei einem Gesamtbudgetabbruch keinen Kandidaten. Historische
Diagnose- und Zertifikatspfade bleiben erhalten. Die Kohorte besteht mit
200/200 Fällen einschließlich 19 neuer Kontrollen; separat kompilierte
Originalquellen liefern bytegleiche Zähler und Zertifikate für vier Beobachtungen.
[Vertrag, Abbruchpunkte und Messgrenzen](native-scalar-work-budget.md).

[Protokoll und Befunde](native-scalar-saturation.md)

- [`NativeScalarSaturation.java`](../../regelsuche-egraph/src/main/java/de/regelsuche/egraph/NativeScalarSaturation.java#L14) <!-- strategy-code: regelsuche-egraph/src/main/java/de/regelsuche/egraph/NativeScalarSaturation.java | public final class NativeScalarSaturation { -->
- [`DeclaredWorkBudget.java`](../../regelsuche-core/src/main/java/de/regelsuche/work/DeclaredWorkBudget.java#L14) <!-- strategy-code: regelsuche-core/src/main/java/de/regelsuche/work/DeclaredWorkBudget.java | public record DeclaredWorkBudget(String schema, String modelRevision, List<String> phases, long maximumUnits) { -->
- [`NativeScalarWorkBudgetTest.java`](../../regelsuche-egraph/src/test/java/de/regelsuche/egraph/NativeScalarWorkBudgetTest.java#L19) <!-- strategy-code: regelsuche-egraph/src/test/java/de/regelsuche/egraph/NativeScalarWorkBudgetTest.java | class NativeScalarWorkBudgetTest { -->
- [`NativeScalarComparison.java`](../../regelsuche-benchmarks/src/main/java/de/regelsuche/benchmarks/NativeScalarComparison.java#L25) <!-- strategy-code: regelsuche-benchmarks/src/main/java/de/regelsuche/benchmarks/NativeScalarComparison.java | final class NativeScalarComparison { -->
- [`NativeScalarDiagnostics.java`](../../regelsuche-benchmarks/src/main/java/de/regelsuche/benchmarks/NativeScalarDiagnostics.java#L37) <!-- strategy-code: regelsuche-benchmarks/src/main/java/de/regelsuche/benchmarks/NativeScalarDiagnostics.java | final class NativeScalarDiagnostics { -->
- [`ScalarGuardFactsTest.java`](../../regelsuche-egraph/src/test/java/de/regelsuche/egraph/proof/ScalarGuardFactsTest.java#L11) <!-- strategy-code: regelsuche-egraph/src/test/java/de/regelsuche/egraph/proof/ScalarGuardFactsTest.java | class ScalarGuardFactsTest { -->


## Geprüfte Rechenpläne in der Workbench

- **Hypothese.** Ausgeführte Beispiele können einen endlichen Nachweis und tatsächliche Rechenarbeit sichtbar machen, wenn die Oberfläche Eingaben, Prüfergebnisse und Operationszahlen getrennt ausweist.
- **Umsetzungsstand.** Die Workbench berechnet ein größtes Matching und prüft den Hall-Zeugen gegen den festen Graphen. Sie plant verschobene Montgomery-Reduktionen und prüft den Vorschlag gegen die erwarteten Parameter, den Ausgangsplan und die Beobachtung. Ein geprüfter Paarsummenplan wertet 100.000 deterministische Zeilen aus. Ein unabhängiger direkter Paarlauf kontrolliert die ersten 64 Zeilen.
- **Befund.** Der 4×4-Graph hat globales Defizit null und Hall-Defizit zwei. Im modularen Vierproduktbeispiel sinkt die Reduktionszahl von vier auf eins bei Gleichheit der kanonischen Reste. Die volle Paarsumme beträgt 8.333.333.332.500.000.000. Beide Präfixverfahren ergeben 1.397.760 für 2.016 direkte Paare. 4.999.950.000 ist die arithmetische Paaranzahl der vollen direkten Schleife. [Workbench-Galerie](../demo-gallery.md#ein-durchlauf-für-eine-paarsumme)
- **Folgerung.** Die Beispiele belegen die angegebenen endlichen Instanzen und den ausgewiesenen Präfixvergleich. Für Laufzeitvergleiche ist eine Messung der konkreten Implementierungen nötig.

- [`CertificateDemoWorkbench.java`](../../app/src/main/java/de/regelsuche/web/CertificateDemoWorkbench.java#L30) <!-- strategy-code: app/src/main/java/de/regelsuche/web/CertificateDemoWorkbench.java | final class CertificateDemoWorkbench { -->
- [`CertificateDemoBrowserFlowTest.java`](../../app/src/e2eTest/java/de/regelsuche/e2e/CertificateDemoBrowserFlowTest.java#L24) <!-- strategy-code: app/src/e2eTest/java/de/regelsuche/e2e/CertificateDemoBrowserFlowTest.java | class CertificateDemoBrowserFlowTest { -->
- [`PairReductionBrowserFlowTest.java`](../../app/src/e2eTest/java/de/regelsuche/e2e/PairReductionBrowserFlowTest.java#L20) <!-- strategy-code: app/src/e2eTest/java/de/regelsuche/e2e/PairReductionBrowserFlowTest.java | class PairReductionBrowserFlowTest { -->

## Rationale Positivitätszertifikate für Polynome

- **Hypothese.** Rationale Bernstein-Netze und exakte Gram-Identitäten können endliche, unabhängig prüfbare Nachweise für Polynomungleichungen liefern.
- **Umsetzungsstand.** Der Kern begrenzt ein- und zweidimensionale Polynome auf rationalen Boxen, halbiert vorzeichenbehaftete Netze und prüft die gesamte Blattüberdeckung sowie alle Polynomidentitäten auf einem exakten Interpolationsgitter. Die separate Gram-Prüfung unterscheidet singuläre Semidefinitheit von positiver Definitheit und fordert die vollständige Polynomrekonstruktion. Das SDK delegiert sechs typisierte Operationen.
- **Befund.** Für (x−1/2)²+1/8 bleibt das ungeteilte Netz mit Untergrenze −1/8 ohne Vorzeichenbeweis; zwei Hälften belegen je mindestens 1/8. Alle Koeffizienten von 64 Rechteckfällen stimmen mit unabhängigen Polarformen und die Klassifikationen aller 729 kleinen symmetrischen 3×3-Matrizen mit dem Hauptminorenkriterium überein. Manipulierte Quellen, Blattüberdeckungen, Gram-Identitäten und erschöpfte Budgets werden geprüft. [Vertrag und Reproduktion](polynomial-positivity.md)
- **Folgerung.** Für nachrechenbare Schranken und vorgelegte Gram-Zerlegungen einsetzen. Die Tiefen- und Ressourcenlimits können den Nachweis offenlassen. Ein positiv definites Q allein belegt keine strikte Positivität von zᵀQz für einen möglicherweise verschwindenden Monomvektor.

- [`BernsteinPositivity.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/BernsteinPositivity.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/BernsteinPositivity.java | public final class BernsteinPositivity { -->
- [`GramPositivity.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/GramPositivity.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/GramPositivity.java | public final class GramPositivity { -->
- [`BernsteinPositivityTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/BernsteinPositivityTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/BernsteinPositivityTest.java | class BernsteinPositivityTest { -->
- [`GramPositivityTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/GramPositivityTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/GramPositivityTest.java | class GramPositivityTest { -->

## Hunter-Schranke und endliche Beweis-DAGs

- **Hypothese.** Eine Auswahl exakt gezählter Paarschnitte kann die untere Schranke aus Einzelsummen verbessern, ohne höhere Schnittschichten aufzubauen.
- **Umsetzungsstand.** Der mathematische Kern konstruiert einen Spannbaum maximalen Gewichts und prüft beliebige vorgelegte Bäume gegen die erwartete Progression samt Regelliste. Typisierte endliche Ableitungen verbinden geprüfte Zählgrenzen derselben Quelle und folgern Existenz aus strikter Positivität. Das SDK unterstützt quellengebundenen Replay und versionierten JSON-Transport.
- **Befund.** Für die Vielfachen von 2, 3 und 5 im Fenster 0 bis 29 steigt die Untergrenze von null auf sieben bei exakt acht freien Zahlen. In 220 kleinen Anfragen stimmen Schnittgrößen und maximales Baumgewicht mit unabhängiger Enumeration überein. Ein schwächerer gültiger Baum, geänderte Quellen und unzulässige Schlussregeln bilden Gegenproben. [Beweis, Vertrag und ausführbares Beispiel](hunter-finite-proofs.md)
- **Folgerung.** Die endliche Hunter-Schranke eignet sich bei bezahlbaren Paarschnitten. Der Consumer begründet Vollständigkeit und Bedeutung seiner Quelle. Hall-Aussagen quantifizieren über Matchings mit Kapazität eins.

- [`HunterCoverage.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/HunterCoverage.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/HunterCoverage.java | public final class HunterCoverage { -->
- [`HunterCoverageTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/HunterCoverageTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/HunterCoverageTest.java | class HunterCoverageTest { -->
- [`FiniteProofDag.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/proof/FiniteProofDag.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/proof/FiniteProofDag.java | public final class FiniteProofDag { -->
- [`FiniteProofDagTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/proof/FiniteProofDagTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/proof/FiniteProofDagTest.java | class FiniteProofDagTest { -->
- [`HunterCoverageSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/HunterCoverageSdk.java#L10) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/HunterCoverageSdk.java | public final class HunterCoverageSdk { -->
- [`FiniteProofDagJson.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/proof/FiniteProofDagJson.java#L26) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/proof/FiniteProofDagJson.java | public final class FiniteProofDagJson { -->
- [`FiniteProofDagSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/proof/FiniteProofDagSdk.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/proof/FiniteProofDagSdk.java | public final class FiniteProofDagSdk { -->
- [`FiniteProofDagSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/proof/FiniteProofDagSdkTest.java#L22) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/proof/FiniteProofDagSdkTest.java | class FiniteProofDagSdkTest { -->

## Gemeinsame bilineare Vorschläge im mathematischen Kern

- **Hypothese.** Die klassische Drei-Produkt-Identität lässt sich über einen typisierten Ausdrucksadapter wiederverwenden, während Java-Typsemantik und unabhängige Annahmeprüfung beim Aufrufer bleiben.
- **Umsetzungsstand.** `BilinearPairCandidates` besitzt Faktorvergleich, Orientierung und Kandidatenkonstruktion. Das SDK übersetzt zulässige BigInteger-Operationen und reicht das gemeinsame Arbeitsbudget weiter; `PolynomialProof` prüft die Vorschläge.
- **Befund.** Die exakte Auswertung von 625 Vierertupeln, Modul- und Positionskontrollen, lineare irrelevante Scans sowie bestehende SDK-Akzeptanztests bestehen. Der neue Kerntest fehlte vor Einführung des Kerneinstiegs. [Vertrag und Reproduktion](bilinear-core-proposals.md)
- **Folgerung.** Die allgemeine algebraische Vorschlagssuche im Kern wiederverwenden. Der Adapter muss stabile, geeignete Operationen liefern; ein Vorschlag ist noch kein Beweis und die Auslagerung belegt keinen neuen Laufzeitgewinn.

- [`BilinearPairCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearPairCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearPairCandidates.java | public final class BilinearPairCandidates { -->
- [`BilinearPairCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearPairCandidatesTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearPairCandidatesTest.java | class BilinearPairCandidatesTest { -->
- [`BilinearCandidates.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/BilinearCandidates.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/BilinearCandidates.java | final class BilinearCandidates { -->

## Originales Enumo auf einem vollständigen fremden Programmkorpus

- **Hypothese.** Der gemeinsame, vorab festgelegte rationale Ausdrucksvertrag erlaubt einen direkten Vergleich der nativen Basissuche, des gelernten Rankings und der tatsächlich ausgeführten Enumo-Implementierung.
- **Umsetzungsstand.** Der Vergleich übernimmt alle 37 Programme der öffentlichen FPBench-Rosa-Datei unverändert. Die originale Enumo-Rezeptur erzeugt 128 gerichtete Regeln; der Bridge-Code verwendet die originalen rationalen Domänen- und Suchkomponenten. Alle Anfragen enthalten nur die Quelle. Ein nachträglicher Prüfer bindet Rohantworten, Profile, Modellidentitäten, Arbeit, Laufzeitgrenzen und exakte Koeffizienten an das vollständige 333-Zeilen-Archiv. Die zweite Archivnachprüfung sichert zusätzlich die Worker-Schließungsfolge, die tatsächlich erworbenen Regelbytes und beide Richtungen der Budgetentscheidung ab; konsistente negative Ergebnisse bleiben zulässig. Korrekt protokollierte Quellidentitätsablehnungen behalten ihre Statuspriorität und werden nicht als erfolgreiche Kandidaten gezählt.
- **Befund.** Sechs Programme liegen im gemeinsamen Fragment; beide nativen Profile und Enumo liefern dafür in drei Wiederholungen insgesamt 54 korrekt geprüfte Kandidaten. 279 nicht unterstützte Zeilen bleiben erhalten. Enumo erreicht auf drei Programmen kleinere Ausdrücke; die nativen Anfragen haben geringere beobachtete Latenz. Die verschärfte Prüfung wurde nach zunächst fehlgeschlagenen Gegenproben erneut über das vollständige Panel ausgeführt. [Protokoll, Ergebnisse, Quellhistorie und Reproduktion](../../research/benchmarks/enumo-public-v1/README.md)
- **Folgerung.** Der direkte Originalvergleich schließt eine konkrete Beleglücke. Er belegt keine allgemeine Überlegenheit, IEEE-Äquivalenz oder Lernamortisation: gemeinsame Abdeckung und Wiederholungszahl sind klein, die Lernsprachen verschieden und der Korpus öffentlich.

Im Folgelauf erzeugt der neue Java-Anbieter Horner-Formen direkt aus dem dünn besetzten rationalen Polynom. Er probiert beschränkt Variablenreihenfolgen und gemeinsame Nenner. Die erneute exakte Prüfung bindet jede gewählte Form an ihre Quelle. Über die sechs gemeinsam darstellbaren Rosa-Programme beträgt die Summe der Operationszahlen 41 für diesen Anbieter, 67 für die native Basissuche und 61 für das Originalwerkzeug. Der neue Anbieter benötigt ein Budget für geprüfte algebraische Schritte. Auf zwei weiteren vollständigen Korpusdateien konnte das Original drei von 46 Programmen prüfen. Auf diesen drei Programmen erreicht Horner 18 Operationen gegenüber 24, bei kürzerer Form auf einem Programm und gleicher Operationszahl auf zwei. Die gezielte Horner-Suche an der Wurzel erreicht dieselben Operationszahlen. Auf der Transferaufgabe `himmilbeau` mit gleicher Formelgröße liegen die Medianzeiten im gemeinsamen Fünf-Arm-Vergleich bei 27 ms für dieses Profil und 184 ms für Enumo. Auf `floudas` benötigt Enumo 122 ms und das Wurzelprofil 134 ms. [Protokoll und Folgevergleich](../../research/benchmarks/enumo-horner-v2/README.md)

- [`SparsePolynomialHorner.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/equivalence/SparsePolynomialHorner.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/equivalence/SparsePolynomialHorner.java | public final class SparsePolynomialHorner { -->
- [`SparseHornerSearchTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/SparseHornerSearchTest.java#L19) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/SparseHornerSearchTest.java | class SparseHornerSearchTest { -->
- [`FpcorePolynomialCorpus.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/FpcorePolynomialCorpus.java#L20) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/FpcorePolynomialCorpus.java | public final class FpcorePolynomialCorpus { -->
- [`EnumoPublicComparison.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/EnumoPublicComparison.java#L30) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/EnumoPublicComparison.java | public final class EnumoPublicComparison { -->
- [`EnumoRecordedAudit.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/EnumoRecordedAudit.java#L21) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/EnumoRecordedAudit.java | public final class EnumoRecordedAudit { -->
- [`EnumoRecordedAuditTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/peer/EnumoRecordedAuditTest.java#L17) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/peer/EnumoRecordedAuditTest.java | class EnumoRecordedAuditTest { -->

## Direkte Polynomvereinfachung mit einer Untergrenze für die Operationszahl

- **Hypothese.** Ein begrenztes Portfolio kann aus der Eingabe eine günstige Darstellung konstruieren und teure Versuche einsparen, wenn die erreichte Operationszahl bereits eine bewiesene Untergrenze trifft.
- **Umsetzungsstand.** `POLYNOMIAL_DIRECT_V1` erzeugt exakte Kandidaten unter einem gemeinsamen Budget, prüft ihre Gleichheit mit der Quelle und verifiziert den gewählten Schritt erneut. Die Kostenbewertung berücksichtigt Potenzen und die ausgegebene Schreibweise rationaler Zahlen.
- **Befund.** Auf den 72 unterstützten Fall-IDs erreicht das korrigierte direkte Profil dieselben Kosten wie die native Basissuche. Gegenüber dem festgelegten SymPy-Portfolio entfallen auf eine Wiederholung drei kleinere Ausdrücke und 69 Gleichstände. Der Bericht dokumentiert auch den zunächst abgelehnten Dezimalkandidaten, gesonderte Laufzeitmessungen und das Nachprüfen der Ergebnisse. [Protokoll, Ergebnisse und Laufzeit](polynomial-runtime-2026-11-24/README.md)
- **Folgerung.** Das direkte Profil steht als Option für die vereinbarte Polynomgrammatik zur Verfügung. Die Messung erfasst bekannte endliche Fallfolgen.

- [`DirectPolynomialPortfolio.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/DirectPolynomialPortfolio.java#L20) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/DirectPolynomialPortfolio.java | final class DirectPolynomialPortfolio { -->

- [`DirectPolynomialPortfolioTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/DirectPolynomialPortfolioTest.java#L17) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/DirectPolynomialPortfolioTest.java | class DirectPolynomialPortfolioTest { -->

## Laufgebundene Wiederverwendung verifizierter Polynomübergänge

- **Hypothese.** Ein leerer Cache-Verlauf pro Lauf kann vor dem Freeze prüfen, ob jeder beobachtete Hit aus einer früheren, noch gehaltenen Einfügung desselben Laufs stammt.
- **Umsetzungsstand.** Das beobachtete Messbatch prüft die typisierten Cache-Zeilen in kanonischer Reihenfolge mit einer eigenen Historie pro `runId`. Der historische v1-Receipt-Pfad behält seinen Zeilenvertrag.
- **Befund.** Ein tatsächlich ausgeführter, unterbrochener Replay mit extern vorbereiteter Einfügung ließ sich als einzelne Zeile und im bisherigen Messbatch binden. Das korrigierte Batch weist die Zeile vor dem Freeze ab. Nativ gemessene Formationsarbeit bleibt im Komponenten-Freeze serialisierbar. [Entwicklungskontrollen und Reproduktion](../polynomial-theory-utility-active-adapters.md#herkunft-der-cache-belege-vor-dem-freeze)
- **Folgerung.** Beobachtete Cache-Belege vor dem Freeze an ihren eigenen Lauf binden. Der Befund betrifft die Herkunft der Belege. Externe kanonische Arbeitsmessung und der passende Laufzeit-Lock bleiben Voraussetzungen für die Studienausführung. [Bereitschaft und Evidenzgrenze](../polynomial-theory-utility-active-adapters.md#bereitschaft-und-evidenzgrenze)

- [`PolynomialTheoryUtilityCandidateMeasurementBatch.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityCandidateMeasurementBatch.java#L12) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityCandidateMeasurementBatch.java | public record PolynomialTheoryUtilityCandidateMeasurementBatch( -->
- [`PolynomialTheoryUtilityCacheRunHistory.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityCacheRunHistory.java#L10) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityCacheRunHistory.java | public final class PolynomialTheoryUtilityCacheRunHistory { -->
- [`PolynomialTheoryUtilityObservedFreezeContractTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityObservedFreezeContractTest.java#L19) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityObservedFreezeContractTest.java | class PolynomialTheoryUtilityObservedFreezeContractTest { -->
- [`PolynomialTheoryUtilityDerivedCacheAdapterTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityDerivedCacheAdapterTest.java#L12) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityDerivedCacheAdapterTest.java | class PolynomialTheoryUtilityDerivedCacheAdapterTest { -->

## Öffentliche Faktorisierungsprofile unter gleichen Budgets vergleichen

- **Hypothese.** Direkte Faktorisierung, Cache und Quartik-Spezialisierung können bei gleichem Budget andere verifizierte Übergänge erreichen als der Lauf mit deaktivierter Faktorisierung.
- **Umsetzungsstand.** Die öffentliche Formation läuft mit den vier verfügbaren Adaptern und je sechs Checkpoints. Die Auswertung prüft gleiche Fallbudgets, den Cache-Verlauf sowie die zeilenweise Bindung an das Ergebnis und seine Messung.
- **Befund.** Die offenen 480 Zeilen enthalten in keinem ausgeführten Profil eine verifizierte Transition. Der Cache erreicht zwei Misses ohne Einfügung oder Replay. Die übrigen 120 Zeilen sind als extern blockiert ausgewiesen. [Befund und Reproduktion](../polynomial-theory-utility-active-adapters.md#öffentlicher-profilvergleich-bei-eingefrorenen-budgets)
- **Diagnose.** Eine unveränderte vollständige Reproduktion bestätigt sämtliche historischen Zeilenbindungen. Von 360 ausgeführten Faktorisierungszeilen erreichen 32 eine Faktoranforderung; keine liefert einen verifizierten Kandidaten. Quellenprojektion dominiert die mechanische Arbeit. Unter den bestehenden Cache-Reservierungen ist die erste Einfügung bei den eingefrorenen Budgets unerreichbar. 144 delegiert beobachtete Ausführungsstufen stimmen mit den realen Adaptern überein. [Diagnose, vollständige Matrix und 43 Kontrollen](polynomial-profile-diagnosis-2026-11-24/README.md)
- **Folgerung.** Ein Nutzenvergleich benötigt nachgewiesene Einsparungen im Quellen- und Nachweispfad sowie eine unter den bestehenden Grenzen erreichbare Cache-Zulassung. Die Diagnose erklärt den Nullbefund; sie belegt keine behobene allgemeine Faktorisierungs- oder externe Messlücke.

Der neue Pfad übernimmt die geprüfte Parserwurzel und erzeugt Zerlegungen dünn besetzter quadratischer Ausdrücke in einer Potenz. Im öffentlichen Vergleich unter denselben Budgets gelangen 14 verifizierte Übergänge im direkten Verfahren und 15 mit Sitzungscache, darunter zwei erneute Anwendungen. Bei 19 von 120 eingefrorenen externen Zeilen erreicht die exakte historische GraalPy-Laufzeit die Bridge. Alle 19 strengen Abrechnungen stoppen vor der ungemessenen JSON-Eingabe. Die separat diagnostizierten 15 nichttrivialen Produkte und vier trivialen Zerlegungen ließen sich exakt rekonstruieren. Eine optionale rekursive Verfeinerung prüft Teilschritte und das Gesamtprodukt. In 38 Kaltstartanfragen lieferte sie dieselben Faktorgrade und Vielfachheiten wie die separat geprüften externen Rohantworten. [Messung und Faktorgrade](frozen-polynomial-external-prefixes-2026-11-24/wall-time/refined/README.md) · [Vergleich pro Fundstelle](polynomial-fast-path-2026-11-24.md) · [Externe Budget- und Produktprüfung](frozen-polynomial-external-prefixes-2026-11-24/README.md)

- [`PolynomialTheoryUtilityPublicProfileComparisonTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityPublicProfileComparisonTest.java#L21) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityPublicProfileComparisonTest.java | class PolynomialTheoryUtilityPublicProfileComparisonTest { -->

## Unabhängige Prüfung nativer Polynom-Beweisobjekte

- **Hypothese.** Ein begrenzter Java-Prüfer kann native Polynomgleichheitsbeweise unabhängig vom externen Solver nachrechnen, wenn er jede Umschreibung exakt prüft und die tatsächlich verwendeten Annahmen erhält.
- **Umsetzungsstand.** Der bestehende Z3-Replaypfad prüft zusammengesetzte reelle Ringterme, exakte Dezimalkoeffizienten, ganzzahlige Exponenten 1–20, Kongruenz und die benötigten booleschen Äquivalenzen. Exponent null bleibt wegen der nativen `0^0`-Semantik ausgeschlossen. Vor der Normalisierung gelten konservative Grenzen von jeweils 4.096 Bit für Koeffizientenzähler und gemeinsamen Nenner, auch bei Konstanten in variablenabhängigen Termen. Annahmeabhängige Kongruenzschritte müssen eine veränderte, noch nicht abgedeckte Argumentposition begründen; annahmefreie Koerzionsreflexivität bleibt erlaubt. Polynomblätter verwenden das vorhandene Normalform-Backend ohne Annahmen. Die optionale Prüfung ändert weder externe Solverstatus noch deren Capabilities.
- **Befund.** Die festgehaltenen Z3-4.8.12-Objekte für Distributivität, Addition von null und Dezimalkoeffizienten werden nachgeprüft; frische Ausführungen prüfen zusätzlich eine kubische Entwicklung. Das native bedingte Produktbeispiel lässt seine Annahme aus dem Beweisobjekt weg und wird abgewiesen. Gegenproben verändern Aussage, Koeffizienten, Annahmen und Beweisdatei. Zunächst fehlgeschlagene Regressionstests bestätigen nach der Korrektur die Ablehnung von Nullpotenzen, überschrittenen Koeffizientengrenzen und zusätzlichen Kongruenzannahmen ohne neu begründete Argumentänderung. [Vertrag, Grenzen und Reproduktion](../proof-bridge.md#optional-independent-polynomial-proof-replay) · [Native Eingaben und Belegdateien](../../regelsuche-solver-portfolio/src/test/resources/z3-proof-replay/README.md)

Z3 4.13.3 gibt bei manchen reellen Ungleichungen ein arithmetisches Lemma mit expliziten Prämissen und ohne Gewichte aus. Der Prüfer orientiert jede Prämisse und rechnet ihre Summe mit Einheitsgewichten exakt nach. Er bestätigt die Folgerung aus `x+y ≤ 0` und `0 ≤ y` für `x ≤ 1` sowie die strikte Widerspruchsgrenze für `x ≤ 0`. Auch für `2x+y ≤ 0` und `0 ≤ y` gelingt jetzt der Nachweis von `x ≤ 1` aus dem tatsächlich erzeugten Z3-4.13.3-Beweis ohne eingetragene Gewichte. Die exakte Zeilenreduktion der Variablenkoeffizienten liefert den positiven Gewichtsvektor. Seine Anwendung auf die Originalprämissen ergibt −2. Der Fall mit der strikten Behauptung `x < 0` und die zu starke Schranke `x ≤ −1` werden abgewiesen. [Reproduktionsvertrag](../proof-bridge.md#optional-independent-polynomial-proof-replay)

- **Folgerung.** Für diesen begrenzten Belegtyp eine zusätzliche unabhängige Prüfung anbieten. Nicht unterstützte Theorie-Lemmata und ausgeschöpfte konservative Zulassungsgrenzen bleiben ohne Replay. Allgemeine SMT-Beweisprüfung, Bindersemantik, minimale Annahmenmengen und Leistungsüberlegenheit sind damit nicht belegt. Weitere Belegtypen werden bei einem konkreten Bedarf nach dem [aktuellen Arbeitsumfang](#aktueller-arbeitsumfang) ausgewählt.

- [`Z3EqualityProofReplay.java`](../../regelsuche-solver-portfolio/src/main/java/de/regelsuche/solver/portfolio/Z3EqualityProofReplay.java#L20) <!-- strategy-code: regelsuche-solver-portfolio/src/main/java/de/regelsuche/solver/portfolio/Z3EqualityProofReplay.java | public final class Z3EqualityProofReplay { -->
- [`Z3PolynomialProofRewrites.java`](../../regelsuche-solver-portfolio/src/main/java/de/regelsuche/solver/portfolio/Z3PolynomialProofRewrites.java#L19) <!-- strategy-code: regelsuche-solver-portfolio/src/main/java/de/regelsuche/solver/portfolio/Z3PolynomialProofRewrites.java | final class Z3PolynomialProofRewrites { -->
- [`Z3EqualityProofReplayTest.java`](../../regelsuche-solver-portfolio/src/test/java/de/regelsuche/solver/portfolio/Z3EqualityProofReplayTest.java#L17) <!-- strategy-code: regelsuche-solver-portfolio/src/test/java/de/regelsuche/solver/portfolio/Z3EqualityProofReplayTest.java | class Z3EqualityProofReplayTest { -->
- [`Z3SmtSolverBackendTest.java`](../../regelsuche-solver-portfolio/src/test/java/de/regelsuche/solver/portfolio/Z3SmtSolverBackendTest.java#L35) <!-- strategy-code: regelsuche-solver-portfolio/src/test/java/de/regelsuche/solver/portfolio/Z3SmtSolverBackendTest.java | class Z3SmtSolverBackendTest { -->

## Bipartite Matchings und Hall-Defizite

- **Hypothese.** Ein optimaler Zuordnungsnachweis erkennt lokale Engpässe, die beim Vergleich der Gesamtzahlen unsichtbar bleiben; seine Optimalität lässt sich unabhängig von der Suche prüfen.
- **Umsetzungsstand.** Der mathematische CORE berechnet ein bipartites Matching größtmöglicher Kardinalität und einen Hall-Zeugen. Der Prüfer leitet aus dem erwarteten Eingabegraphen dessen vollständige Nachbarschaft und eine gleich große Knotenüberdeckung ab. Das SDK reicht Budget und Abbruchsignal weiter. Anwendungen begründen die Vollständigkeit ihrer Kanten und die Kapazität eins selbst.
- **Befund.** Alle 689 Graphen mit Seitenlängen bis drei stimmen mit einer unabhängigen Enumeration aller linken Teilmengen überein. Ein Beispiel mit vier Kandidaten und vier Blockierern hat globales Defizit null, aber Hall-Defizit zwei. Ein 20.000-Knoten-Augmentierungspfad sowie manipulierte Quellen, Zuordnungen, Zeugen und erschöpfte Ressourcen werden geprüft. [Vertrag, Vergleich und Reproduktion](bipartite-matching.md)
- **Folgerung.** Für endliche Zuordnungs- und Blockierungsprobleme mit vollständig begründeten Kanten einsetzen. Ein positiver Graphdefekt beweist ohne diesen Anwendungstransfer weder eine Greedy-Aufnahme noch eine uniforme Primzahlfrist.

- [`BipartiteMatching.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/BipartiteMatching.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/BipartiteMatching.java | public final class BipartiteMatching { -->
- [`BipartiteMatchingTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/BipartiteMatchingTest.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/BipartiteMatchingTest.java | class BipartiteMatchingTest { -->
- [`BipartiteMatchingSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/BipartiteMatchingSdk.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/BipartiteMatchingSdk.java | public final class BipartiteMatchingSdk { -->
- [`BipartiteMatchingSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/combinatorics/BipartiteMatchingSdkTest.java#L15) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/combinatorics/BipartiteMatchingSdkTest.java | class BipartiteMatchingSdkTest { -->

## Endliche Überdeckungen durch aktivierte Kongruenzen

- **Hypothese.** Eine normalisierte Vereinigung von Kongruenzklassen kann große endliche Progressionen exakt zählen und ihren kleinsten freien Wert bestimmen, ohne die Progression punktweise zu durchlaufen.
- **Umsetzungsstand.** Der mathematische Kern stellt aktivierte Kongruenzen, allgemeine positive Schrittweiten, verallgemeinerten CRT, vorzeichenbehaftete Vereinigungen, Ressourcenbegrenzung und quellengebundene Zertifikatsprüfung bereit. Ein getrennter Bonferroni-Modus liefert Zählintervalle aus vollständigen Schnittschichten; ein Abbruch erzeugt kein Teilzertifikat und keine Behauptung über einen kleinsten Zeugen. Das Optimierungs-SDK reicht Anfrage, Budget und Abbruchsignal weiter. Anwendungen verantworten Herkunft und Vollständigkeit ihrer Regeln.
- **Befund.** Der Prüfvergleich enumeriert kleine zufällige Anfragen unabhängig vom CRT-Verfahren. Die großen Kontrollen enthalten einen weit entfernten freien Wert unter einer Billion Indizes, ein überdecktes Intervall mit 10^100 Indizes und periodische Termine mit einer Aktivierungslücke. Geänderte Quellen, Terme, Anzahlen und Zeugen sowie ausgeschöpfte Budgets werden abgewiesen. Auf einer Periode von 35.336.848.261 Stellen überschreitet die exakte Vereinigung von acht Primzahlklassen mit 255 Termen das 128-Term-Budget; vollständige Schichten bis Ordnung drei zertifizieren dennoch mindestens 22.976.886.861 freie Stellen, gegenüber exakt 22.992.076.800. [Mathematik, Vergleichsverfahren, Grenzen und Reproduktion](congruence-coverage.md)
- **Folgerung.** Als gemeinsamen Rechenkern für modulare Siebe und periodische Sperren einsetzen. Greedy-Sättigungsdaten und Vermutungen bleiben im Primachsenraum-Consumer. Eine endliche Überdeckung begründet keine Aussage über alle Primzahlen; ungünstige Regelfamilien können die Termgrenze ausschöpfen.

- [`CongruenceCoverage.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/CongruenceCoverage.java#L33) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/CongruenceCoverage.java | public final class CongruenceCoverage { -->
- [`CongruenceCoverageTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/CongruenceCoverageTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/CongruenceCoverageTest.java | class CongruenceCoverageTest { -->
- [`CongruenceCoverageSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/CongruenceCoverageSdk.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/CongruenceCoverageSdk.java | public final class CongruenceCoverageSdk { -->
- [`CongruenceCoverageSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/modular/CongruenceCoverageSdkTest.java#L13) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/modular/CongruenceCoverageSdkTest.java | class CongruenceCoverageSdkTest { -->

## Restklassen zu ganzzahligen Polynomen

- **Hypothese.** Eine begrenzte Enumeration mit modularer Horner-Auswertung kann für kleine positive Moduln alle passenden Parameterreste bestimmen, auch bei mehrfachen Nullstellen und zusammengesetzten Moduln.
- **Umsetzungsstand.** Der mathematische Kern löst und prüft quellengebundene Kongruenzen beliebigen Grades innerhalb der Ressourcenlimits. Das Optimierungs-SDK reicht Anfrage, Budget und Abbruchsignal weiter.
- **Befund.** Für 250 reproduzierbar erzeugte Anfragen stimmt die Wurzelmenge mit einer unabhängigen Vollenumeration über exakte Potenzsummen überein. Kontrollen decken mehrfache Wurzeln, zusammengesetzte Moduln, leere Mengen und manipulierte Lösungen ab. [Vertrag, Vergleich und Reproduktion](polynomial-congruences.md)
- **Folgerung.** Für vollständige Restmengen bei kleinen Moduln einsetzen. Die Arbeit wächst mit Modulus und Koeffizientenzahl. Ausgeschöpfte Budgets liefern keine Teilmenge als Ergebnis.

- [`PolynomialCongruence.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PolynomialCongruence.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PolynomialCongruence.java | public final class PolynomialCongruence { -->
- [`PolynomialCongruenceTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/PolynomialCongruenceTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/PolynomialCongruenceTest.java | class PolynomialCongruenceTest { -->
- [`PolynomialCongruenceSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/PolynomialCongruenceSdk.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/PolynomialCongruenceSdk.java | public final class PolynomialCongruenceSdk { -->
- [`PolynomialCongruenceSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/modular/PolynomialCongruenceSdkTest.java#L16) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/modular/PolynomialCongruenceSdkTest.java | class PolynomialCongruenceSdkTest { -->

## Quellenbindung der zurückgehaltenen Darstellungsmatrix

- **Hypothese.** Eine geprüfte Bindung an den Versuchsplan und die eingefrorenen Kandidaten verhindert, dass drei bytegleiche Kopien eine fachlich falsch zugeordnete Auswertung bestätigen.
- **Umsetzungsstand.** Der Matrixläufer prüft die Bindung vor der Qualifikation. Der Reproduktionsprüfer gleicht den Plan mit der Präregistrierung und jede Auswertung mit dem eingefrorenen Lauf ab. Der Archivleser prüft die Bindung der sechs eingefrorenen Rangfolgen und ihrer Auswahl an den bestehenden Run-Workspace.
- **Befund.** Im Panel mit 144 Zeilen weist der Reproduktionsprüfer neu gehashte Kopien mit veränderter Formation, einem fremden Arbeitsnachweis oder einem abweichenden Kandidatenausdruck ab. Der Archivleser hat die 224 historischen Workspaces mit 2.688 Kandidaten und 36 leeren Konfigurationen verifiziert. [Reproduktionsprüfung](../target-free-held-out-container-reproduction.md) · [Historisches Archiv und Prüfkommando](prospective-history-20261120/README.md#read-the-archived-runs-from-the-current-checkout)
- **Folgerung.** Den Prüfpfad bei weiteren Vergleichsläufen wiederverwenden. Aus der Quellenbindung folgt eine überprüfbare Zuordnung des Rangbelegs zum Lauf. Ein Vergleich bei vollständig erfasster Gesamtarbeit und der dritte Qualifikationslauf stehen aus.

- [`TargetFreeHeldOutMatrixRunner.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/TargetFreeHeldOutMatrixRunner.java#L44) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/TargetFreeHeldOutMatrixRunner.java | public final class TargetFreeHeldOutMatrixRunner { -->
- [`TargetFreeHeldOutContainerReproductionVerifierTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/TargetFreeHeldOutContainerReproductionVerifierTest.java#L20) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/TargetFreeHeldOutContainerReproductionVerifierTest.java | class TargetFreeHeldOutContainerReproductionVerifierTest { -->
- [`ProspectiveFormationArchive.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/ProspectiveFormationArchive.java#L27) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/ProspectiveFormationArchive.java | public final class ProspectiveFormationArchive { -->
- [`ProspectiveFormationArchiveTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/ProspectiveFormationArchiveTest.java#L27) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/ProspectiveFormationArchiveTest.java | class ProspectiveFormationArchiveTest { -->

## Fehlende Arbeitsmessungen einer zielungebundenen Suche ausweisen

- **Hypothese.** Eine an die vorhandene Ausführung gebundene Projektion kann gemessene Kandidatenwerte und fehlende Produktionsarbeit unterscheiden, ohne die historische Suche oder ihre Belege umzudeuten.
- **Umsetzungsstand.** Der neue Discovery-Leser bindet Run-ID, Ausführung, Eingabe, Plan und Heuristik. Er erhält den vorhandenen Aufruf-/Kandidaten-/Mathematikvektor und verwendet den allgemeinen Core-Messwerttyp für ungemessene Phasen. Die Gesamtabrechnung bleibt leer; Strategie, Budgets und v1-Persistenz bleiben unverändert.
- **Befund.** Die Kandidatengrenze wird im bestehenden Workspace als `maxVisitedExpressions * maxCandidatesPerState` geführt. Der Generator materialisiert Rewrite-Versuche vor der Begrenzung seiner Rückgabe; aus deren Anzahl folgt deshalb keine vollständige Arbeitsmessung. Sieben neue Projektionskontrollen und 14 bestehende Workspace-/Persistenzkontrollen bestehen auf Java 25; die neue Produktions- und Testquelle wird mit `-Xlint:all -Werror` geprüft. [Vertrag und Prüfungen](target-free-work-projection.md)
- **Folgerung.** Die Projektion dient der ehrlichen Zuordnung vorhandener Beobachtungen. Sie begründet weder Gesamtbudget-Parität noch einen Leistungs- oder Vollständigkeitsanspruch für die Forschungsfrage #750.

- [`TargetFreeSearchWorkProjection.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/TargetFreeSearchWorkProjection.java#L18) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/TargetFreeSearchWorkProjection.java | public final class TargetFreeSearchWorkProjection { -->
- [`TargetFreeSearchWorkProjectionTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/TargetFreeSearchWorkProjectionTest.java#L30) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/TargetFreeSearchWorkProjectionTest.java | class TargetFreeSearchWorkProjectionTest { -->

## Wiederholte Teilausdrücke als exakten Rechenplan ausführen

- **Hypothese.** Eine aus dem Quellbaum gewählte gemeinsame Definition spart auf externen Ausdrücken ausgeführte rationale Operationen.
- **Umsetzungsstand.** Der normale Einstieg `ExactSharingRepresentation.prepareArithmetic()` übersetzt die geprüften Vorkommen in Registerverweise. Auswertung und Kontrollverfahren zählen ausgeführte Additionen, Subtraktionen, Multiplikationen und Divisionen.
- **Befund.** Das vorab veröffentlichte Verfahren erfasst alle 70 Programme aus zehn weiteren FPBench-Dateien. Sieben erfüllen die bestehenden Projektionsgrenzen. Bei der TensorFlow-Lite-Varianz über vier Werte sinkt die Zahl der Operationen von 18 auf 14. Eine vollständige gemeinsame Teilausdruckseliminierung benötigt ebenfalls 14. Die sechs übrigen Programme bleiben gleich. Alle 28 rationalen Ausgaben stimmen überein. [Protokoll, Einzelfälle und Reproduktion](external-sharing-v1/results.md)
- **Folgerung.** Die Darstellung gewinnt die im FPCore-Original bereits gebundene Mittelwertberechnung nach der Expansion zurück. Für einen Vorteil gegenüber gewöhnlicher Teilausdruckseliminierung oder durch Lernen auf neuen Familien fehlt weiterhin ein Beleg.

- [`ExactSharingArithmetic.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/ExactSharingArithmetic.java#L16) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/representation/ExactSharingArithmetic.java | public final class ExactSharingArithmetic { -->
- [`ExternalSharingStudyTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/peer/ExternalSharingStudyTest.java#L40) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/peer/ExternalSharingStudyTest.java | class ExternalSharingStudyTest { -->

## Gelernte Brücke zur Faktorisierung

- **Hypothese.** Eine aus zwei Koeffizientenreihen gelernte Brücke spart Sucharbeit in zurückgehaltenen Aufgabenfamilien.
- **Umsetzungsstand.** Formation und gepaarter Transfervergleich im Hauptzweig.
- **Befund.** Im öffentlichen Track D ergaben 53 Matcher-Aufrufe null Anwendungen. Die native Faktorisierung erreichte alle vier positiven Ziele. [Protokoll und Wiederholung](../track-d-public-family-transfer.md) · [Gebundener Lauf](https://github.com/carstenartur/Regelsuche/blob/0d8c6545478cbb8eca50e539124c8118939055aa/research/benchmarks/track-d-public-transfer/transfer-result.json)
- **Folgerung.** Erneut prüfen, sobald eine verallgemeinerte Brücke auf den zurückgehaltenen Fällen überhaupt anwendbar ist und die native Suche dort messbare Arbeit übrig lässt.

- [`PublicFamilyTransferComparison.java`](../../regelsuche-learning/src/main/java/de/regelsuche/mining/PublicFamilyTransferComparison.java#L37) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/mining/PublicFamilyTransferComparison.java | public final class PublicFamilyTransferComparison { -->
- [`PublicFamilyTransferComparisonTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/mining/PublicFamilyTransferComparisonTest.java#L13) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/mining/PublicFamilyTransferComparisonTest.java | class PublicFamilyTransferComparisonTest { -->

## Zusammengesetzte Faktorisierungsregel

- **Hypothese.** Ein geprüftes Faktorisierungsmuster erspart der Suche Zwischenzustände.
- **Umsetzungsstand.** Öffentliche Qualifikation im Hauptzweig.
- **Befund.** Bei einer Regel und zwölf positiven Fällen sanken die insgesamt erkundeten Zustände von 423 auf 32. Alle zwölf Negativkontrollen bestanden. [Protokoll und Reproduktion](../autopilot-controller-comparison-results.md#qualification-after-handoff) · [Versionierte Qualifikation](https://github.com/carstenartur/Regelsuche/blob/7b3827d3ba7bd7eeb720a7b28d892b76738a50e2/research/benchmarks/track-f-stage-allocation/qualification.json.gz)
- **Folgerung.** Als positiven Referenzfall für eingesparte Suchzustände verwenden. Transfer und Gesamtkosten mit weiteren Familien prüfen.

- [`TrackFQualificationComparison.java`](../../regelsuche-release/src/main/java/de/regelsuche/release/TrackFQualificationComparison.java#L19) <!-- strategy-code: regelsuche-release/src/main/java/de/regelsuche/release/TrackFQualificationComparison.java | public final class TrackFQualificationComparison { -->
- [`TrackFQualificationComparisonTest.java`](../../regelsuche-release/src/test/java/de/regelsuche/release/TrackFQualificationComparisonTest.java#L17) <!-- strategy-code: regelsuche-release/src/test/java/de/regelsuche/release/TrackFQualificationComparisonTest.java | class TrackFQualificationComparisonTest { -->

## Gelernte Zwischenform für Faktorisierung

- **Hypothese.** Derselbe gelernte Plan lässt sich auf anders geschriebene univariate Polynome übertragen und spart gegenüber direkter Faktorisierung Arbeit.
- **Umsetzungsstand.** Ausführbarer Versuch im Hauptzweig.
- **Befund.** Der Plan erschloss zwei weitere Eingabeformen. Die Anwendung kostete 3.042 Koeffizientenprüfungen gegenüber 2.535 bei direkter Faktorisierung. Die direkte Variante löste auch den Fall mit ungeradem Linearkoeffizienten. [Versuch, Kosten und Reproduktion](https://github.com/carstenartur/Regelsuche/blob/9e072ef3bb4375f17adb107a340b22bfa328e89e/docs/trace-derived-polynomial-plans.md#übertragung-auf-andere-eingabeformen)
- **Folgerung.** Eine Zwischenform erneut prüfen, wenn sie einen folgenden Suchschritt ersetzt oder eine direkt unerreichbare Lösung erschließt.
- [`TracePlanTransferTest.java` im Versuchsstand](https://github.com/carstenartur/Regelsuche/blob/9e072ef3bb4375f17adb107a340b22bfa328e89e/regelsuche-learning/src/test/java/de/regelsuche/evolution/TracePlanTransferTest.java)

Lerner und Strategieauswahl im aktuellen Checkout

- [`ExactFinitePolynomialTraceLearner.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/ExactFinitePolynomialTraceLearner.java#L36) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/ExactFinitePolynomialTraceLearner.java | public final class ExactFinitePolynomialTraceLearner { -->
- [`FinitePolynomialStrategySearch.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/FinitePolynomialStrategySearch.java#L35) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/FinitePolynomialStrategySearch.java | public final class FinitePolynomialStrategySearch { -->

## Gemeinsame Teilableitungen aus verschiedenen Aufgaben lernen

- **Hypothese.** Zwei gelöste Aufgaben mit unterschiedlichen Gesamtumformungen können dieselbe lokale mehrschrittige Ableitung enthalten. Ihre Verallgemeinerung kann in einem weiteren Kontext Sucharbeit ersparen.
- **Umsetzungsstand.** `CumulativeTaskKnowledge.learnLocalBatch` untersucht in den unabhängig geprüften Lösungswegen echte Mehrschrittabschnitte. Ändert ein Schritt nur einen Operanden, kann die Suche die Änderungen in diesem Teilbaum getrennt verfolgen. Ein Schritt am gemeinsamen Vorfahren beendet den lokalen Abschnitt. Herkunftsbelege binden Elternmodell, Trainingsquelle, Ergebnis, Regelabfolge, Position und ursprüngliche Schrittindizes. Budgetierte Bildung, symbolische Identitätsprüfung, Validierung und erneute Prüfung im Empfänger verwenden denselben Aufgabenlöser wie der Vergleich mit vollständigen Endpunkten.
- **Befund.** Im vorab festgelegten öffentlichen Vergleich erzeugt die lokale Formation drei geprüfte Schemata, die Endpunktformation keines. Auf zwölf von 24 neuen Aufgaben wurde das vollständige Kompensationsschema 16-mal angewendet. Gegen denselben Solver mit abgeschalteten Schema-Anbietern spart die Suche auf diesen zwölf Aufgaben 196 Einheiten und benötigt auf den übrigen zwölf 1.128 zusätzliche. Beide Arme lösen 16 Aufgaben. [Familien, Ablation und reproduzierte Ergebnisse](local-trace-transfer-v1/results.md)
- **Folgerung.** Die Suche kann einen in mehreren Trainingstraces vorkommenden Teilbeweis in neuen Kontexten ausführen. Auf diesem Panel überwiegt der zusätzliche Suchaufwand für vergebliche Prüfungen; Erwerb und Wiederherstellung erhöhen die Gesamtarbeit weiter.

- [`TaskSubpathMiner.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskSubpathMiner.java#L12) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskSubpathMiner.java | final class TaskSubpathMiner { -->
- [`TaskSubpathLearningTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskSubpathLearningTest.java#L13) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskSubpathLearningTest.java | class TaskSubpathLearningTest { -->

## Gelernte Regeln vor der Anwendung auswählen

- **Hypothese.** Die Struktur einer gelernten Regel kann vergebliche Anwendungsversuche ausschließen. Fehlt ein für alle gelernten Regeln erforderlicher Operator und kann keine primitive Regel ihn neu einführen, kann die gesamte Aufgabe den primitiven Suchpfad verwenden.
- **Umsetzungsstand.** Die Vorauswahl bereitet Wurzel- und Kindformen sowie Mindestgrößen aus den geprüften Mustern vor. Sie untersucht jeden neuen Suchzustand und teilt bereits geprüfte Größen innerhalb derselben Anfrage. Die optionale Erreichbarkeitsprüfung wertet das konkrete primitive Inventar aus. Beweisprüfung und abschließende Wiederholung jedes gewählten Lernschritts bleiben unabhängig.
- **Befund.** Auf dem bereits bekannten Panel löst die Variante mit Erreichbarkeitsprüfung 16 von 24 Aufgaben und verwendet 16 belegte Lernschritte auf zwölf Aufgaben. Die Abfragearbeit sinkt von 6.656 auf 5.668 Einheiten. Das sind 496 weniger als bei derselben Vorbereitung mit entfernten gelernten Anbietern und 56 weniger als bei der historischen Ablation. Die primitive Standardsuche benötigt 4.540. [Vergleich auf den eingefrorenen Aufgaben](local-trace-transfer-v1/selection/README.md)
- **Folgerung.** Die neue Auswahl spart auf dem gesamten Panel Abfragearbeit. Mit Erwerb, Laden und Vorbereitung kostet ein Durchgang 21.303 Einheiten gegenüber 20.665 bei der historischen Ablation. Für denselben vorbereiteten Modellstand und dieselbe Aufgabenmischung decken rechnerisch 13 Durchgänge die zusätzlichen 694 Vorbereitungseinheiten. Die Übertragung auf andere Aufgabenmischungen bleibt offen.

- [`CheckedSchemaMatcherPlan.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/CheckedSchemaMatcherPlan.java#L36) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/CheckedSchemaMatcherPlan.java | public final class CheckedSchemaMatcherPlan implements RetainedGraph.View { -->
- [`PrimitiveSchemaReachability.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/PrimitiveSchemaReachability.java#L15) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/PrimitiveSchemaReachability.java | final class PrimitiveSchemaReachability { -->
- [`CheckedSchemaSelectionDifferentialTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/CheckedSchemaSelectionDifferentialTest.java#L34) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/CheckedSchemaSelectionDifferentialTest.java | class CheckedSchemaSelectionDifferentialTest { -->

## Distributive Teilableitungen bei gleicher Budgetgrenze

- **Hypothese.** Eine aus zwei Trainingsaufgaben gelernte Folge aus Ausklammern und Kürzen löst neue Aufgaben auch unter einem Arbeitsbudget, bei dem sowohl die primitive Standardsuche als auch derselbe vorbereitete Solver ohne gelernte Anbieter scheitern.
- **Umsetzungsstand.** Aufgabenfamilien, Zielgrößen, Vergleichsarme und 16 Budgetstufen wurden vor dem Training veröffentlicht. Sieben geprüfte Schemata wurden vor dem Test eingefroren. Zwei JVM-Läufe mit umgekehrter Armreihenfolge reproduzierten alle 1.224 Beobachtungen. [Versuchsplan](prospective-distributive-coverage/protocol.md)
- **Befund.** Auf vier parallelen Aufgaben sank die Abfragearbeit von jeweils 636 auf 543 Einheiten, auf vier verschachtelten von 584 auf 552. Bei den vorab gewählten Budgets löste das Modell 200 von 384 Aufgaben-Budget-Paaren, die primitive Suche 220 und die Anbieterkontrolle 208. Bei hohem Budget lösten alle drei dieselben 20 von 24 Aufgaben. [Budgetkurve, Zeugen und Familienvergleich](prospective-distributive-coverage/README.md)
- **Folgerung.** Der kürzere Beweis erspart auf zwei Familien Arbeit. Im Gesamtvergleich überwogen die Verluste beim Normalisieren und bei Aufgaben, deren gewählter Beweis ausschließlich primitive Regeln nutzt. Erwerb, Laden und Vorbereitung kosteten weitere 12.805 Einheiten.

- **Entwicklungsnachlauf.** Ein zusätzlicher bezahlter Operatorvergleich bei einem Enkelknoten ließ alle Budgetentscheidungen gleich und erhöhte die Arbeit auf dem Referenzpanel um 532 Einheiten zuzüglich 441 für die Vorbereitung. [Paarwerte und getrennte Kosten für Dispatch und Zeugen](prospective-distributive-coverage/dispatch-followup/README.md)

- [`DistributiveCoverageStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/DistributiveCoverageStudyTest.java#L21) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/DistributiveCoverageStudyTest.java | class DistributiveCoverageStudyTest { -->

## Gelernte Bindungen bei beiden Prüfungen aus der Quelle rekonstruieren

- **Hypothese.** Ein Prüfer kann jede Substitution aus dem Quellausdruck erneut bestimmen und den vollständig rekonstruierten Beleg mit dem eingereichten Beleg vergleichen. Das spart das zweite Dekodieren der Substitutionsbäume. Geprüft wird, ob damit bei gleichem Gesamtetat mehr unbekannte Aufgaben lösbar werden.
- **Umsetzungsstand.** Der optionale Modus `REGENERATED_WITNESS_WITH_ROUTING` verwendet das eingefrorene Modell. Die Suche prüft jeden übernommenen Lernschritt und wiederholt die Prüfung am Ende unabhängig. Die ursprünglichen Modi bleiben reproduzierbar.
- **Befund.** In der prospektiven Horner-Studie lösten bei 131.072 kumulativen Arbeitseinheiten die primitive Suche, der frühere und der neue Lernsolver je 128 Aufgaben, die Variante mit entfernten Lernregeln 126. Die neue Prüfung senkte den vollständigen Aufwand des Lernsolvers von 113.745 auf 111.952. Die primitive Suche benötigte 102.567. Die beiden umgekehrten JVM-Läufe reproduzierten alle 512 Aufgabenbeobachtungen. [Protokoll, Vergleich und Rohdaten](prospective-horner-transfer/README.md)
- **Folgerung.** Für diese Aufgaben spart das vorbereitete Modell 3.443 Arbeitseinheiten gegenüber der primitiven Suche. Der anfängliche Erwerbs- und Vorbereitungsaufwand von 12.828 Einheiten ist nach 128 Aufgaben noch nicht gedeckt.
- **Vorab festgelegter Folgeversuch.** Auf 1.024 neuen Horner- und Skalarproduktaufgaben erreichte der neue Lernsolver bei 524.288 Gesamteinheiten 646 Lösungen, die primitive Suche 642, der frühere Lernsolver 635 und der neue Solver ohne Lernregeln 541. Der vollständige Durchlauf kostete 823.252 gegenüber 834.410 Einheiten primitiv. Alle vier Arme lösten am Ende alle Aufgaben. Der Vorteil von 1,34 Prozent gilt für diesen synthetischen Aufgabenstrom einschließlich Erwerb, Vorbereitung, Suche und unabhängiger Prüfungen. [Protokoll, Rohdaten und unabhängige Prüfung](prospective-amortization/README.md)

- [`HornerTransferStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/HornerTransferStudyTest.java#L34) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/HornerTransferStudyTest.java | class HornerTransferStudyTest { -->

## Geprüfte Knotenzahlen für das Suchziel wiederverwenden

- **Hypothese.** Ein während der Suche bereits geprüfter, unveränderlicher Ausdruck kann seine Knotenzahl an die Zielbewertung derselben Aufgabe weitergeben. Der Versuch prüft, ob dadurch insgesamt mehr Aufgaben gelöst werden und ob die sieben gelernten Regeln auf Summen benachbarter Rechteckflächen übertragen werden.
- **Umsetzungsstand.** Der optionale Modus `DOMAIN_RECEIPTS_WITH_ROUTING` verwendet bei identischem Ausdruck die bezahlte Knotenzahl. Eine erfolglose Abfrage bezahlt zusätzlich die gewöhnliche Zählung. Die beiden mathematischen Prüfungen bleiben aktiv.
- **Befund.** Auf dem bekannten Horner-/Skalarproduktstrom löste der neue Modus 708 Aufgaben, die bisherige Lernsuche 646, die primitive Suche 642 und derselbe neue Modus ohne Lernregeln 699. Auf der prospektiven dritten Familie lagen die entsprechenden Zahlen bei 678, 615, 1.024 und 959. Der unabhängige Prüfer bestätigte 5.120 Ergebniszeilen. [Versuchsplan, Rohdaten und Reproduktion](prospective-interval-transfer/README.md)
- **Folgerung.** Die gemeinsame Knotenzählung spart Arbeit. Bei den Rechtecksummen gelangten ausschließlich primitive Faktorisierungsschritte in die Beweise. Dort kostete das Bereithalten der Lernregeln im optimierten Solver 109.568 zusätzliche Einheiten.

- [`TypedLearnedMoveInventory.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/TypedLearnedMoveInventory.java#L142) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/TypedLearnedMoveInventory.java | public CheckedSchemaTaskSolver newTaskSolverWithDomainReceipts(CheckedLearnedSchemaModel model) { -->
- [`IntervalTransferStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/IntervalTransferStudyTest.java#L25) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/IntervalTransferStudyTest.java | class IntervalTransferStudyTest { -->

## Aus eigenen Beweisen lernen, welche Taktik sich im nächsten Suchzustand lohnt

- **Hypothese.** Eine Suche kann aus selbst gefundenen Beweisen wiederverwendbare Schritte gewinnen, ihre Kosten an anderen Fällen messen und pro Zwischenzustand eine geeignete Regel wählen. Wenn eine Regel trifft, könnte ein günstigerer unabhängiger Prüfer die eingesparte Suche stärker ins Gewicht fallen lassen.
- **Umsetzungsstand.** Der Versuch vergleicht die zustandsabhängige Taktikwahl und die unabhängige Prüfung konkreter Substitutionen mit der primitiven Suche, den historischen Verfahren und Kontrollen derselben frischen Regelbibliothek. [Vorab festgelegte Familien, Kontrollen und Abnahmekriterien](prospective-tactic-transfer/protocol.md)
- **Befund.** Mit den bisherigen sieben Schemata erhöhte der neue Prüfer die Zahl der rechtzeitigen Lösungen auf dem öffentlichen Entwicklungsstrom von 708 auf 720. Nach Abschalten der Vorschläge bei identischem Startaufwand wurden 698 Fälle rechtzeitig gelöst. Die aktiven Lernregeln sparten 21.948 Einheiten. Die neue Auswahl mit demselben Modell erreichte 510. Auf zwei zurückgehaltenen Familien lag die frisch trainierte Auswahl mit 256 und 192 hinter der primitiven Suche mit 352 und 320. Keiner der neuen Belege enthielt eine der sechs frisch erlernten Taktiken. [Kontrollen, Kosten und Ablation](prospective-tactic-transfer/README.md)
- **Folgerung.** Die Prüfung gemeinsamen Kontexts spart bei tieferen Beweisschritten Arbeit. Vor einer Standardaktivierung der Taktikwahl müssen auch die Kosten eines erfolglosen Regelversuchs durch eingesparte primitive Suche gedeckt sein. Den nächsten Transfertest auf neuen Familien durchführen.

- [`LearnedTacticPolicy.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/LearnedTacticPolicy.java#L17) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/LearnedTacticPolicy.java | public final class LearnedTacticPolicy implements RetainedGraph.View { -->
- [`CheckedSubstitutionReplay.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/CheckedSubstitutionReplay.java#L14) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/CheckedSubstitutionReplay.java | final class CheckedSubstitutionReplay { -->
- [`PairedTacticStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/PairedTacticStudyTest.java#L30) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/PairedTacticStudyTest.java | class PairedTacticStudyTest { -->

## Bewährte Regeln behalten und Suchaufwand vor der Anwendung vergleichen

- **Hypothese.** Frühere und neu erworbene, separat geprüfte Schemata ergänzen sich. Eine auf gemessene Kosten und Erfolge trainierte Auswahl könnte zu teure Regelversuche vermeiden.
- **Umsetzungsstand.** Unabhängig geprüfte Bibliotheken lassen sich zusammenführen. Der Versuch nutzt zusätzlich primitive Beweise früherer Aufgaben als Unterricht. Er erfasst erfolglose Versuche, den Erwerb und jede Entscheidung zwischen Lernregeln und primitiver Suche. [Vorab festgelegte Familien und Kontrollen](prospective-retained-tactics/protocol.md)
- **Befund.** Die 14 aus sechs früheren primitiven Beweisen erworbenen Regeln blieben bei engerer Tiefenprüfung bytegleich. Ihr Erwerb kostete 75.408 statt 129.515 Einheiten. Im unabhängigen Test mit 512 Stufenprodukten und 512 Flächendeterminanten löste der Lernsolver 379 und 480 Fälle. Die besten registrierten Kontrollen erreichten 384 und 480. In beiden Familien unterblieb jeder Versuch mit dem Regelmatcher. Die allein verfügbare gemeinsame Knotenzählung steigerte die primitive Abdeckung von 352 auf 384 und von 448 auf 480. [Messung, Belegpfade und Einzelablation](prospective-retained-tactics/README.md)
- **Folgerung.** Die günstigere native Zählung und das am Referenzbeweis begrenzte Erwerbsbudget sind unabhängig verwendbar. Für zukünftigen Lerntransfer muss die Prüfung eines eventuell nützlichen Teilbaums in neuer Umgebung ihren eigenen Preis gegenüber der optimierten primitiven Suche rechtfertigen.

- [`CostAwareTacticRouter.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/CostAwareTacticRouter.java#L27) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/CostAwareTacticRouter.java | public final class CostAwareTacticRouter { -->
- [`CheckedLearnedSchemaModel.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/CheckedLearnedSchemaModel.java#L410) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/CheckedLearnedSchemaModel.java | public Retention retainWith(CheckedLearnedSchemaModel additional) { -->
- [`RetainedTacticStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/RetainedTacticStudyTest.java#L31) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/RetainedTacticStudyTest.java | class RetainedTacticStudyTest { -->

## Gelernte Regeln unter neuen äußeren Operationen wiederfinden

- **Hypothese.** Eine früher bewiesene Regel kann auch einen Teil eines neuen Ausdrucks vereinfachen. Der Nutzen hängt davon ab, ob ihre Auswahl und Prüfung weniger Aufwand kosten als die eingesparte Suche.
- **Umsetzungsstand.** Der optionale lokale Suchpfad indiziert die äußeren Operationen der gelernten Muster, prüft die Bindungen am Teilbaum und lässt jede benutzte Regel im vollständigen Beweis erneut prüfen. Ein zweiter Lernpfad zählt in früher gelösten Aufgaben die Nachfolger jeder primitiven Regel und versucht häufige Nachfolger zuerst. Die primitive Vergleichssuche kann bezahlte Größen unveränderter Kinder innerhalb einer Aufgabe weiterverwenden. Der prospektive Versuch belastet auch fehlgeschlagene Versuche und den Erwerb der Modelle. [Protokoll](prospective-local-tactics/protocol.md) · [Zusätzliche Kontrollen](prospective-local-tactics/supplements.md)
- **Befund.** Der frühere Lernsolver ließ die Regelprüfung auf allen 1.024 Stufenprodukten und Determinanten aus. Im neuen Regressionstest vereinfacht eine aus Trainingsbeweisen erworbene Regel einen Teilbaum unter einer äußeren Multiplikation. Die Entfernung dieser Regel verhindert die Lösung im selben eingeschränkten Budget. Auf dem bekannten gemischten Strom erreichte die gelernte Reihenfolge 1.011 von 1.024 Lösungen bis zur Frist. Die gleiche gierige Suche ohne Training erreichte 965, die primitive Verzweigung mit Teilbaumzählung 931.
- **Prospektiver Befund.** Auf 256 neuen quadrierten Residuen lösten der lokale Lernsolver und die gelernte Reihenfolge jeweils 208 Fälle. Die bisherige primitive Suche erreichte 224. Der lokale Solver ließ keine gelernte Regel zu. In 16 Fällen kostete derselbe vollständige Beweis 262 statt 256 Einheiten. [Vergleich, Einzelbelege und Reproduktion](prospective-local-tactics/README.md)
- **Folgerung.** Die Reihenfolge lohnt sich auf dem bekannten gemischten Strom ab der 345. Aufgabe dauerhaft. Auf den neuen Residuen reicht die eingesparte Sucharbeit nicht für den Erwerb. Beide Lernpfade bleiben optional.

- [`LocalTacticSearch.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/LocalTacticSearch.java#L28) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/LocalTacticSearch.java | public final class LocalTacticSearch { -->
- [`SubtreeNodeCounts.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/SubtreeNodeCounts.java#L14) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/SubtreeNodeCounts.java | final class SubtreeNodeCounts implements TypedSourceOnlySearch.Objective { -->
- [`LocalTacticStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/LocalTacticStudyTest.java#L27) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/LocalTacticStudyTest.java | class LocalTacticStudyTest { -->
- [`LearnedPrimitiveOrdering.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/LearnedPrimitiveOrdering.java#L24) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/LearnedPrimitiveOrdering.java | public final class LearnedPrimitiveOrdering { -->
- [`LocalTacticSearchTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/LocalTacticSearchTest.java#L15) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/LocalTacticSearchTest.java | class LocalTacticSearchTest { -->
- [`PrimitiveOrderingStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/PrimitiveOrderingStudyTest.java#L26) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/PrimitiveOrderingStudyTest.java | class PrimitiveOrderingStudyTest { -->

## Gelernte primitive Reihenfolge ohne Verlust weiterer Suchwege

- **Hypothese.** Eine aus früheren Beweisen gelernte Reihenfolge kann den ersten Versuch führen, ohne andere Regeln und Fundstellen auszuschließen, die ein neuer Auftrag benötigt.
- **Umsetzungsstand.** `LearnedPrimitiveOrdering.exploring()` erstellt zusätzlich bezahlte Rangtabellen für die bestehende typisierte Suchwarteschlange. Der gemeinsame Picker erhält alle primitiven Provider und deren begrenzte Kandidaten-Batches. Quellenbindung, konservative Pfadidentität, Arbeitsgrenzen und unabhängiges abschließendes Replay bleiben erhalten; die bisherige Greedy-Suche bleibt unverändert.
- **Befund.** Zwei explizite Algebra-Kontrollen erreichen bei Tiefe zwei mit einer später gereihten Regel beziehungsweise einer späteren Fundstelle den exakt geprüften Ausdruck null. Die jeweilige Greedy-Kontrolle erreicht das Ziel innerhalb dieser Tiefe nicht. Negative Ausdrücke, Budgetkanten einschließlich Replay, Unterbrechungen und unveränderte Greedy-Ergebnisse sind geprüft. [API, Kosten und Reproduktion](ranked-primitive-exploration.md)
- **Folgerung.** Zusätzliche Wege sind als optionaler Suchmodus verfügbar. Ein Vorteil durch Lernen oder bei Gesamtkosten folgt aus den Regressionen nicht; er benötigt einen Vergleich mit derselben explorierenden Suche ohne Training. Frühere prospektive Studien bleiben unverändert.

- [`RankedPrimitiveSearch.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/RankedPrimitiveSearch.java#L27) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/RankedPrimitiveSearch.java | public final class RankedPrimitiveSearch { -->
- [`RankedPrimitiveSearchTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/RankedPrimitiveSearchTest.java#L20) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/RankedPrimitiveSearchTest.java | class RankedPrimitiveSearchTest { -->

## Aus Sucherfolgen und Fehlschlägen das Verfahren wählen

- **Hypothese.** Frühere Suchversuche können zeigen, wann verzweigte primitive Suche verlässlichere Beweise findet und wann die aus früheren Beweisen gelernte Regelreihenfolge Aufwand spart.
- **Umsetzungsstand.** Der optionale Selektor probiert beide Verfahren auf Kalibrieraufgaben aus. Er lernt einen kleinen Entscheidungsbaum aus Arbeitsbudget und Operatoren am Anfang des Ausdrucks. Erzwungene Verfahren bezahlen dieselbe Auswahl. Eine Zusatzvariante erzeugt knappere Arbeitsbudgets aus tatsächlich bezahlten Beweisen. Native Zustandsbewertung und Zielprüfung können eine unmittelbar zuvor bezahlte Knotenzahl weitergeben. [Vorab festgelegter Versuch](prospective-method-selection/protocol.md) · [Zusatzvergleiche](prospective-method-selection/supplements.md)
- **Befund.** Unter den 32 ursprünglichen Kalibrierpaaren gab es 23 gemeinsame Erfolge, zwei ausschließliche Erfolge der gelernten Reihenfolge und sieben gemeinsame Fehlschläge. Der Hauptselektor wählte daraufhin durchgehend die gelernte Reihenfolge. Acht selbst erzeugte Budgetproben ergaben auch einen ausschließlichen nativen Erfolg.
- **Prospektiver Befund.** Die Wahl aus den ohnehin erworbenen Beweisen benötigt beim Training und Laden 409 zusätzliche Einheiten. Sie erreicht auf MIXED/E 1.003/224 und auf dem neuen F-Strom 341 von 512. Die feste gelernte Reihenfolge erreicht 1.011/208 und 352. Alle elf allein durch die Reihenfolge gewonnenen F-Fälle sind unabhängig geprüft. Der registrierte Selektor entspricht auf F der erzwungenen Reihenfolge und kostet 43.580 Einheiten mehr. [Vergleich, F/39 und Rohdaten](prospective-method-selection/README.md)
- **Folgerung.** Auf den bisherigen Strömen kann eine günstige Auswahl bekannte Stärken kombinieren. Auf F erreicht selbst die nachträgliche ideale Wahl zwischen den beiden beobachteten Verläufen höchstens 352. Weitere Lösungen brauchen zusätzliche Suchverläufe innerhalb desselben Budgets.

- [`PrimitiveMethodSelector.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/PrimitiveMethodSelector.java#L19) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/PrimitiveMethodSelector.java | public final class PrimitiveMethodSelector { -->
- [`SharedNodeCountReceipt.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/SharedNodeCountReceipt.java#L9) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/SharedNodeCountReceipt.java | final class SharedNodeCountReceipt implements TypedSourceOnlySearch.Objective { -->
- [`PrimitiveMethodStudyTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/PrimitiveMethodStudyTest.java#L29) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/PrimitiveMethodStudyTest.java | class PrimitiveMethodStudyTest { -->
- [`PrimitiveMethodSelectorTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/PrimitiveMethodSelectorTest.java#L13) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/PrimitiveMethodSelectorTest.java | class PrimitiveMethodSelectorTest { -->
- [`ProofSupportedOrdering.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/ProofSupportedOrdering.java#L24) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/ProofSupportedOrdering.java | public final class ProofSupportedOrdering { -->
- [`ProofSupportedOrderingTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/ProofSupportedOrderingTest.java#L13) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/ProofSupportedOrderingTest.java | class ProofSupportedOrderingTest { -->

## Vorbereitetes Aufgabenwissen über mehrere Anfragen

- **Hypothese.** Vorbereitetes und geprüftes Wissen reduziert Wiederherstellungs- und Prüfarbeit und amortisiert eine neue Wissensgeneration.
- **Umsetzungsstand.** Persistenz, Sitzungen und Vergleich im Hauptzweig.
- **Befund.** Vorbereitete Wiederverwendung vermeidet erneute Vorbereitung gegenüber wiederholtem Laden. Gegenüber der schon persistenten Sitzung blieb der Gesamtkostenvorteil im gemischten Versuch unbelegt. [Lebenszyklusvergleich und Reproduktion](knowledge-lifecycle-improvement-2026-11-07.md#complete-observed-costs)
- **Folgerung.** Die Wissensübernahme nach der gemessenen Aufgabenmischung und gegen die persistente Sitzung bewerten.

- [`TaskKnowledgeSession.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskKnowledgeSession.java#L9) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskKnowledgeSession.java | public final class TaskKnowledgeSession implements AutoCloseable { -->

- [`TaskKnowledgeSelfImprover.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskKnowledgeSelfImprover.java#L17) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskKnowledgeSelfImprover.java | public final class TaskKnowledgeSelfImprover { -->
- [`TaskKnowledgeSelfImproverTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskKnowledgeSelfImproverTest.java#L7) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskKnowledgeSelfImproverTest.java | class TaskKnowledgeSelfImproverTest { -->

## Geprüfte Pfadkandidaten für wiederholte Aufgaben

- **Hypothese.** Bei exakt wiederholten Aufgaben derselben unveränderlichen Wissensgeneration kann ein begrenzter Pfadkandidat erneute Vorschlagsarbeit vermeiden; Prüfung, Final-Replay und Gesamtaufwand bleiben bezahlt.
- **Umsetzungsstand.** Die optionale `TaskKnowledgeQuerySession` bindet Quelle, Annahmen, Built-in-Ziel, alle Budgetdimensionen und Strategie. Erst eine zweite erfolgreiche Beobachtung erlaubt volle Pfadaufnahme; spätere Treffer werden vom bestehenden Verifier und im Final-Replay neu geprüft. Beobachtungen und Pfade teilen dieselben LRU- und Zeichengrenzen.
- **Befund.** Der erste öffentliche Entwicklungsversuch sparte 3,87 % volle logische Arbeit bei Wiederholung, verursachte aber 56,21 % Zusatzarbeit bei neuen Quellen. Die darauf entwickelte V2 erreicht −3,33 % bei Wiederholung, +0,22 % beim Kaltstart und +0,65 % bei neuen Quellen. Je Version wurden 1.584 Ergebnisse und 5.742 Beweiskanten unabhängig exakt geprüft. V2 spart in keinem der drei Wiederholungspaare gleichzeitig Wandzeit und CPU. [Protokolle, negative Ergebnisse und Reproduktion](task-query-reuse-2026-11-24/README.md)
- **Folgerung.** Als optionalen Pfad für beobachtete Wiederholungen verwenden. Die Messung begründet keine allgemeine Aktivierung, keinen bestätigten Laufzeit-Payback und keinen Lerntransfer. Der bisherige gemischte Adoptionsbefund bleibt unverändert negativ.

Eine optionale Sitzung kann primitive Pfade bei bijektiver Variablenumbenennung übertragen und neu prüfen. Bei jeweils 80 Anfragen spart der Pfad einschließlich Formerkennung und Nachprüfung 12,3 % logische Arbeit auf Wiederholungen und 1,2 % auf gemischten Anfragen. Neun Treffer verwenden eine zuvor ungesehene Quelle. Die mediane CPU-Zeit des gemischten Laufs steigt von 180 auf 220 ms. [Messung auf wiederholten und gemischten Anfragen](variable-renaming-query-path.md)

- [`TaskKnowledgeVariableRenamingBenchmarkTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskKnowledgeVariableRenamingBenchmarkTest.java#L17) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskKnowledgeVariableRenamingBenchmarkTest.java | class TaskKnowledgeVariableRenamingBenchmarkTest { -->
- [`TaskKnowledgeQuerySession.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskKnowledgeQuerySession.java#L22) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/TaskKnowledgeQuerySession.java | public final class TaskKnowledgeQuerySession implements AutoCloseable { -->
- [`TaskKnowledgeQuerySessionTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskKnowledgeQuerySessionTest.java#L17) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/TaskKnowledgeQuerySessionTest.java | class TaskKnowledgeQuerySessionTest { -->

## Automatische Wahl bewiesener Rekurrenzgesetze

- **Hypothese.** Der bestehende Wissenskatalog kann einen passenden Beweis für neue Übergänge wählen und gegenüber der direkten Suche Arbeit sparen.
- **Umsetzungsstand.** Automatische Auswahl, exakte Prüfung von Verschiebung oder Vorzeichenwechsel und Neuprüfung beim Laden sind in der regulären Wissenssitzung verfügbar.
- **Befund.** Bei 80 Anfragen werden alle 48 passenden Gesetze übertragen. Einschließlich Erwerb, Laden und Fehlversuchen sinkt der Aufwand von 70.336 auf 39.774 Einheiten. Bei fünf Anfragen übersteigen die Gesamtkosten die direkte Suche. [Vergleich und Reproduktion](recurrence-proof-selection.md)
- **Folgerung.** Die beobachtete Mischung und die Anzahl nachfolgender Anfragen bestimmen, wann sich die Aufbereitung lohnt.

- [`RecurrenceKnowledge.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/RecurrenceKnowledge.java#L19) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/RecurrenceKnowledge.java | public final class RecurrenceKnowledge { -->
- [`RecurrenceProofSelectionComparisonTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/RecurrenceProofSelectionComparisonTest.java#L31) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/RecurrenceProofSelectionComparisonTest.java | class RecurrenceProofSelectionComparisonTest { -->

## Inkrementelle Zustände für Zählerbeobachter

- **Hypothese.** Beobachtungen und erlaubte Änderungen reichen aus, um einen kleineren endlichen Zustand herzuleiten.
- **Umsetzungsstand.** Syntaxgebundene Ableitung, unabhängiger Prüfer und Tests im Hauptzweig.
- **Befund.** Die kürzeste Periode liefert für begrenzte Zähler mit Einfügungen und Löschungen die minimale Zahl der Tabellenzustände. Die dokumentierte Minimalität bezieht sich auf den Tabellenzustand und legale Änderungen. [Herleitung, Grenzen und Reproduktion](../derived-incremental-counter-states.md)
- **Folgerung.** Als Referenz verwenden, wenn eine Strategie Zustände aus Beobachtung und Änderungsgesetz ableitet.

- [`CounterStateSynthesis.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/incremental/CounterStateSynthesis.java#L13) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/incremental/CounterStateSynthesis.java | public final class CounterStateSynthesis { -->
- [`CounterStateSynthesisTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/incremental/CounterStateSynthesisTest.java#L9) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/incremental/CounterStateSynthesisTest.java | class CounterStateSynthesisTest { -->

## Budget und Vorkommensgrenze beim Rechenplantransport

- **Hypothese.** Der vorhandene DAG-Resolver und die Trace-Sammlung können dasselbe Arbeitskonto wie die Suche verwenden, ohne einen zweiten Transport oder eine neue Ressourcenannahme einzuführen.
- **Umsetzungsstand.** Die öffentlichen Transport- und synthetischen Trace-Einstiege akzeptieren einen gemeinsamen Callback. Die Trace-Grenze wird zusätzlich direkt vor dem Einfügen geprüft. [Vertrag und Reproduktion](computation-transport-budget.md)
- **Befund.** Die Regressionen halten unveränderte Ergebnisse und Arbeitszahlen fest, stoppen vor dem Aufbau einer unbezahlten Ausgabehülle und trennen genau 10.000 erlaubte Operationen von 10.080 Vorkommen eines gemeinsamen DAG. Callback-Ausnahmen bleiben bei Resolution und Vorkommensbesuchen sichtbar.
- **Folgerung.** Ein Consumer kann Transport, Suche und Replay aus demselben begrenzten Konto bezahlen. DAG-Memoisierung allein begrenzt keine expandierte Auswertungsspur; Java-Quelladapter liefern weiterhin die tatsächlichen Statement-Vorkommen.

- [`JointComputationPlan.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/program/JointComputationPlan.java#L10) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/program/JointComputationPlan.java | public final class JointComputationPlan { -->
- [`SourceEvaluationTrace.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/SourceEvaluationTrace.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/SourceEvaluationTrace.java | public record SourceEvaluationTrace(List<Occurrence> occurrences) { -->
- [`JointComputationPlanTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/program/JointComputationPlanTest.java#L10) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/program/JointComputationPlanTest.java | class JointComputationPlanTest { -->
- [`SourceTraceSharingTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/SourceTraceSharingTest.java#L18) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/SourceTraceSharingTest.java | class SourceTraceSharingTest { -->

## Berechnete kleine Binärkörper ohne geheime Tabellenindizes

- **Hypothese.** Für eine Polynombasis lassen sich Quadrierungen als lineare Bitabbildung und die feste Inversionspotenz als geprüfte Additionskette ausführen. Derselbe Beleg soll mehrere Reduktionspolynome und Codebasen abdecken.
- **Umsetzungsstand.** `BinaryFieldArithmetic` liefert budgetierte Pläne für Grade zwei bis acht. Der unabhängige Prüfer bindet das Modulpolynom, prüft dessen Irreduzibilität, vergleicht jede Ausgabe der vorgeschlagenen Quadratabbildung mit einer separaten Polynomfaltung und delegiert die Exponentenprüfung an den vorhandenen `FixedPowerVerifier`. Das SDK delegiert ohne weitere Rechenregeln. [Vertrag und Reproduktion](primitive-binary-fields.md)
- **Befund.** Die Maven-Kontrollen akzeptieren genau die 30 irreduziblen Polynome vom Grad acht. Für `0x11b`, `0x11d` und `0x187` stimmen alle 65.536 Produkte und sämtliche Quadrate und Inversionspotenzen mit unabhängigen Referenzen überein. Die Potenz 254 benötigt sieben Quadrate und vier allgemeine Produkte; null bleibt null. Quellenwechsel, manipulierte Spalten und Exponenten, zu kleine Budgets und Abbruch liefern keinen geprüften Plan.
- **Folgerung.** Ein Quelladapter muss die tatsächliche Bitbreite, Reduktionsschleife, unveränderliche Polynomwahl und geschlossene Aufrufbindung nachweisen. Planpositionen und Polynome dürfen die Ablaufwahl bestimmen; geheime Operanden dürfen keine Nachschlageadresse oder zusätzliche Verzweigung wählen. Die Operationszahl ist keine Laufzeitmessung.

- [`BinaryFieldArithmetic.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/BinaryFieldArithmetic.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/BinaryFieldArithmetic.java | public final class BinaryFieldArithmetic { -->
- [`BinaryFieldArithmeticTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/BinaryFieldArithmeticTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/BinaryFieldArithmeticTest.java | class BinaryFieldArithmeticTest { -->

### Typisierte Feldoperationen im gewöhnlichen Computation-Einstieg

- **Hypothese.** Explizite Körperidentität erlaubt, dieselben geprüften Potenz- und Packkerne innerhalb der allgemeinen reinen Plansuche auszuwählen, ohne Java-Ganzzahlen implizit als Feldelemente umzudeuten.
- **Umsetzungsstand.** Der normale `ComputationOptimizer` gewinnt Alternativen über `JavaCandidateGenerator`, `FixedPowerOptimizer` und `BinaryFieldPacking`. `JointPlanSearch` behält das Original; der unabhängige `SemanticChecker` prüft die tatsächlichen Ausdrücke einschließlich Polynom, Darstellung, Quadratspalten und Laneprojektionen. [Vertrag und Reproduktion](computation-binary-fields.md)
- **Befund.** Tests über `optimize`, `verify` und `reverify` vergleichen fünf Körper, mehrere Ausgaben, signed und hochbitige Eingaben, null, Exponenten 0/1 und Packung mit Rest gegen separate Polynomorakel. Mutierte Feldmetadaten, Projektionen und Belege sowie veränderliche Zahlenunterklassen werden verworfen. Modellkosten, Originalwahl, gemeinsame Arbeitsgrenzen und Abbruch bleiben überprüft.
- **Folgerung.** Reine typisierte Feldwerte können ohne Bouncy-Castle-Adapter optimiert werden. Die explizite Darstellung und totale `inverseOrZero`-Semantik sind Teil des Belegs; eine kleinere Backendkostensumme ersetzt weder Quellbedingungen noch Laufzeitmessungen.

- [`BinaryFieldExpressions.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/BinaryFieldExpressions.java#L12) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/BinaryFieldExpressions.java | public final class BinaryFieldExpressions { -->
- [`BinaryFieldComputationTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/BinaryFieldComputationTest.java#L18) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/BinaryFieldComputationTest.java | class BinaryFieldComputationTest { -->
- [`BinaryFieldPackingComputationTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/BinaryFieldPackingComputationTest.java#L15) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/BinaryFieldPackingComputationTest.java | class BinaryFieldPackingComputationTest { -->

### Berechnete Produkte in bis zu acht Byte-Lanes

- **Hypothese.** Ein gemeinsamer Skalar kann acht unabhängige Feldelemente in einem `long` multiplizieren, wenn die Auswahlmasken und alle Zwischenwerte laneübergreifende Überträge ausschließen.
- **Umsetzungsstand.** `BinaryFieldPacking` bindet den bereits geprüften Körper an geordnete Bytepositionen. Der getrennte Prüfer kontrolliert jeden Skalar, dessen reduzierte Basismultiplikatoren, die vollständige Lane-Maske und die acht Bitprojektionen. Die Laufzeitauswertung verwendet ausschließlich feste Bitoperationen und Ganzzahlprodukte; sie erzeugt keine operandindizierten Tabellen.
- **Befund.** Alle Skalare und Bytewerte stimmen für Kapazitäten eins bis acht in den Körpern `0x11b`, `0x11d` und `0x13` mit einer unabhängigen Polynomreferenz überein, einschließlich gemischter Lanes und des vorzeichenbehafteten höchsten Bytes. Falsche Masken, andere Polynome, vertauschte oder überlappende Lanes und Ressourcenstopps werden verworfen.
- **Folgerung.** Der Rechenbeleg ist auch für kurze Vektoren verwendbar. Er erlaubt allein keine Umordnung von Arrayzugriffen: gültige Bereiche, stabile Quellen, Aliasfreiheit, Fehlerreihenfolge und Skalierung des vollständigen Consumers bleiben Quelladapter- und Messaufgaben.

- [`BinaryFieldPacking.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/BinaryFieldPacking.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/BinaryFieldPacking.java | public final class BinaryFieldPacking { -->
- [`BinaryFieldPackingTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/BinaryFieldPackingTest.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/BinaryFieldPackingTest.java | class BinaryFieldPackingTest { -->

## Byte-Tabellen mit XOR-Akkumulation

### Wertwiederverwendung mit erhaltenen Prüfungen und Byte-Snapshots

- **Hypothese.** Gleiche deterministische Byteberechnungen können trotz eines vorgeschalteten opaken Prüfaufrufs ihren früheren Wert wiederverwenden, wenn jede Prüfung an ihrer Position erhalten bleibt und alle Daten- und Zustandsversionen übereinstimmen.
- **Umsetzungsstand.** `EffectPreservingReuse` sucht wiederholte Wertterme und prüft unabhängig jeden ursprünglichen Snapshot- und Effektslot sowie die frische Ergebniskopie. `ByteSequenceSegments` prüft die geordnete Bytefolge für konkatenierte und segmentierte Verbraucher. Dünne SDK-Einstiege teilen denselben Budgetvertrag. Der Sandbox-Adapter prüft private primitive Helfer, geschlossene Arrayverwendungen und den tatsächlichen ausgegebenen Prüfpräfix. [Verträge und Quellbefunde](effect-preserving-byte-reuse.md).
- **Befund.** Unabhängige Auswertungen stimmen auch bei jedem werfenden Callbackpräfix überein; Mutationen von Eingaben und statischen Tabellen sperren Wiederverwendung. Alle 258 Teilungspunkte einer 257-Byte-Nachricht stimmen mit tatsächlich segmentiertem SHA-512 überein. Am aktuellen SNTRU-Prime-Quellstand reichen gleiche Argumente und erhaltene Konstruktoren noch nicht: die paketweit sichtbare `LongDigest.K`-Arrayreferenz ist final, ihre Inhalte sind veränderlich; der Extractor verändert außerdem `encR` zwischen seinen Hashaufrufen.
- **Folgerung.** Effekte, vollständige Zustandsabhängigkeiten und Byte-Snapshot-Zeitpunkte ausdrücklich binden. Der Bytefolgebeleg ersetzt keinen Beweis für Segmentierungsunabhängigkeit der aufgerufenen Zustandsmaschine. Der aktuelle allgemeine Adapter bleibt bei der SHA-512-Delegation ohne weitere Quellbelege gesperrt; es gibt daraus keine SNTRU-Laufzeitbehauptung.

- [`EffectPreservingReuse.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/EffectPreservingReuse.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/EffectPreservingReuse.java | public final class EffectPreservingReuse { -->
- [`ByteSequenceSegments.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/ByteSequenceSegments.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/ByteSequenceSegments.java | public final class ByteSequenceSegments { -->
- [`EffectPreservingReuseTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/EffectPreservingReuseTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/planning/EffectPreservingReuseTest.java | class EffectPreservingReuseTest { -->

### Tabellenvertrag und Schleifenreihenfolge

- **Hypothese.** Eine vollständige Erasure-Coding-Schleife lässt sich durch ihre drei Indizes und die Reduktion über die Eingaben beschreiben. Aus den Werten ihrer Nachschlagetabelle lässt sich zusätzlich bestimmen, ob sie der Multiplikation in einer Polynombasis von GF(256) entsprechen.
- **Umsetzungsstand.** Das SDK erfasst die Reihenfolge von Ausgabe, Byteposition und Eingabe sowie die Initialisierung des Akkumulators. Seine Referenzauswertung berechnet für einen Ausschnitt frische Ausgabezeilen mit vorzeichenlosen Byteindizes. Für skalare Akkumulation kann das SDK ein Präfix von ein bis sechzehn Eingabeindizes vor die Restschleife ziehen. Der Planprüfer verlangt auf dem langen Pfad alle Präfixindizes in Originalreihenfolge und einen lückenlos anschließenden Rest. Auf dem kurzen Pfad beginnt die Schleife bei null. Für die optionale Feldprüfung ergibt das Produkt von 128 und 2 den unteren Teil des Modulpolynoms. Der Prüfer testet es auf Irreduzibilität und rekonstruiert jedes Produkt durch Polynommultiplikation und Restbildung über GF(2).
- **Befund.** Für die Modulpolynome `0x11b` und `0x11d` stimmen jeweils alle 65.536 Produkte mit einer unabhängigen Schiebeauswertung überein. Die Feldprüfung verwirft eine Änderung am letzten Tabelleneintrag und eine vollständige Multiplikationstabelle modulo `0x105`, dem Quadrat von `0x13`. Auf einer asymmetrischen Tabelle ohne Feldeigenschaft liefern beide skalaren Schleifenreihenfolgen dieselben erwarteten Bytes im gewählten Ausschnitt. Bei den Präfixbreiten 1, 2, 4 und 16 stimmen Indexspuren für negative, kurze und längere Eingaben mit der einfachen Schleife überein. Der Prüfer verwirft Lücken, Vertauschungen, Wiederholungen und abweichende Schwellwerte.
- **Folgerung.** Die mathematische Referenz setzt gültige Bereiche und stabile gelesene Werte voraus. Zum Übertragen des Präfixplans auf Java müssen die Eingabegrenze stabil und der Zugriffsrumpf für jeden Index unverändert sein. Der Körperbeleg gilt für die geprüften Tabellenwerte. Ein Compiler muss für eine Anwendung im laufenden Programm die Aktualität dieser Werte, überlappende Arrayzeilen und die beobachtbare Zugriffsreihenfolge gesondert klären.

Für stabile, vollständig definierte Zugriffe mit mindestens einer Eingabe kann das SDK die Byteposition nach innen und wahlweise die Eingabe- oder Ausgabezeile nach außen legen. Der Prüfer bindet Quelle, Ziel, Zeilenwahl und alle Voraussetzungen. Jedem Ausgabebyte werden dieselben Eingabeterme in aufsteigender Reihenfolge zugeführt. Unabhängige, unbeobachtete Ausgabezellen dürfen dabei verschachtelt beschrieben werden. Die SDK-Tests vergleichen beide Zielreihenfolgen auf beliebigen Tabellen mit der skalaren Referenz. Der Quelladapter muss mögliche Ausnahmen, überlappende Speicherbereiche und weitere beobachtbare Effekte selbst absichern. Die Wahl nach Zeilenlokalität enthält keine Laufzeitmessung.

### Mehrere Ausgaben in einem Wort akkumulieren

- **Hypothese.** Disjunkte Bytebereiche eines Integers erlauben ein gemeinsames Wort-XOR für bis zu vier unabhängige Ausgaben, auch wenn die Lookupfunktion nicht linear ist.
- **Umsetzungsstand.** `TableXorPacking` und die SDK-Fassade liefern einen quellgebundenen Layoutbeleg. Der unabhängige Prüfer kontrolliert Guards, geordnete Masken, jede Byteprojektion und die vollständige bitweise XOR-Tabelle. [Identität, Integrationspflichten und Gegenkontrollen](table-xor-packing.md)
- **Befund.** Alle acht gültigen Quellbeschreibungen und sämtliche Ausgabepräfixe der Kapazitäten eins bis vier stimmen mit der unabhängigen Kontraktionsreferenz überein. Die nichtlineare Kontrolltabelle wird vom bisherigen linearen Paritätscompiler abgewiesen, funktioniert jedoch mit der allgemeinen Packidentität. Quellenwechsel, fehlende Guards und überlappende oder vertauschte Lanes werden verworfen.
- **Folgerung.** Der Layoutbeleg kann einen eigenständigen Java-Ausgabepfad begründen. Dessen tatsächliche Quellbindungen, Speichertrennung und zusätzlich vorgezogene Tabellenzugriffe bleiben Pflichten des Adapters. Vorbereitungskosten und eine günstige Mindestlänge müssen am ausgegebenen Consumer gemessen werden.

- [`TableXorPacking.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/TableXorPacking.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/TableXorPacking.java | public final class TableXorPacking { -->
- [`TableXorPackingTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/TableXorPackingTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/TableXorPackingTest.java | class TableXorPackingTest { -->

- [`TableXorLoopInterchange.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/TableXorLoopInterchange.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/TableXorLoopInterchange.java | public final class TableXorLoopInterchange { -->
- [`TableXorReduction.java`](../../regelsuche-core/src/main/java/de/regelsuche/ast/iteration/TableXorReduction.java#L13) <!-- strategy-code: regelsuche-core/src/main/java/de/regelsuche/ast/iteration/TableXorReduction.java | public record TableXorReduction(List<Axis> order, Storage storage) { -->
- [`BinaryByteFieldTable.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/BinaryByteFieldTable.java#L6) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/BinaryByteFieldTable.java | public final class BinaryByteFieldTable { -->
- [`TableXorReductionSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/TableXorReductionSdk.java#L14) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/TableXorReductionSdk.java | public final class TableXorReductionSdk { -->
- [`OrderedInputPrefix.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedInputPrefix.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedInputPrefix.java | public final class OrderedInputPrefix { -->
- [`TableXorReductionSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/iteration/TableXorReductionSdkTest.java#L19) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/iteration/TableXorReductionSdkTest.java | class TableXorReductionSdkTest { -->

## Gemeinsame XOR-Pläne für mehrere Paritätszeilen

- **Hypothese.** Das gemeinsame Packen mehrerer linearer Ausgabebytes kann die Zahl der Tabellenzugriffe pro Eingabebyte senken und einen vollständigen Encoder beschleunigen.
- **Umsetzungsstand.** Der Standardpfad packt die Beiträge direkt und prüft die Linearität aller 256 Werte je Spalte. Die optionale Paarsuche steht über `preparePackedParityWithXorSearch` zur Verfügung. Beide Varianten verwenden dieselbe Kodierschleife für bis zu vier Ausgaben pro Wort. Der Adapter prüft Quelle und Puffer und kann auf Backblaze zurückfallen.
- **Befund.** Die SDK-Prüfungen vergleichen eine bis vier Ausgaben mit unabhängiger Feldmultiplikation, erkennen eine einzelne manipulierte Tabellenzelle und schützen den außerhalb des Fensters liegenden Speicher. Auf einem AMD EPYC 9V74 erreichte der gepackte Plan im vollständigen Codec in 117 frischen JVMs das 2,748-, 2,569- und 3,321-Fache des jeweils schnellsten von zwölf Originalen. Auf den nativen Java-25-Runnern lagen die Verhältnisse bei 2,695/2,534/3,157 (AArch64) und 3,116/3,116/3,457 (AMD64). Sämtliche Forkbereiche waren gegenüber dem stärksten Original getrennt. [Vorab festgelegtes Verfahren und Maven-Aufruf](../../research/benchmarks/backblaze-packed-parity/README.md)
- **Folgerung.** Über die Eignung für reale Hardware entscheiden Messungen je Geometrie einschließlich Eingangsprüfung und Ausgabeschreiben.

- [`SharedByteXor.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/SharedByteXor.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/SharedByteXor.java | final class SharedByteXor { -->
- [`PackedParityPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/PackedParityPlan.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/PackedParityPlan.java | public final class PackedParityPlan { -->

### Paarsuche oder direkte Erzeugung derselben Tabelle

- **Hypothese.** Die gemeinsame Nutzung von XOR-Paaren könnte den Aufbau oder die Ausführung des gepackten Plans gegenüber einer direkt erzeugten Tabelle beschleunigen.
- **Umsetzungsstand.** Die [JMH-Kontrollstudie](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/direct/README.md) vergleicht den unveränderten Plan mit direktem Packen und rekursiver Tabellenerzeugung aus acht Basiswerten. Alle drei Varianten prüfen die Abbildung vollständig. Produktionscode und Kodierschleife bleiben unverändert.
- **Befund.** Für 17+3 sinkt die modellierte Zahl der Zweier-XORs von 1.184 auf 569. Beim Aufbau mit leerem Produktcache gewinnt das direkte Packen in allen 21 gepaarten Vergleichen der gemischten Reihe. Bei fertigem Plan liegen die gepaarten Zeitverhältnisse der Suche gegenüber direkter Erzeugung je nach JDK und Blockgröße zwischen 0,961 und 1,028. Bei 4 KiB je Shard erreicht das direkte Packen die erste durchgängige Mehrheit gegen Backblaze bei zwei getesteten Aufrufen, die Suche bei 24.
- **Folgerung.** Für die Tabellenvariante spricht der Versuch für einen Aufbau ohne Paarsuche. Ein Nutzen der vereinfachten Gleichungen bei direkter Ausführung als Schaltung bleibt offen.

### Direkte Ausführung gemeinsamer XOR-Ausdrücke

- **Hypothese.** Bei direkter Auswertung der Gleichungen können gemeinsam verwendete Paare Zeit sparen, obwohl die Paarsuche beim Tabellenaufbau keinen Laufzeitvorteil bringt.
- **Umsetzungsstand.** Der [JMH-Versuch mit generiertem Java](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/execution/README.md) erzeugt für die 17+3-Matrix je zwei skalare, bitweise auf 64 Positionen verteilte und mit der Vector API ausgeführte Varianten. Die Kontrollen leiten ihre Gleichungen ohne Paarsuche direkt aus den Basiswerten ab. Die Vector API bleibt auf den Versuch beschränkt.
- **Befund.** Im abwechselnden Kontrolllauf mit angepasster Kompilierschwelle und 4 KiB je Teilblock senkte die gemeinsame Auswertung die CPU-Zeit der Vektorvariante gegenüber der ungeteilten Form um 3,9 % auf JDK 25, 4,4 % auf 27 und 13,0 % auf 28 EA. Der Tabellenpfad war im selben Versuch auf 25 und 27 am schnellsten, die Vektorvariante auf 28 EA. Mit regulärer Kompilierung und 20 Sekunden Aufwärmzeit sparte die gemeinsame Vektorauswertung auf 28 EA in zwei Läufen 23,3 % und 22,3 % Zeit gegenüber getrennten Ausdrücken.
- **Folgerung.** Die Spezialisierungen gelten nur für diese Matrix und das untersuchte Speicherlayout. Vor einer automatischen Auswahl sind Vorbereitungsaufwand, Startverhalten und die Anforderungen an den geprüften Adapter einzubeziehen.

### Amortisation der generierten Vektorschaltung

- **Hypothese.** Eine gespeicherte Java-Klasse spart die erneute Paarsuche und Übersetzung. Ob eine Serie davon profitiert, hängt zusätzlich von der Blockgröße und dem Aufwärmen der JVM ab.
- **Umsetzungsstand.** Die [JMH-Messung ab dem ersten Aufruf](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/execution/payback/README.md) vergleicht den geprüften Tabellenadapter mit der spezialisierten Vektorschaltung bei sechs Teilblockgrößen von 1 KiB bis 1 MiB. Die externe Vorbereitung wird je Serie einmal hinzugerechnet. Die optionale SDK-Regel ParityCalibration nutzt ein lokales Messprofil. Der Versuchsclient prüft die gespeicherte Klasse vor dem Laden.
- **Befund.** In 17 von 18 kurzen Läufen auf JDK 28 EA lag die Schaltung nach 1 GiB je Teilblock selbst ohne Erzeugungskosten noch zurück. Bei 4 KiB je Teilblock zeigte sie im längeren Lauf mit Neuerzeugung ab 827.392 Aufrufen und beim Neustart mit gespeicherter Klasse ab 557.056 Aufrufen einen durchgängigen Vorsprung. Der Abstand der Messpunkte betrug 8.192 Aufrufe. Je Zustand liegt ein langer Lauf vor.
- **Folgerung.** Bei unbekannter Nutzung bleibt die direkte Tabelle die Vorgabe. Bei bekannter Serienlänge lokal kalibrieren und vor der Serie entscheiden. Die Klassendatei spart den Compilerlauf, während die JIT-Kompilierung in der neuen JVM erneut anfällt. Getrennte Prozessläufe erlauben keine isolierte Zuschreibung der Differenz an den Dateicache.

### Wiederverwendung regulärer Ausdrücke

- **Hypothese.** Bei gleicher Trefferprüfung spart ein einmal pro Gruppe kompiliertes Pattern wiederholten Aufbau.
- **Umsetzungsstand.** [JMH und Rohdaten](../../research/benchmarks/regex/README.md) für 1, 10 und 100 IDs mit identischen Eingaben je Vergleich, Trefferprüfung und drei JVMs pro Kombination.
- **Befund.** Bei einer ID liegen beide Mittelwerte bei rund 127–128 ns. Bei 10 und 100 IDs benötigt die Variante mit Wiederverwendung 31,7 bzw. 23,8 ns je ID gegenüber 129,0 bzw. 126,0 ns.
- **Folgerung.** Die Lebensdauer des vorberechneten Objekts bestimmt die Messgrenze. Einmalige Kompilierung pro Gruppe gehört hier in die Zeitmessung.

### Hardwarezähler auf GitHub Actions

- **Hypothese.** Weniger Maschinenbefehle pro Kodierung könnten die zusätzlichen Aufbaukosten des generierten Vektorcodes langfristig ausgleichen.
- **Umsetzungsstand.** [Linux-Probe und JMH-Messreihe](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/execution/payback/repeat/HOSTED.md) mit einem festen Kodieraufruf je Operation und getrennten JVMs pro Variante.
- **Befund.** Auf Neoverse N2 bei 4 KiB je Shard benötigt VectorShared in den ersten Läufen unter JDK 25 und 28 EA trotz weniger Befehle 36 bzw. 48 Prozent mehr Zyklen als Packed.
- **Folgerung.** Zuerst auf dem Zielsystem den warmen Durchsatz überprüfen. Bei dauerhaft höheren Kosten je Aufruf lassen sich positive Mehrkosten des Aufbaus nicht durch Wiederholung ausgleichen.

### Wiederholungen und Prognose der Vektoramortisation

- **Hypothese.** Mehrere lokale Kalibrierungen können die Vorhersage vor dem Start verbessern. Bei einer laufenden Vergleichsmessung könnte ein späteres Messfenster mit robuster Steigung die Restlaufzeit genauer schätzen.
- **Umsetzungsstand.** Die [Wiederholungsstudie](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/execution/payback/repeat/README.md) startet sechs JVMs pro Größe. Sie bewertet die Kosten für Neuerzeugung und Wiederverwendung auf demselben Zeitverlauf. Die Vorhersage vor dem Start wird auf drei zurückgehaltenen JVMs pro Größe geprüft. Zusätzliche Linux-Diagnosen bleiben getrennt.
- **Befund.** Bei 4 KiB je Teilblock lag der Median mit gespeicherter Klasse bei 487.424 Aufrufen, die Spanne bei 262.144 bis 614.400. Vor dem Start sank der mittlere absolute Prozentfehler mit Begrenzung auf die Messdauer von 44,4 auf 30,7 Prozent. Dennoch verbesserte sich die Prognose nur in neun von 18 Prüf-JVMs. Während der Vergleichsmessung sank der Fehler auf denselben 52 noch offenen Kostenfällen von 18,3 Prozent nach 1 GiB auf 9,7 Prozent nach 2 GiB je Teilblock mit robuster Steigung.
- **Folgerung.** Keine pauschale Umschaltung. Bei unbekannter Last die direkte Tabelle verwenden. Eine lokale Messung mit beiden Verfahren kann die Planung späterer Serien unterstützen. Die gemeinsame VM zeigte große Schwankungen. Hardwarezähler waren nicht verfügbar.

### Wiederverwendung beim Aufbau und beim Kodieren

- **Hypothese.** Ein gemeinsamer Zählbereich pro Aufbau, ein einzelner freier Puffer pro Plan und die Wiederverwendung bereits geprüfter Byteabbildungen können den Aufwand kurzer Serien verringern.
- **Umsetzungsstand.** Die Paarsuche löscht einen flachen Arbeitsbereich. Gleichzeitige Aufrufe entnehmen den Puffer atomar oder verwenden eigenen Speicher. Höchstens 256 Abbildungen bleiben pro geladener Klasse erhalten. Jeder Plan prüft auch nach einem Treffer alle 256 Werte jeder Eingabespalte.
- **Befund.** Im [JMH-Vergleich mit Backblaze und dem bisherigen Plan](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/README.md) mit 17+3 Shards zu 4 KiB erreichte der bisherige Plan ab 40 getesteten Aufrufen eine durchgängige Mehrheit. Mit allen Änderungen lag die erste solche Länge bei leerem Cache bei 28 und mit vorberechneten Abbildungen bei einem Aufruf. Das gepaarte 95-%-Intervall der Verschiebung bei leerem Cache reicht bis null. Plan und Cache zusammen belegten im Versuch 29.896 Bytes gegenüber 25.528 Bytes für den bisherigen Plan.
- **Folgerung.** Erstaufbau und Folgeserien gesondert bewerten. Der wiederholte Zugriff auf dieselben Abbildungen darf nicht als kostenloser Erstaufbau in die Prognose eingehen.

### Blockgröße und Wiederverwendung auf drei JDKs

- **Hypothese.** Mit größeren Teilblöcken verteilt sich der Planaufbau auf mehr Nutzdaten je Aufruf. Bereits geprüfte Abbildungen verkürzen den Aufbau eines weiteren Plans.
- **Umsetzungsstand.** Die [JMH-Messreihe mit Einzelwerten](../../research/benchmarks/backblaze-packed-parity/amortization/factors/phases/variants/sizes/README.md) vergleicht sieben Varianten bei 1, 4, 16 und 64 KiB pro Shard auf JDK 25, 27 und 28 EA. Je Variante und JDK liefen sieben JVMs.
- **Befund.** Mit allen Änderungen und leerer Tabelle lag die erste durchgängige Mehrheit gegen Backblaze je nach JDK bei 80–96, 24, 5–6 und 2 getesteten Aufrufen. Mit gefüllter Tabelle waren es 4–8, 1–2, 1 und 1. Die gemischte Messreihe auf JDK 25 ergab bei 4 KiB andere Werte als die separate Messung oben.
- **Folgerung.** Die Blockgröße und den Zustand der Tabelle zusammen angeben. Die Schwellen gelten für das geprüfte Raster mit wiederverwendeten Puffern und gleicher Matrix. Aus den unterschiedlichen Messreihen lässt sich keine einzelne Ursache für die Schwankung ableiten.

### Lebensdauer des generierten Compact-Encoders

- **Hypothese.** Der auf JDK 21 und 25 ausgewählte Kandidat spart gegenüber Packed auch auf 27 und 28 EA Zeit, sobald ein Worker den Aufbau und die ersten langsamen Aufrufe ausgeglichen hat.
- **Umsetzungsstand.** Die [JMH-Nachmessung](../../research/benchmarks/backblaze-packed-parity/discovery/tune/lifetime/README.md) hält CompactPREFERRED und die 17+3-Matrix fest. Je fünf Paare frischer JVMs pro JDK und Blockgröße erfassen den Verlauf. Separate Läufe prüfen Allokationen, JIT-Ereignisse und Aufträge mit fester Länge.
- **Befund.** Auf der EPYC-VM lag Compact aufgewärmt bei allen vier Größen vor Packed. Bei 4 KiB je Teilblock lag der Median des ersten bis zum Messende gehaltenen Vorsprungs bei 14.336 bzw. 16.640 Aufrufen. Bei 64 KiB blieben drei von zehn Paaren bis zum Ende hinter Packed.
- **Unabhängige Kontrolle.** In [zehn neuen Vergleichen](../../research/benchmarks/backblaze-packed-parity/discovery/tune/lifetime/field/README.md) bei 4 KiB je Teilblock lag nach 256 Aufrufen achtmal das Original vorn, nach 4.096 Aufrufen zehnmal Packed und nach 32.768 zehnmal Compact. Die Checkpoints derselben JVM sind voneinander abhängig.
- **Folgerung.** Die Gesamtlaufzeit mit der tatsächlichen Auftragslänge auf der Zielhardware messen. Weder der Abschluss einer JIT-Kompilierung noch der Median der beobachteten Übergänge ist eine Umschaltregel. Der SDK-Standard bleibt unverändert.

### Amortisation der gepackten Parität

- **Hypothese.** Blockgröße und Zahl der Verwendungen derselben Matrix entscheiden, ob die Ersparnis beim Kodieren den Planaufbau deckt.
- **Umsetzungsstand.** Die [Serienmessung mit Rohdaten](../../research/benchmarks/backblaze-packed-parity/amortization/README.md) trennt erstmaligen und warmen Aufbau, laufende Kodierung und vollständige Serien mit frischem Plan. Sie variiert bei fester Geometrie 17+3 neun Blockgrößen und vergleicht mit dem Backblaze-Standard. Ein separater Versuch rotiert vorbereitete Encoder.
- **Befund.** Bei 4 KiB je Block reichten 32 Aufrufe auf derselben Maschine je nach JVM-Lauf für einen Vorteil oder einen Verlust. Die reine Durchsatzmessung erklärt diese Streuung nicht. Der Versuch misst keine Cache-Misses.
- **Nachmessung.** Im [getrennten Bestätigungslauf](../../research/benchmarks/backblaze-packed-parity/amortization/prediction/README.md) mit 18 weiteren JVMs traf die Schätzung aus vollständigen Serien 116 von 1.134 Entscheidungen falsch, die isolierte Rechnung 148. In der Entwicklungsreihe lagen beide bei 161 bzw. 162 Fehlern. Der Vorteil hängt vom JDK ab.
- **Kalibrierungskosten.** Im [Kosten- und Laufzeitversuch](../../research/benchmarks/backblaze-packed-parity/amortization/economics/README.md) mit 45 Prozess-Größen-Kombinationen sparte die Kalibrierung gegenüber den zuvor festgelegten Schwellen im Mittel 7,56 µs pro Serie bei 205,75 ms Aufwand. Das Bootstrap-Intervall für die Ersparnis schließt null ein. Ein belastbarer zweiter Amortisationspunkt ist damit offen.
- **Zeitquellen.** Der [Linux-Kontrollversuch](../../research/benchmarks/backblaze-packed-parity/amortization/thread-clocks/README.md) klammert die Java-User-Zeit in zwei Reihen mit insgesamt 8.822.631 Abfragen auf den untersuchten JDKs 25, 27 und 28 EA ohne Abweichung ein. Die nominelle Auflösung der User-Uhr beträgt hier 4 ms. Kurze Zeitgrenzen basieren weiter auf nanoTime.
- **Folgerung.** Typische und einstimmige Gewinnpunkte unterscheiden. Die Kalibrierung ganzer Serien nur bei ausreichender Wiederverwendung und auf vergleichbarer Hardware übernehmen.

## Präfixpläne gegenüber dem originalen Polyhedral-Compiler

- **Hypothese.** Die vorhandene geprüfte Reduktionssynthese kann unveränderte fremde Präfixquellen übernehmen und gegen das originale Compilerartefakt geprüft werden.
- **Umsetzungsstand.** Geordnete Reduktionen erlauben eine bis acht Bindungen; der generische Präfixpfad ist über das SDK verfügbar. Der enge Alpha-Importer übernimmt Quelle und Bereiche, validiert Zugriffe vor der Umbenennung und weist undefinierte leere Alpha-Reduktionen zurück. Der Archivaudit bindet Ergebnisse an native Antworten, C-stdout und das Quellorakel.
- **Befund.** Das vollständige fremde Inventar enthält sieben Programme. Für das unveränderte `prefix_sum` liefern beide Originalausführungen auf zwölf Folgen dieselben 99 Werte. Sechs weitere fremde Quellen bleiben am nativen Import unsupported. Drei Projektkontrollen stehen getrennt; Originalfrontendfehler gelten nicht als native Suchsiege. [Protokoll, Originalartefakt, Rohdaten und Reproduktion](external-polyhedral-v1/README.md)
- **Folgerung.** Der gemeinsame Fall belegt eine konkrete Fremdquellenintegration. Er begründet keine allgemeine Compilerabdeckung, Laufzeitüberlegenheit oder Neuheit der Präfixaggregation. Breitere fremde Anwendungen und unabhängige Replikation bleiben erforderlich.

Für affine Eingabe-, Ausgabe- und Reduktionsbereiche erzeugt das SDK auch Maximum-, Fenster- und gewichtete Summenpläne. Im erweiterten Vergleich stimmten 4.416 Ausgaben auf sechs der sieben unveränderten Alpha-Programme mit der exakten direkten Referenz und dem ausgeführten C-Code überein. Beim siebten Programm greift die native Dimensionsgrenze, der Originallauf erreicht sein Zeitlimit. [Protokoll, Abdeckung und Laufzeitphasen](external-polyhedral-affine-v2.md)

- [`AffineReductionSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/AffineReductionSdk.java#L12) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/AffineReductionSdk.java | public final class AffineReductionSdk { -->
- [`AffineReductionPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/AffineReductionPlan.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/AffineReductionPlan.java | public final class AffineReductionPlan { -->
- [`ExternalPolyhedralComparison.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/ExternalPolyhedralComparison.java#L35) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/ExternalPolyhedralComparison.java | public final class ExternalPolyhedralComparison { -->
- [`OrderedReductionPrefixTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedReductionPrefixTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedReductionPrefixTest.java | class OrderedReductionPrefixTest { -->

## Blockzustände für Punktänderungen an geordneten Summen

- **Hypothese.** Aus der Abhängigkeit zwischen zwei Teilblöcken lassen sich die nötigen Zustandsgrößen ableiten und bei einzelnen Wertänderungen zusammenführen.
- **Umsetzungsstand.** Exakte Synthese und Prüfung im Java-Kern und über das SDK für unbeschränkte geordnete Tupel.
- **Befund.** Der hergeleitete Plan stimmt für acht Punktänderungen auf 100.000 Zeilen mit der linearen Delta-Referenz überein. Jedes Update benötigt 17 Blockkombinationen. Im Dreieraufgaben-Vergleich spart die wiederverwendete Teilidentität 77 von 7.980 Arbeitseinheiten einschließlich Lernen und Prüfung. [Prüfverfahren, Daten und Reproduktion](ordered-block-reductions.md)
- **Folgerung.** Den Beitrag gelernter Regeln zur Ableitung der Blockgrößen auf unabhängig erstellten Aufgaben messen.

- [`OrderedReductionSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedReductionSearch.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedReductionSearch.java | public final class OrderedReductionSearch { -->
- [`OrderedReductionKnowledge.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedReductionKnowledge.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedReductionKnowledge.java | public final class OrderedReductionKnowledge { -->
- [`OrderedBlockReductionComparisonTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedBlockReductionComparisonTest.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedBlockReductionComparisonTest.java | class OrderedBlockReductionComparisonTest { -->

## Geprüfter Paarzustand für geordnete Dreiersummen

- **Hypothese.** Ein aus einer Paarsumme übernommener Zustand erspart eine erneute Ableitung der benötigten Paarstatistiken in Dreiersummen.
- **Umsetzungsstand.** Exakte Übertragung auf ein Paar am Anfang oder Ende einer Dreierformel. Die Herleitung der gleichen Gruppierung direkt aus der Formel dient als Vergleich.
- **Befund.** Sechs passende Aufgaben verwenden den Paarzustand wieder. Inklusive Wissenserwerb und der beiden nicht passenden Kontrollen sinkt der Planungsaufwand von 11.200 auf 10.889 Arbeitseinheiten gegenüber direkt hergeleiteter Gruppierung, wenn der Paarplan bereits vorliegt. Beim Kaltstart braucht die Lernvariante 85 Einheiten mehr. Die Baumkosten sind gleich. [Daten und Reproduktion](pair-state-transfer.md)
- **Folgerung.** Die Wiederverwendung auf unabhängigen Aufgaben mit vorgeschalteter oder nachfolgender Paarabhängigkeit messen.

- [`OrderedPairStateProjection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedPairStateProjection.java#L25) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/OrderedPairStateProjection.java | public record OrderedPairStateProjection(boolean pairFirst, List<Term> pairTerms, List<RowTerm> rowTerms) { -->
- [`OrderedPairStateTransferTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedPairStateTransferTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedPairStateTransferTest.java | class OrderedPairStateTransferTest { -->

## Identitätsprüfung für nichtkommutative Formeln

- **Hypothese.** Ein einziges rationales Matrizentupel entscheidet die Gleichheit begrenzter geordneter Polynomausdrücke über den rationalen Zahlen.
- **Umsetzungsstand.** EXPERIMENTAL. Mathematischer Kern und opt-in SDK berechnen die erste Spalte exakt und binden die Ausgabe an Differenzformel und Variablenreihenfolge. Die Baumgröße zählt jede Verwendung und die zur Subtraktion nötigen Gatter.
- **Befund.** 20 deterministische kleine Formelpaare werden mit einer unabhängigen Wortentwicklung verglichen. Der Kommutator stimmt in acht Koordinaten mit dichten Matrizen überein. Beim geordneten Produkt von neun binären Summen bewältigt die Referenz 512 Wörter, während die erforderliche Dimension 4.900 das Standardbudget 4.096 übersteigt. [Satz, Vergleich und Reproduktion](noncommutative-identity.md)
- **Folgerung.** Die Prüfung eignet sich für kleine, ausdrücklich als freie Polynome modellierte Formeln. Das Dimensionsbudget kann vor der Wortentwicklung zum Engpass werden. Die Kontrollen belegen keinen allgemeinen Laufzeitvorteil.

- [`NoncommutativeIdentity.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/NoncommutativeIdentity.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/NoncommutativeIdentity.java | public final class NoncommutativeIdentity { -->
- [`NoncommutativeIdentityTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/NoncommutativeIdentityTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/NoncommutativeIdentityTest.java | class NoncommutativeIdentityTest { -->
- [`NoncommutativeIdentitySdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/noncommutative/NoncommutativeIdentitySdk.java#L9) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/noncommutative/NoncommutativeIdentitySdk.java | public final class NoncommutativeIdentitySdk { -->
- [`NoncommutativeIdentitySdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/noncommutative/NoncommutativeIdentitySdkTest.java#L11) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/noncommutative/NoncommutativeIdentitySdkTest.java | class NoncommutativeIdentitySdkTest { -->

## Gemeinsamer Faktor für quadratische und kubische Nenner

- **Hypothese.** Für zwei monische Nenner (X = D^2) und (Y = D^3) lässt sich (D) durch die Division (Y / X) herleiten und anhand beider Potenzen prüfen.
- **Umsetzungsstand.** Der Java-Kern stellt die Herleitung, die gesonderte Koeffizientenprüfung und den Vorschlag eines exakten Modulus für reelle Koeffizienten über das Optimierungs-SDK bereit. Für den Modulusvorschlag begrenzt die Herleitung die Bitlänge der ganzzahligen Zwischenwerte.
- **Befund.** Die Herleitung stimmt mit den ausmultiplizierten Referenzkoeffizienten für einen 381-Bit-Modulus und dessen quadratische Erweiterung überein. Tests verwerfen falsche Nenner, auch wenn die Division aufgeht, und prüfen den Abbruch bei ausgeschöpftem Arbeitsbudget. Bei ganzzahligen Resten liefert ihr größter gemeinsamer Teiler einen für genau diesen Modulus nachgeprüften Vorschlag. Die Tests führen beide Rechenwege mit `mvn -pl regelsuche-math-algorithms -am -Dtest=RationalDenominatorReductionTest -Dsurefire.failIfNoSpecifiedTests=false test` aus.
- **Folgerung.** Bei Java-Quellen die Herkunft der Nenner und den Laufzeitmodulus prüfen. Die Laufzeitwirkung gegen beide ursprünglichen Nennerauswertungen messen.

- [`RationalDenominatorReduction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorReduction.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorReduction.java | public final class RationalDenominatorReduction { -->
- [`RationalDenominatorReductionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorReductionTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorReductionTest.java | class RationalDenominatorReductionTest { -->

### Ausführbare und budgetierte gemeinsame Inversion

- **Hypothese.** Ein quellgebundener Plan für `Invert(H)`, `Square(H⁻¹)` und `Multiply(H⁻¹,H⁻²)` macht die bereits vorhandene Nennerherleitung ohne bibliotheksspezifische Konstanten wiederverwendbar.
- **Umsetzungsstand.** `RationalDenominatorSearch` und `RationalDenominatorSdk` verbinden Modulusinferenz, exakte Prüfung von `A=H²`, `B=H³` und Prüfung des konkreten Ausführungsplans in einem Etat. Nur der Prüfer stellt `Verified` aus. Die Ausführung verwendet reale oder quadratische Restklassenkoeffizienten. [API, Budgetvertrag und Auswertung](../rational-denominator-schedules.md)
- **Befund.** Die Tests prüfen unter anderem Basen fünften Grades, einen 127-Bit-Modulus, zusammengesetzte Moduli, geänderte Quellen und Pläne sowie exakte Budgetgrenzen und Abbruch. Nicht invertierbare Laufzeitwerte liefern keine Teilausgabe. Die Referenz invertiert die beiden ausmultiplizierten Nenner unabhängig. Ein konkretes Gegenbeispiel mit überschriebenem `BigInteger.mod` trennte zunächst Prüfung und Ausführung; der neue Dienst verwirft deshalb Unterklassen an allen Skalargrenzen vor virtueller Arithmetik. Die Regression prüft die tatsächliche Planfälschung und ihre frühe Zurückweisung.
- **Folgerung.** Neu ist der geprüfte Ausführungs- und Ressourcenvertrag, nicht die schon implementierte Polynomidentität. Ein Java-Adapter muss zusätzlich die Laufzeitquelle, den Modulus und die tatsächlich ausgegebenen Operationen prüfen. Diese Tests enthalten keine neue Laufzeit- oder Allokationsmessung.

- [`RationalDenominatorSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorSearch.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorSearch.java | public final class RationalDenominatorSearch { -->
- [`RationalDenominatorSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/polynomial/RationalDenominatorSdk.java#L12) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/polynomial/RationalDenominatorSdk.java | public final class RationalDenominatorSdk { -->
- [`RationalDenominatorSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorSearchTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorSearchTest.java | class RationalDenominatorSearchTest { -->
- [`RationalDenominatorBudgetTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorBudgetTest.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorBudgetTest.java | class RationalDenominatorBudgetTest { -->
- [`RationalDenominatorScalarSafetyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorScalarSafetyTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/RationalDenominatorScalarSafetyTest.java | class RationalDenominatorScalarSafetyTest { -->

## Vorgegebener Zustand als Kontrolle für eingesparte Suche

- **Hypothese.** Ein vorgegebener, prüfbarer Zwischenzustand ersetzt bei gleicher Ergebnisqualität mindestens 20 Prozent bezahlte Arbeit.
- **Umsetzungsstand.** Vorab festgeschriebenes Panel mit Java-Reduktionen und historischen Rekurrenzen. Für homogene Rekurrenzen wurde eine stärkere direkte Gradaufteilung als zusätzliche Kontrolle ausgeführt.
- **Befund.** Die Java-Läufe sparen 24 von 7.412 Einheiten. Die direkte Gradaufteilung senkt den Rekurrenzaufwand von 25.930 auf 13.968 Einheiten. Auf dieser Basis spart der vorhandene Hinweis 4,27 Prozent. Einschließlich seiner Eingangsprüfung und Extraktion kostet er 17.078 Einheiten. [Protokoll, Arbeitsbelege und Reproduktion](state-choice-oracle.md)
- **Folgerung.** Gradgetrennte direkte Suche als Vergleichsgrundlage verwenden. Für Lernversuche unabhängig ausgewählte, gekoppelte Aufgaben heranziehen, bei denen dieser direkte Vergleich erhebliche Sucharbeit übrig lässt.

- [`RecurrenceInvariantSynthesis.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/RecurrenceInvariantSynthesis.java#L29) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/RecurrenceInvariantSynthesis.java | public final class RecurrenceInvariantSynthesis { -->
- [`OrderedStateChoiceExperimentTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedStateChoiceExperimentTest.java#L25) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/OrderedStateChoiceExperimentTest.java | class OrderedStateChoiceExperimentTest { -->
- [`RecurrenceStateChoiceExperimentTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/RecurrenceStateChoiceExperimentTest.java#L32) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/RecurrenceStateChoiceExperimentTest.java | class RecurrenceStateChoiceExperimentTest { -->

## Gradaufteilung in der vollständigen Rekurrenzsuche

- **Hypothese.** Bei linearen Übergängen ohne Verschiebung lassen sich die Gradblöcke unabhängig lösen und anschließend in der bisherigen Reihenfolge ausgeben.
- **Umsetzungsstand.** Der reguläre Aufruf durchsucht alle nichtkonstanten Grade für beide Vorzeichen. Affine Übergänge mit Verschiebung behalten den gekoppelten Ansatzraum.
- **Befund.** Ein Budget von 10.000 Einheiten genügt für alle fünf Gesetze des dreidimensionalen Vergleichsfalls. Der frühere Aufruf benötigt 11.686 Einheiten.
- **Folgerung.** Die vollständige Gradaufteilung dient als Referenz für Vergleiche zur weiteren Reduktion von Koeffizienten- und Prüfarbeit. [Festgelegte gekoppelte Aufgaben](../../config/benchmarks/coupled-recurrence-v1.json)

- [`RecurrenceInvariantSynthesisTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/RecurrenceInvariantSynthesisTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/RecurrenceInvariantSynthesisTest.java | class RecurrenceInvariantSynthesisTest { -->

## Modular gefundene, exakt geprüfte Kernsubstitutionen

Der [Transfer-Audit zu OpenAI Math](openai-math-transfer-audit.md) ordnet die übernommenen Teilmethoden und offenen Erweiterungen ein.

- **Hypothese.** Modulare Elimination kann rationale Substitutionen vorschlagen. Ein kleiner Rangzeuge und exakte Produkte prüfen, welche Aussage für die ursprüngliche Matrix gilt. Methodentransfer aus Familie 266, dem Lemma „Exact substitutions“ in [Abschnitt 5](https://github.com/openai/math/blob/4eaee87548250b2682affda7d05d947c05554bae/preprints/Exact-Fourier-certificates-for-complex-Hadamard-matrices-of-order-six-September-24-2026/build/sections/05-verification.tex) und der [Referenzimplementierung](https://github.com/openai/math/blob/4eaee87548250b2682affda7d05d947c05554bae/preprints/Exact-Fourier-certificates-for-complex-Hadamard-matrices-of-order-six-September-24-2026/verification/verify.py).
- **Umsetzungsstand.** Der Kern beseitigt Nenner zeilenweise, verfolgt Originalzeilen und Pivotspalten und rekonstruiert rationale Koeffizienten aus kompatiblen Resten per CRT. Höherer Rang oder bei gleichem Rang lexikographisch frühere Pivotspalten ersetzen das Profil und setzen die CRT-Reste zurück. Gleiche Pivotspalten dürfen unterschiedliche Originalzeilen wählen; der erste Rangzeuge bleibt gebunden. Der Prüfer bindet die erwartete Matrix, kontrolliert die Blockform von `P` und prüft die Invertierbarkeit des gewählten Minors in einem Primkörper. Bei `SUBSTITUTION` prüft er `W*P=0` für die ausgewählten Zeilen. Dann gilt `P*m=m` für jede Lösung. Bei `COMPLETE_KERNEL` prüft er `A*P=0` für sämtliche Originalzeilen. Die freien Spalten von `P` bilden dann eine Basis des gesamten Kerns. Abbruch, Zeit-, Arbeits-, Matrix- und Bitgrenzen sowie die endliche Primzahlliste begrenzen den Versuch.
- **Befund.** 66 kleine rationale Matrizen (Zufallsseed 266 und zwei Randfälle) liefern dieselben freien Spalten und Basisvektoren wie die unabhängige exakte Gauss-Jordan-Reduktion. Auf diesem Panel zählen beide Verfahren ihre eigene mechanische Arbeit einschließlich ihrer internen Prüfung. Exakte RREF zählt 8.537 Einheiten, der modulare Pfad 8.733. Ein Rangabfall modulo fünf liefert eine gültige Substitution, die beim Test aller Zeilen durchfällt. Ein weiterer Primkörper erkennt den vollen Rang. Bei `[5,1]` und `[5,7,11]` erholt sich die Suche nun von der ersten ungünstigen Pivotspalte und zertifiziert `x0 = -x1/5`. Auch ein Wechsel erst an der zweiten Pivotspalte und wechselnde Originalzeilen bei identischen Pivotspalten liefern geprüfte Kerne. Für zwei Erholungsfälle prüft der Test jedes Arbeitslimit unterhalb des vollständigen Laufs und jede entsprechende Abbruchabfrage. [Fehlversuch, Begründung und Reproduktion](modular-kernel-profile-recovery.md). Der optionale Rekurrenzpfad reproduziert das Fibonacci-Gesetz im gleichen Beweisprüfer. Sind sämtliche Standardprimzahlen Teiler von Nennern der Eingabekoeffizienten, gewinnt der exakte Rückfallpfad trotzdem das erwartete lineare Gesetz.
- **Folgerung.** Das Optimierungs-SDK bietet beide Prüfaufträge an. Die Rekurrenzsuche verwendet nur vollständige Kerne und kann mit `solveWithModularKernel` explizit umgeschaltet werden. Ein erfolgloser modularer Versuch belastet das gemeinsame Budget vor der exakten Reduktion. Die Messung auf kleinen Matrizen begründet keine Laufzeitüberlegenheit oder Änderung des Standardpfads.

- [`ModularKernel.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/ModularKernel.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/ModularKernel.java | public final class ModularKernel { -->
- [`ModularKernelVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/ModularKernelVerifier.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/ModularKernelVerifier.java | final class ModularKernelVerifier { -->
- [`ModularKernelTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/ModularKernelTest.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/ModularKernelTest.java | class ModularKernelTest { -->
- [`ModularKernelSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/linalg/ModularKernelSdk.java#L10) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/linalg/ModularKernelSdk.java | public final class ModularKernelSdk { -->
- [`ModularKernelSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/linalg/ModularKernelSdkTest.java#L14) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/linalg/ModularKernelSdkTest.java | class ModularKernelSdkTest { -->

## Direkte Koeffizientenmatrix und Übernahme bewiesener Rekurrenzgesetze

- **Hypothese.** Typisierte Monombilder verringern die Bildung der Koeffizientensysteme. Ein exakt passender Übergangswechsel erlaubt die Wiederverwendung des Beweises.
- **Umsetzungsstand.** Der reguläre Aufruf bildet die Matrix direkt und prüft jedes Ergebnis unabhängig. Verschiebung und Vorzeichenwechsel wurden mit festen Ankerzuordnungen im Test ausgewertet.
- **Befund.** Die Gesamtarbeit der sechs gekoppelten Aufgaben sinkt von 57.709 auf 23.068 Einheiten. Der Transferversuch kommt bei denselben neun Gesetzen auf 16.225 Einheiten einschließlich der Anker und der erfolglosen Zuordnungen. [Aufgaben, Protokoll und Reproduktion](coupled-recurrence-synthesis.md)
- **Folgerung.** Die Kosten automatischer Ankerzuordnung gegen die direkte Matrixbildung prüfen. Für konkrete Beobachtungen den minimalen Rekurrenzzustand aus den Monombildern bestimmen.

- [`CoupledRecurrenceExperimentTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/CoupledRecurrenceExperimentTest.java#L28) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/CoupledRecurrenceExperimentTest.java | class CoupledRecurrenceExperimentTest { -->
- [`CoupledRecurrenceTransferExperimentTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/CoupledRecurrenceTransferExperimentTest.java#L32) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/CoupledRecurrenceTransferExperimentTest.java | class CoupledRecurrenceTransferExperimentTest { -->

## Ein gelerntes Messgesetz auf neue Antworten übertragen

- **Hypothese.** Ein aus einer früheren Messreihe gewonnener Term kann bei kleiner Stichprobe helfen, wenn ein neues Gesetz aus diesem Term und einer Korrektur besteht.
- **Umsetzungsstand.** Die Kombination aus `withPrior(...)` und `withResidualRefinement()` übergibt den früheren Gewinner an die vorhandene Residualsuche. Die Validierung wählt anschließend frei unter allen Hypothesen.
- **Befund.** Im [ersten Versuch](learned-equation-transfer/README.md) bestehen Standard-, Residual- und Lernarm 3/12, 3/12 und 4/12 Ziehungen. Beim [separaten Folgeversuch](learned-residual-transfer/README.md) bleiben beide festen Verfahren bei 0/12. Der Lernarm steigt nach dem geänderten Anschluss von 0/12 auf 6/12. Die CPU-Rechnung umfasst den Erwerb der früheren Formel.
- **Folgerung.** Belegt sind der lineare und der quadratische Zusatz in je drei Ziehungen. In diesem Versuch bleiben rationale Störung und Sättigung offen. Einen späteren gesonderten Versuch zur Sättigung beschreibt der folgende Abschnitt.

## Gelernte Teilgesetze aus mehreren Quellen auswählen und zusammensetzen

- **Hypothese.** Eine geeignete früher gelernte Form kann unter mehreren angebotenen Quellen als Argument oder Faktor einer neuen Antwort gefunden werden.
- **Umsetzungsstand.** Die neue Zielsuche prüft die Gewinner der Quellmessungen sowie ausführbare Kompositionen und bewertet sie in der regulären Rangfolge.
- **Befund.** Die Liste mit passender Quelle löst sechs von sechs Sättigungs- und Produktaufgaben, die gleich große Liste irrelevanter Quellen und die Suche ohne Quelle jeweils null. [Vorabplan, Zeit und Kontrollen](scientific-source-portfolio/README.md)
- **Folgerung.** Die beiden geprüften Konstruktionsfamilien profitieren vom Transfer. Der Nutzen auf unabhängigen realen Messkampagnen bleibt zu untersuchen.

- [`SourceLawPortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SourceLawPortfolio.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SourceLawPortfolio.java | final class SourceLawPortfolio { -->

## Quellgesetze bei anderen Messspalten und Einheiten übertragen

- **Hypothese.** Eine gute Zuordnung lässt sich aus einem gemischten Archiv früherer Gewinner bestimmen, wenn Spaltenreihenfolge und Einheiten der Zielmessung wechseln.
- **Umsetzungsstand.** Die zuschaltbare Archivsuche vergleicht dimensionsverträgliche injektive Zuordnungen im mathematischen Kern. Die reguläre SDK-Modellwahl prüft die Finalisten auf beiden Ziel-Validierungsmengen.
- **Befund.** Auf drei neuen Seeds erreicht das gemischte Archiv 18/24 Zielentscheidungen, die Suche ohne Archiv und die mit drei irrelevanten Quellen je 0/24. Alle Rauschkontrollen scheitern, das unabhängige Kontrollprodukt gelingt nur in anonymen Koordinaten. [Alle 108 Entscheidungen, Erstversuch und Reproduktion](measurement-law-archive/README.md)
- **Folgerung.** Der Vergleich prüft die Zuordnung an generierten Familien. Ein Lernvorteil auf unabhängigen Messkampagnen muss separat gemessen werden.

- [API und lokaler Vergleich](measurement-law-archive/README.md)

## Wiederverwendete Beobachtungspläne bei wechselndem Anfangszustand

- **Hypothese.** Die einmalige geprüfte Herleitung kann sich bei mehreren Anfangszuständen einer festen Beobachtung amortisieren.
- **Umsetzungsstand.** Vor dem Lauf festgeschriebener Java-Vergleich auf der Land-of-Oz-Markov-Kette und drei veröffentlichten Leslie-Matrizen. Die direkte Rechnung verwendet vorbereitete Beobachtungszeilen über die Starts hinweg.
- **Befund.** In 30 vollständigen Strömen liefern alle drei Verfahren je 1.380 gleiche exakte Werte. Wiederverwendung senkt die Arbeit von 206.268 auf 116.208 Einheiten gegenüber erneuter Herleitung. Die direkte Rechnung benötigt insgesamt 42.564 Einheiten und ist in jedem Strom günstiger. Beim ersten verstreuten Schönwetterstapel liegt der Plan der Ordnung zwei vorn. [Protokoll, Arbeitsbelege, Laufzeit und Allokationen](external-recurrence-observations.md)
- **Folgerung.** Bei wiederholten Indizes über verschiedene Starts muss der Vergleich die direkte Wiederverwendung von Matrixprojektionen einrechnen. Der Befund betrifft zwei veröffentlichte Modellfamilien und feste lineare Beobachtungen.

- [`DirectLinearObservation.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/DirectLinearObservation.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/DirectLinearObservation.java | final class DirectLinearObservation { -->
- [`ExternalRecurrenceObservationStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/ExternalRecurrenceObservationStudyTest.java#L41) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/ExternalRecurrenceObservationStudyTest.java | class ExternalRecurrenceObservationStudyTest { -->

## Minimale Rekurrenz für eine Beobachtung

- **Hypothese.** Ein kleiner Krylov-Raum der Zielbeobachtung kann den Aufwand für weit entfernte Abfrageindizes senken.
- **Umsetzungsstand.** Der Java-Kern bestimmt und prüft die universell minimale Ordnung für rationale affine Übergänge mit bis zu drei Koordinaten und Beobachtungen bis Gesamtgrad zwei. Der geprüfte Plan kann für verschiedene Anfangszustände gebunden werden und dieselben vorbereiteten Indizes und Beobachtungsformen wiederverwenden. Ein separater Forschungsconsumer verwendet diese vorhandene öffentliche Schnittstelle am korrigierten Mimulus-Modell; die Biologieparameter bleiben außerhalb des mathematischen Kerns.
- **Befund.** Alle acht Läufe liefern dieselben exakten Werte wie binäre affine Potenzierung mit Wiederverwendung im Stapel. Die Beobachtung der Ordnung eins spart bei 24 Abfragen 89,3 Prozent. Bei den drei anderen Aufgaben kostet direkte Rechnung weniger. [Vergleich und Reproduktion](recurrence-observation-krylov.md). Beim veröffentlichten Mimulus-Modell bestätigt eine unabhängige Bruchrechnung die universell minimale Ordnung zwei und alle 80 Werte. Einschließlich Herleitung, Prüfung und vier Starts benötigt die Rekurrenz 2.129 beziehungsweise 2.031 Arbeitseinheiten; direkte vorbereitete Projektionen benötigen 1.173 beziehungsweise 1.726. [Anwendungsprüfung und genaue Kostengrenzen](../forschungsnotizen/anwendungen/biology/README.md)
- **Folgerung.** Die automatische Wahl und das Teilen der Indexarbeit anhand der erwarteten Anfragen auswerten. Für die beiden geprüften Mimulus-Profile ist die direkte Rechnung günstiger; die korrekte Dimensionsreduktion allein belegt keinen Effizienzvorteil oder eine biologische Prognosegüte.

- [`RecurrenceObservationKrylov.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/RecurrenceObservationKrylov.java#L32) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/RecurrenceObservationKrylov.java | public final class RecurrenceObservationKrylov { -->
- [`RecurrenceObservationComparisonTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/RecurrenceObservationComparisonTest.java#L33) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/RecurrenceObservationComparisonTest.java | class RecurrenceObservationComparisonTest { -->

## Geprüfte Modelle aus gespeicherten Folgenkandidaten

- **Hypothese.** Ein gespeicherter Folgenkandidat lässt sich unter seiner ursprünglichen Quellenbindung in ein explizites Modell überführen, dessen Rekurrenz und einzelne Werte unabhängig geprüft werden können.
- **Umsetzungsstand.** Die beiden vorhandenen Folgendomänen sind über identisches Quellen-Replay, eine getrennte endliche Datenprüfung und eine begrenzte affine Abbildung mit dem bestehenden Krylov-Prüfer verbunden. Die Workbench speichert den Beleg getrennt vom unveränderten Export und reproduziert ihn vor dem erneuten Download.
- **Befund.** Die Kontrollen prüfen konstante, lineare, quadratische und kubische Differenzmodelle sowie rationale und unsymmetrische Rekurrenzen. Für das aus `1,4,9,16` mit Holdout `25,36` gebundene Modell ergibt sich an Index 100 exakt `10201`. Der Beweis gilt für das explizite Modell; eine eindeutige unendliche Fortsetzung der ursprünglichen endlichen Daten ist damit nicht bewiesen. [Ablauf und Grenzen](../domain-model-proof.md)
- **Folgerung.** Der Modellbeleg ermöglicht nachvollziehbare Folgeabfragen. Neuheit, Promotion und Release-Freigabe sind durch diesen Befund nicht belegt. Die aktuellen Cockpit-Korrekturen und der integrierte unterstützte Ablauf werden in [#669](https://github.com/carstenartur/Regelsuche/issues/669) abgeschlossen. Zusätzliche Adapter benötigen einen benannten Verbraucher und einen eigenen begrenzten Auftrag.

- [`DomainModelProof.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/domain/DomainModelProof.java#L20) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/domain/DomainModelProof.java | public final class DomainModelProof { -->
- [`DomainModelProofTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/domain/DomainModelProofTest.java#L17) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/domain/DomainModelProofTest.java | class DomainModelProofTest { -->

Der Workspace führt zusätzlich einen Tiefenvergleich für Formeln und Folgen aus.
Der Kontrolllauf verwendet dieselben Startdaten und Ressourcenlimits bei Suchtiefe
null. Die Tests prüfen die reproduzierte Identität und getrennte Arbeitszähler.
Aus diesen Einzelfällen lässt sich kein allgemeiner Suchvorteil ableiten.
[Vertrag, Annahmen und Grenzen](../domain-export-workspaces.md#gebundene-auswertung-aller-drei-domänen)


## Automatisch hergeleitete Zustände für wechselnde Übergänge

- **Hypothese.** Der unter allen erlaubten Übergängen abgeschlossene Beobachtungsraum liefert in zwei Aufgabenfamilien mindestens 20 Prozent weniger Gesamtarbeit als direkte Auswertung.
- **Umsetzungsstand.** Der Java-Kern leitet aus rationalen affinen Übergängen und Beobachtungen eine minimale affine Zustandszusammenfassung ab. Er prüft jeden Übergang und jede Beobachtung exakt und verwendet den Plan für beliebige Ereignisfolgen und Anfangszustände.
- **Befund.** Bei 1.024 Ereignissen sinkt die Dimension für Markov-Transport von sechs auf drei und für den Schwerpunkt eines Federsystems von vier auf zwei. Einschließlich Herleitung, Prüfung, Bindung und Ausgaben sinkt die Arbeit um rund 68 beziehungsweise 28 Prozent. Bei einem Ereignis und in den beiden Kontrollen ist die direkte Rechnung günstiger. [Versuchsaufbau und Rohdaten](switched-observation.md)
- **Folgerung.** Die Amortisierung auf unabhängig kuratierten Anwendungen prüfen und vor der Herleitung mit direkter Koordinatenabhängigkeit und erwarteter Abfragelänge abschätzen.

- [`AffineObservationReduction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineObservationReduction.java#L26) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineObservationReduction.java | public final class AffineObservationReduction { -->
- [`AffineObservationReductionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/AffineObservationReductionTest.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/AffineObservationReductionTest.java | class AffineObservationReductionTest { -->
- [`AffineObservationComparisonTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/AffineObservationComparisonTest.java#L36) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/AffineObservationComparisonTest.java | class AffineObservationComparisonTest { -->

## Budgetierte Wahl zwischen direkter Auswertung und Zustandsreduktion

- **Hypothese.** Die Abhängigkeiten der Beobachtung und die erwartete Zahl der Ereignisse oder Abfragen reichen aus, um manche kostspieligen und wenig ergiebigen Herleitungen zu vermeiden.
- **Umsetzungsstand.** Der Java-Kern wählt für affine Beobachtungen zwischen direkter Rechnung und geprüfter Reduktion. Bei festen indizierten Abfragen teilt er direkte Matrixprojektionen oder Rekurrenzreste über Anfangszustände.
- **Befund.** Auf drei kurzen und einem langen Lauf mit wechselnden Übergängen benötigt die automatische Wahl 7.565 Arbeitseinheiten. Durchgängig direkte Rechnung benötigt 14.774 und durchgängige Zustandsreduktion 8.674. Alle Ausgaben stimmen exakt überein. [Aufgabenprofil und Reproduktion](recurrence-observation-krylov.md#automatische-wahl-für-lineare-beobachtungen)
- **Folgerung.** Die Auswahlkosten auf verschiedenen Arbeitslasten prüfen, insbesondere bei unbekanntem Anfragehorizont und wenig reduzierbaren Zuständen.

- [`AffineObservationEvaluation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineObservationEvaluation.java#L29) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineObservationEvaluation.java | public final class AffineObservationEvaluation { -->
- [`AffineObservationEvaluationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/AffineObservationEvaluationTest.java#L26) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/AffineObservationEvaluationTest.java | class AffineObservationEvaluationTest { -->

## Gewichtete projektive Übergaben

- **Hypothese.** Haben die Nenner eines rationalen Zustands eine gemeinsame Basis, kann ein nachfolgender Rechenschritt Zähler und Basis übernehmen. An einer affinen Ausgabegrenze reicht eine Inversion für alle Koordinaten.
- **Umsetzungsstand.** Der Java-Kern sucht eine Basis in expliziten Produkten und Potenzen der Ausgangsnenner und prüft auch vorgegebene Kandidaten. Er prüft die Identitäten und die gemeinsame Einheitenbedingung mit exakten ganzzahligen Polynomnormalformen. Der SDK-Einstieg übernimmt Budget und Abbruchsignal.
- **Befund.** Im [Vektormodell](projective-handoffs.md) mit drei Koordinaten und Gewichten 1, 2 und 4 liefert die affine Ausgabe mit einer Inversion dieselben exakten Werte wie drei einzelne Divisionen. Die modellierte Kette spart vier von fünf Inversionen und kostet zusätzlich 13 Multiplikationen und zwei Einheitenprüfungen.
- **Folgerung.** Inversionsersparnis und Gesamtkosten getrennt bewerten. Für eine Übernahme über Methodengrenzen muss der Aufrufer zeigen, dass der folgende Schritt den projektiven Zustand verarbeitet und der ursprüngliche Singularitätspfad erhalten bleibt.

- [`ProjectiveHandoff.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/ProjectiveHandoff.java#L29) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/ProjectiveHandoff.java | public final class ProjectiveHandoff { -->
- [`ProjectiveHandoffSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/ProjectiveHandoffSdk.java#L11) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/iteration/ProjectiveHandoffSdk.java | public final class ProjectiveHandoffSdk { -->
- [`ProjectiveHandoffTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/ProjectiveHandoffTest.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/iteration/ProjectiveHandoffTest.java | class ProjectiveHandoffTest { -->

## Unvereinbare Musterwurzeln vor dem Matching-Arbeitszustand ablehnen

- **Hypothese.** Der vorhandene native Suchpfad kann temporäre Allokation vermeiden, wenn eine Regel schon an der Wurzelform sicher scheitert, bevor ein Backtracking-Arbeitszustand angelegt wird.
- **Umsetzungsstand.** Die zentrale Matcher-Vorprüfung verwendet bestehende notwendige Bedingungen für Literale, Funktionsname/-arität und binäre Operatoren. Algebraische Bindungsinferenz und der beobachtete/budgetierte Pfad behalten ihre ursprüngliche Fortsetzung; Suchidentität, Regeln und Budgets bleiben gleich.
- **Befund.** Der [reproduzierbare Vergleich zu #696](search-hotspot-20261215/README.md) profiliert den bestehenden Dashboard-Fall `search-explosion` und trennt Parse/Format, Matching/Guards, Identität, Scoring und Frontier. Drei JVM-Paare mit je zehn Warmups und neun Messläufen senken die mediane Allokation beim Hauptfall von 653,63 auf 593,78 MB und bei einer bestehenden Polynomkontrolle von 195,95 auf 169,20 MB. Vollständige Zustandsdigests, Diagnose und 21.358 primitive Replay-Schritte bleiben gleich. Eine rationale Negativkontrolle bleibt bei null Vorschlägen. 139 gezielte Tests einschließlich beobachteter Budgetabbrüche bestehen.
- **Folgerung.** Weniger temporäre Allokation ist für die beiden nichttrivialen Fälle belegt. Laufzeiten schwanken und einzelne Paare werden langsamer; allgemeine Beschleunigung, zusätzlicher Sucherfolg und pauschale Quotientenmigration sind daraus nicht abzuleiten.

- [`EquivalenceAwarePatternMatcher.java`](../../regelsuche-core/src/main/java/de/regelsuche/transform/EquivalenceAwarePatternMatcher.java#L159) <!-- strategy-code: regelsuche-core/src/main/java/de/regelsuche/transform/EquivalenceAwarePatternMatcher.java | private static boolean incompatibleRoot(PatternExpr pattern, Expr expression) { -->
- [`PatternRootRejectionTest.java`](../../regelsuche-core/src/test/java/de/regelsuche/transform/PatternRootRejectionTest.java#L20) <!-- strategy-code: regelsuche-core/src/test/java/de/regelsuche/transform/PatternRootRejectionTest.java | class PatternRootRejectionTest { -->

## Zustandslokale Wiederverwendung von Suchfortsetzungen

- **Hypothese.** Gleiche Ausdrücke, Annahmen und Fähigkeiten können bei zustandslokalen Regeln dieselbe Fortsetzung verwenden. Bei unterschiedlichen Pfadbudgets bleiben nichtdominierte Pfade erhalten.
- **Umsetzungsstand.** Die optionale FAST-Suche prüft vor jedem Indexvergleich das verbleibende Arbeitsbudget und kann dominierte Einträge gemeinsam ersetzen.
- **Befund.** Die Graphkontrolle behält denselben erreichbaren Ausdrucksbestand mit 43 statt 84 Expansionen. Bei 15 Einheiten für die Ein-Schritt-Kontrolle ist die Verifikation abgeschlossen. Der Index meldet Budgetende. Die frühere Variante gab noch zwei Einheiten für Aufnahme und weitere Einplanung aus. Mit ausreichendem Budget bleibt das Ziel in einem Primitivschritt erreichbar. [Kontrollen und Reproduktion](work-replacing-search.md#development-diagnostics)
- **Folgerung.** Zustandslokale Wiederverwendung bleibt an den Fortsetzungsvertrag gebunden. Weitere Aussagen zum Nutzen erfordern einen Vergleich auf realen Aufgaben mit vielen wiederholten Zuständen.

- [`MoveSearchVisits.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/moves/MoveSearchVisits.java#L13) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/moves/MoveSearchVisits.java | final class MoveSearchVisits<S extends SearchExecution.Position<?>> implements de.regelsuche.retention.RetainedGraph.View { -->
- [`MoveSearchDominanceTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/moves/MoveSearchDominanceTest.java#L13) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/moves/MoveSearchDominanceTest.java | class MoveSearchDominanceTest { -->

## Tiefenwahl bei begrenztem BestFirst-Budget

- **Hypothese.** Wenn mehrere gleichartige Umformungen an unabhängigen Positionen konkurrieren, kann eine gelegentliche Fortsetzung des tiefsten Pfads das vollständige Ziel innerhalb des Besuchsbudgets erreichbar machen.
- **Umsetzungsstand.** Das optionale Suchprofil `DEPTH_SCHEDULED_QUOTIENT` zieht bei jeder vierten Entnahme einen Zustand der größten offenen Tiefe. Die übrigen Entnahmen folgen der üblichen Priorität. Die Referenz verwendet denselben Fortsetzungsquotienten und dieselbe syntaktische Reihenfolge bei gleicher Bewertung. Ein dritter Lauf prüft das öffentliche Quotientenprofil mit seiner ursprünglichen Gleichstandsauflösung.
- **Befund.** Auf 14 historischen Aufgaben erreichen alle drei Verfahren dieselben sieben Ziele. Bei 16 konstruierten Aufgaben mit sichtbarem Ziel erreichen alle drei sämtliche Ziele. Bei verdecktem Ziel und maximal 40 Besuchen steigt die Zahl vollständig erreichter Zielformen von 12 auf 16. Alle erfolgreichen Pfade wurden mit dem Referenz-Regelausführer nachgespielt. [Methodik und Einzelmessungen](depth-scheduling/README.md) Im erneuten Lauf mit denselben Fällen erzeugte die Tiefenwahl bei den verdeckten Zielen 1.479 Kandidaten, die syntaxgleiche Referenz 1.576. Prüfung der zusätzlichen Treffer erhöhte die Zahl der nachgespielten Schritte von 62 auf 88. [Sucharbeit und Gesamtkosten](depth-scheduling/README.md#sucharbeit-und-gesamtkosten)
- **Folgerung.** Die belegten zusätzlichen Treffer betreffen sechsmalige und siebenmalige Anwendung der Distributivität und der Differenz zweier Quadrate an unabhängigen Positionen. Der historische Vergleich liefert bislang keinen zusätzlichen Treffer.

- [`DepthScheduledFrontier.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/DepthScheduledFrontier.java#L10) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/DepthScheduledFrontier.java | final class DepthScheduledFrontier extends AbstractQueue<SearchState> { -->
- [`DepthSchedulingStudyTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/DepthSchedulingStudyTest.java#L33) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/DepthSchedulingStudyTest.java | class DepthSchedulingStudyTest { -->

## Historienunabhängiger BestFirst-Quotient

- **Hypothese.** Zustandslokale Fortsetzungen lassen sich bei gleicher Syntax, gleichen Annahmen und hinreichendem Restbudget unabhängig von der bisherigen Anwendungshistorie wiederverwenden.
- **Umsetzungsstand.** Das optionale Profil `QUOTIENT_DISCOVERY` verwendet strukturell geprüfte Arena-IDs und getrennte Syntax-/Budget-/Beweislabels. Die ursprünglichen Profile bleiben verfügbar. Kompakte, begrenzte DAG-Snapshots werden beim Laden neu interniert.
- **Befund.** Auf allen 14 öffentlichen historischen Fällen bestätigen beide AST-Ausführer dieselben sieben Ziele. Die besuchten Labels sinken von 2.353 auf 441 und erzeugte Vorschläge von 4.252 auf 1.790; die Summe unterschiedlicher Syntaxformen steigt von 271 auf 413. Einzelne Fälle benötigen mehr Vorschläge, und beide zusätzlichen Produktionskontrollen sparen keine Engine-Aufrufe. Jeder primitive Pfad wird unabhängig nachgerechnet. [Vollständige Daten und Grenzen](continuation-quotient.md)
- **Folgerung.** Der Befund belegt weniger doppelte Arbeit unter den deklarierten Budgets. Laufzeit, Heap, neue mathematische Ergebnisse und die prospektiven Held-out-Studien sind getrennt zu qualifizieren.

- [`SearchContinuationQuotient.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/SearchContinuationQuotient.java#L11) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/SearchContinuationQuotient.java | final class SearchContinuationQuotient { -->
- [`ExprValueSnapshot.java`](../../regelsuche-core/src/main/java/de/regelsuche/value/ExprValueSnapshot.java#L13) <!-- strategy-code: regelsuche-core/src/main/java/de/regelsuche/value/ExprValueSnapshot.java | public final class ExprValueSnapshot { -->
- [`ContinuationQuotientComparison.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/ContinuationQuotientComparison.java#L31) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/ContinuationQuotientComparison.java | public final class ContinuationQuotientComparison { -->

## MCTS- und Hybrid-Zustände mit erhaltener Beweishistorie

- **Hypothese.** Gleicher mathematischer Wert und gleiche Regelanwendungen reichen nicht aus, um Suchfortsetzungen mit unterschiedlicher Syntax, Annahmen, Tiefe oder Beweishistorie zusammenzuführen.
- **Umsetzungsstand.** MCTS und Hybrid vergleichen den vollständigen unveränderlichen `SearchState`. MCTS verwendet für Expansion und Rollout dieselbe Zulässigkeitsprüfung für Tiefe, wiederholte Anwendungen, Expansionen und Kandidatenzahl. Rollouts beginnen ausschließlich bei tatsächlich aufgenommenen Kindern. Nach jedem Rollout erhöht MCTS den Besuchszähler des gewählten Kindes und jedes Vorfahren bis einschließlich der Wurzel um eins und addiert an jedem dieser Knoten die erzielte Belohnung.
- **Befund.** Die fünf synthetischen Kontrollen aus PR 1389 prüften unterschiedliche Annahmen und Syntax bei gleichem Wert und Anwendungsschlüssel, erhaltene Hybrid-Belege, die Tiefengrenze sowie Expansions- und Anwendungslimits. Ein exakt gleicher Zustand wird weiterhin nur einmal ausgegeben. [Kontrollen zur Zustandsidentität und Zulässigkeit](https://github.com/carstenartur/Regelsuche/pull/1389)
  Der zusätzliche Regressionstest aus PR 1392 erreicht mit Seed 7 und einem Budget von sechs Zuständen sowohl `x → a → c` als auch `x → b → f`. Alle sechs Zustände haben denselben gewichteten Score und einen aufgezeichneten Ausführungspfad. [Kontrolle zur Rückpropagation](https://github.com/carstenartur/Regelsuche/pull/1392)
- **Folgerung.** Die konservative Identität erhält unterschiedliche Belege und Fortsetzungsrechte. Die Auswahl berücksichtigt nun auch Rollouts aus tieferen Knoten eines Zweigs. Der Test belegt die Erkundung beider Alternativen im angegebenen Budget. Allgemeine Vollständigkeit, Optimalität, ein allgemeiner Suchquotient und ein Leistungsvorteil sind damit nicht nachgewiesen.

- [`MonteCarloTreeSearchStrategy.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/MonteCarloTreeSearchStrategy.java#L27) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/MonteCarloTreeSearchStrategy.java | public class MonteCarloTreeSearchStrategy implements SearchStrategy { -->
- [`HybridSearchStrategy.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/HybridSearchStrategy.java#L17) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/HybridSearchStrategy.java | public class HybridSearchStrategy implements SearchStrategy { -->
- [`MonteCarloTreeSearchStrategyTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/MonteCarloTreeSearchStrategyTest.java#L18) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/MonteCarloTreeSearchStrategyTest.java | class MonteCarloTreeSearchStrategyTest { -->

## Identische ausstehende Beam-Kandidaten nur einmal aufnehmen

- **Hypothese.** Wiederholte identische Vorschläge dürfen keine weiteren Kandidaten- oder Beam-Plätze verbrauchen und dadurch andere zulässige Nachfolger verdrängen.
- **Umsetzungsstand.** Die gewöhnliche Beam-Suche vergleicht vollständige unveränderliche `SearchState`-Werte beim Aufbau des nächsten Frontiers, vor Kandidatenzählung und Breitenbegrenzung. Der Index gilt nur für diesen Frontier. Ein vorhandenes Suchgedächtnis protokolliert die konkrete verworfene Dublette. Der ausdrücklich historische Beam-Modus behält seine frühere Zählung; aktuelle Vergleichsberichte binden die neue Pending-Richtlinie in ihren Konfigurationshash.
- **Befund.** Beim echten Regelpaar für `(x + 0) * 1` verdrängt eine zweite Kopie der ersten Transformation den Nachfolger `x + 0`: sowohl bei Kandidatenlimit zwei und Beam-Breite acht als auch bei Kandidatenlimit zehn und Beam-Breite zwei. Auf dem ursprünglichen Controller scheitern genau die vier Kontrollen mit zwei oder vier Kopien. Die Korrektur erhält dieselben vollständigen Zustände wie bei einer Kopie. Der getrennt aufgebaute Referenzmatcher spielt jede ausgegebene Kante nach; eine weitere Kontrolle erhält beide unterschiedlichen primitiven Pfade nach `x`. [Vertrag und Grenzen](../search-intelligence.md#transposition-table), [lokale Nachweisquittung](beam-pending-candidates/qualification.json).
- **Folgerung.** Die Korrektur schützt begrenzte Plätze bei wiederholten Anbieterantworten. Sie belegt keine Vollständigkeit der Beam-Suche, keine allgemeine Laufzeitbeschleunigung und keinen neuen semantischen Quotienten. Weitere Suchänderungen richten sich nach einem reproduzierten Engpass in [#696](https://github.com/carstenartur/Regelsuche/issues/696).

- [`BeamSearchStrategy.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/BeamSearchStrategy.java#L15) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/BeamSearchStrategy.java | public class BeamSearchStrategy implements SearchStrategy { -->
- [`BeamPendingCandidatesTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/BeamPendingCandidatesTest.java#L23) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/BeamPendingCandidatesTest.java | class BeamPendingCandidatesTest { -->

## Suchfortsetzungen bei dauerhaftem Suchgedächtnis

- **Hypothese.** Dauerhafte Wertbeobachtungen dürfen keine Fortsetzung abschneiden, deren Zulässigkeit von der im aktuellen Lauf verwendeten Anwendungshistorie abhängt.
- **Umsetzungsstand.** BestFirst zeichnet dauerhafte Beobachtungen für alle Zielmodi auf. Über erneute Besuche entscheidet im gewöhnlichen Einstieg die lokale `SearchState`-Wertgleichheit einschließlich exakter Syntax und geordnetem Pfad. Ausdrücklich gewählte historische oder Quotientenprofile behalten ihre versionierten Fortsetzungsverträge. Beam, strukturelle Diversität und die Suche mit festem Zufalls-Seed prüfen Dubletten im eigenen Lauf anhand exakter Syntax, Annahmen, Regelanwendungen und Pfadeigenschaften. Die dauerhafte Tabelle sammelt Wertbeobachtungen.
- **Befund.** BestFirst, Beam und die Suche mit festem Zufalls-Seed erreichen aus `((x^2)^2)^2` über `(x ^ 4) ^ 2` den Ausdruck `x ^ 8`. Die früheren Kürzungen anhand gespeicherter Wertbeobachtungen konnten diese Fortsetzung unterdrücken. Beam, strukturelle Diversität und die Suche mit festem Zufalls-Seed erkunden auf `x + 0` dieselben Zustände mit leerem und vorgewärmtem Gedächtnis. [Vertrag, Vergleich und Grenzen](../search-intelligence.md#continuation-regression-and-limits)
- **Folgerung.** Dauerhafte Wertstatistik kann spätere Suchen informieren. Ein gültiger Abbruch benötigt Evidenz aus dem aktuellen Lauf. Der Befund betrifft zwei begrenzte Regelinventare. Ob weitere Zustandswiederverwendung lohnt, wird für einen konkreten Suchlauf unter vergleichbaren Budgets in [#696](https://github.com/carstenartur/Regelsuche/issues/696) untersucht.

- [`BestFirstSearchStrategy.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/BestFirstSearchStrategy.java#L35) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/BestFirstSearchStrategy.java | public class BestFirstSearchStrategy implements SearchStrategy { -->
- [`BestFirstMemoryContinuationTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/BestFirstMemoryContinuationTest.java#L15) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/BestFirstMemoryContinuationTest.java | class BestFirstMemoryContinuationTest { -->
- [`RunVisitedStates.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/strategy/RunVisitedStates.java#L16) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/strategy/RunVisitedStates.java | final class RunVisitedStates { -->
- [`HeuristicMemoryContinuationTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/HeuristicMemoryContinuationTest.java#L20) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/HeuristicMemoryContinuationTest.java | class HeuristicMemoryContinuationTest { -->
- [`BestFirstSearchTelemetryTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/BestFirstSearchTelemetryTest.java#L26) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/BestFirstSearchTelemetryTest.java | class BestFirstSearchTelemetryTest { -->
- [`GoalAwareSearchTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/strategy/GoalAwareSearchTest.java#L28) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/strategy/GoalAwareSearchTest.java | class GoalAwareSearchTest { -->
- [`TranspositionTableIntegrationTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/memory/TranspositionTableIntegrationTest.java#L13) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/memory/TranspositionTableIntegrationTest.java | class TranspositionTableIntegrationTest { -->

## Begrenztes Tabellenwissen, iterative Führung und gemeinsame Portfolioabnahme

- **Hypothese.** Bereits bezahlte Nachfolger und aus Quellen erzeugte endliche Tabellen können spätere Suchen führen, ohne unterschiedliche Annahmen oder Fortsetzungsrechte zu verschmelzen.
- **Umsetzungsstand.** Das reversible Vier-Regel-Fragment besitzt eine inhaltsgebundene Tabelle mit exakten Anfangsdistanzen. Fragmentversion v2 bindet Start, Ziel, Zwischenzustände und primitive Rückkanten an den geklammerten Syntaxbaum. Erzeugung und Wiederladen verwenden dieselbe 4-MiB-Grenze für die kanonische Datei. Wiederladen rekonstruiert die deklarierte Tabelle, jede erfolgreiche Anfrage prüft ihre primitiven Schritte erneut. Iterative Führung speichert vollständige Nachfolger und bereitet die Pfadordnung nur für einen tatsächlich möglichen Folgedurchlauf vor. Aufrufe und Controllerarbeit besitzen getrennte Grenzen. Ein Portfolio reserviert jedem Mitglied sein Budget und wählt nach Abschluss aller Mitglieder deterministisch. Die lokale Neutralisierung verwendet den vorhandenen `RewriteProgram`-Interpreter mit sechs strikt verkleinernden Regeln, sichtbarer primitiver Herkunft und gemeinsamer Aufrufgrenze.
- **Befund.** Der eingefrorene Vergleich umfasst 16 öffentliche Fälle und zehn Verfahren. Einseitige und bidirektionale Suche erreichen dieselben sechs Fälle mit insgesamt 1.278 beziehungsweise 688 nativen Aufrufen. Der warme Tabellenzugriff erreicht dieselben sechs Fälle mit 105 Aufrufen für Anfrage und Nachprüfung. Erwerb und Wiederherstellung stehen in eigenen Vergleichsarmen. Der unabhängige Empfänger weist gefälschte Zielzustände zurück und unterscheidet gefundene Kandidaten von nachgeprüften Pfaden. [Studienprotokoll, Befunde und Rohdaten](finite-search-knowledge-v1/README.md)

Beim lokalen Abschluss mit neutralen Elementen erhält Revision 2 die ursprüngliche Klammerung jedes Einzelschritts. Für `0+((x+0)+0)` erzeugte Revision 1 beim Entfernen einer rechten Null auch `(0+x)+0`. Die gespeicherte Regel erklärte die zusätzliche Umklammerung nicht. Revision 2 liefert mit dieser Regel `0+(x+0)`. [Regressionstest](../../regelsuche-search/src/test/java/de/regelsuche/search/program/LocalNeutralClosureTest.java)
  Im strukturerhaltenden Fragment erreicht die gesonderte Drei-Schritt-Kontrolle ihr geklammertes Ziel über zwei Links- und eine Rechtsausklammerung. Die 13 historischen Zielabstände bleiben gleich. Beim erneuten Aufruf der 160 öffentlichen Vergleichszeilen ändern sich zwei Zähler im Distributionskontrollfall. Kalte und wiedergeöffnete Tabelle erzeugen jeweils 34 statt 32 Vorschläge. [Strukturerhaltende Zeugen und Kosten](reversible-factor-search.md#structure-preserving-replay-of-the-public-panel)
- **Folgerung.** Die Befunde gelten für das festgelegte endliche Fragment. Die tiefste warme Anfrage spart native Sucharbeit und benötigt weiterhin Tabellenzugriffe und Pfadprüfung. Der größere geführte Cache erreicht seine Controllergrenze. Der `1000×`-Zielwert bleibt unerreicht. [Engpassanalyse und Reproduktion](finite-search-knowledge-v2/README.md#engpassanalyse)

- [`FiniteFactorKnowledge.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/reachability/FiniteFactorKnowledge.java#L16) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/reachability/FiniteFactorKnowledge.java | public final class FiniteFactorKnowledge { -->
- [`GuidedFactorSearch.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/reachability/GuidedFactorSearch.java#L9) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/reachability/GuidedFactorSearch.java | public final class GuidedFactorSearch { -->
- [`FactorSearchPortfolio.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/reachability/FactorSearchPortfolio.java#L9) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/reachability/FactorSearchPortfolio.java | public final class FactorSearchPortfolio { -->
- [`LocalNeutralClosure.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/program/LocalNeutralClosure.java#L20) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/program/LocalNeutralClosure.java | public final class LocalNeutralClosure { -->
- [`FiniteSearchKnowledgeComparison.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/FiniteSearchKnowledgeComparison.java#L19) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/FiniteSearchKnowledgeComparison.java | public final class FiniteSearchKnowledgeComparison { -->
- [`FiniteFactorKnowledgeTest.java`](../../regelsuche-search/src/test/java/de/regelsuche/search/reachability/FiniteFactorKnowledgeTest.java#L8) <!-- strategy-code: regelsuche-search/src/test/java/de/regelsuche/search/reachability/FiniteFactorKnowledgeTest.java | class FiniteFactorKnowledgeTest { -->
- [`ReversibleFactorFragment.java`](../../regelsuche-search/src/main/java/de/regelsuche/search/reachability/ReversibleFactorFragment.java#L16) <!-- strategy-code: regelsuche-search/src/main/java/de/regelsuche/search/reachability/ReversibleFactorFragment.java | final class ReversibleFactorFragment { -->

## Barrett-Reduktion mit aus dem Argument hergeleiteten Grenzen

- **Hypothese.** Ein geprüfter Quotientenfehler kann einen quellgebundenen Barrett-Helfer als exakte `mod(p)`-Operation darstellen, ohne freie Eingabebereiche oder eine Primzahleigenschaft anzunehmen.
- **Umsetzungsstand.** Der Kern prüft tatsächliche Parameter und das vollständige Intervall; das SDK leitet dieses aus einem typisierten Originalargument ab. Freie Symbole bleiben unbeschränkt. Beide Phasen verwenden ein gemeinsames Arbeits- und Zeitkonto.
- **Befund.** Die [unabhängigen Divisionsfamilien](barrett-source-projection.md) enthalten sämtliche Moduli 2 bis 97, große gerade und zusammengesetzte Moduli, exakte Vielfache, erforderliche zweite Korrekturen und manipulierte Metadaten. Unbekannte, negative und zu große Bereiche sowie Ressourcenstopps bleiben ohne Beleg.
- **Folgerung.** Ein Java-Quelladapter kann den Satz nach geschlossener Bindungs-, Kontrollfluss- und Effektprüfung verwenden. Der Satz allein qualifiziert keine Bibliothek und enthält keine Laufzeitmessung. Montgomery benötigt weiterhin einen eigenen Quellenbeleg.

- [`BarrettReduction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/BarrettReduction.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/BarrettReduction.java | public final class BarrettReduction { -->
- [`BarrettReductionSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/BarrettReductionSdk.java#L23) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/BarrettReductionSdk.java | public final class BarrettReductionSdk { -->
- [`BarrettReductionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/BarrettReductionTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/BarrettReductionTest.java | class BarrettReductionTest { -->
- [`BarrettReductionSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/modular/BarrettReductionSdkTest.java#L21) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/modular/BarrettReductionSdkTest.java | class BarrettReductionSdkTest { -->

## Verschobene Montgomery-Reduktionen mit Wortgrenzen

- **Hypothese.** Ein typisierter Rechenplan kann Reduktionen in Skalar- und Paarprodukten zusammenfassen, wenn jede Montgomery-Skalierung, jeder Zwischenwert und die abschließende Beobachtung geprüft werden.
- **Umsetzungsstand.** Der mathematische Kern prüft endliche Programme mit vorzeichenbehafteten 16-, 32- und 64-Bit-Worten, schlägt zwei begrenzte Planungsschemata vor und prüft quellengebundene Zertifikate unabhängig vom Planer. Das SDK delegiert typisiert.
- **Befund.** Die Java-Referenzkontrollen vergleichen die ML-DSA-Parameter für drei Vektorlängen sowie beide ML-KEM-Paarpläne für drei Vektorlängen. Eine vollständige 16-Bit-Kontrolle prüft die Niederwortgleichung und das hergeleitete Intervall. Veränderte Skalierungen, Quellen und Belege sowie Überläufe und Ressourcenende werden abgewiesen. Beide Planungsschemata melden 129 Eingaben als typisierte Ressourcenüberschreitung. Beim Abbruch an der letzten Abfrage bleibt die gesamte Prüfarbeit im Ergebnis enthalten. [Vertrag, Vergleich und Reproduktion](montgomery-schedules.md)
- **Folgerung.** Ein Java-Consumer muss zusätzlich Eingabebereiche, Aufrufer, Speicherwirkungen und eine eindeutige Beobachtungsgrenze belegen. Weniger Reduktionen allein begründen keine schnellere Kryptoperation.

- [`MontgomerySchedule.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/MontgomerySchedule.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/MontgomerySchedule.java | public final class MontgomerySchedule { -->
- [`MontgomeryReductionPlanner.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/MontgomeryReductionPlanner.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/MontgomeryReductionPlanner.java | public final class MontgomeryReductionPlanner { -->
- [`MontgomeryScheduleTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/MontgomeryScheduleTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/MontgomeryScheduleTest.java | class MontgomeryScheduleTest { -->
- [`MontgomeryScheduleSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/MontgomeryScheduleSdk.java#L11) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/modular/MontgomeryScheduleSdk.java | public final class MontgomeryScheduleSdk { -->

## Disjunkte Auswahl von Existenzzeugen und Induktionsplänen

- **Hypothese.** Eine auf früheren Beweiszuständen gewählte Reihenfolge kann auf neuen Instanzen Zeugen und Nat-Induktionspläne mit weniger Vorschlägen zum exakten Empfänger bringen.
- **Umsetzungsstand.** Der Versuch fixiert sechs Vergleichsarme, disjunkte synthetische Quellen und den Auswahlplan vor VALIDATION und FINAL. Der Empfänger rekonstruiert den konkreten Zeugen oder die beiden Induktionsprämissen. Rohdaten halten auch gescheiterte Vorschläge fest. [Versuchsplan](scoped-proof-transfer-v1/protocol.md)
- **Befund.** Auf FINAL lösten die gelernte und die handgeschriebene Auswahl je acht von elf Fällen mit 13 Vorschlägen und 21 äußeren Prüferaufrufen. Die vollständige Enumeration benötigte 47 Vorschläge und 55 Aufrufe für dieselben acht Lösungen. Das einmalige Lernen kostete weitere 42 Vorschläge und 50 Aufrufe. [Vergleich aller sechs Arme](scoped-proof-transfer-v1/results.md)
- **Folgerung.** Die Ordnung spart Prüfversuche bei der Anwendung. Die handgeschriebene Kontrolle erreicht dieselbe Leistung. Einschließlich Lernen belegt der öffentliche synthetische Versuch keinen Gesamtgewinn. Der Zähler erfasst äußere Aufrufe. Die ursprünglichen Commit- und Baumobjekte dokumentieren die lokale zeitliche Reihenfolge. [Verifizierbare Freeze-Historie](scoped-proof-transfer-v1/formation-history.json)

- [`ScopedProofTransferStudy.java`](../../regelsuche-benchmarks/src/main/java/de/regelsuche/benchmarks/ScopedProofTransferStudy.java#L23) <!-- strategy-code: regelsuche-benchmarks/src/main/java/de/regelsuche/benchmarks/ScopedProofTransferStudy.java | public final class ScopedProofTransferStudy { -->
- [`ScopedProofTransferStudyTest.java`](../../regelsuche-benchmarks/src/test/java/de/regelsuche/benchmarks/ScopedProofTransferStudyTest.java#L14) <!-- strategy-code: regelsuche-benchmarks/src/test/java/de/regelsuche/benchmarks/ScopedProofTransferStudyTest.java | class ScopedProofTransferStudyTest { -->

## Gelernte Auswahl disjunkter Residualpaare

- **Hypothese.** Eine nur an TRAIN-Quellen gewählte Kombination aus disjunkten Termen, entgegengesetzten Vorzeichen und gleichem Restmonom kann erfolgreiche Kombinationen früher der exakten Prüfung zuführen.
- **Umsetzungsstand.** Der Controller prüft höchstens vier Quellkomponenten und zwölf native Effekte. Zwischen Paarwahl und Nachweis bleiben vier Beweispflichten offen. Der Compiler rekonstruiert Vorkommen, Vorzeichen, primitive Anwendungen und Restnullsumme gegen die ursprüngliche Quelle. Jeder exportierbare Beweisschritt trägt Suchpräfix und unabhängige Prüfarbeit. [Präregistrierter Ablauf](residual-plan-comparison-v1/protocol.md)
- **Befund.** Alle sechs Arme fanden auf den drei FINAL-Quellen zwei, zwei und null exakte Konstruktionen. Auf dem öffentlichen Brahmagupta-Beispiel ergab der nachgelagerte Strukturvergleich beide historischen Darstellungen. Gelernte und handgeschriebene Auswahl verbrauchten dort je 6.033 Einheiten, die vollständige native Komposition 8.284. Der Lernaufwand betrug 366.347 Einheiten. [Arbeit je Quelle und Vergleichsarm](residual-plan-comparison-v1/results.md)
- **Folgerung.** Die Auswahl kann die Prüfung im festen Vierkomponentenfragment verbilligen. Die Gesamtkosten des gelernten Arms lagen über denen der nativen Komposition. Die öffentlichen Entwicklungsquellen und die nach dem Einfrieren geprüfte historische Entsprechung begrenzen die Aussage. [Originale Commit- und Baumobjekte](scoped-proof-transfer-v1/formation-history.json)

- [`ResidualPlanController.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/ResidualPlanController.java#L29) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/ResidualPlanController.java | public final class ResidualPlanController { -->
- [`ResidualPlanCompiler.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/ResidualPlanCompiler.java#L19) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/ResidualPlanCompiler.java | public final class ResidualPlanCompiler { -->
- [`ResidualPlanComparisonTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/ResidualPlanComparisonTest.java#L16) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/ResidualPlanComparisonTest.java | class ResidualPlanComparisonTest { -->

## Gebundene logische Beweisgraphen im DiscoveryDomain

- **Hypothese.** Ein begrenzter Graph aus logischen Regeln kann aus expliziten Prämissen neue Aussagen bilden und jeden Vorschlag unverändert an zwei getrennte Kernelprojekte übergeben.
- **Umsetzungsstand.** Die Quellgrammatik bildet unter anderem Implikationsketten, universelle Spezialisierungen, Zeugen, Fallunterscheidungen und natürliche Induktion. Sie kann Konjunktionen projizieren und aus einer Existenzprämisse mit passender Allimplikation eine vom Zeugen unabhängige Folgerung herleiten. Rekursive Aufrufe der starken Nat-Induktion benötigen einen eigenen Beweis für das strikt kleinere Argument. Der Empfänger rekonstruiert den Graphen gegen die exakte Aussage. [Einstieg und Grenzen](../proof-bridge.md#bounded-logical-discovery-and-exact-dag-replay)
- **Befund.** JVM-Kontrollen vergleichen die Bildung von Implikationsketten und Existenzeliminationen bei geändertem Eingabeziel. Eine unter einem weiteren Binder vom Zeugen abhängige Folgerung wird verworfen. Das endliche Modellverfahren findet ein konkretes Gegenmodell zu einer unberechtigten Folgerung. Der Werkzeuglauf prüft die unabhängige Rekonstruktion, falschen Abstieg und eine auf ein konkretes Zeugnis umgebundene Existenzelimination.
- **Folgerung.** Der logische Graph macht gebundene Voraussetzungen und Beweisarbeit prüfbar. Ein positiver mathematischer Befund verlangt beide Kernelquittungen im verwendeten Quellstand. Ein Java-Consumer kann einen [gespeicherten Vorschlag erneut prüfen](../domain-export-workspaces.md#einzelne-logische-kandidaten-mit-einem-unabhängigen-empfänger-prüfen), indem er den Kandidaten aus dem Seed rekonstruiert und den konfigurierten Empfänger aufruft.

- [`ScopedProofDag.java`](../../regelsuche-solver-ir/src/main/java/de/regelsuche/solver/ir/ScopedProofDag.java#L10) <!-- strategy-code: regelsuche-solver-ir/src/main/java/de/regelsuche/solver/ir/ScopedProofDag.java | public final class ScopedProofDag { -->
- [`ScopedProofSearch.java`](../../regelsuche-solver-ir/src/main/java/de/regelsuche/solver/ir/ScopedProofSearch.java#L18) <!-- strategy-code: regelsuche-solver-ir/src/main/java/de/regelsuche/solver/ir/ScopedProofSearch.java | public final class ScopedProofSearch { -->
- [`ScopedLogicDiscoveryDomainTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/domain/ScopedLogicDiscoveryDomainTest.java#L15) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/domain/ScopedLogicDiscoveryDomainTest.java | class ScopedLogicDiscoveryDomainTest { -->

## Operationsmessung am historischen externen Polynom-Backend (#748)

- **Hypothese.** Eine Messung an der ursprünglichen SymPy-Bridge kann die tatsächlich zugelassenen Koeffizientenoperationen, Vergleiche, Zugriffe und Schleifenschritte dem Eingabepolynom zuordnen.
- **Umsetzungsstand.** Der Java-Einstieg verwendet denselben strukturierten Polynom-Codec wie der reguläre Faktorpfad. Der isolierte historische Interpreter prüft 34 Python-Modulquellen und die Original-Bridge. Der Empfänger bindet die Diagnose an Eingabe, Interpreter, Messprogramm und Budget. Ein unterbrochener Aufruf liefert keinen Faktor.
- **Befund.** Ein öffentlicher GraalPy-25.1.3-Integrationslauf erreichte die Grenze von fünf gemessenen Schritten. Ein zweiter öffentlicher Fall mit drei quadratischen Faktoren führt sieben Zufallsziehungen aus. Der historische GraalPy-Kontrolllauf erfasst 11.517 Generatoroperationen. Ein unabhängiger Bytecode-Trace prüft die Operationsfolge einschließlich der Zustandswechsel. Der eingebettete historische JVM-Prozess beobachtet im JSON-Eintritt zwölf deklarierte Ereignisse am BOM-Test und acht Python-Prüfungen über 21 Ereignisgrenzen. Der Regex-Einstieg prüft 27 kalte und 33 warme Grenzen. Nur der erste vollständige Aufruf im selben Kontext baut einen NFA auf. Die kalte JDK-Kontrolle hält nach 30 deklarierten Ereignissen vor `String.length` bei Bytecode-Offset 26 an. Alle 31 Grenzen sind geprüft, Kopierbytes bleiben unberührt. Die separate 373-Ereignis-Erkundung geht über undurchsichtige Aufrufe hinaus und beobachtet dort spätere Bytekopien und den Methodennamen-Feldzugriff. Der Original-Bridge-Vergleich prüft die Faktoren. Im öffentlichen Formationsdurchlauf vor dem ersten Engine-Aufruf erreichen 19 von 120 externen Zeilen die Engine. Die übrigen 101 enden im gemeinsamen Pfad.
- **Folgerung.** Die Diagnose belegt die deklarierten Ereignisse einschließlich höherstufiger Aufrufe. Die vollständige Prüfung hält weiterhin vor `json.loads` an. Die durchgängige Abbildung auf die eingefrorenen v2-Einheiten bleibt Voraussetzung für die Aktivierung des fünften Studienprofils. [Ausführbare Messgrenzen und Reproduktion](frozen-polynomial-work-2026-11-20.md)

- [`FrozenGraalPyJsonAdmission.java`](../../scripts/FrozenGraalPyJsonAdmission.java#L21) <!-- strategy-code: scripts/FrozenGraalPyJsonAdmission.java | public final class FrozenGraalPyJsonAdmission { -->
- [`FrozenGraalPyRegexAdmission.java`](../../scripts/FrozenGraalPyRegexAdmission.java#L8) <!-- strategy-code: scripts/FrozenGraalPyRegexAdmission.java | final class FrozenGraalPyRegexAdmission { -->
- [`FrozenGraalPyJsonAdmissionControl.java`](../../scripts/FrozenGraalPyJsonAdmissionControl.java#L14) <!-- strategy-code: scripts/FrozenGraalPyJsonAdmissionControl.java | public final class FrozenGraalPyJsonAdmissionControl { -->
- [`FrozenSymPyOperationProbe.java`](../../regelsuche-math-sympy/src/main/java/de/regelsuche/math/sympy/FrozenSymPyOperationProbe.java#L18) <!-- strategy-code: regelsuche-math-sympy/src/main/java/de/regelsuche/math/sympy/FrozenSymPyOperationProbe.java | public final class FrozenSymPyOperationProbe { -->
- [`FrozenSymPyOperationObservationTest.java`](../../regelsuche-math-sympy/src/test/java/de/regelsuche/math/sympy/FrozenSymPyOperationObservationTest.java#L10) <!-- strategy-code: regelsuche-math-sympy/src/test/java/de/regelsuche/math/sympy/FrozenSymPyOperationObservationTest.java | class FrozenSymPyOperationObservationTest { -->

- [`PolynomialTheoryUtilityExternalAdmission.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityExternalAdmission.java#L15) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/polynomial/PolynomialTheoryUtilityExternalAdmission.java | public final class PolynomialTheoryUtilityExternalAdmission { -->


## Parserausgestellte Teilbaumvorkommen wiederverwenden

- **Hypothese.** Vom Parser gebundene Strukturen und Quellbereiche können wiederholtes Einlesen eines ausgewählten Vorkommens einsparen.
- **Umsetzungsstand.** `withParserOccurrenceReuse` ist ein ausdrücklicher Projektionsmodus. Er bindet Originaltext, AST-Kindpfad, exakte Literalform und gespeicherten Formattertext; seine Scans und Kindplanung belasten das Budget. Fremde oder veraltete Bindungen werden abgewiesen. Die historischen Modi behalten ihren Vertrag.
- **Befund.** 24 historische Kontrollzeilen bleiben bei Status, Detail, Hash und Arbeit identisch. Die neue Variante senkt die gezählte Arbeit eines verschachtelten Falls von 1.967 auf 1.031 und eines Falls mit äußerem Leerraum von 1.989 auf 998. Beim kleinen Blatt steigt sie von 86 auf 137. [Versuch und Grenzen](parser-occurrence-projection-2026-11-25.md)
- **Folgerung.** Gezielt für parsergebundene Vorkommen einsetzen. Die zusätzliche Herkunftsprüfung lohnt sich nicht bei jeder kleinen Eingabe; eine allgemeine Zeitersparnis ist nicht belegt.

- [`ExactParsedSubtermProjector.java`](../../regelsuche-core/src/main/java/de/regelsuche/parse/ExactParsedSubtermProjector.java#L38) <!-- strategy-code: regelsuche-core/src/main/java/de/regelsuche/parse/ExactParsedSubtermProjector.java | public final class ExactParsedSubtermProjector { -->
- [`ExactParsedSubtermProjectorTest.java`](../../regelsuche-core/src/test/java/de/regelsuche/parse/ExactParsedSubtermProjectorTest.java#L25) <!-- strategy-code: regelsuche-core/src/test/java/de/regelsuche/parse/ExactParsedSubtermProjectorTest.java | class ExactParsedSubtermProjectorTest { -->


## Kompakte CNF und indexierte Faktorenelimination

- **Hypothese.** Eindeutige funktionale Hilfsvariablen vermeiden exponentielle Eingabetabellen breiter Klauseln; ein Faktorindex kann wiederholte Inzidenzscans sparen.
- **Umsetzungsstand.** `FiniteConstraintCnf` übersetzt signierte Klauseln in begrenzte OR-Ketten. Der unabhängige Empfänger prüft Originalklauseln und eindeutige Hilfsbelegung. `countIndexed` hält aktive Faktoren nach Variablen nach. SDK und editierbare Zählmaske verwenden diese allgemeinen Einstiege.
- **Befund.** 100 kleine CNFs stimmen mit vollständiger Originalbelegungsaufzählung überein. Eine OR-Klausel über 62 Variablen ergibt 2^62−1 bei 60 Faktoren und 68.714 Arbeitseinheiten. Eine Kette mit 100 Variablen benötigt mit demselben Zertifikat 47.977 statt 61.741 Einheiten; getrennte Paare benötigen 28.977 statt 38.184. [Quellabbildung und Gegenproben](finite-constraint-counting.md)
- **Folgerung.** Breite Klauseln sind nun kompakt zugänglich. Die induzierte Breite kann weiterhin die Elimination begrenzen; Abbruch ist keine Nullanzahl.

- [`FiniteConstraintCnf.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCnf.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCnf.java | public final class FiniteConstraintCnf { -->
- [`FiniteConstraintCnfVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCnfVerifier.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCnfVerifier.java | public final class FiniteConstraintCnfVerifier { -->
- [`FiniteConstraintCnfTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCnfTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/FiniteConstraintCnfTest.java | class FiniteConstraintCnfTest { -->


## Gemeinsame kostengebundene Wahl geprüfter Pläne

- **Hypothese.** Ein Vorschlag lohnt sich nur, wenn seine erwartete Arbeit einschließlich bezahlter Vorbereitung und anteiligem Erwerb eine feste Kontrolle schlägt.
- **Umsetzungsstand.** `BoundedPlanSelection` wird von bilinearen Ganzzahlprogrammen und endlicher Zählung tatsächlich genutzt. Es trennt frühere Erwerbsarbeit, aktuelle Arbeit und Kostenmodell, protokolliert Fehlversuche und lässt den Rückfall nur das Restbudget verwenden. Der Aufrufer kann die feste Zählstrategie ausdrücklich festlegen.
- **Befund.** Bei Zweitermfaltung mit 256 Bit gewinnt die feste Methode den Kostengleichstand. Bei 2.048 und 8.192 Bit sinkt die modellierte Wortarbeit des wiederverwendeten Plans, während das strengere Allokationsziel weiterhin die feste Rechnung wählt. Eine abgewiesene Tensorübernahme bezahlt 171 Vorbereitung, 321 Fehlprüfung und 494 Rückfall, zusammen 986. [Auswahlvertrag und Profile](bounded-plan-selection.md)
- **Folgerung.** Verfahren mit unterschiedlichen Kostenmodellen nicht durch eine gemeinsame Zahl gleichsetzen. Konservative Auswahl ist implementiert; ein Lernvorteil benötigt einen vollständigen Lebenszyklusvergleich.

- [`BoundedPlanSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/BoundedPlanSelection.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/planning/BoundedPlanSelection.java | public final class BoundedPlanSelection { -->
- [`BoundedPlanningSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/BoundedPlanningSdkTest.java#L20) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/BoundedPlanningSdkTest.java | class BoundedPlanningSdkTest { -->


## Rationale Vorschläge auf unveränderter Originaldomäne

- **Hypothese.** Begrenzte exakte Kürzungen können rationale Ausdrücke verkleinern, wenn sämtliche ursprünglichen Definitionsbedingungen erhalten bleiben.
- **Umsetzungsstand.** `RationalFunctionPlanner` verwendet die vorhandene Polynom- und Rationaldarstellung. Der SDK-Einstieg gibt notwendige Nichtnullbedingungen zurück und bestätigt ohne passende Annahmen keinen Beleg. Der unabhängige Empfänger leitet die Quelldomäne selbst her; zusätzliche Belegannahmen können keine neuen Löcher erlauben. Exponent null setzt eine nicht verschwindende Basis voraus.
- **Befund.** Der getrennte rationale Ausschnitt lässt 23 von 83 vollständigen FPCore-Programmen zu; der alte Polynom-Ausschnitt ließ neun zu. Alle 23 bestehen Replay und getrennte unabhängige Wert-/Domänenkontrollen; 60 Ablehnungen bleiben im Inventar. Die Operationssummen betragen Original 289, Java 268 und feste SymPy-Politik 245. Java gewinnt gegen diese Kontrolle keinen Fall, erzielt zwölf Gleichstände und elf schlechtere Ergebnisse. [Vollständiges Inventar und Audit](../../research/benchmarks/rational-functions-v1/README.md)
- **Folgerung.** Eine größere exakt rationale Abdeckung ist belegt. Die Daten sind ein öffentliches Entwicklungskorpus und kein Nachweis für Gleitkommaäquivalenz, allgemeine GGT-Suche oder Leistungsüberlegenheit.

- [`RationalFunctionPlanner.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/equivalence/RationalFunctionPlanner.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/equivalence/RationalFunctionPlanner.java | public final class RationalFunctionPlanner { -->
- [`RationalFunctionPlannerTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/equivalence/RationalFunctionPlannerTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/equivalence/RationalFunctionPlannerTest.java | class RationalFunctionPlannerTest { -->
- [`RationalFunctionSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/equivalence/RationalFunctionSdk.java#L10) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/equivalence/RationalFunctionSdk.java | public final class RationalFunctionSdk { -->


## Rationale Ranggrenze und geprüfter Eingabebasiswechsel

- **Hypothese.** Ein über den rationalen Zahlen irreduzibles Determinantenbüschel kann die Ranguntergrenze kleiner Tensoren verschärfen; invertierbare Basiswechsel können bereits geprüfte Produkte übertragen.
- **Umsetzungsstand.** Der 2×2×2-Prüfer rekonstruiert das quadratische Determinantenbüschel und dessen Diskriminante unabhängig. Der Transfer bindet Quellprogramm, zwei invertierbare rationale Eingabematrizen und vollständigen Zieltensor. Die Suche kann einen zuvor geprüften unteren Rang übernehmen.
- **Befund.** Komplexe Multiplikation hat Diskriminante −4 und damit eine Untergrenze von drei; ein geprüftes Drei-Produkt-Programm erreicht sie. Zwei Erwerbstensoren und sechs andere Zielkoordinatensysteme stimmen in 90 rationalen Auswertungen mit zwei festen Kontrollen überein. Sechs verfälschte Ziele werden abgewiesen. Die übertragenen Programme benötigen 7.740 Ausführungseinheiten, die klassische feste Formel 4.680; Erwerb kostet zusätzlich 55.288. [Vollständige Kostenbilanz](bilinear-input-basis-study.md)
- **Folgerung.** Die Ranglücke ist in diesem rationalen Modell geschlossen und der Transfer ist korrekt. Der untersuchte Transfer ergibt gegenüber der klassischen festen Methode keinen Rechenvorteil.

- [`BilinearRankBound.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearRankBound.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/BilinearRankBound.java | public final class BilinearRankBound { -->
- [`BilinearInputBasisStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearInputBasisStudyTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/BilinearInputBasisStudyTest.java | class BilinearInputBasisStudyTest { -->


## Beweispläne nach einzelnen Alternativen fortsetzen

- **Hypothese.** Gemeinsame Vorbereitung und schrittweise Bildung können mehrere konkurrierende Beweispläne mit kontrollierbarer Restarbeit erschließen.
- **Umsetzungsstand.** Der Residualanbieter verwendet die vorhandene Sitzung und den registrierten inkrementellen Suchvertrag. Quelle, Annahmen, Fähigkeiten und Ressourcen bleiben gebunden; der Empfänger rechnet den Vorschlag frisch nach. Der logische Cursor hält nach jeder einzelnen Regelalternative an. Geprüfte Identitäten bleiben bezahlt und werden ohne Kante übersprungen.
- **Befund.** Das Zweiquadrate-Beispiel bezahlt 3.907 Vorbereitungseinheiten einmal für zwei Alternativen. Beide Suchrichtungen zwischen den Ergebnissen erreichen das andere Ziel und erschöpfen ihren Cursor vollständig. Bei p ∧ q endet die erste Projektion nach sieben Einheiten, die zweite nach zehn; ein Schließen nach der ersten spart die zweite Arbeit. [Vertrag und Regressionen](resumable-proof-plans.md)
- **Folgerung.** Fortsetzung und bezahlte gemeinsame Vorbereitung sind ausführbar. Eine atomare Phase kann das einzelne Abrufkontingent überschreiten; der Suchkern verbietet Erfolg jenseits des Gesamtbudgets. Formale Bestätigung benötigt weiterhin die realen Kernelprüfungen.

- [`ResidualPlanProvider.java`](../../regelsuche-learning/src/main/java/de/regelsuche/evolution/ResidualPlanProvider.java#L21) <!-- strategy-code: regelsuche-learning/src/main/java/de/regelsuche/evolution/ResidualPlanProvider.java | public final class ResidualPlanProvider implements MoveVerifier { -->
- [`ResidualPlanProviderTest.java`](../../regelsuche-learning/src/test/java/de/regelsuche/evolution/ResidualPlanProviderTest.java#L10) <!-- strategy-code: regelsuche-learning/src/test/java/de/regelsuche/evolution/ResidualPlanProviderTest.java | class ResidualPlanProviderTest { -->


## Einzelprüfungen und editierbare Zählbelege erhalten

- **Hypothese.** Quellengebundene Einzelprüfungen lassen sich nach Reload nachvollziehbar anzeigen; eine editierbare CNF kann denselben begrenzten SDK-Zähler wie ein externer Consumer verwenden.
- **Umsetzungsstand.** Der Exportserver speichert den Einzelbeleg und bei Bestätigung beide Empfängermanifeste. GET rekonstruiert Kandidatenzustand, DAG, Obligation und endlichen Gegenbeispielbefund. Die Zählmaske unterstützt Fixwerte, Arbeitsbudget, serverseitigen Abbruch und vollständigen JSON-Download; Antwortschreiben bleibt innerhalb der begrenzten Auftragsannahme.
- **Befund.** Der echte HTTP-/Chromium-Lauf öffnet einen Beleg mit fehlendem Lean nach Reload bytegleich. Bei 62 Variablen, Klausel 1 oder nicht 2 und fixiertem erstem Wahrheitswert enthält der Download exakt 2^61. Schmalansicht, Tastatur, Eingabefehler, Budgetende, früher Abbruch und blockierte Antwort sind geprüft. [Belegablauf](../domain-export-workspaces.md)
- **Folgerung.** Ein gespeicherter Backendstatus bleibt die Beobachtung seines ursprünglichen Laufs. Eine neue formale Prüfung wird ausdrücklich neu ausgeführt. Manipulierte, nur neu gehashte oder unerreichbare Statusbelege werden zurückgewiesen.

- [`ScopedCheckReceipts.java`](../../app/src/main/java/de/regelsuche/web/ScopedCheckReceipts.java#L22) <!-- strategy-code: app/src/main/java/de/regelsuche/web/ScopedCheckReceipts.java | final class ScopedCheckReceipts { -->
- [`CnfCountingRoute.java`](../../app/src/main/java/de/regelsuche/web/CnfCountingRoute.java#L12) <!-- strategy-code: app/src/main/java/de/regelsuche/web/CnfCountingRoute.java | final class CnfCountingRoute { -->
- [`CnfCountingRouteTest.java`](../../app/src/test/java/de/regelsuche/web/CnfCountingRouteTest.java#L19) <!-- strategy-code: app/src/test/java/de/regelsuche/web/CnfCountingRouteTest.java | class CnfCountingRouteTest { -->


## Gelernte Zählplanung über den gesamten Lebenszyklus messen

- **Hypothese.** Ein Erwerb aus früheren Graphfamilien kann seine Kosten auf disjunkten Familien amortisieren, wenn wiederverwendete Strukturmerkmale die stärkste feste Kontrolle verbessern.
- **Umsetzungsstand.** Das Protokoll fixiert Erwerbs-, Validierungs- und Finalfamilien, zwei feste Kontrollen, Index, gelernte Auswahl und frische Suche vor der Ausführung. Der tatsächliche Modellzustand bleibt eingefroren. Alle erfolglosen Versuche und jede Vorbereitung werden mitgezählt; unabhängige Originalbelegungen prüfen sämtliche positiven Anzahlen.
- **Befund.** Alle 500 Zeilen stimmen mit der unabhängigen Aufzählung überein. Vier von 21 Erwerbsversuchen und 20 frische Teilversuche bleiben erfolglos und bezahlt. Der gelernte Arm wählt in allen 100 Anfragen die feste Min-Fill-Kontrolle und kostet insgesamt 948.517 Einheiten; festes Min-Fill kostet 790.862, die stärkere feste Min-Degree-Kontrolle 728.288. [Protokoll, sämtliche Zeilen und Grenzen](../../research/benchmarks/constraint-lifecycle-v1/README.md)
- **Folgerung.** Der Versuch zeigt keinen Lernvorteil. Die sechs verschiedenen finalen Aufgaben werden 16-mal ausgeführt und sind keine 96 unabhängigen Fälle. Die lokalen Zeit-/Allokationswerte begründen keine allgemeine Laufzeitaussage.

- [`ConstraintLifecycleComparison.java`](../../regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/ConstraintLifecycleComparison.java#L31) <!-- strategy-code: regelsuche-experiments/src/main/java/de/regelsuche/benchmark/peer/ConstraintLifecycleComparison.java | public final class ConstraintLifecycleComparison { -->
- [`ConstraintLifecycleComparisonTest.java`](../../regelsuche-experiments/src/test/java/de/regelsuche/benchmark/peer/ConstraintLifecycleComparisonTest.java#L12) <!-- strategy-code: regelsuche-experiments/src/test/java/de/regelsuche/benchmark/peer/ConstraintLifecycleComparisonTest.java | class ConstraintLifecycleComparisonTest { -->


## Vorbereiteten Fortsetzungsquotienten im Produkt aufrufen

- **Hypothese.** Ein ausdrücklich zustandslokaler Anbieter kann vorbereitete ASTs und begrenzte Fortsetzungswiederverwendung in einer tatsächlichen Produktanfrage verbinden.
- **Umsetzungsstand.** `PREPARED_QUOTIENT_DISCOVERY` ist über `POST /api/search` erreichbar. Der Auftrag bindet exakte Syntax, Annahmen, Position und Grenzen. Die Suchsyntax erhält die binäre Gruppierung. Ein unabhängiger Referenzmatcher rekonstruiert jeden primitiven Schritt am gebundenen AST; die Pfadtexte und das ausgegebene Gesamtprogramm müssen beim erneuten Parsen die tatsächlich erzeugten Zielbäume ergeben. HTTP-Kontrollen decken Wurzelauswahl und mehrere Schritte in einem inneren Teilbaum ab.
- **Befund.** Sechs Quellfälle liefern in drei Varianten dieselben drei nachgerechneten Verbesserungen und drei Nullresultate. Die beiden Quotienten besuchen 73 statt 78 Labels; je Arm fallen 50 Anbieteraufrufe und 647 Regelversuche an. Beide getrennt erhaltenen Messreihen vor und nach dem typisierten Replay beobachten keine Nachfolgertreffer und gemischte CPU-, Wandzeit- und Allokationswerte. Ein leeres Frontier an der Zustandsgrenze wird von einem tatsächlich abgeschnittenen Frontier unterschieden. [Produktvertrag, Rohdaten und Grenzen](prepared-quotient-product-2026-11-25/README.md)
- **Folgerung.** Der qualifizierte Produktpfad ist implementiert und unabhängig nachgerechnet. Der kleine Vergleich belegt keinen allgemeinen Laufzeit- oder Skalierungsvorteil.

- [`PreparedQuotientSearch.java`](../../app/src/main/java/de/regelsuche/runtime/PreparedQuotientSearch.java#L37) <!-- strategy-code: app/src/main/java/de/regelsuche/runtime/PreparedQuotientSearch.java | final class PreparedQuotientSearch { -->
- [`PreparedQuotientSearchApiTest.java`](../../app/src/test/java/de/regelsuche/web/PreparedQuotientSearchApiTest.java#L21) <!-- strategy-code: app/src/test/java/de/regelsuche/web/PreparedQuotientSearchApiTest.java | class PreparedQuotientSearchApiTest { -->
- [`PreparedQuotientProductComparisonTest.java`](../../app/src/test/java/de/regelsuche/runtime/PreparedQuotientProductComparisonTest.java#L19) <!-- strategy-code: app/src/test/java/de/regelsuche/runtime/PreparedQuotientProductComparisonTest.java | class PreparedQuotientProductComparisonTest { -->


## Überlappung einer Dichte mit ihrem verschobenen Komplement

- **Hypothese.** Wenige interpolierte Höhen liefern gitterübertragbare Konstruktionen. Kleine, massenerhaltende Änderungen an fremden Zeugen können deren maximale Überlappung senken.
- **Umsetzungsstand.** Das Optimierungs-SDK sucht symmetrische Regeln und prüft beliebige rationale Stufenfunktionen. Die Kreuzkorrelation aller vorzeichenbehafteten Verschiebungen wird exakt gerechnet. [Verfahren, Ursprungsdaten und Reproduktion](compact-minimum-overlap/README.md)
- **Befund.** Vier Stützwerte unterschreiten 0,385 auf allen vier Gittern. Zwölf kleine ganzzahlige Höhenzähler ergeben unabhängig davon auf 23 Zellen [exakt 1031/2704](compact-minimum-overlap/short-witness.md) und übertreffen Hauglands 15-Zellen-Beispiel. Die Suchwiederholung auf 68 Zellen verbessert Hauglands stärkstes Beispiel von 2016 auf [46116883/121066146](compact-minimum-overlap/compact-witnesses/README.md). Auf Pangs 4.816.896 Zellen verbessert eine [Regel für benachbarte Paare in 64 Bereichen](compact-minimum-overlap/pair-refinement.md) dessen Schranke um 2,66845 · 10⁻¹⁶. Die frühere Korrektur von 384 Einzelzellen erreichte 2,956 · 10⁻¹⁷. [Vollständige Gitterergebnisse](compact-minimum-overlap/results.tsv) · [Pang-Korrektur und exakter Bruch](compact-minimum-overlap/pang-refined.txt)
- **Folgerung.** Die Häufung gerader Verschiebungen an der Spitze der exakten Korrelation motiviert alternierende Übertragungen. Ob die Regel auf einem anderen Ausgangszeugen einen Vorteil bringt, erfordert eine neue vollständige Prüfung. Die kompakte symmetrische Regelfamilie und die lokale Suche am bestehenden Zeugen besitzen unterschiedliche Beschreibungskosten.

- [`OverlapExchange.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/OverlapExchange.java#L36) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/OverlapExchange.java | public static long[] refinePairs(long[] heights, long denominator, long scale, long... coefficients) { -->
- [`CompactOverlapSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/CompactOverlapSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/CompactOverlapSearch.java | public final class CompactOverlapSearch { -->
- [`LongOverlapVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/LongOverlapVerifier.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/LongOverlapVerifier.java | public final class LongOverlapVerifier { -->
- [`MinimumOverlapTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/signals/MinimumOverlapTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/signals/MinimumOverlapTest.java | class MinimumOverlapTest { -->

## Binäre Signale mit ganzen Spektralintervallen entwerfen

- **Hypothese.** Eine endliche quellgesteuerte Vorzeichensuche kann Korrelationsenergie minimieren und zugleich unabhängig geprüfte Frequenzschranken liefern.
- **Umsetzungsstand.** `BinarySignalSearch` enumeriert alle vollständigen +/-1-Belegungen unter signierter Summen- und Wechselvorgabe. `BinarySignalVerifier` rekonstruiert Korrelationen und die Chebyshev-Identität und prüft die vollständige dyadische Bernstein-Überdeckung. Nur eine getrennte vollständige Enumeration bestätigt das endliche Optimum. Das SDK übernimmt Kandidaten- und Ressourcenetats.
- **Befund.** Unabhängige vollständige Referenzen stimmen für Längen eins bis acht überein. Das Beispiel Länge sieben liefert Energie drei und Potenzintervall [1,787/80] bei 128 Kandidaten, 121947 Such- und 15848 erneuten Prüfeinheiten. Der balancierte Sechserfall mit zwei bis vier Wechseln liefert Energie sieben bei 64 Belegungen, davon 16 zulässig. [Vertrag und Reproduktion](certified-signal-design.md)
- **Folgerung.** Für begrenzte endliche Signalentwürfe einsetzen. Ein Frequenzraster ersetzt keinen Kontinuumsbeleg; ein Kandidatenstopp beweist keine Minimalität. Die Enumeration bleibt exponentiell, und der Energiegewinn ist keine asymptotische Flachheitsaussage.

- [`BinarySignalSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/BinarySignalSearch.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/BinarySignalSearch.java | public final class BinarySignalSearch { -->

- [`BinarySignalVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/BinarySignalVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/signals/BinarySignalVerifier.java | public final class BinarySignalVerifier { -->

- [`BinarySignalSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/signals/BinarySignalSearchTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/signals/BinarySignalSearchTest.java | class BinarySignalSearchTest { -->

- [`BinarySignalCertificateTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/signals/BinarySignalCertificateTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/signals/BinarySignalCertificateTest.java | class BinarySignalCertificateTest { -->

## Günstigere Polynompläne unter Operatorfehlern suchen

- **Hypothese.** Quellabgeleitete Polynomvorschläge und eine endliche rationale Koeffizientensprache können günstigere ausführbare Matrixpläne liefern, wenn ihr Fehler unabhängig auf der gesamten angegebenen Domäne geprüft wird.
- **Umsetzungsstand.** `PolynomialApproximationSearch` kombiniert Abschneiden, exakte Interpolation und Koeffizientenwörter. Der eigene Prüfer bestätigt für Einzelmatrizen exakte PSD-Normbelege und für Eintragsboxen numerische Wertebereichseinschließungen samt Bernstein-Positivität mit der sicheren Crouzeix–Palencia-Konstante 5/2. `RationalHornerPlan` prüft die konkrete Matrix und führt den freigegebenen Plan exakt rational aus; das SDK delegiert.
- **Befund.** Auf einer nichtnormalen Zweiermatrix findet die endliche Sprache für A³ den exakten Plan 12A−16I: die dichten skalaren Kosten fallen von (20 Multiplikationen,12 Additionen) auf (8,4), bei 4020 Such- und 578 Prüfeinheiten. Eine ganze Eintragsbox erlaubt für 1+A+A² bei Fehlergrenze eins den konstanten Plan; die Nullfehlerkontrolle behält das Original. Zwölf weitere dichte nichtnormale Matrizen, unabhängige Identitäten und Belegmutationen kontrollieren die Allgemeinheit. [Vertrag, Domäne und Reproduktion](certified-signal-design.md)
- **Folgerung.** Die Domäne und der Fehler relativ zum Referenzpolynom gehören zum Beleg. Eine erschöpfte Vorschlagssprache garantiert keine globale Minimalität; exakte rationale Anwendung liefert ohne weiteren Beweis keine Gleitkommaschranke.

- [`PolynomialApproximationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationSearch.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationSearch.java | public final class PolynomialApproximationSearch { -->

- [`PolynomialApproximationVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationVerifier.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationVerifier.java | public final class PolynomialApproximationVerifier { -->

- [`RationalHornerPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/approximation/RationalHornerPlan.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/approximation/RationalHornerPlan.java | public final class RationalHornerPlan { -->

- [`PolynomialApproximationSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationSearchTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationSearchTest.java | class PolynomialApproximationSearchTest { -->

- [`PolynomialApproximationCertificateTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationCertificateTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/approximation/PolynomialApproximationCertificateTest.java | class PolynomialApproximationCertificateTest { -->

## Numerische LP-Vorschläge in exakte Belege überführen

- **Hypothese.** Ein bereits verfügbarer numerischer Lösungsvorschlag kann die Zeit bis zum exakt geprüften LP-Beleg verkürzen. Falls der Vorschlag erst berechnet werden muss, gehören seine Kosten in den Vergleich.
- **Umsetzungsstand.** Der SDK-Einstieg rekonstruiert primale und duale Koordinaten für ein Optimum oder einen Farkas-Zeugen für Unzulässigkeit. Jede Nennerstufe prüft einen Kandidaten am rationalen Original.
- **Befund.** Alle 60 SciPy/HiGHS-Vorschläge aus drei generierten Fallfamilien ergaben unabhängig bestätigte exakte Belege. Im JMH-Mittel dauerten die numerische Vorschlagserzeugung und die exakte Nachprüfung im skalierten SciPy-Beispiel 51,06 µs gegenüber 64,84 µs für den exakten Simplex. Im kleinen Transportfall waren es 153,33 µs gegenüber 2.344,73 µs. Die Tests behandeln auch falsche Multiplikatoren, Restfehler und Budgetabbruch. [Vertrag und Reproduktion](linear-program-search.md#numerische-solver-ergebnisse-über-das-java-sdk-nachprüfen)
- **Folgerung.** Für Verbraucher mit vorhandenen numerischen Lösungen steht ein eigener Prüfpfad zur Verfügung. Die Wahl des Lösungsverfahrens hängt auch von den Kosten der Vorschlagserzeugung ab.

- [`LinearProgramReconstruction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramReconstruction.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramReconstruction.java | public final class LinearProgramReconstruction { -->

## LP-Belege erzeugen, auf der Originalquelle prüfen und ihren Träger reduzieren

Diese Grundlage wird auch für [Matching-Schranken mit Kantenkonflikten](conflict-matching.md) genutzt.

- **Hypothese.** Aus den LP-Ausgabeformen der Familie 380 lässt sich ein begrenzter gemeinsamer Zertifikatsvertrag mit kleinerem Farkas-Träger gewinnen.
- **Umsetzungsstand.** Ein begrenzter exakter Zwei-Phasen-Simplex erzeugt Unzulässigkeitsbelege, primal-duale Optima oder zulässige Strahlen mit Einheitsgewinn. Freie Variablen, Entartung und lineale zulässige Mengen sind zugelassen. Bestehende separate Prüfer rechnen die Ausgabe nach. Der Verbraucher `AffineImplication` belegt eine affine Folgerung oder liefert einen konkret zulässigen Gegenpunkt; ein eigener Prüfer bindet auch die angefragte Schranke. Die bestehende Farkas-Trägerreduktion bleibt nutzbar.
- **Befund.** Die neuen Tests vergleichen 243 Intervall- und 48 gekoppelte Boxprobleme mit unabhängigen Ergebnissen und prüfen ursprüngliche Vorzeichen, Gegenpunkte, Quellenbindung und gemeinsame Ressourcen. Ein zusätzliches unabhängiges Review verglich 1.200 allgemeine LPs und affine Anfragen mit exakter Fourier–Motzkin-Elimination ohne Abweichung. Die frühere Trägerstudie mit 60 Widersprüchen und ihren Kosten bleibt in [LP-Zertifikate](linear-program-certificates.md) dokumentiert. [Suchvertrag und Reproduktion](linear-program-search.md). Ein separater Consumer übersetzt zwei veröffentlichte MONGOOSE-Lehrnetzwerke in vier rationale LPs. Die tatsächlich erzeugten Zeugen belegen Optima 5, 10 und 0 sowie Unzulässigkeit unter einer zusätzlichen positiven Wachstumsvorgabe. Eine unabhängige Prüfung rekonstruiert die Originalquelle und kontrolliert Skalarprodukte; SciPy/HiGHS bestätigt sämtliche Klassifikationen und Optima. Manipulierte Quellen und Zeugen werden abgewiesen, Budgetabbrüche bleiben offen. [Modelle, Zertifikate und Grenzen](../forschungsnotizen/anwendungen/biology/README.md)
- **Folgerung.** Der Kern besitzt jetzt einen allgemeinen rationalen LP-Erzeuger mit expliziten Grenzen sowie einen echten Folgerungsverbraucher. Ein Stopp bleibt offen. Der Simplex implementiert nicht den stark polynomialen Algorithmus der Familie 380; der dünne Farkas-Träger bleibt eine obere Schranke, keine minimale Zeugenmenge.

- [`LinearProgramCertificates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramCertificates.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramCertificates.java | public final class LinearProgramCertificates { -->
- [`LinearProgramVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramVerifier.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramVerifier.java | public final class LinearProgramVerifier { -->
- [`FarkasSparsifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/FarkasSparsifier.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/FarkasSparsifier.java | public final class FarkasSparsifier { -->
- [`LinearProgramCertificatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/LinearProgramCertificatesTest.java#L25) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/LinearProgramCertificatesTest.java | class LinearProgramCertificatesTest { -->
- [`LinearProgramSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramSearch.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/LinearProgramSearch.java | public final class LinearProgramSearch { -->
- [`AffineImplication.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineImplication.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineImplication.java | public final class AffineImplication { -->
- [`AffineImplicationVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineImplicationVerifier.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/AffineImplicationVerifier.java | public final class AffineImplicationVerifier { -->
- [`LinearProgramSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/LinearProgramSearchTest.java#L26) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/LinearProgramSearchTest.java | class LinearProgramSearchTest { -->

## Matching-Schranken mit nachgewiesenen Kantenkonflikten

- **Hypothese.** Zusätzliche Unvereinbarkeiten zwischen Zuordnungen können Defizite beweisen, die der gewöhnliche kapazitätsbeschränkte Hall-Graph nicht erfasst.
- **Umsetzungsstand.** Der allgemeine Kern formuliert die endliche Matching-Relaxation mit expliziter Nichtnegativität im vorhandenen exakten LP-Suchpfad. Ein separater Prüfer kontrolliert nur nichtnegative Knotengewichte, Konfliktgewichte und ihre Deckung jeder Originalkante; er ruft keinen LP-Löser auf. Das SDK delegiert. Der Consumer begründet alle möglichen Kanten, Kapazität eins und jeden Konflikt.
- **Befund.** Zwei disjunkte unvereinbare Kanten ergeben obere Schranke eins gegenüber gewöhnlichem Matching zwei. Eine verträgliche Alternative verhindert das Defizit. Drei paarweise unvereinbare disjunkte Kanten ergeben `B=3/2` und ganzzahlige Schranke eins; bei vier solchen Kanten bleibt die Schranke zwei gegenüber tatsächlichem Optimum eins. Alle 113 Graph-/Konfliktkombinationen auf 2×2 Knoten wurden gegen unabhängige Teilmengen-Enumeration geprüft. [Vertrag und Reproduktion](conflict-matching.md)
- **Folgerung.** Der Kern liefert allgemeine, quellgebundene Schranken auch für konflikthaltige Zuordnungsprobleme. Der endliche Nutzen ist streng größer als beim reinen Hall-Graphen, die Relaxation aber nicht vollständig. Es folgt weder eine uniforme Greedy-Frist noch ein allgemeiner Laufzeitgewinn oder der stark polynomiale Algorithmus aus Familie 380.

- [`ConflictMatching.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatching.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatching.java | public final class ConflictMatching { -->
- [`ConflictMatchingVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatchingVerifier.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatchingVerifier.java | public final class ConflictMatchingVerifier { -->
- [`ConflictMatchingTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatchingTest.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatchingTest.java | class ConflictMatchingTest { -->
- [`ConflictMatchingAdversarialTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatchingAdversarialTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/combinatorics/ConflictMatchingAdversarialTest.java | class ConflictMatchingAdversarialTest { -->
- [`ConflictMatchingSdk.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/ConflictMatchingSdk.java#L10) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/combinatorics/ConflictMatchingSdk.java | public final class ConflictMatchingSdk { -->
- [`ConflictMatchingSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/combinatorics/ConflictMatchingSdkTest.java#L16) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/combinatorics/ConflictMatchingSdkTest.java | class ConflictMatchingSdkTest { -->

## Operatorreparatur mit vollständigen Anwendungskosten vergleichen

- **Hypothese.** Eine exakte Korrektur kleinen Ranges kann einen aus der Quelle gewonnenen einfachen Prädiktor zu einem günstigeren wiederverwendbaren Operatorplan ergänzen.
- **Umsetzungsstand.** Die automatische Suche bildet Null-, Einheits-, Diagonal- und Tridiagonalprädiktoren und faktorisiert deren Residuen exakt ohne vorgegebene Eigenbasis. Der separate Planprüfer expandiert `F=P+UV`. Ein geschlossener `PreparedOperator` führt geprüfte Pläne wiederholt aus. Direktrechnung und Kandidaten überspringen Null- und Einsmultiplikationen und verwenden gleiche Produkte aus Eingabekoordinate und Koeffizient über Ausgabezeilen hinweg wieder; sämtliche Suchversuche einschließlich verworfener Ränge werden bezahlt.
- **Befund.** Das neue ausführbare Modell benötigt für die dichte Rang-eins-Kontrolle 14 statt 28 Operationen und für Zentrierung in acht beziehungsweise 16 Dimensionen 16 statt 72 beziehungsweise 32 statt 272. Diagonale und eine feste dichte Zufallsmatrix behalten den direkten Plan. Die historischen spektralen und Hilfsregisterkontrollen bleiben im [Fachvertrag](operator-residual-repair.md). Die [lokale Laufzeitstudie zum früheren Quellstand](../../research/benchmarks/operator-residual-search/README.md) enthält die komplette Suche, wiederholte Anwendungen, Allokationen, eine rohe direkte Rechnung und eine spezialisierte Mittelwertformel.
- **Folgerung.** Quellengesteuerte Entdeckung, Wiederverwendung und starke direkte Kontrollen sind implementiert. Erwerbskosten müssen sich über Anwendungen amortisieren; eine bekannte fachliche Spezialformel kann günstiger bleiben. Die lokale Messung begründet weder einen allgemeinen Laufzeitgewinn noch die asymptotische Fourier-Aussage.

- [`OperatorResidualPlans.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/OperatorResidualPlans.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/OperatorResidualPlans.java | public final class OperatorResidualPlans { -->
- [`OccupiedWorkspace.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/OccupiedWorkspace.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/OccupiedWorkspace.java | public final class OccupiedWorkspace { -->
- [`OperatorResidualPlansTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/OperatorResidualPlansTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/OperatorResidualPlansTest.java | class OperatorResidualPlansTest { -->
- [`OperatorResidualSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/OperatorResidualSearch.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/OperatorResidualSearch.java | public final class OperatorResidualSearch { -->
- [`PreparedOperator.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/PreparedOperator.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/PreparedOperator.java | public final class PreparedOperator { -->
- [`OperatorResidualSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/OperatorResidualSearchTest.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/OperatorResidualSearchTest.java | class OperatorResidualSearchTest { -->

## Block- und Tensorprädiktoren aus der Originalmatrix entdecken

- **Hypothese.** Zusätzliche aus der Quelle gewonnene Block- und Tensorstrukturen können wiederverwendbare Operatorpläne günstiger machen als die bisherigen vier Prädiktoren.
- **Umsetzungsstand.** `StructuredOperatorSearch` bildet zusammenhängende und verschachtelte Blöcke sowie rationale Tensorfaktoren aus Quellkoordinaten. Die vorhandene exakte Residualfaktorisierung repariert jede Abweichung. Der unabhängige bestehende Planprüfer expandiert die gesamte Identität; die vorbereitete Ausführung verwendet genau die verglichenen sparsamen Stufen.
- **Befund.** Auf einer dichten Tensorquelle der Ordnung acht fallen die Anwendungskosten von direkt 120 und bisher ausgewählt 100 auf 78. Mit einer einzelnen Quellkorrektur werden aus 120 beziehungsweise 110 nun 87. Die Erwerbsarbeit steigt dabei von 25.049 auf 28.641 beziehungsweise von 25.345 auf 29.388. Acht weitere dichte Zufallsmatrizen, unabhängige Vektorprodukte, Ranggrenzen und Abbrüche bilden Gegenproben. [Vertrag und Reproduktion](structured-operator-discovery.md)
- **Folgerung.** Die Suche entdeckt zusätzliche ausführbare Struktur ohne gelieferte Faktoren. Endliche Grammatik, höherer Erwerb und ein arithmetisches Kostenmodell begrenzen die Aussage; das asymptotische Fourier-Theorem der Familie 379 folgt daraus nicht.

- [`StructuredOperatorSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/StructuredOperatorSearch.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/StructuredOperatorSearch.java | public final class StructuredOperatorSearch { -->
- [`StructuredOperatorSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/StructuredOperatorSearchTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/StructuredOperatorSearchTest.java | class StructuredOperatorSearchTest { -->

## Spektrale Batch-Reparatur mit wechselnden Ausnahmeträgern

- **Hypothese.** Prädiktoren, die je Frequenz nur an wenigen Batchpositionen abweichen, lassen sich durch komprimierte Prüfreihen exakt korrigieren, auch wenn die betroffenen Positionen wechseln.
- **Umsetzungsstand.** `SpectralBatchRepair` konstruiert rationale Hermite-Reparaturtabellen für Involutionen. Eine Quelle allein genügt zur begrenzten Eigenbasis- und Prädiktorsuche. Der unabhängige Prüfer rekonstruiert Spektren, Träger und Decodergleichungen. `PreparedSpectralBatch` führt die Prädiktoren, genau `2s` Analyse- und `2s` Synthesereihen sowie alle Korrekturen aus. Direkter Vergleich, gehaltene Pläne und verworfene Kandidaten teilen die Kosten- und Ressourcenregeln.
- **Befund.** Die Kontrolle mit drei wechselnden Trägern `{0}`, `{1}`, `{2}` liefert auf allen Koordinatenbasis-Batches und rationalen Werten exakt die direkte Ausgabe. Sie benötigt 158 gegenüber 18 Operationen. Im Zweierbatch mit oberer Bidiagonalbasis und sieben Einsen auf der Nebendiagonale kostet direkte Ausführung 78, die Auswertung in der Eigenbasis 92 Operationen. Die Auswahl behält in beiden Fällen den direkten Plan. Eine Basis mit Nebendiagonale $(-1,-1,2,-1,1,1,1)$ ergibt spektral 102 gegenüber 104 direkten Operationen. Alternative gültige Decoder, manipulierte Tabellen, Abbruch und gleichzeitig gehaltene Programme sind geprüft. [Beweis, Kosten und externe Reproduktion](spectral-matrix-composition.md)
- **Folgerung.** Die Reparatur ist als nachprüfbarer und ausführbarer Suchbaustein verfügbar. Der begrenzte rationale Vertrag und die kleinen Kontrollen begründen keinen allgemeinen Laufzeitgewinn oder den asymptotischen Fourier-Exponenten.

- [`SpectralBatchRepair.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/SpectralBatchRepair.java#L23) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/SpectralBatchRepair.java | public final class SpectralBatchRepair { -->
- [`SpectralBatchRepairVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/SpectralBatchRepairVerifier.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/SpectralBatchRepairVerifier.java | public final class SpectralBatchRepairVerifier { -->
- [`PreparedSpectralBatch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/PreparedSpectralBatch.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/PreparedSpectralBatch.java | public final class PreparedSpectralBatch { -->
- [`SpectralBatchRepairTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/SpectralBatchRepairTest.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/SpectralBatchRepairTest.java | class SpectralBatchRepairTest { -->

## Bilineare Programme durch lineare Unterpläne verbessern

- **Hypothese.** Ein gemeinsames bilineares Programm kann günstiger werden, wenn seine U/V/W-Stufen eigenständige Operator-Suchaufgaben bilden und geprüfte Residual- oder Spektralpläne wiederverwenden.
- **Umsetzungsstand.** `ComposedBilinearSearch` erwirbt oder prüft ein bilineares Programm und optimiert dessen drei Stufen. Der Gesamtprüfer rekonstruiert Tensor und Stufenquellen unabhängig; der vorbereitete Plan führt die gefundenen Verfahren tatsächlich aus. Erwerb, erfolglose Kinder, gehaltene Programme und Schlussprüfung teilen einen Etat. Die Kandidatengrenze zählt die dokumentierten obersten Vorschlagsplätze.
- **Befund.** Für den komponentenweisen Produktplan zweier in acht Dimensionen zentrierter Vektoren sinken die vollständigen sparsamen Modellkosten von 152 auf 40 je Paar. Sowohl die direkten Stufen als auch die Residualpläne führen identische Skalierungen einer Eingabekoordinate nur einmal pro Matrixanwendung aus. Die Erwartungswerte werden über eine unabhängige Mittelwertformel geprüft. Eine zusätzlich eingereichte, nicht gewinnende Spektralstufe mit `s=1` wird innerhalb eines bilinearen Batches tatsächlich ausgeführt; automatische Auswahl behält im separaten Kontrollfall den günstigeren direkten Plan. Rechteckige Stufen, Rang null, Manipulationen, exakte Budgetgrenzen und Abbruch sind abgedeckt. [Vertrag und Reproduktion](spectral-matrix-composition.md)
- **Folgerung.** Die Suchverfahren sind ausführbar kombinierbar. Die finite Policy und das erworbene oder gelieferte Startprogramm begrenzen den Anspruch. Arithmetische Modellverbesserungen benötigen eine eigene Amortisations- und Laufzeitprüfung beim Consumer.

- [`ComposedBilinearSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearSearch.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearSearch.java | public final class ComposedBilinearSearch { -->
- [`ComposedBilinearVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearVerifier.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearVerifier.java | public final class ComposedBilinearVerifier { -->
- [`ComposedBilinearPrepared.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearPrepared.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearPrepared.java | public final class ComposedBilinearPrepared { -->
- [`ComposedBilinearSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearSearchTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearSearchTest.java | class ComposedBilinearSearchTest { -->
- [`ComposedBilinearSpectralTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearSpectralTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/algebra/ComposedBilinearSpectralTest.java | class ComposedBilinearSpectralTest { -->

## Rationale geordnete Formeln an Skalar- und Matrixzentren vergleichen

- **Hypothese.** Die affine Blockrealisierung ermöglicht einen endlichen Invarianzbeleg auch dann, wenn ein gemeinsames definiertes Zentrum erst in höherer Matrixordnung existiert.
- **Umsetzungsstand.** Die vorhandene Skalarpolicy bleibt erhalten. Eine zusätzliche endliche Matrixpolicy enumeriert Einträge generisch über vorgegebenen Ordnungen. Die Raumprüfung verwendet alle Variablen und Matrixeinheiten. Der unabhängige Prüfer kontrolliert Invarianz und Nullbeobachtung in Originalkoordinaten oder wertet einen Gegenzeugen an beiden ursprünglichen Bäumen aus. Quellrealisierungen, erfolglose Zentren und Abschlussprüfung teilen ein Budget; die gesamte Zentrumsbelegung ist gebunden.
- **Befund.** Für `H=XY-YX` bleibt `H⁻¹H=I` an jedem Skalarzentrum undefiniert, wird aber an einem definierten Zentrum der Ordnung zwei universell bestätigt. `H⁻¹` und `-H/4` stimmen an einem Zentrum überein und erhalten dennoch einen Gegenzeugen. Die Gegenkontrolle `[[X,Y]²,X]`, die in Ordnung zwei identisch null ist, wird korrekt als nichtuniversell erkannt. Ursprüngliche Inversenbedingungen, Offdiagonalen, begrenzte Suche und der Zentrumsetat vor einer übergroßen Folgeordnung sind geprüft. [Matrixbeweis und Reproduktion](spectral-matrix-composition.md), [historische Skalarkontrollen](rational-formula-realization.md).
- **Folgerung.** Höhere Zentren erschließen bisher offene rationale Formeln. Der Beleg gilt auf dem gemeinsamen ursprünglichen Definitionsbereich in allen Matrixordnungen; endliche Gittererschöpfung bleibt offen. Eine universelle Trefferliste wird nicht konstruiert.

- [`RationalFormulaComparison.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaComparison.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaComparison.java | public final class RationalFormulaComparison { -->
- [`RationalFormulaCenterSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaCenterSearch.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaCenterSearch.java | public final class RationalFormulaCenterSearch { -->
- [`RationalFormulaMatrixComparison.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaMatrixComparison.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaMatrixComparison.java | final class RationalFormulaMatrixComparison { -->
- [`RationalFormulaMatrixComparisonTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaMatrixComparisonTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaMatrixComparisonTest.java | class RationalFormulaMatrixComparisonTest { -->
- [`RationalFormulaMatrixCenterSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaMatrixCenterSearchTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaMatrixCenterSearchTest.java | class RationalFormulaMatrixCenterSearchTest { -->
- [`RationalFormulaComparisonTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaComparisonTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaComparisonTest.java | class RationalFormulaComparisonTest { -->
- [`RationalFormulaCenterSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaCenterSearchTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/noncommutative/RationalFormulaCenterSearchTest.java | class RationalFormulaCenterSearchTest { -->

## Primkörperfaktoren samt Vielfachheiten unabhängig rekonstruieren

- **Hypothese.** Der bestehende quadratfreie Berlekamp-Pfad lässt sich durch Ableitung/GGT und Frobenius-Wurzeln auf alle zulässigen Nichtnull-Eingaben erweitern.
- **Umsetzungsstand.** Ein separater Einstieg liefert Einheit und Faktoren mit Exponenten. Der Prüfer bindet die ursprüngliche Quelle, kontrolliert die Irreduzibilität und multipliziert alles unabhängig zurück. Bestehende quadratfreie und Hensel-Schnittstellen bleiben erhalten.
- **Befund.** Sämtliche 143 Nichtnull-Polynome über F2 bis Grad fünf beziehungsweise F3 bis Grad drei bestehen unabhängige Rekonstruktion und Probedivision. Die gemischte Grad-sieben-Kontrolle zerfällt in Vielfachheiten drei und zwei; vollständige Erzeugung/Prüfung kostet 610, erneute Prüfung 194 Arbeitseinheiten. [Vertrag, Grenzen und Reproduktion](prime-field-multiplicities.md)
- **Folgerung.** Der begrenzte Primkörpervertrag ist erweitert. Die Feld-Enumerationsgrenze und Arbeitsgrenze bleiben wirksam; der große-Primzahl-Algorithmus aus Familie 142 und dessen Bitkomplexität werden nicht beansprucht.

- [`PrimeFieldMultiplicity.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/PrimeFieldMultiplicity.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/PrimeFieldMultiplicity.java | public final class PrimeFieldMultiplicity { -->
- [`PrimeFieldMultiplicityTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/PrimeFieldMultiplicityTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/PrimeFieldMultiplicityTest.java | class PrimeFieldMultiplicityTest { -->

## Polynome über großen Primmoduli praktisch faktorisieren

- **Hypothese.** Ein echter `BigInteger`-Primkörpervertrag mit Quadratfrei-, Grad- und Gleichgradzerlegung ermöglicht praktische Faktorisierung oberhalb des bisherigen `int`-Bereichs ohne Aufzählung aller Feldelemente.
- **Umsetzungsstand.** `BigPrimeField` trennt deterministisch bestätigte kleine Primzahlen von ausdrücklich angenommenen großen Primmoduli. Der neue Erzeuger kombiniert SFD, DDF und begrenzte randomisierte EDF. Ein unabhängig implementierter dichter Prüfer kontrolliert Quellenbindung, Rabin-Irreduzibilität, Einheit und Vielfachheiten sowie die vollständige Rückmultiplikation. Ein gemeinsames Budget bezahlt Suche und Abschlussprüfung.
- **Befund.** 143 kleine Polynome werden unabhängig probedividiert; neun konkrete Faktorisierungen stimmen mit SymPy überein, darunter ein 381-Bit-Modulus und Gleichgradfaktoren. Ein separates Review kontrollierte weitere 2.165 Irreduzibilitätsfälle und 180 zusammengesetzte Faktorisierungen ohne mathematische Abweichung. Quellen-/Körperverwechslung, Charakteristik zwei, mehrfache Faktoren und Ressourcenstopps sind getestet. [Vertrag und Reproduktion](large-prime-factorization.md)
- **Folgerung.** `COMPLETE_CONDITIONAL` behält eine unbewiesene Primannahme ausdrücklich bei; ein endlicher Miller–Rabin-Screen ist kein Primbeweis. Die Standardalgorithmen liefern einen brauchbaren separaten Pfad, beanspruchen aber weder die Deterministik noch die Bitkomplexität aus Familie 142. Der bisherige kleine Primkörperpfad bleibt erhalten.

- [`BigPrimeField.java`](../../regelsuche-core/src/main/java/de/regelsuche/polynomial/BigPrimeField.java#L14) <!-- strategy-code: regelsuche-core/src/main/java/de/regelsuche/polynomial/BigPrimeField.java | public final class BigPrimeField implements ExactField<BigInteger> { -->
- [`LargePrimeFactorization.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/LargePrimeFactorization.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/LargePrimeFactorization.java | public final class LargePrimeFactorization { -->
- [`LargePrimeFactorizationVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/LargePrimeFactorizationVerifier.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/polynomial/LargePrimeFactorizationVerifier.java | public final class LargePrimeFactorizationVerifier { -->
- [`LargePrimeFactorizationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/LargePrimeFactorizationTest.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/polynomial/LargePrimeFactorizationTest.java | class LargePrimeFactorizationTest { -->

## Schwach reversible Realisierungen auf Parameterboxen suchen

- **Hypothese.** Eine endliche Suche nach Reaktionsträgern kann aus einer gegebenen Massenwirkungs-ODE ein schwach reversibles Netz gewinnen, dessen affine Raten auf einer ganzen Parameterbox positiv sind.
- **Umsetzungsstand.** `MassActionRealization` enumeriert gerichtete Kantenteilmengen eines expliziten Komplexpools oder prüft einen gelieferten Trägerkatalog. Pro Ausgangskomplex gewinnt der exakte LP-Kern gemeinsame affine Raten mit positivem Mindestwert. `MassActionVerifier` rekonstruiert Vektorfeldkoeffizienten, prüft tatsächliche Ratenminima und Rückwege und vergleicht die stöchiometrischen Spannräume unabhängig von der LP-Suche. Das SDK begrenzt Kandidaten, Arbeit, gehaltene Zellen, Zeit und Abbruch.
- **Befund.** Die automatische Suche gewinnt für die zwei Spezies A/B aus drei Ausgangsreaktionen den reversiblen Träger `2A <-> A+B` mit Raten `k` und `a-b`, beide mindestens eins auf der angegebenen Box. Ein anderer dreispeziesiger Zyklus und ein unterbestimmtes System mit Mindestwert 1/2 sind zusätzliche Kontrollen. Geänderte Felder, Raten, Parameterboxen, Spannräume und fehlende Rückwege werden abgewiesen. [Vertrag, Beispiele und Grenzen](cross-domain-certificates.md#1-parametrische-reaktionsnetze)
- **Folgerung.** Der Baustein kann strukturelle Ersatznetze in der endlichen affinen Sprache finden und prüfen. Die Quellenkomplexe und Suchgrenzen bleiben Voraussetzungen. Ein erschöpfter Trägerkatalog belegt keine allgemeine Nichtrealisierbarkeit; aus dynamischer Äquivalenz folgt kein identischer chemischer Mechanismus.

- [`MassActionRealization.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/MassActionRealization.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/MassActionRealization.java | public final class MassActionRealization { -->
- [`MassActionVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/MassActionVerifier.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/MassActionVerifier.java | public final class MassActionVerifier { -->
- [`MassActionRealizationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/reactions/MassActionRealizationTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/reactions/MassActionRealizationTest.java | class MassActionRealizationTest { -->

## Polynombeobachtungen für verschiedene Sprunggeneratoren entdecken

- **Hypothese.** Eine generische Suche durch Monome steigenden Gesamtgrads kann gleiche Drifts von unterschiedlichen stochastischen Generatoren unterscheiden und vollständige Gleichheit in einer vereinbarten endlichen Gradklasse bestätigen.
- **Umsetzungsstand.** `JumpObservationSearch` expandiert die Generatoren beliebiger gelieferter chemischer Netze mit konstanten nichtnegativen rationalen Raten und Falling-Factorial-Intensitäten. `JumpObservationVerifier` prüft Trennzeugen durch direkte zulässige Sprünge und Gradgleichheit durch unabhängige Enumeration mit vollständigem Interpolationsgitter. Beide Quellen und die gesamte Beobachtungsklasse sind gebunden; alle Ressourcen einschließlich der verschachtelten Prüfung teilen ein Budget.
- **Befund.** Beim Drei-Reaktions-Paar mit k=1, a=3, b=1 ist Grad eins vollständig gleich; im Grad zwei findet die Suche automatisch A² mit Generatorwerten 8 und 6 bei (1,1). Eine andere Geburtsfamilie liefert X² mit Werten 2 und 4 am Randzustand null. Umbenennung, andere Reaktionslisten desselben Generators, Nullraten, Mutationen und Ressourcenstopps sind geprüft. [Vertrag, genaue Arbeitszähler und Reproduktion](observation-synthesis.md)
- **Folgerung.** Die endliche Beobachtungsklasse liefert allgemeine quellgebundene Diagnosebelege. Gradgleichheit beweist keine Gleichheit aller Prozessgesetze; der Zustandsraum ist das gesamte nichtnegative Gitter. Sparse Expansion und vollständige Prüfgitter können die Ressourcen überschreiten.

- [`JumpObservationSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/JumpObservationSearch.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/JumpObservationSearch.java | public final class JumpObservationSearch { -->
- [`JumpObservationVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/JumpObservationVerifier.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/reactions/JumpObservationVerifier.java | public final class JumpObservationVerifier { -->
- [`JumpObservationSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/reactions/JumpObservationSearchTest.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/reactions/JumpObservationSearchTest.java | class JumpObservationSearchTest { -->

## Gewichtete endliche Pläne gegen deterministische Zuordnungen prüfen

- **Hypothese.** Ein exakter Transportplan und duale Potentiale können einen Vorteil gemischter Zuordnungen belegen, der bei einer Suche ausschließlich nach deterministischen Abbildungen unzugänglich bleibt.
- **Umsetzungsstand.** `FiniteTransport` übersetzt beliebige endliche rationale Marginalen und erlaubte Kostentupel in das vorhandene LP. Der eigene Prüfer kontrolliert Originalmarginalen, nichtnegative Gewichte, alle dualen Ungleichungen und gleiche Ziele ohne LP-Rekonstruktion. Eine separat begrenzte vollständige Enumeration berechnet das beste deterministische Bild der ersten Marginalen.
- **Befund.** Drei faire binäre Marginalen mit Paritätskosten besitzen einen gemischten Optimalwert null; alle 16 erlaubten Tupelzuordnungen ergeben als bestes deterministisches Ergebnis 1/2. Eine Kontrolle mit konstanten Kosten lässt beide Verfahren gleichziehen. 25 vorzeichenbehaftete 2×2-Probleme stimmen mit einer unabhängigen Endpunktformel überein; ein dünner viermarginaler Fall hat erzwungene Kosten 1/4. [Vertrag und Reproduktion](cross-domain-certificates.md#2-endlicher-mehrmarginaltransport)
- **Folgerung.** Gemischte endliche Optimierer sind ein allgemeiner Suchgegenstand mit exakter Optimalitätskontrolle. Die deterministische Gegenprobe bleibt exponentiell begrenzt. Weder ein aufgeteilter Einzelplan noch die Lösung einer Diskretisierung beweist eine kontinuierliche Monge-Aussage.

- [`FiniteTransport.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/transport/FiniteTransport.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/transport/FiniteTransport.java | public final class FiniteTransport { -->
- [`FiniteTransportVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/transport/FiniteTransportVerifier.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/transport/FiniteTransportVerifier.java | public final class FiniteTransportVerifier { -->
- [`FiniteTransportTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/transport/FiniteTransportTest.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/transport/FiniteTransportTest.java | class FiniteTransportTest { -->

## Informationsrangfolgen unter veränderten Quellenbedingungen belegen

- **Hypothese.** Quellenkorrelation kann die Rangfolge boolescher Beobachtungen ändern; garantierte Informationsintervalle können diese Änderung ohne Rundungsentscheidung belegen.
- **Umsetzungsstand.** `FiniteInformation` bildet gemeinsame rationale Verteilungen aus Quelle, Kanal und Beobachtung. Eine geometrisch begrenzte Logarithmusreihe liefert einschließende Intervalle in Bit. Der eigene Prüfer rekonstruiert die gemeinsame Verteilung in anderer Summationsordnung und prüft das ausgegebene Intervall. Der Vergleich verlangt getrennte Intervalle; Überlappung bleibt unentschieden.
- **Befund.** Bei drei unabhängigen fairen Eingabebits und Fehlerrate 1/10 liegt die Koordinate in [0.53100,0.53101] Bit, die Mehrheit in [0.45724,0.45725]. Eine Quelle aus einem latenten fairen Bit mit privaten Fehlern 1/10 kehrt dies um: [0.64704,0.64705] gegen [0.70868,0.70869]. Acht Reihenterme reichen. Exakte 0-/1-Bit-Kontrollen, verzerrte Quellen, ein unabhängiger ganzzahliger Entropievergleich und eine Restglied-Mutation sichern den Rechenweg ab. [Intervallbeweis und Reproduktion](cross-domain-certificates.md#3-informationsvergleiche-mit-garantierten-intervallen)
- **Folgerung.** Konkrete Annahmen über Quelle und Kanal lassen sich als Teil eines überprüfbaren Funktionsvergleichs behandeln. Die zwei angefragten Beobachtungen bilden kein vollständiges Suchinventar; die API behauptet keine allgemeine optimale boolesche Funktion.

- [`FiniteInformation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/FiniteInformation.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/FiniteInformation.java | public final class FiniteInformation { -->
- [`FiniteInformationVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/FiniteInformationVerifier.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/FiniteInformationVerifier.java | public final class FiniteInformationVerifier { -->
- [`FiniteInformationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/information/FiniteInformationTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/information/FiniteInformationTest.java | class FiniteInformationTest { -->

## Boolesche Beobachtungen aus rationalen Quellen synthetisieren

- **Hypothese.** Die vollständige Enumeration einer kleinen Booleschen Tabellenklasse kann bei wechselnden Quellen und Kanälen die beste Informationsbeobachtung selbst gewinnen und ihre Epsilon-Optimalität ohne Rundungsentscheidung prüfen.
- **Umsetzungsstand.** `InformationSynthesis` erzeugt alle Tabellen mit festem erstem Ausgabebit als gerechtfertigte Komplementvertreter, verwendet garantierte rationale Informationsintervalle und bindet Quelle, Kanal, Klasse, Präzision und Epsilon. Der unabhängige Prüfer dekodiert jede erwartete Tabelle, kontrolliert die Einzelbelege und rekonstruiert globale Schranken, Vollständigkeit und strikte Vergleiche. Ein unvollständiges Präfix behält ein Bit als globale Obergrenze.
- **Befund.** Alle 128 Vertreter der unabhängigen fairen Drei-Bit-Quelle liefern ein Optimum in [0.53100440,0.53100441] Bit; bei der latenten Quelle ergibt sich [0.70868738,0.70868739]. Ein asymmetrischer Drei-Atom-Kanal ergibt [0.42561786,0.42561787]. Eine unabhängige Gleitkommareferenz und vollständige exakte Einzelanalysen aller 256/256/8 Tabellen bestätigen die Werte. Die strikte Aussage bleibt bei Koordinatengleichständen offen. [Klassenvertrag, Vergleichskosten und Reproduktion](observation-synthesis.md)
- **Folgerung.** Die API erweitert vorgegebene Funktionsvergleiche zur echten endlichen Synthese. Vollständigkeit, Epsilon-Optimalität und striktes Optimum sind getrennte Aussagen. Die Suche ist eine kleine exakte Referenz; weder ein Ressourcenstopp noch eine endliche Dimension begründen einen universellen Optimalitätssatz.

- [`InformationSynthesis.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/InformationSynthesis.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/InformationSynthesis.java | public final class InformationSynthesis { -->
- [`InformationSynthesisVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/InformationSynthesisVerifier.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/information/InformationSynthesisVerifier.java | public final class InformationSynthesisVerifier { -->
- [`InformationSynthesisTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/information/InformationSynthesisTest.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/information/InformationSynthesisTest.java | class InformationSynthesisTest { -->

## Endliche positive Spektren durch rationale Faktoren begrenzen

- **Hypothese.** Exakte PSD-Zeugen für H und H²−gamma H können einen spektralen Abstand zu null nachweisen, ohne numerische Eigenwerte als Beleg zu verwenden.
- **Umsetzungsstand.** `FiniteSpectralGap` konstruiert rationale LDL-Faktoren oder prüft eine endliche Liste von Schranken. Der unabhängige Prüfer multipliziert beide Faktorisierungen auf der gebundenen Originalmatrix aus und zählt anhand der nichtnegativen Diagonalgewichte positive und verschwindende Eigenwerte. Ein Nulloperator wird ausdrücklich ausgewiesen.
- **Befund.** Der Dreierpfad erhält Schranke eins und weist 3/2 zurück. Eine rationale Matrixfamilie mit unabhängig bekannten Eigenwerten bestätigt gültige und übergroße Schranken. Der externe Viererzyklus wählt aus [1,2,3] die Schranke zwei und belegt Rang drei bei einer Nullrichtung. Quellenwechsel, verfälschte Faktoren, unvollständige Suche und Ressourcenabbrüche sind Gegenkontrollen. [Beweis und Reproduktion](cross-domain-certificates.md#4-endliche-spektrallücken)
- **Folgerung.** Der Baustein stellt endliche Lücken- und Rangzertifikate für weitere Modelladapter bereit. Eine gleichmäßige Schranke über Systemgrößen, eine fermionische Relation oder ein thermodynamischer Grenzübergang benötigt zusätzliche Beweise.

- [`FiniteSpectralGap.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/FiniteSpectralGap.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/FiniteSpectralGap.java | public final class FiniteSpectralGap { -->
- [`FiniteSpectralGapVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/FiniteSpectralGapVerifier.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/positivity/FiniteSpectralGapVerifier.java | public final class FiniteSpectralGapVerifier { -->
- [`FiniteSpectralGapTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/FiniteSpectralGapTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/positivity/FiniteSpectralGapTest.java | class FiniteSpectralGapTest { -->

## Rekursive Baumflüsse für sämtliche Tiefen synthetisieren

- **Hypothese.** Eine endliche Grammatik geometrisch verteilter Verzweigungen kann positive Flüsse mit einem exakten Beleg der gesamten unendlichen Strahlenergie finden.
- **Umsetzungsstand.** `RecursiveTreeCapacity` sucht Verzweigung, Verstärkung und Abstände. Der unabhängige Prüfer bestätigt Flusserhaltung und eine geometrische Reihe beziehungsweise eine gültige Majorante. Beide Regeln gelten für jede Tiefe der ausdrücklich beschriebenen Familie.
- **Befund.** Zwölf Kandidaten bei λ=1/2 liefern Höchstverzweigung acht mit Potentialschranke 1/2; die unabhängige Teilsumme bis Tiefe 127 ist 127/256. Eine zweite kritische und eine überkritische Familie, der erfolglose reguläre kritische Baum, Mutationen und Ressourcenstopps sind geprüft. [Beweis und Reproduktion](certified-family-design.md#1-rekursive-baumkapazität)
- **Folgerung.** Der Beleg erfasst eine unendliche Familie innerhalb einer begrenzten Strukturgrammatik. Ein zusätzliches Kanalrekonstruktionstheorem wird nicht durch einen endlichen Test ersetzt; eine vollständige Suche über alle Bäume ist nicht implementiert.

- [`RecursiveTreeCapacity.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/trees/RecursiveTreeCapacity.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/trees/RecursiveTreeCapacity.java | public final class RecursiveTreeCapacity { -->
- [`RecursiveTreeCapacityVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/trees/RecursiveTreeCapacityVerifier.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/trees/RecursiveTreeCapacityVerifier.java | public final class RecursiveTreeCapacityVerifier { -->
- [`RecursiveTreeCapacityTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/trees/RecursiveTreeCapacityTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/trees/RecursiveTreeCapacityTest.java | class RecursiveTreeCapacityTest { -->

## Gitterpotentiale mit überprüften unendlichen Energiesummen entwerfen

- **Hypothese.** Eine Koeffizientensuche kann energetische Unterschiede ganzer unendlicher Gitter mit kontrolliertem Rest belegen.
- **Umsetzungsstand.** `LatticeEnergySearch` sucht inverse Potenzmischungen bei gleicher Gitterdichte. Eine exakte Koerzivitätsprüfung, endliche Quadratsummen und eine analytische Schalenmajorante liefern Energiebänder. Der unabhängige Prüfer rekonstruiert Schalen und alle Vergleichsbedingungen. Eine positive Potentialklassenerkennung macht ihre externe Dreiecksgitter-Theoremabhängigkeit ausdrücklich sichtbar.
- **Befund.** Die Grammatik {-1,0,1} für t⁻³ belegt zugunsten des Quadratgitters mehr als zehn Energieeinheiten Abstand gegenüber diag(1/2,2), bei Radius vier. Der vertauschte Zielvergleich findet einen negativen Koeffizienten. Größere unabhängige Teilsummen, falsche Reste, geänderte Dichte und versteckte Theoremabhängigkeit sind Gegenkontrollen. [Vertrag und Reproduktion](certified-family-design.md#2-unendliche-gitterenergien-und-wechselwirkungsentwurf)
- **Folgerung.** Ein gefundener Entwurf gilt für die angegebenen Konkurrenten und Potentiale. Physikalische Stabilität, globale Konfigurationsoptimalität und die externe universelle Optimalität werden nicht als Ergebnis der endlichen Suche ausgegeben.

- [`LatticeEnergySearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/materials/LatticeEnergySearch.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/materials/LatticeEnergySearch.java | public final class LatticeEnergySearch { -->
- [`LatticeEnergyVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/materials/LatticeEnergyVerifier.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/materials/LatticeEnergyVerifier.java | public final class LatticeEnergyVerifier { -->
- [`LatticeEnergySearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/materials/LatticeEnergySearchTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/materials/LatticeEnergySearchTest.java | class LatticeEnergySearchTest { -->

## Lokale Projektorbelege auf alle Ringlängen übertragen und Zustände komprimiert prüfen

- **Hypothese.** Ein kontrollierter lokaler Spektralbeleg kann über ein nachgewiesenes Zählargument eine uniforme Familienschranke liefern; Transfermatrizen können anschließend Norm, Energie und Grundraumfehler eines komprimierten Zustands prüfen.
- **Umsetzungsstand.** `LocalProjectorChains` sucht exakte lokale Lücken und leitet das Knabe-Kriterium für alle Ringlängen ab 2m−1 her. Positive unabhängig variierende Kopplungen einer Box sind eingeschlossen. `MatrixProductStates` sucht rationale Tensoreneinträge und Wortrekurrenzen; getrennte Prüfer rekonstruieren lokale Quellen, Transfers, Lücken und nichtverschwindende Grundzustandsfamilien.
- **Befund.** Der nichtkommutierende AKLT-Projektor erhält aus vier Plätzen die Schranke 1/10 für alle Ringe ab sieben Plätzen. Ein rationaler AKLT-MPS mit zwanzig Spins hat Energie null. Ein GHZ-Verbraucher mit einer Million Spins wird bei Bindungsdimension zwei exakt kontrahiert und zusätzlich als nichtverschwindende Familie belegt. Eine unabhängige vollständige Sechs-Spin-Enumeration bestätigt Norm, Energie und eine Grundraumgewichtsschranke von 2/5 für einen angenäherten Zustand. Quellen-, Längen-, Lücken- und Energieänderungen werden abgewiesen. [Beweise und Grenzen](certified-family-design.md#3-lokale-rechnung-mit-einer-aussage-über-alle-ringlängen)
- **Folgerung.** Innerhalb der beschriebenen eindimensionalen Projektorklasse werden tatsächlich uniforme Aussagen gewonnen. Ein positiver Spektralabstand allein belegt keinen nichtleeren Grundraum; der Zustandsbeleg ist separat. Allgemeine PEPS-Synthese, zweidimensionale Stabilität und ein allgemeiner Quantensimulationsvorteil bleiben offen.

- [`LocalProjectorChains.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/LocalProjectorChains.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/LocalProjectorChains.java | public final class LocalProjectorChains { -->
- [`LocalProjectorChainVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/LocalProjectorChainVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/LocalProjectorChainVerifier.java | public final class LocalProjectorChainVerifier { -->
- [`MatrixProductStates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/MatrixProductStates.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/MatrixProductStates.java | public final class MatrixProductStates { -->
- [`MatrixProductStateVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/MatrixProductStateVerifier.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/quantum/MatrixProductStateVerifier.java | public final class MatrixProductStateVerifier { -->
- [`AkltChainCertificateTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/quantum/AkltChainCertificateTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/quantum/AkltChainCertificateTest.java | class AkltChainCertificateTest { -->
- [`QuantumChainSdkTest.java`](../../regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/quantum/QuantumChainSdkTest.java#L12) <!-- strategy-code: regelsuche-optimization-sdk/src/test/java/de/regelsuche/sdk/optimization/quantum/QuantumChainSdkTest.java | class QuantumChainSdkTest { -->

## Zusätzliche Maskenmessungen für binäre Spektren

- **Hypothese.** Zusätzliche, ortsselektive Leistungsmessungen können mehrdeutige Zielklassen auch bei unbekannter Orientierung trennen.
- **Umsetzungsstand.** Der gemeinsame kostenbeschränkte Messplanentwurf bewertet alle physisch möglichen Zeilen. Ein zweiter Prüfer prüft alle konkurrierenden Teilmengen und das gemeldete ununterscheidbare Paar.
- **Befund.** Bei Länge 9 genügt eine Einzelmaske, bei Länge 12 sind zwei nötig. Eine gewichtete Greedy-Auswahl erreicht hier dieselben Kosten. Bei zwei balancierten 18er-Wörtern liefern sämtliche Einzelmasken 4. Eine Doppelmaske trennt das vorgegebene Paar. Für balancierte Wörter jeder geraden Länge n identifizieren n−2 reine Paarmessungen das Wort bis auf globales Vorzeichen. Für jeden kürzeren Plan konstruiert die Komponentenzerlegung ein Gegenpaar. [Modell und Reproduktion](finite-discovery-designs.md#binäre-phasenmasken)
- **Folgerung.** Ein minimaler Messplan gilt für die deklarierte Maskenfamilie und die angegebenen physisch möglichen Zustände. Ein eigener Gegenvergleich zeigt, dass Greedy drei statt zwei Sonden benötigen kann.

- [`OpticalMaskDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/OpticalMaskDesign.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/OpticalMaskDesign.java | public final class OpticalMaskDesign implements MeasurementDesign.Source { -->
- [`MeasurementDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/MeasurementDesign.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/MeasurementDesign.java | public final class MeasurementDesign { -->
- [`MeasurementDesignVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/MeasurementDesignVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/MeasurementDesignVerifier.java | public final class MeasurementDesignVerifier { -->
- [`MeasurementGreedyBaseline.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/MeasurementGreedyBaseline.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/MeasurementGreedyBaseline.java | public final class MeasurementGreedyBaseline { -->
- [`OpticalMaskDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/OpticalMaskDesignTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/OpticalMaskDesignTest.java | class OpticalMaskDesignTest { -->
- [`MeasurementDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/MeasurementDesignTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/MeasurementDesignTest.java | class MeasurementDesignTest { -->
- [`MeasurementGreedyBaselineTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/MeasurementGreedyBaselineTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/MeasurementGreedyBaselineTest.java | class MeasurementGreedyBaselineTest { -->
- [`BalancedPairMasksTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/BalancedPairMasksTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/BalancedPairMasksTest.java | class BalancedPairMasksTest { -->
- [`BalancedPairMasks.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/BalancedPairMasks.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/BalancedPairMasks.java | public final class BalancedPairMasks { -->

## Klemmenmessungen zur Widerstandsdiagnose auswählen

- **Hypothese.** Ein exakter Szenarienvergleich kann die Zahl der Klemmenmessungen auf die geforderte Diagnosegenauigkeit abstimmen.
- **Umsetzungsstand.** ResistorDiagnosisDesign löst die geerdete Leitwertmatrix für jedes frei gelieferte Netzwerk und prüft die Strombilanz unmittelbar auf dessen Kanten. Der gemeinsame Messplanentwurf optimiert Kosten und Trennabstand.
- **Befund.** Für eine Brücke mit fünf einzelnen Widerstandsfehlern und einem Sollzustand liefern zwei Messungen den optimalen Mindestabstand 1/24 Ω und drei Messungen 1/11 Ω. Bei einem Fehler bis 0,03 Ω sind drei Messungen nötig. Die Greedy-Referenz findet in diesem Beispiel dieselben Kosten. [Modell und Reproduktion](finite-discovery-designs.md#widerstandsnetzwerke)
- **Folgerung.** Ein äquivalenter Stern und ein Dreieck bleiben selbst mit allen Außenmessungen ununterscheidbar. Den physikalischen Geltungsbereich legen die Szenarien und die Messfehler fest.

- [`ResistorDiagnosisDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/ResistorDiagnosisDesign.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/ResistorDiagnosisDesign.java | public record ResistorDiagnosisDesign(List<Scenario> scenarios, List<Terminals> measurements) -->
- [`ResistorDiagnosisDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/ResistorDiagnosisDesignTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/ResistorDiagnosisDesignTest.java | class ResistorDiagnosisDesignTest { -->

## Codebücher und Marker für eine einzelne Löschspur

- **Hypothese.** Die direkte Optimierung der Decodiergüte kann Distanzkriterien übertreffen. Der beste Ort einer Synchronisationsmarke kann vom Quellkatalog abhängen.
- **Umsetzungsstand.** Die Suche bewertet alle Teilkataloge gegebener Größe oder alle Positionen einer gemeinsamen Marke bei unabhängigen Löschungen. Ein anderer Auswerter rekonstruiert vorgeschlagene Spurverteilungen über Löschmasken.
- **Befund.** Unter 4.845 Vierercodebüchern derselben Quelle steigt die MAP-Trefferquote auf 159/256 gegenüber 148/256 und 157/256 bei stärkster Auflösung der jeweiligen Distanzgleichstände. Für zwei Quellen liegen die besten gemeinsamen Marken nach dem dritten bzw. ersten Zeichen. [Modell und Reproduktion](finite-discovery-designs.md#löschkanal-und-synchronisation)
- **Folgerung.** Die endlichen Optima dienen als Referenz für neue Konstruktionen. Der Vorsprung gegenüber der stärksten hier untersuchten Distanzreferenz beträgt rund 0,78 Prozentpunkte.

- [`DeletionChannelDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/DeletionChannelDesign.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/DeletionChannelDesign.java | public final class DeletionChannelDesign { -->
- [`SynchronizationMarkerSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/SynchronizationMarkerSearch.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/SynchronizationMarkerSearch.java | public final class SynchronizationMarkerSearch { -->
- [`DeletionChannelReplay.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/DeletionChannelReplay.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/DeletionChannelReplay.java | public final class DeletionChannelReplay { -->
- [`DeletionChannelDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/deletion/DeletionChannelDesignTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/deletion/DeletionChannelDesignTest.java | class DeletionChannelDesignTest { -->

## Manhattan-Verzerrung eines Edit-Katalogs zertifizieren

- **Hypothese.** Für endliche Wortkataloge lassen sich der kleinstmögliche Verzerrungsfaktor und ein zuverlässiger Radiusfilter gemeinsam bestimmen.
- **Umsetzungsstand.** EditMetricEmbedding optimiert alle Schnitte des Katalogs. Ein separater Prüfer belegt obere und untere Schranke und erzeugt einen ausführbaren Index mit exaktem Rückfall für Fremdwörter.
- **Befund.** Ein Katalog aus fünf Binärwörtern besitzt den optimalen Faktor 4/3. Ein unabhängiger Neun-Schnitt-Beleg reproduziert diesen Wert. Alle zwanzig Kataloganfragen mit vier Radien stimmen mit einer direkten Edit-Suche überein. Die Hindernissuche isoliert die fünf Wörter in einem sechselementigen Katalog und prüft alle 15 vierelementigen Teilkataloge. [Modell und Reproduktion](finite-discovery-designs.md#edit-distanz-und-manhattan-index)
- **Folgerung.** Die Untergrenze gilt in jeder Manhattan-Dimension für den geprüften Katalog. Ob die Aufbaukosten sich gegenüber anderen Indizes amortisieren, ist offen.

- [`EditMetricEmbedding.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditMetricEmbedding.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditMetricEmbedding.java | public final class EditMetricEmbedding { -->
- [`EditMetricVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditMetricVerifier.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditMetricVerifier.java | public final class EditMetricVerifier { -->
- [`EditMetricIndex.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditMetricIndex.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditMetricIndex.java | public final class EditMetricIndex { -->
- [`EditMetricEmbeddingTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/editmetric/EditMetricEmbeddingTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/editmetric/EditMetricEmbeddingTest.java | class EditMetricEmbeddingTest { -->
- [`EditObstructionVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditObstructionVerifier.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditObstructionVerifier.java | public final class EditObstructionVerifier { -->
- [`EditObstructionSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditObstructionSearch.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/editmetric/EditObstructionSearch.java | public final class EditObstructionSearch { -->

## Lokale Konsistenztests für binäre Sensornetze auswählen

- **Hypothese.** Eine Teilmenge lokaler Paritätstests kann dieselbe garantierte Entdeckungsrate je Stichprobe wie alle Dreiecke erreichen.
- **Umsetzungsstand.** Die Suche optimiert zugelassene Dreieckstests unter Knotengrenzen und berechnet den Hamming-Abstand zum nächsten konsistenten Zustand. Der Prüfer rekonstruiert die Verteilung und die schlechteste Belegung eigenständig.
- **Befund.** Fünf von 210 Sechserplänen auf fünf vollständig verbundenen Sensoren erreichen 5/3 wie alle zehn Dreiecke. 85 haben einen blinden Fleck. Fünf Tests haben immer einen blinden Fleck. Eine Knotengrenze von fünf senkt das Sechseroptimum auf 5/6. [Modell und Reproduktion](finite-discovery-designs.md#konsistenz-in-sensornetzen)
- **Folgerung.** Die Lastverteilung zwischen Sensoren verändert die Garantie. Die endliche Suche bewertet beliebige gelieferte Graphen innerhalb ihrer Ressourcenlimits.

- [`SensorCheckDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sensors/SensorCheckDesign.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sensors/SensorCheckDesign.java | public final class SensorCheckDesign { -->
- [`SensorCheckVerifier.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sensors/SensorCheckVerifier.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sensors/SensorCheckVerifier.java | public final class SensorCheckVerifier { -->
- [`SensorCheckDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sensors/SensorCheckDesignTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sensors/SensorCheckDesignTest.java | class SensorCheckDesignTest { -->

## Messpläne für Akustik und Bildanalyse unabhängig nachrechnen

- **Hypothese.** Eine gemeinsame Tabelle reicht aus, um aus räumlichen Laufzeitdifferenzen, unsicheren Bildpunkten und diskreten Projektionen die kleinste trennende Messmenge zu bestimmen.
- **Umsetzungsstand.** MeasurementTools liest Messwerte, Zielklassen und bekannte Beobachtungen aus einer TSV-Datei. Für robuste Pläne mit Kosten eins bestimmt der gemeinsame Java-25-Kern eine minimale Überdeckung der erforderlichen Zustandspaare. Unter gleich großen Plänen entscheidet weiterhin der exakte Abstand. Ein zweiter Algorithmus prüft die Alternativen anhand der Originalzeilen.
- **Befund.** Beim 9×9-Raumgitter liefern zwei Mikrofonpaare neun Samples Abstand. Für das 9×6-Teilchenphantom reichen zwei Nachmessungen, für 24 mögliche 4×4-Belegungen vier Linien. [Reproduktion und Modelle](measurement-applications.md)
- **Folgerung.** Messwerte, Fehlergrenze und Hypothesenmenge sind Teil des Resultats. Ein Paar ununterscheidbarer Zeilen belegt die Grenze eines gelieferten Messkatalogs.

- [`MeasurementTools.java`](../../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/design/MeasurementTools.java#L17) <!-- strategy-code: regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/design/MeasurementTools.java | public final class MeasurementTools { -->

- [`MinimumCover.java`](../../regelsuche-measurement-core/src/main/java/de/regelsuche/measurement/MinimumCover.java#L12) <!-- strategy-code: regelsuche-measurement-core/src/main/java/de/regelsuche/measurement/MinimumCover.java | public final class MinimumCover { -->

## Gemeinsame Audio- und Lichtkennungen auf unabhängigen Löschkanälen

- **Hypothese.** Eine andere Zuordnung derselben vier Wörter zum Lichtkanal verbessert die Wahrscheinlichkeit, ein Ereignis aus beiden Spuren wiederzuerkennen.
- **Umsetzungsstand.** CoupledMarkerDesign durchsucht bei gleicher Wortmenge alle Permutationen und die Referenz mit identischer Zuordnung. Der Decoder liefert die Posteriorwahrscheinlichkeit je Gewinner und erhält Gleichstände.
- **Befund.** Für zwei Löschwahrscheinlichkeiten von je 1/2 und vier gleich häufige Ereignisse steigt die Trefferquote unter 116.280 Zuordnungen von 13.249/16.384 auf 13.528/16.384. [Messmodell](measurement-applications.md)
- **Folgerung.** Die Zuordnung der optischen Wörter hat einen messbaren Wert im definierten Kanalmodell. Gemeinsame Aussetzer und Verwechslungen der Symbole erfordern ein anderes Modell.

- [`CoupledMarkerDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/CoupledMarkerDesign.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/deletion/CoupledMarkerDesign.java | public final class CoupledMarkerDesign { -->
- [`CoupledMarkerDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/deletion/CoupledMarkerDesignTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/deletion/CoupledMarkerDesignTest.java | class CoupledMarkerDesignTest { -->

## Sechs Lichtaufnahmen mit unbekanntem Umgebungslicht und einer fehlerhaften Messung

- **Hypothese.** Kalibrierte Beleuchtungsrichtungen lassen sich so wählen, dass selbst bei einem beliebig falschen Helligkeitswert die diffuse Oberflächenantwort identifizierbar bleibt.
- **Umsetzungsstand.** Fresnel und die SDK-Fassade PhotometricDesign verwenden CalibratedLightPlans aus demselben Java-25-Messmodul. Der Kern prüft jede Viererbasis jedes Sechserplans und optimiert die schlechteste inverse Maximumsnorm. Die Rekonstruktion bestimmt exakte Koordinatenschranken für alle mit mindestens fünf Messwerten vereinbaren Lösungen.
- **Befund.** Im rationalen Zweiringmodell bestehen 16 von 28 Plänen. Die beste schlechteste inverse Norm beträgt 205/3. Der Test verschiebt jede der sechs Messungen einzeln und rekonstruiert jedes Mal denselben Parametervektor. [Versuchsaufbau](measurement-applications.md)
- **Folgerung.** Das Gütemaß lässt sich für reale Geometrien erneut berechnen. Bei großem Rauschen können trotz eindeutiger rauschfreier Lösung breite Parameterintervalle entstehen.

- [`PhotometricDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/PhotometricDesign.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/PhotometricDesign.java | public final class PhotometricDesign { -->
- [`PhotometricDesignTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/PhotometricDesignTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/design/PhotometricDesignTest.java | class PhotometricDesignTest { -->

- [`CalibratedLightPlans.java`](../../regelsuche-measurement-core/src/main/java/de/regelsuche/measurement/CalibratedLightPlans.java#L11) <!-- strategy-code: regelsuche-measurement-core/src/main/java/de/regelsuche/measurement/CalibratedLightPlans.java | public final class CalibratedLightPlans { -->


## Indexabhängige Rekurrenzen für Konvergenten und parametrisierte Folgen

- **Hypothese.** Ein für mehrere Reihen gemeinsam bestimmter exakter Operator kann mit wenigen polynomialen Koeffizienten auch Beziehungen abbilden, die außerhalb der Suche mit konstanten Koeffizienten liegen.
- **Umsetzungsstand.** Das Discovery-SDK lernt innerhalb expliziter Ordnungs-, Grad-, Arbeits- und Bitgrenzen. Ein separater Prüfer belegt über polynomiale Ungleichungen Konvergenz und rationale Einschließung für eine Klasse von Kettenbrüchen. [Vertrag und Beispiel](index-recurrences/README.md)
- **Befund.** In Ramanujan-Aufgabe 2.1 rekonstruiert der Kern aus zwei Präfixen die publizierte Rekurrenz von Ordnung zwei und Grad sechs. Die konstante Vergleichssuche enthält sich. Alle 16 zusätzlichen Werte stimmen. Der analytische Prüfer begrenzt die Intervallbreite ab jeder Stufe durch den Faktor 1/119. [Befund und Beweisumfang](ramanujan-recurrences/README.md)
- **Folgerung.** Für den Grenzwert ist eine zusätzliche analytische Identität erforderlich. Der nachfolgende [Beweis durch positive Momente](positive-moment-identities/README.md) liefert sie.

- [`PolynomialRecurrences.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialRecurrences.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialRecurrences.java | public final class PolynomialRecurrences { -->
- [`PolynomialContinuedFraction.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialContinuedFraction.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialContinuedFraction.java | public final class PolynomialContinuedFraction { -->
- [`RamanujanRecurrenceDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RamanujanRecurrenceDiscoveryTest.java#L10) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RamanujanRecurrenceDiscoveryTest.java | class RamanujanRecurrenceDiscoveryTest { -->

## Kettenbruchgrenzwerte über positive Momente bestimmen

- **Hypothese.** Ein positives Integral mit derselben Rekurrenz kann den exakten Wert eines bereits eingeschlossenen Kettenbruchs bestimmen.
- **Umsetzungsstand.** Das SDK durchsucht einen begrenzten Raum aus rationalen Integranden und positiven polynomialen Skalierungen. Der Prüfer weist die Rekurrenz für alle Indizes nach und wertet die beiden Anfangsintegrale exakt aus.
- **Befund.** Bei Ramanujan 2.1 ergibt sich 6/(3−π), bei einer verwandten Entwicklungskontrolle 66π/(3π−10) und in einem nach Fixierung des Suchers unabhängig vorgegebenen Transferfall 520π/(5π−16). Das frühere Konvergenzverfahren belegt in diesen Beispielen die Einschließung. [Grenzwerte, Gegenproben und Beweis](positive-moment-identities/README.md)
- **Folgerung.** Der Suchraum unterstützt einen belegten Transfer zu einer anderen Momentenfamilie. Die Abdeckung weiterer Kettenbruchklassen bleibt zu messen.

- [`PositiveMomentIdentities.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PositiveMomentIdentities.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PositiveMomentIdentities.java | public final class PositiveMomentIdentities { -->

## Kettenbrüche durch Binomialpotenzen und Teleskopieren identifizieren

- **Hypothese.** Nach einer Fakultätsnormierung können Binomialsummen die Konvergenten verschiedener polynomialer Kettenbrüche erklären. Ein Polynomzeugnis kann die endliche Beobachtung auf sämtliche Indizes ausdehnen.
- **Umsetzungsstand.** Die SDK sucht Exponent, Normierung und Zeuge aus den beiden Eingabepolynomen. Der Synthesizer erzeugt die Polynome aus einem Summenexponenten über den bestehenden Rekurrenzsucher. Ein separater Prüfer kontrolliert die Polynomidentität einschließlich ihrer Gradgrenzen.
- **Befund.** Der bisherige Konvergenztest ergibt rationale Intervalle. Der neue Prüfer bestimmt für die Exponenten drei und vier die bekannten Werte 24/π² und 30/π². Für den vierten Exponenten entstehen beide Eingabepolynome auch durch Synthese. Die unabhängige harmonische Summenauswertung bestätigt jeweils 40 Zähler-Nenner-Paare. Eine Mutation mit gleicher Initialbeobachtung scheitert. [Beweis, Quellen und Reproduktion](franel-binomial-powers.md)
- **Folgerung.** Der Übergang zu einem anderen Summanden, Fakultätsfaktor und Polynomgrad gelingt innerhalb der zweistufigen Rekurrenzklasse. Der fünfte Exponent mit Gradgrenze drei liefert keinen Beleg.

Der [Replay-Vergleich](franel-binomial-powers.md#aufwand-der-zertifikatsprüfung) misst die vollständige Gitterprüfung mit fortgeschriebenen Newton-Differenzen. Ihre Allokation sank im Median pro Zertifikat von 550.112 auf 137.360 Byte (kubisch) und von 1.378.952 auf 285.048 Byte (quartisch).

- [`BinomialPowerIdentities.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/BinomialPowerIdentities.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/BinomialPowerIdentities.java | public final class BinomialPowerIdentities { -->
- [`BinomialPowerReplay.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/BinomialPowerReplay.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/BinomialPowerReplay.java | public final class BinomialPowerReplay { -->
- [`BinomialPowerIdentityTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/BinomialPowerIdentityTest.java#L12) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/BinomialPowerIdentityTest.java | class BinomialPowerIdentityTest { -->

## Breitenrekurrenzen aus unabhängigen Zählungen rekonstruieren

- **Hypothese.** Mehrere modulare Bilder derselben Zähldefinition erlauben auch bei großen Koeffizienten die Suche nach einer gemeinsamen Breitenrekurrenz.
- **Umsetzungsstand.** Der mathematische Kern bestimmt Ordnung und Grad, rekonstruiert primitive ganze Koeffizienten und prüft zurückgehaltene Prognosen. Ein getrennter Prüfer verifiziert rationale Faktoren als nichtkommutatives Operatorprodukt. Ein Minimalitätszertifikat ermittelt mögliche Nenner rationaler Differenzgleichungen aus den Verschiebungsorbits ihrer Pole.
- **Befund.** Für vier und fünf Zeilen stimmen sämtliche Koeffizienten mit den veröffentlichten Formeln überein. Für sechs Zeilen ergibt sich eine für alle Breiten bewiesene Rekurrenz der Ordnung vier mit Grad 46. Bei der vorab festgelegten Breite 401 bestätigen Windungsdeterminante und die auf zwei freie Indizes reduzierte Matching-Summe den vollständigen 1821-stelligen Zählwert. Die erneute symbolische Eliminierung ergibt einen direkt aus der Quelle bewiesenen Algorithmus mit linearer Laufzeit und linearem Speicher pro Primkörper. Er bestätigt an Breite 2001 die vollständige 9279-stellige Zahl, an 10007 zwei vorab festgelegte Primreste. Das Produkt von vier Faktoren erster Ordnung ist für alle positiven Breiten bewiesen. Drei invertierbare erweiterte Matrizen schließen jede homogene lineare Rekurrenz kleinerer Ordnung über den rationalen Funktionen der Breite aus. Für Ordnung vier ist Grad 46 optimal. [Minimalitätsbeweis und Reproduktion](shifted-strip-width/minimal-order.md) [Daten, Kontrollen und Reproduktion](shifted-strip-width/README.md)
- **Folgerung.** Der vollständige Operator hebt die Zählformel für sechs Zeilen auf. Nach dem Einbeziehen beider Ränder verschwinden neun Koeffizienten identisch über den rationalen Funktionen der Breite. Die 99 kleinen Ausnahmefenster werden durch direkte exakte Zählung geprüft. [Beweis und Quellcode](shifted-strip-width/proof.md)

- [`ModularRecurrenceLift.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/ModularRecurrenceLift.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/ModularRecurrenceLift.java | public final class ModularRecurrenceLift { -->
- [`ShiftedStripTableaux.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/ShiftedStripTableaux.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/ShiftedStripTableaux.java | public final class ShiftedStripTableaux { -->
- [`LinearShiftedStripMoments.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java#L4) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java | final class LinearShiftedStripMoments { -->
- [`RecurrenceFactorization.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/RecurrenceFactorization.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/RecurrenceFactorization.java | public final class RecurrenceFactorization { -->
- [`ShiftedStripDiscoveryTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ShiftedStripDiscoveryTest.java#L21) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ShiftedStripDiscoveryTest.java | class ShiftedStripDiscoveryTest { -->

## Sieben feste Zeilen bei wachsender Breite

- **Hypothese.** Der modulare Suchlauf kann auch bei sieben festen Zeilen eine konkrete Breitenrekurrenz finden.
- **Umsetzungsstand.** Der Mathematikkern berechnet die dritte Windung mit einer quadratischen Paarsumme und rekonstruiert größere Operatoren. Das bestehende Discovery-SDK stellt beide Funktionen bereit.
- **Befund.** Ein Kandidat der Ordnung fünf und des Grades 94 stimmt an 30 zurückgehaltenen Breiten in 32 Primkörpern mit der Zählformel überein. An den zusätzlichen Breiten 701 und 1009 liefern auch die direkte dreifache Summe und zwei weitere Primkörper dieselben Werte. Die Gegenrechnung der ganzen Zahl an Breite 401 erfasst 2.303 Stellen. [Suchbereiche, Vergleich, Koeffizienten und Reproduktion](shifted-strip-width/seven-rows.md)
- **Unabhängige Zählquelle.** Eine symbolisch aus dem Pfaffian hergeleitete Einsumme kostet je Primkörper linear viele Operationen in der Breite. Bei Breite 1024 brauchte sie im lokalen Messlauf 2,210 ms, die bisherige Windungssumme 205,768 ms. Bei Breite 4093 stimmen alle 24.119 Ziffern mit der Rekurrenzfortsetzung überein. [Herleitung, Rohwerte und Maven-Reproduktion](shifted-strip-width/seven-pfaffian-source.md)
- **Operatorstruktur.** Für die durch den gefundenen Operator und seine Startwerte definierte Folge sind Ordnung fünf und Grad 94 bei dieser Ordnung minimal. Die Summe zweier Nachbarwerte dieser Folge lässt sich für jede Breite durch vier Werte der bewiesenen Sechs-Zeilen-Folge ausdrücken. [Faktoren, Polynome und exakter Prüfer](shifted-strip-width/seven-structure.md)
- **Folgerung.** Für die tatsächlich gezählten Sieben-Zeilen-Tableaux sind Ordnung fünf und, bei dieser Ordnung, Grad 94 für alle positiven Breiten bewiesen minimal. Der symbolische Vergleich der beiden Pfaffianquellen eliminiert den Summationsindex und lässt jeden festen Momentenkoeffizienten identisch verschwinden. Breiten 1 bis 256 werden als vollständige ganze Zahlen geprüft. [Quellenbeweis, Anfangsfenster und Reproduktion](shifted-strip-width/seven-rows.md)

### Unabhängige Zählquelle für acht und neun Zeilen

- **Hypothese.** Der niedrige Rang des verschobenen Cauchy-Kerns erlaubt höhere Windungen ohne Aufzählung aller verschobenen Zeilentupel.
- **Umsetzungsstand.** Die logarithmische Ableitung der Determinante führt auf Matrix-Vektor-Produkte. Für geeignete Primkörper werden sie als exakte Faltung auf dem Positionsgitter ausgewertet. Das SDK liefert sowohl vollständige ganze Zahlen als auch modulare Zählwerte.
- **Befund.** Bei Breite 2047 benötigt der vollständige Acht-Zeilen-Vektor im lokalen Vergleich 41,06 ms mit Faltung und 840,21 ms mit direkten Produkten im selben Primkörper. Beide Wege liefern denselben Vektor. Direkte Zählungen der ursprünglichen Tableaux prüfen beide neuen Höhen unabhängig.
- **Folgerung.** Beide Höhen stehen für die Suche nach Breitenrekurrenzen zur Verfügung. [Ableitung, Gültigkeitsbereich, Messwerte und Tests](shifted-strip-width/logarithmic-winding.md)

### Modulare Interpolation für größere Breitenoperatoren

- **Hypothese.** Eine fortlaufend aktualisierte polynomiale Basis kann auch Suchräume auswerten, die für die dichte Matrix des bisherigen Verfahrens zu groß sind.
- **Umsetzungsstand.** Die SDK-Methode `searchModularPolynomialRecurrenceByInterpolation` delegiert die Feldrechnung, die Rekonstruktion mittels chinesischem Restsatz und die Überprüfung zurückgehaltener Werte an den Mathematikkern.
- **Befund.** Aus unabhängigen Daten für acht Zeilen findet die Suche Ordnung sechs und Grad 147. Über 50 Primkörper rekonstruiert sie alle 1036 ganzzahligen Koeffizienten. An einer vorher festgelegten Breite von 2003 stimmen alle 14.360 Dezimalstellen mit der direkten Zählung überein.
- **Folgerung.** Das Beispiel überschreitet die 1024 Spalten der bisherigen dichten Suche. Der Zahlvergleich und die symbolische Beweisführung lassen sich getrennt wiederholen. [Protokoll, Referenzsuche und Nachweise](shifted-strip-width/interpolation-study/README.md)

### Mindestordnung aus den ungeraden Partitionen der Höhe

- **Hypothese.** Der Pfadzerfall der Zählquelle erklärt die Ordnungen der experimentell gefundenen Breitenrekurrenzen.
- **Umsetzungsstand.** Die Quellprojektion und die Verschiebung der Pfadmomente liefern einen Operator über den rationalen Funktionen der Breite. Die SDK-Methode `minimumShiftedStripWidthRecurrenceOrder` bestimmt die Ordnung aus der Höhe.
- **Befund.** Die kleinste Ordnung ist für jede feste Höhe die Anzahl ihrer Partitionen in ungerade Teile. Bei acht und neun Zeilen liefert die modulare Suche unabhängig dieselben primitiven Operatoren mit Ordnung und Grad (6, 147) und (8, 305). Die Kontrollen an den Breiten 2.003 und 3.001 erfassen sämtliche 14.360 beziehungsweise 25.626 Dezimalstellen. [Beweis, Vergleich und Reproduktion](shifted-strip-width/odd-width-results.md)
- **Folgerung.** Die Suche kann die exakte Zielordnung vor der ersten Beobachtung bestimmen. Selbst bei gleichen charakteristischen Wachstumsfaktoren stimmen die Ordnungen mit den unabhängig berechneten Rängen für alle 24 geprüften Höhen überein. [Rangzertifikate und Kollision bei Höhe 18](shifted-strip-width/cyclic-width-witnesses.md)

- **Gemessene Auswertung.** Bei Breite 1.024 berechnet der bereits bewiesene Operator den vollständigen Zählwert mit acht Zeilen in 49,813 ms und mit neun Zeilen in 175,365 ms. Die direkte modulare Zählung mit Rekonstruktion derselben Ganzzahlen braucht 2.410,826 bzw. 3.935,344 ms. Bei neun Zeilen und Breite 32 gewinnt die direkte Rechnung. Alle Werte sind Mediane der CPU-Zeit einschließlich der jeweiligen Vorbereitung. [Versuchsaufbau und alle acht Fälle](../forschungsnotizen/verschobene-streifen/README.md)

- [`IntegerPartitions.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/IntegerPartitions.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/IntegerPartitions.java | public static BigInteger countIntoOddParts(int total) { -->
- [`RegelsucheDiscovery.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java#L164) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java | public static BigInteger minimumShiftedStripWidthRecurrenceOrder(int rows) { -->

### Exakte Minimalordnung für feste Randränge

- **Hypothese.** Die gewichtete Rangquelle trifft bei jeder ungeraden Kopienzahl die gröbste Pfadkoordinate und erreicht deshalb die vorhandene Ordnungsobergrenze für alle festen positiven Randabstände.
- **Umsetzungsstand.** Ein exakter Projektor hält die Endpunktgewichte in Bernsteinform und reduziert beliebige nichtnegative Kantenüberschüsse auf die bestehende ungerade Pfadbasis. Der Ergänzungsbeweis identifiziert die gröbste gewichtete Koordinate mit einem positiven Dirichlet-Momentfunktional und verwendet den vorhandenen Untermodulsatz.
- **Befund.** Für jede ungerade Kopienzahl und alle festen positiven Randabstände ist die minimale Ordnung genau die Zahl der ungeraden Partitionen. 18 Vergleiche mit dem bisherigen Projektor, 72 unabhängige Rangereigniszählungen, 72 Spiegelungen und 72 veränderte Negativkontrollen bestehen. Für die Kopienzahlen 2, 4 und 6 liefern die angegebenen Rangpaare zusätzlich vollständige Nichtnullzertifikate. [Beweis und Grenzen](shifted-strip-width/fixed-rank-minimality.md) · [Prüfausgabe](shifted-strip-width/weighted-rank-verification.txt)
- **Folgerung.** Bei ungerader Kopienzahl vergrößern feste Randabstände die notwendige Basisdimension nicht. Die Koeffizientengröße kann trotzdem wachsen. Der allgemeine gerade Fall und beliebige Zeilenversätze werden durch diesen Satz nicht erfasst; eine neue Laufzeitverbesserung wird daraus nicht abgeleitet.

- [`weighted_rank_projection.py`](shifted-strip-width/weighted_rank_projection.py#L15) <!-- strategy-code: docs/research/shifted-strip-width/weighted_rank_projection.py | def project_rank(height, lower_rank, upper_distance, q): -->
- [`verify_weighted_rank_projection.py`](shifted-strip-width/verify_weighted_rank_projection.py#L89) <!-- strategy-code: docs/research/shifted-strip-width/verify_weighted_rank_projection.py | def verify(): -->

## Folgen und Formelfamilien mit OEIS und DLMF vergleichen

- **Hypothese.** Eine im Index und Parameter polynomiale Rekurrenz kann neue Werte unterschiedlicher externer Familien mit identischem Suchverfahren exakt vorhersagen.
- **Umsetzungsstand.** Aus anonymisierten Reihen werden Kandidaten ohne Zugriff auf die bewertenden Quellen ermittelt. Bei zugeschalteten Quellen bindet das SDK drei DLMF-Familien an einen neutralen Referenzvertrag. Der mathematische Kern prüft Beobachtungen, berechnet die nächste Prognose und vergleicht den aus den Daten ermittelten Operator mit den übergebenen Koeffizientenpolynomen. Namen, Referenztexte und Herkunft bleiben im Quellenadapter. Ein lokaler OEIS-Katalog liefert alle passenden A-Nummern mit Index und Quellenstand.
- **Befund.** In der [OEIS-Prüfung](oeis-recurrences/README.md) lösen der polynomiale Sucher 12/15, die konstante Rekurrenz 2/15 und die Differenzenmethode 1/15 reale Fälle vollständig. Am identischen Präfix mit anders fortgesetzter synthetischer Folge scheitern beide Rekurrenzsucher. Der [DLMF-Versuch](dlmf-recurrences/README.md) reproduziert drei Referenzoperatoren einschließlich 354 zurückgehaltener Werte über bekannte und neue Parameter.
- **Folgerung.** Die endliche Beobachtung beschränkt die Identifizierbarkeit der Folge. Für eine Aussage für alle Indizes sind ein unabhängiges Modell oder eine symbolische Referenz mit passenden Anfangsbedingungen erforderlich.

- [`OeisBlindRecurrencePanelTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/OeisBlindRecurrencePanelTest.java#L24) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/OeisBlindRecurrencePanelTest.java | class OeisBlindRecurrencePanelTest { -->
- [`DlmfRecurrenceReference.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/reference/DlmfRecurrenceReference.java#L16) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/reference/DlmfRecurrenceReference.java | public enum DlmfRecurrenceReference { -->
- [`PolynomialRecurrenceReference.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialRecurrenceReference.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialRecurrenceReference.java | public record PolynomialRecurrenceReference(BigInteger initial, BigInteger secondMultiplier, List<Term> terms) { -->
- [`RecurrenceReferences.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/reference/RecurrenceReferences.java#L17) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/reference/RecurrenceReferences.java | public final class RecurrenceReferences { -->

## Exakte Rekurrenzen für Bruchwerte

- **Hypothese.** Eine polynomiale Rekurrenz kann mehrere Reihen mit unterschiedlichen Nennern erklären.
- **Umsetzungsstand.** Das SDK beseitigt Nenner je Gleichungsfenster und gibt den prognostizierten Wert als exakten Bruch zurück. Arbeits- und Bitgrenzen gelten auch für die Zwischenwerte.
- **Befund.** Bei Laguerre-Polynomen trifft das Modell aus den unskalierten Eingangswerten 55 weitere Werte für bekannte Parameter und 63 bei drei neuen Parametern. [Versuch und SDK-Beispiel](rational-recurrences/README.md)
- **Folgerung.** Der Aufrufer kann die beobachteten Brüche ohne familienspezifische Skalierung eingeben.

- [`RationalRecurrences.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/RationalRecurrences.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/RationalRecurrences.java | public final class RationalRecurrences { -->

## Ziffernautomaten, Euler-Produkte und arithmetische Mengen

- **Hypothese.** Eine Verschiebungsrekurrenz, ein Automat oder ein Produkt können bei gleichem Präfix verschiedene Folgenfamilien erklären.
- **Umsetzungsstand.** Das gemeinsame Discovery-Portfolio liefert neben dem Vergleichsverfahren alle geprüften Generatorhypothesen und ihre Prognosen. Das SDK delegiert Auswahl, vollständige Prognose und Bindung des Exports an das tatsächlich gewählte Modell an diesen Dienst.
- **Befund.** Auf den 34 neuen 14er-Präfixen steigt die Zahl vollständiger Sechserprognosen von zwei auf neun, mit je einer Fehlprognose. Bei acht längeren Präfixen steigt sie von eins auf vier. [Versuch und SDK-Beispiel](sequence-generators/README.md)
- **Folgerung.** Die hinzugekommenen Prognosen konzentrieren sich auf arithmetische Mengen und Produktdarstellungen. Bei den 14 auswertbaren zufällig ausgewählten OEIS-Einträgen blieb die Treffermenge gleich.

- [`SequenceGenerators.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SequenceGenerators.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SequenceGenerators.java | public final class SequenceGenerators { -->
- [`SequenceDiscovery.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/SequenceDiscovery.java#L14) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/SequenceDiscovery.java | public final class SequenceDiscovery { -->

## Wertbildende Zifferngesetze und zertifizierte lineare Folgengesetze

- **Hypothese.** Ziffernoperationen erschließen unbeschränkte Folgenglieder. Ein implizites Gesetz kann eine schnellere lineare Darstellung mit größerer Schrittweite besitzen.
- **Umsetzungsstand.** Das optionale SDK-Profil prüft vier Ziffernfamilien gegen unabhängige Beobachtungen. Der generische Export prüft eine lineare Ersatzdarstellung durch Induktion.
- **Befund.** Alle 33 zusätzlichen TM-OEIS-Prognosen waren über zehn Glieder richtig. Auf 1.000 weiteren Folgen kam ein Treffer bei unveränderter Fehlerzahl hinzu. Für 526 Fälle lagen Referenzen an den drei vorab bestimmten Positionen 64, 128 und 256 vor. Gemeinsam stieg die Zahl der Treffer von 39 auf 40 bei drei Fehlern. [Fernprotokoll und Einzelentscheidungen](tm-oeis/radix/long-protocol.md) Für A048736 sank die native Schrittzahl über 256 Indizes von 676.862 auf 114.862, bei 212.273 Schritten des bisherigen Katalogprogramms. [Versuch, Definitions- und Kostenprüfung](tm-oeis/radix/README.md)
- **Folgerung.** Die unabhängige Genauigkeitsverbesserung betrifft eine weitere Instanz der ternären übertragslosen Addition. Die 933 übrigen Enthaltungen des neuen Panels bleiben offen.

## Die nächste Beobachtung für konkurrierende Folgengesetze wählen

- **Hypothese.** Eine gemeinsame exakte Messung kann mehrere miteinander vereinbare Erklärungen unterscheiden.
- **Umsetzungsstand.** Der neutrale Planer im Mathematikmodul bildet für jeden erreichbaren Index und Parameter Gruppen mit identischer Prognose. Er wählt die kleinste verbleibende Worst-Case-Gruppe und bei Gleichstand die günstigste Abfrage. Das SDK adaptiert seine bestehenden öffentlichen Typen. `SequenceMeasurementWorkflow` verbindet Portfolio und Messplanung; `LinearRecurrenceSequenceDomain.planMeasurement` verwendet diesen Ablauf mit dem beobachteten Präfix ohne Zugriff auf den eingefrorenen Prüfdatensatz.
- **Befund.** Bei x=2 trennt der Index 2 die Werte 22 und 14; in einem Versuch mit drei Familien ist eine Beobachtung bei einem neuen Parameter aussagekräftiger als die nächste Beobachtung an der alten Stelle. [Versuch und SDK-Beispiel](sequence-measurement/README.md)
- **Folgerung.** Eine Messung mit fehlender Kandidatenprognose erhält keine künstlich günstige Gruppenbewertung.

- [`SequenceMeasurementPlanner.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SequenceMeasurementPlanner.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SequenceMeasurementPlanner.java | public final class SequenceMeasurementPlanner { -->
- [`SequenceMeasurementWorkflow.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/SequenceMeasurementWorkflow.java#L12) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/SequenceMeasurementWorkflow.java | public final class SequenceMeasurementWorkflow { -->

## Beschränkte polynomiale Relationsbasen für Folgen

- **Hypothese.** Inkrementelle Elimination von Monomauswertungen kann allgemeinere Relationen entdecken als die Enumeration von Trägern mit höchstens drei Termen.
- **Umsetzungsstand.** Der optionale mathematische Kern untersucht Grad drei und Ordnung sechs. Zwei Primkörper liefern Vorschläge; rationale Rekonstruktion und exakte Wiederholung prüfen höchstens acht Terme mit Koeffizientenbetrag bis 256. Mindestens fünf reservierte Werte müssen ohne Korrektur vorhergesagt werden. Die neue Familie folgt allen bestehenden SDK-Entscheidungen; ein bestehender Konflikt bleibt erhalten.
- **Befund.** Im vorab registrierten Vergleich auf 256 TM-Fällen steigt die Zahl richtiger Zehnerprognosen von 65 auf 66 bei vier Fehlern; das originale Diofantos erreicht im gleichen Fünfsekundenlimit 60 Treffer und vier Fehler bei 192 Abbrüchen. Beide SDK-Profile enthalten sich auf 256 Zufallskontrollen. Der unveränderte Sucher liefert im ergänzenden vollständigen TM-Korpus 2.671 statt 2.651 Treffer und 207 statt 204 Fehler. A011795 trifft zusätzlich alle 976 Werte bis Index 1.000 gegen die veröffentlichte Definition. Entwicklungsprüfungen belegen vier Terme, kubische Indexabhängigkeit und Somos-5 aus 30 Beobachtungen. Bei nur 25 Beobachtungen enthält sich der Sucher für Somos-5. [Alle Entscheidungen, Aufwand, Fehlversuch und Reproduktion](tm-oeis/polynomial-relations/README.md)
- **Folgerung.** Wegen der zusätzlichen Fehler bleibt der Sucher optional. Die 26,71 % auf dem bekannten Korpus übertreffen die veröffentlichten 26,8 % von MoadeeB nicht; ein direkter MoadeeB-Vergleich fehlt. Vollständige Gröbner-Basen und ein Beweis für alle Indizes werden nicht behauptet.

- [`PolynomialSequenceRelations.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialSequenceRelations.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialSequenceRelations.java | public final class PolynomialSequenceRelations { -->
- [`PolynomialSequenceRelationsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/PolynomialSequenceRelationsTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/PolynomialSequenceRelationsTest.java | class PolynomialSequenceRelationsTest { -->

## Gemeinsam fortsetzbare exakte Relationssysteme

- **Hypothese.** Mehrere einzeln mehrdeutige Gleichungen können gemeinsam genau ein ganzzahliges nächstes Folgenglied bestimmen.
- **Umsetzungsstand.** Der ausdrückliche SDK-Einstieg erweitert eine modulare Monomfront nur entlang unabhängiger Spalten und prüft rekonstruierte Relationen separat exakt. Nach Einsetzen bekannter Werte löst der bestehende Gröbner-Kern die gemeinsamen univariaten Quadrate; lineare Bedingungen werden direkt gegen alle Gleichungen geprüft. Anpassung und mindestens fünf reservierte Beobachtungen sind getrennt. Monome, Relationen, Puffer, Bits und Arbeit sind begrenzt; Eindeutigkeit, Mehrdeutigkeit, Widerspruch und Erschöpfung werden unterschieden.
- **Befund.** Zwei einzeln mehrdeutige Quadrate bestimmen gemeinsam den Wert zwei. Auf drei festgelegten Signalfolgen mit drei unabhängigen Zufallskontrollen treffen der vorhandene und der neue Anbieter bei identischem Gesamtdeckel von zwei Millionen Arbeitseinheiten dieselben drei vollständigen Zehnerprognosen und enthalten sich auf allen Kontrollen. Ein anfänglicher konservativer Gröbner-Pfad scheiterte auf Somos-5; die direkte Prüfung linearer Bedingungen behebt diese Grenze. [Alle Panelzeilen, Kosten, Gegenproben und Reproduktion](joint-exact-relations/README.md).
- **Folgerung.** Die gemeinsame exakte Lösungsoperation ist belegt; ein allgemeiner Vorhersagegewinn oder ein Rangvorteil gegenüber MoadeeB ist nicht gemessen. Die begrenzte Suche bleibt ein eigener optionaler Pfad und behauptet keine vollständige Relationsbasis.

- [`JointPolynomialSequenceRelations.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/JointPolynomialSequenceRelations.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/JointPolynomialSequenceRelations.java | public final class JointPolynomialSequenceRelations { -->
- [`JointPolynomialSequenceRelationsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/JointPolynomialSequenceRelationsTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/JointPolynomialSequenceRelationsTest.java | class JointPolynomialSequenceRelationsTest { -->

## Algebraische erzeugende Reihen als modulare Cartier-Automaten

- **Hypothese.** Ein vorgegebenes algebraisches Gesetz mit explizitem nichtsingulärem Anfangszweig erlaubt Koeffizientenberechnung modulo Primzahlpotenzen über endliche Zifferntransitionen.
- **Umsetzungsstand.** Der mathematische Kern verschiebt den angegebenen ganzzahligen Anfangswert, prüft die exakte Nullstelle und die Einheit der y-Ableitung modulo der Primzahl und schließt die erreichbaren Cartier-Zählerpolynome vollständig ab. Primzahlpotenz, Zustände, Polynomterme, Speicherplätze, Grad, Bits und Arbeit besitzen explizite Grenzen. Die Eingabeprüfung begrenzt zuerst die Termzahl und untersucht je belastetem Term höchstens zwei Variablennamen, ohne eine globale Variablenmenge aufzubauen. Das SDK trennt die mathematische Konstruktion von der unabhängigen endlichen Präfixprüfung. Eine Ganzzahlrekonstruktion verlangt eine separat gerechtfertigte Betragsschranke.
- **Befund.** 128 unabhängig berechnete Catalan-Koeffizienten stimmen modulo 2, 4, 8, 9 und 5 vollständig überein; die Automaten haben fünf, sechs, 15, 26 und acht Zustände. Weitere Tests prüfen kubische algebraische Reihen, Motzkin-Koeffizienten, verschiedene Anfangszweige, Gradabfälle modulo p, singuläre Gegenbeispiele und alle Budgetgrenzen. Die Indizes 2^4096−1 und 2^4096 werden ohne Präfixmaterialisierung ausgewertet. [Konstruktion, Quellen und Grenzen](joint-exact-relations/README.md#algebraische-reihen-und-cartier-zustände).
- **Folgerung.** Der neue Pfad berechnet Restklassen der gelieferten algebraischen Reihe. Eine gelernte endliche Übereinstimmung beweist das Polynom nicht für eine externe Folge. Die komprimierte Basis-p/Q-Konstruktion und die asymptotischen Optimierungen von Rowland/Yassawi sind nicht implementiert.

- [`AlgebraicModularSeries.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/AlgebraicModularSeries.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/AlgebraicModularSeries.java | public final class AlgebraicModularSeries { -->
- [`AlgebraicModularSeriesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/AlgebraicModularSeriesTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/AlgebraicModularSeriesTest.java | class AlgebraicModularSeriesTest { -->
- [`ExactSequenceDiscovery.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ExactSequenceDiscovery.java#L10) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ExactSequenceDiscovery.java | public final class ExactSequenceDiscovery { -->

## Dünn besetzte implizite Rekurrenzen

- **Hypothese.** Eine kurze Gleichung zwischen Produkten von Folgengliedern kann eine eindeutige ganzzahlige Fortsetzung bestimmen.
- **Umsetzungsstand.** Das SDK prüft auf Wunsch zwei oder drei Monome bis Grad zwei und Ordnung vier, verlangt eindeutige Wurzeln und prüft mindestens fünf zurückgehaltene Glieder.
- **Befund.** Auf TM-OEIS steigt das Portfolio mit Differenzenprodukten von 2.617 auf 2.618 richtige Zehnerprognosen bei 204 Fehlern. Die zusätzliche Gleichung entspricht der Definition von Dana Scotts Folge A048736. Der SDK-Export trifft dort 256 unabhängig berechnete Werte. Das bestehende LODA-Programm benötigt 212.273 Schritte, der generische Export 676.862. Auf 128 neuen OEIS-Einträgen bleiben fünf Treffer und null Fehler. [Versuch und Gegenproben](tm-oeis/sparse-implicit/README.md) Im direkten Vergleich auf 48 vorab per Hash bestimmten Folgen erreichten die beiden SDK-Profile und das originale Diofantos bei fünf Sekunden jeweils neun richtige Zehnerprognosen. Auf den ersten acht blieb es bei fünf und dreißig Sekunden für alle drei Arme bei einem Treffer. Die beiden exklusiven Fünfsekundentreffer scheitern bei längerer Fortsetzung an Stellenwechseln. [Zeitlimits, vollständige Einzelentscheidungen und Gegenproben](tm-oeis/paired-diofantos/README.md) Für 512 separat gemessene Präfixe reduzierte die Restberechnung die Thread-Allokation des vollständigen SDK von 446,98 auf 408,04 MB. [CPU, Arbeitsgrenzen und vollständige Replays](tm-oeis/sparse-implicit/cost/README.md)
- **Folgerung.** In 219 von 256 untersuchten Enthaltungen fehlte schon nach dem Training eine brauchbare Relation. Die Eingrenzung des Suchraums lässt die beobachtete Transferabdeckung weitgehend unverändert.

- [`SparseLagRecurrences.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SparseLagRecurrences.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SparseLagRecurrences.java | public final class SparseLagRecurrences { -->

## Produkte von Schrittdifferenzen

- **Hypothese.** Mehrere feste Schrittweiten können eine Folge durch wiederholte Differenzen annullieren. Strukturierte Rekurrenzen mit solchen Faktoren können über die bisherige Ordnung acht hinausreichen.
- **Umsetzungsstand.** Im Java-SDK prüft `withStepDifferenceProducts()` bis zu vier Faktoren mit exakten ganzzahligen Differenzen und separatem Bestätigungsblock. Ein Konflikt bestehender Kandidaten hat Vorrang. Die zusätzliche Familie darf nur einstimmig prognostizieren.
- **Befund.** Auf TM-OEIS entstehen 203 zusätzliche vollständige Zehnerprognosen und 49 neue Fehler. Bei 10.000 Zufallsbitfolgen werden zwei weitere Prognosen falsch. Auf dem bekannten 512er-Panel kommen fünf Treffer und zwei Fehler hinzu, auf 128 vorab neu ausgewählten Einträgen ein Treffer bei A226096. [Vergleich, Fehler, Auswahl und Verfahren](tm-oeis/step-products/README.md)
- **Folgerung.** Die strukturierte Suche erfasst unter anderem reale in Restklassen quadratische Folgen. Wegen der zusätzlichen Fehler und der wenigen neuen Treffer auf frischen Daten ist sie eine ausdrückliche Option.

- [`StepDifferenceProducts.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/StepDifferenceProducts.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/StepDifferenceProducts.java | final class StepDifferenceProducts { -->

## Lineare Folgengesetze mit endlichem Vorspann

- **Hypothese.** Ein fester linearer Zusammenhang kann erst nach einigen Anfangswerten gelten. Ein verspäteter Beginn lässt sich aus einem Präfix schätzen und an zurückgehaltenen Folgengliedern prüfen.
- **Umsetzungsstand.** Das Discovery-SDK liefert ganzzahlige Gewichte und den absoluten Beginn der Gültigkeit. Der Produktpfad prüft jede modulare Hypothese exakt und verwendet sie bei fehlender etablierter Prognose. Standardmäßig sind mindestens 20 Anpassungs- und fünf Bestätigungswerte erforderlich.
- **Befund.** Bei 25 beobachteten und zehn unbekannten Werten steigt die Zahl vollständig richtiger Prognosen unter 10.000 TM-OEIS-Folgen von 1.764 auf 2.414, die Zahl falscher von 112 auf 155. Die 10.000 zufälligen Bitkontrollen bleiben bei null Treffern und drei falschen Prognosen. [Vollständige Zähler, Kontrollversuche und beide Profile](tm-oeis/delayed-recurrences.md).
- **Unabhängiger Transfer.** Auf 512 vorab ausgewählten weiteren OEIS-Einträgen steigt die Zahl exakter Zehnerprognosen von 13 auf 23. Aus elf bisherigen Enthaltungen werden zehn Treffer und ein Fehler. [Auswahl, Fehler und alle Fälle](tm-oeis/independent-panel/README.md)
- **Folgerung.** Ein endlicher Vorspann erklärt zusätzliche Treffer. Bei kurzer Beobachtung nimmt auch die Fehlerzahl auf Zufallsdaten zu. Das Kurzprofil erfordert eine bewusste Auswahl.

- [`DelayedLinearRecurrences.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/DelayedLinearRecurrences.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/DelayedLinearRecurrences.java | public final class DelayedLinearRecurrences { -->

## Restklassenprognosen und ausführbare LODA-Programme

- **Hypothese.** Eine Folge, deren Teilfolgen modulo einer kleinen Periode einfache Gesetze haben, lässt sich aus dem Präfix auf neue Indizes fortsetzen.
- **Umsetzungsstand.** Das SDK prüft Polynome und affine Schritte pro Restklasse. Ausführbare polynomiale Rekurrenzen und Restklassenmodelle lassen sich nach LODA übersetzen und mit dem Originalinterpreter prüfen. Besteht jede Restklasse aus einem konstanten Wert oder einer affinen Involution, belegt die Rückkehr zum Anfangswert eine vollständige Periode. Der Export prüft darauf eine affine Projektion modulo der Wertespanne und eine beschränkte Stellenwertdarstellung.
- **Befund.** Auf allen 10.000 TM-OEIS-Folgen steigt die Zahl exakter Zehnerprognosen aus 25 Beobachtungen von 1.204 auf 1.764, die Zahl falscher von 102 auf 112. Zwei von sechs exportierten Programmen aus einer separaten neueren OEIS-Stichprobe erfüllen die veröffentlichten Identitäten und bestehen jeweils 1.000 unabhängige Werte. [Protokoll, Ergebnisse und Gegenbeispiele](tm-oeis/README.md)
- **Folgerung.** Mehrstufige Gegenprüfungen sind für LODA entscheidend. Zwei Treffer am kurzen Eintrag aus der älteren Stichprobe scheiterten am 62. beziehungsweise 2.146. Glied. Ein eigener Äquivalenznachweis beim Export ersetzt die A400618-Rekurrenz durch ein Binomialprogramm mit sieben statt 34 Anweisungen. Für die ersten 1.000 Indizes sinkt die Summe der nativen Schritte von 11.998.024 auf 7.000. Das wählbare Horner-Programm benötigt acht Anweisungen und lief über 10.000 Eingaben im Median von fünf Messpaaren schneller (8,520 ms gegenüber 10,360 ms). [SDK- und Interpretervergleich](tm-oeis/README.md#nachgewiesene-polynomdarstellung-beim-sdk-export)

Für A401353 erzeugt dieselbe gelernte Fortsetzung aus 25 Werten ein Programm mit sechs statt 31 Anweisungen. Für die ersten 1.000 Indizes sinkt die native Schrittzahl von 37.000 auf 6.000. Auf 141 exportierbaren periodischen Präfixen des TM-OEIS-Korpus sanken die nativen Schritte von 278.792 auf 38.349. Beide Exporte stimmten an allen 11.540 geprüften Indizes miteinander und bei 132 Folgen vollständig mit den Katalogwerten überein. [Periodennachweis und Vergleich](tm-oeis/README.md#vollständige-perioden-beim-sdk-export)

- [`InterleavedSequences.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/InterleavedSequences.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/InterleavedSequences.java | final class InterleavedSequences { -->
Der [Abgleich mit veröffentlichten Definitionen](tm-oeis/definition-replay/README.md) prüft die beiden bei LODA eingereichten Programme auf Übereinstimmung für alle Indizes. Zwei alte Präfixtreffer liefern beim verlängerten unabhängigen Vergleich ein konkretes Gegenbeispiel.

- [`PeriodicLodaExport.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PeriodicLodaExport.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PeriodicLodaExport.java | final class PeriodicLodaExport { -->
- [`LodaBinomialExport.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LodaBinomialExport.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LodaBinomialExport.java | final class LodaBinomialExport { -->

### Beschränkte inverse Steuerung zeitabhängiger Systeme

- **Hypothese.** Eine affine Kontrollbedingung aus einer vorgegebenen Trajektorie und ihren bekannten Ableitungen kann die wiederholte Vorwärtssimulation bei der Parameterkonstruktion ersetzen.
- **Umsetzungsstand.** Der neutrale Projektionsrequest verwendet `BoxBounds`; die bisherigen Signaturen bleiben als Adapter erhalten. `InverseControlDiscovery` bindet portable Ziel- und Anregungsformeln, Anfangszustand, Kontrollbox, Arbeitsgrenzen, unabhängige Prüfpunkte und RMS-Schwelle in einem unveränderlichen Request. Die bestehende inverse Konstruktion und der vorhandene RK4-Auswerter teilen eine Operation; nur zusätzlich genaue Vorwärtstrajektorien werden angenommen. Reine `EvaluationOptions` verlangen weder Optimierungsparameter noch Jacobi-Speicher. Ein registrierter Domainprovider erreicht denselben Ablauf über SDK, CLI und die vom Host freigegebene Workbench; vollständige Fehler- und Arbeitsdaten bleiben auch ohne ausgewähltes Zertifikat erhalten. [Plattformvertrag, Quellengleichungen und Grenzen](inverse-control-design/PLATFORM.md).
- **Befund.** Im [vorab festgelegten Sechs-Fälle-Vergleich](inverse-control-design/RESULTS.md) erreichen beide Verfahren die unabhängige RMS-Grenze `1e-5` auf jeweils 513 Punkten. Bei denselben neun Kontrollstützstellen und Grenzen sinkt die Zahl der Vorwärtsauswertungen einschließlich Abschlussprüfung von 312 auf 6; 1.021 inverse Projektionsauswertungen werden separat gezählt. Der größte Vorwärts-RMS beträgt `1.6923e-9` beziehungsweise `2.9911e-12`. Die inverse Variante erhält zusätzliche exakte Zielableitungen. Inkonsistente Ableitungen bleiben als negative Kontrolle sichtbar: punktweise zulässig, aber Vorwärts-RMS `0.5223`.
- **Plattformbeleg.** Neue Vertragsprüfungen trennen punktweise Zulässigkeit, abgeschlossene Auswertung und akzeptierten RMS. Sie prüfen den nichtkonstanten 513-Punkte-Verlauf, inkonsistente Ableitungen und Anfangszustände, geänderte Anregungsidentität, Unmöglichkeit, numerischen Rolloutfehler, gemeinsame Arbeitsgrenzen, Abbruch, kanonischen Replay sowie die echte Domain-/CLI-Komposition. Ein reiner 512-Variablen-/19.200-Residual-Rollout wird nicht mehr durch eine unbenutzte Jacobi-Allokation abgewiesen. Diese Architekturbelege ersetzen oder erweitern die historischen Geschwindigkeitsmessungen nicht.
- **Erweiterung mit Zeitkopplung.** Optionale Änderungsraten werden gemeinsam über Boxen, affine Knotenbedingungen und Differenzschranken projiziert. Der Dykstra-Pfad verlangt primale Zulässigkeit und einen numerischen dualen Abstand; fehlende Konvergenz bleibt `RESOURCE_LIMIT`, keine unbelegte globale Unmöglichkeit. Ein begrenzter Adapter zum vorhandenen Kerndifferenzierer erzeugt konsistente portable Zielableitungen mit Gebietsprüfung. Request-/Domainversion v2 bindet die neuen Grenzen durch tatsächlichen SDK-/CLI-Transport und Replay. Endliche Prüfverfeinerung behält sämtliche Budgets und die bestehende 1024-Punkte-Grenze. Unabhängige aktive Mengenaufzählung prüft kleine Optimierungsfälle; ein zwischen Prüfpunkten versteckter Trajektorienfehler wird durch Verfeinerung abgewiesen. [Verträge und genaue Grenzen](inverse-control-design/PLATFORM.md).
- **Neue Ratenbestätigung.** Ganze PAVA-Ketten und eine auf kleine Dimensionen begrenzte Aktivmengenpolitur verwenden dieselben Primal-/Dualgrenzen und den vorhandenen QR-Kern. Zwei negative Entwicklungsstände bleiben samt Quellsnapshots erhalten. Auf acht vor der Politur eingefrorenen analytischen Paaren bestehen sechs gekoppelte Zeitpläne sowohl Raten- als auch unabhängige Genauigkeitsgrenzen; der unabhängige Basispfad besteht null. Zwei Ressourcenlimits bleiben im Nenner. Die deklarierten Konstruktionsarbeitseinheiten steigen von insgesamt 14.509 auf 16.199.461; das ist kein Laufzeitvergleich. Verrauschte Differenzen und fünfprozentiger Anregungsmismatch bleiben negativ, der variable akustisch skalierte Simulationsfall ungelöst. 19 separate bekannte Generierungspläne belegen die Zulässigkeit der analytischen Fixtures; sie werden den Solverarmen nicht zugeführt. [Alle Protokolle, Ergebnisse, Kosten und Einschränkungen](inverse-slew-20261212/README.md).
- **Folgerung.** Als allgemeine optionale Fähigkeit für vorgegebene glatte Ziele übernehmen. Der Faktor 52 betrifft Vorwärtsauswertungen in diesem erklärten Informationsvertrag; daraus folgt kein allgemeiner Laufzeitfaktor, Vorteil bei verrauschter Identifikation oder globaler Stabilitätsnachweis.

- [`BoundedAffineScheduleProjection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BoundedAffineScheduleProjection.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BoundedAffineScheduleProjection.java | public final class BoundedAffineScheduleProjection { -->
- [`MonotoneChainProjection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/MonotoneChainProjection.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/MonotoneChainProjection.java | final class MonotoneChainProjection { -->
- [`AffineSchedulePolisher.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AffineSchedulePolisher.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AffineSchedulePolisher.java | final class AffineSchedulePolisher { -->
- [`InverseSlewStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseSlewStudyTest.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseSlewStudyTest.java | class InverseSlewStudyTest { -->
- [`ScientificDerivatives.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificDerivatives.java#L29) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificDerivatives.java | public final class ScientificDerivatives { -->
- [`BoundedAffineScheduleProjectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BoundedAffineScheduleProjectionTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BoundedAffineScheduleProjectionTest.java | class BoundedAffineScheduleProjectionTest { -->
- [`ScientificDerivativesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificDerivativesTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificDerivativesTest.java | class ScientificDerivativesTest { -->
- [`BoundedAffineProjection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BoundedAffineProjection.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BoundedAffineProjection.java | public final class BoundedAffineProjection { -->
- [`InverseOscillatorDesign.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseOscillatorDesign.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/InverseOscillatorDesign.java | public final class InverseOscillatorDesign { -->
- [`BoundedAffineProjectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BoundedAffineProjectionTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BoundedAffineProjectionTest.java | class BoundedAffineProjectionTest { -->
- [`InverseOscillatorDesignStudyTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseOscillatorDesignStudyTest.java#L24) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/InverseOscillatorDesignStudyTest.java | class InverseOscillatorDesignStudyTest { -->
- [`MultipleShootingEvaluationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/MultipleShootingEvaluationTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/MultipleShootingEvaluationTest.java | class MultipleShootingEvaluationTest { -->

- [`InverseControlDiscovery.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/dynamics/InverseControlDiscovery.java#L26) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/dynamics/InverseControlDiscovery.java | public final class InverseControlDiscovery { -->
- [`InverseControlJson.java`](../../regelsuche-discovery/src/main/java/de/regelsuche/discovery/dynamics/InverseControlJson.java#L24) <!-- strategy-code: regelsuche-discovery/src/main/java/de/regelsuche/discovery/dynamics/InverseControlJson.java | public final class InverseControlJson { -->
- [`InverseControlDiscoveryTest.java`](../../regelsuche-discovery/src/test/java/de/regelsuche/discovery/dynamics/InverseControlDiscoveryTest.java#L16) <!-- strategy-code: regelsuche-discovery/src/test/java/de/regelsuche/discovery/dynamics/InverseControlDiscoveryTest.java | class InverseControlDiscoveryTest { -->
- [`InverseControlPlatformTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/InverseControlPlatformTest.java#L24) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/InverseControlPlatformTest.java | class InverseControlPlatformTest { -->

### Rauschbewusste Dynamik mit voller Kovarianz und Zustandsanpassung

- **Hypothese.** Die gemeinsame Unsicherheit von Positionsmomenten und Kraftmerkmalen, korrelierte Fenster und eine Anpassung unbekannter Segmentzustände können schwache dynamische Fits verbessern. Zusätzliche spektrale Zeilen und sparse Quellen müssen ihren Nutzen in getrennten Paarungen zeigen.
- **Umsetzungsstand.** Der explizite Pfad bildet die parameterabhängige EIV-Kovarianz mit analytischen Kraftableitungen, Cholesky-Whitening und dem bestehenden QR-Löser. Begrenzte spektrale Testfunktionen, Quellenmengen und vollständige Rolloutauswahl sind einzeln zuschaltbar. Die schwache Auswahl bewertet alle Teilchen und den rauschskalierten Positionswiderspruch fester Hypothesen. `MultipleShooting` passt allgemeine Zustandsraummodelle mit expliziten Anfangs-/Zwischenzuständen und geprüfter Kontinuität an; Ableitungs-Callbacks dürfen ihren Puffer wiederverwenden. Das SDK delegiert über `DynamicsDiscovery`; bestehende Konstruktoren und Defaults bleiben erhalten.
- **Befund.** Im vorab festgelegten Panel mit zwölf unabhängigen Fällen liefert Kovarianz allein gegenüber schwachem OLS vier Gewinne und zwei Verluste, spektrale Funktionen einen Gewinn und fünf Verluste. Die volle Kombination gewinnt neunmal, verliert einmal und bindet zweimal; ihre aufsummierte Zeit steigt von 0,057 auf 50,624 Sekunden. Alle 108 externen Prognosen sind endlich. 184 lokale Schießverfeinerungen der Kombination erfüllen den Vertrag nicht und behalten den vorigen Fit. [Alle Arme, Rohwerte, Kosten und Qualifikation](noise-aware-dynamics/README.md)
- **Reviewnachprüfung.** Zwei Vertragsfehler bei wiederverwendeten RK4-Puffern und ausgelassenen festen Auswahlteilchen wurden mit vier zuvor roten Regressionen korrigiert. 41 strikte Maven-Tests und das unveränderte Komplexitätsgate bestehen. Ein getrennter 108-Zeilen-Replay stimmt in allen 15 ausgegebenen Nicht-Zeit-Feldern exakt überein; das ursprüngliche Panel erfasste diese Randfälle nicht. [Korrekturen, Rauschreserve und neue Evidenz](noise-aware-dynamics/README.md#reviewkorrekturen-und-getrennte-nachprüfung)
- **Folgerung.** Die Verfahren bleiben opt-in. Der historische Geschwindigkeitsarm hat auf dem gemischten Panel den kleinsten Median; die Kombination besitzt keinen allgemeinen Überlegenheitsnachweis. Die erste Ordnung der Kovarianz, bekannte Sensorvarianz, begrenzte Quellenkataloge und lokale Zustandsanpassung bleiben ausdrückliche Annahmen. Die frühere öffentliche Wertung W8 1/6 gegenüber V2/V8 je 2/6 wird nicht ersetzt.

- [`WeakErrorsInVariables.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/WeakErrorsInVariables.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/WeakErrorsInVariables.java | public final class WeakErrorsInVariables { -->
- [`WeakTestFunctions.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/WeakTestFunctions.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/WeakTestFunctions.java | public final class WeakTestFunctions { -->
- [`NoiseAwareParticleDynamics.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NoiseAwareParticleDynamics.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/NoiseAwareParticleDynamics.java | public final class NoiseAwareParticleDynamics { -->
- [`MultipleShooting.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/MultipleShooting.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/MultipleShooting.java | public final class MultipleShooting { -->
- [`NoiseAwareParticleDynamicsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NoiseAwareParticleDynamicsTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NoiseAwareParticleDynamicsTest.java | class NoiseAwareParticleDynamicsTest { -->
- [`DynamicsDiscovery.java`](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/DynamicsDiscovery.java#L16) <!-- strategy-code: regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/DynamicsDiscovery.java | public final class DynamicsDiscovery { -->

### Schwache Positionsbilanzen ohne gemessene Geschwindigkeiten

- **Hypothese.** Kompakte schwache Beschleunigungsbilanzen können den besonders stark verrauschten Geschwindigkeitskanal umgehen, ohne eine bekannte Kraftformel vorzugeben.
- **Umsetzungsstand.** `WeakPositionBalance` bildet die partielle Integration einer stückweise linearen Positionsbahn gegen `16*u^2*(1-u)^2` und trapezoidale Kraftmerkmale ab. Die unveränderliche lineare Zeile enthält ein getrenntes Positionsrauschmaß. Zeitraster, Dimensionen und numerische Grenzen sind explizit geprüft. Der Baustein liegt vollständig im mathematischen Kern.
- **Befund.** Fünf Maven-Tests prüfen die diskreten Momente auf nichtuniformen Rastern, affine Änderungen, Einzelstörungs-Rauschverstärkung und numerische Gegenbeispiele. Auf dem vorab erklärten 41-Punkt-Raster beträgt die Rauschverstärkung 25,6756 gegenüber 24494,8974 für eine zentrale Dreipunktdifferenz. Der Vergleich betrifft verschiedene zeitliche Mittelungen und ist kein Simulatorgewinn. [Protokoll, Herleitung und Grenzen](weak-position-balance/README.md)
- **Folgerung.** Der [getrennt eingefrorene Partikelvergleich](integral-particle-dynamics/public-v2.md) verwendet identische neue Beobachtungen und acht Intervalle für beide breiten Bilanzformen. W8 ist in vier von sechs Paaren genauer, verliert aber einen Schwellentreffer und bleibt opt-in. Kraftmerkmalsrauschen, Quadraturfehler und Identifizierbarkeit bleiben eigene Fehlerquellen. Der ursprüngliche Simulatorversuch wird unverändert erhalten.

- [`WeakPositionBalance.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/WeakPositionBalance.java#L6) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/WeakPositionBalance.java | public final class WeakPositionBalance { -->

## Exakte Definitions- und Formbedingungen für wissenschaftliche Kandidaten

- **Hypothese.** Vorhandene Bernstein-Belege können rationale Kandidaten auf einem ausdrücklich angegebenen Gebiet prüfen und grobe numerische Unentschiedenheit ergänzen.
- **Umsetzungsstand.** `ScientificFormulaConstraints` bewahrt alle ursprünglichen Nennerbedingungen und prüft optionale Nichtnegativität sowie monotone Achsen. Konstruktion und unabhängige Prüfung teilen Ressourcenlimits. Die Aussagen betreffen exakte reelle rationale Semantik mit exakt interpretierten Binary64-Literalen.
- **Befund.** Fünf neue Vertragsprüfungen und acht bestehende Bernstein-Prüfungen bestehen über Maven mit strenger Produktions- und Testkompilierung. Polstellen, abweichende Quellen/Gebiete, unbekannte Operatoren und erschöpfte Budgets bleiben sichtbar. [Vertrag und Reproduktion](competitive-discovery/constraints.md).
- **Folgerung.** Die Prüfung ist optional und ersetzt weder die Prüfung endlicher Gleitkommavorhersagen noch unabhängige Generalisierungsdaten. Die Suchanbindung prüft die endgültig angepasste Formel.

- [`ScientificFormulaConstraints.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConstraints.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConstraints.java | public final class ScientificFormulaConstraints { -->
- [`ScientificFormulaConstraintsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConstraintsTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaConstraintsTest.java | class ScientificFormulaConstraintsTest { -->

## Wiederverwendbare Teilformeln aus unabhängigen Quellgesetzen

- **Hypothese.** Wiederkehrende, parametrisierte Teilformeln können die Konstruktion anderer äußerer Gesetze verkürzen.
- **Umsetzungsstand.** `ScientificFragmentArchive` extrahiert typisierte Teilbäume, verallgemeinert Initialisierungskonstanten, zählt unabhängige Quellkennungen und bindet kompatible Eingabedimensionen. Extraktion und Zuordnung sind begrenzt; das Archiv speichert keine Messzeilen.
- **Befund.** Vier gezielte Maven-Prüfungen bestehen: gemeinsamer Teilbaum bei unterschiedlichen äußeren Gesetzen, Schutz vor mehrfach gezählter Einzelquelle, Einheitenzuordnung und Arbeits-/Vorschlagsgrenzen. [Vertrag, Quellen und Reproduktion](competitive-discovery/fragments.md). Ein numerischer Transfergewinn folgt daraus noch nicht.
- **Folgerung.** Mechanikprüfungen allein begründen keinen Genauigkeitsgewinn. Die unten verlinkten Transferpanels vergleichen die gemeinsame Kandidatenanbindung mit leerem, irrelevantem und eingefrorenem Gedächtnis; die rekonstruierte v3-Bestätigung auf neuen äußeren Strukturen bleibt negativ.

- [`ScientificFragmentArchive.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFragmentArchive.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFragmentArchive.java | public record ScientificFragmentArchive(List<Fragment> fragments) { -->
- [`ScientificFragmentArchiveTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificFragmentArchiveTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificFragmentArchiveTest.java | class ScientificFragmentArchiveTest { -->


### Gelernte Suchaktionen und abschließende exakte Formelauswahl (2026-12-10)

- **Hypothese.** Geteilte Formelbausteine können mit aus früheren Anpassungen gelernter Aktionspriorität neue äußere Gesetze erschließen; exakte Anforderungen müssen die endgültig angepassten Koeffizienten prüfen.
- **Umsetzung.** Vier allgemeine Bausteinaktionen durchlaufen denselben budgetierten Fitter. Ausschließlich dessen Anpassungsrückmeldung aktualisiert persistierbare, begrenzte Aktionsstatistiken. Die abschließende Zertifikatsauswahl verwendet ein gemeinsames Budget und ordnet die tatsächlich ausgeführten portablen Bäume einschließlich der exakten Binary64-Literalbits. Identische Bäume teilen eine Prüfung; Anzeigeangaben und Validierungswerte beeinflussen das Beweisbudget nicht. Die vorbereitende Bauminspektion ist ebenfalls begrenzt.
- **Befund.** 23 Kernprüfungen und fünf Discovery/SDK-Prüfungen bestehen einschließlich verdeckter Zielwertänderung, unveränderlicher Lernzustände, kanonischem Datentransport und unabhängiger Zertifikatsprüfung. Das erste festgelegte Transferpanel bleibt mit 0/12 Treffern dokumentiert. Nach allgemeiner Verbreiterung der Bausteinreihenfolge erreicht v2 auf neuen Stichproben derselben Entwicklungsfamilien 6/12 statt 0/12 ohne beziehungsweise mit irrelevantem Archiv, bei höherem Rechenaufwand; gelernte Aktionsprioritäten erzielen keinen weiteren Treffervorteil. Die aus dem eingefrorenen Protokoll rekonstruierte v3-Bestätigung erzielt auf neuen rationalen und exponentiellen äußeren Strukturen in allen fünf Armen einschließlich direkter rekursiver Vorschläge 0/12 ausgewählte und 0/12 Oracle-Signaltreffer, bei 2/2 affinen und 0/2 Rauschkontrollen. Zwei lokale Maven-Läufe bestehen mit je einem Studientest; alle 80 Zeilen und 880 ausgegebenen Werte außerhalb der Wandzeit stimmen überein. Relevante eingefrorene und kalibrierte Fragmente verbrauchen jeweils 31.999.911 zusätzliche Knotenauswertungen, direkte Vorschläge 31.999.897; Kalibrierung kostet weitere 11.999.977. [Verträge und frühere Resultate](competitive-discovery/fragments.md); [v3-Bericht, Rohdaten und Rekonstruktionsgrenze](competitive-discovery/FRAGMENT_TRANSFER_V3_RECOVERED.md).
- **Folgerung.** Wiederverwendbares Lernen und mathematisch kontrollierte Auswahl bleiben über die zentrale SDK-Fassade optional nutzbar. Die v3-Messung begründet weder einen Standardwechsel noch einen breiten Transferanspruch auf ungesehene äußere Strukturen. Die verlorenen ursprünglichen v3-Quellen und Einzelzeilen verhindern eine Identitätsprüfung mit dem historischen Lauf; die Wiederholung belegt nur die Reproduzierbarkeit des vorab festgeschriebenen Rekonstruktionsstands.

**Quelleneinstiege:**
- [`ScientificFragmentSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFragmentSearch.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFragmentSearch.java | public final class ScientificFragmentSearch implements EquationCandidateProvider { -->
- [`ScientificConstraintSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificConstraintSelection.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificConstraintSelection.java | public final class ScientificConstraintSelection { -->
- [`ScientificLearningStudyTest.java`](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificLearningStudyTest.java#L27) <!-- strategy-code: regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificLearningStudyTest.java | class ScientificLearningStudyTest { -->

## Polynomieller Ansatz für Anfangs- und Randwerte

- **Hypothese.** Bei polynomialer rechter Seite lässt sich y″ = f ohne Messpunkte
  durch Koeffizientenvergleich und lineare Bedingungen an y und y′ prüfen.
- **Umsetzungsstand.** [PolynomialBoundaryProblem](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/linalg/PolynomialBoundaryProblem.java)
  erzeugt für Grad 2 bis 20 ein rationales System für ExactRrefSolver.
  Die Nachprüfung vergleicht alle Koeffizienten und berechnet Funktionswerte
  und Ableitungen mit dem Horner-Schema. Die Eingabe ist auf 32 Koeffizienten
  und 32 Bedingungen beschränkt.
- **Befund.** [Fünf synthetische Fälle](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/linalg/PolynomialBoundaryProblemTest.java)
  ergeben zweimal eindeutig 1 + x + x², einmal unterbestimmt und zweimal
  inkonsistent im Suchraum. Zwei manipulierte Kandidaten werden abgelehnt.
  Reproduktion mit `mvn -pl regelsuche-math-algorithms -am test -Dtest=PolynomialBoundaryProblemTest -Dsurefire.failIfNoSpecifiedTests=false`.
- **Folgerung.** Inkonsistenz bei zu kleinem Grad lässt keinen Schluss über
  allgemeine Lösbarkeit zu. Es gibt keinen Leistungsvergleich mit anderen Verfahren.

## Frequenzmodulation in der allgemeinen Kandidatensuche

- **Hypothese.** Phaseninitialisierung und gemeinsame Anpassung auf Originalzeitpunkten ermöglichen zusätzliche symbolische Kandidaten.
- **Befund.** [Paarvergleich](frequency-modulation-20261221/README.md): 5 → 38 von 60 FM-Aufgaben, keine Veränderung in den 720 früheren Aufgaben. Zwei modulierte Träger bleiben ungelöst.
- **Folgerung.** Optionaler Anbieter; keine neue Wettbewerbsbehauptung.

- [`FrequencyModulationCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FrequencyModulationCandidates.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FrequencyModulationCandidates.java | public final class FrequencyModulationCandidates implements EquationCandidateProvider.SingleSeries { -->
- [`FrequencyModulationCandidatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FrequencyModulationCandidatesTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FrequencyModulationCandidatesTest.java | class FrequencyModulationCandidatesTest { -->

## Breitere Formeln und unabhängige ERBench-Prüfung vom 22. Dezember 2026

- **Hypothese.** Mehr Eingaben erlauben eine Auswertung ohne Vorselektion einzelner Messspalten.
- **Umsetzungsstand.** Die portable Suche akzeptiert bis zu 16 Eingaben und prüft mehrstellige Variablennamen. Das Archiv und spezialisierte Kombinationssuchen behalten ihre eigenen Grenzen.
- **Befund.** Der öffentliche Versuch mit neun Eingaben läuft vollständig durch. Der neue Suchstand einschließlich der Summensuche erreicht auf 128 getrennten Familien 28 statt 6 symbolische Treffer. Dieses Ergebnis isoliert den Beitrag der Spaltenzahl nicht.
- **Folgerung.** Die Spaltenzahl für die Messung beibehalten. Den Medianersatz wegen elf Verschlechterungen bei zwölf Eingriffen nicht als Standard einsetzen. [Versuchsprotokoll](qualification-20261222/README.md).

## Robuste Rückkopplung bei vereinzelten Messfehlern

- **Hypothese.** Ausreißer im vorherigen Messwert verfälschen die Schätzung der Rückkopplung.
- **Umsetzungsstand.** ROBUST_NONLINEAR begrenzt den Einfluss des verzögerten Fehlers und gewichtet die Innovation dreimal neu. Die bisherigen Bibliotheken bleiben verfügbar.
- **Befund.** In 20 Paaren mit Impulsstörungen sinkt der mediane Simulationsfehler von 0,12493 auf 0,00245. Auf Silverbox sind zwei von drei Abschnitten schlechter als bei der ungewichteten Variante. [Vergleich](qualification-20261222/README.md).
- **Folgerung.** Nur als explizite Alternative prüfen. Die saubere Validierung entscheidet vor dem Test.

## Abstände aus ungeordneten Koordinatenpaaren

- **Hypothese.** Eine Summe quadrierter Differenzen bewahrt den Definitionsbereich euklidischer Distanzen bei verrauschten Trainingsdaten.
- **Umsetzungsstand.** Die Option --distance im CAVA-Versuch untersucht Paarungen und bis zu drei multiplikative Restvariablen auf Trainingszeilen.
- **Befund.** Auf 133 PMLB-Datensätzen steigt die Zahl der Testwerte R² > 0,99 von 115 auf 116 ohne Rauschen und von 100 auf 102 mit einem Prozent Zielrauschen. [Ergebnisse und Einschränkungen](qualification-20261222/README.md).
- **Folgerung.** Zunächst als getrennte Forschungsoption behandeln. Die beiden verbesserten Aufgaben haben das Verfahren motiviert.

## Auswahl und Vereinfachung beim ERBench-Export

- **Hypothese.** Numerisch fast identische Literale und unnötige Beträge erschweren die symbolische Anerkennung. Bei instabiler Extrapolation kann eine bereits berechnete Alternative helfen.
- **Umsetzungsstand.** Der [Exporter](qualification-20261222/README.md#geprüfter-export-aus-der-java-rangliste) prüft die Rangliste und bindet Änderungen an die Java-Vorhersage. Vorzeichenannahmen sind optional und werden gesondert dokumentiert.
- **Befund.** Im [öffentlichen Vorversuch](qualification-20261222/README.md#ausgangsversuch-mit-eingefrorenen-vorschlägen) mit 1.065 Familien stieg die Zahl symbolischer Treffer bei gleichen Kandidaten von 78 auf 88, mit Vorzeichenannahmen auf 117. Die letzten 297 Familien zeigten acht weitere symbolische Treffer gegenüber der Ausgangswahl und gleich viele Extremfehler.
- **Folgerung.** Die Rangliste ohne Vorzeichenannahmen als Standard verwenden. Für eine Wettbewerbsempfehlung die Annahmen an neuen Ziehungen und die numerische Konsistenz gegen die abgegebenen Formeln prüfen.

## Inversion mehrdimensionaler Taylor-Abbildungen

- **Hypothese.** Eine gradweise Substitution mit gemeinsam genutzten Monomen vermeidet die explizite Aufzählung aller Produkte der Kettenregel.
- **Umsetzungsstand.** Der Java-Kern kompiliert einen wiederverwendbaren Plan für zentrierte quadratische Abbildungen. Die rationale Referenz substituiert unabhängig und verwendet den vorhandenen RREF-Löser.
- **Befund.** Im [JMH-Versuch zu Hipparchus #423](../../research/benchmarks/hipparchus423/README.md) mit drei Variablen bis Ordnung acht sank die mittlere Aufbauzeit gegenüber beiden Referenzständen mindestens um den Faktor 801. Bei wiederholter Inversion betrug der kleinste Faktor 725. Die Kepler-Gitter ergaben jeweils denselben maximalen Winkelfehler wie die Referenzen.
- **Folgerung.** Als eigenständigen numerischen Rechenplan anbieten. Vor einem Austausch des allgemeinen Rebasers kleine Ordnungen, schlecht konditionierte Matrizen und generische Körpertypen separat untersuchen.

- [`TaylorPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/series/TaylorPlan.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/series/TaylorPlan.java | public final class TaylorPlan { -->
- [`ExactTaylorReference.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/series/ExactTaylorReference.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/series/ExactTaylorReference.java | public final class ExactTaylorReference { -->
- [`TaylorPlanTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/series/TaylorPlanTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/series/TaylorPlanTest.java | class TaylorPlanTest { -->

## Symbolische Vergleichssuche für periodische Signale

- **Hypothese.** Mit symbolischen Vorhersagefehlern lassen sich passendere normale Vergleichsaufnahmen für die akustische Anomalieerkennung finden.
- **Umsetzungsstand.** Die öffentlichen Klassen SparseEquationSearch, PeriodicStatistics und JointPower stellen Gleichungskandidaten, Phasenfaltung, spektrale Korrelation und die Trennung zweier Leistungszeitreihen bereit. Der [Versuch in Audio Analyzer](https://github.com/carstenartur/audio-analyzer/pull/434) übernimmt das Datenformat, die Auswahl der Gleichungen und die Wertung.
- **Befund.** Auf 8.400 Stereoaufnahmen des DCASE-2026-Entwicklungssatzes erreichte die um Vergleichsaufnahmen ergänzte Referenz 61,96 Punkte ohne und 61,88 mit symbolischen Merkmalen. Das gepaarte 95-%-Bootstrap-Intervall der Differenz lag zwischen −0,22 und +0,07 Punkten. Die unveränderte Referenz erreichte 62,70 Punkte.
- **Folgerung.** Die experimentelle Auswahl von Vergleichsaufnahmen bleibt optional. Ein Vorteil der Formeln für die Fehlererkennung ist in diesem Versuch nicht nachgewiesen.

## Periodische Klassen wählen und Mindestabstände fortschreiben

- **Hypothese.** Bei endlichen modularen Suchproblemen können eine obere Schranke der noch abdeckbaren Positionen und frühestmögliche Platzierungen ganze Zweige ausschließen.
- **Umsetzungsstand.** `ResidueCoverSearch` wählt Klassen mit getrennten Kontingenten und bietet eine begrenzte Reparatur mit fixierten Klassen. `PeriodicSelection` kombiniert Mindestabstände mit ausgelassenen Klassen. Beide verwenden das Arbeitsbudget und prüfen gefundene Lösungen erneut.
- **Befund.** [Prüfplan und Vertrag](periodic-selection.md) beschreiben den Vergleich mit vollständiger Enumeration kleiner Klassenmasken und Positionsmengen. Der Vergleich prüft Korrektheit. Ein Laufzeitvorteil wurde nicht untersucht.
- **Folgerung.** Bei fest vorgegebenen Klassen bleibt `CongruenceCoverage` zuständig. Die Eingabedaten und die Gültigkeit fachlicher Abstandsschranken verantwortet der Aufrufer.

- [`PeriodicSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PeriodicSelection.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/PeriodicSelection.java | public final class PeriodicSelection { -->
- [`ResidueCoverSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/ResidueCoverSearch.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/ResidueCoverSearch.java | public final class ResidueCoverSearch { -->
- [`PeriodicSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/PeriodicSelectionTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/PeriodicSelectionTest.java | class PeriodicSelectionTest { -->
- [`ResidueCoverSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/ResidueCoverSearchTest.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/modular/ResidueCoverSearchTest.java | class ResidueCoverSearchTest { -->

## Operatoren und benannte Konstanten je Suchauftrag

**Hypothese.** Eine bevorzugte oder eingeschränkte Funktionsmenge kann bei gleichem CPU-Limit mehr passende Formeln liefern. Entscheidend sind einzelne gewonnene und verlorene Treffer.

**Umsetzungsstand.** Java-Kern, SDK, CLI und Workbench unterstützen die Auswahl. Das Formellabor prüft feste Modellfamilien, erzeugt offline eigene Terme und übergibt die Auswahl für die Java-Suche direkt oder als Datei.

**Befund.** Die Präferenz brachte zwei stabile zusätzliche symbolische Treffer auf 10.000 ERBench-Aufgaben und einzelne Verluste unter dem CPU-Limit. In der ersten Stichprobe gewann die harte Begrenzung einen Treffer und verlor sechs. Das Sperren von `POWER` deaktivierte auch Familien mit zulässigen Darstellungen. Alle sechs Kontrollformeln ließen sich mit erlaubten Operatoren auf den geprüften Daten wiedergeben.

Der [gepaarte Nachtest auf 512 öffentlichen Aufgaben](operator-selection-20261230/README.md) bestätigte ohne Vorgabe alle 512 Formeltexte vom 22. Dezember. Die Präferenz gewann einen numerischen Treffer ohne Verlust. Die korrigierte harte Auswahl gewann acht und verlor sieben symbolische Treffer. Numerisch gewann sie fünf und verlor 65.

**Folgerung.** Die Operatorwahl bleibt optional. Eine harte Grenze eignet sich für Anwendungen mit verbindlicher Formelsprache. Für die allgemeine Suche bleibt der bisherige Standard erhalten.

- [`FormulaOperator.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaOperator.java#L4) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaOperator.java | public enum FormulaOperator { -->
- [`LanguageCandidates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LanguageCandidates.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LanguageCandidates.java | final class LanguageCandidates { -->
- [`FormulaLanguageTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaLanguageTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaLanguageTest.java | class FormulaLanguageTest { -->
- [`PowerProductSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PowerProductSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PowerProductSearch.java | final class PowerProductSearch { -->
- [`RestrictedTemplateTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RestrictedTemplateTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RestrictedTemplateTest.java | class RestrictedTemplateTest { -->

## Teilformeln unter einem gemeinsamen Suchbudget kombinieren

**Hypothese.** Wenn die Suche verschiedene Teilstrukturen behält und wiederverwendet, kann sie bei gleichem Budget mehr zusammengesetzte Formeln symbolisch erkennen, ohne bisherige Treffer zu verlieren.

**Umsetzungsstand.** `CompositionPlan` aktiviert fünf einzeln abschaltbare Verfahren. Die Suche verwendet Teilausdrücke mehrfach, hält strukturell verschiedene Kandidaten vor, zerlegt Ziele über Umkehrfunktionen, lernt die Reihenfolge aus erfolgreichen Formelbäumen und verteilt Versuche nach dem bisherigen Sucherfolg. `discover` prüft den Vorschlag zusammen mit den anderen Modellen. Bei `recover` bleibt jede fünfte Zeile für die Bestätigung des zuvor festgelegten Vorschlags reserviert.

**Befund.** In der allgemeinen Suche gewann die geschützte, gestufte Variante in allen drei Durchgängen dieselben 93 von 10.000 ERBench-Aufgaben ohne symbolischen Verlust. Die Blindaufgaben blieben unverändert. Im stärkeren gespeicherten Portfolio waren 86 der 93 bereits symbolische Treffer. Der [Paarvergleich](composition-search.md) beschreibt die unterschiedlichen Ausgangspunkte, den Rechenaufwand und die Verluste gegenüber anderen optionalen Varianten.

**Folgerung.** Die Erweiterung bleibt optional. Sie verbrauchte innerhalb der gleichen Zeitgrenzen zusätzliche CPU-Zeit. Die Schutzregel entstand auf den betrachteten Fällen. Ein unabhängiger Nachweis für neue Formelfamilien steht aus.

## Zeit vor Inselsuche und Rekonstruktion reservieren

**Hypothese.** Ein vorab begrenzter Anteil der Suchzeit kann Strukturen zugänglich machen, für die nach dem bisherigen Portfolio keine Rechenzeit übrig bleibt.

**Umsetzungsstand.** Das optionale Java-Verfahren `PortfolioWindow` entscheidet anhand von Messstellen und Budget, ob sich ein Austausch anbietet. Es gibt ungenutzte Zeit an das bisherige Verfahren zurück und prüft die festgelegte Komposition auch auf Randwerten.

**Befund.** In drei Reihen mit je 10.000 ERBench-Aufgaben stieg die Zahl symbolischer Treffer gegenüber dem stärkeren Portfolio von 3.457, 3.456 und 3.453 um jeweils zwei. Alle bisherigen Treffer blieben auch bei umgekehrter Startreihenfolge erhalten. Auf den internen Blindaufgaben gab es keine Änderung. Der [Paarvergleich](portfolio-window.md) beschreibt die aufgabenspezifischen CPU-Grenzen, die Kosten und die wiederverwendeten Zwischenstände.

**Folgerung.** Die frühe Komposition gewinnt gegenüber der Nachsuche im Restbudget eine weitere Aufgabe. Weil die Auswahlregel nach Verlusten auf den wiederverwendeten Messreihen entstand, bleibt das Verfahren bis zu einer unabhängigen Prüfung optional.

## Zwischenergebnisse im Formelgraphen mehrfach verwenden

**Hypothese.** Eine Suche über Rechengraphen kann innerhalb desselben Aufgabenbudgets längere Ausdrücke finden, wenn sie Zwischenergebnisse als neue Eingangsvariablen verwendet, gleichwertige Operationen zusammenfasst und die Reihenfolge aus synthetischen Beispielen lernt.

**Umsetzungsstand.** Die optionale [Graphsuche](graph-search.md) ist in der allgemeinen Suche und als eigene Stufe für bestehende Portfolios verfügbar. Sie kombiniert schichtweise Aufzählung mit einer indexierten Suche nach dem zweiten Operanden. Bei zwei Durchläufen teilen sich feste und gelernte Reihenfolge ein gemeinsames Zeit- und Arbeitsbudget.

**Befund.** In den drei lokalen Reihen stiegen die symbolischen Treffer von 3.459, 3.458 und 3.455 auf 3.501, 3.500 und 3.499 von je 10.000. Die kombinierte Variante verlor keinen bisherigen Treffer. Die internen Blindaufgaben blieben unverändert. Von den 497 zuvor verfehlten langen synthetischen Aufgaben mit höchstens sieben verschiedenen Teiloperationen wurden acht, acht und neun neu erkannt.

**Folgerung.** Bei fester Reihenfolge gelangen in zwei Reihen mehr Treffer und der Gesamtaufwand war niedriger. Das Vortraining bleibt optional. Die Ergebnisse begründen keine Aussage über eine offizielle Neueinreichung.

## Richtige Teilausdrücke erkennen und weiterverfolgen

**Hypothese.** Bei knappen Suchzeiten kann die Bewertung eines Teilausdrucks anhand seiner konkreten Werte die Auswahl derjenigen Eingangsgrößen verbessern, die mehrere Zweige einer gesuchten Formel benötigen.

**Umsetzungsstand.** Die optionale [Struktursuche](structure-search.md) kombiniert gelernte Bewertungen mit Dimensionsreduktion, lokalen Ableitungstests und einer gezielten Paarsuche. Sie kann vor der bisherigen Graphsuche laufen oder mit dem verbleibenden Budget eines vorhandenen Portfolios aufgerufen werden. Der Vergleich mit den Referenzbäumen findet erst nach dem Suchlauf statt.

**Befund.** In drei lokalen Reihen stieg die Zahl symbolischer Treffer im Restbudget um 49, 41 und 52 ohne Verlust. Die internen Kontrollaufgaben blieben unverändert. Die [paarweisen Summen](graph-continuation.csv) enthalten auch die strenge Zeitwertung.

**Folgerung.** Die zusätzliche Suche bleibt optional. Beim Austausch der vorherigen Stufe gehen Treffer verloren.

## Tiefe reservieren und vorhandene Operanden kombinieren

**Hypothese.** Eine gute Einzelbewertung reicht selten aus, wenn mehrere für sich schwache Operanden erst zusammen das Ziel erklären. Ein ausgewiesener Budgetanteil für mehrere Ebenen könnte die Zahl richtig fortgesetzter Teilformeln erhöhen.

**Umsetzungsstand.** Die optionale [Tiefensuche](depth-search.md) kombiniert getrennte Ebenen mit der systematischen Paarbildung, einer Umkehrung über zwei Operationen, einer gelernten gemeinsamen Bewertung und dem Vergleich mehrerer passender Kandidaten. Der Test trennt erreichte Tiefe, wirklich erzeugte Referenzknoten und symbolische Treffer.

**Befund.** Die geschützte Fortsetzung ab sechs Millisekunden Restzeit brachte 3, 4 und 5 zusätzliche Treffer ohne beobachteten Verlust. Beim Ersatz der bisherigen Struktursuche gingen über alle drei Reihen 104 Treffer verloren. Der [Vergleich](depth-search.md#lokaler-vergleich) trennt die jeweils verwendeten Zeitkonten und Auswertungen.

**Folgerung.** Die bestehende Suche beibehalten. Die Tiefe allein sagt wenig darüber aus, ob passende Teilausdrücke kombiniert werden. Die Schutzschwelle wurde anhand der Messungen gewählt und benötigt weitere unabhängige Prüfung.

## Zwei Zweige einer Formel gemeinsam prüfen

**Hypothese.** Zwei einzeln schwache Ausdrücke können erst zusammen das Ziel erklären. Ein Index über mögliche nächste Operationen könnte passende Paare finden, bevor die Einzelauswahl sie verwirft.

**Umsetzungsstand.** Die optionale Zweigsuche prüft mögliche Anschlüsse an einer Zeile, anschließend auf allen Prüfwerten der Erzeugung und danach mit der üblichen unabhängigen Bestätigung. Der Aufrufer kann die [kurze Fortsetzung](depth-search.md#kurze-fortsetzung) getrennt von der Zweigsuche aktivieren. Vorhandene Pläne und die Standardauswahl bleiben bestehen.

**Befund.** In den drei lokalen Reihen brachte die kurze Fortsetzung mit bisheriger Tiefensuche 3, 2 und 3 weitere symbolische Treffer gegenüber der Sechs-Millisekunden-Stufe. Mit der neuen Zweigsuche waren es 1, 1 und 2. Die [paarweisen Summen](branch-continuation.csv) enthalten beide Zeitwertungen und den Vorversuch mit umgekehrter Rangfolge. Im [Vergleich vom 31. Dezember](scalar-index/chain-20261231.md) gewann die kurze Tiefensuche nach Aufteilung der Suchphasen 4, 3 und 2 Treffer.

**Folgerung.** Die geschützte kurze Fortsetzung ist in beiden Konfigurationen nützlich. Der Vorteil einer bestimmten Zweigauswahl ist bei diesen kurzen Fenstern nicht stabil. Keine automatische Umschaltung.

## Kurze Ausdrücke an einem Messpunkt indizieren

**Hypothese.** Ein einzelner Funktionswert kann zum schnellen Nachschlagen möglicher Partner dienen, bevor die Suche ganze Vektoren belegt. So lassen sich mehr Zweige verbinden, die für sich allein wenig erklären.

**Umsetzungsstand.** Die optionale Methode `withScalarIndex` erzeugt kurze Terme auf einer Anpassungszeile. Erst passende Paare gelangen nach weiterer Prüfung in den Graphen. Die Methode `proposeCompact` kann zusätzlich die Anzahl der nicht ganzzahligen Koeffizienten eines vorhandenen Modells berücksichtigen.

**Befund.** In einem [Vergleich mit identischen Restzeiten](scalar-index/README.md) gewann die neue Ergänzung gegenüber der erneuten Tiefensuche 7, 7 und 5 symbolische Treffer. Beide Zeitwertungen zeigten keinen verlorenen Treffer. In 400 konstruierten Fällen stieg die Zahl numerisch bestätigter Lösungen von 72 auf 207. Bei den 100 tiefsten Formeln scheiterten beide Verfahren vollständig. Die [erneute Messung](scalar-index/chain-20261231.md) ergab nach der kurzen Tiefensuche 8, 4 und 1 zusätzliche symbolische Treffer.

**Folgerung.** Zuerst bisherige Treffer sichern und den Index im Restfenster einsetzen. Der Versuch, zwei frühere Stufen zu ersetzen, kostete 58 öffentliche Treffer. Die Standardstrategie bleibt unverändert.

## Präzise Näherungen mit vielen Koeffizienten erneut prüfen

**Hypothese.** Eine numerisch gute Näherung kann die Suche nach einer einfacheren, exakten Formel zu früh beenden. Das ist bei vielen angepassten Koeffizienten besonders plausibel.

**Umsetzungsstand.** Die optionale Methode `warrantsPrecisionCheck` prüft das Restbudget und die Zahl der nicht ganzzahligen Koeffizienten vor der Auswertung des vorhandenen Modells. `proposePrecise` verwendet für solche Modelle engere Fehlertoleranzen. Die bisherige Suche bleibt unverändert.

**Befund.** In den [drei lokalen Vergleichen](scalar-index/precision.md) gewann der zusätzliche Durchlauf mit mindestens 10 ms Restzeit gegenüber dem bisherigen Index 26, 27 und 26 symbolische Treffer. Beide Zeitwertungen zeigten keine verlorenen Treffer. Die Blindaufgaben blieben unverändert. Eine alternative Tiefensuche im selben Fenster fand auch einzelne andere Lösungen. Bei der [erneuten Messung mit zusätzlicher Arbeitsgrenze](scalar-index/chain-20261231.md) kamen gegenüber dem Index je Wiederholung 74, 77 und 76 symbolische Treffer aus je 30.000 Wertungen hinzu.

**Folgerung.** Nur für hochgenaue Daten als Zusatzversuch einsetzen. Ein kürzeres Restfenster brachte weitere symbolische Lösungen, kostete bei strenger Fristwertung aber numerische Treffer.

- [`ScientificSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java#L234) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java | public CompositionResult recover(ScientificFormula original, double[][] x, double[] y) { -->
- [`RefinementArchive.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementArchive.java#L41) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RefinementArchive.java | List<EquationModel> compositions(List<EquationModel> seeds, List<EquationModel> additional, -->
- [`CompositionPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionPlan.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionPlan.java | public record CompositionPlan(Set<Strategy> strategies, CompositionPrior prior, int trials, int width, -->
- [`CompositionSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionSearch.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionSearch.java | final class CompositionSearch { -->
- [`CompositionBeam.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionBeam.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionBeam.java | final class CompositionBeam { -->
- [`CompositionPrior.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionPrior.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionPrior.java | public final class CompositionPrior { -->
- [`CompositionScheduler.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionScheduler.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CompositionScheduler.java | final class CompositionScheduler { -->
- [`CompositionSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositionSearchTest.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositionSearchTest.java | class CompositionSearchTest { -->
- [`CompositionBeamTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositionBeamTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositionBeamTest.java | class CompositionBeamTest { -->
- [`CompositionPriorTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositionPriorTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/CompositionPriorTest.java | class CompositionPriorTest { -->
- [`PortfolioWindow.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PortfolioWindow.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PortfolioWindow.java | public final class PortfolioWindow { -->
- [`PortfolioWindowTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortfolioWindowTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PortfolioWindowTest.java | class PortfolioWindowTest { -->
- [`ScientificSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java#L219) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificSearch.java | public GraphProposal graphProposal(double[][] x, double[] y) { -->
- [`GraphPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphPlan.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphPlan.java | public record GraphPlan(int capacity, int featureWidth, GraphPrior prior, boolean neutralStart, -->
- [`GraphProposal.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphProposal.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphProposal.java | public record GraphProposal(Optional<ScientificFormula> formula, int nodes, int duplicates, -->
- [`GraphSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphSearch.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphSearch.java | final class GraphSearch { -->
- [`ExpressionGraph.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExpressionGraph.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExpressionGraph.java | final class ExpressionGraph { -->
- [`GraphPrior.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphPrior.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphPrior.java | public final class GraphPrior { -->
- [`GraphJoin.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphJoin.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphJoin.java | final class GraphJoin { -->
- [`GraphSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphSearchTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphSearchTest.java | class GraphSearchTest { -->
- [`GraphJoinTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphJoinTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphJoinTest.java | class GraphJoinTest { -->
- [`StructurePlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructurePlan.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructurePlan.java | public record StructurePlan(SubtermPrior prior, int percent, Optional<PairPrior> depth, boolean linked, -->
- [`SubtermPrior.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SubtermPrior.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SubtermPrior.java | public final class SubtermPrior { -->
- [`StructuralCoordinates.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructuralCoordinates.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructuralCoordinates.java | final class StructuralCoordinates { -->
- [`StructureTrace.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureTrace.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureTrace.java | final class StructureTrace { -->
- [`StructurePlanTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructurePlanTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructurePlanTest.java | class StructurePlanTest { -->
- [`StructuralCoordinatesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructuralCoordinatesTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructuralCoordinatesTest.java | class StructuralCoordinatesTest { -->
- [`SubtermPriorTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SubtermPriorTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SubtermPriorTest.java | class SubtermPriorTest { -->
- [`PairPrior.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PairPrior.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PairPrior.java | public final class PairPrior { -->
- [`BackwardChain.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BackwardChain.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BackwardChain.java | final class BackwardChain { -->
- [`DepthSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DepthSearchTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DepthSearchTest.java | class DepthSearchTest { -->
- [`PairPriorTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PairPriorTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PairPriorTest.java | class PairPriorTest { -->
- [`BackwardChainTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BackwardChainTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BackwardChainTest.java | class BackwardChainTest { -->
- [`GraphContinuation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java | public final class GraphContinuation { -->
- [`GraphContinuationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphContinuationTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphContinuationTest.java | class GraphContinuationTest { -->
- [`DiscoveryWork.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DiscoveryWork.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/DiscoveryWork.java | record DiscoveryWork(ScientificSearch pipeline, ScientificSearch composition, ScientificSearch graph) { -->
- [`DiscoveryWorkTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DiscoveryWorkTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/DiscoveryWorkTest.java | class DiscoveryWorkTest { -->
- [`LinkedBranches.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedBranches.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LinkedBranches.java | final class LinkedBranches { -->
- [`LinkedBranchesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LinkedBranchesTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LinkedBranchesTest.java | class LinkedBranchesTest implements BackwardChain.Builder { -->
- [`GraphContinuation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java#L53) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java | Optional<double[]> previous, int fractionalCoefficients) { -->
- [`ScalarJoin.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarJoin.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarJoin.java | final class ScalarJoin { -->
- [`ScalarJoinTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScalarJoinTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScalarJoinTest.java | class ScalarJoinTest { -->
- [`ScalarLimitsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScalarLimitsTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScalarLimitsTest.java | class ScalarLimitsTest { -->
- [`GraphContinuation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java#L66) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java | public static GraphProposal proposePrecise(ScientificSearch search, double[][] x, double[] y, -->
- [`GraphContinuation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java#L94) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GraphContinuation.java | public static boolean warrantsPrecisionCheck(Duration remainingCpu, int fractionalCoefficients) { -->
- [`GraphContinuationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphContinuationTest.java#L68) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphContinuationTest.java | @Test void conservativePrecisionWindowStartsAtTenMilliseconds() { -->
- [`GraphContinuationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphContinuationTest.java#L42) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphContinuationTest.java | @Test void preciseContinuationChallengesOnlyTheMoreComplexApproximation() { -->
- [`GraphPriorTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphPriorTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphPriorTest.java | class GraphPriorTest { -->

## Nach einem Fehlschlag eine Eingabespalte auslassen

**Hypothese.** Eine schwach abhängige Messgröße kann viele unnötige Teilausdrücke erzeugen. Lässt man diese Spalte probeweise aus, kann die Graphsuche mit dem verbleibenden Budget eine passende Formel finden.

**Umsetzungsstand.** `ProjectedGraphSearch.propose` bestimmt die schwächste Spalte anhand der Rangabstände auf den Anpassungszeilen. Die [optionale Projektion](scalar-index/projection.md) behält die ursprüngliche Zeilenteilung und prüft das Ergebnis mit den ursprünglichen Eingabeindizes. Der Aufrufer behält die frühere Antwort bis zur Bestätigung.

**Befund.** Im [Vergleich vom 31. Dezember 2026](scalar-index/chain-20261231.md) gewann die Projektion nach der begrenzten Präzisionsprüfung 11, 12 und 11 öffentliche symbolische Treffer aus je 30.000 Wertungen. Beide Fristwertungen zeigten keine symbolischen oder numerischen Verluste. Die internen Aufgaben blieben unverändert. Acht Kombinationen aus Aufgabe und Messreihe gewannen in allen Wiederholungen. Bei vier davon blieb der Auswerter jeweils innerhalb seiner Zeitgrenze.

**Folgerung.** Nur nach einem erfolglosen Versuch ergänzen. Eine schwache Einzelabhängigkeit kann eine wichtige Wechselwirkung verdecken. Beim direkten Ersatz gingen auf 400 konstruierten Formeln 36 bisherige numerische Treffer verloren. Ein unabhängiger Vergleich mit neuen Formelfamilien und bekannter Variablenbelegung kann diese Grenze prüfen.

- [`ProjectedGraphSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedGraphSearch.java#L20) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ProjectedGraphSearch.java | public static GraphProposal propose(ScientificSearch search, double[][] x, double[] y) { -->
- [`RankProjection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RankProjection.java#L4) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RankProjection.java | final class RankProjection { -->
- [`ProjectedGraphSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ProjectedGraphSearchTest.java#L56) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ProjectedGraphSearchTest.java | @Test void onlyOriginalFitRowsChooseTheAxisAndBuildTheCandidate() { -->


## Symbolische Suche im Formellabor

- **Hypothese.** Eine freie Zeitkonstante kann eine Abkühlkurve auch jenseits der Anpassungswerte beschreiben.
- **Umsetzungsstand.** Die [lokale Suche](../../browser/formellabor/discovery.md) kombiniert Terme im Worker und trennt die Daten vor der Kandidatenerzeugung.
- **Befund.** Der [Test](../../browser/formellabor/discovery_test.js) gewinnt auf der synthetischen Reihe die Exponentialkurve aus 40 Anpassungswerten zurück. Das feste kubische Vergleichsmodell weicht auf den letzten zwölf Werten systematisch ab.
- **Folgerung.** Das Beispiel begründet die freie Anpassung und die getrennte [Fehleranalyse](../../browser/formellabor/diagnostics.md). Es ist kein allgemeiner Vergleich mit der JVM-Suche oder ERBench.

## Sensorkalibrierung im Formellabor

- **Hypothese.** Der direkte Vergleich einer Formel mit einer Stützstellentabelle kann bei begrenztem Rechenbudget die Vorhersage zwischen bekannten Stufen verbessern.
- **Umsetzungsstand.** Der [Kalibrierkern](../../browser/formellabor/calibration.md) prüft Grenzen, Monotonie und Fehlerband. Die [Oberfläche](../../browser/formellabor/README.md#sensor-kalibrieren) bietet Messvorschläge, Bericht und [Firmware-Export](../../browser/formellabor/firmware.md).
- **Befund.** Im [Vergleich an 30 DS18B20](../../browser/formellabor/calibration-study/README.md#ergebnisse) erreicht die Kalibrierung 0,01401 °C RMSE gegenüber 0,01258 °C im bisherigen Schnellvergleich. Bei gleicher Obergrenze von 1.500 ms CPU-Zeit je Verfahren und Prüfung gibt es für alle 570 Testwerte Prognosen. Die Rundung verändert in keinem Fall die Toleranzentscheidung.
- **Folgerung.** Den Schnellvergleich beibehalten. Die Kalibrierung separat für beschränkte Kennlinien und Firmware anbieten. Die [Kostenmessung](../../browser/formellabor/calibration-study/README.md#firmwarekosten) gilt für den Entwicklungsrechner. Andere Sensortypen und Zielplatinen benötigen eigene Versuche.

## Sensorkennlinien mit verdeckten Messstufen auswählen

- **Hypothese.** Zusätzliche Prüfungen an ganzen Messstufen und eine Mischung aus lokaler Interpolation und globaler Parabel können die Abhängigkeit von wenigen Auswahlwerten verringern.
- **Umsetzungsstand.** Die optionale [Kreuzvalidierung](../../browser/formellabor/calibration.md#kreuzvalidierung) teilt das Zeitbudget von 1.500 ms mit allen Kandidaten. Der [Vergleich](../../browser/formellabor/calibration-study/selection.cjs) nutzt den bisherigen Schnellvergleich und die bisherige Kalibrierung als Kontrollen.
- **Befund.** Bei 105 weiteren DS18B20 derselben Kampagne sinkt der RMSE gegenüber dem Schnellvergleich von 0,013857 auf 0,013239 °C. 46 Geräte gewinnen, 58 verlieren, eines bleibt gleich. Bei Ultraschall wechselt der Vorteil mit der Vorhersagerichtung. [Ergebnisse und Einzelfehler](../../browser/formellabor/calibration-study/README.md#kreuzvalidierung-nach-messstufe).
- **Folgerung.** Beide Verfahren anbieten und die Wahl mit zurückgehaltenen Messungen je Gerät und Zielgröße prüfen.

## Adaptive Suche nach dem Leistungsmaximum

**Hypothese.** Eine globale Abtastung mit anschließender lokaler Parabel kann bei
Teilverschattung mehr Leistung finden als eine reine Intervallsuche mit zehn Messungen.

**Umsetzungsstand.** PowerSearch im Java-Mathematikkern und das Solar-Duell im
Formellabor teilen dieselbe Implementierung über TeaVM.

**Befund.** Im [statischen Vergleich](../../browser/formellabor/solar/README.md)
über 14.400 Simulationen erreicht die adaptive Variante durchschnittlich 99,898 %
gegenüber 99,804 % bei der Intervallsuche. Die Intervallsuche erreicht häufiger
mindestens 99 %. Auf OptimalPV führt die Bayes-Variante im Mittel.

**Folgerung.** Die Wahl hängt vom Fehlerziel ab. Ein dynamischer Hardwareversuch
steht aus.

### Intervallpriorität mit lokaler Verfeinerung

**Hypothese.** Bei einem Stromplateau können zusätzliche lokale Messungen den
Fehler der Intervallsuche verringern.

**Umsetzungsstand.** PowerSearch.Method.HYBRID ist über die Methodenauswahl in Java und
als Hybrid im Solar-Duell verfügbar.

**Befund.** Im [unabhängigen Vergleich](../../browser/formellabor/solar/README.md#hybrid-und-unabhängige-messungen)
finden Hybrid und GP-UCB bei allen 68 Laborkennlinien das Rastermaximum.
Bei OptimalPV bleibt Hybrid im Mittel hinter der bisherigen adaptiven Suche.

**Folgerung.** Beide Varianten beibehalten. Die Wahl des Spannungsrasters
beeinflusst die Rangfolge. Ein Vorteil beim Energieertrag ist offen.

## Steuerung durch begrenzte Rückkopplung

**Hypothese.** Eine Suche über kurze affine Regeln mit einer zusätzlichen
Schaltschwelle kann die Folgekosten eines Eingriffs berücksichtigen.

**Umsetzungsstand.** FeedbackSearch minimiert im Java-Mathematikkern die
Summe aus Schritt- und Endkosten über einen endlichen Prognosehorizont.
Das aufrufende Modell liefert unveränderliche Zustände, Merkmale und
zulässige Stellintervalle. Jeder Kandidat simuliert den vollständigen
Horizont. Gleiche Kosten lassen die bisherige Regel unverändert.

**Befund.** Im Tanktest kostet die verzögerte Füllung 0,75 statt 6
bei durchgehend geschlossenem Ventil. 246 Regeln benötigen bei vier
Schritten genau 984 Übergänge. Reproduktion mit Java 25 und Maven
über `mvn -pl regelsuche-math-algorithms -am -Dtest=FeedbackSearchTest -Dsurefire.failIfNoSpecifiedTests=false test`.

**Folgerung.** Der Test belegt die Rückkopplung und die Budgetzählung.
Stabilität, Hardwarefreigabe und Nutzen an einer Anlage bleiben offen.

- [`FeedbackSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/FeedbackSearch.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/FeedbackSearch.java | public final class FeedbackSearch { -->
- [`FeedbackSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/dynamics/FeedbackSearchTest.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/dynamics/FeedbackSearchTest.java | class FeedbackSearchTest { -->

### Wärmepumpen und PV-Speicher im geschlossenen Regelkreis

**Hypothese.** Kurze Rückkopplungsregeln können bei gleicher Zahl von
Modellübergängen günstiger arbeiten als eine Rasterplanung oder die
Optimierung ganzer Stellfolgen.

**Umsetzungsstand.** Die [Vergleichsstudie](../../research/benchmarks/energy-control/README.md)
verwendet 24 Stunden Planung und gemeinsame Prognosen aus abgeschlossenen
Stunden. Regelsuche, Rasterplanung und Kreuzentropie rechnen jeweils
5.904 Schritte pro Entscheidung. Drei weitere Referenzen umfassen auch
die kontinuierliche Bellman-Lösung für die jeweilige Prognose.

**Befund.** In den [vier Messreihen](../../research/benchmarks/energy-control/summary.csv)
hat die Rasterplanung die geringsten Gesamtkosten. Bei Prognose vom
Vortag liegt Regelsuche bei Wärme 2,31 % und bei PV 0,73 % darüber.
Die einfache Regel wird im Mittel unterboten. Bei Wärme steigt dabei
der Strombezug um 5,44 % und die Raumtemperatur im Mittel um 1,06 K.

Bei der [PV-Nachprüfung](../../research/benchmarks/energy-control/tie-protocol.md)
wählt SELF bei gleicher Prognosegüte den frühesten optimalen Eigenverbrauch.
Auf den zusätzlichen Wochen liegt Regelsuche 4,89 % bzw. 4,29 % über den
[Kosten von SELF](../../research/benchmarks/energy-control/ties-summary.csv).

**Folgerung.** Keine Empfehlung zum Austausch bestehender Regler.
Die Versuche begründen weitere Tests für unsichere Vorhersagen und
gleiche Komfortziele an unabhängigen Gebäudemodellen.

- [`EnergyStudy.java`](../../research/benchmarks/energy-control/EnergyStudy.java#L14) <!-- strategy-code: research/benchmarks/energy-control/EnergyStudy.java | final class EnergyStudy { -->
- [`PlantTest.java`](../../research/benchmarks/energy-control/PlantTest.java#L5) <!-- strategy-code: research/benchmarks/energy-control/PlantTest.java | final class PlantTest { -->

## Gruppenweise Auswahl und Neuanpassung von Formeln

**Hypothese.** Zwei wiederholte Dreifachteilungen nach Versuchseinheit und
gemeinsam transformierte Eingänge können die Auswahl einer Formel für neue
Werkzeuge oder Rezepturen stabilisieren.

**Umsetzungsstand.** `GroupedFormulaSearch.fit` bewertet vorgegebene
Modellfamilien auf jeweils vollständig zurückgehaltenen Gruppen. Nur Achsen
mit positiver Untergrenze werden logarithmiert. Das gewählte Verfahren passt
alle freien linearen Koeffizienten mit QR auf sämtlichen Trainingszeilen an.
Jede Formel muss die Intervallprüfung im vorgegebenen Betriebsbereich bestehen.
Die bisherige `ScientificSearch` bleibt unverändert.

**Befund.** Sechs Tests prüfen unter anderem Gruppenisolation, eine gemeinsame
logarithmische Wechselwirkung und die Neuanpassung auf 1.301 Zeilen.
Reproduktion über `mvn -pl regelsuche-math-algorithms -am -Dtest=GroupedFormulaSearchTest -Dsurefire.failIfNoSpecifiedTests=false test`.

**Folgerung.** Die interne Rangfolge belegt keine Überlegenheit auf unabhängigen
Daten. Bei Zeitreihen bleiben chronologisch spätere Prüfperioden erforderlich.

- [`GroupedFormulaSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GroupedFormulaSearch.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GroupedFormulaSearch.java | public final class GroupedFormulaSearch { -->
- [`GroupedFormulaSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GroupedFormulaSearchTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GroupedFormulaSearchTest.java | class GroupedFormulaSearchTest { -->

## Adaptive Kombination lokaler Formeln

**Hypothese.** Lokal unterschiedliche Steigungen und ein Paar von Modellen mit
komplementären Fehlern können den Rückstand einzelner globaler Formeln mindern.

**Umsetzungsstand.** `AdaptiveFormulaSearch.fit` ergänzt die wiederholte
Gruppenprüfung um zwei Pfade. Beide bauen stufenweise Korrekturen am negativen
Gradienten des quadratischen Verlustes auf. Pro Stufe konkurrieren entweder
stetige Knickfunktionen oder lokale Stufen und Steigungen. Nach drei Stufen
entscheidet der gemessene Rückgang des Gruppenfehlers über Zusatzblöcke.
Die Suche kombiniert die Vorhersagen zweier Verfahren über Kreuzprodukte der
zurückgehaltenen Fehler. Gleiche Ausdrucksbäume werden zusammengefasst.
Die gemeinsame QR-Anpassung aller linearen Koeffizienten und eine auf höchstens
16 Beiträge reduzierte Fassung werden als eigene Alternativen geprüft.
Die diskreten Knickpunkte bleiben bei der Koeffizientenanpassung fest.

**Befund.** Sechs zusätzliche Tests prüfen unter anderem wechselnde lokale
Steigungen, die Aufhebung gegensätzlicher Fehler, Budgetgrenzen und die
gemeinsame Neuanpassung. Reproduktion mit
`mvn -pl regelsuche-math-algorithms -am -Dtest=AdaptiveFormulaSearchTest,GroupedFormulaSearchTest -Dsurefire.failIfNoSpecifiedTests=false test`.

**Folgerung.** Auch die Kombination unterliegt einer Auswahlverzerrung.
Entscheidend bleibt ihre Prüfung an extern zurückgehaltenen Messreihen.

- [`AdaptiveFormulaSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveFormulaSearch.java#L22) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdaptiveFormulaSearch.java | public final class AdaptiveFormulaSearch { -->
- [`ResidualRules.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualRules.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualRules.java | final class ResidualRules { -->
- [`AdaptiveFormulaSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveFormulaSearchTest.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdaptiveFormulaSearchTest.java | class AdaptiveFormulaSearchTest { -->

## Gemeinsame Vorhersageauswahl bei Messrauschen

**Hypothese.** Eine Anpassung an verrauschte Ziele und eine getrennte Auswahl in Einsatz-Einheiten verbessern die adaptive Suche unter demselben Prozesszeitlimit.

**Umsetzungsstand.** Optionale, bereichsgeprüfte Auswahl mit gemeinsamem Zeitlimit und Reserve für die abschließende Anpassung. Graph- und Kompositionskandidaten werden bei der Herkunftserfassung registriert.

**Befund.** Im [Vergleich](../../research/benchmarks/predictive-portfolio/README.md) mit Adaptive verbessert sich der RMSE bei acht von 13 bekannten und einer von drei zusätzlichen Messreihen. Der Median über alle 16 beträgt +0,33 % bei höherem mittlerem Verbrauch.

**Folgerung.** Beide Wege erhalten. Vor einer Standardumstellung den Vorteil auf neuen unabhängigen Zeitfenstern nachweisen.

- [`PredictivePortfolio.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PredictivePortfolio.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PredictivePortfolio.java | public final class PredictivePortfolio { -->
- [`ApproximateStructure.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ApproximateStructure.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ApproximateStructure.java | final class ApproximateStructure { -->
- [`PredictivePortfolioTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PredictivePortfolioTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PredictivePortfolioTest.java | class PredictivePortfolioTest { -->

## Gruppenprüfung auf dreizehn Messreihen

**Hypothese.** Wiederholte Gruppenwahl, gemeinsame Anpassung und lokale
Korrekturen können die stärkste gemessene Fremdfamilie bei gleichem CPU-Limit
um mindestens zehn Prozent im RMSE übertreffen.

**Umsetzungsstand.** [Versuch und Reproduktion](../../research/benchmarks/grouped-formulas/README.md)
mit zehn bekannten und drei weiteren Messreihen. Getrennte Läufe für die
bisherige Suche, die gruppierte Kontrolle und die vorab festgelegte adaptive
Variante. Eine CPU und höchstens 45 Prozess-CPU-Sekunden je Familie und Split.

**Befund.** In [628 gültigen Läufen](../../research/benchmarks/grouped-formulas/comparison/runs.csv)
lag Adaptive auf acht Reihen vor der bisherigen Suche und auf zwei knapp vor
der jeweils besten externen Familie. Bei CNC (+4,03 %) und Auto MPG (+0,49 %)
schließen beide Intervalle null ein. Keine Reihe erfüllt alle Erfolgskriterien.
`python3 verify.py` im Versuchsordner prüft die [Übersicht](../../research/benchmarks/grouped-formulas/comparison/summary.csv)
an den gespeicherten Blockfehlern.

**Folgerung.** Beide Varianten bleiben optional. Die bisherige Suche ist
beispielsweise bei Auto MPG genauer. Der Vergleich bewertet die gemeinsame
Erweiterung und kann Einzelbeiträge nur zwischen den zwei Stufen unterscheiden.

- [`Panel.java`](../../research/benchmarks/grouped-formulas/src/Panel.java#L9) <!-- strategy-code: research/benchmarks/grouped-formulas/src/Panel.java | public final class Panel { -->

## Gruppenweise gelernte Verknüpfungen von Teilmodellen

**Hypothese.** Eine gruppengetrennte Bewertung der Elternknoten erzeugt bei gleichem Suchbudget nützlichere Zusammensetzungen als zufällige Elternwahl.

**Umsetzungsstand.** Optionale Java-Suche über drei Schichten aus angepassten Teilfunktionen. Der [Versuch](../../research/benchmarks/learned-structures/README.md) prüft den besten Vorschlag auf einer separaten Validierungsmenge gegen das Portfolio aus #1859. Die Kontrollvariante ändert nur die Elternwahl.

**Befund.** Ein gemeinsamer Sieg über Portfolio und Zufallskontrolle auf sieben neuen Reihen. Der mediane RMSE-Vorteil gegenüber dem Portfolio ist null. Bei Dampfdruck schlägt ein nachträglich geprüfter kubischer Spline die gelernte Struktur.

**Folgerung.** Das vorab gesetzte Ziel ist verfehlt. Keine Standardaktivierung. Mehr Verknüpfungen allein sind durch diese Messung nicht begründet.

- [`LearnedStructureSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LearnedStructureSearch.java#L21) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/LearnedStructureSearch.java | public final class LearnedStructureSearch { -->
- [`LearnedStructureSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LearnedStructureSearchTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/LearnedStructureSearchTest.java | class LearnedStructureSearchTest { -->

## Auswahl aus bekannten Messwerten nach der Struktursuche

**Hypothese.** Der gemeinsame Fehler über die Fit- und Validierungszeilen hilft, wenn die letzte Entscheidung zwischen zwei fertigen Modellen von wenigen Validierungszeilen abhängt.

**Umsetzungsstand.** Optionale Paarentscheidung mit unveränderten Koeffizienten. Überlauf einer Einzelachse und unzulässige Skalierung einer Rohstruktur schließen jeweils nur das betroffene Modell aus.

**Befund.** Im [Vergleich](../../research/benchmarks/selection-audit/README.md) mit der bisherigen Validierungswahl sinkt der Test-RMSE auf 14 von 30 Reihen, 12 bleiben gleich und vier werden schlechter. Auf sieben zusätzlichen Reihen sind es fünf Verbesserungen und zwei Rückschritte. Die Neusortierung aller Kandidaten verschlechtert 17 Reihen.

**Folgerung.** Die gemeinsame Bewertung bleibt auf ausdrückliche Paarvergleiche begrenzt. Die interne Rangfolge und die Trennung von Test- und Auswahlzeilen bleiben erhalten.

- [`FinalistSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FinalistSelection.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FinalistSelection.java | public final class FinalistSelection { -->
- [`FinalistSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FinalistSelectionTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FinalistSelectionTest.java | class FinalistSelectionTest { -->

## Vier getrennte Ergebnisse der Formelsuche

**Hypothese.** Ein vom Suchverfahren getrennter Verlauf schützt die beste bekannte Anpassung auch dann, wenn die nächste Generation andere Eltern benötigt.

**Umsetzungsstand.** Die reguläre Suche führt für auswertbare Formeln den kleinsten RMSE auf allen bekannten Zeilen, das Validierungsminimum, die einfachste Formel innerhalb von fünf Prozent des Gesamtminimums und eine Formel mit geringer Randempfindlichkeit. Die letzte Rolle setzt höchstens zehn Prozent Mehrfehler in der Validierung voraus. Der Vergleich verschiebt keine Testwerte in die Auswahl. Die bisherige Rangliste der wissenschaftlichen Suche bleibt separat zugänglich.

**Befund.** Gegenüber 2067c07 bei gleichem CPU-Limit ergaben 138 Hauptaufteilungen von 35 Reihen 67.805 Portfolioeinträge ohne Anstieg des laufenden Minimums. Die beste Anpassung reduzierte den bekannten Fehler auf 33 Reihen, bei zwei blieb er gleich. Auf Testzeilen ergaben sich 13 Verbesserungen und 20 Verschlechterungen. Der erweiterte Validierungssieger verschlechterte 23 Reihen. Zwei weitere NOₓ-Fenster sind Zusatzkontrollen.

**Folgerung.** Beide Minima ausgeben. Die Vergrößerung des Auswahlpools ist keine belegte Prognoseverbesserung. Die Randempfindlichkeit ist eine lokale Heuristik. Für Prognosen ist eine neue externe Prüfung nötig.

- [Messprotokoll](formula-leaders.csv)
- [`FormulaLeaders.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaLeaders.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaLeaders.java | public record FormulaLeaders(List<Entry> entries, List<ForecastSelection.Assessment> assessments) { -->
- [`FormulaLeadersTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaLeadersTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaLeadersTest.java | class FormulaLeadersTest { -->

## Anpassung bekannter Messwerte und gelernte Prognoseauswahl

**Hypothese.** Wenn fast gleiche Vorhersagen nur einen Platz belegen, können Stabilität und wiederholte Kalibrierung einen Teil des Abstands zur nachträglich besten Testformel schließen.

**Umsetzungsstand.** Die direkte Suche mit ScientificSearch liefert das Minimum auf den übergebenen Messwerten. Das Portfolio verwendet eine getrennte Prognosewahl. Es prüft bis zu 32 verschiedene Vorhersageverläufe in drei Aufteilungen mit je drei Falten. Neu geschätzt werden nur der äußere Faktor und der Achsenabschnitt. Die Auswahlgewichte wurden einmalig auf 29 Aufteilungen aus sieben separaten Reihen gelernt. Unter vier Validierungszeilen entfällt die Kalibrierung. Ein erschöpftes Zeitbudget erlaubt den Rückfall auf die Validierungswahl.

**Befund.** Bei 45 CPU-Sekunden je Aufteilung und Variante gewinnt die Prognose gegen den reinen Validierungssieger bei 18 der 35 bisherigen Reihen, bleibt sechsmal gleich und verliert elfmal. Auf sechs weiteren Reihen gab es fünf Verbesserungen und einen Gleichstand. Die medianen Fehlerreduktionen betragen 0,68 und 0,91 Prozent. Die Summe der relativen Testfehlerverbesserungen erreicht 16,22 und 23,07 Prozent der jeweils möglichen Verbesserung im gleichen Pool. Der Vergleich zur archivierten früheren Wahl ergibt 16,20 Prozent.

**Folgerung.** Beide Ziele getrennt ausweisen. Die mediane Prognoseverbesserung ist klein und einzelne Rückschritte sind groß. Aus der nachträglichen Auswahl auf allen beschrifteten Zeilen folgt kein Leistungsversprechen für unbekannte Messwerte.

- [RMSE je Reihe und Anteile am Potenzial](forecast-selection.csv)
- [`ForecastSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ForecastSelection.java#L16) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ForecastSelection.java | public final class ForecastSelection { -->
- [`ForecastSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ForecastSelectionTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ForecastSelectionTest.java | class ForecastSelectionTest { -->

## Entscheidungen der Gleichungssuche verfolgen

**Hypothese.** Ein gemeinsamer Übergang von vorgeschlagenen zu geprüften Formeln macht sichtbar, ob eine Formel verworfen, lediglich nicht weiter kombiniert oder für die Ausgabe übergangen wurde.

**Umsetzungsstand.** Die Fehlerrechnung führt Zeilenzahl und Fehlerquadratsumme zusammen. Gruppierte Suche und Portfolio teilen den erneuten Fit. Die wissenschaftliche Suche trennt Erzeugung, Prüfung, Erweiterung und Abschluss. SearchTrace erfasst auf Wunsch Übergänge, Eltern, Ablehnungsgründe und Haltepunkte im laufenden Aufruf.

**Befund.** Gezielte Tests prüfen Formeln mit gleicher Struktur und verschiedenen Parametern, opake Auswerter, Haltepunkte und die erneute Auswertung. Ein Budgetabbruch kann eine ganze Restliste betreffen.

**Folgerung.** Nur die tatsächlich beobachteten Übergänge lassen sich daraus ableiten. Die Vollständigkeit des Archivs und die Größe des gesamten Pakets sind getrennt zu messen.
- [`SearchTrace.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchTrace.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchTrace.java | public final class SearchTrace { -->
- [`SearchTraceTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchTraceTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchTraceTest.java | class SearchTraceTest { -->

## Deklarative Vollanpassung und Prüfung der Übergaben

**Hypothese.** Der Verbleib aller auf denselben Zeilen bewerteten Ergebnisse lässt sich durch explizite Archivübergaben prüfen. Gemeinsame Operationen sollen zugleich den verzweigten Code vereinfachen.

**Umsetzungsstand.** SearchFlow führt vier einzeln ausführbare Operationen mit gemeinsamem CPU-Budget aus. Vollanpassung nutzt alle vorliegenden Zielwerte. Die zeitlich begrenzte Erzeugung und die Übernahme bereits erzielter Bewertungen sind getrennt. 15 Anbieter teilen die Einstiegsmethoden und drei Suchklassen die exakte Wiederholungsprüfung.

**Befund.** Bei 41 Reihen und je 45 CPU-Sekunden Gesamtbudget blieb jede Siegerformel unverändert. Im Pilotlauf blieben 73 symbolische Einträge liegen. Nach der Korrektur gelangten alle 10.869 Einträge aus beiden Teilarchiven in das Ergebnisarchiv. Für 24 frühere Formeln ohne direkte Spur reproduzierten acht isolierte Läufe den Unterschied durch den Abbruchpunkt. Die höchste Methodenkomplexität sank von 60 auf 41, die Zeilen in wiederholten Folgen von 403 auf 271. Der produktive Paketumfang wuchs gegenüber der Vollversuchsgrundlage um 154 Codezeilen.

**Folgerung.** Der Verlust an der Übergabe ist behoben. Die Messung belegt weder eine allgemeine Verringerung der Gesamtkomplexität noch eine höhere Trefferquote. Nie erzeugte Lösungen bleiben außerhalb der Verlustbilanz.

- [Aufbau, Grenzen und Messwerte](https://github.com/carstenartur/Regelsuche/blob/57c53372ddbefa25e8ce267ec767da7c3452fa32/research/benchmarks/architecture-flow/README.md)
- [`SearchFlow.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchFlow.java#L26) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchFlow.java | public record SearchFlow(long milliseconds, List<Step> steps, FormulaLanguage language, List<Binding> bindings, -->
- [`SearchFlowTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchFlowTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchFlowTest.java | class SearchFlowTest { -->

## Koeffizienten und Termvorrat im beschreibenden Suchplan

**Hypothese.** Das erneute Anpassen der aktiven Terme ohne Strafterm, ihre gemeinsame Auswahl und zusätzliche Potenzprodukte senken den Fehler, ohne frühere Sieger aus dem Archiv zu entfernen.

**Umsetzungsstand.** Die Operationen refit, combine und expand nutzen das gemeinsame Ergebnisarchiv. SearchTrace prüft externe Vergleichsformeln nachträglich auf Fehler, Größe und Bereich. Prognoseaufrufe und vorhandene Pläne bleiben unverändert.

**Befund.** Auf 59 weiteren Vollreihen mit je 45 CPU-Sekunden erzielt der neue Plan gegenüber dem früheren Plan 51 Verbesserungen und acht Gleichstände. Bei höchstens bisheriger Siegergröße bleiben 42 Verbesserungen und 17 Gleichstände. Gegen vier explizite Referenzen ergeben sich 31 Siege, 25 Gleichstände und drei Niederlagen. Gegen die jeweils beste von elf Methoden einschließlich Bäumen bleibt ein Sieg bei 33 Gleichständen und 25 Niederlagen.

**Folgerung.** Die drei überlegenen Referenzpolynome überschreiten in der geprüften Darstellung die Knotengrenze. Das ist keine Garantie für das Auffinden gleichwertiger kompakterer Formeln. Die häufig längeren Sieger und die Beschränkung auf bekannte Zielwerte erfordern eine eigene Prüfung der Prognose.

- [Messprotokoll, Einzelergebnisse und Grenzen](https://github.com/carstenartur/Regelsuche/blob/57c53372ddbefa25e8ce267ec767da7c3452fa32/research/benchmarks/architecture-flow/series59/README.md)
- [`TermSearch.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TermSearch.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TermSearch.java | final class TermSearch { -->
- [`TermSearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TermSearchTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TermSearchTest.java | class TermSearchTest { -->

## Gemeinsame Suchsprache und vollständige Polynomräume

**Hypothese.** Vollständige Polynome mit wiederverwendeten Koordinaten können die drei verbleibenden Rückstände auf explizite Vergleichsformeln schließen.

**Umsetzungsstand.** SearchFlow verarbeitet typisierte Regeln, lokale Terme, Beobachtungen, Operatorvorgaben und Operationen. Die optionale Polynomstufe löst bis Grad fünf und erzeugt eine geschachtelte Hornerform. Abschlussentscheidungen verweisen auf den Sieger.

**Befund.** Auf 59 bekannten Reihen unter je 45 CPU-Sekunden erzielt der Plan gegen vier explizite Verfahren 31 Siege und 28 Gleichstände. Bei 1.024 Baumknoten bleiben zwei Niederlagen, bei 1.024 geteilten Knoten eine. Erst bei 1.024 geteilten Operationen entfallen alle drei. Bei höchstens bisheriger Siegergröße gibt es keine Verbesserung.

**Folgerung.** Gegen die besten elf Verfahren bleiben 25 Niederlagen. Die unabhängige numerische Projektion bestätigt in allen 25 Fällen die Grenze des Polynomraums. Weitere Ansätze müssen bei festem Größenbudget andere Funktionen erschließen.

- [Protokoll und Messdaten](https://github.com/carstenartur/Regelsuche/blob/57c53372ddbefa25e8ce267ec767da7c3452fa32/research/benchmarks/architecture-flow/shared59/README.md)
- [`PolynomialPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialPlan.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialPlan.java | final class PolynomialPlan { -->
- [`SearchProgramTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchProgramTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchProgramTest.java | class SearchProgramTest { -->

## Stückweise konstante Modelle und der Preis der Interpolation

**Hypothese.** Mit Schwellwerten kann die Formelsuche die 25 Rückstände gegenüber den elf Vergleichsverfahren auf bekannten Eingaben schließen.

**Umsetzungsstand.** Die optionale Stufe partition erzeugt geschachtelte split-Ausdrücke aus den bereits erlaubten Rechenoperationen. Frühere Kandidaten bleiben erhalten. Die Auswertung trennt Größenbeschränkungen, die Untergrenze bei wiederholten Eingaben und eine ergänzende Prüfung auf zurückgehaltenen Eingabegruppen.

**Befund.** Bei 45 CPU-Sekunden je Reihe werden mit 1.024 geteilten Operationen 18 von 25 Rückständen aufgeholt. Mit explizit erweitertem Größenlimit ergeben sich sechs Siege, 53 Gleichstände und keine Niederlage. Auf den 25 gruppiert zurückgehaltenen Stichproben verliert die isolierte neue Stufe dagegen in jeder Reihe gegen Extra Trees.

**Folgerung.** Die neue Stufe dient der Beschreibung bekannter Werte. Eine gute Interpolation belegt keine gute Vorhersage. Der Vorhersagemodus bleibt unverändert.

- [Protokoll, Größenanalyse und Gegenprobe](https://github.com/carstenartur/Regelsuche/blob/57c53372ddbefa25e8ce267ec767da7c3452fa32/research/benchmarks/architecture-flow/regions59/README.md)
- [`PartitionPlan.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PartitionPlan.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PartitionPlan.java | final class PartitionPlan { -->
- [`PartitionPlanTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PartitionPlanTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/PartitionPlanTest.java | class PartitionPlanTest { -->

## Exakte Kompression auf den beobachteten Punkten

**Hypothese.** Wiederverwendbare Schwellwerttests, zusammenhängende Bereiche und lokale Geraden verkürzen die bisherigen Sieger ohne Änderung ihrer Werte auf den Messpunkten.

**Umsetzungsstand.** Die optionalen Operationen share, merge und local wirken auf den aktuellen Sieger und prüfen die Bitmuster seiner Vorhersagen. Die Zulassung erfordert weniger ausgeschriebene und höchstens gleich viele direkt ausgeführte Operationen.

**Befund.** Gegen #1867 mit gleicher CPU-Obergrenze werden 45 von 59 Formeln kürzer. Bei 6.041 bitgleichen Werten sinkt die Summe von 51.061 auf 28.131 ausgeschriebene und von 29.950 auf 17.885 direkte Operationen. In der separaten Gegenprobe auf 25 Reihen verschlechtert sich der Fehler bei 19.

**Folgerung.** Die Kompression ist für bekannte Messpunkte geeignet. Für neue Eingaben müssen Grenzen und lokale Formeln separat geprüft werden. Der zusätzliche Nutzen der Bereichszusammenlegung war in dieser Reihenfolge gering.

- [Messprotokoll und Einzelwerte](https://github.com/carstenartur/Regelsuche/blob/57c53372ddbefa25e8ce267ec767da7c3452fa32/research/benchmarks/architecture-flow/compression59/README.md)
- [`RegionCompression.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RegionCompression.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RegionCompression.java | final class RegionCompression { -->
- [`RegionCompressionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RegionCompressionTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/RegionCompressionTest.java | class RegionCompressionTest { -->

## Parametrisierte Teilfunktionen aus gemeinsamen Ausdrücken

**Hypothese.** Wiederkehrende Operationsfolgen mit unterschiedlichen Operanden lassen sich als lokale Funktionen kürzer beschreiben, auch wenn einmal verwendete Zwischenwerte vorher eingesetzt werden.

**Umsetzungsstand.** Die abschließende Suchoperation abstract entdeckt überlappungsfreie Paare auf dem bereits geteilten Rechenplan. Sie verrechnet Definitionen mit den eingesparten Symbolen und prüft beim Einlesen den entfalteten Baum.

**Befund.** Bei gleicher Obergrenze von 45 CPU-Sekunden je Reihe werden gegenüber #1868 46 Programme kürzer und 13 bleiben unverändert. Nach dem Einsetzen einmal benutzter Namen sinkt die Symbolzahl von 36.533 auf 28.344. Alle 6.041 Vorhersagen sind bitgleich. Die Auswertung benötigt weiterhin 17.885 direkte Operationen über alle Sieger.

**Folgerung.** Eine kompaktere Darstellung verkürzt den Rechenweg nicht von selbst. Ob wiederkehrende Strukturen die Suche auf neuen Reihen verbessern, ist separat zu prüfen.

- [Protokoll und Messwerte](https://github.com/carstenartur/Regelsuche/blob/57c53372ddbefa25e8ce267ec767da7c3452fa32/research/benchmarks/architecture-flow/parameters59/README.md)
- [`ParameterDiscovery.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ParameterDiscovery.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ParameterDiscovery.java | final class ParameterDiscovery { -->
- [`ParameterDiscoveryTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ParameterDiscoveryTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ParameterDiscoveryTest.java | class ParameterDiscoveryTest { -->

## Übertragung gelernter Teilfunktionen auf neue Aufgaben

**Hypothese.** Wiederkehrende Funktionsformen aus 59 Reihen verbessern neue Anpassungen und Vorhersagen. Auf den beobachteten Eingaben erlauben exakt gleiche Zwischenwerte kürzere Rechenwege.

**Umsetzungsstand.** TransferLibrary verallgemeinert gemeinsame Operatoren, schätzt den Zusatznutzen auf gruppierten Teilmengen und speichert Formen mit Kosten und Unterstützung. SearchFlow kann transfer und rewrite vor abstract ausführen. Die Vorhersage wählt unabhängig davon durch innere Kreuzvalidierung und nutzt keine beobachtungsgebundene Umschreibung.

**Befund.** Unter 45 CPU-Sekunden je Verfahren und Tabelle erreicht bereits #1869 auf allen 54 neuen Tabellen die empirische Fehleruntergrenze. Bei 18 Gewinnern spart rewrite zusammen 265 direkte Operationen. Die 5.740 Werte bleiben bitgleich. Gegen die eigene Vorhersage ohne Bibliothek stehen 8 Verbesserungen 11 Verschlechterungen gegenüber. Auch nachträglich optimale Auswahl aus dem Menü verliert 41-mal gegen den besten jeweiligen Vergleich.

**Folgerung.** Die Umschreibung eignet sich für bekannte Eingaben. Für Vorhersagen fehlen sowohl verlässliche Auswahl als auch geeignete Modelle. Keine Empfehlung für eine automatische Aktivierung des Transfers.

- [Protokoll und Messwerte](../../research/benchmarks/architecture-flow/transfer54/README.md)
- [`TransferLibrary.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TransferLibrary.java#L15) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TransferLibrary.java | public final class TransferLibrary { -->
- [`TransferLibraryTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TransferLibraryTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/TransferLibraryTest.java | class TransferLibraryTest { -->

## Ausdrucksfähigkeit und Auswahl in den 41 Vorhersagelücken

**Hypothese.** Der größere Suchplan erzeugt bereits konkurrenzfähige Formeln, die das Vorhersagemenü aus acht Optionen nicht berücksichtigt. Eine Auswahl nach innerem Gruppenfehler könnte sie identifizieren.

**Umsetzungsstand.** explainPrediction protokolliert Falten, Fehler und Gleichstände im selben Auswahlpfad. FormulaWitness führt externe let-Ausdrücke einzeln mit der vorhandenen Sprache aus. Die normale Aufnahmeprüfung bleibt getrennt. Ein Messprogramm prüft zusätzlich die Suchstufen in drei inneren Falten.

**Befund.** In 16 Fällen lässt sich die übersetzte Referenz als Gesamtformel anbieten. In 25 greift eine Größengrenze. Das Sucharchiv enthält in 29 der 41 Fälle eine auf Prüfwerten bessere Formel und einmal eine gleich gute. Die gruppierte Auswahl gewinnt einmal gegen die jeweils beste Referenz. Auf allen 54 Aufgaben stehen gegenüber #1870 21 Verbesserungen 21 Rückschritten gegenüber.

**Folgerung.** Weder die Größenlimits noch eine fehlende Funktion erklären allein die Niederlagen. Die Treffer im Archiv sind eine nachträgliche Diagnose. Suchstufen sind über Falten hinweg keine stabilen Modellidentitäten. Den experimentellen Selektor nicht als Standard aktivieren.

- [Einzelentscheidungen und Grenzen](../../research/benchmarks/architecture-flow/diagnosis41/README.md)
- [`FormulaWitness.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaWitness.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaWitness.java | public final class FormulaWitness { -->
- [`ForecastTraceTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ForecastTraceTest.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ForecastTraceTest.java | class ForecastTraceTest { -->

## Iterativer Rechengraph für angebotene Modelle

**Hypothese.** Die Größe eines ausgeschriebenen Ausdrucks überschätzt die Kosten bei Wiederverwendung.

**Umsetzungsstand.** Die Übersetzung verarbeitet Eingabeknoten nach Objektidentität und fasst gleiche Operationsschritte über ihre bereits bekannten Operanden zusammen. Auswertung, Graphimport, Sprachfilter und Intervallprüfung benötigen keine rekursive Entfaltung. Der separate Archivimport prüft weiterhin höchstens 1.024 ausgeschriebene Knoten und Tiefe 64. Der beschreibende int-Zähler sättigt bei Integer.MAX_VALUE. Explizite positive Operationsgrenzen bleiben möglich.

**Befund.** Der Regressionstest führt 2.000 aufeinander aufbauende Selbstsubtraktionen in 2.000 Operationen aus und prüft Export, Import und Intervallprüfung. Die ausgeschriebene Größe überschreitet den int-Bereich.

**Folgerung.** Zulassung und Auswertung können auf dem tatsächlichen Rechenweg aufbauen. Der Test misst keinen Vorhersagegewinn.

- [`SharedFormula.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedFormula.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SharedFormula.java | final class SharedFormula { -->
- [`GraphReplayTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphReplayTest.java#L6) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GraphReplayTest.java | class GraphReplayTest { -->

## Gemessene Ressourcen und exakte Komplexität

**Hypothese.** Der Verzicht auf pauschale Größenfilter lässt mehr vollständige Modelle zu. Wie oft diese Modelle ohne fremde Hilfe gefunden werden, muss getrennt geprüft werden.

**Umsetzungsstand.** SearchFlow lässt standardmäßig alle technisch adressierbaren Graphen zu. Eine positive Grenze für direkt ausgeführte Operationen und die Sprache bleiben konfigurierbar. Die Suchfrist und ein optionales Budget für tatsächlich allokierte Bytes beenden die Erzeugung kooperativ. Die Spur ordnet jedem gemeldeten Ereignis CPU-Zeit, Allokation und Heapbelegung zu. Die ausgeschriebene Größe wird intern mit long und bei Überlauf exakt mit BigInteger ermittelt. operationCount bleibt als veraltete int-Schnittstelle bestehen. Größenbeschränkte Metadaten und lokale Generatorbudgets nutzen explizit boundedOperationCount.

**Befund.** Geprüft sind ein Suchabbruch bei erschöpftem Allokationsbudget, der Erhalt des Mittelwerts, ein Baum mit 600 Blättern und die Unterscheidung der Größen 2^200 und 2^201 bei identischer Vorhersage. Die 2.000 Selbstsubtraktionen aus dem ersten Graphversuch haben exakt 2^2000 − 1 ausgeschriebene Operationen.

**Folgerung.** Heapbelegung und kumulierte Allokation sind verschiedene Größen. Eine Obergrenze des Prozesses bleibt für nicht unterbrechbare Arbeit notwendig. Suchstrategien wie die Zahl der Polynomgrade bleiben von der Zulassung fertiger Graphen getrennt.

- [`SearchResources.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchResources.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchResources.java | public final class SearchResources { -->
- [`SearchResourcesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchResourcesTest.java#L6) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchResourcesTest.java | class SearchResourcesTest { -->

## Einfluss der Graphgrenzen auf 54 Vorhersageaufgaben

**Hypothese.** Zusätzliche zugelassene Formeln könnten die Niederlagen aus #1871 verringern.

**Umsetzungsstand.** Getrennte Prüfung der 41 Referenzprogramme, des Sucharchivs und der gruppierten Auswahl auf allen 54 festen Aufgaben. Nur der Importversuch sieht die fremden Formeln.

**Befund.** Alle 41 Referenzen sind zulässig, zuvor 16. Bei gleichem CPU-Limit bleibt die erweiterte Auswahl bei zwei Siegen, einem Gleichstand und 51 Niederlagen. Keine Niederlage wird aufgeholt. Bei poisons sinkt der innere Fehler mit Grad fünf, während der äußere Fehler steigt. Die übrigen 53 Fehler bleiben gleich.

**Folgerung.** Zulassung allein genügt nicht für Entdeckung oder verlässliche Auswahl. Die erneute Auswertung dieser Aufgaben ersetzt keine unabhängige Bestätigung.

- [Messprotokoll, Filterinventar und Einzelergebnisse](../../research/benchmarks/architecture-flow/graph54/README.md)
- [`GraphProbe.java`](../../research/benchmarks/architecture-flow/graph54/GraphProbe.java#L9) <!-- strategy-code: research/benchmarks/architecture-flow/graph54/GraphProbe.java | public final class GraphProbe { -->

## Strukturtreue gruppierte Vorhersage

**Hypothese.** Der Vergleich derselben Formelstruktur über alle inneren Suchen und die abschließende Anpassung reduziert Auswahlfehler gegenüber einer Gruppierung allein nach der Suchstufe.

**Umsetzungsstand.** SearchFlow.validateStructures vergleicht geordnete Rechengraphen je Stufe, lässt neu geschätzte Zahlenwerte außer direkten Exponenten zu und protokolliert fehlende Durchläufe. Alte und neue Auswahl sehen dieselben Sucharchive.

**Befund.** Bei 45 Prozess-CPU-Sekunden Obergrenze werden drei von 51 Niederlagen zu Siegen. Auf 54 Tabellen sinkt der Fehler 15-mal und steigt 20-mal. Der Median sinkt von 0,66909 auf 0,65126. Bei 19 Tabellen fehlt jede durchgängige Struktur der zuvor gewählten Stufe.

**Folgerung.** Die Filterung macht den Verlust sichtbar. Zu prüfen bleibt, ob sich fehlende Strukturen aus unabhängig festgelegten Vorlagen neu anpassen lassen und wie zuverlässig kleine innere Vorteile bei vielen Kandidaten sind.

- [Gepaarter Versuch auf 54 Tabellen](../../research/benchmarks/architecture-flow/structure54/README.md)
- [`StructureValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureValidation.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/StructureValidation.java | public final class StructureValidation { -->
- [`StructureValidationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructureValidationTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/StructureValidationTest.java | class StructureValidationTest { -->

### Suchprogramme mit benannten Zwischenwerten

**Hypothese.** Eine explizite Verbindung der Suchstufen erlaubt mehrere
Fortsetzungen derselben Anpassung und getrennte Analysen ihrer Restfehler.

**Umsetzungsstand.** SearchScript prüft die Bindungen vor der Ausführung.
SearchSession verwendet die Operationen von SearchFlow. Archive enthalten
die adaptive Termbasis und den Stand der Regionskompression. Ein Haltepunkt
erlaubt die Untersuchung aller bisher berechneten Variablen.

**Befund.** Die Modultests prüfen die Weitergabe der Termbasis und vergleichen
die Folge partition, share, merge, local mit dem direkten Java-Ablauf.
Die Tests prüfen auch, dass eine Fortsetzung die vorherige Suche nicht ausführt.

**Folgerung.** Prognosen auf unbekannten Eingaben und der Zeitaufwand der
Steuerung benötigen getrennte Messungen. Die Standardauswahl bleibt erhalten.

- [Anleitung und Beispiel](../search-script.md)
- [`SearchScript.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchScript.java#L13) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchScript.java | public final class SearchScript { -->
- [`SearchSession.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchSession.java#L17) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchSession.java | public final class SearchSession { -->
- [`SearchScriptTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchScriptTest.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/SearchScriptTest.java | class SearchScriptTest { -->

### Residuenprogramme und gemeinsame Zwischenstände

**Hypothese.** Eine zweite Suche auf den Residuen kann bei denselben
Suchoperationen bessere Vorhersagen liefern. Ein gemeinsamer Zwischenstand
spart wiederholte Arbeit beim Vergleich mehrerer Korrekturen.

**Umsetzungsstand.** Die Konsole speichert portable Zustände einschließlich
Termbasen und Gebietsteilungen. Lineare Programme mit abschließendem Minimum
lassen sich in einen SearchFlow übersetzen. Der Interpreter bleibt verfügbar.

**Befund.** In drei Reihen mit gleichem CPU-Limit stimmen alle 230 100 Werte
der fünf Java- und DSL-Paare bitgenau überein. Die Residuenpartition gewinnt
86 von 100 synthetischen Blindaufgaben und 28 von 54 bekannten Vergleichen.
Die interpretierte Steuerung braucht im Versuch 9,74 % mehr CPU-Zeit.
Gemeinsame Zwischenstände sparen gegenüber vollständigen Neustarts 26,60 %
und 29,91 %. Die manuelle Wiederverwendung in Java erzielt ähnliche Zeiten.

**Folgerung.** Die Suchreihenfolge und die Kombination der Restfehler eignen
sich als veränderbare Programme. Für einen automatischen Strategiewechsel
reichen die gemischten Ergebnisse nicht aus.

- [Protokoll, Vergleichsverfahren und Messreihen](../../research/benchmarks/typed-search/README.md)
- [`ScriptStateTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptStateTest.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptStateTest.java | class ScriptStateTest { -->

### Kandidaten einzeln untersuchen

**Hypothese.** Der Vergleich einer Formel mit ihren Vorwärtswerten, Residuen
und bedingten Umkehrwerten erleichtert die Diagnose ungeeigneter Kandidaten.

**Umsetzungsstand.** Die DSL bietet sortierte und gefilterte Archive, lokale
Schleifen und grafische Haltepunkte. Der Editor nutzt die Typprüfung des
Java-Compilers. Die Inversion setzt einen vorgegebenen monotonen Ast voraus.

**Befund.** Der Test speichert und lädt vor jeder Anweisung, prüft die Identität
des jeweiligen Kandidaten und vergleicht die Umkehrung der Vorhersagen mit den
Eingaben. Kontrollen decken leere Auswahlen, ungültige Intervalle und Polstellen ab.

**Folgerung.** Die Darstellung dient der Diagnose. Ein Gewinn bei der
automatischen Auswahl lässt sich daraus noch nicht ableiten.

- [Befehle, Grenzen und Beispiel](../search-script.md#kandidaten-untersuchen-und-umkehren)
- [`ScriptInverse.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptInverse.java#L7) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptInverse.java | final class ScriptInverse { -->
- [`ScriptEditor.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptEditor.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptEditor.java | final class ScriptEditor { -->
- [`ScriptIterationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptIterationTest.java#L10) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptIterationTest.java | class ScriptIterationTest { -->

### Freigabe mit Messgrenzen

**Hypothese.** Individuelle Fehlergrenzen, Kürzung und Übereinstimmung an
weiteren Eingaben senken falsche Freigaben um mindestens 30 Prozent bei
gleich vielen richtigen Entscheidungen und gleichem CPU-Limit.

**Umsetzungsstand.** Die DSL trennt `validate` und `accepted`. Eine
gesonderte Bestätigung erhält erst nach der Auswahl weitere Messwerte.

**Befund.** In 100 ERBench-Aufgaben sinkt die Zahl falscher numerischer
Freigaben von 97 auf fünf. Beide Arme erzielen drei numerische und null
symbolische Treffer. Auf 30 Temperaturkurven sinkt die Zahl falscher
Freigaben von 14 auf eine, die richtiger Freigaben von 16 auf zehn.

**Folgerung.** Das Ziel ist auf den Sensoren verfehlt. Keine automatische
Umstellung. Bei einer erneuten Prüfung müssen Enthaltungen mitgezählt werden.

- [Blindprotokoll, Entscheidungen und Einzelergebnisse](../../research/benchmarks/uncertainty/README.md)
- [`FormulaValidation.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaValidation.java#L14) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/FormulaValidation.java | public final class FormulaValidation { -->
- [`FormulaValidationTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaValidationTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/FormulaValidationTest.java | class FormulaValidationTest { -->

### Gekoppelte Speicher

**Hypothese.** Eine Bilanzvorgabe senkt den Fehler der freien Vorhersage
bei gleichem CPU-Budget auf zwei unabhängigen Aufgabentypen um zehn Prozent.

**Umsetzungsstand.** Gekoppelte Flussraten werden gemeinsam geschätzt.
Die DSL bietet `reservoir` und `thermal` für zwei gemessene Speicher.

**Befund.** Bei je zwölf synthetischen Zeitreihen sinkt der mittlere RMSE
gegenüber getrennten linearen Anpassungen um 35,2 und 40,4 Prozent. Vier
Wasserreihen verschlechtern sich.

**Folgerung.** Ein Vergleich mit offener Modellsuche auf realen
Zeitreihen bleibt erforderlich.

- [Versuch, Zeitschritte und Grenzen](balanced-flows.md)
- [`BalancedFlows.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BalancedFlows.java#L11) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/BalancedFlows.java | public final class BalancedFlows { -->
- [`BalancedFlowsTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BalancedFlowsTest.java#L19) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/BalancedFlowsTest.java | class BalancedFlowsTest { -->

### Erzeugende Funktionen mit Substitution

**Hypothese.** Eine vorgegebene implizite Gleichung bestimmt 100 weitere
Koeffizienten ohne erneute Anpassung.

**Umsetzungsstand.** Exakte Koeffizientenrechnung mit Substitutionen und
Zyklenindizes. Die DSL stellt `graphs` und `trees` bereit.

**Befund.** Bei A381961 und A000081 stimmen jeweils die 100 Koeffizienten
der Grade 36 bis 135 mit einer unabhängigen Rechnung überein.

**Folgerung.** Die Leistung betrifft die Auswertung vorgegebener Gleichungen.
Das Erkennen solcher Gleichungen aus Folgengliedern bleibt offen.

- [Gleichungen und Kontrollrechnungen](implicit-series.md)
- [`ImplicitSeries.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ImplicitSeries.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ImplicitSeries.java | public final class ImplicitSeries { -->
- [`ImplicitSeriesTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ImplicitSeriesTest.java#L18) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ImplicitSeriesTest.java | class ImplicitSeriesTest { -->
- [`ScriptResearchTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptResearchTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptResearchTest.java | class ScriptResearchTest { -->

### Gemeinsame Archivstrategie und Auswahl von Suchprogrammen

**Hypothese.** Eine innere Prüfmenge kann zwischen vorgegebenen
Suchprogrammen besser entscheiden als der kleinste Anpassungsfehler.

**Umsetzungsstand.** Die Archivabläufe in graph54, diagnosis41 und transfer54
lesen ein gemeinsames DSL-Programm. Die Stufen, Zeitanteile und
Operationsgrenzen stimmen mit den drei alten Plänen überein. ScriptSelection
vergleicht DSL-Programme innerhalb eines gemeinsamen Prozess-CPU-Budgets.

**Befund.** Auf 100 neuen synthetischen Aufgaben sinkt der Median des
normierten Fehlers bei gleicher Obergrenze um 4,2 Prozent gegenüber einem
festen Polynom. Der CPU-Verbrauch steigt auf das 9,7-Fache. Auf 100 weiteren
Aufgaben gewinnt die innere Prüfung bei identischer Rechenarbeit 72-mal,
verliert 13-mal und liegt 15-mal gleichauf. Dort wählt die Referenz nach
Anpassungsfehler immer die Partition.

**Folgerung.** Die automatische Wahl bleibt optional. Ein Vorteil bei
identischem CPU-Verbrauch gegenüber einer guten festen Strategie ist offen.

- [Protokoll und Einzelergebnisse](../../research/benchmarks/script-selection/README.md)
- [Gemeinsames Archivprogramm](../../regelsuche-math-algorithms/src/main/resources/de/regelsuche/math/algorithms/scientific/archive.rsearch)
- [`ScriptSelection.java`](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptSelection.java#L8) <!-- strategy-code: regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptSelection.java | public final class ScriptSelection { -->
- [`ScriptSelectionTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptSelectionTest.java#L12) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScriptSelectionTest.java | class ScriptSelectionTest { -->
- [`ArchiveProgramTest.java`](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ArchiveProgramTest.java#L9) <!-- strategy-code: regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ArchiveProgramTest.java | class ArchiveProgramTest { -->
