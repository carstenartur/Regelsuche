# Formelsuche in SDK, Kommandozeile und Workbench

Der Einstieg für Messreihen ist `RegelsucheDiscovery.equations()`. Der zurückgegebene Java-Builder liest dieselben Profile und Fähigkeiten wie das Kommando und die Workbench. Wer bereits Arrays besitzt, benötigt keine CSV-Datei.

## Java 25

```java
import de.regelsuche.math.algorithms.scientific.*;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.time.Duration;
import java.util.Map;

// Innerhalb einer Methode mit double[][] x und double[] y
var engine = RegelsucheDiscovery.equations()
    .profile(SearchProfile.SYMBOLIC_REGRESSION)
    .overrides(Map.of(SearchCapability.JOINT_SCALE, ActivationMode.DISABLED))
    .cpuBudget(Duration.ofSeconds(2))
    .wallBudget(Duration.ofSeconds(10))
    .build();

var solution = engine.discover(x, y);
solution.bestFormula().ifPresent(f -> System.out.println(f.expression()));
System.out.println(solution.selectionReason());
solution.plan().decisions().forEach(System.out::println);
solution.costs().forEach(System.out::println);
```

Die Methode `capabilities(EnumSet.of(...))` ersetzt die Profilauswahl. `overrides(Map.of(...))` ändert einzelne Vorgaben gemeinsam. Bei widersprüchlichen Voraussetzungen setzt sich ein explizites Verbot durch. Die Entscheidungen im Plan beschreiben die Einplanung. Welche Schritte die Suche tatsächlich ausführen konnte, zeigen die Diagnoseeinträge in `solution.run().result().diagnostics().stages()`. Die CPU-Vorgabe zählt standardmäßig den aufrufenden Plattform-Thread. Die Abbruchkontrolle erfolgt kooperativ.

Einige numerische Prädiktoren besitzen keinen transportablen Formelbaum. Der unveränderte Ranglisteneintrag bleibt über `solution.run().result().best()` erreichbar. Der optionale Schalter `positiveRealReciprocals(true)` setzt voraus, dass bei jeder betroffenen Umformung z und 1/z im gesamten vorgesehenen Definitionsbereich endlich, positiv und reell sind. Positive Trainingswerte allein belegen dies nicht.

### Welche Formeln darf ein Verfahren vorschlagen?

Die Verfahrensauswahl und die Formelsprache sind zwei getrennte Einstellungen. Ein Aufruf kann beispielsweise die symbolische Regression verwenden und bestimmte Operatoren bevorzugen.

```java
import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;

// Innerhalb einer Methode mit den obigen Imports
var engine = RegelsucheDiscovery.equations()
    .profile(SearchProfile.SYMBOLIC_REGRESSION)
    .preferredOperators(ADD, SUBTRACT, MULTIPLY, DIVIDE, SIN, COS, TAN, LOG, EXP)
    .cpuBudget(Duration.ofMillis(150))
    .build();
var result = engine.discover(x, y);
```

