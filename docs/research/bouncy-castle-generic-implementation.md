# Bouncy Castle: generische Umsetzung und belastbare Auswahl

Untersuchung und Umsetzung vom 10. Dezember 2026. Alle aktuellen
Bouncy-Castle-Versuche beziehen sich auf
[`bcgit/bc-java@156bb51e`](https://github.com/bcgit/bc-java/tree/156bb51e412b7a2d087282b0fd53c2122a2653ef).
Diese Übersicht verbindet die neuen Rechenpläne, ihre Java-Quelladapter,
vollständige Consumer-Versuche und die ausdrücklich verworfenen Varianten.
Die Fortschreibung trennt zusätzlich die allgemeinen Optimizer- und
Discovery-Einstiege vom ursprünglichen Satz einzelner Kern-/SDK-Aufrufe.

Der Umsetzungsstand bezeichnet die erhaltene Referenzintegration. Die kleinen
Review-Slices und ihre Übernahme nach `main` bleiben getrennt. Der neue
[gemeinsame Quellnachweis](../../research/qualification/generic-integration-20261210/README.md)
bindet den nach der Wiederaufnahme zusammengesetzten Baum; ältere Messungen
behalten ihre ursprünglichen Quellen- und Binäridentitäten.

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
| Algebraische feste Potenzen | Der normale Computation-Optimizer gewinnt geprüfte Potenzketten aus vorhandenen modularen Produkten; ursprünglicher Plan und unabhängiger SemanticChecker bleiben maßgeblich | Dieser Restklassenbeleg ersetzt keinen Beweis für eine beliebige Java-Feldimplementierung. Große opake `BigInteger.modPow` werden nicht pauschal expandiert. |
| Private Arbeitspuffer | Unabhängig geprüfte Zugriffs- und Resetpläne | Private Aufrufgraphen, Lebensdauern, vollständige Initialisierung und Quellaktualität; aktuelles HQC erhält einen Puffer pro Aufruf. |
| Kleine binäre Körper | Körpergrade 2–8, lineares Quadrieren, Potenzketten und unabhängiger Prüfer; ausdrückliche Feldoperationen sind zusätzlich im normalen Computation-Optimizer integriert | Tatsächliche Java-Kernel werden anhand ihrer Bindungen und Körper geprüft. Der aktuelle Polynomial-Kandidat reduziert die inverse Potenz auf sieben lineare Quadrate und vier Produkte. |
| Berechnete Bytepackung | Acht geordnete Lanes und unabhängige Prüfung ihrer Masken und Bitprojektionen | Die aktuellen HQC-Schleifen erhalten geprüfte Grenzen, Reststücke, Alias-Rückfall und ursprüngliche Byteüberträge. Der Modus bleibt ausdrücklich zuschaltbar. |
| Skalare Akkumulatoren | Bedingter Plan erhält die Update-Reihenfolge je Ausgabekoordinate | Separate API mit explizitem Aufrufervertrag für stabile Eingaben und exklusive Ausgaben. Die gewöhnliche API verweigert ohne diesen Vertrag; aktuelle ML-KEM/ML-DSA-Methoden dienen als Quellfixtures. |
| Modulare Quadrate | Vorhandene Ganzzahl-/Feldpläne mit präziser Beobachtung | Vier aktuelle SWU-Regionen werden durch den normalen Scanner erzeugt. Unterklassen, ungültige Werte und ursprüngliche Ausnahmen behalten den Originalpfad. |
| Gemeinsame rationale Nenner | Der registrierte Programmzugang entdeckt `H²`/`H³` aus benannten ursprünglichen Mehrfachausgaben; Einheiten und ein gegebenenfalls inferierter Modulus bleiben explizite Pflichten | Der neue allgemeine Quelladapter belegt direkte `BigInteger.mod(p)`-Arithmetik. Der ältere BC-Adapter bleibt gesondert an Namen und vier Quellenhashes gebunden. |
| Barrett-Restbildung | Implementierter Kernbeleg für zwei Korrekturen und SDK-Projektion aus dem tatsächlichen Argumentbereich | Der neue Quelladapter bindet einen geschlossenen Java-Helfer an diesen Beleg. Qualifizierter gemeinsamer SDK-Pin; fokussierte Quelltests und nativer Paket-/SpotBugs-Lauf auf dem Nullpfad-Fix bestanden. Der isolierte Adapter bleibt ein eigener Review-Slice. |
| BLS-Fenster, Nenner, Normwurzel | Vorhandene mathematische Such- und Prüfbausteine sowie neuer geordneter Spurbeleg | Aktuelle, gesondert prüfbare BC-Patches und vollständige Consumer-Messungen. Die generische Verknüpfung des Java-Montgomery-Limb-Codes mit den Feldgesetzen bleibt offen. |
| Projektiver BLS-Transport | Vorhandene projektive Rechenpläne | Konkreter aktueller Kandidat implementiert, getestet und wegen höherer Allokation nicht ausgewählt. |

Die neuen Scratch-, Effekt-, geordneten Potenz-, Bytekörper-, Packing- und
Scalar-Adapter verwenden Struktur und Bindungen und sind durch umbenannte
und abgewandelte Programme geprüft. Ihre Zulassung folgt nicht aus BC-Namen
oder bekannten Gesamtquellenhashes. Diese Aussage gilt ausdrücklich nicht
für jeden älteren Adapter: `JavaQuadraticDenominatorOptimizer` enthält
weiterhin BC-Typnamen und vier feste Quellenhashes für die zuvor geprüfte
G2-Kohorte. Die Hashes zu entfernen würde keinen generischen Algebra- oder
Effektbeweis liefern.

Der neue `JavaValueDenominatorOptimizer` mit `JavaQuadraticValueSource`
ergänzt diesen Legacy-Pfad im gewöhnlichen Sandbox-Analyze-/Cleanup-Zugang.
Er belegt geschlossene Wertklassen mit zwei privaten finalen
`BigInteger`-Komponenten, ihre tatsächlichen Operationen mit direktem
`mod(p)` und die normbasierte Inverse. Die Laufzeitguards binden auch die
wirklichen Koeffizientenzellen und verlangen für den gemeinsamen Nenner
`gcd(real² + imaginary², p) = 1`; bloßes Nichtnullsein genügt nicht.
Andere nicht invertierbare, ungültige oder nicht kanonische Eingaben behalten
den ursprünglichen Block. Dieser neue Pfad ist hinsichtlich Laufzeit noch
unbewertet.

Die [Barrett-Erweiterung](barrett-source-projection.md) ist im mathematischen
Kern und SDK implementiert. Sie belegt für `p > 1`, den tatsächlichen Kehrwert
`floor(2^(2 bitLength(p))/p)` und einen hergeleiteten Argumentbereich
`0 <= x < 2p²` die Äquivalenz der zwei Korrekturen zu `mod(p)`. Der neue
Sandbox-Adapter prüft die tatsächlichen JDK-Bindungen und beide `>=`-Tests;
Laufzeitguards binden die exakten Metadaten. Freie Eingaben erhalten keine
unterstellten Grenzen. Der gemeinsame SDK-Pin `7fed0cdb` ist durch zwei saubere,
bytegleiche Bauten qualifiziert. Nach dem expliziten Nullpfad-Fix bestanden
13 fokussierte Quelltests sowie der native Paketlauf in neun Modulen mit
sieben unauffälligen SpotBugs-Prüfungen. Dieser Lauf verwendete `-DskipTests`
und bestätigt keine ausgeführten Eclipse-Oberflächentests. Der
allgemeine Montgomery-/Limb-Quellbeweis bleibt offen. Historische BC-Messungen
qualifizieren keinen dieser neuen Quellpfade.

Abbruch, Budget, Quellen-, Binär- und Profilaktualität gehören weiterhin zur
Kandidatenprüfung. Ein mathematisches Zertifikat überträgt diese Pflichten
nicht auf den Java-Consumer.

### Allgemeine Zugänge statt ausschließlich einzelner Spezial-APIs

| Einstieg | Automatische Suche und Prüfung | Aufnahmegrenze |
| --- | --- | --- |
| `ComputationOptimizer.optimize` | `JavaCandidateGenerator` → `ModularComputationDomain` → vorhandene `FixedPowerOptimizer`-/`JointPlanSearch`-Kerne; unabhängiger `SemanticChecker`, `verify` und `reverify` | Reine typisierte ganzzahlige Restklassenmultiplikation mit positivem Modulus; unbekannte Feldmethoden erhalten daraus kein Gesetz. |
| Derselbe Optimizer mit `BinaryFieldExpressions.Field` | Vorhandene Potenz- und Packing-Kerne erzeugen Alternativen; der Checker rekonstruiert tatsächliche Feldoperationen, Exponenten und Laneprojektionen | Grad, irreduzibles Polynom und Low-Bits-Polynombasis sind ausdrücklich gebunden. `inverseOrZero` ist total und erhält null; es ersetzt keine partielle Inverse. |
| Registriertes `java-computation@v1` | `JavaComputationDomainProvider` führt denselben normalen Optimizer über bestehenden Katalog, Runner und SDK aus; unabhängiges Replay einschließlich Erklärung teilt das Arbeitskonto | Der Seed enthält einen typisierten ursprünglichen Wertplan. Ein Zertifikat verlangt eine geprüfte Verbesserung ohne zusätzlichen Laufzeitguard; ausdrückliche Wertannahmen bleiben Bedingungen. |
| Registriertes `program-plan@v1` | `ProgramPlanDomainProvider`, bestehender Katalog und `DomainDiscoveryRunner`; aus typisierten Originalregionen erzeugte Potenz-, Scalar-, Scratch-, Effekt- und Bytefolgenpläne | Die Eingabe liefert keine vorgewählten Zielpläne. Ownership, Effekte, Chunk-Verhalten und die fünf Scalar-Pflichten bleiben sichtbar. |
| Rationale `ProgramPlan.RationalOutputs` | Paarenumeration aus ursprünglichen Zählern/Nennern, bestehendes `search`/`inferAndSearch`, unabhängiges `verify` und vollständige Kosten aller Outputs | Ein optimiertes `H²`/`H³`-Paar pro Region; Einheiten über der tatsächlichen quadratischen Ringsemantik und ein inferierter Laufzeitmodulus bleiben bedingt. |
| Bestehende `domains`-CLI und Web-Domain-Oberfläche | Beide registrierten Provider mit denselben Transport-/Evidenzpfaden; authentifizierte HTTP-Route und normaler App-CLI-Router | Der Web-Host muss die jeweilige Providerklasse ausdrücklich erlauben; seine leere Standard-Allowlist bleibt erhalten. |

Die Programmregionen vergleichen Original und Kandidat mit denselben ausdrücklich
genannten Strukturgewichten; reine Computation-Pläne verwenden das vorhandene
Java-Kostenmodell. Beide Vergleiche sind keine Laufzeitmessungen. Bei
Programmregionen bleibt `OPEN` im normalen Runner `INCONCLUSIVE`, ohne
ausgewählten Kandidaten oder bestätigtes Zertifikat. Ausdrücklich angenommene
Voraussetzungen bleiben dort `CALLER_CONTRACT`; eine exakte geordnete
Potenzspur hat innerhalb ihres Modells `MODEL_IDENTITY`. Der Computation-
Provider erhält ausdrücklich deklarierte Wertannahmen im Zertifikat.
Jedes dieser Zertifikate meldet dennoch
`authorizesJavaRewrite() == false`.

Die untypisierte algebraische Domain `expression-rewrite` erhält dadurch
keine impliziten Speicher-, Effekt-, Körper- oder Aufruferverträge. Der
integrierte binäre Computation-Pfad verlangt ausdrückliche Feldoperatoren;
`BYTE`, `INT` oder `LONG` allein deklariert keinen Körper. Die Provider
`java-computation@v1` und `program-plan@v1` sind nun beide als ServiceLoader-
Einträge vorhanden. Sie behandeln typisierte Wertpläne beziehungsweise
geordnete Programmregionen und bleiben unterschiedliche Zugänge. Das
eigenständige SDK-Beispiel deklariert nur das Discovery-SDK; der Optimizer
muss über dessen tatsächliche Laufzeitabhängigkeit aus JARs kommen.
Einzelheiten und unabhängige Nicht-BC-Kontrollen stehen in den Berichten zu
[festen Computation-Potenzen](computation-fixed-powers.md),
[expliziten binären Computation-Körpern](computation-binary-fields.md),
[Computation-Discovery über CLI, Web und SDK-Archiv](computation-discovery.md),
[allgemeinen Programmplänen](program-plan-discovery.md) und
[rationalen Mehrfachausgaben](rational-program-discovery.md).

Die unabhängigen Regelsuche-Reviewänderungen richten sich jeweils direkt an
`main`. Beim dokumentierten Stand vom 10. Dezember 2026 sind
[Effekte und Segmente #1620](https://github.com/carstenartur/Regelsuche/pull/1620),
[geordnete Potenzen #1621](https://github.com/carstenartur/Regelsuche/pull/1621)
und [binäre Körper #1623](https://github.com/carstenartur/Regelsuche/pull/1623)
bereits integriert. [Arbeitspuffer #1622](https://github.com/carstenartur/Regelsuche/pull/1622)
und [allgemeine Computation-Potenzen #1625](https://github.com/carstenartur/Regelsuche/pull/1625)
wurden bei der Wiederaufnahme ebenfalls integriert; ebenso
[skalare Reduktion #1624](https://github.com/carstenartur/Regelsuche/pull/1624).
Die [gemeinsamen Transportbudgets #1627](https://github.com/carstenartur/Regelsuche/pull/1627)
sind ebenfalls durch [Merge `18645c9e`](https://github.com/carstenartur/Regelsuche/commit/18645c9e91783411a8d63777d7f40743d94fa5fe)
integriert. [Barrett #1626](https://github.com/carstenartur/Regelsuche/pull/1626)
und [explizite binäre Computation-Körper #1628](https://github.com/carstenartur/Regelsuche/pull/1628)
bilden getrennte Reviewänderungen. Der allgemeine Programmzugang steht nach
Integration seiner Voraussetzungen als [PR #1630](https://github.com/carstenartur/Regelsuche/pull/1630)
direkt gegen `main`. Den aktuellen Merge-/CI-Zustand führen die PRs. Die
Programm-/Web-/Rational- und Provider-/Archiv-Erweiterungen sind im
[erneut geprüften Referenzbaum](https://github.com/carstenartur/Regelsuche/tree/814baf990de48f56b835ae12f23d9999de35dd27)
zusammengeführt. Die [datierte Folgeübersicht](generic-optimization-followups-2026-12-10.md)
bindet die getrennten Änderungen, ihre Voraussetzungen und Prüfgrenzen. Der
Referenzbaum ersetzt keine reguläre PR.

Der bereits für die ursprüngliche Sandbox-Kohorte qualifizierte gemeinsame SDK-Quellstand ist
`b751986dae5df13e0171964e988319e4030518bd`, Baum
`6a4e6e56ad5ce93b2ea5d926425f6d0c992f2e1c`.
Zwei saubere Builds mit Temurin 25.0.5+8 bestanden jeweils 28 fokussierte
Kern-/SDK-Tests. Alle sieben Laufzeit-JARs und acht POMs waren bytegleich.
Die gemeinsame Bootstrap-/Wrapper-Suite bestand 23 Tests und prüfte alle
15 installierten Artefakte. Das ist ein qualifizierter Quellstand und keine
neue Maven-Central-Veröffentlichung. Diese unveränderten Quittungen gelten
für den genannten Baum; sie qualifizieren nicht nachträglich die zusätzlichen
Discovery- oder Computation-Änderungen.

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

## Verifikation der ursprünglichen Referenzkohorte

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

Die zusätzlichen allgemeinen Zugänge besitzen getrennte fokussierte Belege:
32 Tests für Program-/CLI-/Provider-Verträge, sechs Tests der vorhandenen
Web-Domain-Workbench und 17 Tests für rationale, allgemeine Programm- und
CLI-Pläne. Sie stammen aus den jeweiligen Slices und sind nicht als ein
gemeinsamer neuer Gesamtlauf addiert. Der zusätzliche Computation-Provider
besitzt eine separate Quellprüfung mit 55 Tests einschließlich HTTP, App-CLI,
Packung sowie Trace-/Envelope-Arbeitsgrenzen. Weitere getrennte Läufe bestanden
mit 20 Java-Archivvertragstests beziehungsweise 58 Python-Vertragstests. Der
anschließende [kalte Archiv-/JAR-Nachweis](computation-discovery.md#qualifizierter-auslieferungsstand-vom-10-dezember-2026)
bestand für Quellstand `7fdba48c`: 2/25/1 Tests in drei eigenständigen Consumern,
anfangs leere Caches, exakte Runtime-JARbytes und 7.128 bytegleiche Archivmitglieder
bei Java-/Python-Auslieferung. Dieser Beleg gilt für jenen Einzelstand, nicht
für die spätere gemeinsame Integration beider Provider.
Die Quellgrenze der Potenzsuche besitzt einen eigenen Produktionsfix und
Testnachtrag: eine bereits anfänglich zu
große Quelle wird weiter abgewiesen; erst eine später begrenzte Zusatzsuche
darf vorhandene Vorschläge unvollständig zurückgeben. Die ursprüngliche Dokumentation dieses
Zwischenstands führte keinen neuen Reactor-Build aus; der spätere gemeinsame
Quellenlauf steht im folgenden Nachtrag.

Für die Barrett-Erweiterung bestehen getrennt zehn Kern-/SDK-Tests und der
Sandbox-Quelladapter-/Nenner-Gate mit dreizehn Tests nach dem Nullpfad-Fix. Die umbenannten Quellen
decken die Moduli 43, 45 und 59, manipulierte Metadaten und Korrekturen,
offene Argumentbereiche und eine bei Apply veränderte Abhängigkeitsquelle ab.
Der gemeinsame SDK-Pin `7fed0cdb` wurde separat bytegleich qualifiziert;
der native Paket-/SpotBugs-Gate gilt für den expliziten Nullpfad-Fix. Kein
dieser Belege misst einen Laufzeitvorteil oder qualifiziert automatisch eine
spätere Kombination von Quelländerungen.

## Nachtrag: wiederaufgenommene Integration

Der erste gemeinsame Regelsuche-Lauf auf lokalem Commit `36e8c5e3`, Baum
`b0739bcb2eab118ee5ec3699e29f0cd69eb9fe25`, besteht **50 Tests in 21 Maven-Modulen**
ohne Fehler oder ausgelassene Fälle. Er enthält beide ServiceLoader-Provider,
allgemeine und rationale Programmpläne, den normalen Computation-Optimizer,
Transport-/Replay-Budgets, CLI und authentifizierten HTTP-Zugang. Die Konflikte
in Compiler-Includes und Provider-Registrierung wurden als Vereinigungen
aufgelöst. Die [Quittung mit vollständigen XML-Berichten und Log](../../research/qualification/generic-integration-20261210/verification.json)
bindet den geprüften Baum und einen gehosteten Commit mit exakt demselben Baum.
Das ist kein neu erzeugtes gemeinsames SDK-Archiv.

Eine spätere, getrennte Qualifikation bindet den lokalen Commit `0229954d`,
Baum `c2671e06273f3392a068ce7687301bd0572930f4`, an den veröffentlichten
[identischen Quellbaum `814baf99`](https://github.com/carstenartur/Regelsuche/tree/814baf990de48f56b835ae12f23d9999de35dd27).
Er enthält zusätzlich den integrierten Main-Stand `7f5020e3` und die geprüften
Aufteilungen von Transport-, Kosten- und Testmethoden. Derselbe Selektor besteht
erneut **50 Tests in zehn Klassen über 21 Maven-Module**, ohne Fehler oder Skips.
Alle zehn XMLs stammen aus dem vollständigen Lauf vom 10. Dezember 2026,
19:31:25 bis 19:32:13 UTC; Maven meldet 46,450 Sekunden. Zwölf tatsächliche
Compiler-Eingabelisten binden 479 Quellen an die unveränderten strikten
Compiler-Einstellungen. Der Quellenverweischeck besteht ebenfalls.

Die [neuen Originalberichte und die genaue Quellzuordnung](../../research/qualification/generic-integration-20261210-final/README.md)
bleiben vom ersten 50er-Lauf getrennt. Ein zuvor bei Modul 13 unterbrochener
Versuch ist mit seinen zehn beobachteten Fällen separat erhalten; acht noch alte
XML-Dateien wurden für diesen Versuch nicht als aktuelle Prüfung verwendet.
Die beiden frischen nativen Hotspot-Messungen für den vollständigen Referenzbaum
und den getrennten Computation-Provider bestehen jeweils mit 17 aktuellen
Hotspots, null Verletzungen und null aktiven Ausnahmen. Sie ersetzen keinen
vollständigen Gradle-Lifecycle, neuen SDK-Archivbau oder nativen Sandbox-UI-Lauf.

Die getrennten [Programmnachweise](https://github.com/carstenartur/Regelsuche/blob/44451d195949ef1c33d7a8e66a796da95edf37b2/research/qualification/program-native-complexity-20261210/README.md)
und [Rationalnachweise](https://github.com/carstenartur/Regelsuche/blob/95277dfef6eb913dbd1f1a34506f537efe605274/research/qualification/rational-program-native-20261210/README.md)
erhalten auch die zwischenzeitlichen roten Hotspot-Befunde. Keine Baseline oder
Schwelle wurde geändert; die Aufteilungen erhalten die Kostenbuchungen und
Assertions. Die früheren Artefakt- und Laufzeitmessungen behalten ihre eigenen
Quellstände.

Die getrennte neue Auslieferungsqualifikation des Computation-Providers bindet
`8e7ddaae` und seinen [gehosteten identischen Quellbaum](https://github.com/carstenartur/Regelsuche/tree/469f0064af4f8dbe30acfca3b7a5dbea9c0b6691).
Sie umfasst 56 Fach-/SDK-/CLI-/App-Tests, 20 Java- und 58 Python-Archivverträge,
einen sauberen Bau aller 13 öffentlichen SDK-Module und anschließend die
wirkliche Java-/Python-Parität aller **7.109 Archivmitglieder** einschließlich
ZIP-Metadaten. Drei Verbraucher begannen mit leeren Caches und bestanden
2/25/1 Tests aus den entpackten Artefakten. Der
[gebundene Beleg](../../examples/external-consumers/java-computation-discovery-java25/QUALIFICATION-8e7ddaae.json)
trennt diese Ausführung von den zuvor ausgelassenen optionalen Integrationen
und vom später vereinigten Provider-Baum. Gradle wurde in diesem lokalen
Auslieferungslauf nicht ausgeführt.

Die vollständige Sandbox-Wiederholung nach der Rangfolgenkorrektur umfasst
**1.596 Fälle, keine Assertion-Fehler, einen Timeout-Error und 25 Skips**.
Die beiden zuvor fehlgeschlagenen SWU-Gegenproben bestehen unverändert. Der
übrige Fehler entstand bei einer Projektanalyse während der beobachteten
Hostblockade: Das Fünf-Sekunden-Budget wurde erst nach 46.395 ms abgearbeitet.
Die betroffene Klasse bestand anschließend allein mit unverändertem Profil
und SDK alle sechs Tests. Der [volle Fehlerlauf und der unveränderte Replay](https://github.com/carstenartur/sandbox/blob/a21092110e9a14c33e4a7c3706f50536c12c132c/qa/math-optimization/results/2026-12-10-sdk-general/verification.json)
bleiben erhalten; ein ununterbrochen grüner Gesamtlauf wird daraus nicht
konstruiert.

[Sandbox #2065](https://github.com/carstenartur/sandbox/pull/2065) enthält die
generische Rangfolgenkorrektur als unabhängige Änderung. Die 16 gezielten
Gegenproben bestanden zunächst gegen das damalige Release-SDK 0.5.4. Der
aktuelle PR enthält anschließend den integrierten #2064-Stand mit dessen
eigener SDK-Identität und fest gepinntem EGit/JGit-Target. Entfernte
modulare Zwischenreduktionen werden relativ zur tatsächlichen Quellenarbeit
bewertet, auch wenn Einsparungen anderswo das gesamte Kandidaten-Envelope
senken. Die Korrektur kann Kandidaten nicht künstlich verbilligen; direkt
reduzierte Quadrate und sinnvolle Entfernung redundanter äußerer Reduktionen
bleiben zulässig. Der erneute native Paketlauf nach dieser Änderung wurde
zur Entlastung des Hosts unterbrochen und gilt ausdrücklich nicht als grün.

### Quellzulassung der Scratch-Wiederverwendung

Die unabhängige Prüfung der isolierten Sandbox-Slices fand vier Fehler in
`JavaScratchAccess`: veränderte Schleifenkontrollen, geklammerte lokale
Schreibziele, geklammerte Array-Schreibziele und veraltete Werte bei erneut
entrollten lokalen Deklarationen. Alle vier Fälle wurden mit tatsächlich
kompiliertem Original und Kandidaten widerlegt; die Ergebnispaarungen waren
10/12, 7/8, 0/10 und 1/4. Die Korrektur sperrt veränderte Kontrollbindungen,
ordnet geklammerte Schreibzugriffe richtig zu und verwirft unbekannt gewordene
lokale Werte. Der mathematische `ScratchReuse`-Kern blieb unverändert.

Der abschließende fokussierte Lauf bestand **elf Tests ohne Fehler oder Skips**.
[Alle vier Fehlerläufe, der grüne Lauf und ihre Quellenidentitäten](https://github.com/carstenartur/sandbox/blob/87a7d00d842877820523a9e622175b07b27fcba8/docs/results/scratch-source-projection-2026-12-10/verification.json)
sind erhalten. Der [gehostete identische grüne Produktbaum](https://github.com/carstenartur/sandbox/tree/b1fe7c7334ee16e004cdd0f8c01431227efb204f)
bleibt vom späteren Evidence-Commit getrennt. Die alten Gesamt- und
Consumer-Läufe werden dadurch nicht nachträglich als Prüfungen des neuen
Adapters ausgegeben. Der native Assist-Test wurde in diesem Headless-Gate
nicht ausgeführt. Diese zusätzliche Quellprüfung erklärt auch, warum ein
korrekter mathematischer Speicherplan allein keine Java-Transformation freigibt.

## Integration

Die große Sandbox-Zusammenstellung ist ein Referenzzweig. Der bestehende
[Sandbox-Voraussetzungs-PR #2064](https://github.com/carstenartur/sandbox/pull/2064)
und die unabhängigen Regelsuche-PRs bleiben reguläre Reviewänderungen.
Folgende Sandbox-PRs werden gemäß Repository-Regel erst nach Integration
ihres Vorgängers direkt von aktualisiertem `main` abgezweigt. Die
Referenzzusammenstellung verändert keine Review- oder CI-Pflicht.
Der frühere HTTP-404-Befund bei #2064 bleibt als Fehlversuch erhalten. Die
aktive SWT-Prüfung wurde inzwischen ausdrücklich auf die offizielle
Eclipse-4.42-Releasekohorte mit passenden Quellen, nativen Binärdateien und
Platform-Buildinputs umgestellt. Sie wird nicht mit der historischen
Novemberkohorte gleichgesetzt. Der
[vollständige gehostete SWT-Lauf](https://github.com/carstenartur/sandbox/actions/runs/48583026560/job/149284678881)
bestand auf PR-Head `7ad14d84c3e1040a0d82ed29545047712227cd1f`, geprüftem
Merge `d7abfa087bee4463f8ab3be75f1975823780ec8e`: pro Phase 187 Berichte,
4.578 ausgeführte und 585 übersprungene Fälle, ohne Fehler oder veränderte
Test-/Skip-Identitäten. Beide vollständigen Upstream-Module, native GTK-
Ausführung und vier Methodenprüfungen mit falschen Kontrollmutanten sind
enthalten. Der erzeugte Lauf war offline; tatsächliche Runtime-JAR-Bytes
und berichtete Abhängigkeitskoordinaten stimmten zwischen beiden Phasen überein.

Der anschließend geprüfte #2064-Head `2d4c7e8fc97687bd0e39fd857a35d5f4a1f77a09` ergänzt die
[unveränderten Originalbelege](https://github.com/carstenartur/sandbox/tree/2d4c7e8fc97687bd0e39fd857a35d5f4a1f77a09/qa/math-optimization/results/2026-12-10-swt-release)
und repariert den veralteten Wrapper-Test, der noch den entfernten historischen
Cache-Schritt verlangte. Der fokussierte Wrapper-Vertrag bestand 58 Tests;
der vollständige CI-Lauf dieses Heads bestand anschließend 33 Checks bei
15 bedingten Skips. GitHub zeigte nur die fehlende externe Review als Sperre;
fachliche Prüfung und Review-Thread-Kontrolle waren abgeschlossen. Mit der
ausdrücklich für diesen PR erteilten Ausnahme wurde #2064 als
`301a4c9162235d5d33cbf26f38aae496f42078d7` integriert. Die Schutzregeln blieben
unverändert. Der ältere grüne SWT-Lauf und dieser spätere vollständige
Produktlauf behalten ihre getrennten Identitäten.
Historische Help-Aufnahmen behalten ihre tatsächliche SDK-Identität;
der neue SDK-Pin benennt diese Aufnahmen nicht nachträglich um.
