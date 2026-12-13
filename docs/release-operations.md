# Release-Betrieb

`pom.xml` ist die maßgebliche Produktversion. Das Maven Release Plugin erzeugt
in einem vorbereiteten Branch zuerst den Release-Commit und anschließend den
Commit für die nächste SNAPSHOT-Version. **Beide Commits müssen über einen
regulären Pull Request in `main` aufgenommen sein, bevor veröffentlicht wird.**
Der Release-Workflow besitzt dafür die zwei ausdrücklich getrennten Phasen
`prepare` und `perform`. Es gibt keinen nachträglichen Versions-Folge-PR mehr.

Die wissenschaftliche [Release Readiness](release-readiness.md) begrenzt
fachliche Aussagen und Evidenzprofile. Diese Seite beschreibt Versionierung,
Quellbindung, Paketierung und Veröffentlichung. Veröffentlichte Tags und
historische Release Notes werden nicht umgeschrieben.

## Versionsquelle und Metadaten

Der Root-POM enthält die Version. Alle Modul-POMs erben dieselbe Parent-Version.
`release:prepare -Pfull` bearbeitet sämtliche deklarierten Module, einschließlich
der sonst inaktiven Profile. Aktuell sind das 35 POMs. Eine auf einzelne SDKs
beschränkte `-pl`-Auswahl ist bei der Vorbereitung unzulässig; die Release-Phase
prüft die tatsächlich aktiven Reaktor-POMs gegen alle deklarierten Module.

Das Plugin schreibt die POM-Versionen. Die kleine Erweiterung im vorhandenen
`maven-build-contract`-JAR ergänzt ausschließlich diese abgeleiteten Dateien:

- `product-version.properties` für bestehende Verbraucher;
- `CITATION.cff` und `CITATION.md`;
- `.zenodo.json` und `codemeta.json`;
- `app/src/main/resources/web/openapi/openapi.json`.

Die Erweiterung läuft unmittelbar nach der jeweiligen POM-Umschreibung und vor
den Vorbereitungs- beziehungsweise Abschlusszielen. Sie prüft Versionen und
Publikationsdaten gemeinsam und erweitert die Dateiliste der regulären
Apache-SCM-Commitphase. Dadurch enthalten beide Versionscommits auch die
passenden Zusatzmetadaten. Die Erweiterung entscheidet weder über die nächste
Version noch über Tags, SCM-Commitablauf, Resume oder den Checkout für `perform`.
Diese Aufgaben bleiben beim Apache-Plugin.

`product-version.properties` wird aus dem POM abgeleitet und nicht unabhängig
editiert. Die Datei `release.properties` gehört ausschließlich dem Maven Release
Plugin: Sie enthält seinen lokalen Ablaufzustand, wird nicht getrackt und darf
nicht in SDK-Archive gelangen. Auch `pom.xml.releaseBackup`, `pom.xml.tag`,
`pom.xml.next` und `release-pom.xml` sind ignorierte Plugin-Zwischendateien.

Die lesende Versionskontrolle benötigt nur den Maven/JDK-Build:

```bash
mvn --batch-mode --no-transfer-progress -pl maven-build-contract -am \
  -Dtest=MavenReleaseMetadataAlignmentTest test
```

Für ein Release müssen die vier Datumsangaben in CFF, BibTeX, Zenodo und CodeMeta
übereinstimmen und einen gültigen ISO-Kalendertag bezeichnen. Für einen SNAPSHOT
werden sie entfernt. OpenAPI trägt in beiden Fällen dieselbe Version wie der POM.

## Vorbereitung über GitHub Actions

Auf dem aktuellen `main` müssen die fachlichen Änderungen, die passenden
kuratierten Notes `docs/releases/X.Y.Z.md` und die vollständige CI erfolgreich
sein. Neue Änderungen werden vor der Release-Vorbereitung integriert. Die
Workflow-Phase `prepare` erhält optional die genaue nächste Entwicklungsversion;
sonst bestimmt `next_version_increment` das Patch-, Minor- oder Major-Inkrement.
Die zu veröffentlichende Version folgt immer aus dem aktuellen POM-SNAPSHOT.

Der Workflow führt anschließend diese Schritte aus:

