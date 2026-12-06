# Auswahl einer auf den Beobachtungen rational nachgerechneten Formel

Wenn eine wissenschaftliche Identität gesucht wird, kann der Aufrufer neben der regulären Prognose die getrennte Wahl `result.observedPolynomialLaw()` auswerten. Der Eintrag kommt aus den aktivierten univariaten oder mehrdimensionalen exakten Suchverfahren dieses Laufs. Beide Verfahren rechnen den rationalen Ausdruck auf jeder intern verwendeten Anpassungs- und Validierungszeile nach. Die Suche verwendet höchstens 1.024 beobachtete Zeilen. Mehrere Formeln können diese Werte erklären, besonders bei abhängigen Eingabespalten. `observedPolynomials()` enthält alle numerisch bewertbaren rational nachgerechneten Kandidaten in ihrer regulären Rangfolge.

## Gepaarter Vergleich

Der Adapter erzeugte beide Vorhersagen aus einem Suchlauf. Die gewöhnliche Wahl war die einfachste validierte Hypothese des bisherigen Profils `multi`. Die neue Wahl bevorzugte das erste nachgerechnete Polynom und übernahm bei leerer Liste die gewöhnliche Hypothese. Das [vor der Implementierung festgelegte Protokoll](observed-law-protocol.md) bestimmt Testfälle, Seeds und Maße. Der Sucher sah ausschließlich die anonymisierten Trainingsmatrizen. Die separate Auswertung verwendet die bestehenden ERBench-Metriken.

| Panel | Fälle | Mit nachgerechnetem Polynom | Andere Formel gewählt | Strenge Identität bisher → neu | Strenge Extrapolation bisher → neu |
|---|---:|---:|---:|---:|---:|
| [Funktionskontrollen](observed-law/control.tsv) | 48 | 36 | 7 | 29 → 36 | 41 → 42 |
| [Weitere öffentliche ERBench-Familien](observed-law/unseen.tsv) | 32 | 0 | 0 | 0 → 0 | 5 → 5 |

Die sieben neuen symbolischen Treffer verteilen sich auf vier affine, zwei bilineare und eine quadratische Funktion. Damit gelangen je zwölf von zwölf Identitäten in diesen drei kontrollierten Klassen. Bei der quadratischen Aufgabe `simulation-quadratic-03` passte auch die Vorhersage an externen Punkten erstmals innerhalb der vorgegebenen Toleranz. Die gewöhnliche Wahl reproduzierte sämtliche 48 früher veröffentlichten Ausdrücke. Beide Optionen stimmten auf allen zwölf Kontrollen außerhalb der Modellbasis überein.

Der Rang der exakten Kandidaten und die tatsächliche Wahl lassen sich für jede Aufgabe in den Tabellen prüfen. Alle 32 bisherigen unbekannten Ziehungen aus 16 öffentlichen Familien enthielten mindestens einen Zielwert außerhalb der erlaubten exakt darstellbaren Beobachtungen (Betrag höchstens 2⁵³ und dyadischer Nenner höchstens 2¹⁶). Für beide exakten Verfahren endet die Prüfung damit schon vor der Polynomsuche. Die Rangfolge konnte den externen Befund in diesem Experiment folglich nicht ändern. Drei dieser Ziehungen erreichten das Zeitlimit der zusätzlichen strengen Identitätsdiagnose. Bei der offiziellen Recovery ergaben sich dieselben Trefferzahlen wie bei der strengen Identität.

Die beiden Fitzeiten jeder Zeile eines Fallpaares bezeichnen denselben Suchlauf. Ein zweiter vollständiger Fit reproduzierte alle 160 ausgewählten Ausdrücke, Trainingshashes, Kandidatenzahlen und Listen der Rangpositionen. Die symbolische Übereinstimmung auf den erzeugten Kontrollen und die Eignung der exakt dargestellten Zielwerte begrenzen die Übertragbarkeit.

## Reproduktion

Es gelten dieselben Java-25-, Maven- und Python-Voraussetzungen wie im [ERBench-Adapter](README.md). `src` bezeichnet den dort fixierten ERBench-Checkout, `cp` den Maven-Klassenpfad einschließlich SDK-Testklassen und `out` ein leeres Arbeitsverzeichnis.

```bash
python scripts/erbench/multivariate_controls.py "$out/control"
python scripts/erbench/prepare.py "$src" "$out/unseen" --skip-families 280 --families 16
for panel in control unseen; do
    python scripts/erbench/fit.py "$out/$panel/train" "$out/$panel-observed.tsv" observed \
        --java-classpath "$cp" --audit "$out/$panel-multi.tsv"
    python scripts/erbench/paired_score.py "$src" "$out/$panel/scoring" "$out/$panel.tsv" \
        "$out/$panel-multi.tsv" "$out/$panel-observed.tsv"
done
```
