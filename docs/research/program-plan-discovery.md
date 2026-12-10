# Allgemeine Discovery für geordnete Programmpläne

Stand: 10. Dezember 2026. Diese Untersuchung verwendet unabhängige
Zustandsmaschinen-, Statistik-, Codec-, Parser- und Serialisierungsmodelle.
Bibliotheksnamen und bekannte Quellhashes sind keine Zulassungsbedingungen.

## Hypothese

Die bereits geprüften mathematischen Kerne können allgemeine Programmpläne
verbessern, wenn ein gemeinsamer Discovery-Zugang ihre Originalstruktur
erhält, Kandidaten selbst erzeugt und die noch offenen Voraussetzungen
sichtbar lässt. Ein eigener SDK-Aufruf pro Kern erfüllt diese Integration
noch nicht.

## Umsetzungsstand

Der eingebaute `ProgramPlanDomainProvider` registriert `program-plan@v1`
über den bestehenden ServiceLoader-Katalog. Derselbe `DomainDiscoveryRunner`
erzeugt Evidenz und wählt Kandidaten für Java- und CLI-Aufrufe aus. Es gibt
keine zusätzliche Suchmaschine und keine Abhängigkeit von `search` auf SDKs
oder mathematische Implementierungen.

Ein typisierter `ProgramPlan` enthält benannte **Originalregionen**. Die
Eingabe enthält weder Zielprogramme noch gewünschte Reset-Mengen oder
Multiplikationspläne. Der Domain-Operator erhält automatisch erzeugte
Alternativen aus den vorhandenen Kernen; der Evaluator rekonstruiert ihre
Belege unabhängig und überprüft Kosten und Voraussetzungen erneut.

| Originalregion | Automatisch abgeleiteter Kandidat | Grenze des Belegs |
| --- | --- | --- |
| Öffentliche binäre Potenzschleife | Zusammenhängende gleichartige Bitfolgen mit festen Wiederholungszahlen | Exakte Operationsreihenfolge einschließlich letzter Quadrierung; keine Assoziativität oder Feldannahme |
| Nullinitialisiertes Akkumulatorarray mit zwei Schleifenachsen | Blockweise lokale Skalare | Alle fünf Voraussetzungen des geordneten Scalar-Kerns bleiben explizit |
| Frisches privates Array pro Borrower-Aufruf | Ein Puffer mit abgeleiteter Reset-Menge | Vollständige Zugriffsspuren, Ownership, getrennte Lebensdauern und unbeobachtete Identität bleiben Voraussetzungen |
| Geordnete Snapshots, Effekte und Wertberechnungen | Wiederverwendete Werte mit frischen Kopien an den ursprünglichen Stellen | Vollständige Zustandsabhängigkeiten und Reinheit werden nicht aus Namen oder finalen Referenzen abgeleitet |
| Materialisierte Byte-Konkatenation und anschließender vollständiger Verbrauch | Geordnete Segmente; benachbarte zusammengehörige Bereiche werden vereinigt | Gleiche Bytes beweisen keine Chunk-Invarianz oder Effekterhaltung des Consumers |

Die Regionen sind Modelle mit ausdrücklich festgelegter Semantik, keine
neue Java-Quellprojektion. Ein unabhängiger Quellenadapter muss weiterhin
beweisen, dass ein tatsächliches Programm dieses Modell erfüllt.

## Status und Aufruferverträge

Jede notwendige Voraussetzung erscheint als `OPEN`, `ASSUMED` oder `VIOLATED`.
Die letzten beiden Zustände erfordern eine ausdrücklich gelieferte
Aufruferaussage mit Provenienz. Eine solche Aussage ist kein automatisch
gewonnener Beweis.

- `OPEN` führt im gewöhnlichen Runner zu `INCONCLUSIVE`. Es gibt keinen
  ausgewählten Kandidaten und kein bestätigtes Zertifikat. Die Alternative
  bleibt mit Kosten und Voraussetzungen in der kanonischen Evidenz sichtbar.
- `VIOLATED` wird als konkreter Konflikt zurückgewiesen.
- Sind alle Voraussetzungen ausdrücklich angenommen, kann der Runner die
  unabhängig geprüfte **bedingte Modellidentität** bestätigen. Das Zertifikat
  trägt `CALLER_CONTRACT`; es behauptet keine unbedingte Quellgleichheit.
- Eine exakte geordnete Potenzspur hat innerhalb ihres typisierten Modells
  keine algebraischen Aufruferpflichten und trägt `MODEL_IDENTITY`.

