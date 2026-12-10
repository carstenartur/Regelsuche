# Typisierte Rechenpläne über gewöhnliche Discovery, CLI und Web

## Zugang und Modulgrenze

Der ServiceLoader-Provider `de.regelsuche.sdk.discovery.JavaComputationDomainProvider`
registriert `java-computation@v1` im bestehenden Katalog. Dieselbe Domäne läuft
über `DomainDiscoveryRunner`, `RegelsucheDiscovery`, den App-Befehl `domains`
und die vorhandene Web-Workbench. Der Host wählt sie ausdrücklich aus.
Im Web geschieht dies über die vorhandene Eigenschaft
`regelsuche.discovery.providers`; HTTP-Eingaben können keine Providerklasse
freischalten. Die Oberfläche bleibt `/static/discovery-domains.html`, die
Ausführungsroute `/api/discovery-domains/run`.

`regelsuche-discovery-sdk` hängt in Maven und Gradle öffentlich vom vorhandenen
Optimization-SDK ab. Search und Math erhalten keine Rückabhängigkeit auf
Discovery. Die mathematische Suche bleibt vollständig im gewöhnlichen
`ComputationOptimizer` mit `JavaCandidateGenerator`, `JointPlanSearch` und dem
unabhängigen `SemanticChecker`. Diese Domäne besitzt keinen zweiten Optimierer.

Der untypisierte `ExpressionRewriteDiscoveryDomain` und der bestehende einfache
`discover`-Befehl kennen weder Java-Auswertungsarten noch Feldpolynome oder
Wertsemantik-Verträge. Aus einer dortigen Multiplikation darf keine GF-Operation
abgeleitet werden. Der vorhandene Katalog bietet dafür die explizite typisierte
Domäne an; normale Ganzzahlen bleiben normale Ganzzahlen.

## Eingabe und Beleg

`JavaComputationInput.fromPlan` übernimmt benannte Ein-/Ausgaben, ausgewählte
Zahlenarten, ausdrückliche Annahmen, Ziel und Budget. Die ASTs werden durch den
vorhandenen `CompiledAstReplayCodec` kanonisch transportiert. Feldoperationen
binden ihren Grad, ihr Polynom und ihre Darstellung im tatsächlichen AST.
`inverseOrZero` bleibt total, einschließlich null; eine partielle Inverse ist
ein anderer Vertrag. Die beschriebenen [Feldoperationen](computation-binary-fields.md)
und [festen modularen Ketten](computation-fixed-powers.md) sind dadurch ohne
Bouncy-Castle- oder Java-Quelladapter erreichbar.

Das geschlossene Seedformat `regelsuche.java-computation/v1` erlaubt höchstens
262.144 Zeichen, 64 Eingaben, 32 Ausgaben und 64 Annahmen. Es weist unbekannte
Felder, Schemawechsel, doppelte JSON-Schlüssel und skalare Typumwandlungen ab.
Das mathematische Budget bleibt auf zehn Millionen Arbeitseinheiten, 256
Frontierzustände, 64 Kandidaten und zehn Sekunden beschränkt. Ein Wertplan hat
einen synthetischen Auswertungsverlauf; er beschreibt keine Java-Statements.

Die Domäne behält das Original und nimmt nur eine tatsächliche Verbesserung des
normalen Optimizers als Nachfolger auf. Vor einem Zertifikat führt sie
`ComputationExplanations.describe` mit dem verbleibenden Budget aus. Dies prüft
Quelle, Ziel, Beleg und aufgezeichnete Suchschritte erneut, rekonstruiert die
Auswertungsansichten und verlangt einen geprüften, unbewachten Wertplan.
Explizite BigInteger-Annahmen bleiben Bedingungen des Zertifikats. Modellkosten
sind keine gemessene Beschleunigung; `authorizesJavaRewrite()` bleibt falsch.

## Gemeinsame Ressourcen

