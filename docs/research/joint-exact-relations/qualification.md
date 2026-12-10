# Lokale Qualifikationsquittung

Stand: 10. Dezember 2026. Basis: `c674668d8a212c36978925e6b56763a81a9a4129`.
Gemessen im isolierten Arbeitsbaum `regelsuche-relations` mit Java 25 und Maven 3.9.16.

## Reguläre Maven-Qualifikation

Alle Versionen aus den unveränderten Parent-Pins; keine Versionsüberschreibung, kein Download. Fehlende exakt gepinnte Cache-Einträge wurden vor dem finalen Lauf aus vorhandenen, anhand ihrer Prüfsummen kontrollierten lokalen Beständen ergänzt. Die vorherigen SDK-Abbrüche waren Offline-Auflösungsfehler, keine bestandenen SDK-Tests.

```bash
export JAVA_HOME=/workspace/scratch/946b115cffd4/runtime/jdk25-qualified
export PATH="$JAVA_HOME/bin:/workspace/scratch/946b115cffd4/runtime/apache-maven-3.9.16/bin:$PATH"
export MAVEN_OPTS='-Xmx768m -XX:-UsePerfData'
mvn -B -o -Dmaven.repo.local=/workspace/scratch/946b115cffd4/runtime/m2-sdk-general-1 \
  -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=PolynomialSequenceRelationsTest,JointPolynomialSequenceRelationsTest,AlgebraicModularSeriesTest,ExactSequenceDiscoveryTest,PolynomialSequencePortfolioTest test
```

Die neuen mathematischen Klassen und Tests sowie Discovery-/SDK-Quellen wurden in den zusätzlichen Maven-Ausführungen mit `-Xlint:all -Werror` übersetzt. 23 mathematische Tests und vier SDK-Tests bestanden; alle zwölf Reaktormodule waren erfolgreich. Auszug aus dem unveränderten finalen Log:

```text
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.405 s -- in de.regelsuche.math.algorithms.sequence.PolynomialSequenceRelationsTest
joint-panel row=0 joint=UNIQUE jointWork=126091 single=FOUND singleWork=117000 jointHit=true singleHit=true
joint-panel row=1 joint=UNIQUE jointWork=591830 single=FOUND singleWork=608572 jointHit=true singleHit=true
joint-panel row=2 joint=UNIQUE jointWork=312267 single=FOUND singleWork=322874 jointHit=true singleHit=true
joint-panel row=3 joint=AMBIGUOUS jointWork=638937 single=NO_MATCH singleWork=667852 jointHit=false singleHit=false
joint-panel row=4 joint=AMBIGUOUS jointWork=638655 single=NO_MATCH singleWork=667890 jointHit=false singleHit=false
joint-panel row=5 joint=AMBIGUOUS jointWork=638817 single=NO_MATCH singleWork=667830 jointHit=false singleHit=false
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.254 s -- in de.regelsuche.math.algorithms.sequence.JointPolynomialSequenceRelationsTest
cartier p=2 alpha=1 states=5 work=143
cartier p=2 alpha=2 states=6 work=464
cartier p=2 alpha=3 states=15 work=5315
cartier p=3 alpha=2 states=26 work=12091
cartier p=5 alpha=1 states=8 work=781
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.117 s -- in de.regelsuche.math.algorithms.sequence.AlgebraicModularSeriesTest
[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0
[INFO] --- compiler:3.15.0:testCompile (exact-sequence-strict-main) @ regelsuche-discovery ---
[INFO] --- compiler:3.15.0:testCompile (exact-sequence-strict-main) @ regelsuche-discovery-sdk ---
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.360 s -- in de.regelsuche.sdk.discovery.PolynomialSequencePortfolioTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.128 s -- in de.regelsuche.sdk.discovery.ExactSequenceDiscoveryTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  29.979 s
```

## Native Komplexitätsentscheidung

Verwendet wurde der vorhandene native Extraktor 0.1.10, Release-Commit `b409bed957c31d63ce7b6ef37205890f0f0ebd9a`, mit exakt gepinntem JDT 3.41.0. Der öffentliche `AiKnowledgeRunner.analyze` wurde über den vorhandenen `NativeComplexityMain` aufgerufen. Anschließend wurde der unveränderte `ComplexityHotspotReportMain` aus diesem Arbeitsbaum kompiliert und gegen `config/quality/complexity-hotspots.json` ausgeführt. Alle drei JVM-Schritte liefen nacheinander mit 512 MiB Heap. Das ist keine Behauptung eines vollständigen Gradle- oder AI-Knowledge-Lebenszyklus.

```text
complexityHotspotStatus=PASSED
complexityHotspotCount=17
violations=[]
activeExceptions=[]
```

Der erste native Lauf fand zwei neue Hotspots: `construct` mit kognitiver/zyklomatischer Komplexität 43/30 und `frontier` mit 59/19. Nach fachlicher Zerlegung meldet derselbe native Extraktor:

| Methode | Kognitiv | Zyklomatisch |
| --- | ---: | ---: |
| `AlgebraicModularSeries.construct` | 3 | 4 |
| `AlgebraicModularSeries.primePower` | 9 | 8 |
| `AlgebraicModularSeries.requireBranch` | 14 | 11 |
| `AlgebraicModularSeries.prepareCartier` | 4 | 4 |
| `AlgebraicModularSeries.closeStates` | 7 | 5 |
| `AlgebraicModularSeries.cartierSuccessors` | 4 | 4 |
| `JointPolynomialSequenceRelations.validateAndForecast` | 26 | 19 |
| `JointPolynomialSequenceRelations.frontier` | 9 | 6 |
| `JointPolynomialSequenceRelations.retainExact` | 7 | 6 |
| `JointPolynomialSequenceRelations.extendFrontier` | 11 | 8 |
| `JointPolynomialSequenceRelations.jointRoots` | 29 | 17 |

