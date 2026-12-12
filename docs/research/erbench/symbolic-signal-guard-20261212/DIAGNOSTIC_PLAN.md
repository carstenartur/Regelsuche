# Getrennter Diagnoseaudit nach der SIGTERM-Korrektur

Dieser Plan wird vor Ausführung des vollständigen Diagnoseaudits festgelegt.
Der ursprüngliche Bestätigungslauf bleibt mit seinem vollständigen
Abschlusssiegel und dem Urteil `NOT_QUALIFIED` erhalten.

## Fragestellung und unveränderliche Eingaben

Erklärt die korrigierte Beendigung von Fork-Kindern einen Teil der ursprünglichen
unbekannten symbolischen Urteile? Geprüft werden **alle 1.181 ursprünglichen
Ausdrucksjobs und alle 1.536 Arm-/Fallzuordnungen**. Auch zuvor erfolgreiche
oder fehlgeschlagene Jobs bleiben enthalten. Es gibt keine Auswahl nach
Ergebnissen, keine neuen Modelle, keine Fits und keine neue numerische
Wettbewerbswertung.

Der neue Treiber liest ausschließlich den abgeschlossenen Originalbestand.
Vorbereitung prüft dessen vollständiges Dateisiegel, die ursprünglichen
Einzelbelege und die vollständige Zuordnung. Der ursprüngliche Quellstand,
Runtime-Freeze, Versuchsplan, erste UNKNOWN-Urteile, Vorhersagevektoren und
Abschlussbericht werden nicht geändert.

## Ausführung

`diagnose_symbolic_guard.py plan ORIGINAL NEU` erstellt ein neues, vom Original
getrenntes Verzeichnis. Ein SHA-256-gebundener Plan hält den Originalabschluss,
die unveränderten Ausdrücke, Matrizen, Autorendateien und Ressourcenlimits sowie
die korrigierten ausführbaren Treiberquellen und die tatsächliche Python-
Laufzeit fest. Der Plan ist vor `run` zu lesen und zu sichern.

`run NEU` führt jeden ursprünglich geplanten Job genau einmal in einer eigenen
Diagnoseumgebung aus. Verwendet werden weiterhin die ursprünglichen zwei CPUs,
höchstens zwei gleichzeitige Worker, 768 MiB Adressraum, 30 Sekunden äußere
Frist, zehn Sekunden Autoren-Recovery und vier Sekunden Identitätsprüfung.
Die unveränderte Autorenimplementierung behält auch ihre internen Zeitlimits.
Der numerische Formelexport entsteht vor der Symbolik und wird separat gesichert.

Eine Fortsetzung mit `--resume` verwendet vollständige Belege unverändert.
Begonnene Jobs ohne vollständigen Beleg bleiben abgebrochen und werden nicht
wiederholt; ausschließlich noch nie gestartete Jobs dürfen laufen. Neue
UNKNOWN-Urteile und alle Prozessausfälle bleiben sichtbar. Ein vorhandener
vollständiger Diagnoseabschluss wird nur geprüft und startet keine Worker.

## Auswertung und Grenzen

Eine vollständige Tabelle ordnet jedem ursprünglichen Job und jeder
Arm-/Fallzuordnung das alte und neue symbolische Urteil zu. Berichtet werden
Statusübergänge, verbliebene UNKNOWN-Urteile, erfolgreiche begrenzte
Autoren-Recovery-Tests und Identitätsdiagnosen. Die alten und neuen Export-
vektoren werden über ihre Inhalts-Hashes verglichen; fehlende Exporte oder
Abweichungen werden vollständig ausgewiesen.

Diese Daten sind eine **nachträgliche Infrastrukturdiagnose auf bereits
vorliegenden Modellen**. Sie ersetzen weder den ursprünglichen Erstlauf noch
dessen Qualifikation, begründen keine neue Einreichungsfreigabe und werden
nicht mit den ursprünglichen Kennzahlen zu einem günstigeren Ergebnis
zusammengesetzt. Ein reguläres `False` des begrenzten Autorenprüfers ist kein
mathematischer Gegenbeweis. Ein erfolgreicher Diagnoseaudit löst außerdem
keine extremen nativen Formelvorhersagen.

Die reine äußere Laufzeitobergrenze der 1.181 Jobs beträgt bei zwei Workern
etwa 4 Stunden 56 Minuten zuzüglich Prozessstart, Dateiprüfung und Auswertung.
Das ist eine Obergrenze, keine Laufzeitprognose.
