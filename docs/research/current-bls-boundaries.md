# Aktuelles BLS: Quellbelege, Beobachtungen und abgelehnte Kandidaten

Stand der Untersuchung: 10. Dezember 2026. Referenz ist
`bcgit/bc-java@156bb51e412b7a2d087282b0fd53c2122a2653ef`.
Das aktuelle `Fp2Element` speichert Montgomery-Limbs in einem `int[]`.
Frühere Belege für eine Darstellung mit BigInteger-Feldern werden deshalb
nicht auf diesen Stand übertragen.

## Hypothesen und Umsetzungsstand

| Ansatz | Umgesetzt | Freigabegrenze |
| --- | --- | --- |
| Exakte binäre Aufruffolge bei festem Exponenten | Generischer `OrderedPowerTrace`, SDK und Sandbox-Quellreplay mit Apply/Undo | Keine Feldgesetze nötig; die ursprünglichen Multiplikationen und Quadrierungen einschließlich der letzten Quadrierung bleiben erhalten |
| Fensterketten mit weniger Multiplikationen | Konkreter Fünfbit-Kandidat im aktuellen `Fp2Element`; bestehendes generisches Monoid-Portfolio unverändert | Die Verknüpfung des mathematischen Monoidbelegs mit dem aktuellen Java-Limb-Code fehlt |
| Gemeinsame Potenzen und Nenner `H²`, `H³` | Konkreter G2-Map-Kandidat; unabhängige Kontrollen der alten Koeffiziententabellen, Inversen und Singularität | Keine neue automatisch zugelassene Fp2-Feldregel |
| Normwurzel an der Dekompressionsgrenze | Konkreter Kandidat verwendet die bereits vorhandene Normwurzel aus dem Hash-Code; tatsächliche Vorzeichenauswahl bleibt nachgelagert | `sqrtOrNull()` behält seine exakte öffentliche Wurzelwahl; keine pauschale Gleichsetzung beliebiger Wurzeln |
| Projektiver Transport durch Map, Addition und Kofaktor | Konkreter aktueller Kandidat mit RFC- und projektiven Vergleichstests | Nach der Messung nicht ausgewählt |

Sandbox kann eine größere exakte Aufruffolge ausdrücklich zur Messung
vorbereiten. Die automatische Auswahl begrenzt die Summe der erzeugten
Run-Blöcke dagegen generisch auf 16. Der aktuelle BLS-Vorschlag erzeugt 721
Blöcke und wird automatisch mit `ORDERED_POWER_EXPANSION_LIMIT` abgewiesen.
Die Grenze verwendet weder Bibliotheksnamen noch Quellenhashes. Der
vorbereitete Kandidat durchläuft trotzdem Quellbeleg, Kompilierung,
Apply/Undo, 35 exakte Wurzelvergleiche und 32 vorzeichenbehaftete
Dekompressionsvergleiche.

Die Konstantenableitung des skalaren Quelladapters akzeptiert jetzt auch
begrenzt ausgewertete Subtraktion des tatsächlichen JDK-BigInteger. Ein
ähnlich benannter undurchsichtiger Aufruf bleibt ausgeschlossen. Das
beseitigt die erste Quelleingangsgrenze `(P - 3) / 4` im aktuellen
Normwurzelprogramm. Der nächste konkrete Abbruch liegt bei vorzeitigen
Rückgaben in einem Zweig. `P.subtract(c)` an der Factory-Grenze benötigt
zusätzlich das passende Argument über kanonische Werte.

## Befunde vollständiger Consumer

Die folgenden JMH-Vergleiche wurden in einem abgesprochenen ruhigen Fenster
mit Java 25.0.5, zwei Forks, je drei Aufwärm- und fünf Messiterationen von
500 ms durchgeführt. Jeder Fork prüft zunächst 16 vorbereitete Eingaben,
gleiche Ausgaben, unveränderte Eingaben sowie Bytecode-/Eingabebelege. Der
öffentliche Prüfschlüssel ist bei der Signaturprüfung bereits vorbereitet;
Initialisierung des Signierers, Nachricht, Signaturparsing und
`verifySignature` liegen innerhalb des gemessenen Aufrufs.

| Kandidat / vollständiger Consumer | Zeit vorher → nachher, µs | Allokation vorher → nachher, Byte/Aufruf | Einordnung |
| --- | ---: | ---: | --- |
| Fenster / Dekompression und erneute Kompression | 895,79 → 653,44 | 549.408 → 321.882 | Lokal −27,05 % Zeit und −41,41 % Allokation |
| Normwurzel / Dekompression und erneute Kompression | 890,39 → 108,22 | 549.418 → 17.202 | Lokal −87,85 % Zeit und −96,87 % Allokation |
| Normwurzel / Signaturprüfung | 8.729,55 → 7.949,48 | 9.215.065 → 8.675.951 | −5,85 % Allokation; Zeitintervalle überlappen |
| Gemeinsamer Nenner / Hash von 32 Byte und Kompression | 1.253,61 → 1.181,01 | 771.893 → 758.192 | Kandidat; Zeit- und Allokationsintervalle überlappen |
| Gemeinsamer Nenner / Hash von 256 Byte und Kompression | 1.258,84 → 1.237,07 | 771.003 → 757.665 | Kandidat; Zeit- und Allokationsintervalle überlappen |