1. Er bindet den Checkout an den Dispatch-Commit und prüft Versionen und Notes.
2. Er authentifiziert die vollständige Main-CI für genau diesen Quellcommit und
   dessen Baum. Fremde, ältere oder nur teilweise erfolgreiche Runs zählen nicht.
3. Er installiert nur Parent und `maven-build-contract`, damit die
   versionsgebundene Release-Erweiterung lokal verfügbar ist.
4. Apache `release:prepare -Pfull` erzeugt mit `pushChanges=false` den
   Release-Commit, den zunächst lokalen Tag und den nächsten SNAPSHOT-Commit.
5. Er prüft die Commitfolge und sämtliche Unterschiede gegen den qualifizierten
   Quellstand. Erlaubt sind nur die POM-Versions-/SCM-Tag-Änderungen und die daraus
   deterministisch abgeleiteten Zusatzmetadaten.
6. Er sichert Plugin-Descriptor, CI-Quittung, Vorbereitungskontrollsatz und ein
   kleines Git-Bundle als Artifact `release-preparation`. Anschließend öffnet er
   den PR `release/prepare-vX.Y.Z` gegen `main`.

Die Versionsfolge ist damit beispielsweise:

| Stand | Version | Bedeutung |
| --- | --- | --- |
| Qualifizierter Quellcommit S | `0.5.6-SNAPSHOT` | Vollständig geprüfte fachliche Quellen |
| Release-Commit R, direkt nach S | `0.5.6` | Release-POMs, Zitate, Datum und OpenAPI |
| Entwicklungscommit N, direkt nach R | `0.5.7-SNAPSHOT` | Nächste Entwicklungslinie ohne Releasedatum |
| Main nach regulärem Merge | `0.5.7-SNAPSHOT` | Beide vorbereiteten Commits sind enthalten |
| Veröffentlichung | Tag auf R | Unveränderliche Version `0.5.6` |

Der PR benötigt die gewöhnlichen Prüfungen und Freigaben. Er muss mit einem
**Merge-Commit** integriert werden; Squash oder Rebase würden die vorbereiteten
Commitidentitäten zerstören. `perform` verweigert in diesem Fall die
Veröffentlichung, anstatt eine neue, ungeprüfte Commitkette zu erzeugen.
Nach dem PR-Anlegen startet `prepare` den bestehenden normalen CI-Workflow
explizit per `workflow_dispatch` auf dem kontrollierten Vorbereitungsbranch.
Nur dieser Prepare-Job erhält dafür `actions: write`; Perform behält Leserechte.
Die gewöhnlichen Pflichtchecks und PR-Reviews bleiben erforderlich.