Alle Zertifikate beantworten `authorizesJavaRewrite()` mit `false`; die
Evidenz enthält entsprechend `javaRewriteAuthorized=false`. Weder ein
gefundenes Modell noch ein eingetragener Aufrufervertrag gibt allein eine
Java-Apply-Berechtigung.

## Kosten und Ressourcen

Original und Alternative verwenden dieselben expliziten Strukturgewichte
für Operationen, Kontrollschritte, Arrayzugriffe, Allokationen,
allokierte/kopierte Zellen und Codeumfang. Alle Originalkosten bleiben im
Bericht. Die Vorschläge werden nach der exakten Differenz sortiert, bevor
ihre Rangfolge in die ganzzahlige Runner-Priorität übertragen wird.
Gleichstand oder höhere Zielkosten behalten das Original.

Diese Zahlen sind **keine Zeitmessungen** und kein Beleg für eine schnellere
JVM-Ausführung. Andere Gewichte können die Auswahl verändern. Insbesondere
können große Kopien Wertwiederverwendung unrentabel machen.

Quellinspektion, Kernsuche, Kostenableitung und unabhängiger Replay teilen
einen einzelnen Arbeits- und Zeitrahmen pro Run. Unteraufrufe leihen nur das
verbleibende Budget; erledigte Arbeit wird vor einer Abbruchprüfung
zurückgebucht. Jeder Run besitzt sein eigenes Konto. Thread-Unterbrechung
bleibt gesetzt und liefert keinen Gleichheitsbeleg. Der bestehende
Discovery-Rahmen begrenzt zusätzlich Zustände und Kandidatenversuche.

Der JSON-Import begrenzt Eingabelänge, Schachtelung, Zahlengröße und
Regionanzahl. Er akzeptiert nur benannte, geschlossene Untertypen und
verwirft unbekannte Felder, doppelte Schlüssel, fehlende primitive Werte
und nachgestellte Daten. Ganzzahlige Zähler und Exponenten akzeptieren keine
JSON-Fließkommazahlen; der Import kürzt solche Eingaben nicht still ab.
Transport und Provider-Provenienz verwenden die
bestehenden begrenzten Import-/Katalogpfade; das mathematische Arbeitskonto
ist keine Messung sämtlicher JVM- oder Dateisystemarbeit.

## Gewöhnlicher Einstieg

```java
var input = new ProgramPlan(
    List.of(new ProgramPlan.BinaryPowerLoop("state-machine", BigInteger.valueOf(511), true)),
    List.of(), ProgramPlan.Weights.structural(), new IterationLimits(200_000, 30_000, 10_000));
var registration = RegelsucheDiscovery.loadDomains().find("program-plan", "v1").orElseThrow();
var run = RegelsucheDiscovery.forRegistration(registration)
    .campaign("general-programs")
    .seed("input-1", ProgramPlanDomainProvider.inputCodec().encode(input), "my-original-program")
    .budget(DiscoveryBudgets.small()).run();
```

Die vorhandene CLI verwendet:

```text
domains list de.regelsuche.sdk.discovery.ProgramPlanDomainProvider
domains run de.regelsuche.sdk.discovery.ProgramPlanDomainProvider program-plan@v1 campaign input.json evidence.json small
```

Für die bestehende Web-Domain-Oberfläche muss der Host die Providerklasse
über `regelsuche.discovery.providers` erlauben. Die bisherige leere
Allowlist wird nicht aufgeweicht. Die untypisierte algebraische
`expression-rewrite`-Domain erhält dadurch keine Speicher- oder Effektregeln.

## Befund und Folgerung

Die normalen registrierten Tests erreichen alle fünf Familien ohne direkte
SDK-Spezialaufrufe. Unabhängige Ausführungen vergleichen mutierende,
aliasierende und werfende Potenzoperationen, INT32-/INT64-Folds mit
Wraparound und leeren Termmengen, frische gegen wiederverwendete Codec-Puffer,
materialisierte gegen segmentierte Bytefolgen und Effektfolgen mit
werfenden Callbacks. Manipulierte Zielspuren, fehlende Resets, entfernte
Effekte, geänderte Byteversionen, beobachtete Aliase und chunkabhängige
Consumer werden nicht als gültige unbedingte Optimierungen ausgegeben.

Der gezielte Maven-Gate lautet:

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ProgramPlanDiscoveryTest,ProgramPlanCliTest,DiscoverySdkTest,ProviderProvenanceTest,DiscoveryCliTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Dieser Gate bestand mit Temurin 25.0.5+8 und Maven 3.9.16: zwölf
Reaktormodule und 32 Tests waren grün. Davon prüfen neun neue Tests den
registrierten Programmzugang und ein weiterer seinen CLI-Aufruf; die
übrigen 22 sind bestehende SDK-, Provenienz- und CLI-Regressionen. Der
abschließende Lauf dauerte 13,7 Sekunden. Das ist Testlaufzeit, kein
Performancebeleg für die erzeugten Programme.

