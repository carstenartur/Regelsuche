# Wie stark hilft die FFT beim robusten Fit?

Bei den künstlichen Ausreißern brachte bereits die robuste Huber-Gewichtung mit der medianen absoluten Abweichung (MAD) fast den gesamten Gewinn. Der automatische Fit (AUTO) schätzt die Rauschstärke bei geeigneten Residuen per FFT. Bei rein weißem Rauschen lag der Median des absoluten relativen Schätzfehlers für die Standardabweichung bei 5,21 % mit FFT und 6,51 % mit MAD. Die Vorhersagen verbesserten sich dadurch in diesem Versuch nicht systematisch.

## Vorhersagefehler

Jede Zelle zeigt den Median des RMSE auf 512 neuen, rauschfreien Punkten einschließlich Randbereichen außerhalb des Trainingsintervalls. Kleinere Werte sind besser. Die drei Spalten mit vorgegebenen Termen beruhen auf je 24 Fits an zwei Signalen. Die freie Suche verwendet nur das quadratische Signal mit zwölf simulierten Datensätzen je Fall. Die Daten beider Suchvarianten sind identisch.

| Messdaten | Vorgegeben, LS | Vorgegeben, MAD | Vorgegeben, AUTO | Suche, Standard | Suche, robust |
| --- | ---: | ---: | ---: | ---: | ---: |
| Exakt | < 1e−14 | < 1e−14 | < 1e−14 | < 1e−14 | < 1e−14 |
| Weißes Rauschen | 0,00233 | 0,00243 | 0,00246 | 0,00312 | 0,00360 |
| Rauschen und Ausreißer | 0,02730 | 0,00253 | 0,00250 | 0,04205 | 0,00605 |
| Korreliertes Rauschen | 0,00898 | 0,00895 | 0,00895 | 0,02142 | 0,02142 |
| Lücken und Ausreißer | 0,02798 | 0,00314 | 0,00328 | 0,05603 | 0,00496 |
| Zeitjitter und Ausreißer | 0,02728 | 0,00254 | 0,00254 | 0,04203 | 0,00599 |
| Konstanter Messversatz | 0,10096 | 0,10135 | 0,10134 | 0,10061 | 0,10061 |
| Echter kurzer Impuls | 0,07154 | 0,07281 | 0,07278 | 0,07824 | 0,07531 |

- In 120 von 192 Versuchen mit vorgegebenen Termen verwendete AUTO die FFT. In diesen 120 Paaren war der Vorhersagefehler gegenüber MAD 62-mal kleiner und 58-mal größer. Der Median der paarweisen Fehlerquotienten AUTO/MAD betrug 0,99998. In den übrigen Fällen verwendete AUTO 48-mal MAD (Zeitjitter und korreliertes Rauschen) und erkannte 24-mal einen Fit innerhalb der Rundungsgenauigkeit.
- In den drei Fällen mit Ausreißern verbesserten beide robusten Varianten alle 72 Fits gegenüber der Methode der kleinsten Quadrate (LS). Alle 676 eingesetzten Störungen erhielten unter AUTO ein Gewicht unter 0,25. Die Störungen waren sehr groß, mindestens das 30-Fache der Rauschstandardabweichung. Bei rein weißem Rauschen wurden 1.093 von 6.144 Messungen abgeschwächt, keine bis unter 0,25.
- Auch der echte Impuls führte bei AUTO zu 200 Gewichten unter 0,25. Die vorgegebenen Terme konnten ihn nicht erklären. AUTO schnitt dabei in allen 24 Paaren schlechter ab als LS. Ein niedriges Gewicht allein rechtfertigt kein Löschen. Auch ein systematischer Messversatz blieb bestehen.
- Bei der freien Suche mit regelmäßig erfassten Ausreißerdaten gab es sieben Verbesserungen, vier Gleichstände und eine Verschlechterung. Der höchste RMSE stieg von 0,2516 auf 0,2534. Über alle 96 Suchpaare gab es 32 Verbesserungen, 50 Gleichstände und 14 Verschlechterungen.
- Bei den 48 zusätzlichen Prüfungen auf Skalierung und Zeilenreihenfolge änderte sich der normierte RMSE mit vorgegebenen Termen um weniger als 1e−14. Die freie Suche reagierte auf die Reihenfolge. Die größte absolute Änderung betrug 0,02831 im Standardmodus und 0,02447 im robusten Modus.

Die Versuche verwenden gemeinsame Zufallsfolgen. Die Wiederholungen mit exakten Daten sind identisch. Alle 960 Einzelresultate lagen vollständig vor. Diese Vergleiche an zwei künstlichen Signalen erlauben keine Aussage über die Häufigkeit von Verbesserungen in realen Messreihen.

## Reproduktion

Das [Protokoll](protocol.md) wurde vor der ersten Messung festgelegt. Das [Prüfarchiv](evidence.zip) enthält die Rohdaten, die Zusatzprüfungen und die Prüfsummen. [Zusammenfassung](summary.tsv) und [Paarvergleiche](pairs.tsv) sind direkt lesbar. `frozen.sha256` prüft Protokoll und Treiber. Die drei Läufe mit Temurin 25.0.5+8 produzierten bytegleiche Rohdaten und Auswertungen. Die Prüfsummen der beteiligten Quelltexte und ausgewählter Klassen stehen in `solver-sources.sha256` und `solver-classes.sha256`. Ausgangspunkt war [main bei 5331b739](https://github.com/carstenartur/Regelsuche/commit/5331b7391dc9b37ef08e292b1a2ba9f10aab519e) mit der hier ergänzten robusten Anpassung. Die Änderungen an der Bibliothek müssen beim Nachvollziehen bereits vorliegen.

Nach dem Kompilieren des SDK gemäß Protokoll kann man aus diesem Verzeichnis einen neuen Lauf starten. Dazu werden Bash, Java 25, Python 3 und die üblichen GNU-Kommandozeilenwerkzeuge benötigt. Das Ausgabeverzeichnis muss neu sein.

```bash
bash reproduce.sh /pfad/zu/Regelsuche /pfad/zu/neuem-verzeichnis
```

- `noise.tsv` enthält die Rohdaten der Vergleiche und Zusatzprüfungen. In Spalten ohne anwendbare Schätzung steht ein Bindestrich.
- `summary.tsv` zeigt die Kennzahlen der Hauptmessungen. Die Spalten zu Gewichten und Schätzverfahren sind nur für MAD und AUTO aussagekräftig.
- `pairs.tsv` vergleicht jedes Verfahren in der Spalte `first` mit dem Gegenstück in `second`. `FFT_ONLY` bezeichnet den Teil von AUTO mit tatsächlich verwendeter FFT.
- `sensitivity.tsv` vergleicht die Zusatzprüfungen mit dem jeweiligen Ausgangsfall. Die Skalenfaktoren beziehen sich auf die Zielwerte.
- `summarize.py` erzeugt diese drei Auswertungstabellen im Arbeitsverzeichnis aus `noise.tsv`. Die Summen über alle Fälle dienen der Kontrolle und hängen von der Mischung der Szenarien ab.
