# Explizit konfigurierte Formelkandidaten über HTTP

Stand: 2026-12-10. Diese Forschungs- und Entwicklerseite beschreibt einen
optionalen Transport für typisierte Formelkandidaten. Die lokale Qualifikation
prüft den Vertrag und die Grenzen. Eine Wirkung auf die Entdeckungsleistung
eines tatsächlich betriebenen Sprachmodells wurde nicht untersucht.

## Hypothese und Umsetzungsstand

Ein externes Modell kann aus Anpassungsdaten neue Formelstrukturen vorschlagen,
die anschließend denselben mathematischen Anpasser und dieselben Holdouts wie
lokale Anbieter durchlaufen. Ob solche Vorschläge die Abdeckung oder Auswahl
verbessern, ist eine eigene empirische Frage. Dieser Schritt stellt dafür einen
ausführbaren, ausdrücklich konfigurierten Zugang bereit.

`ConfiguredFormulaProvider` implementiert `EquationCandidateProvider` in
Discovery. `RegelsucheDiscovery.configuredFormulaProvider` delegiert an die
SDK-Fabrik `ConfiguredFormulaProposals.create`. Beide verwenden die bestehende
Kandidatenschnittstelle. Die Auswertung der
Formeln, die Parameteranpassung und die Rangbildung bleiben im mathematischen
Kern. Es kommen keine Abhängigkeiten hinzu; der Transport verwendet den
JDK-25-HTTP-Client und der Codec das bereits vorhandene Jackson.

Der Aufrufer gibt eine vollständige absolute HTTP(S)-URI einschließlich des
gewünschten Pfades, eine Modellkennung und einen `Supplier<String>` für den
vollständigen Authorization-Header an. Ein leerer String lässt den Header weg.
URI-Benutzerinformationen und Fragmente werden abgewiesen. Es gibt keine
Umgebungsvariablen, Endpointsuche oder Anfragen bei der Konstruktion.
Eine Anfrage beginnt ausschließlich beim expliziten Aufruf des Anbieters,
beispielsweise durch den bestehenden SDK-Discovery-Pfad:

```java
import de.regelsuche.discovery.scientific.ConfiguredFormulaProvider;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.net.URI;
import java.util.List;
import java.util.function.Supplier;

// endpoint, model, authorization, measurements und targets liefert der Aufrufer.
// endpoint ist die vollständige Chat-Completions-URI des gewünschten Dienstes.
try (var provider = RegelsucheDiscovery.configuredFormulaProvider(
        endpoint, model, authorization, ConfiguredFormulaProvider.Limits.standard())) {
    var result = RegelsucheDiscovery.discoverEquationsWithOptions(
            measurements, targets, EquationSearchOptions.standard(),
            List.of(provider), EquationCandidateBudget.standard());
    var transport = provider.diagnostics();
    // result enthält die regulär angepassten und validierten Kandidaten.
    // transport enthält ausschließlich Status und numerische Zähler.
}
```

Die Variablen `endpoint`, `model` und `authorization` besitzen dabei die Typen
`URI`, `String` und `Supplier<String>`. Die zusätzliche Überladung beider
SDK-Einstiege nimmt zuerst eine eigene kurze Anbieterkennung entgegen. Diese Kennung erscheint
in der gemeinsamen Suchdiagnose; sie sollte keine Zugangsdaten enthalten.
`close()` beendet ausstehende Transportarbeit dieses Anbieters, ohne auf einen
langsamen Server zu warten.

## Informationsgrenze und Datenformat

Der Anbieter erhält einen unveränderlichen `EquationCandidateContext` mit
ausschließlich Anpassungszeilen. Er wählt höchstens `maxRows` deterministisch
gleichmäßig über diese Zeilen aus, einschließlich der ersten und letzten
Zeile. Der Kern begrenzt den Kontext bereits auf 2 bis 1024 Zeilen und ein bis
acht Eingabespalten. Übertragen werden die ausgewählten Eingabevektoren und
Zielwerte, Spaltenzahl und Strukturobergrenzen. Seeds, Holdout-Zielwerte,
Holdout-Scores, Serienkennungen und Aufgabenidentitäten werden nicht übertragen.

Die Anfrage verwendet die Chat-Completions-Felder `model`, `messages`,
`temperature: 0`, `stream: false` und `max_tokens`. Der Systemtext verlangt
ausschließlich typisierte JSON-Bäume. Die erste Antwort muss unter
`choices[0].message.content` einen String mit genau diesem inneren Schema
enthalten:

```json
{
  "formulas": [
    {
      "op": "sin",
      "args": [
        {"op": "multiply", "args": [{"constant": 2.0}, {"input": 0}]}
      ]
    }
  ]
}
```

