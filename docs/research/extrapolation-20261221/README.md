# Rekursive Nenner, Extrapolation und Unterscheidbarkeit

Stand 21. Dezember 2026. Vergleich zum lokalen [Versuch zur Budgetverteilung](../adaptive-20261221/README.md) auf Basis von #1770. Die Standardstrategie wurde nicht geändert.

## Was bereits vorhanden war

| Frage | Vorhanden | Ergänzung |
|---|---|---|
| Rekursive Nenner | SparseRationalSearch, LinkedRationalSearch, RationalCoordinateFit, transformierte Paare in AdaptiveBranchCandidates | Kopplung von Zähler und rekursivem Nenner mit einem weiteren transformierten Merkmal |
| Interne Extrapolation | ValidationDesign, RepeatedEquationValidation, BlockValidation, RefitStability | Wiederanpassung der Kandidaten aus einer festen Auswahlliste in drei verkleinerten Bereichen und erneute Prüfung am Rand |
| Wachstum, Grenzen und Pole | GrowthProfileSearch, FormulaDomain, FormulaDomainWitness, FormulaRangeProbe, ExtrapolationSelection | Richtungsabhängige Messung von Wachstum, Abflachung, möglichen Polstellen und ungültigen Werten auf mehreren Skalen |
| Unterscheidbarkeit | AdaptiveSearchDecision, DiscriminatingMeasurement und ActiveEquationExperiments | Gemeinsame äußere Prüfpunkte, Abweichung vom übrigen Kandidatenfeld und ein Punkt maximaler Vorhersagedifferenz ohne neue Messung |

## Verfahren

### Neue Kandidaten

Die Java- und CLI-Option `recursive-denominator` sucht Modelle der Form

\[
f(x)=\frac{a+b u+c v}{1+d H(u,v)+e w}.
\]

Die Merkmale stammen aus Eingangsgrößen, Logarithmus, Quadratwurzel, Sinus, Kosinus und Exponentialfunktion. Ab drei Eingängen wird für das dritte Merkmal eine weitere Spalte verlangt. Die Teilbäume umfassen Produkte, Sinus, Kosinus oder Wurzel einer Summe und rekursive Brüche. Ausgangspunkt ist \(q_0=v\). Der nächste innere Ausdruck ist \(q_{j+1}=v/(1+q_j^2)\). Die Suche prüft \(u/(1+q_j^2)\) für \(j=0,1\) und die vertauschten Rollen. Die Grammatik ist begrenzt. Sie behandelt weder beliebig tiefe Nenner noch alle direkten Abhängigkeiten zwischen drei Variablen.

Auf 16 verteilten internen Anpassungszeilen bestimmt eine pivotierte QR-Zerlegung die Koeffizienten der kreuzmultiplizierten Hypothese. Danach muss der ursprüngliche Quotient auf allen Anpassungszeilen bis auf `1e-10 + 1e-8 * abs(y)` stimmen und die vorhandene Bereichsprüfung bestehen. Die erste passende Formel wird weitergegeben. Der gemeinsame Fitter erzeugt für die affine Nachanpassung zwei zusätzliche Baumebenen. Wenn nötig, ordnet die Suche den längeren Summanden im Nenner näher an der Wurzel an und prüft das numerische Ergebnis erneut.

### Prüfung der Auswahl

`ExtrapolationAudit.assess(result, x, y)` verarbeitet die ursprünglichen ungegliederten Trainingsdaten. Die Referenz wählt `parsimonious().or(result::best)`. Die Liste enthält diese Wahl und höchstens elf weitere verschiedene Ausdrücke. Der Kontrollwert ist die Quadratwurzel des größeren der beiden normierten quadratischen Validierungsfehler für Innenbereich und Rand. Aufgenommen werden Alternativen bis zum Vierfachen dieses Kontrollwerts, mindestens bis 1e-10. Die Referenz wird bei einem Kontrollwert bis 1e-12 geschützt. Kleinere Bewertungen gewinnen.