Die Allokationsfehler der Nennervergleiche betragen ungefähr 14–15 KB und
sind damit so groß wie der beobachtete mittlere Unterschied. Daraus wird
kein gesicherter Allokationsgewinn abgeleitet. Die Allokationsintervalle der
Normwurzel bei der vollständigen Signaturprüfung sind dagegen getrennt.
Dies bleibt ein lokaler Befund für eine JVM und einen Quellstand.

Zwei nicht ausgewählte Versuche bleiben im Datensatz. Die exakte
Aufruffolge erhöhte bei Dekompression die mittlere Allokation um 0,51 %;
ihre vorläufige Zeit war 9,69 % schlechter. Der projektive Transport
benötigte gegenüber dem Nenner-Kandidaten 7,85 % mehr Allokation; seine
vorläufige Zeit war 14,97 % schlechter. Diese Zeitmessungen liefen parallel
zu Kompilierung und tragen ausdrücklich den Status explorativ.

## Konsequenzen für die generische Weiterentwicklung

1. **Die Normwurzel an der tatsächlich beobachteten Grenze ist die erste
   Priorität.** Sie hat den stärksten lokalen Nutzen und einen sichtbaren
   Allokationseffekt im vollständigen Verifikationsaufruf. Ein generischer
   Adapter muss die ursprüngliche Wurzelrechnung, Normrelation, exakte
   Vorzeichenbeobachtung und den gesamten Factory-/Initialisierungspfad
   belegen. Die neue Dekompression initialisiert den Hash-Typ bei erster
   Nutzung; die Messungen erfassen diesen zusätzlichen Kaltstart nicht.
2. **Limb-Belege müssen tatsächliche Java-Operationen erklären.** Benötigt
   werden Wortbereiche, Carry-Additionen und Produkte, modulare
   Interpretation und nachgewiesene private Arrays. Eine finale
   Arrayreferenz ist kein Beleg unveränderlicher Inhalte. Der vorhandene
   [Montgomery-Vertrag](montgomery-schedules.md) belegt sein mathematisches
   Modell; er ersetzt die Java-Quellbrücke nicht.
3. **Kontrollflussäquivalenz und Nutzen getrennt entscheiden.** Der neue
   Aufruffolgenbeleg ist auch für mutable, aliasierende, werfende und
   nichtassoziative Wertoperationen brauchbar. Er gestattet keine
   Umklammerung und spart keine Feldoperationen. Eine gültige Spezialisierung
   kann nach vollständiger Messung verworfen werden.
4. **Projektive Formeln nicht pauschal bevorzugen.** Der aktuelle Backend-
   und Aufruferkontext macht aus weniger Inversionen noch keinen geringeren
   Gesamtaufwand. Das negative Ergebnis bleibt ein Selektionsbefund.

## Nachvollziehbare Artefakte

Der Sandbox-Bericht und die kompletten Belege liegen unter
`qa/math-optimization/results/2026-12-10-current-bls/`. `measurements.json`
enthält sämtliche 13 Vergleiche mit Zeit- und Allokationsintervallen;
`provenance.json` bindet die vier Produktionskohorten an Quellen und
Bytecode. `evidence.zip` enthält rohe JMH-Ausgaben, Aufrufprotokolle,
vorbereitete Eingaben, die gemessenen Overlay-Klassen und Testbelege.
SHA-256 des Archivs:
`5300741bcf5134a6d2397961645c056a0c174162aa96b40515ac9333c34e1f71`.

Sandbox-Commit `4fec650` enthält die JGit/Maven/JUnit-Reproduktion der vier
manuellen Kandidaten. Dabei laufen 27/12/41/12 Tests der jeweiligen
Einzelkohorten und 54 Tests der gewählten Kombination Fenster + Nenner +
Normwurzel. Alle neu erzeugten Produktionsklassen der vier Einzelvarianten
sind bytegleich mit den tatsächlich gemessenen Klassen. Die lokalen
Bouncy-Castle-Kandidaten sind `0aeb335`, `f20ef6f`, `6e3c0cd` und
`374411d`; ihre vollständigen Hashes und komprimierten Unified-Patches
stehen im Sandbox-Bericht beziehungsweise in den Fixtures. Die gemessene
Norm-Kohorte enthält keine Fensteränderung, die projektive Messung benutzt
die Nenner-Kohorte als Referenz. Diese manuellen Artefakte sind keine
Freigabe einer automatischen Bereinigung.
