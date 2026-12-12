# Fortsetzung des abgebrochenen ERBench-Audits

## Zweck und Geltungsbereich

Dieser getrennte Audit wertet die bereits festgelegten Formeln aller fünf Arme
des öffentlichen Vorqualifikationspanels aus. Er erzeugt keine Trainingsdaten,
passt keine Modelle an und verändert keine alte Wertung. Die numerische
Wiederherstellung und deren No-go-Entscheidung für den bidirektionalen Provider
bleiben unverändert. Der vorab festgelegte Ablauf steht in [PROTOCOL.md](PROTOCOL.md).

**Ausführungsstand:** Alle 1.252 unterschiedlichen Formelauswertungen und alle
3.840 Arm-/Ziehungs-Zuordnungen sind abgeschlossen und einzeln belegt. Offene
Teilurteile bleiben ausdrücklich unbekannt. Weder dieser Audit noch die
vorbereitete Bestätigungsstichprobe autorisiert eine Einreichung.

## Ergebnis des getrennten Audits

Alle Zahlen beziehen sich auf je 768 geplante Ziehungen. Die Identitätsdiagnose
und die offizielle Recovery-Kennzahl sind unten hinsichtlich ihrer Grenzen
erläutert. Das kumulative Profil `translated` umfasst mehrere frühere
Sucherweiterungen; sein Unterschied zum eingereichten Stand ist dem gesamten
Profil zuzuordnen.

| Arm | Offizieller Recovery-Test erfolgreich | Identität auf gemeinsamem Definitionsbereich | Recovery unbekannt | Identität unbekannt | Export numerisch erfolgreich | Export unbekannt |
|---|---:|---:|---:|---:|---:|---:|
| `submitted-joint` | 23 | 20 | 1 | 87 | 132 | 0 |
| `joint` | 23 | 20 | 1 | 91 | 134 | 0 |
| `translated` | 152 | 141 | 3 | 69 | 293 | 1 |
| `forward` | 152 | 141 | 3 | 69 | 293 | 1 |
| `bidirectional` | 152 | 141 | 2 | 69 | 294 | 1 |

Bei allen **3.835 verfügbaren und vergleichbaren Paaren** stimmt die numerische
Export-Trefferentscheidung mit der vorhandenen nativen Entscheidung überein.
Die arithmetischen Fehlermasken müssen deshalb nicht übereinstimmen, wie die
gesonderte Untersuchung der Exp-Schutzregeln zeigt. Bitgleiche Vektoren werden
nicht behauptet. Der zusätzliche Exporttreffer von `translated` gegenüber seinen
292 historischen nativen Treffern betrifft `syneq_595`, Seed `2026121102`, ID
`ead4bfe6dd6c821f7beb1021`: Dort fehlt der ursprüngliche native Vektor.
Die neue Exportprüfung ergänzt eine Diagnose und ersetzt den fehlenden
historischen Wert nicht. Bei `forward` fehlt ein anderer nativer Vektor;
auch dieser wird nicht nachträglich ersetzt.

Ein gemeinsamer Job für `syneq_4879`, Seed `2026121102`, ID
`ecc7cbbb29cb4bde766289c7`, endet während der Identitätsdiagnose mit
`MemoryError` und anschließendem `TimeoutError` bei der Fehlerbehandlung
(Exit 1). Er betrifft dieselbe Rohformel von `translated`, `forward` und
`bidirectional`. Mangels vollständig zurückgegebenem Beleg bleiben dessen
Recovery-, Identitäts- und Exporturteile unbekannt. Andere Ausnahmebelege
enthalten eine leere interne Autoren-Prozesswarteschlange; deren nicht
gespeicherte Ursache wird nicht erfunden. Die übrigen offenen
Identitätsdiagnosen sind überwiegend Zeitüberschreitungen. Die Fälle wurden
nicht erneut ausgeführt und nicht als negative Gleichheitsbeweise gewertet.

Insgesamt sind **1.138 Jobs vollständig ausgewertet, 113 teilweise ausgewertet
und ein Job mit Prozessfehler belegt**. `symbolic_complete=false` und
`export_complete=false` bleiben deshalb ausdrücklich erhalten. Die
[maschinenlesbare Zusammenfassung](results-summary.json) und der
[Ausführungsnachweis](execution.json) binden die Ergebnisdateien. Das getrennte
Ergebnisarchiv `Regelsuche-Symbolaudit-2026-12-11.zip` enthält alle Einzelbelege,
Zuordnungen und vollständigen Fehlerdiagnosen.

Ein identischer `--resume`-Aufruf nach Abschluss dauerte rund 1,4 Sekunden.
Alle 1.257 Belegdateien, einschließlich der 1.252 Checkpoints, blieben in Namen,
Größe, SHA-256 und Änderungszeit unverändert. Die ausgegebene Zusammenfassung
ist identisch; es wurde kein Worker erneut benötigt. Der
[Wiederaufnahmebeleg](resume-proof.json) dokumentiert den genauen Aufruf.

