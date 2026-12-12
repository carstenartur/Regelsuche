# Consumer-Audit zu HybridSR, SCoPe und inverser Dynamik

## Umfang und Ergebnis

Am 12. Dezember 2026 wurden die unten genannten Standardbranches, Dateien und
PR-Metadaten erneut lesend geprüft. Der Audit unterscheidet vorhandene
Regelsuche-Aufrufe von einer nachgewiesenen Verwendung der drei neuen
Methodenfamilien. Es wurden keine Consumer gebaut, Benchmarks ausgeführt,
Hardware angesteuert oder Consumer-Repositories verändert.

**Befund:** Die geprüften Aufrufpfade nutzen Messplanung oder semantisch geprüfte
Programmoptimierung. Sie liefern keinen Beleg für einen unmittelbar passenden,
noch fehlenden Aufruf der neuen HybridSR-, SCoPe- oder inversen Dynamikfunktionen.
Der Audit ist keine vollständige Abwesenheitsprüfung aller Funktionen in den
fünf Repositories und kein Nachweis zusätzlicher Produktverbesserungen.

## Geprüfte Quellstände

Die SHA bezeichnet den beim Audit beobachteten HEAD des Standardbranches.
Dateilinks sind auf diesen Stand festgelegt; spätere Branchänderungen verändern
den hier dokumentierten Befund nicht.

| Repository | Branch | Geprüfter HEAD |
|---|---|---|
| Audio Analyzer | `master` | `50c21a8b3ec6b343bb2eba68488ae6275090aec8` |
| Fresnel | `main` | `77002d2fd1f9801ea85d8c826fb54bf91431cad8` |
| Photographer | `main` | `dd6711648438b78a70957c125d181dbf53f57597` |
| Sandbox | `main` | `8a67038e788bcde01fe4bfde927a26c2cce4a1c5` |
| Taxonomy | `main` | `fcab7f249b2672043d552bf6e8e6b6ac5ce49d5e` |

## Gelesene Consumerpfade

### Audio Analyzer