Jeder Knoten enthält genau `input`, genau `constant` oder genau `op` und `args`.
`input` ist ein gültiger ganzzahliger Spaltenindex; `constant` muss sich als
endliche `double`-Zahl darstellen lassen. Erlaubte einstellige Operatoren sind
`sin`, `cos`, `tanh`, `exp`, `log`, `abs` und `sqrt`; zweistellig sind `add`,
`subtract`, `multiply`, `divide` und `power`. Die mathematische Bedeutung stammt
unverändert aus `ScientificFormula`.

Unbekannte Felder oder Operatoren, falsche Stelligkeit, doppelte JSON-Felder,
nachfolgende JSON-Dokumente, Markdown, Formelstrings und nichtendliche Zahlen
werden abgewiesen. Code- oder Ausdrucksstrings werden nicht ausgeführt.
Anzahl, Knotenzahl und Tiefe werden vor der Rückgabe geprüft; die Wurzel hat
Tiefe null. Ein ungültiger Kandidat verwirft die gesamte Antwort. Eine leere
`formulas`-Liste ist eine gültige leere Antwort. Eine syntaktisch gültige Formel
kann an einzelnen Eingaben trotzdem undefiniert sein; diese mathematische
Eignung und die Parameterzahl prüft anschließend der gemeinsame Anpasser.

## Explizite Grenzen

`ConfiguredFormulaProvider.Limits` legt die Transportgrenzen fest. Der
gleichzeitig übergebene `EquationCandidateBudget` begrenzt die Formeln und die
nachgelagerte mathematische Arbeit. Für die Zahl der zurückgegebenen Formeln
gilt die kleinere der beiden Kandidatenobergrenzen.

| Grenze | Standard | Zulässige Konfiguration |
| --- | ---: | ---: |
| Übertragene Anpassungszeilen | 64 | 2 bis 256 |
| Formeln pro Antwort | 8 | 1 bis 64 |
| Serialisierte Anfragebytes | 65 536 | 256 bis 1 048 576 |
| Antwortbytes | 131 072 | 128 bis 1 048 576 |
| Angeforderte Ausgabetokens | 2 048 | 1 bis 16 384 |
| Anfrageslots je Anbieterinstanz | 1 | 0 bis 32 |
| Verbindungszeitlimit | 3 Sekunden | 1 Millisekunde bis 60 Sekunden |
| Zeitlimit für vollständige HTTP-Antwort | 10 Sekunden | 1 Millisekunde bis 120 Sekunden |

Die serialisierte Anfrage wird vor dem Abruf des Authorization-Headers auf
ihre Bytegrenze geprüft. Ein Anfrageslot wird atomar reserviert und auch bei
einem danach auftretenden Authentifizierungsfehler verbraucht. Der Anbieter
startet keine Wiederholungsversuche auf Anwendungsebene. Der JDK-HTTP-Client
kann Verbindungen oder noch nicht verarbeitete HTTP-Austausche intern erneut
versuchen. Anfrageslots zählen reservierte Anbieteraufrufe, keine physischen
HTTP-Übertragungen. Null Anfrageslots oder ein mathematisches Budget
mit null Kandidaten beziehungsweise null Auswertungen lösen keine Anfrage aus.

`HttpClient.Redirect.NEVER` verhindert Weiterleitungen. Der begrenzende
JDK-BodyHandler verwirft zu große Antworten sowohl mit Content-Length als auch
bei stückweiser Übertragung. Auf die asynchrone vollständige Antwort wird nur
für das konfigurierte Zeitlimit gewartet; bei Zeitüberschreitung oder
Thread-Unterbrechung wird der Future abgebrochen. Das Zeitlimit erfasst auch
einen nach bereits erfolgreichen Headern stockenden Body. Eine Unterbrechung
bleibt am aufrufenden Thread gesetzt.

`max_tokens` ist eine Vorgabe an den Server und keine lokal gemessene Tokenzahl.
Die lokale Antwortbytegrenze gilt unabhängig davon. Der vom Aufrufer gelieferte
Authorization-Supplier ist gewöhnlicher eigener Java-Code; seine Laufzeit ist
nicht durch das HTTP-Zeitlimit beschränkt. Die Parameteranpassung nach der
Antwort besitzt ihre eigenen deterministischen Operationsgrenzen und ist
ebenfalls nicht Teil dieses HTTP-Zeitlimits.

## Diagnose und Befund

