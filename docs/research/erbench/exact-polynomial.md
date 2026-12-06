# Exakte Polynome aus Beobachtungen

Auf den beiden bereits untersuchten Ziehungen von OEIS 3075 wählt das Java-SDK nach Zuschalten der neuen Option das exakte Gesetz $2x^4-23x^2$. Beide Ausgaben treffen jeweils alle 128 externen Werte. Ein unabhängiger Interpolator gewinnt dieselben beiden Fälle. In den beiden anschließenden prospektiven Versuchen ändern sich keine ausgewählten Formeln. Das Ergebnis zeigt eine über das SDK nutzbare Verbesserung für einen bekannten Fall. Für weitere Familien ist im beobachteten Korpus noch kein Zugewinn nachgewiesen.

## Was die Suche prüft

`withExactObservedPolynomials()` prüft bis zu 16 Eingabespalten einzeln auf Polynome bis Grad sechs. Der Kern übernimmt ganze Zahlen bis Betrag 2⁵³ und dyadische Brüche, deren beobachteter Wert sich mit höchstens 16 binären Nachkommastellen exakt darstellen lässt. Er berechnet Newtonsche dividierte Differenzen in rationaler Arithmetik und wandelt in die Monombasis um. Widersprüchliche Zielwerte an derselben Koordinate schließen die Spalte aus. Mindestens eine weitere verschiedene Stützstelle der Fit-Gruppe bleibt zur Prüfung übrig. Alle Fit-Zeilen sowie beide internen Validierungsmengen müssen die rationale Gleichung erfüllen. Das erzeugte Modell hält Zähler und Nenner getrennt, beide auf höchstens 53 Betragsbits begrenzt. Das SDK rangiert es gemeinsam mit den bisherigen Modellen. Zur Laufzeit verwendet der exportierte Ausdruck wie die übrigen SDK-Modelle binäre Gleitkommaarithmetik.

## Ergebnisse

Jede Tabellenzelle enthält **Recovery des Originalauswerters / exakte Identität / strenge numerische Extrapolation**. In jeder Spalte werden dieselben anonymen Matrizen und dieselben externen Werte verwendet. Alle Java-Fits gaben ein Modell zurück.

| Verfahren | Pilot, 16 Ziehungen | Früheres Folgepanel, 48 | Neue 24 Familien, 48 | Neues Anwendbarkeitspanel, 6 von 192 |
| --- | --- | --- | --- | --- |
| Bisheriges gemeinsames Java-Profil | 2 / 2 / 4 | 4 / 4 / 17 | 2 / 3 / 9 | 0 / 0 / 0 |
| Zusätzlich exakte Polynome | 2 / 2 / 4 | 6 / 6 / 18 | 3 / 3 / 9 | 0 / 0 / 0 |
| Eigenständige exakte Interpolation, Grad ≤ 4 | 0 / 0 / 0 | 2 / 2 / 2 | 0 / 0 / 0 | 0 / 0 / 0 |
| Konstante Null | 0 / 0 / 0 | 0 / 0 / 2 | 0 / 0 / 0 | 0 / 0 / 0 |
| Trainingsmittelwert | 0 / 0 / 0 | 0 / 0 / 2 | 0 / 0 / 0 | 0 / 0 / 0 |
| Trainingsmedian | 0 / 0 / 0 | 0 / 0 / 2 | 0 / 0 / 0 | 0 / 0 / 0 |

**Abweichung bei identischen Formeln.** Bei allen 48 Ziehungen aus den neuen 24 Familien sind die Formeln beider Java-Profile identisch. Für Eponymous 119 (Seed 41871) führt der getrennte Originalauswerter dieselbe Formel bei identischem Trainingshash einmal als Fehlschlag und einmal als Erfolg. Auf dem gemeinsamen Definitionsbereich vereinfacht sich $x_1(x_3/x_1+\cos(x_2))$ zum Referenzausdruck $x_3+x_1\cos(x_2)$. Die unabhängige Identitätsprüfung erkennt dies in beiden Läufen. Der Originalauswerter begrenzt einzelne symbolische Konstantheitsprüfungen intern auf zwei Sekunden und kann bei Ablauf `False` zurückgeben. Bei drei separaten anschließenden Prüfungen derselben archivierten Formel lieferte die Originalmetrik dreimal Recovery. Die Tabelle bewahrt die ersten Rohbewertungen. Es gab auf diesem Panel null gewonnene und null verlorene Modellvorhersagen. [Wiederholungen](exact-polynomial/common-model-audit.tsv) · [Originallogik](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/blob/95bf15c27de68c3f170ca6140d2e4a811c60344f/src/utils.py)

