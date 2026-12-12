# Release-Betrieb

Diese Seite beschreibt den operativen Ablauf für einen GitHub-Release. Sie ist
nicht mit der fachlichen [Release Readiness](release-readiness.md) zu
verwechseln: `release-readiness.md` begrenzt wissenschaftliche Claims und
Evidence Profiles; diese Seite beschreibt Versionierung, Prüfung, Paketierung,
Publikation und Nachkontrolle.

Die Beispiele für **0.4.0** mit der anschließenden Entwicklungslinie
**0.5.0-SNAPSHOT** sind historisch. Der [aktuelle Artefaktvertrag](#aktueller-artefaktvertrag)
zeigt die sieben Dateien am Beispiel des [Releases 0.5.4](releases/0.5.4.md).
Die [Änderungen seit 0.5.4](releases/0.5.5.md) dokumentieren den nächsten Stand.
Maßgeblich bleibt die im jeweiligen Checkout deklarierte Version.
Die [Release Notes für 0.4.0](releases/0.4.0.md) beschreiben den vorgesehenen
Lieferumfang. Historische Notes und Tags werden nicht umgeschrieben.

## Maßgebliche Quellen

Der Release-Ablauf besitzt fünf zusammengehörige, maschinell geprüfte Quellen:

- `release.properties` legt die aktuelle Entwicklungs- oder Release-Version
  fest;
- der Maven-Reaktor in `pom.xml` und allen Modul-POMs trägt exakt dieselbe
  Projektversion;
- `app/src/main/resources/web/openapi/openapi.json` veröffentlicht dieselbe
  Version als `info.version` in der eingebetteten REST-Referenz;
- `docs/releases/X.Y.Z.md` enthält die kuratierten, fachlich geprüften
  Release Notes der zu veröffentlichenden Version;
- `.github/workflows/release.yml` implementiert Auflösung, Prüfung,
  Maven-Paketierung und GitHub-spezifische Mutationen.

Die Versionsangaben in `CITATION.cff`, `CITATION.md`, `.zenodo.json`,
`codemeta.json` und OpenAPI müssen ebenfalls übereinstimmen. Die **lesende**
Kontrolle im aktuellen Checkout läuft über den Maven/JUnit-Build-Vertrag:

```bash
mvn --batch-mode --no-transfer-progress -pl maven-build-contract -am \
  -Dtest=MavenReleaseMetadataAlignmentTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Diese Prüfung liest die Version aus `release.properties`, gleicht sämtliche
Reaktor- und Profil-POMs sowie die öffentlichen Metadaten ab und kontrolliert
die Publikationsdaten: Bei Release-Versionen müssen alle vier Datumsangaben
übereinstimmen und einen gültigen Kalendertag bezeichnen; bei SNAPSHOT dürfen
sie nicht gesetzt sein. Sie verändert keine Dateien und benötigt keinen
Host-Python-Interpreter. Bei einer konkreten Release-Prüfung bindet der
Workflow zusätzlich die erwartete Version über
`-Dregelsuche.expectedDevelopmentVersion=<Release-Version>`.

Der Release-Workflow schreibt die veröffentlichte Version und die nächste
Entwicklungsversion über `MavenReleaseMetadataTransitionTest`. Vor dem
Schreiben prüft er den vollständigen deklarierten Reaktor einschließlich
inaktiver Profile. Er baut die neuen Metadaten zunächst in einem temporären
Verzeichnis auf und prüft alle Versions- und Datumsangaben gemeinsam. Für
die Nachbereitung verarbeitet er ausschließlich den separaten sauberen
Main-Checkout. Bei alten, bereits veröffentlichten Tags ohne Java-Verifier
verwendet die Leseprüfung den im historischen Tag enthaltenen Prüfer.

Bei `version=0.4.0-SNAPSHOT` ist die zu veröffentlichende Version `0.4.0` und
der Tag `v0.4.0`. Die Angabe der nächsten Version verändert nicht die zu
veröffentlichende Version; sie bestimmt ausschließlich die anschließende
Entwicklungslinie. Für den hier beschriebenen nächsten Funktionszweig lautet sie
`0.5.0-SNAPSHOT`.

## Build-Vertrag

Die Maven-Produktqualifikation mit dem Vollprofil erfolgt über den
folgenden Reaktor. Sie ist erforderlich, ersetzt während der laufenden
Migration nach [#749](https://github.com/carstenartur/Regelsuche/issues/749)
aber noch nicht alle zusätzlichen Gradle-/Host-Prüfungen der aktiven CI:

```bash
mvn --batch-mode --no-transfer-progress -Pfull verify
```

Er umfasst den gewöhnlichen Reaktor sowie die expliziten Produkt-,
PostgreSQL-, Testcontainers- und Docker-Verträge. Die Release-Pakete werden
anschließend aus den bereits geprüften Quellen mit der endgültigen Version
erzeugt:

```bash
mvn --batch-mode --no-transfer-progress \
  -DreleaseVersion=0.4.0 \
  -DskipTests \
  package
```

Das zweite Kommando erzeugt unter `app/target/` genau diese drei
Release-Kandidaten:

- `regelsuche-0.4.0.jar`;
- `regelsuche-0.4.0.zip`;
- `regelsuche-0.4.0.tar`.

Das Überspringen der Tests im zweiten Kommando vermeidet nur ihre Wiederholung
bei der Paketierung. Es ersetzt niemals die vorherige vollständige Prüfung.
Der Release-Workflow kontrolliert zusätzlich die `Implementation-Version` im
JAR, das gemeinsame Wurzelverzeichnis der Archive und die vollständige,
vorhersehbare Asset-Liste.

Das `lib`-Verzeichnis wird unmittelbar aus den aktuell aufgelösten
Maven-Laufzeitabhängigkeiten einschließlich transitiver Abhängigkeiten
zusammengestellt. Ein liegen gebliebenes `target/distribution/lib` ist keine
Paketquelle. Das ist insbesondere beim Übergang vom geprüften SNAPSHOT zum
Release im selben Checkout wichtig: Alte Versionen und entfernte Bibliotheken
dürfen nicht zusätzlich auf dem Wildcard-Classpath landen. Ein vorheriges
`clean` darf dafür keine Voraussetzung sein.

`MavenDistributionAssemblyContractTest` führt die echte Assembly-Konfiguration
in einer kleinen isolierten Maven-Fixture zweimal ohne `clean` aus. Er prüft
ZIP und TAR beim SNAPSHOT-/Release-Wechsel, entfernte Abhängigkeiten,
transitive Laufzeitbibliotheken, ausgeschlossene Testbibliotheken und einen
absichtlich verschmutzten alten Staging-Pfad. Die Fixture ersetzt keinen
vollständigen Produktbuild. Bei der anschließenden Artefaktprüfung muss jedes
Produktmodul genau einmal mit der Release-Version vorhanden sein; ein grüner
Workflow mit falschem Paketinhalt ist kein erfolgreicher Release-Audit.

Der bestehende Gradle-Aufruf

```bash
./gradlew --no-daemon --no-configuration-cache ciCheck
```

bleibt während der Maven-Migration eine umfassende Kompatibilitäts- und
Evidence-Prüfung. Er ist nicht die Quelle der veröffentlichten Produktpakete.
Vor jeder Publikationsmutation muss die vollständige Prüfung des exakten
Quellstands belegt sein. Für neue Releases verbraucht der Release-Workflow
den bereits erfolgreichen `main`-Push-Lauf von `.github/workflows/gradle.yml`.
`MavenReleaseCiQualificationTest` authentifiziert Repository, Workflow, Commit
und Git-Tree, den jüngsten Laufversuch sowie alle 14 Vorprüfungen und den
abschließenden `Checkout-local ciCheck`-Job. Jeder dieser Jobs und die finalen
Coverage-, Sammlungs- und Retentionsschritte müssen tatsächlich erfolgreich
abgeschlossen sein; `skipped`, abgebrochene und unvollständige Läufe zählen
nicht. Ein neuerer fehlgeschlagener Lauf kann nicht durch einen älteren grünen
Lauf ersetzt werden.

Zusätzlich wird das `quality-acceptance-evidence`-Artefakt dieses Laufversuchs
über die authentifizierte GitHub-API geladen. Der Prüfer bindet den ursprünglichen
Erzeugungszeitraum, ZIP-SHA-256, Index, sämtliche Einzeldateihashes und die
gesicherten Quellbytes an denselben Commit/Tree. `COMPLETE` allein ist kein
Prüferfolg; die nativen Gate-Ergebnisse müssen ebenfalls erfolgreich sein.
Der Inventarstatus `NOT_EVALUATED` bleibt getrennt vom erforderlichen
Schwachstellenentscheid. Fehlender oder widersprüchlicher Nachweis beendet
einen neuen Release frühzeitig. Die Wiederherstellung historischer Tags führt
weiterhin die vollständigen Checkout-Prüfungen `ciCheck` und
`mvn -Pfull,sdk-release verify` aus.

Der Nachweis steht im Workflow-Artefakt `release-ci-qualification` und als
`ci_qualification` im prüfsummengebundenen `RELEASE-MANIFEST.txt`. Trockenlauf
und echter Release prüfen diesen Beleg jeweils frisch und bauen ihre
Release-Pakete und SDKs jeweils neu. Notes-, Metadaten-, SDK-Artefakt-,
Signierungs- und Central-Prüfungen bleiben eigene Release-Schritte.

## Voraussetzungen

Vor einem Release müssen folgende Bedingungen erfüllt sein:

1. Der exakte aktuelle `main`-Commit besitzt einen vollständig grünen Push-CI-Lauf.
2. Die vollständigen Gradle-, Maven-, Docker- und übrigen CI-Autoritäten sowie
   die gebundene Qualitätssammlung sind erfolgreich und verfügbar.
3. Die Prüfungen hinterlassen den Quell-Checkout unverändert.
4. `release.properties`, sämtliche POMs, die Zitiermetadaten und
   OpenAPI-`info.version` enthalten dieselbe gültige `X.Y.Z-SNAPSHOT`-Version.
5. `docs/releases/X.Y.Z.md` ist nicht leer, beginnt exakt mit
   `# Regelsuche X.Y.Z` und enthält den geprüften Claim-Rahmen.
6. Es gibt keinen bekannten release-blockierenden Pull Request oder
   ungeklärten Fehler auf `main`.
7. Ziel-Tag und gleichnamiger GitHub Release stehen nicht in
   widersprüchlichem Zustand.

Offene Forschungs- und Roadmap-Issues blockieren einen Release nicht allein
aufgrund ihres offenen Zustands. Entscheidend sind die dokumentierte
Claim-Grenze, ein grüner Checkout und ein vollständig erfolgreicher
Release-Lauf. Ein grüner PR-Lauf, ein grüner Nach-Merge-Lauf und ein erfolgreich
auditierter Release-Trockenlauf sind unterschiedliche Nachweise.

## Release-Notes- und Issue-Audit

Jeder Release verwendet das eindeutige semantische Intervall
`previousTag..releaseTag`. `previousTag` ist der unmittelbar vorhergehende
veröffentlichte SemVer-Tag. Ist er nicht eindeutig bestimmbar, wird die
Veröffentlichung nicht freigegeben. Für den 0.4.0-Kandidaten wird gegen
`v0.3.0` geprüft; unmittelbar vor der Veröffentlichung ist erneut zu prüfen,
dass kein anderer veröffentlichter SemVer-Tag dazwischengetreten ist.

Ein Veröffentlichungs-Tag kann auf einem separaten Release-Metadaten-Commit
liegen, der nicht in `main` zurückgemergt wurde. Deshalb sind Tag-Commit,
Merge-Base und Kandidaten-Commit getrennt festzuhalten. Eine reine Datumsabfrage
nach PRs oder GitHubs Anzeige `diverged` ersetzt keinen semantischen Audit.
Der historische Tag wird nicht allein zur Bereinigung dieser Anzeige gemergt.

Vor der Veröffentlichung werden alle Issues geprüft, die im Intervall durch
Closing-Referenzen oder Erwähnungen in PRs, Commits und Reviews berührt wurden.
Übergeordnete Sammel-Issues der ausgelieferten Arbeit gehören ebenfalls dazu.

Ein Issue erscheint nur dann unter **Abgeschlossene Issues**, wenn sein Body auf
den tatsächlich ausgelieferten Umfang begrenzt ist, Implementierung und
Nachweise vorliegen, ein Abschlusskommentar die maßgeblichen PRs nennt und der
GitHub-Schließungsgrund `completed` lautet.

Ist ein Sammel-Issue nur teilweise umgesetzt, wird es vor dem Release nicht als
offener Teilfortschritt in die Release Notes aufgenommen. Stattdessen gilt:

1. Titel und Body werden auf den nachweislich ausgelieferten Umfang reduziert.
2. Jede echte Restarbeit wird in ein oder mehrere klar abgegrenzte offene
   Nachfolge-Issues übertragen oder einem bereits passenden Nachfolger
   zugeordnet.
3. Der Abschlusskommentar nennt die ausgelieferten PRs und die Nachfolger.
4. Das reduzierte Liefer-Issue wird mit Grund `completed` geschlossen.

Offene Issues erscheinen weder als abgeschlossen noch als teilweise
Release-Bestandteil. `not planned`, Duplikat- und Ersetzt-Klassifikationen sind
keine ausgelieferten Merkmale. Ein bereits geschlossenes Sammel-Issue mit
unerfülltem breitem Body wird nicht ungeprüft übernommen; seine Restarbeit
bleibt beim Eingrenzen ausdrücklich erhalten.

Die versionierte Datei `docs/releases/X.Y.Z.md` trennt mindestens:

- benutzersichtbare Fähigkeiten;
- ausschließlich mit `completed` geschlossene Liefer-Issues;
- technische Änderungen aus demselben Tag-Intervall;
- Kompatibilität und bekannte Einschränkungen;
- Reproduktionsbefehle und Artefakte;
- wissenschaftliche Nicht-Claims.

Automatisch erzeugte GitHub-Hinweise ersetzen diesen Audit nicht und sind für
den verwalteten Release-Pfad nicht die öffentliche Release-Beschreibung. Der
Workflow veröffentlicht die kuratierte Datei mit `--notes-file`, bindet ihren
SHA-256 in `RELEASE-MANIFEST.txt` und vergleicht den danach von GitHub
zurückgelieferten Body mit der Quelldatei.

Vor dem echten Release werden beide Tags und Commit-SHAs, die im Intervall als
`completed` geschlossenen Liefer-Issues, deren Abschlusskommentare und
Nachfolgezuordnungen, ausgeschlossene Verwaltungsentscheidungen, die PR-Liste
und die geprüfte Release-Notes-Fassung festgehalten. Nach der Publikation wird
kontrolliert, dass kein offenes Issue als ausgeliefert und keine PR außerhalb
des Intervalls dargestellt wird. Ein noch nicht veröffentlichter Zenodo-Eintrag
wird dabei als ausstehend erfasst, nicht als vorhandene Archivierung behauptet.

## Verpflichtender Trockenlauf

Der normale Release beginnt immer mit einem Trockenlauf. Bevorzugt wird der
auditierbare Branch-Auslöser, weil er Versionen und Quell-SHA explizit im
Repositoryzustand bindet. Alternativ kann der Workflow auf `main` per
`workflow_dispatch` mit denselben Werten gestartet werden.

Für 0.4.0 und die nächste Entwicklungslinie 0.5.0 lautet der Branch:

```text
release/dry-run-v0.4.0-next-v0.5.0-SNAPSHOT
```

Der einzige zusätzliche Nicht-Merge-Commit darf ausschließlich
`.github/release-request` mit genau diesen drei Zeilen hinzufügen:

```text
mode=dry-run
release=0.4.0
next=0.5.0-SNAPSHOT
```

Der Trockenlauf führt dieselbe Versionsauflösung, Notes-Prüfung,
Metadatenprüfung, Gradle-Verifikation, Maven-Vollprofilqualifikation, lokale
Release-Metadatenumstellung, Maven-Paketierung, Manifest-Erzeugung und
SHA-256-Bildung wie ein echter Release aus. Er erzeugt jedoch keinen Tag,
keinen GitHub Release, keinen Maintenance-Branch und keinen Folge-PR.

`skip_tests=true` ist kein normaler Release-Pfad. Diese Option reduziert die
Vorprüfung auf eine Maven-Paketierung und darf nur für eine begründete
Wiederherstellung eines bereits anderweitig vollständig geprüften Zustands
verwendet werden.

## Auditierbarer Automationsauslöser

Für Werkzeuge mit GitHub-Schreibzugriff, aber ohne Zugriff auf
`workflow_dispatch`, existiert ein bewusst enger Auslöser. Eine
Anforderungs-Branch muss unmittelbar auf dem aktuellen `main` basieren und
exakt einen zusätzlichen Nicht-Merge-Commit besitzen. Dieser Commit darf nur
`.github/release-request` ändern.

Trockenlauf:

```text
release/dry-run-v0.4.0-next-v0.5.0-SNAPSHOT
```

Echter Lauf:

```text
release/run-v0.4.0-next-v0.5.0-SNAPSHOT
```

Die Datei muss beim echten Lauf entsprechend enthalten:

```text
mode=run
release=0.4.0
next=0.5.0-SNAPSHOT
```

Der Workflow vergleicht Branchname, Payload, Trigger-SHA, einzigen
Eltern-Commit, aktuellen `main` und die in `release.properties` deklarierte
Version. Jede zusätzliche Änderung, ein veralteter Eltern-Commit oder eine
abweichende Versionsangabe beendet den Lauf vor allen Mutationen. Dieser Pfad
ist kein Umgehen der Release-Prüfung, sondern lediglich eine andere,
vollständig protokollierte Auslösung desselben Jobs.

## Trockenlauf auswerten

Ein Trockenlauf gilt nur dann als erfolgreich, wenn:

- der Job **Verify, package and publish** vollständig grün ist;
- der authentifizierte vollständige Main-CI-Nachweis genau den Quell-Commit
  und Git-Tree des Kandidaten bindet (bei historischen Tags gelten die
  vollständigen Checkout-Prüfungen);
- der Checkout nach den Prüfungen unverändert ist;
- `docs/releases/0.4.0.md` geprüft und im Manifest per SHA-256 gebunden ist;
- das Workflow-Artefakt `regelsuche-0.4.0-artifacts` vorhanden ist;
- der zur Version gehörende vollständige [Asset-Satz](#release-assets)
  einschließlich Manifest und Prüfsummen enthalten ist;
- Manifest-Version, Tag, Quell-Commit, Release-Commit und Notes-Hash dem
  beabsichtigten Kandidaten entsprechen;
- keine Warnung eine übersprungene oder abgeschwächte Prüfung anzeigt;
- weder Tag, GitHub Release, Maintenance-Branch noch Folge-PR angelegt wurden.

Die im Trockenlauf erzeugten Binärartefakte dienen als Nachweis des
Release-Kandidaten. Der echte Lauf baut sie erneut aus demselben autoritativen
`main`; die Artefakte des Trockenlaufs werden nicht nachträglich publiziert.
Ändert sich der eingefrorene Hauptstand, muss auch die Qualifikation des neuen
Kandidaten erneut nachvollziehbar erfolgen.

## Echten Release ausführen

Nach einem vollständig auditierten Trockenlauf wird der eine Commit umfassende
Branch `release/run-v0.4.0-next-v0.5.0-SNAPSHOT` aus demselben eingefrorenen
`main` erzeugt. Die Request-Datei unterscheidet sich nur durch `mode=run`.

Der Workflow:

1. prüft Notes, Metadaten und Checkout erneut vollständig;
2. authentifiziert den vollständigen erfolgreichen CI-Nachweis für genau
   diesen `main`-Quellstand erneut; historische Tags durchlaufen die
   vollständigen Checkout-Prüfungen;
3. erzeugt einen lokalen Commit, in dem Release-Metadaten, OpenAPI und sämtliche
   POMs gemeinsam auf `0.4.0` stehen;
4. baut JAR, ZIP und TAR mit Maven;
5. erzeugt ein Herkunftsmanifest einschließlich Notes-Hash und die
   SHA-256-Summen dieses Manifests und der Binärdateien;
6. erstellt und pusht den annotierten Tag `v0.4.0`;
7. aktualisiert `maintenance/0.4.x` auf den getaggten Release-Commit;
8. erstellt den GitHub Release mit `docs/releases/0.4.0.md` als Body und lädt
   genau den zur Version gehörenden Asset-Satz hoch;
9. prüft Body, Asset-Liste, Draft- und Pre-Release-Status;
10. stellt den autoritativen Stand von `main` wieder her;
11. öffnet bei Bedarf einen Pull Request für `0.5.0-SNAPSHOT` einschließlich
    aller POMs und Metadaten.

Die nächste Entwicklungsversion muss numerisch größer als die veröffentlichte
Version sein. Freie Eingaben werden getrimmt und strikt gegen das Format
`X.Y.Z-SNAPSHOT` geprüft.

## Release-Assets

Der historische GitHub Release **0.4.0** enthält exakt fünf Dateien:

- `regelsuche-0.4.0.jar`;
- `regelsuche-0.4.0.zip`;
- `regelsuche-0.4.0.tar`;
- `RELEASE-MANIFEST.txt`;
- `SHA256SUMS.txt`.

Die kuratierten Release Notes sind keine zusätzliche Binärdatei. Sie liegen im
getaggten Quellbaum, sind als GitHub-Release-Body veröffentlicht und werden
über `release_notes_file` sowie `release_notes_sha256` im Manifest gebunden.

### Aktueller Artefaktvertrag

Der Workflow erstellt neben den Anwendungsdateien zwei SDK-Archive.
Für **0.5.4** ergibt sich damit der folgende Satz von sieben Dateien.

- `regelsuche-0.5.4.jar`;
- `regelsuche-0.5.4.zip`;
- `regelsuche-0.5.4.tar`;
- `regelsuche-sdk-0.5.4.zip`;
- `regelsuche-optimization-sdk-0.5.4.zip`;
- `RELEASE-MANIFEST.txt`;
- `SHA256SUMS.txt`.

`RELEASE-MANIFEST.txt` nennt Version, Tag, Build-System, Quell-Commit und
Release-Commit. Es bindet die kuratierten Notes, `release.properties`, OpenAPI
und den Root-POM durch SHA-256. `SHA256SUMS.txt` enthält sechs Einträge: den
Hash dieses Manifests und die Hashes der fünf Binärdateien. Die Prüfsummendatei
enthält keinen Hash ihrer selbst. Der Trockenlauf und die öffentliche
Nachkontrolle müssen diesen vollständigen versionsgebundenen Satz prüfen.

Die Maven-Module samt Parent und BOM werden über den gesonderten
Central-Publikationsschritt veröffentlicht. Ihre einzelnen Koordinaten und
Artefaktbytes sind nicht im äußeren `RELEASE-MANIFEST.txt` aufgezählt; ihre
Veröffentlichung und Verbraucherqualifikation werden gesondert nachgewiesen.
Die beschriebenen sieben GitHub-Dateien belegen allein keine erfolgreiche
Central-Veröffentlichung.

## Maven Central

Aktiviere im bestehenden Release-Workflow `publish_maven_central` oder nutze
einen Release-Request-Zweig `release/central-vX.Y.Z-next-vX.Y.Z-SNAPSHOT`
mit `mode=central`. Der Workflow verwendet die Repository-Secrets
`CENTRAL_USERNAME`, `CENTRAL_PASSWORD`, `MAVEN_GPG_KEY` und bei einem
passwortgeschützten Schlüssel `MAVEN_GPG_PASSPHRASE`. Der öffentliche
Signaturschlüssel muss für Central überprüfbar sein.

Lokal erzeugt folgender Maven-Aufruf aus dem vorbereiteten Release-Stand ein
signiertes Central-Bundle. Dafür ist ein konfigurierter GnuPG-Schlüssel nötig.

```bash
mvn -B -ntp -Psdk-release,maven-central \
  -pl :regelsuche-discovery-sdk,:regelsuche-optimization-sdk,:regelsuche-plugin-api,:regelsuche-extension-api,:regelsuche-extension-runtime,:regelsuche-bom -am \
  clean deploy
```

Das Bundle in `target/central-publishing/central-bundle.zip` enthält die
öffentlichen SDK-Module samt Abhängigkeiten, Parent und BOM. Die Veröffentlichung
der Spring-Boot-JAR ist im Profil ausgeschlossen. Für den Upload ergänze
`-Dcentral.skipUpload=false -Dcentral.autoPublish=true -Dcentral.waitUntil=published`
und konfiguriere in den Maven-Settings den Central-Portal-Token unter dem
Servernamen `central`.

Die [bestehende Central-Consumer-Qualifikation](released-sdk-maven-qualification.md)
ist an die veröffentlichten Koordinaten und JAR-Hashes von **0.5.3** gebunden.
Sie ist kein Nachweis für **0.5.4**. Dessen Nachqualifikation muss die tatsächlich
veröffentlichten 0.5.4-Koordinaten und Artefaktbytes verwenden.

## Zenodo

Zenodo ist ein nachgelagerter Publikationsschritt der GitHub-Integration. Ein
GitHub Release und seine Zenodo-Archivierung sind getrennte Zustände. Ein lokal
gebauter oder lediglich getaggter Kandidat ist noch keine Zenodo-Veröffentlichung.

Die Metadaten werden **vor** Tag und GitHub Release gemeinsam geprüft und im
Release-Commit gespeichert. Nach einem erfolgreichen GitHub Release wird die
GitHub-Zenodo-Integration beobachtet:

- Ist eine neue Version für `v0.4.0` öffentlich vorhanden?
- Stimmen Version, Titel, Autoren, Veröffentlichungsdatum und Dateien mit den
  getaggten Release-Metadaten überein?
- Verweist die Konzept-DOI auf die neue jüngste Version, während frühere
  Versionen unverändert zitierfähig bleiben?

Ist die Archivierung ausstehend oder fehlgeschlagen, wird das mit Zeitpunkt,
beobachtetem Zustand und gegebenenfalls konkreter Fehlermeldung dokumentiert.
Die noch fehlende Versions-DOI darf nicht erfunden werden. Integrations- oder
Webhook-Probleme werden getrennt nachverfolgt; sie machen die erfolgreich
geprüfte GitHub-Veröffentlichung nicht nachträglich zu einem fehlgeschlagenen
Produktrelease. Ein alter ausstehender Zenodo-Eintrag blockiert nicht die
Weiterentwicklung oder den nächsten Release.

Diese Seite beschreibt die Nachkontrolle, nicht eine bereits implementierte
zusätzliche automatische Polling- oder Reparaturpipeline. Es wird kein alter
Release-Tag nachträglich verändert, um die Archivierung erneut anzustoßen.

## Nachkontrolle

Nach dem echten Lauf sind folgende Produktpunkte zu prüfen:

- Tag `v0.4.0` existiert und zeigt auf den Release-Metadaten-Commit;
- der öffentliche Body entspricht `docs/releases/0.4.0.md`;
- der GitHub Release enthält den vollständigen [Asset-Satz](#release-assets)
  der veröffentlichten Version;
- alle in `SHA256SUMS.txt` aufgeführten Datei-Hashes und der im Manifest
  angegebene Notes-Hash stimmen;
- `maintenance/0.4.x` zeigt auf denselben getaggten Commit;
- der Folge-PR enthält ausschließlich die koordinierten Änderungen für
  `0.5.0-SNAPSHOT` in `release.properties`, `CITATION.cff`, `CITATION.md`,
  `.zenodo.json`, `codemeta.json`, OpenAPI, dem Root-POM und allen Modul-POMs;
- nach Merge des Folge-PRs ist `main` erneut grün.

Ein Produktrelease-Issue darf erst nach dieser Produktnachkontrolle geschlossen
werden. Der Zenodo-Status wird separat und wahrheitsgemäß festgehalten; nur ein
tatsächlich geprüfter öffentlicher Datensatz zählt als abgeschlossene
Archivierung. Ausstehende Archivierung und ihre Nacharbeit bleiben sichtbar,
blockieren aber nicht den Abschluss eines erfolgreich geprüften GitHub-Releases.

## Fehler- und Wiederholungssemantik

Der Workflow erkennt vorhandene Tags und GitHub Releases getrennt. Ein GitHub
Release ohne den zugehörigen Tag wird als inkonsistenter Zustand abgelehnt. Ein
vorhandener Tag wird nur akzeptiert, wenn dessen `release.properties` und alle
weiteren Metadaten exakt die erwartete Release-Version enthalten.
Maintenance-Branches werden nur ersetzt, wenn der vorherige Stand bereits
durch einen passenden Release-Tag erhalten ist.

Ein Tag-Push startet außerdem denselben Workflow als Wiederherstellungspfad.
Die globale Release-Serialisierung verhindert konkurrierende Publikationen.
Existiert der GitHub Release bereits vollständig, überspringt der
Wiederholungslauf Build und Upload und kontrolliert den veröffentlichten
Zustand einschließlich Body und Asset-Liste.

Bei einem fehlgeschlagenen Trockenlauf wird nichts veröffentlicht. Bei einem
fehlgeschlagenen echten Lauf ist vor einer Wiederholung zuerst festzustellen,
welche externen Zustände bereits existieren: Tag, GitHub Release,
Maintenance-Branch und Folge-PR. Einzelne Zustände dürfen nicht manuell
„zurechtgebogen“ werden, ohne die Versions- und Provenienzprüfungen des
Workflows erneut zu erfüllen.

## Lokale Vorprüfung für 0.4.0

```bash
python3 .github/scripts/update-release-metadata.py 0.4.0-SNAPSHOT --check
./gradlew --no-daemon --no-configuration-cache ciCheck
mvn --batch-mode --no-transfer-progress -Pfull verify
mvn --batch-mode --no-transfer-progress \
  -DreleaseVersion=0.4.0 \
  -DskipTests \
  package
git status --short
```

Eine leere Ausgabe des letzten Befehls ist Teil der Release-Invariante. Vor dem
Trockenlauf ist außerdem zu prüfen, dass `docs/releases/0.4.0.md` die final
auditierten Notes enthält und keine offene Release-Blocker-PR mehr existiert.
