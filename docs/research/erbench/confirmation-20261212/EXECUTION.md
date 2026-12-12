# Ausführungsplan für die bereits festgelegte translated-Bestätigung

## Status und unveränderter Versuch

Dieser getrennte Treiber setzt [CONFIRMATION.md](../continuation-20261211/CONFIRMATION.md)
und die bereits veröffentlichte Mitgliedschaft um. Er ändert weder die beiden
Methoden noch Auswahl, Stichprobe, Daten, Fitbudgets oder Entscheidungsschwellen.
Der historische Fünf-Arm-Versuch, seine numerische Wiederherstellung und der
getrennte Symbolaudit bleiben unverändert. Dieses Dokument enthält noch kein
Bestätigungsergebnis und keine Freigabe zur Wettbewerbseinreichung.

Vor neuen Bestätigungsbeobachtungen werden Treiber und Kontrollfälle unabhängig
geprüft, der saubere Quellstand festgeschrieben und sämtliche tatsächlich
ausführbaren Klassen, Abhängigkeiten und Eingaben in einem eigenen Runtime-Beleg
gebunden. Ein Plan oder eine kompilierte Installation ersetzt diesen Beleg nicht.
Der vollständige Vorabstand wird anschließend in PR #1667 veröffentlicht. Erst
ein gesonderter Beleg des Herausgebers, der die veröffentlichten Dateibytes am
konkreten Remote-Commit zurückgelesen hat, öffnet die Vorbereitung. Der lokale
Quell-Freeze und der spätere Publikationscommit bleiben unterscheidbar.

| Rolle | Festgelegte Identität |
| --- | --- |
| Kandidat | `d6187057d41058ffcc3994156e245424524ca775`, Profil `translated`, kein Provider |
| Historische Referenz | `b5b450ace959abe4892fc4694d846d8ddae694df`, Profil `joint` |
| Auswahl beider Methoden | `parsimonious().or(best)` |
| Autorenquelle | `95bf15c27de68c3f170ca6140d2e4a811c60344f` |
| Unkomprimierte Mitgliedschaft SHA256 | `113a2d5aaf8f0732ee8a87c0fb2a23d50d91ca89276f4067de23f6f39f2f6942` |
| Komprimierte Mitgliedschaft SHA256 | `27e895880db24e02a63308eae817ea631cb3f896d72923b3136c4daaa73a4bec` |
| Originalarchiv SHA256 | `125e14fdbd65115f25207f64c1f6d5a3639264dbf0d359675eb45246a9097fe1` |

Die 256 Familien und ihre 768 IDs werden aus der eingefrorenen Mitgliedschaft
gelesen und gegen den ursprünglichen Korpus und das ausgeschlossene erste Panel
geprüft. Es gibt keine erneute Auswahl nach Operatoren, Erfolgen oder Fehlern.
Seeds bleiben `2026121201`, `2026121202`, `2026121203`; die NumPy-Seed-Abbildung
bleibt `(int(family_digest[:8], 16) + seed) % 2**32`.

## Wiederherstellung und ausführbare Quellen

Die unveränderten Autorendateien und das alte Panelmanifest stammen aus dem
erhaltenen Originalarchiv. Ihre Bytes werden gegen `MEMBERS.tsv` und die
ursprüngliche `initial-source-manifest.json` geprüft. Ein Dateibestand ohne
Gitmetadaten wird als verifiziertes Archiv bezeichnet; es werden keine künstlichen
Gitmetadaten erzeugt. Die alte Manifestdatei wird nicht umgeschrieben.

Kandidat und Referenz werden in getrennten unveränderten Git-Checkouts kompiliert.
Der Kandidat verwendet den vorhandenen `AdaptiveErbenchStudy`-Worker am genannten
Produktstand. Die Referenz verwendet den historischen SDK-Stand und die bereits
vorhandene, gesondert gebundene `SubmittedErbenchReplay`-Bridge. Ein aktueller
Worker mit dem Namen `joint` ist kein Ersatz für die historische Methode.