Der zusätzliche App-Gate führt die bestehende `DiscoveryDomainWorkbench`
mit ausdrücklich erlaubtem Provider aus:

```bash
mvn -pl app -am test -Dtest=DiscoveryDomainWorkbenchTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Alle sechs Tests bestanden bei 21 erfolgreichen Reaktormodulen. Die zwei
neuen Fälle bestätigen die geordnete Modellpotenz und halten einen Scalar-
Kandidaten mit offenen Aufruferpflichten bei `INCONCLUSIVE`, ohne ausgewählten
Kandidaten oder Java-Rewrite-Freigabe. Die leere Host-Allowlist verweigert
weiterhin den Zugriff. Dieser gezielte Lauf dauerte 51,6 Sekunden.

Der Befund betrifft allgemeine Auffindbarkeit, Modellbelege und die
Auswahlgrenze. Laufzeitgewinn, vollständige Quellprojektion und Anwendung
auf beliebige Java-Programme bleiben eigenständige Prüfaufgaben.

## Strikte Qualifizierung der integrierten Fassung

Die gemeinsame Kernfassung mit Potenzsuche, Scratch-Wiederverwendung und
geordneten skalaren Akkumulatoren wird zusätzlich mit dem Programmzugang
geprüft. Der kombinierte Maven-Lauf über `app` bestand mit **38 Tests in
21 Reaktormodulen**, ohne Fehler oder ausgelassene Tests. Er umfasst die
SDK-, CLI-, Provenienz- und Web-Workbench-Kontrollen aus den beiden oben
angegebenen Testauswahlen.

Alle sechs Programmklassen, der Provider, beide SDK-/CLI-Testklassen und
der geänderte Web-Workbench-Test werden ausdrücklich mit `-Xlint:all -Werror`
kompiliert. Die tatsächlichen Compiler-Eingabelisten bestätigen diese
Abdeckung. Eine fehlende Host-Freigabe und offene Aufruferbedingungen bleiben
auch in dieser integrierten Fassung ablehnende beziehungsweise unentschiedene
Ergebnisse.

## Direkte Kernprüfung und Transportregression

Die Programmfamilien werden zusätzlich direkt im Modul `regelsuche-discovery`
geprüft. Drei Testklassen führen den normalen Domain-Runner ohne SDK-Adapter
aus und vergleichen die erzeugten Pläne mit unabhängigen Originalprogrammen.
Die Prüfung umfasst manipulierte Kosten und Zielpläne, offene und verletzte
Aufruferpflichten, Budgeterschöpfung und Abbruch sowie begrenzten JSON-Transport.
Die vorhandenen SDK-, CLI- und Web-Integrationstests bleiben erhalten.

Ein neuer Negativtest deckte auf, dass Jackson trotz deaktivierter skalarer
Typumwandlungen JSON-Fließkommazahlen in ganzzahligen Feldern abrundete. Der
Import deaktiviert deshalb zusätzlich `ACCEPT_FLOAT_AS_INT`. Die Regression
prüft `int`-, `long`- und `BigInteger`-Felder einschließlich des ursprünglichen
Potenzexponenten. Ungültige Eingaben werden verworfen, bevor ein anderes
Originalprogramm als das angeforderte untersucht werden kann.

Der gezielte Lauf bestand mit Java 25 und Maven 3.9.16: **25 Tests**, ohne
Fehler oder ausgelassene Tests. Alle drei neuen Testklassen sind in die
strikte Kompilierung mit `-Xlint:all -Werror` einbezogen.

Im anschließenden vollständigen Discovery-Modullauf bestanden 348 Tests bei
349 gemeldeten Fällen. Ein bestehender Test für eine explizit konfigurierte
reale Lean-Installation blieb ausgelassen; es wurde kein Test deaktiviert.
Der lokale JaCoCo-Bericht weist **11 243 von 12 516 ausführbaren Zeilen
(89,8290 %)** und **4 076 von 5 999 Zweigen (67,9447 %)** aus. Damit liegen
die Werte über den unveränderten Modulgrenzen von 87 % beziehungsweise 59 %.
Das neue Programmpaket erreicht 476 von 481 Zeilen und 282 von 322 Zweigen.
Die Voll-CI muss zusätzlich den veröffentlichten Integrationsstand prüfen.

```bash
mvn -pl regelsuche-discovery -am test \
  -Dtest=ProgramPlanDomainTest,ProgramPlanDomainSemanticsTest,ProgramPlanTransportTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```