## Gesicherte historische Grundlage

Die Eingaben stammen aus `erbench-prequalification-20261211-audit.tar.gz`
(234.910.800 Byte; SHA-256
`125e14fdbd65115f25207f64c1f6d5a3639264dbf0d359675eb45246a9097fe1`).
13.711 ausgewählte wiederhergestellte Mitglieder wurden gegen das vollständige
Archivverzeichnis geprüft; dabei gab es keine Abweichung. Insbesondere wurden
native Vorhersagen, ausgewählte Rohformeln, ursprüngliche Auswertungsmatrizen
und unveränderte Autorenquellen erhalten.

| Arm | Strenge native Treffer / 768 | Beobachtete nichtendliche Fälle | Fehlende native Vorhersagen | Extreme Fälle einschließlich nichtendlicher und fehlender Werte |
|---|---:|---:|---:|---:|
| Eingereichter Stand, `joint` | 132 | 31 | 0 | 58 |
| Damaliger aktueller Stand, `joint` | 134 | 27 | 0 | 50 |
| `translated` | 292 | 24 | 1 | 45 |
| `forward` | 293 | 24 | 1 | 44 |
| `bidirectional` | 294 | 23 | 0 | 43 |

Alle fünf Arme besitzen im historischen Panel ein unendliches p99 des skalierten
Fehlers. Der Zugewinn des bidirektionalen Providers gegenüber `translated`
beträgt zwei Fälle (0,2604 Prozentpunkte), davon einer bei fehlendem nativem
Vergleichsvektor. Sein familienweises 95%-Bootstrapintervall reicht von
0 bis 0,6510 Prozentpunkten. Die vorher festgelegte Qualifikation wurde nicht
bestanden. Das ist getrennt von dem größeren historischen Unterschied zwischen
`translated` und dem eingereichten Stand zu beurteilen.

Diese Zahlen betreffen öffentliche, teilweise bereits früher untersuchte
Formelfamilien. Sie sind keine neue geheime Wettbewerbswertung und kein
Nachweis einer Ranglistenposition.

## Ursachenprüfung der historischen Extremfälle

Die [gesonderte Risikodiagnose](risk-diagnosis/REPORT.md) prüft 1.535 vorhandene
native Vorhersagevektoren der beiden Arme `submitted-joint` und `translated`.
Alle 1.480 vollständig endlichen Vektoren reproduzieren ihre gespeicherten
skalierten Fehler exakt. `translated` hat 24 beobachtet nichtendliche Fälle,
20 vollständig endliche Extremfälle und eine fehlende Ausgabe. Die fehlende
Ausgabe wird nicht als beobachtete arithmetische Fehlfunktion ausgegeben.

Die fünf neu hinzugekommenen beobachteten Extremfälle liegen an externen
OEIS-Eingaben mit `x_0=0`, während die Trainingswerte positiv waren. Logarithmen
und Nennernullstellen sind dort unmittelbar nachgewiesen. Weitere Fälle zeigen
negative Wurzelargumente, nichtganzzahlige Potenzen negativer Basen oder
Exp-Überlauf. Sehr große endliche Fehler sind davon verschieden: Ein gemessener
Term bleibt im Training betragsmäßig unter drei und wächst außerhalb auf etwa
`6.6e210`. Diese Vektoren beweisen noch nicht, welche Änderung der Anpassung oder
Auswahl einen zukünftigen Vorteil liefert.

Bei elf Fällen erklären native Schutzprädikate zusätzliche Abweichungen zur
wörtlichen Ausdrucksauswertung. Der eingefrorene Exp-Modellpfad verwirft auch
Unterlauf auf null und nichtendliche innere Vorhersagen. Seine Schutzmasken
stimmen in allen elf Fällen mit den gespeicherten nativen Fehlerpositionen
überein. Für einen `residual_recalibration`-Fall fehlt jedoch der ursprüngliche
Closure-Trace; dort bleibt die Erklärung ausdrücklich quellengestützt.
Diese Domänen-, Schutz- und Extrapolationsbefunde sind kein Nachweis impulsartiger
Messausreißer und begründen keine nachträgliche Filterung der historischen Daten.

Die lesbaren Diagnoseskripte, vollständigen Fallbelege, ursprünglichen
Quellenbindungen und eine bytegeprüfte Kopie der maßgeblichen historischen
Schutzregel sind unter `risk-diagnosis/` erhalten. Das komprimierte
`evidence.zip` wird mit `DELIVERABLES.json` und `archive.json` geprüft. Es enthält
keinen neuen Suchlauf. Die ergänzende unabhängige Prüfung reproduzierte
Zählungen, Operationskategorien und Schutzmasken.

## Bedeutung der symbolischen Urteile