Java 25.0.5.1 und Maven 3.9.16 bleiben die Werkzeuge. Die Python-Version und die
Implementierungsdateien werden vollständig gebunden; die Analysepakete bleiben
NumPy 2.3.5, SciPy 1.17.0, pandas 2.2.3, scikit-learn 1.8.0, SymPy 1.14.0,
tqdm 4.67.1, zss 1.2.0 und six 1.17.0. Fehlende Analysepakete werden isoliert
installiert. Die Runtime-Bindung umfasst außerdem sämtliche tatsächlichen
Classpath-Dateien, Klasseninventare, JDK-Module und JVM-Bibliothek, die gewählten
CPUs, Prozessparameter, Umgebungsvariablen und die Quellstände aller Treiber.
Die geordneten Classpaths und separat kompilierten Bridge-Klassen müssen zum
geprüften Buildbeleg passen. `JAVA_TOOL_OPTIONS`, `JDK_JAVA_OPTIONS`,
`_JAVA_OPTIONS` und `LD_PRELOAD` müssen leer sein. Python wird tatsächlich mit
`PYTHONHASHSEED=0` und deaktivierter Bytecode-Ausgabe gestartet; eine bloße Änderung
der Umgebungsvariablen im bereits laufenden Interpreter genügt nicht.

## Geordnete Phasen und Trennung der Informationen

1. **Vorabkontrollen und Runtime-Freeze.** Nur anonyme konstruierte Kontrollfälle
   prüfen Prozessfehler, Abbruch, ausstehende/fehlerhafte Belege, Wiederaufnahme,
   vollständige Zuordnung und getrennte native/symbolische Urteile. Danach wird
   der überprüfte Runtime-Beleg dauerhaft gesichert, bevor die nächste Phase
   freigegeben wird.
2. **Vorbereitung.** Der unveränderte Autorengenerator erzeugt je Mitglied genau
   einmal 64 Samples pro Dimension, ohne zusätzliches Rauschen und mit Alpha 0,5.
   Trainingsmatrizen erhalten ausschließlich anonyme IDs. Quellformeln, Familien,
   Seeds und externe Matrizen bleiben getrennt im versiegelten Auswertungsbereich.
   Generationfehler bleiben registrierte Fälle; es gibt keinen Ersatzfall.
3. **Fits.** Beide Arme erhalten dieselben Trainingsbytes. Acht Blöcke mit je
   32 Familien werden auf zwei feste logische CPUs verteilt. Die Armreihenfolge
   wechselt zwischen den Blöcken. Pro CPU ist höchstens eine JVM aktiv. Jeder
   öffentliche Fit erhält weiterhin 768 MiB Heap und ein hartes 45-Sekunden-Limit.
   Start und die unveränderte affine Initialisierung werden getrennt erfasst.
4. **Fit-Freeze.** Alle 1.536 Arm-/Fall-Ergebnisse, auch Fehler und Enthaltungen,
   die vollständigen Ranglisten, Auswahlränge, Rohformeln, Trainingsfingerprints,
   portablen Bäume und Diagnosen werden vor jeder externen Auswertung gebunden.
5. **Native Auswertung.** Pro Arm/Fall gilt das bisherige 120-Sekunden-Limit;
   höchstens eine Replay-JVM ist aktiv. Die historische Rekonstruktion prüft
   zunächst auf Trainingsdaten die vollständige eingefrorene Rangliste und alle
   Fingerprints. Die aktuelle Rekonstruktion verwendet gebundene portable Bäume
   beziehungsweise exakt passende Trainings-Replays. Erst danach wird die
   externe Matrix geöffnet. Fehlende oder abweichende Rekonstruktionen bleiben
   fehlend; eine gedruckte Formel ersetzt niemals den nativen Prädiktor.
6. **Numerische Bewertung.** Die gespeicherten nativen Vektoren liefern die
   ursprünglichen strengen Treffer- und Risikokennzahlen. Diese Phase benötigt
   keine symbolische Normalisierung und wird unabhängig von ihr abgeschlossen.