* **Validierung** verwendet allein den logarithmierten Kontrollwert mit Untergrenze 1e-14.
* **Fenster** addiert den halben Logarithmus des schlechtesten skalierten Randfehlers aus drei Wiederanpassungen. Nach größtem normiertem Abstand zur Bereichsmitte werden die zentralen 50, 70 und 90 Prozent der internen Anpassungszeilen gewählt. Die Randzeilen bleiben bei der Anpassung ausgeschlossen. Wo möglich, werden portable Formeln erneut geschätzt. Andernfalls wird der bereits gelernte Prädiktor affin nachkalibriert oder bei singulärer Anpassung beibehalten. Das ist eine Stabilitätsprüfung vorab gewählter Strukturen. Die Struktursuche wird in den Fenstern nicht neu gestartet.
* **Wachstum** verwendet pro nichtkonstanter Achse zwei Richtungen, acht Abstände von null bis acht halben Spannweiten und die übrigen Achsen in der Bereichsmitte. Einseitige Bereiche bleiben auf derselben Seite von null. Die Strafe berücksichtigt nicht endliche Werte, starke Vorzeichenwechsel und maximalen Zuwachs von `log(1+abs(Vorhersage)/Skala)`. Sie ist bei drei gedeckelt. Abflachungen werden separat gezählt. Weder ein echter Grenzwert noch eine Polstelle ist durch diese endlichen Proben bewiesen.
* **Übereinstimmung** addiert die dreifache mittlere skalierte Abweichung von anderen Kandidaten auf denselben Punkten. Das Verfahren gibt den Punkt der größten Trennung aus. Mehrere äquivalente Schreibweisen können die Mehrheit verzerren. Ohne zusätzliche Messung ist die richtige Fortsetzung nicht allgemein identifizierbar.
* **Kombiniert** verwendet alle drei Zusätze. Die Gewichte sind heuristisch. Weder externe Eingaben noch externe Zielwerte steuern die Auswahl.

## Prüfplan

Die zwei Suchläufe pro Fall verwenden dieselben fünf Präfixanbieter und `adaptive-branches`. Im zweiten Lauf steht `recursive-denominator` unmittelbar vor dem letzten Anbieter. Für die Suche gelten je 20 Millionen Einheiten für Generierung und gemeinsame Anpassung, höchstens 63 Knoten, Tiefe zwölf, zwölf Parameter, 20 Schritte und 30 Sekunden kooperative Frist. Die neue Quelle verbraucht höchstens vier Millionen Einheiten des gemeinsamen Generierungsbudgets. Die Auswertung der Liste läuft anschließend separat. Sie kostet je Liste bis zu 36 zusätzliche Formelwiederanpassungen mit je 50.000 Auswertungseinheiten sowie Kalibrierungen und bis zu 128 äußere Punkte pro Hypothese. Der Vergleich hält das Suchbudget konstant. Die Gesamtlaufzeit ist nicht konstant.

Erst nach allen Entscheidungen liest der Versuch die externen Punkte. Ein Treffer verlangt überall endliche Vorhersagen mit `abs(pred-y) <= 1e-8 + 1e-6 * abs(y)`. Das ist ein numerisches Kriterium. Der relative Fehler ist die Norm des Fehlervektors geteilt durch die Zielnorm. Mediane verwenden die endlichen Fehler, Vergleiche nur beidseitig endliche Paare. Auch sehr kleine numerische Änderungen werden mitgezählt.

* Historische 444 Fälle aus 171 Strukturgruppen und 80 neue Ziehungen aus 40 bisher nicht verwendeten Strukturgruppen des [öffentlichen ERBench-Trainingskorpus](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f). Pro neuer Gruppe gibt es zwei Ziehungen. Die nachgerechneten Zielwerte der neuen Fälle stimmen mit den gespeicherten Werten überein. Das ist kein offizielles Wettbewerbsergebnis.
* 24 frühere Kontrollfälle und 48 Konstruktionen mit Produkten, zusammengesetzten Nennern, einem einfachen Pol, exponentiellem Wachstum oder schwachem Rauschen. Positive Kontrollen sind auf die getestete Grammatik zugeschnitten.
* Weitere 24 Konstruktionen mit tiefer Rekursion, abweichender Struktur und einer verrauschten Randfunktion. Acht davon führten zur Korrektur der Baumtiefe und zählen als Entwicklungsfälle. Abschließend zwölf neue Ziehungen mit geänderten Merkmalen, Koeffizienten und Prüfbereichen innerhalb der tiefen Grammatik.
## Ergebnisse

