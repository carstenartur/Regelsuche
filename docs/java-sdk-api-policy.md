# Öffentliche Java-API und Kompatibilität

Die maschinenlesbare Liste steht in `config/sdk/public-api.json`, im
Release-ZIP mit konkreter Produktversion und SHA-256-Ledger zusätzlich in
`sdk-compatibility.json`. Alle Module benutzen dieselbe Produktversion; die
BOM `io.github.carstenartur:regelsuche-bom` richtet sie ab 0.5.3 aus.

| Achse | Aktueller Vertrag |
|---|---|
| Java | 25 |
| Java-Optimierungsfassade | `ComputationOptimizer.API_REVISION = 1`, `java25-numeric/v1` |
| Discovery-SPI | `DiscoveryApi.VERSION = 1` |
| Numerische Discovery-Aufrufe | `RegelsucheDiscovery.SCIENTIFIC_API_REVISION = 2` |
| Bisherige Plugin-SPI | `apiVersion() = 1` (noch nicht migrierter Anwendungspfad) |
| Generische Extension-/Plugin-SPI | `ExtensionApi.VERSION = 2` |
| Core-Kompatibilität für Plugins | `1.0.0` |
| Produktversion | `product-version.properties`, im Release konkret im Manifest |
| Stabile SDK-Pakete | `de.regelsuche.api`, exakt `de.regelsuche.sdk.discovery`, `de.regelsuche.sdk.optimization`, `de.regelsuche.extension`, `de.regelsuche.extension.runtime` |
| Stabile Plugin-Klassen | die explizite Klassenliste in `public-api.json`, ausschließlich aus `regelsuche-plugin-api` |
| Experimentell | `de.regelsuche.sdk.discovery.python`, `de.regelsuche.sdk.discovery.cli` |

Die nach innen gerichteten Module `core`, `egraph`, `search`, `validation` und
`discovery` sind aufgelöste Laufzeitabhängigkeiten. Ihre gesamte öffentliche
Implementierung ist damit nicht automatisch als stabile SDK-API freigegeben.
Typen in öffentlichen SDK-Signaturen werden beim API-Diff mit aufgelöst; die
externen Consumer prüfen die konkret benutzten unteren Verträge.

Die neue Optimierungsfassade gehört zu `regelsuche-optimization-sdk`; ihre
Search-/Math-Abhängigkeiten sind in BOM und Distributionsclosure enthalten.
Für Messplanung ist `de.regelsuche.sdk.optimization.MeasurementPlanning` der
öffentliche Einstieg. Das SDK besitzt die Ein- und Ergebnistypen. Der Messkern
liefert die Implementierung als transitive Abhängigkeit. Der eigenständige
[Maven-Verbrauchertest](../examples/external-consumers/checked-math-java25/src/test/java/example/MeasurementPlanningConsumerTest.java)
prüft die vier Anwendungsfälle und die öffentlichen Signaturen im gebauten JAR.

Die eigenständige Consumer-Qualifikation verwendet Java 25 ohne Eclipse oder
Experiments. Das Paket existierte in 0.4.0 nicht: Der API-Gate prüft stattdessen
Revision, vollständige öffentliche Typen einschließlich Ergebnisvarianten und
eindeutige JAR-Zuordnung. Die bestehenden 0.4.0-Kompatibilitätsprüfungen bleiben
unverändert. Vertrag und Grenzen stehen in der
[SDK-Dokumentation](../regelsuche-optimization-sdk/README.md), neue Belege in der
[Qualifikation](java-optimization-sdk-qualification.md).

`@StableApi` und `@IncubatingApi` sind im Bytecode dokumentierte
Lebenszykluskennzeichnungen. In einer unterstützten API-Revision sind binär
oder im Quelltext inkompatible Änderungen an stabilen Verträgen verboten.
Entfernung verlangt eine neue API-Revision und mindestens eine vollständige
Produkt-Minor-Version Vorlauf mit `@Deprecated` sowie einem Migrationsleitfaden.
Die Produktnummer ist unabhängig davon; ein Snapshot ist kein veröffentlichtes
Release und kein Nachweis menschlicher Bedienbarkeit.

### Freigegebene Vereinheitlichung der numerischen Discovery-API

Der Projektverantwortliche hat am 12. Dezember 2026 ausdrücklich Änderungen
ohne Rückwärtskompatibilität für die untersuchte SDK-API freigegeben. Die
numerische Revision 2 bündelt Suchoptionen und Providerplan in
`EquationSearchConfiguration`, verwendet einen gemeinsamen aktiven Ergebnisvertrag
mit Suchhistorie und vereinheitlicht den Suchberichts-Codec. Die zusätzlichen
SDK-Kopien der aktiven Discovery-Typen und v1-spezifische Überladungen entfallen
ohne Deprecation-Vorlauf. Die [Migration mit Beispielen](discovery/sdk-integration-review-20261212.md)
beschreibt die betroffenen Aufrufe. Aktuelle interne Verbraucher und ausführbare
Qualifikationstreiber verwenden dieselbe API.