Die neun Operationen stammen aus dem [ERBench-Leitfaden](https://equation-discovery.ti2.fmi.uni-jena.de/submission/submission.html). Die Voreinstellung ist optional. Der [Vergleich](research/operator-selection-20261230/README.md) beschreibt Nutzen und Grenzen. Für eine Kalibrierung kann man stattdessen eine enge Sprache vorgeben.

```java
var calibration = RegelsucheDiscovery.equations()
    .allowedOperators(ADD, MULTIPLY)
    .allowedConstants()
    .build();
```

| Builder und JSON-Schlüssel | Bedeutung |
| --- | --- |
| `allowedOperators` | Harte Grenze für den ausführbaren Baum. Eine leere Liste lässt nur Eingaben und Zahlen zu. Ohne Angabe sind alle Operatoren erlaubt. |
| `preferredOperators` | Bei aktivem `ELEMENTARY_FUNCTIONS` werden bevorzugte Grundterme früh geprüft. Bei reiner Präferenz müssen sie ohne Anpassung den Mittelwert auf der Anpassungsmenge schlagen. Die rekursive Suche ordnet die Operatoren entsprechend. Alle bevorzugten Operatoren müssen erlaubt sein. Andere erlaubte Kandidaten können gewinnen. |
| `allowedConstants` | Auswahl benannter Wörterbuchkonstanten `PI`, `E` und `SQRT_TWO`. Die jeweilige Konstruktion mit `4*atan(1)`, `exp(1)` oder `sqrt(2)` muss ebenfalls erlaubt sein. Numerische Koeffizienten bleiben frei. |

Die Java-Methoden akzeptieren Mengen oder einzelne Enum-Werte. Im JSON entspricht jeder Schlüssel einer Liste von Namen. Ohne die drei Felder gilt das bisherige Verhalten. Die Grenzen gelten für die Operationen im ausgeführten Formelbaum. Eine Multiplikation `x*x` bleibt bei gesperrtem `POWER` zulässig. Die Anzeige eines älteren Modells kann dafür eine Potenzschreibweise verwenden. Für den geprüften Baum dient `bestFormula()`. Der Kern prüft auch Produkte ohne `POWER` und kann bei positiven Eingaben z. B. `exp(log(x)/2)` erzeugen. Das lokale Wurzelmodell im Browser setzt weiterhin `SQRT` voraus. Harte Einschränkungen schließen nicht prüfbare Prädiktoren aus. Bei `refine` wird eine unzulässige Eingangsformel abgewiesen.

### Automatik und Verbrauch

`STANDARD` aktiviert sieben Basisfamilien. Für passende Formeln prüft die Suche außerdem gemeinsame Skalierung, symbolische Konstanten und rationale Koeffizienten. `SYMBOLIC_REGRESSION` berücksichtigt weitere Familien und Diagnosen. Im Modus `AUTO` prüft der Kern für jeden Baum, ob die Operationen und der Anpassungsfehler das Verfahren rechtfertigen. Eine explizite Aktivierung überspringt diese Vorauswahl, die Prüfung der mathematischen Voraussetzungen bleibt bestehen.

Für eine gespeicherte `ScientificFormula original` liefert `engine.refine(original, x, y)` ein Ergebnis mit `original()`, `selected()`, `skipped()` und `costs()`. Bei einer Suche enthält `solution.archive()` die Berichte der einzelnen Bäume. SDK, CLI und HTTP geben die Kosten der Suche im JSON-Feld `costs` aus.

| Feld | Bedeutung |
| --- | --- |
| `procedure`, `calls` | Verfahren und Anzahl der beobachteten Aufrufe |
| `generated`, `admitted`, `validated` | An der Schnittstelle abgegebene, zur Prüfung zugelassene und erfolgreich geprüfte Vorschläge |
| `winner` | Die Stufe hat zur gewählten Ausgabe beigetragen. Der isolierte Nutzen erfordert einen Vergleich ohne diese Stufe. |
| `cpuNanos` | Exklusive CPU-Zeit auf dem aufrufenden Thread. Der Wert −1 steht für eine fehlende Messung. |

Gemeinsame Prüfungen werden separat gemessen. Die Summe der Stufen kann kleiner sein als die Aufrufzeit. Interne Versuche eines Anbieters sind nur sichtbar, soweit er sie ausgibt. Die Wahl von `PROCESS` für das Gesamtbudget ändert die Stufenmessung nicht.

`REAL_NORMALIZATION` lässt sich mit `enable(SearchCapability.REAL_NORMALIZATION)` gezielt erproben. Gleichwertige Schreibweisen können vom externen Auswerter je nach Referenz unterschiedlich bewertet werden. Der [Messbericht](research/adaptive-refinement-20261229/README.md) vergleicht die Profile und Gegenproben.

### Migration vorhandener Aufrufe

Die beiden SDK-Überladungen von `discoverEquationsWithOutputPowers` bleiben als veraltet markiert erhalten. Ihr bisheriger Aufrufpfad bleibt bestehen. Für neue Aufrufe mit identischem Profil gilt beispielsweise

```java
var result = RegelsucheDiscovery.equations()
    .enable(SearchCapability.OUTPUT_POWERS)
    .build().discover(x, y).run().result();
```

Die Gruppenvariante erhält `discover(x, y, seriesIds)`. Bereits bestehende `EquationSearchOptions` können über `equations().options(options)` übernommen werden. Für ein konfiguriertes Portfolio dient `EquationSearchConfiguration.toBuilder()` als Einstieg für einen unabhängigen Lauf. Bei aufeinanderfolgenden Messungen mit gemeinsamem Restbudget bleibt `ConfiguredEquationSearch.Session` zuständig.

## Kleine Restfehler und zusammengesetzte Konstanten

Im Profil `SYMBOLIC_REGRESSION` prüft `AUTO` auch `INVERSE_RESIDUALS` und `COMPOSITE_CONSTANTS`. Die erste Stufe sucht fehlende Eingaben in Produkten und Nennern. Die zweite prüft kurze Ausdrücke für gerundete Konstanten. Wer nur diese beiden Verfahren ergänzen möchte, kann sie mit `auto(SearchCapability.INVERSE_RESIDUALS)` und `auto(SearchCapability.COMPOSITE_CONSTANTS)` zum Standardprofil hinzufügen. `enable` fordert die Ausführung auch unter der geschätzten Mindestzeit an. Die äußere Frist gilt weiterhin.

`engine.refine(original, x, y).families()` trennt reelle Identitäten von empirisch passenden Varianten. Ein späterer Zeitablauf bei der Suche nach weiteren Alternativen erhält eine bereits geprüfte Wahl, ein expliziter Abbruch verwirft sie. Für eine verbindliche Obergrenze muss der Aufrufer auch die gesamte Laufzeit des Aufrufs prüfen. Der [Vergleich](research/inverse-refinement-20261229/README.md) zählt bei verspäteter Rückgabe nur die Eingangsformel.

## Kommandozeile

Die Befehle nach dem Namen des Anwendungsprogramms lauten

```sh
domains scientific list
domains scientific run auftrag.json
domains scientific fit messwerte.csv --profile symbolic-regression --disable joint-scale --cpu-ms 2000 --wall-ms 10000
domains scientific fit messwerte.csv --profile symbolic-regression --preferred-operators erbench
domains scientific fit messwerte.csv --allowed-operators ADD,MULTIPLY --allowed-constants none
```

Der Befehl `scientific run` verarbeitet den JSON-Export des Formellabors lokal mit den Grenzen der Workbench. Das Feld `cpuMillis` enthält eine ganze Zahl. Die Ausgabe ist ein JSON-Bericht.

Beim direkten Start der Klasse `de.regelsuche.sdk.discovery.cli.DiscoveryCli` entfällt das Präfix `domains`. Die Optionen `--enable`, `--disable` und `--auto` akzeptieren jeweils eine durch Kommas getrennte Liste. Doppelte Angaben führen zum Abbruch. Die explizite Zusicherung des reellen Definitionsbereichs erfolgt mit `--positive-real-reciprocals true`. Ohne Angaben gelten STANDARD, 2.000 ms CPU-Zeit und 10.000 ms Laufzeit. Die bestehende binäre Schnittstelle `EquationFitCli` bleibt für historische Versuche verfügbar.

Ein numerischer Datensatz hat keine Kopfzeile. Die letzte Spalte enthält den Zielwert. Dezimalzahlen verwenden einen Punkt. Spaltentrenner sind Komma, Tabulator oder Semikolon. Es gelten mindestens acht Beobachtungen. Die CLI liest höchstens 8 MiB mit bis zu 100.000 Zeilen und 64 Eingabespalten. Für Zeitreihengruppen und zusätzliche Hochpräzisionsterme steht die typisierte Java-API zur Verfügung.

## Workbench

Auf der Startseite **Formelsuche für Messwerte** öffnen oder direkt `/static/scientific-search.html` aufrufen. Die Vorgabe enthält 24 Beobachtungen für die Gerade y = 2x + 3. Unter **Verfahren anpassen** lassen sich die Fähigkeiten nach Bezeichnung, Phase und englischer Kurzbeschreibung filtern. Ein Profilwechsel setzt die Verfahrensauswahl zurück. Operatoren und Konstanten bleiben erhalten. Die Eingaben gehen ausschließlich beim Klick auf **Formel suchen** an den Workbench-Server.

Das [Formellabor](../browser/formellabor/README.md) kann eine Anfrage offline als JSON vorbereiten. In der Workbench übernimmt **Formellabor-JSON laden** die Daten und Einstellungen zur Kontrolle. Erst **Formel suchen** sendet die Anfrage.

**ERBench bevorzugen** gibt den neun Grundoperatoren des Leitfadens Vorrang, soweit sie erlaubt sind. Bereits gesperrte Operatoren bleiben gesperrt. Die zusätzliche Option **Nur bevorzugte erlauben** schließt alle übrigen Operatoren aus. Die Kombination beider Optionen sperrt zum Beispiel den Wurzeloperator `SQRT`. Wenn es auf die Trefferzahl ankommt, empfiehlt sich zunächst die Suche ohne Einschränkung. Im [Vergleich auf 512 Aufgaben](research/operator-selection-20261230/README.md) sank die Zahl numerisch richtiger Antworten bei harter Begrenzung von 141 auf 81.

Der GET-Aufruf von `/api/scientific-search` liefert denselben Katalog wie `domains scientific list`. Der POST-Aufruf nimmt JSON entgegen. Es gelten die gemeinsame Autorisierung des Servers, dessen Eingabelimit und zusätzliche Grenzen von 512 KiB, 1.024 Zeilen, 16 Eingabespalten, 2.000 ms CPU-Budget und 5.000 ms Laufzeit. Pro Serverinstanz ist eine gleichzeitige Ausführung vorgesehen. Ein bereits laufender Schritt kann bei kooperativer Begrenzung länger dauern.

```json
{
  "profile": "SYMBOLIC_REGRESSION",
  "overrides": {"JOINT_SCALE": "DISABLED"},
  "preferredOperators": ["ADD", "SUBTRACT", "MULTIPLY", "DIVIDE", "SIN", "COS", "TAN", "LOG", "EXP"],
  "cpuMillis": 1500,
  "positiveRealReciprocals": false,
  "data": "0,3\n1,5\n2,7\n3,9\n4,11\n5,13\n6,15\n7,17\n8,19\n9,21\n10,23\n11,25"
}
```

Die Ausgabe enthält unter anderem `formula`, `selectionReason`, `termination`, `decisions`, `costs` und `stages`. Ein Plan dokumentiert ausschließlich die Auswahl der Verfahren. Er ist kein Nachweis mathematischer Gleichheit mit einer unbekannten Referenz.