7. **Symbolischer und Exportaudit.** Die ausgewählten eingefrorenen Rohformeln
   werden pro Ziehung in isolierten Prozessen bewertet. Identischer Rohtext darf
   innerhalb dieser Ziehung einen symbolischen Job teilen, nie native Ergebnisse.
   Der unveränderte Autoren-Recovery-Test behält 10 Sekunden, die bestehende
   Identitätsdiagnose 4 Sekunden. Wie im separat geprüften Audit begrenzt ein
   äußerer Supervisor jeden vollständigen Job zusätzlich auf 30 Sekunden und
   768 MiB Adressraum; höchstens zwei Kinder laufen gleichzeitig. Das sind
   ausdrücklich Infrastrukturgrenzen dieses Ausführungstreibers.
   Der tatsächlich vom unveränderten Exportprüfer verwendete Vektor erhält vor
   anschließender Symbolik ein eigenes atomares Abschlusszertifikat. Ein späterer
   Symbolikfehler löscht dieses bereits abgeschlossene numerische Ergebnis nicht.
   Die unabhängige Prüfung ursprünglicher nichtendlicher Autorenvorhersagen auf
   den vorhandenen Trainings- und externen Matrizen folgt danach: dieselbe
   Autorenfunktion und Zählweise wie früher, ebenfalls höchstens 30 Sekunden,
   768 MiB und zwei Prozesse. Dieser diagnostische Schritt erzeugt oder ersetzt
   keine Beobachtungen und verändert keine Ziele.
8. **Abschluss.** Vollständige Mengen und Bindungen werden erneut geprüft, dann
   werden die vorab festgelegten numerischen Grenzen sowie die zusätzlichen
   Vollständigkeits-/Exportbedingungen ausgewertet. Fehlgeschlagene oder
   unentschiedene Bedingungen ergeben keine Einreichungsfreigabe.

## Einmalige Versuche und Wiederaufnahme

Für jeden tatsächlichen Versuch wird vor Beginn ein unveränderlicher Startbeleg
geschrieben. Ein abgeschlossenes Ergebnis wird anschließend atomar gespeichert.
Wiederaufnahme verwendet nur gültige, unveränderte Belege mit derselben
Runtime-, Eingabe-, Modell- und Phasenbindung. Fehlende, beschädigte oder
widersprüchliche Belege werden abgewiesen; vollständige Ergebnisse werden nicht
neu berechnet. Ein nach Unterbrechung verbleibender Startbeleg ohne vollständiges
Ergebnis bleibt ein dokumentierter abgebrochener Versuch und wird nicht erneut
ausgeführt. Noch nie gestartete Fälle dürfen weiterlaufen.

Unveröffentlichte `.pending-*`-Dateien werden nach einem Absturz gesondert unter
`unpublished-atomic-artifacts` aufbewahrt und niemals als Beleg promoviert. Dies
gilt auch für einen temporären Hardlink neben einem bereits gültigen Beleg. Dieser
reine Absturzspeicher gehört nicht zur abschließenden Ergebnismenge; alle gültigen
Ergebnisdateien und Rohdaten werden vollständig gebunden. Teilweise Modellausgaben
werden nach Inhaltshash getrennt archiviert. Ein zweiter Abbruch beim Schreiben
eines Fehlerbelegs kann daher weder Originalbytes überschreiben noch einen neuen
Fit auslösen. Eine exklusive Koordinator-Sperre und Linux-Elternprozesssignale
verhindern parallele Fortsetzungen und verwaiste Worker; der Diagnose-Supervisor
beendet beim Abbruch auch Nachfahren des Autorenprozesses.

Ein erfolgloser öffentlicher Fit wird nicht wiederholt. Der vorab beschriebene
deterministische Trainings-Replay eines **bereits erfolgreich eingefrorenen**
Modells dient ausschließlich dessen nativer Rekonstruktion. Er ist kein zweiter
Versuch, eine bessere Formel auszuwählen. Teilweise native oder symbolische
Ausgaben werden nicht stillschweigend zu vollständigen Ergebnissen befördert.

