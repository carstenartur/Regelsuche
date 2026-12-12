# Nachträglicher Befund zur Zielwertskala

**Quellstand:** [`488ac002428e3c818c0281970c783a508415fc8f`](https://github.com/carstenartur/Regelsuche/commit/488ac002428e3c818c0281970c783a508415fc8f). Getrennte lesende Ursachenanalyse nach der abgeschlossenen Stabilitätsstudie; keine neue Anpassung, Vorhersage oder Quellkorrektur. Der Originalstatus bleibt **NOT_QUALIFIED**. Messbericht und Studienarchiv bleiben unverändert.

## Befund

Kleine Zielwerte werden im Portfolio nicht allgemein durch einen `1e-12`-Floor auf null gesetzt. Die Hauptpfade normalisieren bereits. Ein konkreter Legacy-Templatepfad hat jedoch eine absolute `1e-9`-Toleranz; zusätzlich sättigt das Ranking dimensionslose NMSE unter `1e-15`.

- **Belegter Skalierungsfehler:** [ScalarTemplateRegression](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateRegression.java#L55) verwendet `EPSILON=1e-9` für Supporttests und Integer-Rundung. Über [`coefficient()` / `displayed()`](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScalarTemplateRegression.java#L47) wirkt die Rundung auf den numerischen Predictor: kleine Koeffizienten werden null. [UnivariateEquationSearch](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/UnivariateEquationSearch.java#L25) übergibt rohe Ziele. Skaliert berechnete Mittelwerte und Polynomkandidaten existieren daneben. Ein Benchmarkgewinn durch eine Korrektur ist **ungetestet**.
- **Belegte Rankingsättigung:** [ModelValidation](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java#L39) berechnet `max(1e-15, worstNmse) * (1 + 0.01 * complexity)`. Beim dritten `syneq_3258`-Seed gewinnt Komplexität 8 mit Edge-NMSE `3.0067e-21` vor Komplexität 9 mit `1.3148e-32`, weil beide unter dem Floor liegen. Keine externe Überlegenheit des zweiten Kandidaten wurde hier gemessen.
- **Keine universelle Konstantsetzung:** [Validierung](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java#L147), [CenteredLeastSquares](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CenteredLeastSquares.java#L105), [ForwardEquationSearch](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ForwardEquationSearch.java#L50), [TranslatedResponseSearch](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/TranslatedResponseSearch.java#L42) und [ScientificFormulaFit](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java#L270) skalieren bereits. [`parsimonious()`-Vergleich](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ModelValidation.java#L95) arbeitet mit skalierten gepaarten Verlusten und ULPs.
- **Berichtsnenner und vorhandene Optionen:** [confirmation_metrics](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/scripts/erbench/confirmation_metrics.py#L20) und [study](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/docs/research/translated-stability/study.py#L308) setzen die Berichtsskala auf `max(1e-12, max|y−median(y)|)`. [`relativeErrorSelection()`](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/EquationSearchResult.java#L185) existiert bereits. Die optionale [Extrapolationsauswahl](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ExtrapolationSelection.java#L39) hat ebenfalls einen `1e-12`-Radiusfloor, ist im [eingefrorenen Studienprofil](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/docs/research/translated-stability/StableSelectionStudy.java#L99) aber nicht aktiviert; gewählt wird [`parsimonious().or(result::best)`](https://github.com/carstenartur/Regelsuche/blob/488ac002428e3c818c0281970c783a508415fc8f/docs/research/translated-stability/StableSelectionStudy.java#L47).

## Elf vorhandene endliche Extremfälle mit Berichtsskala `1e-12`

Von 18 endlichen Extremfällen fallen elf in diese Gruppe. **Drei Trainingssätze sind bereits exakt konstant, acht variieren.** Alle Zahlen stammen aus vorhandenen Dateien; die Zuordnung sowie vollständige Input-, Auswahl- und Ranglistenhashes stehen in `findings.json`.

| Aufgabe | Seed | Verschiedene y | Max. Betrag y | Vorhandener Gewinner |
|---|---:|---:|---:|---|
| syneq_2988 | 2026121202 | 192 | 1.26657e-102 | `rational_expanded_coordinate` |
| syneq_3258 | 2026121201 | 119 | 6.42009e-22 | `0` |
| syneq_321 | 2026121203 | 1 | 1 | `(-1)` |
| syneq_3258 | 2026121203 | 43 | 5.88653e-19 | `0` |
| syneq_4759 | 2026121203 | 256 | 1.15865e-117 | `coupled_terms` |
| syneq_157 | 2026121203 | 1 | 0 | `0` |
| syneq_2988 | 2026121201 | 192 | 2.88089e-158 | `coupled_terms` |
| syneq_2744 | 2026121201 | 192 | 2.0105e-23 | `residual_recalibration` |
| syneq_3258 | 2026121202 | 128 | 6.20661e-58 | `nested_coordinate` |
| syneq_321 | 2026121202 | 1 | 1 | `(-1)` |
| syneq_3278 | 2026121202 | 192 | 1.19249e-119 | `exp_forward` |

Die beiden variierenden `syneq_3258`-Sätze mit Gewinner `0` sind bereits Rang 1 bei NMSE ungefähr `1.0667`; sie wurden nicht nachträglich durch `parsimonious()` konstant gemacht. Die zwei vollständig `-1` enthaltenden Sätze und der vollständig nullwertige Satz enthalten dagegen bereits vor dem Fit keine Variation.

## Getrennte, ungetestete nächste Hypothese

Zuerst die Maßstabstreue des Legacy-Templatepfads gegenüber den bereits normalisierten Kandidaten isoliert prüfen. Danach die dokumentierte NMSE-Sättigung und die bereits vorhandene relative Fehlerauswahl betrachten. Das ist eine begründete Folgefrage, kein dritter gemessener Eingriff und keine Behauptung eines Benchmarkgewinns. Die drei konstant gespeicherten Trainingssätze benötigen eine andere Erklärung: Skalierung kann fehlende Variation nicht zurückholen.

Der `1e-12`-Berichtsfloor begrenzt die Verstärkung gegenüber einer noch kleineren tatsächlichen Trainingsvariation. Eine Änderung dieses Nenners wäre eine Änderung der Wertung und kein Nachweis besserer Modelle.
