# Regelsuche · Gemeinsame Formelsuche im Java-Kern

Am 29. Dezember 2026 reproduzierten das Profil `SYMBOLIC_REGRESSION` und die gezielte Auswahl per `EnumSet` alle 33.456 gespeicherten Ergebnisse bei unveränderter Bereichszusage. Die Architekturänderung brachte **keinen zusätzlichen symbolischen Treffer und keinen Verlust** gegenüber der zuletzt geprüften Regel. Der Vergleich gilt für die Nachbearbeitung gespeicherter Formeln. Wie die gesamte Kandidatensuche unter einer Zeitgrenze abschneidet, bleibt eine andere Messfrage.

## Verwendung

Für eine neue Formelsuche reicht im SDK der Aufruf `RegelsucheDiscovery.equations().build().discover(x, y)`. Als Vorgabe dient `STANDARD`. Das folgende Beispiel setzt die symbolische Auswahl ein und schaltet die gemeinsame Skalierung gezielt ab.

```java
import de.regelsuche.math.algorithms.scientific.*;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.time.Duration;
import java.util.EnumSet;

// Innerhalb einer Methode mit double[][] x und double[] y
var engine = RegelsucheDiscovery.equations()
    .profile(SearchProfile.SYMBOLIC_REGRESSION)
    .disable(SearchCapability.JOINT_SCALE)
    .cpuBudget(Duration.ofSeconds(2))
    .build();

var result = engine.discover(x, y);
result.bestFormula().ifPresent(f -> System.out.println(f.expression()));
System.out.println(result.selectionReason());
result.plan().decisions().forEach(System.out::println);
```

Für eine gespeicherte `ScientificFormula` namens `model` verwenden die beiden geprüften Varianten dieselbe API. Der Aufrufer muss den positiven reellen Bereich bestätigen können. Ohne Zusage bleibt die Logarithmusregel gesperrt.

```java
var replay = RegelsucheDiscovery.equations()
    .capabilities(EnumSet.of(SearchCapability.JOINT_SCALE,
                             SearchCapability.RECIPROCAL_LOGS))
    .positiveRealReciprocals(positiveRealReciprocalsGuaranteed)
    .cpuBudget(Duration.ofSeconds(1))
    .build();
var selected = replay.refine(model, x, y).selected();
```

Für den zweiten Prüfweg ersetzt `.profile(SearchProfile.SYMBOLIC_REGRESSION)` die Zeile mit `.capabilities(...)`. Die Profilauswahl bringt unter anderem das Konstantenwörterbuch mit. Der explizite Weg setzt bei den Formeln an, auf denen die früheren Konstantenverbesserungen bereits angewandt wurden.

## Neun Änderungen

