# Öffnung des Rechengraphen auf 54 Aufgaben

**0 von 51 Niederlagen aufgeholt.** Die 25 vorher abgewiesenen Übersetzungen lassen sich jetzt alle als vollständige Modelle aufnehmen. Der Suchlauf erhält weder deren Programm noch die Parameter. Die bisherigen Vorhersagen des Standardmenüs aus #1870 sind auf allen 1.216 Prüfpunkten bitgleich. Die erweiterte Auswahl aus #1871 verliert bei poisons an Genauigkeit.

[54 Einzelvergleiche](limits.csv) · [41 Importe](replay.csv) · [Archivdiagnose](cases.csv) · [Auswahlentscheidungen](validation.csv) · [Ausgangsversuch](../diagnosis41/README.md)

## Gleiche Obergrenze, getrennte Versuche

Ein Kern, 45 Prozess-CPU-Sekunden pro Verfahren und Tabelle. Je Java-Suchprozess 710 MiB maximaler Heap, Serial GC und Messung über wait4 einschließlich Start und Export. Aus dem Plan von #1871 entfällt die explizite Vorgabe limit 8192. Die alten Vergleichswerte und das von #1870 gelernte Menü bleiben unverändert. Alle 54 Tabellen und die Gruppeneinteilung sind dieselben. Prüfeingaben mit identischem Merkmalsvektor kommen im Training nicht vor. Das ist eine Nachmessung auf bekannten Aufgaben, keine neue Blindstudie.

| Auswertung | Bisher | Jetzt |
|---|---:|---:|
| Zugelassene Referenzprogramme | 16 von 41 | 41 von 41 |
| Siege / gleich / Niederlagen des Standardmenüs | 1 / 3 / 50 | 1 / 3 / 50 |
| Siege / gleich / Niederlagen der erweiterten Auswahl | 2 / 1 / 51 | 2 / 1 / 51 |
| Median des normierten Fehlers der erweiterten Auswahl | 0,66537 | 0,66909 |
| Nachträglich bestes Archiv unter den 41 Problemfällen | 29 / 1 / 11 | 29 / 1 / 11 |

Der Fehler ist RMSE geteilt durch die Standardabweichung der Trainingszielwerte. Ein Abstand von höchstens 1e-8 gilt als Gleichstand. Die Referenz ist je Aufgabe die nachträglich beste der festen Vergleichsmethoden. Gegen CatBoost allein gewinnt die erweiterte Auswahl 26-mal und verliert 28-mal.

1. **Referenzprüfung.** GraphProbe entfernt ausschließlich das frühere explizite Limit aus den übersetzten Programmen. Der normale Parser, Sprachfilter, Intervalltest und das Archiv verarbeiten die vollständigen Formeln. Maximal 18,66 CPU-Sekunden in einer warmen JVM mit 288 MiB Heap, separat vom Wettbewerb. Die Abweichungen zur ursprünglichen Bibliothek entsprechen genau dem bisherigen Diagnoselauf. Für XGBoost bleiben bis zu 7,87e-5 Trainingsstandardabweichungen. Der größte Graph wool hat 362.095 ausgeschriebene und 241.349 direkte Operationen. Die kumulierten Allokationen von rund 2,32 GB umfassen wieder freigegebenen Speicher. Die Heapspalte ist eine Momentaufnahme nach der Prüfung.
2. **Archiv.** ArchiveProbe hat 37 kooperative Sekunden je Aufgabe, gemessen maximal 30,535 Prozess-CPU-Sekunden. 24.722 Einträge auf 54 Tabellen, fünf ohne durchgängig endliche Vorhersage auf den äußeren Prüfpunkten. Auf den 41 Fällen sind alle 18.329 Einträge endlich. Ein nachträgliches Minimum auf den Prüfwerten würde auf allen Tabellen 42-mal gewinnen, einmal gleichziehen und elfmal verlieren. Diese Auswahl ist beim Einsatz unbekannt.
3. **Vorhersage.** ValidationProbe vergleicht das Menü mit durchgängig verfügbaren Stufennamen auf drei inneren Falten. Einschließlich der Anpassung auf allen Trainingswerten gelten vier kooperative Suchfristen zu je 8,5 Sekunden. Gemessen maximal 34,852 Prozess-CPU-Sekunden. Keine der 51 Niederlagen gegenüber #1871 ändert sich in einen Sieg oder Gleichstand. Angell und Orthodont gewinnen wie zuvor, heptathlon bleibt gleich. Bei den 41 ursprünglich ausgewählten Problemfällen bleibt es bei einem Sieg und 40 Niederlagen.

## Einzige geänderte Auswahl

