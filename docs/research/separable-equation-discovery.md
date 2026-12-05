# Zerlegbare Gleichungen und Auswahl bei kleinen Zielbeträgen

## Versuchsplan

Die Suche soll aus Zahlenwerten zusammenhängende Teilfunktionen schätzen. Die alternative Modellwahl soll mit relativen Vorhersagefehlern in zwei internen Validierungsbereichen arbeiten. Die Messung trennt den Beitrag zusätzlicher Formeln vom Beitrag der Modellwahl. Ausgangsstand ist [Commit 36592ea](https://github.com/carstenartur/Regelsuche/tree/36592ea16cb1c090c4e8605597e5628e14189450).

Für jede Aufgabe werden vier Entscheidungen auf denselben übergebenen Trainingszeilen festgelegt.

| Bezeichnung | Formelbestand | Auswahl |
|---|---|---|
| bisher | Bisherige Familien | Bisherige Rangfolge |
| zerlegt | Zusätzlich zerlegbare Modelle | Bisherige Rangfolge |
| relativ | Bisherige Familien | Relativer Validierungsfehler |
| kombiniert | Zusätzlich zerlegbare Modelle | Relativer Validierungsfehler |

Es gelten der [Datenstand und die Vorbereitung des ursprünglichen Versuchs](scientific-equation-discovery.md#reproduktion). Alle Modelle aller vier Trainingsziehungen (41871, 121, 2025, 777) werden vor der Bewertung auf den externen Testpunkten festgelegt. Zehn Prozent relativer Fehler müssen für jeden Testpunkt eingehalten werden. Jede Synth-Aufgabe verlangt dieselbe Formel für den inneren und äußeren Bereich. Der Datenstand enthält 111 Transform- und 129 Synth-Aufgaben. Die vier Ziehungen teilen sich die externen Testpunkte.

Zur Auswertung nach Ausgangsgesetz ordnen wir die 56 Transform-Familien nach dem SHA-256-Hash ihres kleingeschriebenen Namens in UTF-8, etwa `i.12.2`, und wählen beginnend beim ersten Element jede vierte Familie. Sämtliche Varianten einer Familie gehören zur gleichen Gruppe. Die so vor der neuen Messung festgelegte Gruppe umfasst 14 Familien mit 33 Aufgaben. Sie wird zusätzlich zur vollständigen Auswertung berichtet. Frühere Projektversuche haben alle diese Aufgaben bereits vermessen. Der Gruppenvergleich auf diesem Benchmark ist damit eine rückblickende Kontrolle. Neue analytische Kontrollfunktionen prüfen den Transfer mit getrennten Stichproben.
