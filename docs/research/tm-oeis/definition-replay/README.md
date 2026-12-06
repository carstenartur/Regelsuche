# Ausführbare LODA-Programme gegen veröffentlichte Formeln prüfen

Der Prüfer liest das bereits festgelegte Programm und anschließend den OEIS-Eintrag. Für A400618 bestätigte er die Identität des eingereichten Acht-Anweisungen-Programms mit dem veröffentlichten kubischen Polynom. Für A401353 führte der native Interpreter das Sechs-Anweisungen-Programm auf allen sechs Restklassen aus. Zwei ältere Treffer des kurzen Katalogvergleichs verwarf derselbe Prüfeinstieg anhand längerer unabhängiger Wertelisten. [Vier Einzelberichte samt Quellen, Hashes und ersten Gegenbeispielen](results.json)

| Folge | Prüfung | Ergebnis |
| --- | --- | --- |
| A400618 | Gerade Befehlsfolge mit Gradschranken, exakter Division und vier Stützstellen | Gleichheit zur angegebenen Formel für jeden Index ab 0 |
| A401353 | Erster Befehl reduziert den einzigen Eingabewert modulo 6, die Folge hat Periode 6 | Gleichheit zur angegebenen Periode für jeden Index ab 0 |
| A059557 | 2.500 Werte der veröffentlichten Beatty-Formel | Erster Fehler bei Index 2.146, Programm 2.861, erwartet 2.860 |
| A060981 | Erste 100 Werte aus der publizierten Primzahlvorschrift | Erster Fehler bei Index 62, Programm 6.847, erwartet 7.523 |

Die Polynomprüfung führt für jedes Register eine Gradobergrenze und Werte an aufeinanderfolgenden ganzen Argumenten. Bei Division durch eine konstante ganze Zahl muss sie an Grad plus eins Stützstellen ohne Rest aufgehen. Die ganzzahligen Vorwärtsdifferenzen liefern dann die Teilbarkeit an allen weiteren ganzzahligen Argumenten. Am Ende genügt erneut die Gradschranke zur Identitätsprüfung. Der Periodenprüfer verlangt als ersten Befehl eine positive konstante Modulo-Reduktion des Eingaberegisters bei nichtnegativem Startindex. Gleiche Reste erzeugen ab diesem Befehl gleiche Registerzustände. Er prüft die Ausgaben über ein gemeinsames Vielfaches beider Perioden. Die beiden Profile betreffen eine begrenzte Grammatik. Der Bericht nennt die verglichene Originalaussage und den Hash des gesamten OEIS-Eintrags. Bei anderen Programmformen kann er nur endliche Übereinstimmung ausweisen.

Der normale CLI-Einstieg akzeptiert zusätzlich zur bisherigen kurzen Referenz einen lokalen Originaleintrag mit `--oeis-entry A123456.seq` oder eine längere, unabhängig erzeugte Werteliste mit `--extended-reference b123456.txt`. Letztere muss den geprüften Anfang unverändert enthalten. `loda_panel.py --catalogue-definitions` wendet die Prüfung auf passende Deklarationen des gepinnten Snapshots an, nachdem das SDK die Programme erzeugt hat.

Der Vierer-Vergleich verwendet die beiden Ausgabeverzeichnisse des [ursprünglichen Katalogversuchs](../README.md) und einen Checkout der [Einreichung](https://github.com/loda-lang/loda-programs/pull/417). Der Wrapper prüft die feste alte Katalogrevision und liest explizite Git-Objekte für die transkribierte Folge und für den eingereichten Code.

```bash
python3 docs/research/tm-oeis/definition-replay/replay.py \
  --programs "$LODA_CATALOGUE" --oeis "$OEIS" --submission "$SUBMISSION" \
  --recent "$RECENT_RESULTS" --tm "$TM_RESULTS" --loda "$NATIVE_LODA" > /tmp/definition-results.json
diff docs/research/tm-oeis/definition-replay/results.json /tmp/definition-results.json
python3 -m unittest discover -s scripts -p test_loda_definition.py
```
