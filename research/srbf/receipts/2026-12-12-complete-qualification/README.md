# Vollständige Adapter- und Framework-Qualifikation, 12. Dezember 2026

## Umfang und Ergebnis

Die [vor Ausführung festgelegte Abgrenzung](protocol.json) behandelt die
gesamte unveränderte SRBF-Testsuite als Framework-Qualifikation. Ihre
gespeicherten Fitter-Replays enthalten 348 Fälle zu 290 Problemen aus
88 Katalogen, darunter 25 Fälle zu 22 ERBench-Problemen. Diese Fälle wurden
nicht in Regelsuche übernommen und nicht für Parameterwahl, Solveränderungen
oder einen Leistungsvergleich verwendet. Frühere Benchmarkartefakte und
Testtoleranzen wurden nicht verändert.

Die eigenen Adapterkontrollen bestehen: nach den Exportkorrekturen und der
unabhängigen Prüfung des Testumfangs **130 Python-Tests und 47 Subtests aus
allen acht Testdateien**, erneut der originale Socket-Runner und **32 Java-,
Workflow- und Timeout-Kontrollen** am abschließenden Gatequellstand. Ein
vorangegangener vollständiger schneller Maven-Vertragsblock besteht mit
262 ausgeführten Fällen und einem erwarteten Skip; seine letzte Wiederholung
endet mit Exit 137 und wird nicht als bestanden gewertet. Alle originalen
Upstream-pre-commit-Hooks bestehen. Der vollständige unveränderte
Upstream-Nachlauf besteht bis auf **15 `AF_UNIX`-Laufzeitfehler**;
alle **951 gespeicherten Fitter-Fixture-Prüfungen bestehen**.
Der anschließende [Hosted-Framework-Nachweis](#vollständiger-hosted-framework-nachweis)
ist auf `95ea27347dd378a42e3ffb490cc36ae745f6d678` vollständig grün.
Die früheren lokalen Fehler bleiben als eigene Läufe erhalten. Ein neuer
SDK-/CAVA-Nachweis für den danach korrigierten Produktstand steht weiter aus.
[Maschinenlesbarer Befund](summary.json)

## Die Umgebungsstände bleiben getrennt

| Lauf | Bestanden | Fehlgeschlagen | Skip | XFAIL | Erklärung |
| --- | ---: | ---: | ---: | ---: | --- |
| Ursprüngliches vollständiges `pytest tests` | 2.237 | 75 | 11 | 1 | Historische NumPy-/SciPy-Versionen, fehlende Dokumentationspakete, lokale Socketgrenze. |
| Unveränderte Fixture-Datei mit den vier gespeicherten Paketpins | 936 | 15 | 0 | 0 | Paketgleichheit allein genügt für die strengen numerischen Replays nicht. |
| Unveränderte Fixture-Datei mit zusätzlichem originalem Upstream-Numerikprofil | 951 | 0 | 0 | 0 | Haswell-Kernel und die veröffentlichten NumPy-Dispatchgrenzen reproduzieren die Referenz. |
| Abschließendes vollständiges `pytest tests` | 2.298 | 15 | 10 | 1 | Alle numerischen Replays und die strenge Dokumentationsprüfung bestehen; nur `AF_UNIX` bleibt blockiert. |

Beide vollständigen Aufrufe sammeln jeweils 2.324 Fälle. Der erste endet
nach 807,44 Sekunden, der abschließende nach 753,50 Sekunden. Diese Zeiten
sind Ausführungsprotokoll, kein Geschwindigkeitsvergleich der Solver.
Die installierte Umgebung wurde erst nach Ende des ersten vollständigen
Laufs geändert.

Die Fixture-Metadaten verzeichnen NumPy 2.5.5, SciPy 1.18.1, SimpliPy 0.15.1
und symbolic-data 0.19.0. Der erste Lauf verwendete noch NumPy 2.3.5 und
SciPy 1.17.0. Der [geprüfte Originalworkflow](https://github.com/psaegert/srbf/blob/aa0d6fa6a499eb890166553ade236c5390d72bd1/.github/workflows/pytest.yml)
setzt außerdem `OPENBLAS_CORETYPE=Haswell` und
`NPY_DISABLE_CPU_FEATURES="X86_V4 AVX512_ICL AVX512_SPR"`.
Sein Kommentar erklärt die empfindlichen diskreten Entscheidungen an
der float64-Epsilon-Grenze. NumPy 2.5.5 ohne die zusätzlichen Kernelpins verwendet hier
OpenBLAS 0.3.34.237.2 mit SkylakeX-Dispatch; mit den originalen
Laufzeitpins verschwinden die letzten 15 numerischen Abweichungen.
Es wurde weder eine Toleranz gelockert noch ein Test ausgeschaltet.

Die verbliebenen 15 Fehler stammen aus `test_eval/test_table.py` (zehn),
`test_eval/test_table_robustness.py` (vier) und `test_rekey_table_cache.py`
(einer). Ihre Multiprocessing-Forkserver benötigen `socket(AF_UNIX)`;
dieser Aufruf wird in der lokalen Ausführungsumgebung mit `EPERM`
abgewiesen. Ein unverändert isoliert wiederholter Originaltest bestätigt
dieselbe Grenze. Es wurden weder Socketfunktionen ersetzt noch Startmethoden
oder die Upstream-Tests geändert.

Die zehn verbleibenden Skips betreffen optionale Bingo-, Numba/DSO-,
GPGOMEA-, Operon-, QLattice-, RILS-ROLS- und TiSR-Umgebungen sowie externe
`PAIRSTATS_ROWS`. Das eine XFAIL ist die bereits upstream markierte
Zeitmessung beim Aufbau eines Katalogs. PySR/Julia, fremde neuronale
Solver und Modellgewichte wurden nicht eingerichtet.

## Vollständiger Hosted-Framework-Nachweis

Der ausdrücklich über den Branch `qualification/srbf-full-20261212`
ausgelöste [Lauf 48989243072](https://github.com/carstenartur/Regelsuche/actions/runs/48989243072)
und sein [Qualifikationsjob 150679713138](https://github.com/carstenartur/Regelsuche/actions/runs/48989243072/job/150679713138)
bestehen am veröffentlichten Commit
`95ea27347dd378a42e3ffb490cc36ae745f6d678`, Baum
`2d95f904ca8b9c1b9a646897bd73c0da7d9c7f65`. Die anderen 21 Zweige dieses
gezielten Create-Laufs sind erwartungsgemäß übersprungen; dies ist keine
vollständige Produkt-CI. Die unveränderten Quellen des Frameworks bleiben
an `aa0d6fa6a499eb890166553ade236c5390d72bd1` und die historische
Bitgleichheitskontrolle an `103c0f90b08164c9dd73807b7d13ca43c46b542a` gebunden.

Die unabhängige Prüfung ordnet sämtliche **2.324 unterschiedlichen
Collection-Namen genau einem JUnit-Fall** zu. Alle 88 Originaltestdateien
sind vollständig und ohne Dopplung auf die sechs Kohorten verteilt:

| Kohorte | Dateien | Fälle | Bestanden | Optionale Skips | Erwartetes XFAIL |
| --- | ---: | ---: | ---: | ---: | ---: |
| core | 36 | 466 | 465 | 1 | 0 |
| fixtures | 1 | 951 | 951 | 0 | 0 |
| draws | 1 | 22 | 21 | 0 | 1 |
| eval0 | 17 | 236 | 233 | 3 | 0 |
| eval1 | 17 | 281 | 279 | 2 | 0 |
| eval2 | 16 | 368 | 364 | 4 | 0 |
| **Gesamt** | **88** | **2.324** | **2.313** | **10** | **1** |

Alle Phasen liefern Exit 0; kein Fall scheitert. Die zehn optionalen Skips
und das originale XFAIL entsprechen genau der zuvor geprüften Liste.
Die vier originalen Hooks `trim trailing whitespace`, `fix requirements.txt`,
`flake8` und `mypy` bestehen. Ihre ursprüngliche Warnung zu veralteten
pre-commit-Stufennamen bleibt im [Originalprotokoll](hosted-95ea/original-precommit.log)
erhalten. Der Maven-Fork-Deckel bleibt 600 Sekunden, jede Pytest-Kohorte
hat weiter 480 Sekunden und die JUnit-Methode 540 Sekunden. Dies sind sechs
getrennte Originaltestprozesse, kein erneut behaupteter einzelner
`pytest tests`-Prozess.

Die Hosted-Umgebung unterstützt `AF_UNIX` und verwendet Python 3.12.3,
NumPy 2.5.5, SciPy 1.18.1, SimpliPy 0.15.1, symbolic-data 0.19.0 und
torch 2.15.0+cpu. Beide ursprünglichen Numerikpins bleiben unverändert:
`OPENBLAS_CORETYPE=Haswell` und
`NPY_DISABLE_CPU_FEATURES="X86_V4 AVX512_ICL AVX512_SPR"`.
[Umgebung](hosted-95ea/environment.json), [Originalkommandos](hosted-95ea/commands.json)
und [Gate-/Quellbindung](hosted-95ea/source-bindings.json) halten die konkrete
Ausführung fest. Kein Upstream-Test, keine Toleranz und keine Prozessgrenze
wurden für diesen Erfolg geändert.

Das [Originalartefakt 16624096887](https://github.com/carstenartur/Regelsuche/actions/runs/48989243072/artifacts/16624096887)
hat 159.973 Bytes und SHA-256
`a712c835f59b4f09351a86319cbf72f0ebf8629ccd9b205ff96125045b41b7a9`.
Alle 56 Originalmitglieder wurden einzeln nachgehasht. Die
[Qualifikation](hosted-95ea/qualification.json), der bytegleich übernommene
[unabhängige Review](hosted-95ea/independent-review.json) und die
[Einzeldateibindung](hosted-95ea/retained-manifest.json) verbinden Run, Job,
Artefakt, Quellbaum und Ergebnis. Die [Fallinventur](hosted-95ea/case-inventory.json.gz)
und das [sanitisierte JUnit](hosted-95ea/sanitized-junit.xml.gz) binden jeden
vollständigen Fallnamen über SHA-256; parametrisierte Fixture-Ausdrücke,
Koeffizienten und numerische Mismatch-Werte werden nicht in diese Belege
übernommen. Die Rohdaten bleiben im separaten Originalartefakt; sein
[Mitgliedermanifest](hosted-95ea/artifact-members.json) und der Hash des
separat erhaltenen Joblogs erlauben den Abgleich.

**Geltungsbereich.** Dieser Maven-Einstieg lädt ausschließlich das gepinnte
SRBF-Framework und dessen Testumgebung, keinen Regelsuche-SDK-Klassenpfad.
Der Befund bleibt für diese unveränderte Framework-/Gate-/Paketkombination
verwendbar, wenn ausschließlich unabhängiger SDK- oder Mathematikkerncode
geändert wird. Er qualifiziert dadurch keinen späteren Produktstand.
Die [Produkt-CI 48989249445](https://github.com/carstenartur/Regelsuche/actions/runs/48989249445)
auf demselben `95ea`-Commit scheitert in Gradle, Maven-Produktlauf und
Git-freiem Lauf am unveränderten Log-Integral-SDK-Test; die neue CAVA-Phase
wird nicht erreicht. Die anschließende Produktkorrektur benötigt einen
neuen SDK-/CAVA-Lauf an ihrem eigenen Quellstand. Die älteren 15 lokalen
`AF_UNIX`-Fehler, der ältere CAVA-Nachweis und sämtliche Benchmarkgrenzen
werden durch den grünen Frameworklauf nicht umgedeutet.

## Eigener Adapter und Quellenbindung

Der Baseline-Installer besteht über zwölf Maven-Module. Er kompiliert
Tests unter den bestehenden strengen Compilerregeln; seine eigene
Option `-DskipTests=true` führt sie nicht aus. Anschließend bestehen
111 Python-Tests und 22 Subtests sowie der installierte SDK-Fit und
das originale Socket-Protokoll. Die negative Vorprüfung belegt die
fehlende Python-Freigabe von `dynamic-sparse`; die Korrektur ergänzt
diesen registrierten Provider, ohne das bisherige Fünferportfolio zu ändern.

Die 22 neuen Kontrollen prüfen jeden der sieben Provider über echte
Java-Fits und den SRBF-Worker sowie alle vier CV-Regeln mit einem
kanonischen `INTERACTIVE`-Plan aus `additive-knots,dynamic-sparse`.
Sie prüfen vollständige Kandidatenbestände, Auswahlindex, sieben frische
CV-Suchen und die Grenze gegenüber externen Eingaben und Metadaten.
Sie verwenden ausschließlich konstruierte affine Daten.

Nach den separat geprüften Native-Export-Korrekturen und dem portablen
binary64-Auditfix besteht zunächst eine Matrix aus sechs Dateien mit 118 Tests und
22 Subtests in 45,72 Sekunden sowie erneut der unveränderte Runner.
Der erste erneute vollständige Installer wird beim großen Mathematik-Compile
vom Host mit Exit 137 beendet. Dieser Versuch bleibt erhalten.
Die zwischenzeitliche Matrix verwendet den bereits separat
streng kompilierten Java-Stand des Native-Export-Checks. Alle elf
eingebundenen Java-Produktionsquellbäume wurden gegen dessen Commit
`97a6b1c511cf3508c3b74447dbe42972a5647813` als unverändert bestätigt.
Der damalige Python-Stand ist `ff0e4ba65`; tatsächlicher Klassenpfad und
Python-Quellhashes stehen in [adapter-final-runtime.json](adapter-final-runtime.json).

Nach Ende der großen Fremdsuite besteht der unveränderte Installer auch
auf dem neuen Stand über alle zwölf Module, nun mit begrenztem Maven-Heap
(`-Xmx1024m -XX:MaxMetaspaceSize=256m`). Keine Compiler- oder Testregel wird
geändert. Die echte Installationsprüfung bestätigt Python-Bytes, JAR-Hashes
und einen SDK-Fit. Gegen genau diese frisch installierten Artefakte bestehen
anschließend erneut diese **118 Tests und 22 Subtests in 46,31 Sekunden** sowie
der originale Socket-Runner. Der [installierte endgültige Stand](adapter-installed-runtime.json)
ist durch vollständigen Quellcommit, Quellbaum und Artefaktprüfsummen gebunden.
Das Manifest meldet die beim lokalen In-tree-Install noch offenen
Dokumentationsänderungen ehrlich als `source_dirty=true`; die Produktquellen
entsprechen den gebundenen Native- und Providerkorrekturen.

Die unabhängige Abschlussprüfung findet zwei noch fehlende Testdateien:
`test_export.py` und `test_provider_transport.py`. Der CAVA-Aufruf und die
lokale Abschlussmatrix enthalten jetzt alle acht vorhandenen Testdateien;
eine zusätzliche Inventarkontrolle verhindert weitere Auslassungen. Der
erste vollständige Acht-Dateien-Lauf endet mit 129 bestandenen Fällen,
einem Fehler und 47 bestandenen Subtests: Ein zuvor bestandener konstruierter
Clone-/Diagnose-Fit überschreitet unter hoher lokaler Last seine unveränderte
45-Sekunden-Grenze. Dieser Fehler bleibt erhalten. Der anschließende serielle
Lauf gegen dieselben installierten SDK-Artefakte besteht vollständig mit
**130 Tests und 47 Subtests in 45,19 Sekunden**, ohne Skip und ohne Änderung
der Fitgrenze. [Abschließende Quell- und Aufrufbindung](adapter-complete-runtime.json)

Die anfänglichen neuen Testannahmen waren teilweise zu eng: Der
`bidirectional`-Provider darf weiterhin die gültige kanonische v1 liefern,
und `candidates_dropped` gehört zum Runner statt zum direkten Worker-
Rückgabewert. Die 11 dadurch verursachten ersten Testfehler sind im
Vorbereitungsarchiv erhalten. Korrigiert wurden diese Testannahmen;
der Produktionsvertrag wurde dafür nicht verändert.

## Lokaler Maven-Einstieg und Hosted-Fortsetzung

`4cf550209` und die unabhängig geprüfte Korrektur `d2a8e0b053` ergänzen den bestehenden CAVA-Containerpfad um eine getrennte
Phase mit allen eigenen synthetischen Adapterregressionen. Die beiden
Original-CAVA-Kommandos bleiben unverändert. Der aktuelle Containerlauf
ist lokal mangels Docker nicht ausführbar. Die spätere Produkt-CI auf `95ea`
erreicht ihn wegen des vorherigen SDK-Fehlers nicht; der Nachweis bleibt offen.

`-Psrbf-qualification` prüft und inventarisiert eine separate
Framework-Umgebung, führt originales pre-commit aus, sammelt alle
Originaltestfälle und verteilt deren vollständige Testdateien ohne
Auslassung oder Dopplung auf sechs begrenzte Kohorten. Der normale
600-Sekunden-Deckel jedes Maven-Forks bleibt erhalten. Der abschließende
Gesamtprüfer verlangt den Erfolg aller Kohorten und exakt die 2.324
gesammelten Fallidentitäten, jeweils einmal im JUnit-Ergebnis. Nur die zehn
konkret benannten optionalen Skips und das originale XFAIL sind zulässig.
Ein Fehler einer Kohorte bleibt erhalten, während die
übrigen Kohorten noch ausgeführt werden. Diese Prozessaufteilung ist
offengelegt und wird nicht als derselbe einzelne `pytest tests`-Prozess
bezeichnet.

Die Quellprüfung verlangt außerdem den historischen Git-Blob der originalen
Bitgleichheitskontrolle; ein flacher Checkout darf diesen Test nicht zum Skip
machen. Geerbte Werte von `PYTEST_ADDOPTS`, `PYTEST_PLUGINS` und pre-commit
`SKIP` werden entfernt, damit Umgebungsvariablen weder Tests noch Hooks
auswählen oder auslassen. Der CAVA-Aufruf neutralisiert die beiden
Pytest-Variablen ebenfalls. Die unabhängige Prüfung und ein rein lesender
[Inventarabgleich](gate-inventory-audit.json) bestätigen die exakte Zuordnung
aller 2.324 Originalfälle zu den vorhandenen JUnit-Namen.

Der lokale Maven-Aufruf am ursprünglichen Gate wurde tatsächlich ausgeführt
und endet vor Fits an der expliziten `AF_UNIX`-Vorprüfung. Nach den
Reviewkorrekturen bestehen **32 zugehörige Java-/Workflow-/Timeout-Kontrollen**
am Commit `d2a8e0b053`. Der vollständige schnelle Maven-Vertragsblock besteht
zuvor mit 262 ausgeführten Tests und einem erwarteten Skip, noch vor der
abschließenden Neutralisierung von `SKIP` und den beiden CAVA-Umgebungswerten.
Spätere Wiederholungen enden in der speicherbelasteten lokalen Umgebung mit
Exit 137; der längste protokollierte fehlgeschlagene Fork endet nach rund vier
Minuten, nicht am unveränderten 600-Sekunden-Deckel. Diese Abbrüche beweisen
für sich allein keine bestimmte Hostursache. Die nach Freigabe von Cachekopien
erneut ausgeführten 32 gezielten Kontrollen bestehen in 7,145 Sekunden.
Alle früheren Fehlläufe bleiben mit ihrem tatsächlichen Umfang erhalten.

Der vorhandene CI-Workflow startet die fremde Gesamtsuite nach
`workflow_dispatch` mit `srbf_qualification=true` oder beim Anlegen genau des
Branches `qualification/srbf-full-20261212`. Der Create-Trigger verlangt
ausdrücklich `ref_type=branch`, der Job hat nur lesenden Repositoryzugriff
und checkt die vollständige Upstream-Historie aus. Normale Pushes und Pull
Requests lösen diese Fremdsuite nicht aus. Die normale Produkt-CI erhält
die eigenen Adapterregressionen über den bereits vorhandenen CAVA-Maven-Einstieg.
[Bedienung und Voraussetzungen](../../README.md#vollständige-framework-qualifikation-über-maven)

## Belege

- [summary.json](summary.json): exakte Zählwerte und offene Laufzeitnachweise.
- [source-bindings.json](source-bindings.json): unveränderter Upstream-Commit und -Baum, Quell- und Engine-Hashes.
- [framework-original-environment.json](framework-original-environment.json) und [framework-final-environment.json](framework-final-environment.json): getrennte installierte Umgebungen und numerische Laufzeit.
- [upstream-precommit.log](upstream-precommit.log): alle unveränderten Hooks grün.
- [upstream-original-summary.log](upstream-original-summary.log) und [upstream-final-summary.log](upstream-final-summary.log): vollständige Fehler-/Skiplisten und ursprüngliche Gesamtsummen.
- [adapter-python-final.log](adapter-python-final.log), [adapter-python-final.xml](adapter-python-final.xml) und [worker-protocol-final.json](worker-protocol-final.json): zwischenzeitliche Sechs-Dateien-Matrix und Runner mit dem separat kompilierten Native-Stand.
- [native-installer-bounded.log](native-installer-bounded.log), [installed-sdk-final.json](installed-sdk-final.json), [adapter-python-complete.xml](adapter-python-complete.xml) und [worker-protocol-installed-final.json](worker-protocol-installed-final.json): erfolgreicher abschließender Installer, vollständige Acht-Dateien-Matrix und Runner gegen seine tatsächlichen Artefakte.
- [adapter-python-complete.log](adapter-python-complete.log) und [adapter-python-complete-first.log](adapter-python-complete-first.log): abschließende 130 bestandene Fälle und der erhaltene erste Timeout.
- [all-maven-contracts-reviewed.log](all-maven-contracts-reviewed.log): vollständiger schneller Maven-Vertragsblock nach den Hauptkorrekturen, 262 ausgeführte Fälle und ein erwarteter Skip; letzte Umgebungsneutralisierung folgt danach.
- [qualification-contracts-final.log](qualification-contracts-final.log), [qualification-contracts-final.xml.gz](qualification-contracts-final.xml.gz) und [maven-local-capability.log](maven-local-capability.log): 32 erfolgreiche abschließende Java-Kontrollen und korrekt blockierte lokale Vollqualifikation.
- [resource-attempts.json](resource-attempts.json) und [resource-attempts.zip](resource-attempts.zip): spätere mit Exit 137 beendete Maven-Versuche, unverändert archiviert und ohne daraus einen grünen Gesamtblock abzuleiten.
- [preparation-manifest.json](preparation-manifest.json): frühere Umgebungs- und Testfehler, einschließlich des erhaltenen Vorbereitungsarchivs.

Die komprimierten Upstream-XML-Dateien enthalten Testnamen, Status und
Zählwerte, aber keine Fixture-Ausdrücke, Koeffizienten oder numerischen
Mismatch-Werte. Die vollständigen ursprünglichen lokalen Logs und XML
sind über [raw-local-manifest.json](raw-local-manifest.json) mit SHA-256
gebunden. Sie dienen nur der Fehlerprüfung und werden nicht als neue
Forschungsfälle oder Optimierungsdaten übernommen.
