# Definitionsbereiche und Extrapolation

Wenn die zulässigen Eingabebereiche bekannt sind, prüft `selectForBox` den gesamten abgeschlossenen Bereich. Bei unbekannten Grenzen ist `selectForExtrapolation` eine zusätzliche Heuristik. Die ursprüngliche Rangliste und die vorhandene Methode `extrapolationPrediction()` bleiben erhalten. [SDK-Beispiel](../../java-discovery-sdk.md#vorhersagen-für-einen-zulässigen-bereich-auswählen)

## Was die Prüfungen leisten

- **Vorgegebener Bereich.** Die Intervallrechnung prüft alle Teiloperationen der typisierten Formel. Sie berücksichtigt unter anderem Nullstellen von Nennern, Logarithmen, Wurzeln, Potenzen, periodische Extrema und Überläufe. Bei zu weiten Intervallen teilt sie eine Achse und prüft beide Hälften, bis zu acht Ebenen tief. Bewertet werden höchstens 32 verschiedene Ausdrücke, beginnend mit der einfacheren Hypothese. Eine fehlende oder abweichende Auswertungslogik, Tiefe über 128, mehr als 1.024 Operationen oder ein unentschiedenes Intervall reichen zur Ablehnung. Das ist eine konservative numerische Prüfung. Sie beweist weder das zugrunde liegende Gesetz noch die physikalische Zulässigkeit des Eingabebereichs.
- **Bekannte Einzelpunkte.** `selectForDomain` ist weiterhin für konkrete machbare Kombinationen gedacht. Eine Polstelle zwischen zwei Punkten kann dieser Prüfung entgehen.
- **Geschätzter Bereich.** Zuerst gilt die bestehende Kontrolle von Endlichkeit und Wachstum auf 1.024 Punkten im beidseitig um eine halbe Spannweite erweiterten Trainingsbereich. Die Zusatzprüfung kontrolliert die Endlichkeit bis zu einer ganzen Spannweite. Bei einseitigen Daten bleibt das Vorzeichen erhalten. Bei unklarer Intervallrechnung dienen 1.024 deterministische Proben und eine [begrenzte gezielte Gegenbeispielsuche](../adaptive-domain-witnesses/README.md) zur Kontrolle. Diese können eine Lücke weiterhin übersehen; eine zusätzliche Ablehnung verlangt eine tatsächlich nichtendliche Vorhersage. Die zweite Stufe behält die erste Wahl, wenn beide Validierungsfehler (NMSE) höchstens 10⁻²⁴ betragen, wenn kein Ersatz gefunden wird oder wenn der erste geeignete Ersatz auf mindestens einer Prüfgruppe mehr als das Zehnfache des jeweiligen Fehlers hat. Diese Grenzen sind heuristisch und gelten ausschließlich für die geschätzte Erweiterung.

## Vergleich auf bekannten öffentlichen ERBench-Daten

Die beiden folgenden Vergleiche verwenden dieselben 352 Familien und jeweils zwei Ziehungen pro Familie. Sie sind rückblickende Diagnosen. Weder der private Wettbewerbssatz noch neue, bislang unberührte Familien gingen ein. Die externe Bewertung erfolgte nach dem Festschreiben der Auswahl. Die Verfahren greifen bei der Auswahl auf Trainingszeilen und die vorhandene interne Validierung zu. Der Versuch prüft die Heuristik bei unbekannten Grenzen. Er liefert keine Erfolgsquote für die strenge Intervallprüfung.

Ein numerischer Treffer verlangt an **allen** externen Punkten einen endlichen Wert innerhalb von `1e-8 + 1e-6 * abs(Zielwert)`. Extrem bedeutet mindestens einen nichtendlichen Wert oder einen skalierten RMSE über einer Million. Die Skala ist der maximale absolute Abstand der Trainingsantworten vom Trainingsmedian mit Untergrenze 10⁻¹². Eine Enthaltung wäre ein verfehlter Treffer und wird gesondert gezählt. Hier gab es keine.

### Profil aus main

[Ausgangsstand 5331b739](https://github.com/carstenartur/Regelsuche/commit/5331b7391dc9b37ef08e292b1a2ba9f10aab519e) mit dieser Änderung, breites Profil mit gemeinsamen Koordinatenpaaren und rekombinierten Antworten. Insgesamt wurden 221.830 Ranglisteneinträge und 117.056 externe Punkte ausgewertet.

| Auswahl | Treffer / 704 | Extremfehler | Fälle mit nichtendlichen Werten | Nichtendliche Einzelwerte |
| --- | ---: | ---: | ---: | ---: |
| Regulär | 126 | 39 | 17 | 963 |
| Bisherige halbe Spannweite | 124 | 30 | 10 | 575 |
| Mit zusätzlicher Prüfung | 124 | 29 | 9 | 447 |

Die neue Stufe ändert vier Entscheidungen gegenüber der halben Spannweite. Zweimal sinkt der skalierte Fehler und zweimal steigt er. Bei SynEq 548 (41871) werden alle 128 nichtendlichen Vorhersagen endlich. Der skalierte RMSE beträgt dann 0,03974. Bei SynEq 3456 (41871) steigt er von 4,85 auf 1.998,76. Die zwei regulären Treffer für SynEq 1970 gehen bereits mit der halben Spannweite verloren und bleiben mit der neuen Prüfung verloren. Die Heuristik bleibt daher optional.

### Diagnose mit zusätzlichen Formelkandidaten

Das [erweiterte Suchprofil aus #1583](https://github.com/carstenartur/Regelsuche/tree/5f1a604b1f0938871b0df91a34824a14cc4064b8/docs/research/parsimonious-selection) liefert auf denselben Eingaben 243.616 Ranglisteneinträge. Es enthält weitere Kandidaten und eine geänderte Auswahl einfacher Gesetze. Die absoluten Trefferzahlen beider Profile sind daher getrennt zu betrachten.

| Auswahl | Treffer / 704 | Extremfehler | Fälle mit nichtendlichen Werten | Nichtendliche Einzelwerte |
| --- | ---: | ---: | ---: | ---: |
| Regulär | 281 | 34 | 18 | 766 |
| Bisherige halbe Spannweite | 282 | 28 | 11 | 429 |
| Ganze Spannweite ohne Schutz der Validierungsqualität | 276 | 28 | 10 | 415 |
| Mit zusätzlicher Prüfung und Schutz | 282 | 27 | 10 | 415 |

Eine frühe Version verwarf sechs auf den Messdaten praktisch exakt bestätigte Gesetze, darunter Wurzeln und Logarithmen mit natürlichen Grenzen. Die Schutzregel entstand nach Sichtung dieser Fälle. Der zweite Durchlauf auf denselben Daten ist ausdrücklich keine unabhängige Bestätigung. Bei SynEq 81 (41871) verschwinden die 14 ungültigen Werte von 64, aber die Ersatzformel trifft keinen externen Punkt. Bei der anderen Ziehung (99173) bleiben neun Werte ungültig.

## Reproduktion

[Prüfarchiv für main](evidence.zip) mit festgeschriebenen Rängen, Formeln, Prüfsummen, allen Einzelergebnissen und der Zusammenfassung. Die [Zusatzdiagnose](shared-diagnostics.zip) enthält die beiden Versuchsstände für #1583 sowie den Auswerter und den Treiber des geschützten Durchlaufs. Dieser verwendet die im verlinkten Versuch erzeugten Ranglisten und dessen Prüfarchiv. Zur Wiederholung mit #1583 werden zusätzlich die neuen Auswahlmethoden benötigt. Im damaligen Stand entsprach die Kennzeichnung abweichender Auswertungen dem inzwischen in main verfügbaren Test auf einen fehlenden portablen Formelbaum.

Für den Hauptvergleich werden der [öffentliche Datensatz](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f), die [ERBench-Voraussetzungen](../erbench/README.md), Java 25 und Maven benötigt. Gemessen mit Temurin 25.0.5, Python 3.12.16, NumPy 2.3.5 und SymPy 1.14.0. Aus dem Projektverzeichnis ausführen und `erbench` auf die lokale Datenkopie setzen. Vier Java-Prozesse verwenden jeweils maximal 700 MiB Heap.

```bash
set -eu
repo="$PWD"
study="$repo/docs/research/guarded-formula-domains"
mvn -B -ntp -pl regelsuche-discovery-sdk -am compile
export PYTHONPATH="$repo/scripts/erbench:${PYTHONPATH:-}"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
work=$(mktemp -d)
cp "$study"/{DomainCheck.java,fit.sh,panels.py,evaluate.py,pack.py} "$work/"
cd "$work"
python3 panels.py "$erbench" data
bash fit.sh "$repo" data
python3 evaluate.py data decisions/frozen.zip
python3 pack.py
```

Zum reinen Nachprüfen der veröffentlichten Auswahl genügt nach der Datenerzeugung `python3 evaluate.py data "$study/evidence.zip"` in einem frischen Arbeitsverzeichnis. Der Auswerter kontrolliert die Prüfsummen der Trainingsmatrizen und der ausgewählten Formeln vor der Bewertung.
