# Regelsuche als srbf-Worker

Der Worker verwendet denselben Python-Estimator und dieselbe Java-25-SDK-CLI
wie der vorhandene [CAVA-SRBench-Adapter](../srbench/README.md).
Es gibt keinen zweiten mathematischen Solver. Die Standardkombination
`joint` / `parsimonious` und die 45-Sekunden-Grenze bleiben erhalten.

## Stand und Grenzen

Die [lokale Qualifikation](qualification.json) prüft die echte Installation,
einen Java-Fit, das unveränderte Socket-Protokoll des festgeschriebenen
Upstream-Runners und den tatsächlichen Framework-Befehl `srbf check`.
Die vierzehn Python-Grenzprüfungen, die elf gezielten
Java-CLI-Tests, die Installation über zwölf
Maven-Reaktormodule sowie das Upstream-Layout des CAVA-Adapters bestehen.
Der installierte SDK-Fit liefert für `y = 2*x + 3` an den zwei außerhalb
des Trainingsintervalls liegenden Stellen `-3.25` und `4.5` die Vorhersagen
`-3.5` und `12.0`. Nach einem fehlerhaften Auftrag kann derselbe Worker
wieder rechnen. Veränderte externe Eingaben und Katalogkennungen ändern
die anschließend ermittelte Formel nicht.

Der [unveränderte Kompatibilitätscheck](receipts/2026-12-11-framework-check.log)
des festgeschriebenen srbf-Commits besteht alle 14 Schritte auf zwei
Nguyen-Problemen mit jeweils 512 Stütz- und 512 externen Punkten.
Der originale Judge bewertet alle 195 bzw. 156 exportierten Kandidaten;
beide ausgewählten Formeln erfüllen dort die numerische Recovery-Prüfung.
Diese zwei neu gezogenen Samples sind ein Integrationstest. **Das ist kein
srbf-Benchmarkresultat und kein gepaarter Leistungsgewinn.** Die vollständigen
Kataloge und ein CAVA-Dockerlauf wurden nicht ausgeführt. Es gibt keine neue
Einreichung und keinen nachgewiesenen Ranggewinn.
Die Maven-Installation kompiliert die Tests und
die vorhandenen strengen Compilerprüfungen; `-DskipTests=true` führt die
Testfälle bei der Installation selbst nicht aus. Die gesonderten Prüfungen
oben sind einzeln im Nachweis vermerkt.