Jeder Lauf hat ein Arbeitskonto und einen absoluten Startzeitpunkt. Der Optimizer
erhält höchstens die Hälfte des nach Eingabe und Trace verbleibenden Etats.
AST-Transport nutzt die vorhandene beobachtete Arbeit des Replay-Codecs; die
synthetische Trace-Sammlung belastet ihre vorhandene Resolution und jeden Besuch.
Abgeschlossene Kindarbeit wird vor einer neuen Stopprüfung abgebucht. Unbekannte
Fehlerarbeit reserviert die vollständige zugewiesene Teilmenge. Unabhängiges
Replay erhält den Rest und denselben Deadline-/Thread-Abbruchtoken.

Der feste, begrenzte JSON-Eingang muss das Budget zunächst aus dem Seed lesen.
Seine bereits ausgeführte Lese-, Kanonisierungs- und Hasharbeit bleibt auch bei
einem sehr kleinen Seedbudget sichtbar. Die üblichen Discovery-Zähler für
Zustände und Versuche gelten zusätzlich. Unfertige Suche, Originalbeibehaltung,
Budget oder Abbruch erzeugen keinen Erfolgsbeleg.

## CLI und eigenständige Auslieferung

```bash
java -cp 'app.jar:lib/*' de.regelsuche.App domains list \
  de.regelsuche.sdk.discovery.JavaComputationDomainProvider
java -cp 'app.jar:lib/*' de.regelsuche.App domains run \
  de.regelsuche.sdk.discovery.JavaComputationDomainProvider java-computation@v1 \
  mein-versuch seed.json evidence.json small
```

Der SDK-Einstieg verwendet dieselben Argumente über
`de.regelsuche.sdk.discovery.cli.DiscoveryCli`, ohne das vorangestellte `domains`.
Das [eigenständige Beispiel](../../examples/external-consumers/java-computation-discovery-java25/README.md)
erzeugt einen echten typisierten Seed, prüft ServiceLoader und CLI aus JARs und
vergleicht alle Byteeingaben. Es gehört zum bestehenden SDK-Archiv und zum
`verifyStudentJavaSdkConsumer`-Gate. Die drei aktuellen Discovery-Consumer und
der generierte Starter verlangen die vollständige neue Laufzeitmenge. Beim
gepinnten Fremdconsumer wird ausschließlich der abgeleitete Buildvertrag mit
Provenienz aktualisiert; seine historischen Originaldateien bleiben erhalten.

## Reproduktion

```bash
./mvnw -pl app -am \
  '-Dtest=JavaComputation*Test,DiscoveryCliTest,DiscoveryDomainWorkbenchTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
python3 -B -m unittest discover -s scripts -p 'test_student_*.py' -v
./gradlew verifyStudentJavaSdkConsumer
```

Die Domain-Tests prüfen mehrere Körper, mod35-Nichteinheiten, mehrere Ausgaben,
Packung mit Rest, Originalbeibehaltung, manipuliertes/ungültiges Seedmaterial,
gemeinsame Arbeitsgrenzen, Abbruch und die unveränderte absolute Deadline.
App-Kontrollen benutzen die vorhandene authentifizierte HTTP-Route und den
normalen CLI-Router. Der getrennte Consumer überprüft die gebauten Abhängigkeiten;
ein Reactor-Testclasspath allein ersetzt diesen Nachweis nicht.

## Qualifizierter Auslieferungsstand vom 10. Dezember 2026

Die [dauerhafte Quittung](../../examples/external-consumers/java-computation-discovery-java25/QUALIFICATION.json)
bindet diesen Versuch ausschließlich an Quellcommit
`7fdba48c016d7abdd924fd5cbc3b24b1b500e025`, Tree
`6aaec7bd9db1b4194ffba9e2285e9147a85a3746`. Verwendet wurden Temurin
25.0.5+8, Maven 3.9.16 und die lokalen Koordinaten `0.5.5-SNAPSHOT`.

| Prüfung | Beobachtung |
| --- | --- |
| App-/SDK-Quelltests | 55 erfolgreich; tatsächliche HTTP-Route, App-CLI, Domain, Feldpackung und Transportgrenzen |
| Native Archivverträge | 20 erfolgreich, drei gesondert aktivierbare Integrationsläufe zunächst ausgelassen |
| Python-Verträge | 58 erfolgreich, ein gesondert aktivierbarer Maven-Paritätslauf zunächst ausgelassen |
| Sauberer Artefaktbau | 16 Reactor-Module einschließlich aller 13 öffentlichen SDK-Module; Runtime-JARs, Quellen und Javadoc |
| Tatsächliche Archivparität | Alle 7.128 Mitglieder haben dieselben Bytes und ZIP-Metadaten bei Java- und Python-Produzent |
| Native kalte Maven-Consumer | `hello-rule`: 2 Tests; `checked-math`: 25; `java-computation-discovery`: 1; alle erfolgreich |

