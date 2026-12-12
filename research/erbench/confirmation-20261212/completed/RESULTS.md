# ERBench-Bestätigung vom 12. Dezember 2026: abgeschlossen, nicht qualifiziert

Der unveränderte erste Bestätigungslauf ist abgeschlossen. Sein Ergebnis lautet
**`NOT_QUALIFIED`**; `entry_authorized` bleibt **`false`**. Die neue Suche erzielt
auf diesem vorab festgelegten öffentlichen Panel erheblich mehr strenge native
Treffer. Das unendliche 99%-Fehlerquantil, unentschiedene symbolische Prüfungen
und Abweichungen zwischen gedruckter Formel und nativer Auswertung verhindern
die vollständige Qualifikation.

Der Lauf endete am 12. Dezember 2026 um 04:37 UTC (05:37 MEZ). Die nachfolgende
unabhängige Prüfung las ausschließlich vorhandene Originaldateien. Sie startete
keinen Fit, keinen Symbolikversuch und keine neue Datengenerierung. Kein
fehlgeschlagener erster Versuch wurde ersetzt.

## Festgelegter Vergleich

| Rolle | Unveränderter Stand |
| --- | --- |
| Historisch eingereichte Referenz | `b5b450ace959abe4892fc4694d846d8ddae694df`, Profil `joint` |
| Kandidat | `d6187057d41058ffcc3994156e245424524ca775`, Profil `translated`, kein Provider |
| Auswahl beider Methoden | `parsimonious().or(best)` |
| Veröffentlichter Ausführungsplan | `f9f8589948951648f0f8e570a748fe63ca38537a` |
| Tatsächlicher ursprünglicher Harness-Commit | `1c975a9b2c1404daeff22e7b7ea2e8766f3a582d` |
| Panel | 256 Familien außerhalb des vorherigen Panels, drei festgelegte Seeds, 768 Ziehungen je Arm |