`diagnostics()` liefert den zuletzt abgeschlossenen Status, insgesamt
reservierte Anfrageslots, Zeilenzahl dieser Anfrage, Anzahl der Vorschläge,
Antwortbytes und HTTP-Status. Die Bytezahl sättigt bei `maxResponseBytes + 1`;
dieser Wert bedeutet Überlauf, keine Messung der gesamten Serverantwort.
Endpoint, Modellantwort, Zugangsdaten und Exceptiontext erscheinen weder in
diesem Datensatz noch in Logausgaben des Anbieters.

Die Statuswerte unterscheiden erfolgreiche Vorschläge (`PROPOSED`), gültige
leere Antworten (`EMPTY`), noch nicht gestartete oder abgeschaltete Arbeit
(`NOT_REQUESTED`, `DISABLED`, `CLOSED`), Grenzen (`REQUEST_LIMIT`, `INPUT_LIMIT`,
`RESPONSE_LIMIT`), Daten- und HTTP-Fehler (`INVALID_RESPONSE`, `HTTP_ERROR`),
Authentifizierungsfehler (`AUTHENTICATION_ERROR`) sowie Transportabbruch
(`TIMEOUT`, `TRANSPORT_FAILURE`, `CANCELLED`). Ein Fehler liefert eine leere
Kandidatenliste; die Diagnose erlaubt, sie von einer gültigen leeren Antwort
zu unterscheiden. Bei parallelen Aufrufen teilen sich alle Aufrufe die
Anfrageslots und den letzten Diagnosesnapshot.

Elf lokale Tests bestanden am 2026-12-10: zehn Discovery-Tests und ein SDK-Test.
Die HTTP-Gegenstellen liefen ausschließlich auf der Loopback-Adresse. Geprüft
wurden explizites Starten, Zeilen- und Anfragegrenzen, die Authorization-Grenze,
typisierte Operatoren, ungültige Schemas und Zahlen, Strukturgrenzen,
Content-Length- und Chunked-Überläufe, ein stockender Body nach empfangenen
200-Headern, Redirect-Verweigerung und Unterbrechung. Der SDK-Test schickt eine
Formel durch die gemeinsame Anpassung und beide regulären Holdouts; er erhält
bei `y = 2 + 3x` den externen Wert 32 bei `x = 10` zurück. Dies prüft die
Integration und behauptet keinen Entdeckungsgewinn.

Der abschließende SDK-Reaktorlauf bestand außerdem 25 bestehende Prüfungen für
Anpassung, rekursive Suche, Kandidatenpipeline, Suchdiagnostik und den bisherigen
SDK-Pfad: insgesamt 36 Tests ohne Fehler oder übersprungene Fälle.

Die Produktions- und Testquellen durchlaufen eigene Maven-Compiler-Ausführungen
mit `-Xlint:all`, `-Werror` und `failOnWarning`. Die native Komplexitätsmessung
der drei neuen Produktionsklassen ergab maximal 15 zyklomatische und 14
kognitive Punkte pro Methode. Es wurden keine Komplexitätsausnahmen ergänzt.

## Grenzen und Folgerung

Es fand kein Aufruf eines externen Sprachmodells oder eines echten
vLLM-Servers statt. API-Varianten, TLS-Betrieb, Authentifizierung beim realen
Dienst, Tokenabrechnung und dessen Vorschlagsqualität sind damit
`NOT_EVALUATED`. Die Unterstützung betrifft das oben beschriebene begrenzte
Chat-Completions-Format; sie verspricht keine Kompatibilität mit jedem
OpenAI-kompatiblen Dienst oder jedem Modell. Ergebnisse eines externen Modells
sind nicht als mathematisch gültig oder wahr zertifiziert.

Ein Leistungsversuch müsste vorab Modell und Endpointversion, Prompt,
Anfrageslots, Laufzeit- und Kostenbudget, unabhängige Familien und ein lokales
Vergleichsverfahren festlegen. Solange dieser Vergleich fehlt, bleibt der
Anbieter eine optionale Integrationsmöglichkeit ohne Qualitäts- oder
Ranggewinnbehauptung. Der negative Befund der
[rekursiven lokalen Suche](recursive-formula-search/README.md) bleibt davon
unverändert.

## Reproduktion

Mit dem qualifizierten JDK 25 und dem vorhandenen Maven-Cache:

```bash
mvn -B -o -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=ConfiguredFormulaProviderTest,ConfiguredFormulaProposalsTest test
```

Der Lauf umfasst elf Tests ohne Fehler oder übersprungene Fälle. Die
Surefire-Berichte liegen in den `target/surefire-reports`-Verzeichnissen von
Discovery und SDK. Die Tests benötigen keine externen Zugangsdaten und keine
externen Netzwerkverbindungen. Der
[Strategien-Index](strategies.md#explizit-konfigurierte-externe-formelvorschläge)
verlinkt die implementierenden Deklarationen und die Prüfungen.