**Die rekursive Nennersuche erhöht die Zahl synthetischer Treffer von 20 auf 66. Die drei zusätzlichen ERBench-Treffer gehen vollständig auf die einfache Validierungsauswahl zurück.** Die aufwendigeren Auswahlregeln sind für die Diagnose nützlich. Auf keiner der beiden ERBench-Stichproben lieferten sie über die Kontrollregel hinaus weitere Treffer.

| Auswahl | Historisch (444) | Neue Gruppen (80) | Synthetisch (108) |
|---|---:|---:|---:|
| Bisherige Suche und Auswahl | 6 | 31 | 20 |
| Nur neue Nennersuche | 6 | 31 | 66 |
| Nur Validierung, bisherige Kandidaten | 7 | 33 | 20 |
| Neue Nenner und Validierung | 7 | 33 | 66 |
| Neue Nenner und Fenster | 7 | 33 | 66 |
| Neue Nenner und Wachstum | 7 | 33 | 66 |
| Neue Nenner und Übereinstimmung | 7 | 33 | 66 |
| Alle Komponenten gemeinsam | 7 | 33 | 66 |

Alle bisherigen Treffer bleiben erhalten. Die Ranglisten enthalten bei beiden Suchläufen neun bzw. 34 richtige Formeln auf ERBench. Die zwei neuen unabhängigen Treffer betreffen verschiedene Strukturgruppen. Bei einem davon betrug der relative Gesamtfehler bereits 3,90e-8, dennoch verfehlte mindestens ein Punkt die Toleranz. Der historische Gewinn reduziert den relativen Fehler eines bereits nahe an der Lösung liegenden Falls von 7,13e-7 auf 5,22e-8. Die kleine Zahl zusätzlicher Treffer reicht für eine belastbare Aussage über die Wettbewerbsleistung nicht aus.

### Fehler und Stabilität

Die Tabelle zeigt Mediane der endlichen relativen Fehler. In Klammern steht die Zahl nicht endlicher Ergebnisse. Die beiden rechten Spalten vergleichen die fehlerbezogenen Zusätze mit der einfachen Validierung bei identischer Kandidatenliste. Kleine Änderungen einschließlich Rundung werden mitgezählt.

| Auswahl mit neuen Nennern | Historisch | Neue Gruppen | Historisch besser / schlechter | Neu besser / schlechter |
|---|---:|---:|---:|---:|
| Bisherige Auswahl | 0,020948 (12) | 8,194e-6 (3) | 103 / 110 | 10 / 14 |
| Validierung | 0,022871 (14) | 2,895e-6 (3) | – | – |
| Fenster | 0,021893 (14) | 2,895e-6 (3) | 32 / 32 | 3 / 2 |
| Wachstum | 0,023414 (10) | 6,655e-6 (1) | 16 / 22 | 2 / 0 |
| Übereinstimmung | 0,026450 (14) | 2,895e-6 (3) | 23 / 24 | 5 / 1 |
| Kombiniert | 0,021627 (11) | 4,775e-6 (2) | 45 / 50 | 6 / 3 |