Bei poisons stehen 36 Trainingszeilen und zwölf Prüfzeilen zur Verfügung. Vier Eingaben ergeben bis Grad vier 69 und bis Grad fünf 125 nichtkonstante Monome. Die frühere Schranke von 100 Termen in TermSearch verhinderte den gemeinsamen Fit fünften Grades im Zweig power/all. Jetzt sinkt die innere Fehlerquadratsumme von 1,829599 auf 1,821511. Die Auswahl wechselt von power/all4 zu power/all5. Außen steigt der normierte Fehler von 0,67560 auf 0,92013. LightGBM erreicht 0,25956. Der Archivkandidat symbolic/ordinary erreicht außen 0,21586, hatte innen aber 2,83336 Fehlerquadratsumme. Die Prüfwerte wurden nicht zur Änderung der Auswahl verwendet.

## Acht Maßnahmen und verbleibende Grenzen

| Bereich | Geprüfter Stand |
|---|---|
| Zulassung | Keine pauschale Schranke für Anzahl der let-Zeilen, Zeilenlänge, ausgeschriebene Größe oder Tiefe beim üblichen Graphimport. Ein ausdrücklich gesetztes limit bleibt wirksam. |
| Wiederverwendung | Gemeinsame Teilgraphen werden nach Identität besucht und anhand flacher Slots zusammengeführt. |
| Iteration | Graphübersetzung, Auswertung, Bereichsprüfung, Sprachfilter, Partitionsausgabe und Bearbeitung der Regionen laufen ohne rekursive Baumexpansion. Der allgemeine Parser für einzelne verschachtelte Terme bleibt rekursiv. Tiefe Programme sollten let verwenden. |
| Ressourcen | SearchResources.within(bytes, action) begrenzt die kumulierten Java-Allokationen des aufrufenden Threads kooperativ. Die CPU-Frist bleibt unabhängig. Das ist kein harter Prozessspeicherschutz. |
| Komplexität | Bei exakt gleichem RMSE entscheidet die kleinere ausgeschriebene Formel. simplestWithinAbsolute erlaubt explizit einen Fehlerabstand. long wird bei Bedarf durch BigInteger ergänzt. Größenbeschränkte Altschnittstellen behalten ihren Wertebereich. |
| Fachliche Vorgaben | allow, withOperators, FormulaLanguage und withOperationLimit sind explizite Vorgaben. Die Datensatzauswahl schaltet keine Operatoren frei. Für ERBench ist die dortige Operatorliste vom Aufrufer zu setzen. |
| Diagnose | SearchTrace.usage(event.step()) enthält Prozess-CPU, Thread-Allokation, Heapbelegung und Allokationsbudget zu jedem protokollierten Ereignis, einschließlich Ablehnungen. Ein nicht verfügbarer Messwert ist −1. Die Spur ist optional. |
| Weitere Filter | scan.py inventarisiert mögliche Grenzen in allen 338 Java-Dateien des scientific-Pakets. Der Scan findet auch unkritische Zahlen und kann dynamische Grenzen übersehen. Der Rohbefund ist kein Beweis vollständiger Abdeckung. |

Die Diagnose reicht bis zu den protokollierten Entscheidungen. Vorher verworfene interne Entwürfe einzelner Spezialgeneratoren haben nicht durchgängig eine eigene Ereigniskennung. Weiterhin gelten lokale Suchbudgets und Modellfamilien. Insbesondere begrenzen ADAPTIVE und REFIT aktive Terme, COMBINE und EXPAND verwenden den Rang der Daten und Gradpläne, POLYNOMIAL geht bis Grad fünf. STRUCTURE und LEARNED besitzen eigene Vorschlagslogik. SYMBOLIC nutzt Stichproben und konfigurierbare Kandidatenbudgets. PARTITION kann bis zur Zahl der Zeilen wachsen. SHARE, MERGE, LOCAL und REWRITE prüfen die bekannten Werte, ABSTRACT prüft den Graphen nach dem Wiedereinlesen. TRANSFER verwendet weiterhin die eingefrorenen fünf Familien. Separate Spezialpfade wie RefinementArchive, CompositeConstants und SymbolicRefinement besitzen zusätzliche lokale Filter. Eine pauschale Entfernung aller Schranken in sämtlichen Rechenverfahren des Projekts wäre durch diesen Versuch nicht gedeckt.

## Wiederholung

[reproduce.sh](reproduce.sh) aus einem leeren Ausgabeordner starten. PRIOR zeigt auf die entpackten Nachweise zu #1871, CP auf die absoluten Klassenpfade des aktuellen Standes. FIRST_CPU benennt einen verfügbaren Kern. Die Originalmessung nutzte zwei getrennte Einzelkernprozesse pro Sucharm und eine eigene Referenzprüfung. [Umgebung](../series59/versions.md) wie zuvor. Der Generator der Referenzprogramme steht in [diagnosis41](../diagnosis41/export.py). Zeitbegrenzte Suchpfade können abweichen. Die Vergleichsskripte brechen bei fehlenden Läufen, Budgetüberschreitungen oder abweichender Referenzwiedergabe ab.
