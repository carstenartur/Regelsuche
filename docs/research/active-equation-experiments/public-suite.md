# Öffentliche DiscoverPhysics-Auswertung

Der Versuch vergleicht gezielte und gleichverteilte Messungen für denselben eingefrorenen Python-Lerner. Jede Strategie startet pro Welt und Seed mit denselben zwei Kalibrierungen und kauft drei weitere Trajektorien. Der Weltname bleibt auf der Seite des Simulators und der Bewertung. Der Lerner sieht nur das veröffentlichte Eingabeformat und die bestellten Beobachtungen. Die Welten sind öffentlich bekannt. Dieser Versuch misst die Übertragbarkeit der vorhandenen Modellfamilien auf die Einstellungen des Veranstalters.

Die Auswahl umfasst die elf öffentlichen Welten, die Seeds 0 und 1 und beide Auswahlverfahren (44 Einträge). Sechs Welten nutzen das Zweiteilchenformat, zwei weitere das Format für neutrale Sonden. Bei den drei übrigen Eingabeformaten weist die Ergebnistabelle die fehlende Unterstützung aus. Alle elf Welten bleiben so im Nenner. Pro Welt beträgt das Positionsrauschen fünf Prozent der vom Veranstalter bestimmten Standardabweichung. Die Rundung folgt dem veröffentlichten Benchmarkskript.

Nach der letzten Messung schreibt der Adapter Gesetz, Erklärung und Messband. Erst dann bewertet der unveränderte Prüfer des Veranstalters die Vorhersage auf seinen festgelegten Testfällen. Die Kennzahl normalisiert den mittleren quadratischen Positionsfehler mit der vom Veranstalter tabellierten Weltvarianz. Dies unterscheidet sich von den vier zufälligen Testtrajektorien und der Normierung pro Trajektorie im [früheren Versuch](README.md). Jede Ergebniszeile enthält die Hashes des eingefrorenen Gesetzes und der Erklärung. Ein nichtendlicher Fehler erhält einen eigenen Status. Die unveränderten Ausgaben des Lerners bleiben in beiden Fällen verfügbar.

## Ergebnis mit fünf Käufen

Auf den acht unterstützten Welten erreichten bei jeweils zwei Seeds drei von 16 aktiven Modellanpassungen und vier von 16 Anpassungen mit Zufallswahl die Fehlergrenze 0,1. Die drei gemeinsamen Treffer stammen von `gravity`, `fractional` und `extra_dimensions`, jeweils auf Seed 0. Den vierten Treffer erzielte die Zufallswahl bei `yukawa` auf Seed 0 (0,0673 gegenüber 0,1106). Bei `coulomb_easy` auf Seed 1 lieferte das zufällig erlernte Modell einen nichtendlichen Fehler. In den 15 beidseitig endlichen Paaren hatte die gezielte Auswahl achtmal den kleineren Fehler. Die Schwelle misst nur die Trajektorienvorhersage.

Für `circle`, `ether` und `hubble` meldete der Adapter jeweils ein nicht unterstütztes Eingabeformat. Die verbleibenden Sondentopologien `three_species` und `dark_matter` verfehlten die Fehlergrenze auf beiden Seeds mit beiden Verfahren. Diese Auswertung verwendet gegenüber der historischen Messreihe gleichzeitig mehr Rauschen, andere Testfälle und eine andere Normierung. Der Vergleich isoliert die Ursache der geänderten Trefferzahl nicht.

[Alle 44 Einzelergebnisse](public-suite-scores.tsv) · [Vier Auswertungsjobs einschließlich Messbändern, Gesetzen und Erklärungen](https://github.com/carstenartur/Regelsuche/actions/runs/48171628487)

## Lokal ausführen

```bash
git clone https://github.com/SampsonML/DiscoverPhysics.git target/discoverphysics-upstream
git -C target/discoverphysics-upstream checkout 33b7fa9df96de9c35744efd181ca7e5a8dd60ad5
python3.12 -m venv target/discoverphysics-venv
target/discoverphysics-venv/bin/python -m pip install -r scripts/discover_physics/requirements-public.txt
target/discoverphysics-venv/bin/python -m unittest discover -s scripts/discover_physics -v
OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 target/discoverphysics-venv/bin/python \
    scripts/discover_physics/public_suite.py --upstream target/discoverphysics-upstream \
    --output target/discoverphysics-public
```

Die Ausgaben stehen in `scores.tsv`, einer Python-Datei und einer Texterklärung je abgeschlossener Anpassung sowie dem zugehörigen JSON-Messband. Mit `--worlds gravity` ist derselbe Lauf für eine einzelne Welt möglich. Ergebnisse verschiedener Konfigurationen gehören in getrennte Verzeichnisse. Die CI ruft dasselbe Programm mit den Standardeinstellungen für vier Teilmengen auf.

## Teilnahme und offene Bewertungsfragen

Der Vergleich verwendet fünf Versuche pro Lauf und zwei Seeds. Das öffentliche Beispiel der Autoren konfiguriert 16 Runden und fünf Prozent Rauschen. Die aktuelle Rangliste verwendet für Pass@k fünf Seeds und bewertet zusätzlich die Erklärung. Ihr veröffentlichter Grenzwert für die Erklärung ist 0,9, das Skript der festgelegten Simulatorrevision verwendet 0,75. Die hier ausgegebenen Trajektorienfehler reichen für keine offizielle Bestehensquote aus. [Öffentliche Rangliste und Kontakt](https://sampsonml.github.io/DiscoverPhysicsLeaderboard/) · [Simulator und Beispielkonfiguration](https://github.com/SampsonML/DiscoverPhysics/tree/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5) · [Benchmark-Publikation](https://arxiv.org/abs/2605.26087)

Anfrageentwurf für matt.sampson@princeton.edu:

> Subject: DiscoverPhysics evaluation protocol for a deterministic equation-discovery agent
>
> We develop Regelsuche, an open-source equation-discovery project. Its deterministic particle adapter selects experiments, fits a law from observable trajectories and exports executable Python together with a generated explanation. Our public evaluation uses the N-body simulator, two seeds, five experiments per run and the upstream trajectory evaluator. It currently handles eight of the eleven public worlds. We report the three unsupported worlds explicitly.
>
> Do you accept deterministic symbolic agents for the leaderboard? Could you confirm the canonical runner, budget, seeds, judges, passing thresholds, evidence format and treatment of unsupported worlds? The public leaderboard and the pinned runner differ on the explanation threshold. We would also welcome guidance on how to arrange a blind evaluation on the private worlds. We can provide frozen laws, predictions, explanations and acquisition logs.

Der Veranstalter bittet vor Aufnahme um Kontakt. Den Zugriff auf die privaten Welten prüfen die Autoren nach einer gesonderten Anfrage über [Hugging Face](https://huggingface.co/mattWiemann/DiscoverPhysics).
