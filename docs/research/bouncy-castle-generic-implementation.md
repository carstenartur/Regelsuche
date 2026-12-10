# Bouncy Castle: generische Umsetzung und belastbare Auswahl

Untersuchung und Umsetzung vom 10. Dezember 2026. Alle aktuellen
Bouncy-Castle-Versuche beziehen sich auf
[`bcgit/bc-java@156bb51e`](https://github.com/bcgit/bc-java/tree/156bb51e412b7a2d087282b0fd53c2122a2653ef).
Diese Übersicht verbindet die neuen Rechenpläne, ihre Java-Quelladapter,
vollständige Consumer-Versuche und die ausdrücklich verworfenen Varianten.
Die Fortschreibung trennt zusätzlich die allgemeinen Optimizer- und
Discovery-Einstiege vom ursprünglichen Satz einzelner Kern-/SDK-Aufrufe.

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
| Barrett-Restbildung | Implementierter Kernbeleg für zwei Korrekturen und SDK-Projektion aus dem tatsächlichen Argumentbereich | Der neue Quelladapter bindet einen geschlossenen Java-Helfer an diesen Beleg. Erster fokussierter Gate bestanden; gemeinsamer SDK-Pin und native Qualifikation stehen noch aus. |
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
unterstellten Grenzen. Der erste fokussierte Quelladapter-Gate ist bestanden,
der gemeinsame SDK-Pin und die native Qualifikation stehen noch aus. Der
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
bereits integriert. [Arbeitspuffer #1622](https://github.com/carstenartur/Regelsuche/pull/1622),
[skalare Reduktion #1624](https://github.com/carstenartur/Regelsuche/pull/1624)
und [allgemeine Computation-Potenzen #1625](https://github.com/carstenartur/Regelsuche/pull/1625)
sind noch offen und durchlaufen CI. Die Programm-/Web-/Rational- und
Computation-Provider-/Archiv-Slices sind hier im Referenzbaum zusammengeführt;
das ist keine weitere normale PR
und keine Mergefreigabe.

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
darf vorhandene Vorschläge unvollständig zurückgeben. Die Integration dieses
Dokuments führte keinen neuen Reactor-Build aus.

Für die Barrett-Erweiterung bestehen getrennt zehn Kern-/SDK-Tests und der
erste Sandbox-Quelladapter-Gate mit zwölf Tests. Die umbenannten Quellen
decken die Moduli 43, 45 und 59, manipulierte Metadaten und Korrekturen,
offene Argumentbereiche und eine bei Apply veränderte Abhängigkeitsquelle ab.
Diese Einzelbelege ersetzen weder einen neuen gemeinsamen SDK-Build noch
die ausstehende native Qualifikation des neuen Pins und belegen keinen
Laufzeitvorteil.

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

Der aktuelle #2064-Head `2d4c7e8fc97687bd0e39fd857a35d5f4a1f77a09` ergänzt die
[unveränderten Originalbelege](https://github.com/carstenartur/sandbox/tree/2d4c7e8fc97687bd0e39fd857a35d5f4a1f77a09/qa/math-optimization/results/2026-12-10-swt-release)
und repariert den veralteten Wrapper-Test, der noch den entfernten historischen
Cache-Schritt verlangte. Der fokussierte Wrapper-Vertrag bestand 58 Tests;
der neue vollständige CI-Lauf und reguläre Review-/Mergepflichten bleiben
eigenständig. Der grüne SWT-Nachweis wird nicht als vollständiger grüner
Produktlauf dieses späteren Heads ausgegeben.
Historische Help-Aufnahmen behalten ihre tatsächliche SDK-Identität;
der neue SDK-Pin benennt diese Aufnahmen nicht nachträglich um.