Die 55 Quelltests liefen vor dem Artefaktbau. Dessen `-DskipTests` erzeugte nur
die anschließend geprüften Artefakte. Die tatsächliche Archivqualifikation wurde
danach separat mit `MavenStudentSdkArchiveTest#qualifyConfiguredMavenConsumers`
und `regelsuche.studentSdk.qualifyMaven=true` ausgeführt. Sie benutzte je Consumer
einen anfangs leeren Cache, den aus dem ZIP extrahierten Projektbestand und
`FILTERED_MAVEN_STAGE` ausschließlich für externe Central-Abhängigkeiten.

Der neue Consumer löste genau elf Regelsuche-JARs auf. Der native Prüfer verglich
den vollständigen Laufzeitgraphen und sämtliche SDK-JARbytes mit dem Archivmanifest;
der Consumer selbst verlangte Provider und Optimizer aus JARs. Discovery und CLI
meldeten `CONFIRMED`, alle 256 nichtnegativen Byteeingaben des GF(16)-Beispiels blieben gleich.
Die Quittung hält Testnamen, Laufzeitmodule, JAR-Hashes, Archivhashes und Hashes der
vollständigen Originalberichte fest. Die vorhandenen Gradle-Einstiege wurden in
diesem abschließenden Lauf nicht ausgeführt.

Dies ist ein Auslieferungsnachweis für den genannten Quellstand. Er ersetzt keine
Prüfung eines später zusammengeführten Stands und enthält keine Laufzeitmessung.

## Erneute Qualifikation der isolierten Integration

Die [separate Quittung für `8e7ddaae`](../../examples/external-consumers/java-computation-discovery-java25/QUALIFICATION-8e7ddaae.json)
bindet einen neuen Lauf an Commit `8e7ddaae88115f1a831aaa1967d842030c648d0b`,
Tree `c442a34f3b4744068a36eac979be792bf7234342`. Diese Integration enthält
Main `aaadaa29`, die expliziten Binärkörper und den gemeinsamen Transportetat.
Der Provider wird eigenständig registriert; zusätzliche ProgramPlan-Provider
sind nicht Teil dieses geprüften Stands. Die historische Quittung oben bleibt
bytegleich erhalten.

Der frische App-Reactor bestand 56 Fach-, SDK-, CLI- und Webtests in 13 Klassen.
Hinzu kamen 20 native Archivvertrags- und 58 Python-Tests. Drei beziehungsweise
ein gesondert aktivierbare Integrationsläufe blieben in diesen Quelltests aus;
das tatsächliche Packen, die Archivparität und die nativen Consumer liefen
danach separat. Alle zwölf in diesem Slice geänderten Reactor-Java-Dateien
stehen in den Compiler-Manifests für `-Xlint:all -Werror`. Auch die beiden
Quellen des externen Computation-Consumers verwenden diese Compileroptionen.

Der saubere Artefaktbau erzeugte erneut alle 13 öffentlichen SDK-Module in
16 Reactor-Modulen aus einem Stage ohne übernommene Projektartefakte.
Java- und Python-Produzent lieferten für alle 7.109 Archivmitglieder dieselben
Bytes und ZIP-Metadaten. Die drei nativen Maven-Consumer bestanden aus jeweils
leerem Cache 2, 25 und 1 Tests. Der Computation-Consumer löste genau elf
Regelsuche-JARs auf; Provider, CLI und unabhängiges Replay bestätigten die
typisierten Werte. Die Quittung enthält Laufzeit- und Archivhashes sowie Hashes
der vollständigen Berichte. Gradle-Einstiege wurden in diesem Lauf nicht
ausgeführt. Der Nachweis gilt für diesen Commit und sein Archiv; eine spätere
Integration benötigt ihre eigene Prüfung.