Die abschließende Strategie-Codeverweisprüfung und `git diff --check` bestanden. Das Prüfen des Index erforderte im sparsamen Arbeitsbaum zusätzlich die unveränderte, referenzierte Datei `docs/research/erbench/extrapolation-stress/audit.py` aus der Basis.

## Quellbindung (SHA-256)

Diese Hashes binden die ausgeführte Qualifikation an die Produktions-/Testquellen und die unveränderte Komplexitätspolitik.

| Datei | SHA-256 |
| --- | --- |
| `regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/PolynomialSequenceRelations.java` | `63c3dbfe694bc94f138c2ca9a675e1010eefd71ad46bbbaabb01565d8448bc69` |
| `regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/JointPolynomialSequenceRelations.java` | `79de261f25786a8070c443c8679b05c32871b4a7c9cf7f79f1a3f29e447b9de1` |
| `regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/AlgebraicModularSeries.java` | `722bb6e114935bb6770e30493bd2c6ca0d44ba13590ebda366bcf0c0be3d3a88` |
| `regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/JointPolynomialSequenceRelationsTest.java` | `6c6b76d3303e086f421286f1322b5fbf02dee3b6cb453d339c30a1c48065db40` |
| `regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/sequence/AlgebraicModularSeriesTest.java` | `fcd253301b58ec33bce772c654ce2dedcc04878d8b776c441b0043c94ce00c0a` |
| `regelsuche-discovery/src/main/java/de/regelsuche/discovery/scientific/ExactSequenceDiscovery.java` | `fc8c229882e2c14c991edc0d49315ebaf85a82a089c5241bb7aa4ac04b39378f` |
| `regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ExactSequenceDiscovery.java` | `8dfabe975a61bae583ccb29bf4cea35aeb76bf938f83120a36de5f56647bacb2` |
| `regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java` | `29c2acc9cb8ca85d72fc92e39336d3e9968e5f6a79be2ef26fba94eae3def263` |
| `regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ExactSequenceDiscoveryTest.java` | `562b09fd7c4723b104e09ae8a3949a089013535aff1c9d7b6be260c660cfdb01` |
| `regelsuche-math-algorithms/pom.xml` | `a8c51e6bcdb460950882cd4c4cab881aa53d8c2ed1d61d7535a8edc954929616` |
| `regelsuche-discovery/pom.xml` | `ebdc1f36919855b3359ad6f39203b7512026d0d873a499d8a17c0bae1b43de9e` |
| `regelsuche-discovery-sdk/pom.xml` | `a983a99958fdf817a7165d693dbf3549f52c64494b03c002f0f91184a47c8823` |
| `config/quality/complexity-hotspots.json` | `67cfc003891fcb8765a0d9999ce68fe4d65f357d189af21d099d6e3dbb3b50d4` |

## Aufbewahrte vollständige lokale Ausgaben

- Maven: `/tmp/regelsuche-relations-sdk-final.log`.
- Initiale native Ablehnung: `/tmp/regelsuche-relations-hotspots-initial/` und zugehöriges `.log`.
- Finale native Messung: `/tmp/regelsuche-relations-hotspots-refactored/ai-knowledge/complexity.json`, `classes.json` und `reports/complexity-hotspot-report.json`.
- Die vollständigen lokalen Ausgaben sind reproduzierbare Arbeitsartefakte. Der versionskontrollierte Bericht erhält die inhaltlichen Ergebnisse und die Quellbindung; er behauptet keinen öffentlichen Wettbewerbslauf.

## Integration mit aktuellem Main am 10. Dezember 2026

Der PR-Stand `efcb3c2c29d553135b87df7e2a241b7a08abcacd` wurde mit
`main@e5b452111e1ed0d8057cc34e811ac760b6825235` zusammengeführt. Die beiden
manuellen Konflikte betrafen ausschließlich zusätzliche strenge
Compiler-Ausführungen in den Discovery- und Discovery-SDK-POMs. Beide
Ausführungen einschließlich aller Produktions- und Test-Includes bleiben
erhalten. Die mathematischen Produktions- und Testquellen dieses PRs sind
gegenüber dem bisherigen PR-Stand unverändert.

Auf dieser Integration bestand der Java-25-/Offline-Maven-Reaktor über zwölf
Module. Die ursprüngliche fachliche Auswahl führt inzwischen 28 Tests aus;
der zusätzliche Test zur begrenzten Eingabeprüfung erklärt die Differenz zur
historischen 27-Test-Quittung oben. Hinzu kommen zwei erfolgreiche
`RecursiveFormulaDiscoveryTest`-Fälle aus Main. Insgesamt meldete Maven
31 Fälle: **30 bestanden, keine Fehler, ein bedingt ausgelassener Fall**.
Der unveränderte `RecursiveFormulaStudyTest` verlangt ausdrücklich
`-Drecursive.study=true` und wurde in dieser Integrationsprüfung nicht als
erneuter Leistungsvergleich ausgeführt.

Der Befehl entspricht der obigen Maven-Qualifikation mit den zusätzlich
ausgewählten Klassen `RecursiveFormulaDiscoveryTest,RecursiveFormulaStudyTest`.
Beide `exact-sequence-strict-main`-Ausführungen sowie
`scientific-equation-strict-main`, `scientific-discovery-strict-main` und die
strengen Testausführungen sind im erfolgreichen Buildprotokoll nachgewiesen.
Die Prüfung aller 599 Strategie-Codeverweise und `git diff --check` bestanden.
Dieser lokale Integrationslauf ersetzt nicht die vollständige GitHub-CI auf
dem anschließend veröffentlichten Integrationscommit.