* Die Nennersuche allein ändert bei der bisherigen Auswahl keinen der ERBench-Fehler. Historisch liefert sie 51 Vorschläge und keinen extern richtigen Rohvorschlag. In den neuen Gruppen sind zwei von 16 extern richtig. Keiner erhöht dort die Trefferzahl.
* Bei 230 historischen und 61 neuen Fällen gelang mindestens eine echte Formelwiederanpassung im Fenstervergleich. Die übrigen Fälle zeigen die begrenzte Abdeckung durch portable Modelle. Der historische Median der kombinierten Auswahl steigt gegenüber der bisherigen Auswahl auch bei Beschränkung auf gemeinsam endliche Fälle (0,02061 auf 0,02119).
* Die Wachstumsprüfung senkt die Zahl nicht endlicher Ergebnisse am stärksten. Auf den historischen Fällen werden vier vormals ungültige Vorhersagen endlich und zwei vorher endliche ungültig. Eine Polwarnung tritt auch bei einer richtigen neuen Lösung auf. Ein strikter Ausschluss wäre riskant.
* Bei einer maximalen skalierten Abweichung über 0,1 war die bisherige Wahl mit neuen Nennern historisch in 0 von 231 und in der neuen Stichprobe in 2 von 24 Fällen richtig. Unterhalb oder auf dieser Schwelle waren es 6 von 213 und 29 von 56. Die Schwelle dient der nachträglichen Beschreibung. Sie ist keine kalibrierte Fehlerwahrscheinlichkeit. Die Kandidatenliste ist eingeschränkt und kann vollständig falsch sein.

### Synthetische Familien und Tiefenkorrektur

| Familie | Bisher | Mit rekursiven Nennern |
|---|---:|---:|
| Frühere Brüche und Mischterme | 12/16 | 12/16 |
| Frühere dritte Variable im Nenner | 0/8 | 2/8 |
| Neue Produkt-, Funktions- und Bruchterme | 0/24 | 24/24 |
| Einfacher Pol | 8/8 | 8/8 |
| Exponentielles Wachstum und schwaches Rauschen | 0/16 | 0/16 |
| Tiefe Rekursion nach Korrektur | 0/8 | 8/8 |
| Abweichende Struktur und verrauschter Rand | 0/16 | 0/16 |
| Letzte tiefe Prüfung | 0/12 | 12/12 |

Bei acht von 101 angenommenen Vorschlägen des ersten Panels mit 620 Fällen führte der affine Rahmen der gemeinsamen Anpassung über die Tiefengrenze. Die isolierten Formeln bestanden schon vorher. Die geänderte Summenreihenfolge reduziert die Ausgangstiefe von elf auf zehn. Die Zusatzprüfung wird ausschließlich bei bereits akzeptierten Formeln mit drohender Tiefenüberschreitung ausgeführt. Alle acht betroffenen Suchläufe wurden vollständig wiederholt. Die nachträglich erzeugten zwölf Fälle bestätigen diese Korrektur innerhalb der Grammatik. Die synthetische Gesamtzahl enthält Entwicklungsfälle und ist keine Schätzung für beliebige Formeln.

### Entscheidung

Keine Standardaktivierung oder erneute Einreichung. Für Anwendungen mit vermuteten Quotienten eignet sich die Nennersuche als Option. Für ERBench ist der nächste gezielte Versuch die einfache Validierungsauswahl mit einem Schutz gegen nicht endliche Vorhersagen. Die Warnungen vor Uneinigkeit können in Messanwendungen helfen, den nächsten zulässigen Messpunkt festzulegen. Vor einer tatsächlichen Messung muss der zulässige physikalische Bereich feststehen.

## Reproduktion

JDK 25, Maven, Python 3.12, NumPy und die Abhängigkeiten des verlinkten ERBench-Generators werden benötigt. ERBENCH enthält train.csv und src. Aus dem Repository heraus in ein neues Arbeitsverzeichnis wechseln.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
here="$PWD/docs/research/extrapolation-20261221"
mkdir new-run && cd new-run
bash "$here/reproduce.sh" "$ERBENCH"
```

Der öffentliche Lauf erstellt die unabhängigen Fälle und die synthetischen Familien. Mit vorbereiteten Ordnern laws, independent, prior, history, follow und last im neuen Arbeitsverzeichnis wird auch die historische Teilmenge berücksichtigt. Die Neuberechnung verwendet direkt den korrigierten Stand. Die Ergebnisdateien verwenden `base` für die bisherige Suche und `den` für die erweiterte Liste. In summary.tsv bezeichnen old die bisherige Gesamtauswahl, score die einfache Validierung derselben Liste und same die bisherige Auswahl derselben Liste. Das Feld rank zählt Fälle mit einem Treffer in der gesamten Rangliste. Die Einzelwerte bleiben lokal.