Die zuschaltbare CLI-Option `--export-candidates true` exportiert jeden
Eintrag der endgültigen SDK-Rangliste mit unveränderter Ausdrucksreihenfolge.
Die bisherige CLI-Ausgabe und der bisherige CAVA-Standard bleiben ohne
diese Option unverändert. Der Worker fordert den Export an und schreibt
`candidate_export: complete_final_ranking` in die Provenienz.
Die [Upstream-Vorgaben](https://github.com/psaegert/srbf/blob/aa0d6fa6a499eb890166553ade236c5390d72bd1/docs/adapters.md#candidates)
verlangen bei Methoden mit mehreren finalen Kandidaten deren Export.
Der Python-Adapter prüft die lückenlose Nummerierung, die Anzahl und die
Gleichheit von ausgewählter Formel und Kandidat am gemeldeten Rang. srbf
erhält alle Ausdrücke sowie den SDK-Rang jedes Eintrags. Es findet kein
weiterer Fit für den Export statt. Der zusätzliche CV-Export enthält die
vollständige endgültige symbolische Rangliste und anschließend die verfügbaren
Referenzfits `linear`, `ridge`, `interaction`, `quadratic` in dieser Reihenfolge.
Er trägt die Kennung `complete_final_pool`. `pool_index` und
`selected_pool_index` bezeichnen Plätze in diesem Bestand; `sdk_rank` bleibt
für Referenzfits null. Die bisherigen skalaren SDK-Rang- und Anzahlfelder
behalten ihre Bedeutung. Die Auswahl wird durch den Export nicht wiederholt.

Die optionalen Worker-Einstellungen `provider` und `provider_config` reichen
die [typisierten Providerpläne](../../docs/discovery/equation-provider-portfolios.md)
an dieselbe CAVA-Brücke weiter. Neue Namen sind `projected-response`,
`polynomial-modulation`, `additive-knots`, `log-integral` und `portfolio`
(alle fünf einschließlich `bidirectional`); Kommalisten sind möglich.
Jede CV-Teil- und Abschlusssuche erhält frische Provider und dieselben expliziten
Grenzen. `max_time` begrenzt den vollständigen Worker-Fit. Die vom SDK bestätigte
Konfiguration und indizierte Arbeitsdiagnostik bleiben in `extra` erhalten.

Die ursprünglichen Qualifikationsbelege oben bleiben unverändert; diese
zusätzlichen Integrationspfade sind kein neuer Wettbewerbsvergleich.
**Vor einem Upstream-PR stehen
die vollständigen Upstream-Prüfungen und der CAVA-Containerlauf noch aus.**

## Schreibweise für den unveränderten Judge

Der [erste vollständige Check](receipts/2026-12-11-framework-check-before-sign.log)
fand eine echte Vertragslücke: Der Standard-Judge liest `sign(...)` nicht.
Dadurch blieben 1 von 221 bzw. 6 von 152 finalen Kandidaten ungelesen,
obwohl die beiden ausgewählten Formeln bereits funktionierten. Der Worker
schreibt diese Funktion jetzt ausschließlich für srbf folgendermaßen:

```text
sign(t) = ceil(min(max(t, -0.0), 1.0)) + floor(max(min(t, 0.0), -1.0))
```

Die erste Hälfte ergibt für positive Werte 1, sonst eine vorzeichenbehaftete
Null; die zweite ergibt für negative Werte -1, sonst eine
vorzeichenbehaftete Null. Die originalen IEEE-Operatoren des Judges erhalten
dabei beide Nullvorzeichen. Ebenso bleiben die Ergebnisse für Unendlichkeiten
und NaN erhalten. Der [gesonderte Original-Judge-Nachweis](receipts/2026-12-11-sign-judge.json)
prüft fünf Ausdrücke an jeweils 4.208 Werten, darunter jeden binären Exponenten
von der kleinsten Subnormalzahl bis zur größten normalen Zweierpotenz,
beide Nullvorzeichen, Extremwerte, `1/sign(t)` und verschachteltes `sign`.

Die AST-basierte Abbildung ersetzt nur diese Funktionsaufrufe und erhält
alle anderen Quellbytes, Konstanten, Kandidaten und Ränge. Die Ausdrücke
vor dieser Schreibweise stehen zusätzlich unter
`candidate_extras.expression_before_judge_spelling`; `sdk_rank` ordnet sie
der ursprünglichen Rangliste zu. Der Judge bepreist den längeren
ausgegebenen Ausdruck. Auch die doppelte Auswertung des Arguments kostet
Zeit. Diese Kosten werden weder herausgerechnet noch als gleichwertige
Ausdruckskomplexität behauptet. Die Standardengine, Solverparameter,
Auswahlregel und der bestehende CAVA-Ausdruck bleiben unverändert.
Der IEEE-Nachweis gilt für diese `sign`-Abbildung. Er beweist keine
allgemeine Übereinstimmung aller nativen Modell-Schutzregeln mit ihren
exportierten Formeln.

## Umgebung und Installation

[environment.yml](environment.yml) beschreibt eine getrennte Umgebung mit
Java 25, Maven 3.9.16 und festgeschriebenen Python-Paketversionen.
Das Modell verwendet keine Gewichte. Der Python-Worker selbst benötigt
keine srbf-Installation; der Framework-Prozess läuft getrennt.

```bash
conda env create --prefix "$PWD/.venv-srbf-worker" -f research/srbf/environment.yml
conda activate "$PWD/.venv-srbf-worker"
bash research/srbf/install.sh
python research/srbench/installation.py check --prefix "$CONDA_PREFIX"
python -m unittest discover -s research/srbf -p 'test_*.py' -v
```

Für einen gefüllten lokalen Maven-Cache:

```bash
REGELSUCHE_OFFLINE=1 REGELSUCHE_MAVEN_REPO=/pfad/zum/m2 \
  bash research/srbf/install.sh
```

`REGELSUCHE_MAVEN` kann den Maven-Programmpfad festlegen. Es werden keine
Compilerregeln gelockert. Die Installation schreibt Java- und
Python-Artefaktprüfsummen nach `share/regelsuche/installation.json` und
meldet, ob der benutzte Git-Stand lokale Änderungen enthält.
`installation.py check` prüft die tatsächlich importierten Python-Dateien,
alle installierten JARs und anschließend einen echten SDK-Fit mit
Formel-/Vorhersagevergleich. Ein abweichender `REGELSUCHE_CLASSPATH`
wird bei dieser Installationsprüfung abgewiesen.

## Upstream-Protokoll lokal prüfen

Die [Quellenbindung](upstream.json) nennt Commit, Git-Blob und SHA-256 des
originalen Runners. Eine lokale Kopie kann ohne weitere Downloads benutzt
werden. Der Prüfer lehnt andere Bytes ab:

```bash
python research/srbf/verify_protocol.py --runner /pfad/zu/srbf/src/srbf/worker/runner.py
```

Er startet den originalen Runner und den Regelsuche-Worker in einem
separaten Prozess, spricht dessen echtes Socket-Protokoll und prüft
Initialisierung, zwei gültige Fits, einen fehlerhaften Auftrag und sauberes
Beenden. Er ersetzt weder die Upstream-Tests noch den Judge.

## Framework-Check

Das [Beispiel](config.yaml) beschränkt sich auf Nguyen und verwendet die
Upstream-Stichprobengrößen 512/512. `x_val` und `meta` erreichen den Solver
nicht. Ausschließlich `x` und `y` dienen der Suche und internen Auswahl.
Die externe Bewertung übernimmt der Framework-Judge aus der ausgegebenen
Formel. Fitfehler werden als Fehler erhalten und liefern keine Ersatzformel.

Die lokale Framework-Umgebung verwendet Python 3.12.16, srbf am in
`upstream.json` festgelegten Commit, SimpliPy 0.15.1, symbolic-data 0.19.0
und das CPU-Paket torch 2.15.0+cpu. Das Framework verlangt torch als
Abhängigkeit; es wurden keine neuronalen Baselines oder Modellgewichte
installiert. Die tatsächlich verwendeten Paketversionen und die Hashes
der unveränderten Engine-Dateien stehen in `qualification.json`.
Der erste Umgebungsversuch brauchte zusätzlich `socksio==1.0.0` für den
vorhandenen SOCKS-Transport; der folgende unveränderte Asset-Download
funktionierte ohne Zugangsdaten.

Mit dieser separat installierten srbf-Umgebung lautet der geprüfte Aufruf:

```bash
export SRBF_ROOT="$PWD"
# Der Java-25-Pfad muss auch im Framework-Prozess und damit im Worker gelten.
srbf check -c research/srbf/config.yaml --problems 2
```

Der Framework-Prozess muss die Standardengine `acj-4-llm_0.15` erreichen
können; der Worker verwendet weiterhin seine separate Umgebung und die
installierten Java-Artefakte. `verify_judge.py --engine <config.yaml>` prüft
die sign-Schreibweise mit dem tatsächlichen Framework-Reader und
Engine-Evaluator; dafür müssen auch die beiden installierten
Python-Brückendateien importierbar sein.

Ein weitergehender Lauf mit `srbf run` braucht einen zuvor festgelegten
Vergleich und eine breitere Katalogprüfung. Die unveränderten Upstream-
Prüfungen `pre-commit run --all-files` und `pytest tests` sowie der vollständige
CAVA-Containerlauf stehen noch aus. Aus dem bestandenen Integrationstest
folgt keine Freigabe zur erneuten Wettbewerbseinreichung.

## Abgrenzung der noch offenen vollständigen Testsuite

Die [Quellprüfung vom 12. Dezember 2026](receipts/2026-12-12-upstream-scope.json)
bezieht sich auf denselben vollständigen Upstream-Commit. Ein pauschaler
Aufruf von `pytest tests` würde echte Fitter-Replays auslösen:
[`tests/test_fit_fixtures.py`](https://github.com/psaegert/srbf/blob/aa0d6fa6a499eb890166553ade236c5390d72bd1/tests/test_fit_fixtures.py)
verwendet 348 gespeicherte Fälle zu 290 Problemen aus 88 Katalogen des
Release 2026-12. Darunter sind 25 Fälle zu 22 ERBench-Problemen aus sechs
Katalogen. Für diese Umfangsprüfung wurden nur Metadaten gezählt, keine
Formeln, Targets oder Fitwerte ausgegeben oder bewertet. Diese Replays
bleiben bis zu einer gesonderten Festlegung außerhalb der Transportqualifikation.

Folgende Dateien wurden auf ihre tatsächliche Datennutzung gelesen. Sie
können getrennt von diesen gespeicherten Benchmark-Replays geprüft werden,
sobald die festgeschriebene Framework-Umgebung verfügbar ist:

| Upstream-Datei | Tatsächlicher Umfang |
| --- | --- |
| `tests/test_benchmark.py` | Treiberkontrollen mit konstruierten Arrays und einfachen Testadaptern. |
| `tests/test_pysr_suite.py` | Konfigurationserzeugung, `--dry-run` und abgefangener Prozessaufruf; kein PySR-Fit. |
| `tests/test_eval/test_catalog_source.py` | Selbst erzeugte `Problem`-Objekte und inline gespeiste `ProblemSource`; kein Katalogdownload. |
| `tests/test_fit_units.py` | Echte Refiner-Aufrufe auf kleinen, im Test erzeugten Funktionen. |
| `tests/test_baselines/test_brute_force_model.py` und `test_lample_charton_model.py` | Kleine konstruierte Ausdruckspools; echte lokale Fitkontrollen ohne gespeicherten Release-Katalog. |
| `tests/test_eval/test_acceptance_recheck.py` | Echte Oracle-/Judge-Läufe auf einem ausdrücklich im Test konstruierten Spielzeugkatalog. |

Dies ist eine positiv geprüfte Teilliste, keine Behauptung über alle übrigen
Dateien. Auch die synthetischen Fitkontrollen wurden in dieser Fortsetzung
nicht gestartet. `pre-commit run --all-files` führt nach seiner Konfiguration
Format-, Flake8- und Mypy-Prüfungen aus; wegen automatisch ändernder Hooks
gehört es in eine eigene Kopie des unveränderten Upstream-Stands.

Zu Beginn dieses Fortsetzungsschritts fehlten unter anderem pytest, pre-commit,
PyTorch, SimpliPy, symbolic-data und die Engine-Dateien. In den dafür geprüften
Cacheorten fand sich keine erhaltene Framework-Umgebung. Das ist keine
Behauptung einer Netzwerksperre: Eine getrennte Wiederherstellung anhand der
bereits dokumentierten Paketversionen ist möglich. Bei dieser Quellprüfung
wurden keine Modellpakete oder Gewichte installiert und keine Tests gestartet.
Die komplette Upstream-Suite und pre-commit bleiben in diesem Nachweis offen.
Der separat über Maven
ausführbare [CAVA-Containercheck](../srbench/README.md#originalen-cava-container-über-maven-prüfen)
prüft ausschließlich den CAVA-Vertrag und ersetzt diese offenen srbf-Prüfungen
nicht.

## Primärquellen

- [srbf: Worker-Vertrag und Beiträge](https://github.com/psaegert/srbf/blob/aa0d6fa6a499eb890166553ade236c5390d72bd1/docs/adapters.md)
- [srbf: Zeitmessung und Provenienz](https://github.com/psaegert/srbf/blob/aa0d6fa6a499eb890166553ade236c5390d72bd1/docs/fairness.md)
- [srbf: Framework-Abhängigkeiten](https://github.com/psaegert/srbf/blob/aa0d6fa6a499eb890166553ade236c5390d72bd1/pyproject.toml)
- [CAVA: Regeln der Beitragseinreichung](https://github.com/cavalab/srbench/blob/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/CONTRIBUTING.md)

Geprüft am 11. Dezember 2026. Der srbf-Committext spricht von 0.23; die
ausgelesene `pyproject.toml` deklariert 0.22.0. Deshalb ist die Revision durch
den vollständigen Commit-Hash gebunden und nicht aus dem Committext abgeleitet.