## Unveränderte Entscheidung und Aussagegrenzen

Strenge native Wiedergewinnung verlangt an jedem externen Punkt eine endliche
Vorhersage und `abs(prediction-target) <= 1e-8 + 1e-6*abs(target)`.
Der skalierte RMSE verwendet ausschließlich die Trainingsskala
`max(1e-12, max(abs(train_y - median(train_y))))`. Nichtendliche und fehlende
Vorhersagen werden konservativ mit unendlichem Fehler geführt, aber getrennt
ausgewiesen. Extreme Fehler bedeuten Nichtendlichkeit oder skalierten RMSE über
`1e6`; Quantile behalten alle 768 Fälle und verwenden den bisherigen nächsten Rang.

Die numerischen Gewinnbedingungen bleiben mindestens fünf Prozentpunkte und
20 Prozent relativer Gewinn sowie ein positiver unterer Rand des familienweisen
95%-Bootstrapintervalls. Alle drei Ziehungen einer Familie werden gemeinsam
resampelt; 20.000 Wiederholungen verwenden Seed `2026121299`. Prozessausfälle,
Nichtendlichkeit und extreme Fehler dürfen sich jeweils um höchstens 0,5
Prozentpunkte verschlechtern. Für p95 und p99 gilt unverändert
`max(1.1 * baseline, baseline + 1e-8)`; unendlich gegen unendlich ist unentschieden.
Der historische Fit-Prozesszähler bleibt separat erhalten. Die vorab präzisierte
Prozessvollständigkeit weist zusätzlich native Prozessfehler und die Vereinigung
beider Ausfallarten aus; jeder dieser Prozesszähler unterliegt derselben
0,5-Prozentpunkte-Grenze. Ein Abbruch mit begonnenem, aber fehlendem Abschlussbeleg
zählt als Prozessfehler. Ein Rückgang anderer NaNs darf zusätzliche native
Prozessabbrüche nicht verdecken.

**Vorab festgelegter Geltungsbereich der Zusatzfreigabe.** Beide Arme werden
vollständig zugeordnet und auditiert. Für jeden erfolgreich eingefrorenen
`translated`-Fit müssen Recovery- und Identitätsprüfung entschieden sein sowie
ein reeller, vollständig vergleichbarer Exportvektor vorliegen. Seine strenge
Trefferentscheidung und seine Endlichkeitsmaske müssen mit dem nativen Vektor
übereinstimmen. Endliche Rundungsunterschiede werden gemessen und getrennt
berichtet; bitweise Gleichheit ist keine Voraussetzung. Ein Kandidaten-UNKNOWN
besteht diese Zusatzbedingung nicht. Historische Export-/Symbolikdefekte der
unveränderlichen Referenz bleiben einschließlich UNKNOWN vollständig sichtbar,
bilden aber allein kein zusätzliches Veto gegen einen korrekt exportierenden
Kandidaten. Fehlgeschlagene Fits besitzen keine ausgewählte Formel: ihre
Symbolik ist ausdrücklich nicht anwendbar, während sie in sämtlichen
ursprünglichen numerischen Nennern und Risikokennzahlen verbleiben. Es werden
keine numerischen Treffer aus symbolischer Identität abgeleitet.

Symbolische Ausfälle bleiben `UNKNOWN`. Insbesondere ist ein vom äußeren
Supervisor oder als Ausnahme erkannter Timeout kein Gegenbeweis. Die interne
Zwei-Sekunden-Prüfung des unveränderten Autorenauswerters kann dagegen regulär
`False` liefern: Recovery 0 heißt nur, dass dieser begrenzte offizielle Test nicht
erfolgreich war. Vollständige Zuordnung ersetzt keine vollständige symbolische
Entscheidung. Übereinstimmende Export-/Native-Trefferentscheidungen belegen keine
bitweise Gleichheit der Vektoren und keine allgemeine Gleichheit ihrer Domänen.