| Schritt | Umsetzung |
|---|---|
| 1. Bestand | Ein Verzeichnis ordnet alle 72 Fähigkeiten ihren Aufrufstellen, Phasen und Implementierungen zu. |
| 2. Gemeinsame Auswahl | `SearchCapability`, `SearchPhase` und `SearchRegistry` verbinden sieben Basisfamilien, 36 Optionen für Erzeugung, Anpassung, Auswahl und Diagnose, 22 Kandidatenanbieter und sieben Nachbearbeitungen. |
| 3. Profile | `STANDARD`, `SYMBOLIC_REGRESSION`, `SIGNAL_ANALYSIS`, `SYSTEM_IDENTIFICATION` und `EXPERIMENTAL` liefern Ausgangswerte. `capabilities` ersetzt die Auswahl, `overrides` ändert einzelne Modi gemeinsam. |
| 4. Umformungen | `FormulaRefinement` bündelt die Konstantenerkennung und die sechs Erweiterungen. Skalierung, zulässige Logarithmen und symbolische Konstanten können eine Ausgabe ersetzen. Wurzelfaktoren, ganzzahlige Relationen, fehlende Variablen und hochpräzise Exponentialterme liefern Diagnosen. |
| 5. Bewertung und Budget | Die Kandidaten stammen aus Anpassungsdaten. Das begrenzte Archiv entfernt identische Bäume. Zwei zurückgehaltene Teilmengen prüfen Änderungen bei der Neusuche. CPU- und Laufzeitgrenzen gelten für denselben Aufruf. Erzeugung und numerische Anpassung führen getrennte Arbeitszähler. |
| 6. Adaptive Auswahl | `AUTO` berücksichtigt unter anderem wechselnde Eingaben, Stichprobengröße, Gruppierung und Richtungswechsel im Zielsignal. Der Plan begründet jede Entscheidung. Die Laufdiagnose zeigt tatsächlich ausgeführte Stufen. Bis zu 16 Anbieter teilen sich den Aufruf. Explizite Anfragen haben Vorrang. |
| 7. Migration | Beide Überladungen von `discoverEquationsWithOutputPowers` bleiben im SDK mit `@Deprecated(since = "0.5.6", forRemoval = false)` und einem Verweis auf `equations().enable(SearchCapability.OUTPUT_POWERS)` erhalten. `EquationSearchConfiguration.toBuilder()` übernimmt Einstellungen und Anbieter für einen unabhängigen Lauf. |
| 8. Zugänge | SDK, `domains scientific list`, `domains scientific fit` und die Workbench unter `/static/scientific-search.html` verwenden den gemeinsamen Katalog. Die HTTP-Anfrage nutzt `/api/scientific-search`. |
| 9. Profilprüfung | Die drei gespeicherten Messreihen prüfen die Umformungen. 528 synthetische Kontrollen prüfen die fachlichen Grenzen. 25 kurze Suchen prüfen das Zusammenspiel der fünf Profile mit fünf unabhängigen Formelfamilien. |

Die frühere Rangliste ist über `result.run().result().ranked()` erreichbar. Einige Prädiktoren besitzen keinen transportablen Formelbaum. Dann bleibt das ausführbare Modell über `result.run().result().best()` verfügbar. Bei einer Messfolge mit gemeinsamem Restbudget bleibt `ConfiguredEquationSearch.Session` zuständig.

## Paarweiser Vergleich

