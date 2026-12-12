# Gemeinsame Qualifikation der numerischen Discovery-Erweiterungen

Der integrierte Quellstand `0c71c236c48afa7e2fdbc48823cba52b1035a277` verbindet
SDK-Revision 2, native Prädiktoren, typisierte Provider, vollständige CV-Pools,
Knot-Interaktionen, validierungsgebundene Feedback-Nachoptimierung, den gemeinsamen
RMSE-Kern und stabile symbolische Eingangsdynamik. Die aktive API wird ohne
Kompatibilitätswrapper vereinheitlicht. Historische Versuchsquellen und Ergebnisse
behalten ihre eigenen Bindungen.

## Ergebnis

- 120 Java-Tests in 29 Suites bestehen in einem sauberen Maven-Reaktor bis zur
  Anwendung einschließlich Qualitätsmodul; keine Fehler oder Auslassung.
- 13 gezielte Python-Tests gegen die tatsächlich kompilierten Java-Klassen
  bestehen. 32 andere Tests wurden durch den ausdrücklich angegebenen Selektor
  nicht gewählt. Eine Deprecation-Warnung des installierten pytest-subtests-Plugins
  bleibt im Rohlog. Der erste Launcher stoppte vor Tests wegen eines falschen
  Hilfsmodulpfads; der korrigierte Befehl dokumentiert diesen Setupfehler.
- Der integrierte Dynamiktreiber erzeugt alle 816 Zeilen bytegleich zum
  unveränderten eingefrorenen Panel, SHA-256
  `fcb1c8e1dfae7f27686fcfed023e9c73345fc862f91412e33204dd942529d401`.
  Das ist eine Integrationswiederholung auf bekannten Daten, keine neue Bestätigung.
- Der frische vollständige Release-Extractor-Scan verwendet die unveränderte
  Hotspot-Policy. Der tatsächliche Maven-Gate besteht; dessen sechs Kontrollen
  enthalten auch absichtlich rote Negativfälle. Ein `FAILED` im gemeinsamen
  Rohlog allein bezeichnet deshalb nicht einen fehlgeschlagenen Testlauf.
- Es wurden keine offiziellen Testdaten erneut angepasst oder zur Auswahl benutzt.

[Zählungen und Einzel-Suites](summary.json), [Java-Befehl](final-integration-command.json),
[Python-Befehl](final-integration-python-command.json) und [83 Quellenbindungen](source-bindings.json)
halten den ausgeführten Stand fest. Die Rohlogs sind verlustfrei gzip-komprimiert.
Die Komplexitätsmessung entstand unmittelbar vor einem ausschließlich erklärenden
JavaDoc-/Archivcommit; die methodischen Körper sind gleich. Innere Methoden des
neuen Dynamikkerns wurden zusätzlich im dortigen unabhängigen Review kontrolliert.

## Review und Integrationsentscheidungen

Die Übertragung des separat qualifizierten CLI-Refactorings verändert gegenüber
`f9cac50` nur den Import, die bereits bestehende `Settings.configuration()`-Methode
und ihre beiden Aufrufe. Nach mechanischer Rücknahme dieser API-v2-Anpassungen ist
die Datei bytegleich. Native Modellinstanz, vollständiger Poolindex und symbolischer
Rang bleiben getrennt. Der ursprüngliche 39/26-Hotspot und dessen 2/3-Korrektur sind
im [eigenen Nachweis](../equation-cli-complexity-20261212/README.md) erhalten.

Die unabhängigen Reviews haben die dokumentierten Silverbox- und Knot-Zahlen
gegen ihre Rohbelege geprüft. Der Dynamikreview bestätigt Zustandskausalität,
Ressourcenreservierung und native Formelübereinstimmung; seine Präzisierungen zum
numerischen Polradius und zu den vollständigen Ablationskosten sind eingearbeitet.
Die [Architekturübersicht](../../discovery/sdk-integration-review-20261212.md) und
[Teilnehmeranalyse](../participant-methods-20261212/README.md) geben diese Anschlüsse
und ihre Grenzen wieder.

