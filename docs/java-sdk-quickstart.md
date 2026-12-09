# Java SDK: vom Release zur ersten Regel

Voraussetzungen: JDK 25 und Maven 3.9.9 oder neuer aus der 3.x-Linie. Die frühere
15-Minuten-Angabe ist ein Lernziel; eine gemessene Human-DX-Erprobung steht aus.
Download- und Installationszeiten werden separat erfasst.

## Maven Central: veröffentlichtes SDK 0.5.4

[Regelsuche 0.5.4](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4)
ist seit dem 2. Dezember 2026 veröffentlicht.

```xml
<dependency>
  <groupId>io.github.carstenartur</groupId>
  <artifactId>regelsuche-optimization-sdk</artifactId>
  <version>0.5.4</version>
</dependency>
```

Die Regelsuche-BOM hat dieselbe Group-ID und Version. Für neue Maven-Projekte
ist dies der Einstieg. Die [Verfügbarkeitsmatrix](mathematical-capabilities.md)
trennt diesen Release von neueren Quellcode-APIs. Java-Importe verwenden weiter
`de.regelsuche`.

## Central: das vollständige Maven-Beispiel aus den Quellen

Dieser Central-Pfad verwendet das unveränderte Consumer-Verzeichnis aus dem
Quellcheckout. Eine fest benannte Quelle ist
[hello-rule-java25 im Tag v0.5.4](https://github.com/carstenartur/Regelsuche/tree/v0.5.4/examples/external-consumers/hello-rule-java25).
Kopiere dieses vollständige Quellverzeichnis an einen beliebigen Ort. Es enthält
POM, Java-Code, JUnit-Tests und die erforderliche ServiceLoader-Registrierung.
Wenn du diese Anleitung in einem SDK-ZIP liest, verwende für dessen mitgelieferten
Consumer den [Archivpfad unten](#mit-einem-vollständigen-sdk-archiv).
Mit JDK 25 im kopierten Quellverzeichnis:

```bash
mvn --batch-mode --no-transfer-progress -Dregelsuche.version=0.5.4 clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

Unter Windows trennt `;` die beiden Classpath-Einträge. Der Quell-POM im Tag
v0.5.4 hat weiterhin den historischen Versionsdefault 0.5.3. Der ausdrückliche
Parameter wählt `io.github.carstenartur:regelsuche-bom:0.5.4` und die Plugin-API
derselben Version. Maven lädt die veröffentlichten Bibliotheken von Central. Die erste
Ausführung braucht Netzwerkzugriff für Plugins und Abhängigkeiten; weder der
Regelsuche-Reaktor noch ein Webserver werden gebaut oder gestartet.

Die zwei Tests prüfen die Identität und einen abgelehnten Fall. Die CLI liefert:

```text
rule=hello-add-zero
before=x + 0
after=x
replay=VERIFIED
negative=REJECTED
proof=AUTHOR_SUPPLIED_IDENTITY
```

Der Replay führt dieselbe Regel erneut aus. Die Identität `a + 0 = a` stammt
hier vom Autor; die Ausgabe behauptet keinen externen formalen Beweis für
beliebigen Plugin-Code. Für eine eigene typisierte Erweiterung führt
[extension-runtime-java25](../examples/external-consumers/extension-runtime-java25/README.md)
in die SPI v2. Das [geometrische Folgenbeispiel](../examples/external-consumers/geometric-sequence-domain-java25/README.md)
zeigt bestätigte und widerlegte Kandidaten sowie Budgetabbruch.

Die [Consumer-Qualifikation](released-sdk-maven-qualification.md) dokumentiert
den bisherigen Default-Pfad mit SDK 0.5.3, leerem Maven-Cache und unverändertem
POM. Ihre Tests, Runtime-Koordinaten, JAR-Hashes und CLI-Ausgaben bleiben an
0.5.3 gebunden; sie sind kein Qualifikationsbeleg für den obigen 0.5.4-Aufruf.
Die historische 0.5.2-Qualifikation bleibt ebenfalls unverändert.

## Mit einem vollständigen SDK-Archiv

In einem SDK-Archiv mit Maven-Beispielen bindet der mitgelieferte POM die
Archivversion aus `sdk-compatibility.json`. Entpacke das vollständige Archiv und
behalte `repository/` und `examples/` in ihrer gemeinsamen Verzeichnisstruktur.
Aus dem Archiv-Wurzelverzeichnis:

```bash
cd examples/external-consumers/hello-rule-java25
mvn --batch-mode --no-transfer-progress clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

Der POM findet die mitgelieferten Regelsuche-Artefakte unter
`../../../repository`; seine Version kann vom Central-Release abweichen.
Wenn du nur das Beispielverzeichnis an einen anderen Ort kopierst, behalte das
entpackte Repository und gib dessen absoluten `file:`-URI an. Im kopierten Beispiel:

```bash
mvn --batch-mode --no-transfer-progress \
  -Dregelsuche.repository=file:///absoluter/pfad/zum/entpackten-sdk/repository \
  clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

Die SDK-Version bleibt in beiden Fällen an das Archiv gebunden. Plugins und
Fremdabhängigkeiten benötigen beim ersten Lauf weiterhin Netzwerkzugriff.

## Neuere Mathematik aus dem Quell-SDK oder einem neuen Archiv

Die [geprüften Mathematikbeispiele](../examples/external-consumers/checked-math-java25/README.md)
enthalten auch APIs nach Release 0.5.4. Für die vollständige Sammlung aus dem
aktuellen Checkout:

```bash
mvn -pl regelsuche-optimization-sdk,regelsuche-bom -am install
mvn -f examples/external-consumers/checked-math-java25/pom.xml clean verify
```

Aus einem entpackten SDK-Archiv, das dieses Projekt enthält, genügt der zweite
Befehl im Archiv-Wurzelverzeichnis. Das erzeugte Beispiel-POM bindet die
Archivversion; zusätzliche Versionsparameter und ein handgebautes `lib/`
sind nicht erforderlich. `verify` führt die Tests und anschließend die
Programme des jeweiligen Archivs aus. Im aktuellen Checkout sind das 25 Tests
und 20 Programme. Ein solches lokales Archiv ist kein Nachweis einer
Veröffentlichung. Welche Einstiege bereits in 0.5.4 enthalten sind und welche
den neueren Quellstand benötigen, zeigt die [Verfügbarkeitsmatrix](mathematical-capabilities.md).

## Historische Reproduktion mit SDK 0.5.2

Die folgenden Schritte beschreiben das archivierte SDK 0.5.2 samt seinen
unveränderten Prüfsummen und seinem damaligen Maven-Namespace.

## 1. Archivierter Weg: das SDK-Repository 0.5.2

[Release v0.5.2](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.2)
ist seit **7. November 2026** veröffentlicht. Verwende
[regelsuche-sdk-0.5.2.zip](https://github.com/carstenartur/Regelsuche/releases/download/v0.5.2/regelsuche-sdk-0.5.2.zip)
für Maven-Koordinaten und eigene Regeln beziehungsweise Discovery-Domänen.
Maven Central oder GitHub Packages werden nicht als Veröffentlichungsort behauptet.

```bash
curl -fL -o regelsuche-sdk-0.5.2.zip \
  https://github.com/carstenartur/Regelsuche/releases/download/v0.5.2/regelsuche-sdk-0.5.2.zip
# Erwarteter SHA-256 des vollständigen veröffentlichten ZIPs:
echo "0746b8c6088539c6db3d228131952b30e8066ac8569215b6a508d08df601d9cb  regelsuche-sdk-0.5.2.zip" | sha256sum -c -
unzip regelsuche-sdk-0.5.2.zip
cd regelsuche-sdk-0.5.2
sha256sum -c SHA256SUMS.txt
java -version
```

Das entpackte Wurzelverzeichnis enthält:

| Pfad | Inhalt |
| --- | --- |
| `repository/de/regelsuche/` | 11 SDK-Module, BOM und benötigtes Parent-POM unter Version `0.5.2` |
| `sdk-compatibility.json` | exakte Koordinaten, API-Revisionen und Artefakthashes |
| `javadoc/<modul>/index.html` | lokal im Browser lesbare API-Dokumentation |
| `examples/external-consumers/` | eigenständige Gradle-Beispiele der veröffentlichten Version |
| `SHA256SUMS.txt` | Prüfsummen der enthaltenen Dateien |

Die zweite veröffentlichte Datei
[regelsuche-optimization-sdk-0.5.2.zip](https://github.com/carstenartur/Regelsuche/releases/download/v0.5.2/regelsuche-optimization-sdk-0.5.2.zip)
ist die Standalone-Distribution für numerische Rechenpläne; ihre Benutzung steht
im [Optimierungs-SDK](https://github.com/carstenartur/Regelsuche/blob/v0.5.2/regelsuche-optimization-sdk/README.md).
Sie ersetzt nicht das Maven-Repository für den folgenden Consumer.
Das tatsächlich veröffentlichte Standalone-ZIP hat **kein zusätzliches
Wurzelverzeichnis**; es enthält `consumer/`, `README.md`, eine Qualification-JSON
und `repository/de/regelsuche/regelsuche-optimization-sdk/0.5.2-issue1657-ca38d64cca3e/`
mit dem gleichnamigen `-all.jar`, Sources, Javadoc und POM. Sein internes
Versionsfeld lautet `0.5.2-issue1657-ca38d64cca3e`, sein Quellstand
`ca38d64cca3e415e7c7823e39cadbf762b908ef6`. Der eingefrorene Qualification-Record
enthält noch `publiclyPublished=false`; die tatsächliche spätere Veröffentlichung
wird durch den GitHub-Releaseeintrag belegt. Das Archiv wird hier weder in
`:0.5.2` umbenannt noch als Qualifikation des heutigen `main` behandelt.
SHA-256 des vollständigen Standalone-ZIPs:
`0cba94576ca8a60f79ccd469a853ae0be10f0fa3f6aa20e07f8e98cc4b36f8f8`.

## 2. Einen unabhängigen Maven-Consumer ausführen

Kopiere das vollständige Quellverzeichnis
[hello-rule-java25 aus v0.5.3](https://github.com/carstenartur/Regelsuche/tree/v0.5.3/examples/external-consumers/hello-rule-java25)
an einen beliebigen Ort. Es enthält einen eigenständigen `pom.xml`, den Java-Code,
zwei JUnit-Tests und die ServiceLoader-Registrierung. Dieses neue POM entstand
**nach 0.5.2** und ist nicht rückwirkend im veröffentlichten ZIP enthalten.
Die verwendeten SDK-Binärdateien sind unverändert die veröffentlichten 0.5.2-Artefakte.

Im kopierten Beispielverzeichnis:

```bash
mvn --batch-mode --no-transfer-progress \
  -Dregelsuche.version=0.5.2 -Dregelsuche.groupId=de.regelsuche \
  -Dregelsuche.repository=file:///absoluter/pfad/regelsuche-sdk-0.5.2/repository \
  clean package
java -cp "target/classes:target/dependency/*" example.HelloRule
```

Unter Windows trennt `;` die beiden Classpath-Einträge. Die Maven-Plugins,
JUnit und Fremdabhängigkeiten benötigen beim ersten Lauf Zugriff auf Central.
Das SDK-ZIP ist kein vollständiger Offline-Maven-Cache. Für Regelsuche wird
`de.regelsuche:regelsuche-bom:0.5.2` importiert und
`de.regelsuche:regelsuche-plugin-api:0.5.2` verwendet; das Consumer-POM erbt
nicht vom Regelsuche-Parent und bindet weder Web noch Persistenz ein.

Die Regel `a + 0 -> a` liefert für `x + 0` das Ergebnis `x`, verweigert `x + 1`
und wird für dieselbe Eingabe erneut ausgeführt. Die Ausgabe enthält
`replay=VERIFIED`, `negative=REJECTED` und `proof=AUTHOR_SUPPLIED_IDENTITY`.
Deterministischer Replay beweist nicht beliebigen Plugin-Code. Die algebraische
Identität wird hier vom Autor verantwortet, ohne externen Beweisbackend-Claim.

### Eigene typisierte Erweiterung: SPI v2 statt Regel-API v1

Das Beispiel oben nutzt die ältere Anwendungs-Regel-API **v1**
(`de.regelsuche.plugin.RegelsuchePlugin`). Für eigene typisierte Beiträge ohne
Webanwendung verwende den vollständigen
[SPI-v2-Consumer extension-runtime-java25](../examples/external-consumers/extension-runtime-java25/README.md).
Er bindet `de.regelsuche:regelsuche-extension-runtime:0.5.2` über dieselbe BOM ein
und verwendet `de.regelsuche.extension.RegelsuchePlugin` mit eigenem
ServiceLoader-Deskriptor. Der Einstieg enthält Maven-, SDK-Wrapper- und direkte
Java-Aufrufe sowie die tatsächlich aufgezeichnete Ausgabe `greeting=Hello Ada`
und die Katalogidentität. Sein neues Maven-POM ist noch kein Bestandteil des
unveränderten 0.5.2-ZIPs; Java-/Gradle-Beispiel und v2-Klassen sind dort enthalten.

Der Consumer lädt vertrauenswürdigen Classpath-Code. Er demonstriert keine
Admission eines fremden Plugin-JARs und keine automatische Installation im
Workbench-Laufzeitkatalog. [Plugin-Index](plugin-index.md) und
[generische Erweiterungen](generic-extensions.md) trennen diese Grenzen.

## 3. Eine Discovery-Domäne untersuchen

Kopiere das Quellverzeichnis
[geometric-sequence-domain-java25 aus v0.5.3](https://github.com/carstenartur/Regelsuche/tree/v0.5.3/examples/external-consumers/geometric-sequence-domain-java25)
für den Maven-Build. Die folgenden Parameter wählen ausdrücklich die SDK-Artefakte
des veröffentlichten 0.5.2-ZIPs. Im kopierten Verzeichnis:

```bash
mvn --batch-mode --no-transfer-progress \
  -Dregelsuche.version=0.5.2 -Dregelsuche.groupId=de.regelsuche \
  -Dregelsuche.repository=file:///absoluter/pfad/regelsuche-sdk-0.5.2/repository \
  clean package
java -cp "target/classes:target/dependency/*" example.GeometricSequenceExample
```

Aus dem entpackten SDK-ZIP funktioniert auch der Gradle-Aufruf:

```bash
./gradlew --project-dir examples/external-consumers/geometric-sequence-domain-java25 \
  clean test run \
  -PregelsucheRepository=/absoluter/pfad/regelsuche-sdk-0.5.2/repository \
  -PregelsucheVersion=0.5.2
```

Die Tests führen `CONFIRMED`, `REFUTED` und `BUDGET_EXHAUSTED` aus. Ein bestätigter
Lauf besitzt Kandidat und Zertifikat **für den definierten Prüfbereich**. Ein
widerlegter Lauf besitzt einen Gegenbefund. Ein erschöpftes Budget liefert keine
mathematische Entscheidung; `NONE_FOUND` bei der Gegenbeispielsuche ersetzt den
Evaluator nicht. [Domain-Tutorial](java-sdk-domain-tutorial.md),
[Discovery SDK](java-discovery-sdk.md) und [API-Vertrag](java-sdk-api-policy.md)
beschreiben Builder, Provider-SPI und Statusgrenzen.

## Den Maven-Einstieg unabhängig qualifizieren

Der zusätzliche [Release-Maven-Prüfer](released-sdk-maven-qualification.md) lädt
das tatsächliche 0.5.2-ZIP, prüft dessen Hash und alle 4.034 internen Prüfsummen
und baut die aktuellen vollständigen v1-/v2-Consumer außerhalb des Checkouts in
jeweils leerem Maven-Cache. Er verlangt echte JUnit-Berichte, die genaue
Laufzeit-Modulmenge und die tatsächliche CLI-Ausgabe. Der vorhandene Maven-CI-Job
führt diese Prüfung vor seinem unveränderten Produkt-Verify aus und bewahrt auch
Fehlerausgaben auf. Das geht über die bisher aufgezeichnete direkte
`javac`-/`java`-Ausführung hinaus; ein erfolgreicher Maven-Lauf wird erst durch
ein vollständiges positives Qualification-Receipt belegt.

## Release und aktueller Entwicklungsstand

Der heutige veröffentlichte Einstieg ist [SDK 0.5.4](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4).
Die unveränderlichen
[0.5.2-Quellen](https://github.com/carstenartur/Regelsuche/tree/v0.5.2) und ihre
[Release-Hinweise](releases/0.5.2.md) beschreiben die ausgelieferten Funktionen.
`main` entwickelt `0.5.5-SNAPSHOT`: spätere API-Ergänzungen und neue Beispiele
sind nicht automatisch mit 0.5.2 kompatibel. Der exakte `NumberExpr`-AST ist
allerdings bereits in den tatsächlichen 0.5.2-Core-Binärdateien enthalten und
wird hier nicht als unveröffentlicht dargestellt. Für eine Integration immer Version, API-Revision und tatsächliche
JAR-Bytes gemeinsam festlegen. Das neue hello-rule-Maven-Beispiel verwendet nur
APIs, die in 0.5.2 vorhanden sind.

## Erster realer Zahlentheorie-Verbraucher

`examples/external-consumers/number-theory-plan-java25` im Quellcheckout ist ein unveränderter,
MIT-lizenzierter Snapshot des unabhängig gepflegten Primachsenraum-Consumers
(Commit `9917424453fd4382e8ce088c969902cbced64302`). `SOURCE.json` enthält die
Original-Git-Blob-Hashes. Seine eigenen Tests bestätigen die Basisliste `[2,3]`,
behalten das Gegenbeispiel `2047` gegen Basis 2 und prüfen alle Entscheidungen bis
100000 unabhängig. Das begründet kein unbeschränktes Primzahlkriterium und
ersetzt keine spätere Abnahme der veröffentlichten Version im aktuellen
Primachsenraum-Repository.


Für den aktuellen SDK-Quellstand verwenden die externe Verifikation und neue
SDK-ZIPs eine ausdrücklich **abgeleitete Build-Konfiguration** dieses Consumers.
Nach vollständiger Prüfung des gepinnten Snapshots wird ausschließlich die exakte
Runtime-Modulliste in `build.gradle` um `regelsuche-extension-api` und
`regelsuche-math-algorithms` ergänzt: Das Discovery SDK benötigt die öffentliche
Extension-API für seinen typisierten Erweiterungspunkt; der Discovery-Verbraucher
für gespeicherte Sequenzmodelle verwendet den vorhandenen mathematischen Prüfer.
Die Gleichheitsprüfung bleibt strikt; App, Extension-Runtime oder weitere Module
werden nicht freigegeben. Java-Code, Ressourcen, Tests und das historische README
bleiben unverändert. Dessen ältere Aussage zur sechsmoduligen Closure beschreibt
den damaligen Upstream-Stand, nicht die aktuelle achtmodulige SDK-Closure.

`upstream-build.gradle` bewahrt die Originalbytes. `SDK-ADAPTATION.json` dokumentiert
Adaptations-ID, Upstream-Commit und Git-Blob sowie SHA-256 der ursprünglichen und
abgeleiteten Build-Datei. Das unverändert mitgelieferte `SOURCE.json` bezeichnet
**den Upstream-Ausgangsstand**, nicht die geänderte `build.gradle`. Verifier-Kopie
und ZIP verwenden dieselbe überprüfte Ableitung; der Verifikationsbericht weist
sie als solche aus. Ein erfolgreicher aktueller Lauf ist daher kein Nachweis einer
unveränderten Ausführung des historischen Upstream-Builds. Bereits veröffentlichte
SDK-ZIPs werden dadurch nicht verändert.