Ausgangspunkt ist der damalige Stand mit den früheren Konstanten- und Logarithmusänderungen auf [PR 1813](https://github.com/carstenartur/Regelsuche/commit/4a8b3475e033a68af15abb6b1e64d9dcd2efbf2d). Pro Lauf sind 10.000 ERBench-Aufgaben und 1.152 interne Blindaufgaben enthalten. Die Tabelle vergleicht die bisherige eingeschränkte Regel mit der neuen API unter denselben Annahmen.

| Lauf | ERBench symbolisch alt → neu | Blind symbolisch alt → neu | ERBench numerisch | Blind numerisch | Gewinne / Verluste |
|---|---:|---:|---:|---:|---:|
| 1 | 3.473 → 3.473 | 529 → 529 | 4.515 | 654 | 0 / 0 |
| 2 | 3.472 → 3.472 | 526 → 526 | 4.514 | 651 | 0 / 0 |
| 3 | 3.469 → 3.469 | 526 → 526 | 4.513 | 651 | 0 / 0 |

Jede Ergebniszeile wurde einzeln verglichen. Die lokalen symbolischen ERBench-Treffer entsprechen im Mittel 34,713 %. Alle neun früheren Konstantengewinne und die sieben weiteren Gewinne bleiben enthalten. Sechs dieser sieben stammen aus den früher ausgewählten 20 Kandidaten. Die drei Wiederholungen betreffen dieselben Aufgaben.

### Einfluss der Bereichszusage

| Nachbearbeitung ab dem gespeicherten Stand mit den neun Konstantengewinnen | Lauf 1 | Lauf 2 | Lauf 3 |
|---|---:|---:|---:|
| `STANDARD` belässt jede Eingabe unverändert | 3.466 | 3.465 | 3.462 |
| Symbolisches Profil ohne Bereichszusage | 3.469 | 3.468 | 3.465 |
| Symbolisches Profil mit Bereichszusage | 3.473 | 3.472 | 3.469 |

Drei Gewinne stammen aus der gemeinsamen Skalierung. Vier weitere setzen `log(1/z) = −log(z)` voraus. Für diese Umformung müssen z und 1/z im gesamten beabsichtigten Bereich positiv, reell und endlich sein. Stichproben belegen das allein nicht. Deshalb bleibt die Zusage standardmäßig aus. Wer eine alte Konfiguration mit Zusage durch eine ohne Zusage ersetzt, erhält auf diesen Daten vier symbolische Treffer weniger je Lauf. Die Blind- und die numerischen Treffer bleiben unverändert.

### Was geprüft wurde

- Die 33.456 Ergebniszeilen ergeben 11.198 unterschiedliche Paare aus Eingabe und Formel. Für alle 11.152 Trainingsmatrizen wurde der SHA-256-Wert geprüft. 11.115 Paare durchliefen die Java-Nachbearbeitung. Der Adapter übernahm 83 nicht unterstützte Paare unverändert.
- Pro Nachbearbeitung galt eine Sekunde CPU-Zeit des aufrufenden Threads. Keine Prüfung lief ab. Die Auswahl erhielt weder Referenzformeln noch Bewertungsflags. Die 35 früheren Änderungen der Konstanten wurden aus den ursprünglichen Formeln separat reproduziert.
- Für die 14 Änderungen der eingeschränkten Regel und die neun früheren Konstantengewinne prüfte der Originalauswerter die beiden Seiten jeweils zweimal. Alle 92 Bewertungen stimmten mit den archivierten Werten überein. Für identische übrige Ausgaben gelten die gespeicherten Wertungen. Die numerische Prüfung nutzt externe Punkte mit einer Toleranz von 1e-8 + 1e-6 mal Betrag des Zielwerts.
- 384 Kontrollfälle zu Logarithmen und Skalierungen sowie 144 Kontrollen mit Vielfachen von π, e, √2 und √3 bestätigten die erwartete Auswahl. Auf 33.792 separaten Prüfpunkten gab es keine Toleranzverletzung.

## Kleine unabhängige Suchen

Die Beispiele umfassen eine Gerade, eine quadratische Funktion, einen verschobenen Kehrwert, eine harmonische Schwingung und eine gedämpfte Schwingung. Je Fall standen 96 Beobachtungen und 96 getrennte Prüfpunkte bereit. Jedes Profil erhielt nach einer Aufwärmrunde dasselbe kooperative Limit von 750 ms Thread-CPU-Zeit. Die Reihenfolge wechselte je Familie.

| Profil | Numerisch erfolgreiche Familien | Abbruch wegen Zeitlimit |
|---|---:|---:|
| STANDARD | 4 von 5 | 0 |
| SYMBOLIC_REGRESSION | 4 von 5 | 0 |
| SIGNAL_ANALYSIS | 5 von 5 | 0 |
| SYSTEM_IDENTIFICATION | 5 von 5 | 0 |
| EXPERIMENTAL | 5 von 5 | 5 |

Die gedämpfte Schwingung fehlte anfangs auch bei der Systemidentifikation. Nach Aktivierung der dynamischen Signaldiagnose auf geeigneten Daten sank der größte Fehler in dieser Familie von rund 0,88 auf unter 5 × 10⁻¹⁵. Diese Familie diente damit zur Kalibrierung. Die kleinen Suchen messen numerische Vorhersage, keine symbolische Recovery. Das Experimentalprofil erreichte bei allen fünf Aufgaben die Abbruchgrenze. Laufende Schritte und notwendige Prüfungen führten zu gemessenen CPU-Zeiten bis 914,4 ms. Ein harter Zeitvergleich lässt sich daraus nicht ableiten.

Der [aktuelle Vergleich](../inverse-refinement-20261229/README.md) prüft die nächste Ausbaustufe mit individuellen CPU-Grenzen.