**Gepaarter Effekt im früheren Folgepanel.** Beide symbolischen Gewinne entfallen auf OEIS 3075. Die numerische Extrapolation gewinnt eine Ziehung, keine geht verloren. Bei der ersten Ziehung hatte bereits die frühere Dezimalform die numerische Prüfung bestanden. Es gibt 41 bzw. neun verschiedene Stützstellen der relevanten Eingabespalte. Im selben Panel bestehen beide PhyBench-21-Ziehungen die numerische Prüfung schon mit der konstanten Null. Die unabhängige reine Ganzzahlinterpolation enthält sich bei 46/48 Fällen und bei allen übrigen Panels vollständig. Die drei konstanten Kontrollen liefern für jede geprüfte Matrix genau eine Vorhersage. [Pilot mit allen sechs Verfahren](exact-polynomial/pilot.tsv) · [Früheres Folgepanel](exact-polynomial/transfer.tsv) · [Neues 24-Familien-Panel](exact-polynomial/fresh.tsv)

**Beobachtete Anwendbarkeit.** Im zufällig nächsten 24-Familien-Panel besteht keine der 48 Zielreihen vollständig aus Werten im zugelassenen Zahlenbereich. Für die anschließend vorab festgelegten weiteren 96 Familien gelangen alle 192 geplanten Ziehungen in die Eingangsprüfung. Bei 184 erfüllen die Zielwerte die Voraussetzung nicht, bei zwei weiteren fehlt eine geeignete Koordinate. Die sechs zugelassenen Matrizen gehören zu den beiden Ziehungen von OEIS 412, OEIS 2798 und OEIS 986. Hier liefern beide Java-Profile dieselben sechs Modelle. Keine der sechs Aufgaben erfüllt eine der drei Ergebnisregeln. Der unabhängige Interpolator enthält sich sechsmal. Null, Mittel und Median geben jeweils sechs Vorhersagen ab, ebenfalls mit null Treffern. Die 186 herausgefilterten Matrizen wurden in diesem Versuch keinem der sechs Verfahren vorgelegt und zählen ausschließlich zum Nenner der beobachteten Anwendbarkeit. [Alle 192 Auswahlentscheidungen](exact-polynomial/eligibility.tsv) · [Alle 36 Einzelbewertungen](exact-polynomial/eligible.tsv)

## Reproduktion

Grundlage sind die [ursprüngliche Versuchsumgebung](README.md), die [vorab festgelegte Prüfung auf den nächsten 24 Familien](exact-polynomial-protocol.md) und das [Protokoll für die zusätzlichen 96 Familien](exact-polynomial-strata-protocol.md). Die lokalen Git-Commits vor der jeweiligen Datenerzeugung waren `0606e001b0a5e771fff2828d906a0b3bf86b3096` und `6f9a36eb57038c6c31010285f92646d46d76c2ea`. Der vor der ersten neuen Auswertung eingefrorene Fit war `e583cf5ae9e89c7879e5c7157b0c2dd9b8a34001`. Getestet wurde der reguläre Java-25-SDK-Einstieg ohne Aufgabenkennungen. Für die eigenständige Ganzzahlkontrolle interpoliert SymPy pro Spalte die ersten fünf aufsteigend sortierten verschiedenen Trainingsabzissen, prüft sämtliche Trainingszeilen und wählt bei mehreren zulässigen Polynomen den kleineren Grad, dann die frühere Spalte. Für alle Verfahren gilt die Fit-Grenze von 45 Sekunden je Aufgabe auf einem Kern. Die Laufzeiten und die separat gemessene Initialisierung stehen bei jeder Vorhersage.

```sh
mvn -pl regelsuche-discovery-sdk -am test-compile
cp=$(python -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in [*Path(".").glob("*/target/classes"),Path("regelsuche-discovery-sdk/target/test-classes")]))')
src=/tmp/erbench-source
out=$(mktemp -d)
python scripts/erbench/prepare.py "$src" "$out/pilot" --families 8
python scripts/erbench/prepare.py "$src" "$out/transfer" --skip-families 8 --families 24
python scripts/erbench/prepare.py "$src" "$out/fresh" --skip-families 32 --families 24
python scripts/erbench/prepare.py "$src" "$out/strata" --skip-families 56 --families 96
python scripts/erbench/strata.py train "$out/strata/train" "$out/eligible"
for panel in pilot transfer fresh eligible; do
  for solver in joint exact interpolation zero mean median; do
    python scripts/erbench/fit.py "$out/$panel/train" "$out/$panel-$solver.tsv" "$solver" --java-classpath "$cp"
  done
done
python scripts/erbench/strata.py score "$out/strata/scoring" "$out/eligible/eligibility.tsv" "$out/eligible/scoring"
for panel in pilot transfer fresh eligible; do
  for solver in joint exact interpolation zero mean median; do
    python scripts/erbench/score.py "$src" "$out/$panel/scoring" "$out/$panel-$solver.tsv" "$out/$panel-score-$solver.tsv"
  done
done
```