Die öffentliche Bestätigung untersucht 256 vom ersten Panel getrennte Familien
aus dem historischen öffentlichen Korpus; einige wurden in früheren Forschungen
untersucht. Sie ist weder eine geheime Wettbewerbswertung
noch ein Nachweis für unbekannte Familien oder Messrauschen. Es werden keine
geheimen Aufgaben angefordert und keine Ergebnisse eingereicht.

## Ressourcenrahmen

Es gibt 1.536 reguläre Fitversuche. Allein ihre harten 45-Sekunden-Obergrenzen
entsprechen 19,2 CPU-Stunden beziehungsweise 9,6 Stunden bei zwei vollständig
ausgelasteten Workern, zuzüglich Starts und Initialisierung. Native Rekonstruktion
ist mit 1.536 mal 120 Sekunden separat begrenzt; diese 51,2 Stunden sind eine
konservative Obergrenze, keine Laufzeitprognose. Der symbolische Audit hat höchstens
1.536 einzigartige Jobs und höchstens zwei Kinder. Bei Ressourcenunterbrechung
wird ausschließlich nach der oben festgelegten Wiederaufnahmeregel fortgesetzt.
Große Arbeitsdateien liegen außerhalb des nahezu vollen `/workspace`.

## Ausführbare Schnittstelle und Kontrollstatus

Der Treiber ist `scripts/erbench/confirmation.py`. Die einzelnen Befehle erzwingen
die benötigten vorherigen Abschlussbelege und können mit `--resume` fortgesetzt
werden. Nach einem vollständigen Abschluss validiert jeder erneute Phasenaufruf
nur noch den gebundenen Bestand und startet keine Worker.

```text
freeze-source --candidate PATH --historical PATH --source AUTHOR_PATH
  --prior-manifest ORIGINAL_PANEL_MANIFEST --classpath CANDIDATE_CP_FILE
  --submitted-classpath HISTORICAL_CP_FILE --java JAVA_BINARY
  --review INDEPENDENT_REVIEW --build SOURCE_BOUND_BUILD_RECEIPT
  --analysis-deps-manifest RESTORATION_RECEIPT --output RUNTIME_FREEZE
prepare WORK --source-freeze RUNTIME_FREEZE --publication VERIFIED_PUBLICATION
fit WORK
freeze-fits WORK
native WORK
score-native WORK
symbolic WORK
audit-targets WORK
summarize WORK
verify WORK
```

Der Herausgeberbeleg verwendet einen SHA256-Envelope mit Schema
`erbench-translated-confirmation/v1/publication`, Repository
`carstenartur/Regelsuche`, PR `1667`, `verified_remote: true`, dem zurückgelesenen
`published_commit`, `harness_commit`, `runtime_sha256`, dem unveränderten
`code_files`-Inventar aus dem Runtime-Freeze, `runtime_repository_path` und
`verified_at_utc`. Ein solcher Beleg darf erst nach tatsächlichem Publizieren
und Rücklesen erstellt werden; das Setzen eines Feldes ist kein Ersatz dafür.

18 konstruierte Kontrollen prüfen die oben genannten Fehlpfade und Gates.
Der optionale echte Autoren-Kontrollfall verwendet ausschließlich die anonyme
Formel `x_0 + 1` mit fünf ausdrücklich konstruierten Punkten; er öffnet keine
Mitgliedschaftsdaten und ruft keinen Fit auf. Reproduktion:

```bash
PYTHONHASHSEED=0 PYTHONDONTWRITEBYTECODE=1 \
PYTHONPATH=/path/to/analysis-deps \
ERBENCH_CONFIRMATION_AUTHOR_SOURCE=/path/to/verified/author-data \
python -B -m unittest discover -s scripts/erbench -p test_confirmation.py -v
```

Der Vorab-Kontrollstatus ist kein Ergebnis des Bestätigungspanels. Dieses
Dokument wird nach Beginn der Beobachtungserzeugung nicht mehr umgeschrieben;
Laufstatus und spätere Ergebnisse erhalten getrennte Belege.
