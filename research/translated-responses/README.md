# Nichtlineare Antworten mit unbekanntem Ausgangsoffset

Die optionale Suche `withTranslatedResponses()` ergänzt zwei allgemeine Familien:

\[
y=a+s\sqrt{b_0+\sum_j b_jx_j},\qquad
 y=a+s\exp(b_0+\sum_j b_jx_j),\quad s\in\{-1,+1\}.
\]

Alle Koeffizienten und der Ausgangsoffset werden ausschließlich aus den
Anpassungszeilen bestimmt. Bis zu acht Eingabespalten sind möglich. Die
bestehenden Modelle, beide Validierungsanteile und die Auswahl bleiben erhalten.
Der mathematische Code liegt im wiederverwendbaren Kern. Das bestehende
`RegelsucheDiscovery.discoverEquationsWithOptions` nimmt die Option entgegen.
Die SDK-Kommandozeile bietet `--profile translated` auf der Basis von `shared`
sowie `--profile recovered` für die Kombination mit diskreter
[Koeffizientenrekonstruktion](../symbolic-coefficients/README.md).
Die bisherigen Profile und der Standard bleiben unverändert.

## Warum diese Erweiterung?

Die vorherigen Suchstufen konnten viele innere Verschiebungen und Kombinationen
finden. Eine Inversion der Antwort ohne unbekannten Ausgangsoffset kann jedoch
an bereits einfachen Funktionen scheitern: `log(y)` ist bei
`y=a+exp(b0+sum bj*xj)` für `a≠0` keine affine Funktion der Eingaben.
Ein größerer Suchhaushalt für bereits vorhandene Strukturen behebt diese
fehlende Parametrisierung nicht.

Die Wurzelvariante nutzt die Relation
`y²=2*a*y+(b0-a²)+sum bj*xj`. Pivotiertes QR bestimmt die Koeffizienten gemeinsam;
die direkt rekonstruierte Wurzelformel muss danach alle Anpassungszeilen erklären
und eine einheitliche Zweigwahl besitzen. Es wird keine Wurzel geklammert und
kein negativer Radikand auf null gesetzt.

Die Exponentialvariante optimiert den Ausgangsoffset eindimensional. Für jeden
Versuch wird die affine Regression auf `log(s*(y-a))` vollständig neu angepasst.
Zwölf feste Startabstände je Vorzeichen und höchstens 64 Verfeinerungsschritte
begrenzen die Arbeit. Der Fehler wird in den ursprünglichen Antwortkoordinaten
verglichen. Die Zielwerte werden vor Quadraten und Exponentialanpassung durch
eine Zweierpotenz skaliert. Eingaben werden zentriert und skaliert; konstante und
abhängige Richtungen erzwingen keine großen unidentifizierbaren Koeffizienten.