Der unveränderte Autorenauswerter stammt aus
`EquationDiscovery/Equation_Recovery_Benchmark` bei
`95bf15c27de68c3f170ca6140d2e4a811c60344f`. Seine Recovery-Kennzahl erkennt auch
konstante Verschiebung oder Skalierung an. Sie ist deshalb keine strenge
Gleichheitsprüfung. Die ergänzende Identitätsdiagnose ist davon getrennt und
bezieht sich auf den gemeinsamen Definitionsbereich.

Eine bei der Quellprüfung ausdrücklich festgestellte Grenze bleibt sichtbar:
`src/utils.py::is_const_symbolic` verwendet intern einen Prozess mit zwei Sekunden
Wartezeit und liefert bei dessen Zeitüberschreitung `False`. Der hier unverändert
verwendete offizielle Recovery-Test kann diesen Wert nicht nachträglich von
einem anderen nicht erfolgreichen internen Test unterscheiden. **Ein offizieller
Recovery-Wert 0 bedeutet daher nur, dass dieser begrenzte Test die Formel nicht
wiedererkannt hat; er ist kein Beweis der Ungleichheit.** Aus den gespeicherten
Belegen lässt sich die Anzahl solcher internen Autorenauswerter-Zeitlimits nicht
rekonstruieren. Laufzeiten werden dafür nicht als Ersatzbeweis verwendet.

Ausnahmen und Zeitüberschreitungen, die die zusätzliche Infrastruktur tatsächlich
beobachtet, bleiben dagegen ausdrücklich `UNKNOWN`: zehn Sekunden für den äußeren
Recovery-Aufruf, vier Sekunden für die ergänzende Identitätsdiagnose und dreißig
Sekunden für einen vollständigen isolierten Kindprozess. Ebenso bleiben
Prozessabstürze, unlesbare Ergebnisse und fehlende Eingaben unbekannt. Die
unveränderte Autorenmetrik wird nicht durch eine günstigere eigene ersetzt.

## Wiederaufnahme und Prüfungen

Jede eindeutige Rohformel innerhalb derselben Ziehung wird in einem eigenen
Prozess geprüft. Die 3.840 Arm-/Ziehungs-Zuordnungen benötigen 1.252 verschiedene
Auswertungen. Native Ergebnisse verschiedener Arme werden nicht geteilt.
Belege werden atomar geschrieben und sind an alle Eingaben, Quellen, verwendete
Paketimplementierungen und Einstellungen gebunden. Auch gescheiterte gespeicherte
Prüfungen werden bei Wiederaufnahme nicht noch einmal versucht.

14 automatisierte Prüfungen bestanden, darunter Prozessabsturz, hängende
Auswertung, beschädigte und unvollständige Belege, veränderte Eingaben sowie
korrekte Trennung bekannter und unbekannter Teilurteile. Ein zusätzlicher
konstruierter Funktionstest verwendete den tatsächlichen gepinnten
Autorenauswerter. Diese Infrastrukturprüfungen sind keine neue Messung der
Suchqualität.

```bash
python -m unittest discover -s scripts/erbench -p test_isolated_score.py
```

`scripts/erbench/isolated_score.py --help` beschreibt die fünf erforderlichen
`--models ARM=TSV`-Eingaben sowie die getrennten Quell-, Auswertungs- und
Ausgabeverzeichnisse. Eine Wiederaufnahme benötigt dieselben Dateien, Pfade,
Einstellungen und Laufzeitimplementierungen und zusätzlich `--resume`.
`native-results.tsv` wird bytegleich übernommen. Gleiche native und exportierte
Trefferentscheidungen belegen keine bitgleichen Vorhersagevektoren.

## Vorbereitete Bestätigungsstichprobe

[CONFIRMATION.md](CONFIRMATION.md) legt Kandidat, Vergleich und Entscheidungsregeln
für `translated` ohne Provider fest. `freeze_confirmation.py` bindet die
Mitgliedschaft, ohne Beobachtungen zu erzeugen oder Modelle anzupassen.
Von 1.065 öffentlichen syntaktischen Holdout-Familien werden die bisherigen
256 ausgeschlossen. Aus den übrigen 809 werden 256 deterministisch gewählt;
drei neue Seeds ergeben 768 Fälle. Eine unabhängige Prüfung reproduzierte alle
IDs, Reihenfolgen, Repräsentanten und Hashes exakt. Die Überschneidung mit dem
vorherigen Panel beträgt null Familien.

`confirmation-membership.json.gz` enthält die vollständige Mitgliedschaft,
`confirmation-summary.json` die lesbare Zusammenfassung. Die beiden Dateien
markieren Beobachtungserzeugung, Fits, endgültige Laufzeitbindung und
Einreichungsfreigabe ausdrücklich als noch nicht erfolgt. Syntaktische Trennung
von diesem früheren Panel bedeutet weder algebraische Unabhängigkeit aller
Formeln noch Unbekanntheit gegenüber sämtlicher früherer Forschung.