Der [vor Beobachtungen veröffentlichte Ausführungsplan](https://github.com/carstenartur/Regelsuche/blob/f9f8589948951648f0f8e570a748fe63ca38537a/docs/research/erbench/confirmation-20261212/EXECUTION.md)
fixiert Methoden, Mitgliedschaft, Budgets, Auswahl und Entscheidungsschwellen.
Der neue Bericht ersetzt diesen Plan nicht. Das öffentliche Panel liefert
keinen neuen offiziellen oder geheimen Wettbewerbsscore.

## Native numerische Ergebnisse

Alle 1.536 Fits und alle 1.536 nativen Rekonstruktionen sind erfolgreich
abgeschlossen. Es gibt keine fehlende native Vorhersage. Jeder Treffer muss
an **jedem** externen Punkt eine endliche Vorhersage und
`abs(prediction-target) <= 1e-8 + 1e-6*abs(target)` erfüllen.

| Kennzahl, jeweils alle 768 Ziehungen | Eingereichte Referenz | `translated` |
| --- | ---: | ---: |
| Strenge native Treffer | 161 (20,96 %) | 304 (39,58 %) |
| Mindestens ein treffender Kandidat in der Rangliste | 167 | 324 |
| Ziehungen mit nichtendlichen Vorhersagen | 28 | 24 |
| Einzelne nichtendliche Vorhersagepunkte | 1.898 | 1.675 |
| Extreme Fehler | 47 | 41 |
| Median des skalierten RMSE | 0,00604044 | 0,000112337 |
| 95%-Fehlerquantil | 689.463.315,78 | 26.604.263,78 |
| 99%-Fehlerquantil | unendlich | unendlich |
| Fehlende Vorhersagen / Fit- oder native Prozessausfälle | 0 | 0 |

Der gepaarte Unterschied beträgt **+143 Treffer beziehungsweise +18,6198
Prozentpunkte**, mit 146 Gewinnen und drei Verlusten. Das vorab festgelegte
familienweise Bootstrapintervall beträgt **+14,1927 bis +23,1771 Prozentpunkte**
(95 %, 20.000 Wiederholungen, Seed `2026121299`; alle drei Ziehungen einer
Familie bleiben zusammen). Die Zahl extremer Fälle sinkt netto um sechs:
13 frühere Extremfälle entfallen, **sieben neue entstehen**.

Extreme Fehler bedeuten Nichtendlichkeit oder skalierten RMSE über `1e6`.
Die Skala stammt ausschließlich aus den Trainingszielen. Alle 768 Fälle
bleiben in den Quantilen. Der praktische Gewinn besteht die festgelegte
Schwelle; **unendlich gegen unendlich beim p99 bleibt unentschieden**. Daher
ist bereits `numerical_gates_pass=false`.

## Symbolik und Formelexport: ursprüngliche Fehler bleiben sichtbar

Die 1.536 Arm-/Fall-Zuordnungen teilen 1.181 eindeutige symbolische Jobs.
Alle Jobs besitzen terminale Belege: **842 `ok`, 302 `worker_exit`, 37
`partial`**. Ein terminaler Fehlerbeleg ist kein entschiedenes mathematisches
Urteil. Deshalb kann der Ausführungslauf abgeschlossen sein, während
`symbolic_complete=false` bleibt.

| Kennzahl, jeweils 768 Zuordnungen | Eingereichte Referenz | `translated` |
| --- | ---: | ---: |
| Erfolgreicher begrenzter Autoren-Recovery-Test | 55 | 172 |
| Bestätigte Identität im gemeinsamen Definitionsbereich | 45 | 158 |
| Recovery `UNKNOWN` | 259 | 217 |
| Identitätsurteil `UNKNOWN` | 290 | 238 |
| Strenge Treffer nach Auswertung der exportierten Formel | 162 | 306 |
| Andere strenge Trefferentscheidung als native Auswertung | 1 | 2 |
| Abweichende Maske endlicher/nichtendlicher Werte | 7 | 8 |

Alle Exportvektoren sind vorhanden und konnten unabhängig numerisch
verglichen werden. Diese bereits abgeschlossenen Exportkomponenten bleiben
auch dann erhalten, wenn die anschließende Symbolik scheiterte. Die
Exporttreffer ersetzen keine nativen Treffer.

Die zwei Kandidatenfälle mit abweichender Trefferentscheidung sind
`bcefe9bca08eb723d801fef4` und `f0692a10144ea55d1ccd104a`.
Die vollständigen Listen und die getrennten Unknown-/Statuszählungen stehen
in [summary.json](summary.json) und [completion-review.json](completion-review.json).

Die statisch festgestellte SIGTERM-Vererbung in geforkten Unterprozessen
liefert einen plausiblen Mechanismus für vorzeitige Workerabbrüche. Sie
beweist nicht die Ursache jedes einzelnen Fehlers. Dieser erste Lauf wird
wegen einer späteren Schutzkorrektur weder umgeschrieben noch nachträglich
als erfolgreich gewertet. Ein Recovery-Wert `0` bedeutet außerdem nur,
dass der begrenzte Autorentest nicht erfolgreich war; der interne
Zwei-Sekunden-Timeout des Autors ist darin nicht von anderen negativen
Urteilen zu unterscheiden.

Die unabhängige Prüfung möglicher nichtendlicher ursprünglicher
Autorenzielwerte ist für alle 768 Ziehungen abgeschlossen: auf Trainings-
und externen Matrizen wurden jeweils **null** solche Punkte gefunden.
Dieser Schritt erzeugte keine Ersatzbeobachtungen und veränderte keine Ziele.

## Entscheidung der unveränderten Bedingungen

| Bedingung | Ergebnis |
| --- | --- |
| Praktischer numerischer Zugewinn | bestanden |
| Gesamtheit numerischer Bedingungen | nicht bestanden; p99 unentschieden |
| Vollständige native Vorhersagen | bestanden |
| Entschiedene Kandidaten-Recovery- und Identitätsprüfungen | nicht bestanden |
| Übereinstimmende Kandidaten-Exportentscheidungen | nicht bestanden |
| Übereinstimmende Kandidaten-Endlichkeitsmasken | nicht bestanden |
| Vollständige Diagnose ursprünglicher Autorenzielwerte | bestanden |
| Gesamtqualifikation | **`NOT_QUALIFIED`** |
| Wettbewerbseinreichung durch diesen Bericht freigegeben | **nein** |

## Unabhängige Nachprüfung und Originalnachweise

Die separate Nachprüfung bestätigt sämtliche **28.010** im ursprünglichen
Abschlussbeleg gebundenen Dateien, alle Phasen- und Start-/Abschlussbindungen
sowie alle **24.794** Dateien der ursprünglichen Runtime-Bindung. Keiner
dieser Runtime-Hashes wich ab. Sie rechnet alle 1.536 nativen und 1.536
Exportvektoren nach, prüft 520.546 native Kandidatenzeilen und reproduziert
die Aggregationen und das Bootstrapintervall. Die Originaldateien behielten
Größe und Änderungszeit; es wurde nichts in das ursprüngliche Laufverzeichnis
geschrieben.

Die kompakten Originaltabellen sind als
[native-results.tsv.gz](native-results.tsv.gz),
[symbolic-results.tsv.gz](symbolic-results.tsv.gz) und
[availability.tsv.gz](availability.tsv.gz) erhalten. Der unveränderte
ursprüngliche Abschlussbeleg liegt als [complete.json.gz](complete.json.gz)
vor. [source-results-manifest.json](source-results-manifest.json) bindet
Quellen, Originalbytes und diese komprimierten Kopien. Das getrennte
`archive-receipt.json` bindet das vollständige Abschlussarchiv einschließlich
aller ersten Fehler, Unknown-Belege, Logs und vorhandenen Runtime-Sicherungen.

Das vollständige Archiv führt die bereits gespeicherte Datei
`Regelsuche-Bestaetigung-2026-12-12.zip` als nächste Version fort. Die
vorherige Version 3 endete vor dem Beginn der Symbolik und bleibt historisch
erhalten. Die abschließende Fassung enthält alle 28.012 Originaldateien
(einschließlich Abschlussbeleg und Koordinatorsperrdatei) mit 162.826.966
logischen Bytes. Vollständige Git-Checkouts und die JDK-/Maven-Installation
bleiben wie zuvor außerhalb dieses Archivs; ihre genauen Quellen und Hashes
sind im ursprünglichen Wiederherstellungsplan gebunden. Ein älterer
Zwischenstand autorisiert keine Wiederholung bereits begonnener Versuche.