Die gelesene [DelayTable.java](https://github.com/carstenartur/audio-analyzer/blob/50c21a8b3ec6b343bb2eba68488ae6275090aec8/audio-experimental-acoustic/src/main/java/org/hammer/audio/experimental/acoustic/design/DelayTable.java)
berechnet gerundete Direktweg-Laufzeitdifferenzen für diskrete Quellpunkte und
Mikrofonpaare. `search(...)` ruft `MeasurementPlanning.selectColumns(...)` auf,
`score(...)` ruft `MeasurementPlanning.scoreColumns(...)` auf. Die zusätzliche
Durchsicht von Ausschnitten aus [measurement-design.md](https://github.com/carstenartur/audio-analyzer/blob/50c21a8b3ec6b343bb2eba68488ae6275090aec8/docs/measurement-design.md)
bestätigt den begrenzten Gitter- und Fehlermodellvertrag.

[PR 410](https://github.com/carstenartur/audio-analyzer/pull/410) wurde am
12. Dezember 2026 um 11:20 UTC gemergt; Merge-Commit
`dd2c7d4b3486096d623c2d974b917d1ce5ff89b5`. Java 25 und
`regelsuche-optimization-sdk:0.5.5-preview.2` sind damit auf dem geprüften
Standardbranch vorhanden. Ein früherer Status als offene Migration ist überholt.
Die gelesene Klasse enthält keinen Aktuatorvertrag, zeitabhängigen bekannten
Antrieb oder Oszillator, an den der neue inverse Entwurf direkt anschließt.

### Fresnel

Die gelesene [RobustLightBundle.java](https://github.com/carstenartur/Fresnel/blob/77002d2fd1f9801ea85d8c826fb54bf91431cad8/measurement-core/src/main/java/org/fresnel/measurement/photometry/RobustLightBundle.java)
erzeugt kalibrierte Beleuchtungskandidaten, verwendet
`MeasurementPlanning.Light.decimal(...)` und wählt mit
`MeasurementPlanning.selectLights(...)` einen robusten Sechserplan. Der
ZIP-Export enthält den Plan und seine ausgewählten Licht-IDs. In den geprüften
Ausschnitten aus [display-photometric-stereo.md](https://github.com/carstenartur/Fresnel/blob/77002d2fd1f9801ea85d8c826fb54bf91431cad8/docs/plugins/display-photometric-stereo.md)
ist der vorhandene Benutzerpfad
`POST /api/measurements/display-photometric-stereo/robust-candidates` dokumentiert.

[PR 229](https://github.com/carstenartur/Fresnel/pull/229) wurde am
12. Dezember 2026 um 11:49 UTC gemergt; Merge-Commit
`c765720f8409a479e291174544f008b0ff2d3eb7`. Java 25 und
`regelsuche-optimization-sdk:0.5.5-preview.2` sind bereits eingebunden.
Der geprüfte Pfad löst eine endliche kalibrierte Messauswahl. Er enthält keine
zeitgekoppelte Steuerungsaufgabe oder symbolisch zu lösende Differentialgleichung.

### Photographer

Gelesen wurden [FocusStackCoverage.java](https://github.com/carstenartur/Photographer/blob/dd6711648438b78a70957c125d181dbf53f57597/app/src/main/java/com/photographer/focusstack/analysis/service/FocusStackCoverage.java),
[DitherCalibrationPlanner.java](https://github.com/carstenartur/Photographer/blob/dd6711648438b78a70957c125d181dbf53f57597/astro-core/src/main/java/com/photographer/focusstack/astro/DitherCalibrationPlanner.java)
sowie die POMs von [Root](https://github.com/carstenartur/Photographer/blob/dd6711648438b78a70957c125d181dbf53f57597/pom.xml),
[app](https://github.com/carstenartur/Photographer/blob/dd6711648438b78a70957c125d181dbf53f57597/app/pom.xml)
und [astro-core](https://github.com/carstenartur/Photographer/blob/dd6711648438b78a70957c125d181dbf53f57597/astro-core/pom.xml).
Die Fokusabdeckung ruft `MinimumCover.solve(...)` direkt auf. Die Ditheranalyse
verwendet `EffectiveResistance.maximum(laplacian, sky)` und `Fraction` für das
additive Himmels-/Detektormodell. Die Eingaben sind Mengen beziehungsweise Graphen.

Beide Module verwenden weiterhin `regelsuche-measurement-core:0.5.5-preview.1`
mit Repository-Pin `251c2aa9419902e606234f00cfe219707d7a244b`. Eine bereits
erfolgte Migration auf `MeasurementPlanning` und Preview 2 ist für diesen HEAD
falsch. Die [Messanwendungsdokumentation](measurement-applications.md) ist
entsprechend korrigiert. Eine Umstellung auf die vorhandenen SDK-Einstiege
`minimumCover` und `maximumContrast` wäre Schnittstellenvereinheitlichung;
sie belegt keinen zusätzlichen Nutzen der drei untersuchten Methodenfamilien.

### Sandbox

Gelesen wurden [JavaComputationTask.java](https://github.com/carstenartur/sandbox/blob/8a67038e788bcde01fe4bfde927a26c2cce4a1c5/sandbox_math_cleanup/src/org/sandbox/jdt/internal/corext/fix/math/JavaComputationTask.java),
[MathSearchDerivation.java](https://github.com/carstenartur/sandbox/blob/8a67038e788bcde01fe4bfde927a26c2cce4a1c5/sandbox_math_cleanup/src/org/sandbox/jdt/internal/corext/fix/math/MathSearchDerivation.java),
die [Modulbeschreibung](https://github.com/carstenartur/sandbox/blob/8a67038e788bcde01fe4bfde927a26c2cce4a1c5/sandbox_math_cleanup/README.md)
und die [Bibliotheksqualifikation](https://github.com/carstenartur/sandbox/blob/8a67038e788bcde01fe4bfde927a26c2cce4a1c5/sandbox_math_cleanup/lib/README.md).
`numericRequest(...)` erzeugt einen `OptimizationRequest` mit
`SafetyProfile.PRESERVE_JAVA`, ursprünglicher Auswertungsfolge und expliziten
Annahmen. Die Ableitungsanzeige verarbeitet erhaltene SDK-Zeugen und verwendet
`ComputationOptimizer.prepare(...)`. Der dokumentierte Regelsuche-Pin ist
`d6187057d41058ffcc3994156e245424524ca775`, Version `0.5.5-SNAPSHOT`.

Der bestehende Adapter ist ein konkreter Verbraucher geprüfter Optimierung.
Ein numerischer Formelfit allein liefert seine benötigten Nachweise für
Java-Semantik, Überlauf, Ausnahmen und Seiteneffekte nicht. Aus dem vorhandenen
Optimierungsaufruf folgt daher kein direkter Anschluss der neuen Discovery-
oder inversen Dynamikfunktionen.

### Taxonomy: begrenzte Prüfung

Gelesen wurden ausschließlich [README.md](https://github.com/carstenartur/Taxonomy/blob/fcab7f249b2672043d552bf6e8e6b6ac5ce49d5e/README.md)
und die [Root-POM](https://github.com/carstenartur/Taxonomy/blob/fcab7f249b2672043d552bf6e8e6b6ac5ce49d5e/pom.xml).
Eine ergänzende Codesuche nach `regelsuche` ergab keine Treffer. Diese Suche
ist indexabhängig und kein vollständiger Repositoryscan. Die gelesenen Quellen
beschreiben prüfbare Architekturvorschläge aus Anforderungen und Dokumenten;
sie zeigen keinen passenden numerischen Aufrufpfad. **Der Audit behauptet
nicht, alle Module oder alle möglichen Integrationen geprüft zu haben.**

## Folgerung für eine Übertragung

Die vorhandene gemeinsame Messplanung und Programmoptimierung belegen
projektübergreifende Wiederverwendung. Die neuen SDK- und Studienbefunde gelten
für Regelsuche; dieser Audit fügt keinen Wirksamkeitsnachweis in einem der fünf
Consumer hinzu. In den geprüften Pfaden ist kein notwendiger zusätzlicher
Aufruf einer der drei Methodenfamilien belegt.

Eine physikalische Übertragung benötigt ein passendes Fachmodell und dessen
Eingaben. Auch der [variable akustisch skalierte Simulationsfall](inverse-slew-20261212/README.md)
bleibt unter seinen festgelegten Grenzen `RESOURCE_LIMIT`; er qualifiziert
keine reale Audio-Regelstrecke. Die Photometrie-, Fokus-, TDOA- und Java-Quellmodelle
werden durch die Verfügbarkeit einer neuen SDK-Methode nicht ersetzt.
