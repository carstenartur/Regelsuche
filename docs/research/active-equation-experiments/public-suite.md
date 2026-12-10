# Öffentliche DiscoverPhysics-Auswertung

Der Versuch vergleicht gezielte und gleichverteilte Messungen für denselben eingefrorenen Python-Lerner. Jede Strategie startet pro Welt und Seed mit denselben zwei Kalibrierungen und kauft drei weitere Trajektorien. Der Weltname bleibt auf der Seite des Simulators und der Bewertung. Der Lerner sieht nur das veröffentlichte Eingabeformat und die bestellten Beobachtungen. Die Welten sind öffentlich bekannt. Dieser Versuch misst die Übertragbarkeit der vorhandenen Modellfamilien auf die Einstellungen des Veranstalters.

Die Auswahl umfasst die elf öffentlichen Welten, die Seeds 0 und 1 und beide Auswahlverfahren (44 Einträge). Sechs Welten nutzen das Zweiteilchenformat, zwei weitere das Format für neutrale Sonden. Bei den drei übrigen Eingabeformaten weist die Ergebnistabelle die fehlende Unterstützung aus. Alle elf Welten bleiben so im Nenner. Pro Welt beträgt das Positionsrauschen fünf Prozent der vom Veranstalter bestimmten Standardabweichung. Die Rundung folgt dem veröffentlichten Benchmarkskript.

Nach der letzten Messung schreibt der Adapter Gesetz, Erklärung und Messband. Erst dann bewertet der unveränderte Prüfer des Veranstalters die Vorhersage auf seinen festgelegten Testfällen. Die Kennzahl normalisiert den mittleren quadratischen Positionsfehler mit der vom Veranstalter tabellierten Weltvarianz. Dies unterscheidet sich von den vier zufälligen Testtrajektorien und der Normierung pro Trajektorie im [früheren Versuch](README.md). Jede Ergebniszeile enthält die Hashes des eingefrorenen Gesetzes und der Erklärung. Ein nichtendlicher Fehler erhält einen eigenen Status. Die unveränderten Ausgaben des Lerners bleiben in beiden Fällen verfügbar.

## Ergebnis mit fünf Käufen

Auf den acht unterstützten Welten erreichten bei jeweils zwei Seeds drei von 16 aktiven Modellanpassungen und vier von 16 Anpassungen mit Zufallswahl die Fehlergrenze 0,1. Die drei gemeinsamen Treffer stammen von `gravity`, `fractional` und `extra_dimensions`, jeweils auf Seed 0. Den vierten Treffer erzielte die Zufallswahl bei `yukawa` auf Seed 0 (0,0673 gegenüber 0,1106). Bei `coulomb_easy` auf Seed 1 lieferte das zufällig erlernte Modell einen nichtendlichen Fehler. In den 15 beidseitig endlichen Paaren hatte die gezielte Auswahl achtmal den kleineren Fehler. Die Schwelle misst nur die Trajektorienvorhersage.

Für `circle`, `ether` und `hubble` meldete der Adapter jeweils ein nicht unterstütztes Eingabeformat. Die verbleibenden Sondentopologien `three_species` und `dark_matter` verfehlten die Fehlergrenze auf beiden Seeds mit beiden Verfahren. Diese Auswertung verwendet gegenüber der historischen Messreihe gleichzeitig mehr Rauschen, andere Testfälle und eine andere Normierung. Der Vergleich isoliert die Ursache der geänderten Trefferzahl nicht.

