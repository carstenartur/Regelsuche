# Einordnung der früheren Release-Nachbereitung

Der aktuelle [Release-Betrieb](release-operations.md) benötigt keinen
Versions-Folge-PR nach der Veröffentlichung. Apache `release:prepare` erzeugt
Release und nächste SNAPSHOT-Version vorher; beide Commits werden regulär nach
`main` gemergt. Erst anschließend veröffentlicht `release:perform` den
vorbereiteten Tag. Diese Reihenfolge beseitigt das Zeitfenster, in dem ein
fertiges Release neben der vorigen SNAPSHOT-Version auf `main` lag.

## Historischer Befund bei 0.4.0

Release-Lauf [#30](https://github.com/carstenartur/Regelsuche/actions/runs/33980729998)
hatte im ersten Versuch bereits Prüfung, Paketierung, Veröffentlichung und
öffentliche Nachkontrolle abgeschlossen. Erst die damalige Nachbereitung
scheiterte: `git clean -fdx` konnte verschiedene von Docker erzeugte, ignorierte
Ausgabedateien unter `build/` wegen fehlender Rechte nicht entfernen.

Der dokumentierte Fehler war `Permission denied`; die Eigentümer der konkreten
Dateien wurden nicht zusätzlich mit `stat` vermessen. Root-Eigentümerschaft war
deshalb keine eigenständig belegte Diagnose. Der Fehler und seine Nacharbeit
werden in [#514](https://github.com/carstenartur/Regelsuche/issues/514#issuecomment-5554741286)
verfolgt. Die damalige Reparatur verwendete einen separaten Main-Checkout, um
Build-Ausgaben und veröffentlichte Evidenz unberührt zu lassen.

Diese Isolation half gegen den Dateirechtefehler, änderte aber noch nicht die
fehleranfällige Reihenfolge. Der separate `ReleaseFollowUp`-Writer und seine
Workflow-Schritte sind nun entfernt. Die nächste Entwicklungsversion wird von
der regulären Maven-Release-Phase erzeugt, bevor die Veröffentlichung beginnt.

## Verbleibende Isolation

`prepare` arbeitet auf einem eigens vorbereiteten Branch und pusht weder Main
noch einen Release-Tag. `perform` baut in seinem eigenen Tag-Checkout unter
`target/release-checkout`; die optionale SDK-Veröffentlichung verwendet
`target/central-checkout`. Produktdateien und interne Maven-Release-Descriptoren
sind getrennt. Es gibt kein privilegiertes Bereinigen oder Umsetzen von
Dateirechten als Bestandteil des Versionswechsels.

Die Regressionen prüfen die tatsächliche Apache-Commitfolge und verhindern
Veröffentlichung ohne bereits gemergten nächsten SNAPSHOT. Der Ablauf und die
lokalen Testkommandos stehen im [Release-Betrieb](release-operations.md).
