# Gemeinsame generische Integration vom 10. Dezember 2026

## Geprüfter Quellbaum

Der wiederaufgenommene Regelsuche-Referenzbaum vereinigt die getrennten
Barrett-, Transport-, Binärkörper-, Programm- und rationalen Discovery-Slices
mit den bereits integrierten Potenz-/Scratch-Kernen und dem Scalar-Slice.
Beide ServiceLoader-Einträge und sämtliche strikten Compiler-Includes bleiben
erhalten. Der neuere Workbench-Fix aus `main` wurde nicht durch ältere
Referenzdateien überschrieben.

| Nachweis | Gemessener lokaler Commit | Identischer gehosteter Quellbaum |
| --- | --- | --- |
| Gemeinsame Quellenprüfung | `36e8c5e37be94e932337c4600e4a96ae42ed33f4` | [4a53e21b](https://github.com/carstenartur/Regelsuche/tree/4a53e21b01baefb731520eb129b061e217e84108), Tree `b0739bcb2eab118ee5ec3699e29f0cd69eb9fe25` |
| Getrenntes Computation-SDK-Archiv | `8e7ddaae88115f1a831aaa1967d842030c648d0b` | [469f0064](https://github.com/carstenartur/Regelsuche/tree/469f0064af4f8dbe30acfca3b7a5dbea9c0b6691), Tree `c442a34f3b4744068a36eac979be792bf7234342` |

Die Veröffentlichung überträgt die Git-Bäume unverändert; die gehosteten
Commitobjekte haben eine andere Veröffentlichungs- und Elternidentität.
Die gemessenen lokalen Commit-IDs in den Quittungen wurden nicht nachträglich
umbenannt. Die Root-Tree-IDs wurden nach dem Übertragen exakt verglichen.

## Tatsächlich ausgeführter gemeinsamer Gate

Temurin 25.0.5+8 und Maven 3.9.16 bauten **21 Reactor-Module**. Die zehn
ausgewählten Klassen enthalten **50 Tests, keine Fehler und keine Skips**.
Der Lauf prüft allgemeine und rationale Programmpläne, den registrierten
Computation-Provider, gemeinsame Transport-/Trace-Budgets, CLI und die
authentifizierte Web-Route. Die normale Auswahl lädt beide Provider aus den
tatsächlichen ServiceLoader-Ressourcen.

Die [maschinelle Quittung](verification.json) bindet den Quellbaum,
Prüfaufruf und die SHA-256-Werte. [Maven-Log](maven.log.gz) und
[vollständige Surefire-XML-Berichte](surefire-reports.json.gz) sind erhalten.
Die XML-Dateien liegen im komprimierten JSON jeweils mit Originalpfad,
Klassenname, Zählwerten und unverändertem XML-Inhalt vor.

Der Offline-Aufruf setzt bereits verfügbare externe Maven-Abhängigkeiten
voraus. Er installiert keine Projekt-JARs in einen fremden qualifizierten
Sandbox-Cache. Der genaue `-Dtest`-Selektor steht in der Quittung. Das äußere
Zeitlimit betrug 900 Sekunden; der erfolgreiche Maven-Lauf dauerte 64 Sekunden.

## Getrennte Belege und Grenzen

Die [isolierte Archivqualifikation](../../../examples/external-consumers/java-computation-discovery-java25/QUALIFICATION-8e7ddaae.json)
gehört zum zweiten Quellbaum der Tabelle. Sie umfasst den sauberen Bau der
13 öffentlichen SDK-Module, 7.109 byte- und metadatengleiche ZIP-Mitglieder
bei Java-/Python-Erzeugung sowie drei kalte Maven-Verbraucher mit 2/25/1
erfolgreichen Tests. Ein neues SDK-Archiv aus dem später vereinigten Baum
wurde in diesem Integrationslauf nicht erzeugt.

Die Quellenprüfung ist kein vollständiger Regelsuche-Testlauf, keine native
Sandbox-UI-Ausführung und keine Laufzeitmessung. Sie ersetzt nicht die
Pflichtprüfungen der einzelnen Review-Slices. Modellkosten, mathematischer
Beleg und Java-Quellzulassung behalten ihre getrennten Voraussetzungen;
Discovery-Zertifikate erteilen keine automatische Java-Rewrite-Berechtigung.

Die [Transferübersicht](../../../docs/research/bouncy-castle-generic-implementation.md)
ordnet ältere vollständige Consumer-Messungen und die gesonderte
Sandbox-Wiederholung einschließlich ihres erhaltenen Timeout-Fehlers ein.