[Variable Projection für FFX](https://arxiv.org/abs/2209.09675) ist ein früher
Primärbeleg für die allgemeine Kombination von nichtlinearer Struktur und neu
angepassten linearen Koeffizienten. Die aktuelle Literatur zu
[SMILE](https://www.networkscienceinstitute.org/publications/smile-bridging-continuous-optimization-and-discrete-symbolic-recovery)
und [MOSAIC-SR](https://arxiv.org/abs/2609.20997) motiviert die getrennte Behandlung
von Struktur, kontinuierlichen Koeffizienten und diskreter Reparatur. Die neue
Implementierung reproduziert keines dieser vollständigen Verfahren und benötigt
kein neuronales Modell, keine GPU und keine zusätzlichen Bibliotheken.

## Vorab festgelegter Vergleich

Das [Protokoll](protocol.md) wurde im lokalen Commit `5f574d0` vor der Implementierung
festgehalten. Vier Familien mit je drei unabhängig gezogenen Koeffizientensätzen
verwenden 160 Beobachtungen aus `[-1,1]` und 192 zusätzliche Punkte aus
`[-1.5,1.5]`. Drei affine und drei unabhängige Rauschkontrollen ergänzen den Test.
Die Suche erhält nur die anonymen Messmatrizen. Alle Einzelwerte und ausgewählten
Formeln stehen in [controls.tsv](controls.tsv).

| Messung auf zwölf Signalziehungen | Bisheriges `shared` | Mit `translated` |
|---|---:|---:|
| Ausgewählte Formel mit höchstens `1e-6` Fehler an jedem externen Punkt | 0/12 | 12/12 |
| Überhaupt ein passender Kandidat bei dieser Grenze | 0/12 | 12/12 |
| Ausgewählte Formel mit höchstens 10 Prozent Fehler an jedem externen Punkt | 9/12 | 12/12 |
| Median des maximalen externen Fehlers | 0,0302541 | 2,4783e-15 |
| Schlechtester maximaler externer Fehler | 0,3484284 | 1,0564e-14 |
| Affine Kontrollen bei `1e-6` | 3/3 | 3/3 |
| Rauschkontrollen bei `1e-6` | 0/3 | 0/3 |

Der Fehler ist `abs(prediction-target)/max(1,abs(target))`. Die strenge numerische
Übereinstimmung belegt keine symbolische Identität. Die Familien wurden passend
zur untersuchten Fähigkeit konstruiert; diese 12 Treffer sind kein unabhängiger
externer Rangnachweis. Das bisherige Profil läuft jeweils zuerst, deshalb werden
aus den mitgespeicherten Laufzeiten keine Geschwindigkeitsgewinne abgeleitet.

## Prüfung und Reproduktion

Die gezielten Tests prüfen beide Vorzeichen, drei und vier gewichtete Eingaben,
Zieleinheiten `1e-150` und `1e150`, redundante und konstante Eingaben,
widersprechende Messungen, zu wenige Zeilen und erhaltende Unterbrechung.
Die SDK-Prüfung umfasst die bisherigen Standardprofile und beide neuen Profile.
Der abschließende gezielte Maven-Lauf besteht alle 25 Tests: 18 im
mathematischen Kern und sieben in der SDK-Kommandozeile, ohne Fehler oder
übersprungene Tests. Beide Studien und der native Wiederholungsprüfer werden
zusätzlich unter den strikten Compilerregeln übersetzt.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=TranslatedResponseSearchTest,SymbolicCoefficientRecoveryTest,SymbolicCoefficientSelectionTest,ShortDecimalCoefficientsTest,EquationFitCliTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Nach `test-compile` enthält der Klassenpfad die `target/classes`-Verzeichnisse
der Reactor-Abhängigkeiten und `regelsuche-math-algorithms/target/test-classes`.
Die Hauptklasse `de.regelsuche.math.algorithms.scientific.TranslatedResponseStudy`
schreibt die Kontroll-TSV-Datei auf die Standardausgabe. Zur Begrenzung auf einen
logischen Kern kann `-XX:ActiveProcessorCount=1` mit CPU-Affinität kombiniert
werden. Java 25 und Maven genügen.

## Historischer ERBench-Vergleich nach dem Einfrieren

Nach dem Einfrieren des Laufzeitcodes im **lokalen** Commit
`c3867cc63e0114dc643b933ce56a92e79f26b8c5` wurden die 34 zuletzt untersuchten und
448 früheren öffentlichen Ziehungen erneut ausgeführt. Diese Aufgaben sind
bereits bekannt; der Vergleich ist retrospektiv. Die Suchparameter und Schwellenwerte
blieben auf diesem eingefrorenen Stand.
Jeder Trainingsworker erhielt nur die Trainingsmatrix, einen logischen Kern,
768 MiB Heap und maximal 45 Sekunden pro Aufgabe. Alle 998 Anpassungen dieser
Vergleiche waren erfolgreich (34×3 Profile und 448×2 Profile).

| Historischer Satz und Profil | Native numerische Treffer | Symbolische Recovery | Bestätigte Identität | Exportierte Kandidatenabdeckung | Native nichtendliche Ausfälle |
|---|---:|---:|---:|---:|---:|
| 34, `shared` | 12 | 7 | 6 | 12 | 1 |
| 34, `translated` | 12 | 7 | 6 | 12 | 1 |
| 34, `recovered` | 12 | 8 | 8 | 12 | 1 |
| 448, `shared` | 179 | 99 | 93 | 189 | 16 |
| 448, `recovered` | 179 | 99 | 95 | 189 | 16 |

Die numerische Grenze ist hier die bestehende ERBench-Diagnose
`abs(prediction-target) <= 1e-8 + 1e-6*abs(target)` an **allen** externen Punkten.
Recovery ist der vorhandene offizielle Vergleich, der auch additive bzw.
multiplikative Konstanten zulässt. Bestätigte Identität verwendet die getrennte
exakte symbolische Prüfung; Zeitüberschreitungen zählen nicht als Beweis.
Diese Prüfung bestätigt algebraische Gleichheit auf dem gemeinsamen
Definitionsbereich und prüft nicht die globale Gleichheit der Definitionsbereiche.
Im Fall `ef8f2c84fbc326325fb4b440` enthält das Modell beispielsweise
`x_2/(1/x_0)`, die Referenz `x_2*x_0`: Die Modellformel behält ihre zusätzliche
Einschränkung `x_0 != 0`. Die Koeffizientenrekonstruktion kürzt diesen Ausdruck
nicht. Native Vorhersagen und nichtendliche Ausfälle werden getrennt geprüft.

Die Koeffizientenrekonstruktion entfernt in beiden Ziehungen von `syneq_3373`
kleine verbleibende Offsets und in beiden Ziehungen von `eponymous_15` einen
Skalenunterschied. Das sind **vier zusätzliche bestätigte algebraische Identitäten
aus zwei Familien**, unter den genannten Definitionsbedingungen. Es gehen keine zuvor bestätigten Identitäten oder numerischen Treffer
verloren. Der offizielle Recovery-Test gewinnt insgesamt einen Fall. Auf 448
Ziehungen ändern sich zehn ausgewählte Ausdrücke, auf den 34 weiteren zwei.

Die neue Suche nach verschobenen Antworten steigert auf diesen externen Aufgaben
weder die Auswahl noch die nachgewiesene Kandidatenabdeckung. Ihre 12/12
konstruierten Erfolge übertragen sich somit hier nicht auf einen höheren Score.
Sie bleibt eine zuschaltbare Fähigkeit und wird nicht zum Standard erklärt.

Der getrennte [historische SRBench-Transfer](../../../research/srbench/formula-transfer/README.md)
auf vier CAVA/PMLB-Tabellen mit je drei Aufteilungen zeigt ebenfalls keinen
zusätzlichen Auswahlgewinn: `shared`, `translated` und `recovered` liefern dort
dieselben zwölf endgültigen Formeln, Vorhersagevektoren und inneren CV-Fehler.
Die Adapterintegration ist durch 59 Python-Tests einschließlich echter
Java-Aufrufe der beiden neuen Profile geprüft.

### Native Ausführung und Export getrennt prüfen

Die numerische Exportauswertung meldet bei 448 Ziehungen 14 nichtendliche Fälle,
die vorhandene native Ausführung 16. Diese bekannte Differenz darf nicht als
Verbesserung ausgegeben werden. Für alle 482 Ziehungen wurden daher
Trainingshash, Modellfamilie und ausgewählter Ausdruck mit der eingefrorenen
nativen Baseline abgeglichen. Die zwölf veränderten Formeln wurden aus ihren
alten portablen ASTs rekonstruiert. Sie reproduzierten sowohl den SHA-256-Hash
der Vorhersagen auf den Trainingszeilen als auch alle bisherigen nativen
externen Vorhersagen: endliche Werte stimmen bitweise überein, NaNs werden
für diesen Vergleich kanonisiert. Die deterministische
Koeffizientenrekonstruktion erzeugte anschließend genau den neuen eingefrorenen
Ausdruck; dessen Java-Ausführung wurde geprüft. Unveränderte Modelle behalten
die vorhandenen nativen Vorhersagen. Dabei wurde **keine Anpassung neu ausgeführt**.
Die native Prüfung bestätigt unveränderte numerische Treffer und Ausfälle.

Die Kandidatenabdeckung in der Tabelle bezeichnet ausdrücklich die
operationsgetreue **Exportauswertung**. Für sämtliche neu hinzugekommenen
Kandidaten wurde kein eigener nativer Portfoliovergleich behauptet.
Unveränderte symbolische Befunde wurden nur bei identischem Trainingshash und
identischem Ausdrucksbaum aus dem früher eingefrorenen Bericht wiederverwendet;
alle zwölf geänderten Ausdrücke wurden neu symbolisch geprüft.

[comparison.tsv](evidence/comparison.tsv) enthält die kompakten Werte.
[archive-index.json](evidence/archive-index.json) bindet die vollständigen
Vorhersagen, Ranglisten, Hashes, Audits und nativen Wiederholungen in den Archiven.
Die lokale Commit-ID muss auf einem späteren Veröffentlichungsremote nicht
existieren: [implementation-manifest.json](evidence/implementation-manifest.json)
identifiziert die eingefrorenen Laufzeit- und Prüferdateien zusätzlich über SHA-256.
Die [vollständige Quellenüberlagerung](source-snapshot/README.md) stellt diesen
historischen Stand auf der öffentlichen Basis wieder her, auch nach der späteren
semantikerhaltenden CI-Extraktion. Alle ursprünglichen Manifesthashes bleiben erhalten.
Die Eingangsmatrizen sind die bereits archivierten v2-Panels unter
[adaptive-erbench/evidence](../adaptive-erbench/evidence/README.md). Die Portfolios
werden als Differenzen zu den dort vorhandenen Baseline-Archiven gespeichert.
`audit.py` stellt sie vor der Prüfung wieder her und verlangt identische SHA-256-
Hashes für das Basisarchiv und jede rekonstruierte vollständige Rangliste.
`--restore-only` führt nur diese verlustlose Wiederherstellung aus. Dadurch
werden bereits veröffentlichte Formeln nicht nochmals als große Dateikopien
hinzugefügt. Die Archive wurden in neue Verzeichnisse entpackt: Alle 1.003
eingefrorenen Anpassungs- und Portfoliodateien wurden erfolgreich wiederhergestellt
und byteweise mit den vollständigen ursprünglichen Studienverzeichnissen verglichen.

### Historischen Vergleich reproduzieren

Die Profile sind auch im vorhandenen `scripts/erbench/fit.py` auswählbar. Nach
Wiederherstellung des historischen Laufzeitbaums gemäß dem Quellenarchiv und
Abschluss **aller** Anpassungen prüft `audit.py WORK PANEL ERBENCH_SOURCE
KNOWN_SYMBOLIC_TSV` die Dateien. Für den 448er-Satz kommt
`--arms shared recovered` hinzu. `KNOWN_SYMBOLIC_TSV` ist der frühere
`fresh-scores.tsv`- bzw. `regression-scores.tsv`-Bericht. Das Skript kontrolliert
die Eingangshashes, bewahrt die ausgewählten Rangmarker und verwendet den
unveränderten Symbolikprüfer mit seinen bisherigen Zeitgrenzen.

Die Hauptklasse
`de.regelsuche.math.algorithms.scientific.SymbolicCoefficientNativeReplay`
erhält `OLD_NATIVE_WORK NEW_FROZEN_WORK`. Sie benötigt die Reactor-Klassen,
Math-Testklassen und die bereits vorhandenen Jackson-Abhängigkeiten für das
AST-Transportformat. Sie prüft die ursprünglichen AST- und Vorhersagebindungen,
bevor sie externe Punkte öffnet, und enthält keinen Aufruf einer Such- oder
Anpassungsroutine. Ihre neue Ausgabe muss in ein noch nicht vorhandenes
`native-repair`-Verzeichnis erfolgen.

## Grenzen

Die Ausgabe ist eine empirische Formel und kein globaler Beweis. Bei Rauschen
ist die linearisierte Wurzelanpassung ein Fehler-in-Variablen-Problem; die
Validierungsprüfung ersetzt keine statistische Unsicherheitsrechnung.
Exponentialoffsets außerhalb des begrenzten Abstandsbereichs, mehrere
nichtlineare Antworten und beliebige innere Funktionsbäume sind nicht abgedeckt.
Die Erweiterung bleibt optional, bis ein eingefrorener externer Vergleich
Transfer und Kosten belegt. Der historische ERBench-Wiederholungslauf oben zeigt bisher keinen
zusätzlichen numerischen Treffer durch diese neue Antwortfamilie.