Die vollständigen gehosteten Produkt-, Container-, Proof- und CI-Sammelprüfungen
bleiben ein eigener Merge-Gate. Übersprungene Jobs auf den zur Review getrennten
PR-Zweigen gelten nicht als Ersatz für die Qualifikation dieses Gesamtstands.

## Korrektur des Dokumentations-Vorabchecks

Der erste gehostete Lauf des Gesamtstands stoppte vor den Produktprüfungen:
Der lokale Linkprüfer deutete einen Formelausschnitt innerhalb von Inline-Code
als Dateiziel. Die beiden betroffenen Dynamikdokumente waren gültig und bleiben
bytegleich, einschließlich des vorab eingefrorenen Protokolls.

Der korrigierte Prüfer verwendet CommonMark ausschließlich als Testabhängigkeit,
um Code-Spans samt ihren Quellpositionen zu erkennen. Die vorhandenen Prüfungen
für echte Markdownziele, HTMLattribute und Repositorygrenzen bleiben erhalten.
Sechs Dokumentationstests, darunter 16 neue Fallkontrollen, bestehen; das
unabhängige Review kontrollierte zusätzlich Unicode, CRLF und Blockgrenzen.
Die Quelle ist über [Hashes und Befehle](documentation-preflight/summary.json)
gebunden. Der rote Ausgangslauf und beide vollständigen Vorabprüfungen liegen
als unveränderte komprimierte Rohlogs im selben Verzeichnis.

Der erste lokale vollständige Vorabcheck bestand die Dokumentationsprüfung,
scheiterte jedoch beim verschachtelten Maven-Aufruf am fehlenden Proxyzugriff.
Mit Weitergabe derselben vorhandenen Maven-Einstellungen und desselben Caches
besteht der unveränderte Prüflauf: 249 Tests erfasst, null Fehler, eine
konfigurationsbedingt ausgelassene Prüfung des erst später erzeugten
Workbench-Bildberichts. Diese spätere gehostete Pflichtprüfung wird dadurch
nicht ersetzt. Der gesamte Produkt-Merge-Gate bleibt erforderlich.

## Frisches SDK-Archiv und isolierte Verbraucher

Die nächste vollständige CI fand eine reale Distributionsabweichung: Der native
Java-Packer enthielt zwei neue numerische SDK-Anleitungen noch nicht, während
der Python-Packer sie bereits mitlieferte. Die native Packliste wurde um genau
diese beiden Dateien ergänzt. Der vorhandene Vergleich scheitert davor für
Release- und Snapshot-Version und besteht danach; die Prüfung bleibt aktiv.

Ein neuer Produzenten-Stage baut sämtliche SDK-Binär-, Source- und
JavaDoc-Artefakte aus dem Quellstand. Für die Verbraucher werden ausschließlich
externe Abhängigkeiten aus dem vorhandenen Cache übernommen; die Projektartefakte
kommen aus dem neu erzeugten Archiv. Der reale Archivvergleich bestätigt
7.691 gleiche Einträge einschließlich Metadaten und Reihenfolge. Die ZIP-Dateien
selbst haben wegen ihrer unterschiedlichen ZIP-Implementierungen verschiedene
Hashes, die im Paritätsbericht erhalten sind.

Alle acht Gradle-Verbraucher bestehen mit je einem leeren Verbraucher-Cache.
Die beiden zusätzlichen Maven-Verbraucher bestehen mit zwei beziehungsweise
25 Tests sowie ihren Build-, Abhängigkeits- und CLI-Prüfungen. Auch der echte
`MavenStudentSdkArchiveTest#qualifyConfiguredArchive` besteht ohne Auslassung.
[Zusammenfassung und Quellenbindung](sdk-archive/summary.json) sowie das
[vollständige lokale Evidenzarchiv](sdk-archive/qualification.zip) enthalten
Befehle, Exitcodes, ursprünglichen Fehler, Paritätsinventar und Verbraucherberichte.
Die beiden geänderten Java-Helfer sind zusätzlich mit Java 25, `-Xlint:all`
und `-Werror` ohne Warnung kompiliert.