Die [GitHub-Dokumentation zu `GITHUB_TOKEN`](https://docs.github.com/en/actions/concepts/security/github_token)
beschreibt, dass tokenbedingte Push-Ereignisse keine weiteren Workflows starten
und automatisierte Pull-Request-Ereignisse freigabepflichtige Runs erzeugen
können. `workflow_dispatch` löst dagegen ausdrücklich einen Run aus. Die
[CLI-Ausführung mit `--ref`](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow)
bindet diesen normalen CI-Lauf an den vorbereiteten Branch; eine fehlende
automatische Folgeausführung wird dadurch nicht mit grünen Ersatzchecks kaschiert.

`dry_run=true` führt dieselbe lokale Vorbereitung einschließlich beider Commits
und Tag aus und bewahrt das Artifact auf. Es pusht keinen Branch, keinen Tag
und veröffentlicht nichts. Der rohe Plugin-Schalter `-DdryRun=true` ist für die
Metadatenerweiterung bewusst nicht der Reproduktionsweg, weil Apache dann
alternative POM-Dateien statt derselben echten Commitfolge verarbeitet.

## Veröffentlichung der gemergten Vorbereitung

Nach erfolgreichem PR-Merge wird der Workflow erneut auf `main` gestartet:
`phase=perform`, `release_version=X.Y.Z` und `preparation_run_id` aus dem ersten
Lauf. Optional aktiviert `publish_maven_central` die SDK-Veröffentlichung.

Der Workflow akzeptiert nur ein Artifact eines erfolgreichen Prepare-Laufs
seines eigenen Repositories und Workflows. Dessen ursprünglicher Run-Commit
muss zum qualifizierten Quellcommit passen. Er prüft nochmals die Quittung,
den vollständigen Maven-Descriptor, den Tag und beide Versionscommits. Der
Entwicklungscommit N muss bereits ein Vorfahr des aktuellen `main` sein.
Spätere fachliche Main-Commits verändern den zu veröffentlichenden Tag nicht.
Die POM-Menge für die Kontrolle wird deshalb aus S gelesen, nicht aus einem
möglicherweise später erweiterten Reaktor.

Erst danach wird der bereits vorbereitete Tag gepusht. `release:perform` erzeugt
einen eigenen Checkout dieses Tags unter `target/release-checkout` und baut die
Release-Dateien frisch. Der Perform-Reaktor wird mit `-pl` auf Anwendung,
Discovery-/Optimierungs-SDK, Plugin-/Extension-API, Extension-Runtime und BOM
sowie deren `-am`-Abhängigkeiten begrenzt. Das umfasst aktuell 21 Module plus
Parent und sämtliche öffentlichen SDK-Module. `full,sdk-release` sorgt dabei
für dieselbe Profilauflösung; Qualitätsaggregat-, Browser-, Proof-, Benchmark-
und eigenständige Release-Prüfmodule werden für die Paketierung nicht gewählt.
Deren erzwungene Failsafe-Ziele würden sonst trotz `-DskipTests` erneut laufen.
Der vollständige funktionale Testlauf wird nicht erneut
angefordert: Seine authentifizierte Quittung ist an S gebunden; die Unterschiede
S–R wurden auf die zulässige Versionstransformation begrenzt. Die Paketierung
prüft anschließend die endgültigen Versionen und die kuratierten Notes erneut.

Die Java-SDK-Archive verwenden die durch `perform` frisch installierten
versionierten Artefakte. Ein zusätzlicher identischer SDK-Build nur für die
ZIP-Erstellung entfällt. Alle Input-Zeitstempel stammen aus dem Release-Commit.
Bei aktivierter Central-Veröffentlichung führt ein zweites `release:perform`
`clean deploy` in einem separaten Tag-Checkout aus, begrenzt auf dieselbe
bestehende SDK-Abhängigkeitsmenge. Es verwendet `sdk-release,maven-central`,
Signierung und die vorhandenen Central-Zugangsdaten. Die Plugin-Erweiterung
selbst wird dafür nicht nach Central publiziert.

Nach erfolgreicher Paketprüfung und gegebenenfalls Central-Übermittlung erzeugt
der Workflow den GitHub Release aus den kuratierten Notes und prüft Assetmenge,
Notes, Draft- und Prerelease-Status. Bereits veröffentlichte Releases werden
abgewiesen und weder überschrieben noch erneut erzeugt.

Der bestehende Maintenance-Branch `maintenance/X.Y.x` wird anschließend auf den
Release-Tag nachgeführt. Ein bisheriger abweichender Stand muss durch einen Tag
derselben Serie erhalten sein; anderenfalls stoppt die Aktualisierung. Der
Branch wird nur mit Prüfung seines erwarteten bisherigen Commitstands geändert.

## Aktueller Artefaktvertrag

Der GitHub Release enthält genau diese sieben Dateien für `X.Y.Z`:

| Datei | Inhalt |
| --- | --- |
| `regelsuche-X.Y.Z.jar` | Anwendung mit passender `Implementation-Version` |
| `regelsuche-X.Y.Z.tar` | Maven-Anwendungsverteilung |
| `regelsuche-X.Y.Z.zip` | Dieselbe Verteilung als ZIP |
| `regelsuche-sdk-X.Y.Z.zip` | Unabhängiges Java-SDK mit begrenzter Abhängigkeitsmenge |
| `regelsuche-optimization-sdk-X.Y.Z.zip` | Eigenständige Optimierungs-SDK-Verteilung |
| `RELEASE-MANIFEST.txt` | Quellcommit, Release-Commit, Versions-, Notes- und OpenAPI-Hashes sowie CI-Quittung |
| `SHA256SUMS.txt` | Prüfsummen aller Release-Dateien einschließlich Manifest |

Die ZIP-/TAR-Wurzeln, die eingebettete Implementierungsversion und die
SDK-Dateien werden vor der Veröffentlichung kontrolliert. Der Manifest-Hash der
Produktversion bezieht sich auf `product-version.properties`; interner
Maven-Release-State ist kein Produktartefakt.

## Lokale Arbeit und Plugin-Bootstrap

Die Erweiterung folgt derselben Projektversion wie der bestehende Build-Vertrag.
Deshalb muss sie vor einem Release-Plugin-Aufruf lokal installiert sein:

```bash
mvn --batch-mode --no-transfer-progress -pl maven-build-contract -am -DskipTests install
mvn --batch-mode --no-transfer-progress -Pfull release:prepare \
  -DreleaseVersion=0.5.6 -DdevelopmentVersion=0.5.7-SNAPSHOT \
  -Dtag=v0.5.6 -DpushChanges=false
```

Der normale Plugin-Standard führt die Vorbereitungsprüfung aus. Nur der
GitHub-Workflow ersetzt sie nach erfolgreicher Authentifizierung der bereits
vollständig ausgeführten Quell-CI durch die kurze `validate`-Kontrolle. Es gibt
keinen ungebundenen Emergency-Schalter zum Überspringen der Quellqualifikation.

Nach der Versionsumschreibung ist die Plugin-Abhängigkeit ebenfalls auf dem
neuen SNAPSHOT. Vor `perform` wird deshalb Parent plus Helper erneut installiert.
Der Workflow tut dies ausdrücklich. Das eigentliche Produkt wird von `perform`
aus dem Tag gebaut; der Arbeitsstand bleibt auf der nächsten Entwicklungsversion.

Die kleinen Tests führen echte Apache-Pluginphasen gegen temporäre lokale
Git-Repositories aus, einschließlich Bootstrap vor und nach dem Versionswechsel,
Profilmodul, beiden Metadatencommits, zurückgehaltenem Remote-Tag und `perform`
vom Release-Tag. Sie veröffentlichen nichts und bauen kein Produkt:

```bash
mvn --batch-mode --no-transfer-progress -pl maven-build-contract -am \
  -Dtest=MavenReleaseMetadataAlignmentTest,MavenReleaseMetadataTransitionTest,MavenReleasePreparationTest,MavenReleaseWorkflowContractTest test
mvn --batch-mode --no-transfer-progress -pl maven-build-contract -am \
  -Dtest=MavenReleasePluginLifecycleTest -Dregelsuche.releasePlugin.integration=true test
```

## Wiederaufnahme und Grenzen

Ein vorbereiteter, noch nicht veröffentlichter Release kann mit demselben
Artifact geprüft und veröffentlicht werden. Ein fehlgeschlagenes Prepare wird
auf seinem isolierten Branch diagnostiziert; Apache verwaltet seinen
Resume-Zustand in `release.properties`. `release:clean` löscht nur diesen
Plugin-State und Backups. Das abgeleitete Produktversionsfile bleibt erhalten.

Ein nach Tag-Push abgebrochener Perform-Lauf darf denselben unveränderten Tag
weiterverwenden. Bei einem bereits vorhandenen abweichenden Tag stoppt der
Workflow. Git, Maven Central und GitHub bilden keine gemeinsame atomare
Transaktion: Ein Veröffentlichungsfehler wird nicht durch Zurücksetzen einer
bereits publizierten Version kaschiert. Die Versionsnachführung auf `main` ist
zu diesem Zeitpunkt trotzdem bereits abgeschlossen.

Historische Releases, einschließlich `0.5.5`, bleiben unverändert. Der frühere
post-publication Follow-up-Prozess ist in
[der historischen Einordnung](release-follow-up-isolation.md) beschrieben.

## Fachlicher Umfang der Release Notes

Offene Issues erscheinen weder als abgeschlossen noch als teilweise
ausgelieferter Release-Umfang. Verbleibende Sammelaufgaben werden in explizite
Nachfolge-Issues übertragen. Die kuratierten Notes benennen abgeschlossene
Lieferumfänge, deren Grenzen und die zugehörigen Prüfungen. Automatisch erzeugte
Notes ersetzen diese fachliche Prüfung nicht.
