# ERBench auf zurückgehaltenen öffentlichen Strukturfamilien

Das breite Java-Profil mit gemeinsamer Koordinatensuche rekonstruiert in beiden Ziehungen derselben Familie das exakte Gesetz. Das bisherige Profil findet dieselbe Form mit messnahen Dezimalkoeffizienten. Die übrigen sieben Familien liefern keinen zusätzlichen symbolischen Treffer. Das [vorab festgelegte Protokoll](protocol.md) bestimmt die Familienauswahl, Zufallsstarts, Auswahlregeln und Budgets. Der Versuch verwendet den öffentlichen Entwicklungssatz, getrennt vom privaten Wettbewerbssatz. [ERBench](https://equation-discovery.ti2.fmi.uni-jena.de/) · [Datensatz und Originalauswerter](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f)

## Vergleich auf denselben 16 Trainingsmatrizen

| Verfahren | Recovery des Originalauswerters | Exakte Identität | Alle Extrapolationspunkte bestanden | Einzelergebnisse |
| --- | ---: | ---: | ---: | --- |
| Bisheriges Koordinatenprofil | 0/16 | 0/16 | 4/16 | [baseline.tsv](baseline.tsv) |
| Gemeinsame Paare und rationale Bindungen | 2/16 | 2/16 | 4/16 | [joint.tsv](joint.tsv) |
| PySR 1.5.9 mit 12.000 Fitnessauswertungen, Erstlauf | 0/16 | 0/16 | 0/16 | [pysr.tsv](pysr.tsv) |
| PySR, vollständiger Wiederholungslauf | 0/16 | 0/16 | 0/16 | [pysr-replay.tsv](pysr-replay.tsv) |
| UDFS mit drei Rechenknoten | 0/16 | 0/16 | 0/16 | [udfs.tsv](udfs.tsv) |

Die offizielle Recovery akzeptiert auch einen konstanten Offset oder eine von null verschiedene Skalierung. Die Spalte „Exakte Identität“ verlangt Gleichheit auf dem gemeinsamen Definitionsbereich. Die numerische Spalte verlangt endliche Vorhersagen an jedem externen Punkt und verwendet die Fehlerschwelle aus dem Protokoll. Eine Familie kann dadurch numerisch bestanden sein, obwohl ihre Formel nicht exakt wiedergewonnen wurde. Für die zwei Java-Profile gibt es unter der numerischen Regel weder gewonnene noch verlorene Ziehungen.

Im PySR-Erstlauf beendete sich der Fit-Prozess bei SynEq 4655 (41871), PhyBench 11 (99173) und SynEq 74 (41871) vor der Modellrückgabe. Nach 0,80 s, 0,60 s und 0,35 s meldete der Treiber jeweils einen Prozessfehler. Das Fit-Zeitlimit lag bei 45 s. Die ursprüngliche Protokollierung erfasste den Exitcode nicht. Alle drei Fälle zählen im Erstlauf als Fehlschlag.

Für die Wiederholung wurden alle 16 Trainingsmatrizen in identischer Reihenfolge mit denselben Prüfsummen, Einstellungen und Suchbudgets durchlaufen. Julia 1.10.10 verwendete vorkompilierte Module (`PYTHON_JULIACALL_COMPILED_MODULES=yes`). PySR lieferte 16 Modelle. Die 13 früher ausgegebenen Formeln waren identisch. Auch die drei erstmals ausgegebenen Modelle verfehlten die Recovery und die strenge numerische Extrapolation. Die Fehler des Erstlaufs sind in diesem Lauf nicht aufgetreten. Die getrennten Ergebnistabellen bewahren jeden Fall beider Durchläufe.

UDFS lieferte für alle 16 Ziehungen einen Ausdruck. Die Zahlen gelten für die festgelegten Suchbudgets auf diesem öffentlichen Panel.

## Übertragung auf die nächsten 24 Strukturgruppen

Für die [vor dem Folgelauf festgelegte Prüfung](protocol.md#vorab-festgelegte-übertragungsprüfung-nach-dem-pilot) wurden die acht Pilotgruppen übersprungen. Die nächsten 24 Familien in der eingefrorenen Digest-Reihenfolge lieferten je zwei neue Trainingsmatrizen. Die beiden Java-Profile erhielten in jedem der 48 Paare dieselbe Trainingsmatrix.

| Java-Profil | Symbolische Recovery | Exakte Identität | Strenge numerische Extrapolation | Einzelergebnisse |
| --- | ---: | ---: | ---: | --- |
| Bisheriges Koordinatenprofil | 4/48 | 4/48 | 16/48 | [transfer-baseline.tsv](transfer-baseline.tsv) |
| Gemeinsame Paare und rationale Bindungen | 4/48 | 4/48 | 17/48 | [transfer-joint.tsv](transfer-joint.tsv) |

Beide Profile fanden genau dieselben vier Identitäten, jeweils beide Ziehungen für SynEq 2955 und SynEq 501. Der symbolische Gewinn des Piloten wiederholte sich in den 24 weiteren Familien nicht. Bei der numerischen Extrapolation kam ein Treffer für SynEq 766 (Startwert 41871) hinzu. Keine zuvor bestandene Ziehung ging verloren. Die strenge symbolische Zusatzdiagnose erreichte bei je neun Ziehungen ihr Zeitlimit. Die offizielle Recovery-Metrik wurde für alle 48 Ziehungen beider Profile ausgeführt. Der öffentliche Entwicklungslauf liefert keine Rangposition im privaten Wettbewerb.

Eine spätere [Prüfung exakter Polynome](exact-polynomial.md) erfasst den unabhängigen Interpolator, konstante Kontrollen und zwei zusätzliche vorab festgelegte Untersuchungen.

## Welche Formel den Unterschied macht

Für SynEq 2825 ist die Referenz auf ihrem reellen Definitionsbereich gleich

$$-1/[x(x-1)^2].$$

Das bisherige Profil findet in der ersten Ziehung im Nenner die Koeffizienten −0,9999999999864956, 1,9999999999997942 und −0,9999999999999992. Sie reichen zum Bestehen der numerischen Extrapolation. Das erweiterte Profil gewinnt in beiden Ziehungen exakt −1, 2 und −1 zurück. Die gesonderte Auswertung bestätigt beide Identitäten. Keine zuvor bestandene numerische Extrapolation geht verloren. Die Aufteilung in acht Familien macht sichtbar, dass die beiden neuen Treffer ein einziges Strukturproblem betreffen.

## Suche und Auswahl

Die SDK-Option `withJointCoordinatePairs()` behält das frühere gierige Koordinatenportfolio. Ein zusätzlicher Suchlauf bewertet im auf höchstens 48 Zeilen beschränkten Screening bis zu 48 fest gewählte Anker zusammen mit allen nachfolgenden zulässigen Partnern. Der gemeinsame quadrierte Korrelationsgewinn berücksichtigt die Korrelation der beiden Richtungen. Fast kollineare Richtungen unterhalb der bestehenden Stabilitätsschwelle scheiden aus. Eine getrennte Liste mit maximal 16 Vorschlägen schützt die bisherigen Hypothesen. Bis zu 24 einfache Zwischenkoordinaten werden zusätzlich in Ausdrücken wie $z\sin(z)$ und $\log(1+z^2)$ wiederverwendet. Die vollständigen Trainingszeilen bestimmen die endgültigen Koeffizienten.

Für höchstens zwei innere Terme und den Achsenabschnitt prüft die Erweiterung nahe rationale Zahlen mit Zählerbetrag und Nenner bis 12. Die Regressionsrechnung zieht den gebundenen Beitrag ab und schätzt die freien Parameter erneut. Beide internen Validierungsgruppen müssen die Alternative Punkt für Punkt in den ursprünglichen Zieleinheiten zulassen. Ein nicht endlicher Wert führt zur Ablehnung. Eine genau getroffene Null darf nicht schlechter werden. Erst nach Abschluss der Hypothesenerzeugung gelangen die so validierten Varianten in die Auswahl. Die freie Schätzung bleibt verfügbar. Auf unbekannten Definitionsbereichen ist für numerisch gelernte Gesetze weiter eine eigene Prüfung erforderlich.

## Reproduktion unter Linux mit Java 25

Die Vorbereitung benötigt einen sauberen Checkout des öffentlichen Datensatzes. Sie erzeugt numerische Trainingsmatrizen mit anonymen Kennungen und ein separates Verzeichnis für Formeln und Extrapolationspunkte. Der Fit-Einstieg erhält nur den Trainingspfad. Der Auswerter verlangt für jede Aufgabe genau eine eingefrorene Zeile mit passender SHA-256-Prüfsumme. Für jeden neuen Lauf neue Ausgabepfade wählen.

```sh
git clone https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark /tmp/erbench-source
git -C /tmp/erbench-source checkout 95bf15c27de68c3f170ca6140d2e4a811c60344f
python -m pip install numpy scipy scikit-learn sympy pandas zss tqdm
python scripts/erbench/prepare.py /tmp/erbench-source /tmp/erbench-panel
mvn -pl regelsuche-discovery-sdk -am test-compile
cp=$(python -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in [*Path(".").glob("*/target/classes"),Path("regelsuche-discovery-sdk/target/test-classes")]))')
for solver in baseline joint; do
  python scripts/erbench/fit.py /tmp/erbench-panel/train /tmp/erbench-"$solver".tsv "$solver" --java-classpath "$cp"
done
```

Der direkte PySR-Vergleich verwendet PySR 1.5.9 mit Julia 1.10.10, seriell und mit 12.000 Fitnessauswertungen. UDFS verwendet die veröffentlichte Implementierung, drei Rechenknoten, höchstens 1.000 Ordnungen und einen Prozess. Alle vier Solver laufen mit derselben Obergrenze von 45 Sekunden je Aufgabe und einem fest zugeordneten CPU-Kern. Der Treiber trennt Initialisierung und Aufwärmung vom Fit. Bei einem abgebrochenen Fit startet er vor der nächsten Aufgabe einen neuen Prozess. Die Zeiten enthalten Aufrufe und Serialisierung innerhalb des Fits. Wallclock-Zeiten sind hardwareabhängig.

```sh
git clone https://github.com/kahlmeyer94/DAG_search /tmp/erbench-udfs
git -C /tmp/erbench-udfs checkout 056a56e3579c105756f293dd0d2b25682d067964
python -m pip install -r /tmp/erbench-udfs/requirements.txt
PYTHONPATH=/tmp/erbench-udfs python scripts/erbench/fit.py /tmp/erbench-panel/train /tmp/erbench-udfs.tsv udfs
python -m pip install pysr==1.5.9
PYTHON_JULIAPKG_EXE=/pfad/zu/julia-1.10.10/bin/julia python scripts/erbench/fit.py /tmp/erbench-panel/train /tmp/erbench-pysr.tsv pysr
for solver in baseline joint udfs pysr; do
  python scripts/erbench/score.py /tmp/erbench-source /tmp/erbench-panel/scoring /tmp/erbench-"$solver".tsv /tmp/erbench-score-"$solver".tsv
done
python -m unittest discover -s scripts/erbench
```

Die Übertragungsprüfung verwendet dieselben Fit- und Auswertebefehle mit den folgenden Pfaden. Die Begrenzung auf die zwei Java-Profile war vorab festgelegt.

```sh
python scripts/erbench/prepare.py /tmp/erbench-source /tmp/erbench-transfer --skip-families 8 --families 24
for solver in baseline joint; do
  python scripts/erbench/fit.py /tmp/erbench-transfer/train /tmp/erbench-transfer-"$solver".tsv "$solver" --java-classpath "$cp"
  python scripts/erbench/score.py /tmp/erbench-source /tmp/erbench-transfer/scoring /tmp/erbench-transfer-"$solver".tsv /tmp/erbench-transfer-score-"$solver".tsv
done
```

Mit `--split development` lässt sich ein disjunkter Entwicklungsfold erzeugen. `--families N` verändert die Anzahl der ausgewählten Strukturgruppen. Numerische Konstanten, Spaltennamen und die Reihenfolge kommutativer Faktoren bestimmen die Gruppenzuteilung nicht. Algebraisch äquivalente, aber anders geschriebene Strukturen können weiterhin verschiedenen Gruppen zugeordnet sein. Für die hier getesteten acht Gruppen ergab die Zusatzkontrolle kein solches Überschneiden mit Entwicklungsfamilien. Die beiden Ziehungen einer Gruppe sind keine unabhängigen mathematischen Aufgaben.

Ein bereits vom Veranstalter erhaltenes Aufgabenpaket kann vollständig lokal verarbeitet werden. Die Ausgabe bewahrt die Aufgabenreihenfolge und bindet jede Formel an die ursprüngliche Matrix. Zur Behandlung einer Enthaltung ist eine explizite Modellentscheidung erforderlich. Der Adapter erzeugt keine Ersatzantwort.

```sh
python scripts/erbench/competition.py veranstalter.json /tmp/wettbewerb-train
python scripts/erbench/fit.py /tmp/wettbewerb-train /tmp/wettbewerb-modelle.tsv joint --java-classpath "$cp"
python scripts/erbench/competition.py veranstalter.json antworten.json --models /tmp/wettbewerb-modelle.tsv
```

Der [mehrdimensionale Vergleich](multivariate-exact.md) prüft die zusätzliche exakte Basis gegen den bisherigen SDK-Stand, gewöhnliche lineare Regression und eine unabhängige rationale affine Lösung.

[Ausgeführte Probe des Wettbewerbsformats auf 16 Aufgaben](frozen-competition/README.md)