Diese Freigabe ändert keine gespeicherten RSQ1-/RSQ2-Berichte, eingefrorenen
Forschungsartefakte oder mathematischen Auswahlregeln. Generische Discovery-SPI,
Plugin-SPI und Optimierungs-API behalten ihre Revisionen. Der gepinnte
0.4.0-API-Vergleich bleibt als Prüfung dieser historischen Verträge bestehen;
er wird nicht auf aktuelle Artefakte umgelenkt oder abgeschaltet.

Die generische Extension-API liegt in `regelsuche-extension-api`, die kopflose
Laufzeit in `regelsuche-extension-runtime`. Diese Revision-2-Pakete existierten in
0.4.0 noch nicht: Der API-Checker prüft ihre vollständige öffentliche Typenliste
(einschließlich `ExtensionOrigin.OriginKind`) jeweils im zugehörigen Binär-JAR.
Fehlende Typen, vertauschte Module, Dubletten und Sources-/Javadoc-JARs als Ersatz
werden abgewiesen. Sie werden nicht gegen nichtexistierende 0.4.0-Typen verglichen.
Die generische SPI und die bisherige Plugin-SPI sind während der beschlossenen
stufenweisen Migration getrennte Verträge, keine dauerhafte Kompatibilitätszusage
zwischen beiden Modellen. Details und die explizite Freigabe von Host-Typen für
externe Plugins stehen in [Generic extensions](generic-extensions.md).

## API-Diff und Migration von 0.4.0

`verifySdkApiCompatibility` verwendet
[japicmp](https://siom79.github.io/japicmp/CliTool.html) mit Fehlern bei Binär-
und Quellinkompatibilität. Referenz ist Release 0.4.0, unveränderlich gepinnt auf
`a5f17cfe7ce9a6bed71c4a56f80254f509eebc46`. Die alten öffentlichen Quellen und
benötigten Quellabhängigkeiten werden mit Java 25 kompiliert. Aktuelle
Regelsuche-JARs dürfen diesen alten Compiler-Klassenpfad nicht ersetzen.
Berichte liegen unter `build/reports/sdk-api-compatibility`.

Die bisherigen vollqualifizierten Plugin-Klassennamen bleiben erhalten. Bei
einem externen Projekt ersetzt `regelsuche-plugin-api` die Abhängigkeit auf
`app`; Anwendungsverdrahtung und Vertrauen verbleiben in `app`. Die bisherigen
Discovery-Fassade, Provider-Implementierungen und der vierteilige
`Registration`-Konstruktor bleiben quellkompatibel. Für Provenienz im Lauf
ersetzt `forRegistration(registration)` die Rekonstruktion einer losgelösten
Domaininstanz. Registrierte Evidence erhält reservierte `sdk.provider.*`-
Eigenschaften und damit einen anderen Evidence-Hash. Ihre mathematischen
Status- und Zertifikatsregeln sowie das generische Evidence-Schema bleiben gleich.

Provider-Provenienz bindet Identität, Version, angegebene Quellenreferenz,
implementierende Klasse und SHA-256 des beobachteten CodeSource-Artefakts.
Bei JARs umfasst der Hash alle JAR-Bytes. Bei Entwicklungsverzeichnissen umfasst
er sortierte relative Dateinamen und Bytes. Absolute Installationspfade und
Zeitstempel gehen nicht ein. Abhängigkeiten außerhalb dieses Artefakts und
vom Provider gelesene externe Daten sind keine automatisch attestierte Closure.
Vor Ausführung und Evidence-Erstellung werden die Artefaktbytes erneut verglichen; eine zwischenzeitliche Änderung wird abgewiesen. Der Hash ist weder Signatur noch Sandbox oder mathematische Freigabe.

## Noch ausstehende Abnahmen

Das SDK-ZIP ist mit [v0.5.2](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.2)
seit 7. November 2026 öffentlich veröffentlicht. Der bevorzugte Einstieg ist das
[Release-Repository mit Maven-Consumer](java-sdk-quickstart.md). Die getrennte Veröffentlichung auf Maven
Central/GitHub Packages und eine öffentlich im Browser navigierbare
Javadoc-Website sind noch nicht eingerichtet; die versionierten HTML-Seiten
liegen im gehosteten Release-ZIP. Die [Human-DX-Erprobung](java-sdk-human-dx.md)
ist offen. Pareto-Planoptimierung ist weiterhin kein Vertrag des ersten
bestätigten Kandidaten liefernden Runners.
