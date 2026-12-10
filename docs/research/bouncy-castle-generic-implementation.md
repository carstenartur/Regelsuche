# Bouncy Castle: generische Umsetzung und belastbare Auswahl

Untersuchung und Umsetzung vom 10. Dezember 2026. Alle aktuellen
Bouncy-Castle-Versuche beziehen sich auf
[`bcgit/bc-java@156bb51e`](https://github.com/bcgit/bc-java/tree/156bb51e412b7a2d087282b0fd53c2122a2653ef).
Diese Übersicht verbindet die neuen Rechenpläne, ihre Java-Quelladapter,
vollständige Consumer-Versuche und die ausdrücklich verworfenen Varianten.

## Hypothese

Die Untersuchung konkreter Kryptographieprogramme kann allgemein brauchbare
Optimierungen liefern, wenn mathematische Identität, tatsächliche Java-Effekte
und vollständiger Laufzeitnutzen getrennt geprüft werden. Der Bibliotheksname
und ein kleinerer algebraischer Operationszähler reichen für keine dieser
Freigaben aus.

## Umsetzungsstand

| Ansatz | Regelsuche | Sandbox und aktueller Consumer |
| --- | --- | --- |
| Effekterhaltende Wertwiederverwendung | Unabhängig nachgespielte Snapshot-, Effekt- und Frischepflichten | Quellprüfung privater primitiver Helfer und erneute Prüfung der ausgegebenen AST. Normale Digest-Aufrufe werden damit noch nicht als rein eingestuft. |
| Segmentierte Bytefolgen | Geordnete Segmente, Längen und Bereichsgrenzen; tatsächliche SHA-512-Gegenprobe an allen 258 Teilungspunkten einer Nachricht | Reproduzierbarer bedingter SNTRU-Versuch mit erhaltenen Checks. Die allgemeine Transformation wird nach echten Policy-Gegenbeispielen abgelehnt. |
| Öffentliche feste Exponenten | Exakte Reihenfolge der ursprünglichen Multiplikationen und Quadrierungen einschließlich der letzten Quadrierung | Generische Quellspezialisierung mit unverändertem Rückfall. Die automatische Auswahl begrenzt die Expansion auf 16 Run-Blöcke; aktuelles BLS überschreitet diese Grenze. |
| Private Arbeitspuffer | Unabhängig geprüfte Zugriffs- und Resetpläne | Private Aufrufgraphen, Lebensdauern, vollständige Initialisierung und Quellaktualität; aktuelles HQC erhält einen Puffer pro Aufruf. |
| Kleine binäre Körper | Körpergrade 2–8, lineares Quadrieren, Potenzketten und unabhängiger Prüfer | Tatsächliche Java-Kernel werden anhand ihrer Bindungen und Körper geprüft. Der aktuelle Polynomial-Kandidat reduziert die inverse Potenz auf sieben lineare Quadrate und vier Produkte. |
| Berechnete Bytepackung | Acht geordnete Lanes und unabhängige Prüfung ihrer Masken und Bitprojektionen | Die aktuellen HQC-Schleifen erhalten geprüfte Grenzen, Reststücke, Alias-Rückfall und ursprüngliche Byteüberträge. Der Modus bleibt ausdrücklich zuschaltbar. |
| Skalare Akkumulatoren | Bedingter Plan erhält die Update-Reihenfolge je Ausgabekoordinate | Separate API mit explizitem Aufrufervertrag für stabile Eingaben und exklusive Ausgaben. Die gewöhnliche API verweigert ohne diesen Vertrag; aktuelle ML-KEM/ML-DSA-Methoden dienen als Quellfixtures. |
| Modulare Quadrate | Vorhandene Ganzzahl-/Feldpläne mit präziser Beobachtung | Vier aktuelle SWU-Regionen werden durch den normalen Scanner erzeugt. Unterklassen, ungültige Werte und ursprüngliche Ausnahmen behalten den Originalpfad. |
| BLS-Fenster, Nenner, Normwurzel | Vorhandene mathematische Such- und Prüfbausteine sowie neuer geordneter Spurbeleg | Aktuelle, gesondert prüfbare BC-Patches und vollständige Consumer-Messungen. Die generische Verknüpfung des Java-Montgomery-Limb-Codes mit den Feldgesetzen bleibt offen. |
| Projektiver BLS-Transport | Vorhandene projektive Rechenpläne | Konkreter aktueller Kandidat implementiert, getestet und wegen höherer Allokation nicht ausgewählt. |

Die Quellenadapter sind durch umbenannte und abgewandelte Programme geprüft.
BC-Namen und bekannte Quellenhashes sind keine Zulassungsregeln. Der genaue
Upstream-Pin bindet lediglich die Reproduktion an den untersuchten Stand.
Abbruch, Budget, Quellen-, Binär- und Profilaktualität gehören zur
Kandidatenprüfung. Ein mathematisches Zertifikat überträgt diese Pflichten
nicht auf den Java-Consumer.

Die fünf unabhängigen Regelsuche-Reviewänderungen richten sich jeweils direkt
an `main`: [Effekte und Segmente #1620](https://github.com/carstenartur/Regelsuche/pull/1620),
[geordnete Potenzen #1621](https://github.com/carstenartur/Regelsuche/pull/1621),
[Arbeitspuffer #1622](https://github.com/carstenartur/Regelsuche/pull/1622),
[binäre Körper #1623](https://github.com/carstenartur/Regelsuche/pull/1623) und
[skalare Reduktion #1624](https://github.com/carstenartur/Regelsuche/pull/1624).
Der für Sandbox qualifizierte gemeinsame SDK-Quellstand ist
`b751986dae5df13e0171964e988319e4030518bd`, Baum
`6a4e6e56ad5ce93b2ea5d926425f6d0c992f2e1c`.
Zwei saubere Builds mit Temurin 25.0.5+8 bestanden jeweils 28 fokussierte
Kern-/SDK-Tests. Alle sieben Laufzeit-JARs und acht POMs waren bytegleich.
Die gemeinsame Bootstrap-/Wrapper-Suite bestand 23 Tests und prüfte alle
15 installierten Artefakte. Das ist ein qualifizierter Quellstand und keine
neue Maven-Central-Veröffentlichung.

## Befunde vollständiger Consumer

### HQC: erhebliche Allokation lässt sich aus privatem Speicher entfernen

Die Allokation vollständiger Kapselungen fällt über drei Parametersätze um
37,09–62,82 %, bei Entkapselungen um 38,52–65,45 %. Die mittleren Laufzeiten
sinken ebenfalls; getrennte Intervalle liegen aber nur bei drei der sechs
Vergleiche vor. Die verwendeten Engines dürfen gemeinsam benutzt werden:
der neue Puffer gehört deshalb jeweils zum einzelnen Aufruf und wird weder
instanzweit noch global geteilt. Ein Test führt 32 parallele Multiplikationen
auf derselben Engine aus. Die unabhängige Polynomreferenz, alle drei KEMs,
manipulierte Ciphertexte und die gewöhnliche Apply/Undo-Ausgabe sind Teil der
[vollständigen Qualifikation](../../research/benchmarks/private-scratch-workspaces/README.md).

### BLS: Normwurzel und Fenster sind die stärksten lokalen Kandidaten

| Vollständiger Aufruf | Zeit vorher → nachher | Allokation vorher → nachher | Tragweite |
| --- | ---: | ---: | --- |
| Normwurzel: G2 dekomprimieren und wieder komprimieren | 890,39 → 108,22 µs | 549.418 → 17.202 B | Lokal −87,85 % Zeit und −96,87 % Allokation |
| Fenster: G2 dekomprimieren und wieder komprimieren | 895,79 → 653,44 µs | 549.408 → 321.882 B | Lokal −27,05 % Zeit und −41,41 % Allokation |
| Normwurzel: vollständige Signaturprüfung | 8.729,55 → 7.949,48 µs | 9.215.065 → 8.675.951 B | −5,85 % Allokation; Zeitintervalle überlappen |

Die Normwurzel wird an einer Grenze verwendet, an der die nachfolgende
Vorzeichenauswahl die ursprüngliche Beobachtung erhält. Daraus folgt keine
Erlaubnis, die exakte Rückgabewurzel jeder öffentlichen Wurzelfunktion zu
ändern. Der zusätzliche Kaltstart des Hash-Typs ist nicht gemessen.
Die gemeinsamen Nenner zeigen kleine günstigere Mittelwerte, aber
überlappende Zeit- und Allokationsintervalle. Der projektive Kandidat benötigt
7,85 % mehr Allokation als die Kohorte mit gemeinsamem Nenner und wird
verworfen. Einzelne Verbesserungsprozente
verschiedener Kohorten dürfen nicht addiert werden.
[Quellen, Messungen und offene Quellbelege](current-bls-boundaries.md).

### Weniger Körperoperationen garantieren keine schnellere Kryptographie

Die inverse Bytepotenz und die gepackten HQC-Schleifen bestehen unabhängige
arithmetische und vollständige Consumer-Kontrollen. Die vier Shamir-Vergleiche
haben zwar niedrigere Zeitmittel, aber überlappende Intervalle; ihre Allokation
bleibt gleich. Bei den sechs gepackten HQC-Vergleichen sind die Zeitmittel
gemischt, sämtliche Intervalle überlappen und die Allokation bleibt ebenfalls
gleich. Die gepackte Variante ist daher keine belegte HQC-Beschleunigung.

Der SWU-Kandidat liefert niedrigere Allokationsmittel in acht vollständigen
Hash-to-Curve-Vergleichen; sieben Allokationsintervalle sind getrennt. Wegen
gleichzeitig laufender Kompilierung bleiben seine Zeitmessungen explorativ.
Die portable Quellqualifikation besteht acht bestehende/neue BC-Tests und
vergleicht den überprüften Patch mit der gewöhnlichen Scanner-Ausgabe.
Die [Sandbox-Gesamtübersicht](https://github.com/carstenartur/sandbox/tree/dbd97cc309f84c83373e77be871b95c91f976e59/qa/math-optimization/results/2026-12-10-generic-integration)
verweist auf die vollständigen Rohdaten und Intervalle beider Untersuchungen.

### SNTRU: erhaltene Checks reichen für einen Effektbeleg nicht aus

Eine konkrete Policy unterscheidet Original und Streaming-Kandidat in allen
sechs Parametersätzen anhand des neu eingeführten Hilfsmethoden-Frames.
Die allgemeine Transformation ist
damit tatsächlich widerlegt. Zusätzlich ist der Inhalt von `LongDigest.K`
trotz finaler Arrayreferenz veränderlich, und `encR` wird zwischen scheinbar
gleichen Hashaufrufen geändert. Beide Befunde sperren pauschales Hash-CSE.
Der vollständige Encaps-Versuch zeigt auch unter der eingeschränkten
Standardpolicy keinen gesicherten Zeit- oder Allokationsnutzen.
[Gegenbeispiele, vollständige KEMs und Auswahlentscheidung](current-sntru-policy-boundaries.md).

## Folgerungen

1. **Private Arbeitspuffer zuerst als generischen Transfer verwenden.**
   Lebensdauern und vollständige Initialisierung erklären einen erheblichen
   vollständigen Consumer-Effekt, ohne einen Algorithmus auszutauschen.
2. **Die Normwurzel bleibt der stärkste manuelle BLS-Kandidat.**
   Für automatische Freigabe müssen tatsächliche Carry-/Limb-Operationen,
   private Arrays, Factory-Pfade und die genaue Beobachtung erklärt werden.
   Der vorhandene mathematische Montgomery-Beleg ersetzt diese Brücke nicht.
3. **Aufruferverträge sichtbar halten.** Ein bedingter skalarer Plan setzt
   stabile Eingaben und Grenzen, exklusive disjunkte Ausgabe, totale Zugriffe,
   fehlende weitere Effekte und unbeobachtbare Allokationsfehler voraus.
   Quellbeweis, Laufzeitguard und ausdrücklich vom Aufrufer übernommene
   Pflichten müssen zugeordnet sein. Die Standard-API gibt daraus keine
   stillschweigende Bereinigung frei.
4. **Negative Kandidaten als Wissen erhalten.** Projektiver Transport,
   übergroße geordnete Expansion und SNTRU-Streaming besitzen ausführbare
   Ablehnungsbelege. Ihre Beibehaltung verhindert erneute Auswahl aufgrund
   derselben unzureichenden Kosten- oder Reinheitsannahme.
5. **Gemessene Auswahl getrennt von Korrektheit führen.** Es gibt keinen
   allgemeinen JVM- oder Maschinencode-Konstantzeitbeweis. Die lokalen
   Consumer-Vergleiche qualifizieren den genauen Quellstand und die
   aufgezeichnete JVM, keine beliebige Kryptographieinstallation.

## Abschließende Verifikation

Die gemeinsame Sandbox-Qualifikation erfasst 1.570 Tests: 1.545 wurden ohne
Fehler ausgeführt, 25 waren an zusätzliche Bedingungen gebunden und zunächst
übersprungen. Die acht aktuellen BC-Quellfixtures wurden zusätzlich aktiviert.
Sieben bestanden im ersten Lauf; SWU scheiterte ausschließlich an einem bereits
vorhandenen Ausgabeverzeichnis. Nach Umstellung auf ein frisches temporäres
Verzeichnis bestand auch dieses Fixture einschließlich seiner acht
eingebetteten BC-Tests. Der fehlgeschlagene Erstlauf und die erfolgreiche
Wiederholung sind beide erhalten.

Der gemeinsame Maven-/Tycho-Paketlauf bestand in allen neun Modulen. Die
sieben anwendbaren SpotBugs-Prüfungen blieben ohne Befund; die 177
Mathematik-Testquellen wurden nativ kompiliert. Der Lauf verwendete
ausdrücklich `-DskipTests`. Er ersetzt deshalb keine Ausführung der
Eclipse-Oberflächentests. Die lokale Umgebung verweigerte die Listener des
Display-Servers; ein Start des bestehenden GitHub-Workflows scheiterte
zusätzlich an der Browser-Infrastruktur.

Die [Verifikationsquittung mit Rohprotokollen](https://github.com/carstenartur/sandbox/blob/dbd97cc309f84c83373e77be871b95c91f976e59/qa/math-optimization/results/2026-12-10-generic-integration/verification.json)
bindet den genauen Quellstand, SDK- und BC-Identitäten, Prüfsummen,
Testzahlen und Abschlusszeiten. Die erfolgreiche SNTRU-Prüfung bestätigt
die Gegenbeispiele. Der ML-Nachweis betrifft einzelne Kernel unter dem
expliziten Aufrufervertrag; vollständige KEM-/Signaturmessungen und dessen
Produktionsnachweis stehen weiterhin aus.

## Integration

Die große Sandbox-Zusammenstellung ist ein Referenzzweig. Der bestehende
[Sandbox-Voraussetzungs-PR #2064](https://github.com/carstenartur/sandbox/pull/2064)
und die unabhängigen Regelsuche-PRs bleiben reguläre Reviewänderungen.
Folgende Sandbox-PRs werden gemäß Repository-Regel erst nach Integration
ihres Vorgängers direkt von aktualisiertem `main` abgezweigt. Die
Referenzzusammenstellung verändert keine Review- oder CI-Pflicht.
Bei #2064 bleiben eine Fremdreview und der eingefrorene SWT-Nachweis offen:
das festgelegte Eclipse-Artefakt lieferte HTTP 404 vor Ausführung des
Kandidaten. Weder Artefaktpin noch Prüfung wurden dafür abgeschwächt.
Historische Help-Aufnahmen behalten ihre tatsächliche SDK-Identität;
der neue SDK-Pin benennt diese Aufnahmen nicht nachträglich um.