[Alle 44 Einzelergebnisse](public-suite-scores.tsv) · [Vier Auswertungsjobs einschließlich Messbändern, Gesetzen und Erklärungen](https://github.com/carstenartur/Regelsuche/actions/runs/48171628487)

Der [getrennte Java-SDK-Vergleich](sdk-public-tapes.md) trainiert auf den aufgezeichneten Beobachtungen eines Seeds und bewertet neue Anfangsbedingungen des anderen Seeds.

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

Die Ausgaben stehen in `scores.tsv`, einer Python-Datei und einer Texterklärung je abgeschlossener Anpassung sowie dem zugehörigen JSON-Messband. Mit `--worlds gravity` ist derselbe Lauf für eine einzelne Welt möglich. Ergebnisse verschiedener Konfigurationen gehören in getrennte Verzeichnisse. Der verlinkte Auswertungslauf führte diese Standardeinstellungen in vier Teilmengen aus.

## Eingefrorene Evidenz und vollständiger Nenner

Neue Läufe schreiben vor der ersten Messung `manifest.json`: ausgewählte Welten und Seeds, beide Auswahlverfahren, Budget, Rauschen, Weltvarianzen, Prüferrevision, Hashes der tatsächlich vorhandenen Python-Quellen, Python-/Paketversionen sowie CPU- und Threadumgebung. Der Quellstand nennt auch vorhandene lokale Änderungen. `manifest.sha256` bindet diese Angaben; der lokale Zeitstempel ist keine unabhängige Vorabregistrierung.

Ein gewöhnlicher Fehler bei Erhebung, Anpassung, Export oder Bewertung erhält eine eigene Ergebniszeile und eine gehashte Fehlerdatei. Weitere Versuche laufen weiter. Ein manueller Abbruch und Speichererschöpfung brechen weiterhin ab; ein unvollständiger Lauf kann keine gültige Zusammenfassung erzeugen. Nicht unterstützte Formate und nichtendliche Bewertungen bleiben im Nenner.

Nach dem Lauf prüft der Auditor die gesamte vorab deklarierte Kombination aus Welt, Seed und Auswahlverfahren. Er lehnt fehlende oder doppelte Zeilen, geänderte Gesetze, Erklärungen und Messbänder, abweichende Budgets, falsche Normalisierung sowie nichtendliche oder negative als gültig ausgegebene Fehler ab. Auch ein neu gehashtes, verkürztes Messband wird erkannt. Die Zusammenfassung zählt Treffer gegen **alle** deklarierten Welt-Seed-Paare und weist endliche direkte Fehlervergleiche getrennt aus. Sie bezeichnet das Ergebnis ausdrücklich als reine Trajektorienbewertung; eine offizielle Pass@k-Wertung benötigt weiterhin die Erklärung und das Veranstalterprotokoll.

```bash
target/discoverphysics-venv/bin/python scripts/discover_physics/evidence.py target/discoverphysics-public
```

Die zusätzliche Evidenzprüfung verändert den Lerner nicht. Die 25 lokalen Adaptertests, davon 14 neue Evidenztests, bestanden am 10. Dezember 2026. Die historischen 44 Werte oben werden dadurch weder neu berechnet noch verbessert; historische Verzeichnisse ohne Manifest werden nicht nachträglich als vorab eingefroren ausgegeben.

### Warum drei Formate mehr als einen Parser benötigen

Das veröffentlichte Ringformat kauft Experimente über Radius und Tangentialgeschwindigkeit, verlangt bei der Vorhersage aber beliebige Anfangszustände aller elf Teilchen. Das massenbehaftete Sondenformat ergänzt eine saubere Massenliste und verlangt die Simulation aller 26 Teilchen. Die bisherige Zweiteilchenanpassung und das Modell neutraler Sonden erfüllen diese Verträge nicht. Ein reines Weiterleiten der Signaturen würde eine vorhandene Modellgrenze verschleiern. Eine allgemeine Erweiterung benötigt gemeinsame Mehrteilchendynamik im mathematischen Java-Kern, passende SDK-Typen und eine Bewertung auf zurückgehaltenen Trajektorien. [Öffentliches Ringprotokoll](https://github.com/SampsonML/DiscoverPhysics/blob/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5/PhysicsSchool/prompts/circle_instructions.md) · [Öffentliches Massenprotokoll](https://github.com/SampsonML/DiscoverPhysics/blob/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5/PhysicsSchool/prompts/probes_with_masses_instructions.md)

### Später qualifizierte gemeinsame Mehrteilchenadapter

Der [separat eingefrorene Lauf vom 10. Dezember](../integral-particle-dynamics/public-v1.md) hat diese gemeinsame Java-Modellklasse inzwischen tatsächlich ausgeführt. Alle zwölf neuen Läufe sind endlich: Ringvertrag 4/4 unter der Trajektoriengrenze, beide massenbehafteten Welten jeweils 0/4. Damit sind alle elf öffentlichen Weltverträge ausführbar adaptiert; eine allgemeine Genauigkeitsüberlegenheit folgt daraus nicht. Die 44 historischen Zeilen oben bleiben unverändert.

Der [neue Dreiarm-Vergleich](../integral-particle-dynamics/public-v2.md) erhält alle 18 Ergebnisse auf identischen Beobachtungen. Die schwache Positionsform bleibt nach ihrem gemischten Befund opt-in. Die Python-Einstiege transportieren nur Daten und benötigen einen konfigurierten Java-25-/SDK-Classpath; Fit, Auswahl und Integration liegen im gemeinsamen Java-Kern. Die Gesetze sind keine alleinstehenden Python-Einsendungen. Beide Läufe und ihre exakten historischen Quellen sind [verlustfrei archiviert](../integral-particle-dynamics/evidence-packaging.md).

## Teilnahme und offene Bewertungsfragen

Der Vergleich verwendet fünf Versuche pro Lauf und zwei Seeds. Das öffentliche Beispiel der Autoren konfiguriert 16 Runden und fünf Prozent Rauschen. Die aktuelle Rangliste verwendet für Pass@k fünf Seeds und bewertet zusätzlich die Erklärung. Ihr veröffentlichter Grenzwert für die Erklärung ist 0,9, das Skript der festgelegten Simulatorrevision verwendet 0,75. Die hier ausgegebenen Trajektorienfehler reichen für keine offizielle Bestehensquote aus. [Öffentliche Rangliste und Kontakt](https://sampsonml.github.io/DiscoverPhysicsLeaderboard/) · [Simulator und Beispielkonfiguration](https://github.com/SampsonML/DiscoverPhysics/tree/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5) · [Benchmark-Publikation](https://arxiv.org/abs/2605.26087)

Am 8. Dezember 2026 wurde [DiscoverPhysics-Issue #5](https://github.com/SampsonML/DiscoverPhysics/issues/5) eröffnet. Die Anfrage enthält den öffentlichen Lauf und bittet um Klärung der Zulassung deterministischer symbolischer Agenten, des Rundenbudgets, der Seeds, des Erklärungsrichters, der Behandlung fehlender Eingabeformate und des Wegs zur blinden Prüfung. Eine offizielle Wertung steht aus.

Der Veranstalter bittet vor Aufnahme um Kontakt. Den Zugriff auf die privaten Welten prüfen die Autoren nach einer gesonderten Anfrage über [Hugging Face](https://huggingface.co/mattWiemann/DiscoverPhysics).
