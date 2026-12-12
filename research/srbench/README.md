# Regelsuche in CAVA SRBench

## Ergänzender Stand vom 12. Dezember 2026

Der gepinnte CAVA-Container wurde inzwischen im vorhandenen GitHub-Job über
denselben lokalen Maven-Einstieg erfolgreich qualifiziert:
[Lauf 48917422480, Versuch 2, Maven product and Docker authority](https://github.com/carstenartur/Regelsuche/actions/runs/48917422480/job/150472100014).
Der Schritt „Qualify the pinned CAVA container through the local Maven entry“
ist erfolgreich. Der gebundene Quellstand lautet
`095a2d30bbfdce1eac0e63abbcbdee7077567908`; das dazugehörige
[Artefakt `cava-container-qualification`](https://github.com/carstenartur/Regelsuche/actions/runs/48917422480/artifacts/16597934272)
bewahrt den Containernachweis. Status und Artefakt wurden am 12. Dezember erneut
geprüft. Dies ist ein Integrationsnachweis für diesen Commit, keine neue
Wettbewerbswertung und kein Nachweis einer Upstream-Aufnahme. Spätere Änderungen
am Adapter benötigen eine eigene Qualifikation.

Die [nachfolgende lokale Adapterqualifikation](../srbf/receipts/2026-12-12-complete-qualification/README.md)
prüft alle sieben Provider sowie vollständige CV- und Native-Exporte:
Alle acht Testdateien mit 130 Python-Tests und 47 Subtests bestehen. Der bestehende CAVA-Maven-Einstieg
führt diese synthetischen Regressionen inzwischen als zusätzliche Phase im
tatsächlich installierten Methodenimage aus. Ein erfolgreicher Containerlauf
dieser Erweiterung muss an den neuen Quellcommit gebunden werden.

## Ursprüngliche Integrationsprüfung vom 11. Dezember 2026

Die [Upstream-Quellenbindung](upstream.json) bestätigt den weiterhin
verwendeten `dev`-Commit `1a15b21e78b2b2ae45e5c45679f53d00452e4b16` und
den aktuellen `master`-Commit `2aabbb60dad41d6e5d52779ce134191a874b756c`.
Beide enthalten denselben Layoutprüfer und dieselben Beitragsvorgaben.
Der originale Layoutprüfer besteht für beide Adapterverzeichnisse.
Die [ergänzende Qualifikation](../srbf/qualification.json) prüft zudem eine
frische Offline-Maven-Installation und echte Java-Vorhersagen. Sie behauptet
keinen durchgeführten Upstream-Dockerlauf und keine neue Benchmarkwertung.

```bash
python research/srbench/verify_layout.py --script /pfad/zu/srbench/scripts/check_method_layout.py
python research/srbench/installation.py check --prefix "$CONDA_PREFIX"
```

Der Layoutprüfer wird vor seiner Ausführung gegen die aufgezeichnete
SHA-256 geprüft. Der Installer unterstützt `REGELSUCHE_MAVEN`,
`REGELSUCHE_MAVEN_REPO` und `REGELSUCHE_OFFLINE=1` zum Wiederverwenden
lokaler Werkzeuge und Caches. Java 25 wird vor dem Build geprüft;
Testkompilierung und strenge Compilerprüfungen bleiben aktiv. Eine aktive
Python-venv kann alternativ zu Conda das Installationsziel liefern.
Die beiden Python-Brücken und sämtliche installierten JARs werden mit
Prüfsummen aufgezeichnet und durch einen echten Fit nachgeprüft.
Der [srbf-Worker](../srbf/README.md) verwendet dieselben Komponenten.

Die [Upstream-Beitragsregeln](https://github.com/cavalab/srbench/blob/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/CONTRIBUTING.md)
sehen Beiträge gegen `dev` sowie Installation und ausführbare Methode in
getrennten Verzeichnissen vor. Ein Layout-/Installationsnachweis ersetzt
weder deren vollständigen Containerlauf noch eine Annahme durch Maintainer.

## Originalen CAVA-Container über Maven prüfen

Der zusätzliche lokale Einstieg benötigt JDK 25, Maven und einen erreichbaren
lokalen Docker-Daemon mit Buildx und dessen Standard-Docker-Treiber.
Host-Python, Host-Bash und eine lokale Conda-Umgebung sind dafür
nicht erforderlich. Im Projektstamm wird ausdrücklich der vollständige,
veröffentlichte Commit angegeben, dessen SDK und Adapter geprüft werden sollen:

```bash
mvn -B -ntp -pl maven-build-contract -Pcava-qualification \
  -Dregelsuche.cava.revision=VOLLSTAENDIGER_40_STELLIGER_COMMIT test
```

Der Java-Prüfer liest die Adapterbytes aus genau diesem Git-Commit und holt
den darin in `upstream.json` festgelegten CAVA-Stand. Er baut dessen originales
`baseDockerfile` mit einem einmaligen lokalen Image-Namen und kontrolliert
dessen tatsächliche Image-ID unmittelbar vor und nach dem Methodenbuild.
Beide Builds verwenden ausdrücklich den Standard-Docker-Treiber mit seinem
gemeinsamen lokalen Image-Store; die Testcontainer laufen per konkreter
Image-ID. Eine lokale Image-ID ist kein portabler `FROM`-Wert für BuildKit
([Upstream-Befund](https://github.com/moby/buildkit/issues/2204),
[Docker-Treiber](https://docs.docker.com/build/builders/drivers/docker/)).
Der Prüfer ergänzt CAVAs originales `alg-Dockerfile` im temporären Checkout um
`ARG REGELSUCHE_REVISION` sowie die Prüfung, dass dieses Argument gesetzt ist.
Der originale Installer bekommt den ausgewählten Commit als Buildargument;
es gibt keinen Rückfall auf einen beweglichen Branch. Diese kleine Ableitung
nutzt die [dokumentierte Custom-Dockerfile-Schnittstelle](https://github.com/cavalab/srbench/blob/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/scripts/make_docker_compose_file.sh).
Die Datei liegt nach dem Lauf im temporären CAVA-Methodenverzeichnis und
zusätzlich als `generated-Dockerfile.txt` im Nachweis. Die vorhandene
Container-Image-Policy bleibt unverändert.

Beim temporären JGit-Checkout verhindert ausschließlich die lokale
`info/attributes`-Regel `*.feather -filter` einen LFS-Smudge-Aufruf.
Die originale `.gitattributes` muss genau dem geprüften CAVA-Stand entsprechen;
sie und alle Quellblobs bleiben unverändert. Die unbenutzten Feather-Dateien
behalten ihre gespeicherten Pointerbytes. Eine konstruierte Java-Filterkontrolle
prüft ausdrücklich, dass der Filter ohne diese Regel aktiv wäre und mit der
Regel nicht aufgerufen wird. Der Vineyard-Test benötigt keine LFS-Daten.

Im gebauten Image laufen der unveränderte Layoutprüfer und die beiden
unverändert aus `test.sh` übernommenen pytest-Kommandos. Jeder Aufruf läuft
mit `bash -e`; das Upstream-Skript selbst setzt diese Shelloption nicht.
Die Prüfung weist ein Script mit zusätzlichen oder geänderten Befehlen ab.
Beide Tests verwenden ausschließlich `test/192_vineyard_small.tsv.gz`
mit CAVAs `test=True`. Der Testcontainer hat kein Netzwerk. Der Prüfer startet
keine Vergleichsvarianten, keinen `run_examples.py`-Aufruf und keine Katalogrunde.
Das installierte Manifest muss denselben Commit und Git-Baum sowie einen
unveränderten Quellstand ausweisen.

Eine anschließende eigene Phase prüft die synthetischen Adapter-, Provider-,
CV-, Native- und Worker-Regressionen mit diesem installierten SDK. Ihre
Alle acht Testdateien werden ebenfalls aus dem angegebenen Commit gelesen
und gehasht; eine Inventarkontrolle schützt vor ausgelassenen Adaptertests.
Geerbte Pytest-Auswahl- und Pluginparameter werden neutralisiert.
Die beiden Original-CAVA-Kommandos bleiben unverändert. Auch diese zusätzliche
Phase läuft ohne Netzwerk in einem eigenen, unverändert begrenzten Maven-Fork.
Die JUnit-Datei `adapter-tests.xml` und ihr SHA-256 bleiben im Nachweis erhalten;
`qualified` setzt jetzt zusätzlich den Erfolg dieser Phase voraus.

Unter `maven-build-contract/target/cava-qualification/run-*/` bleiben
Quellprüfsummen, beide Image-IDs, Installationsmanifest, die von CAVA
geschriebene Conda-Paketliste `environment.lock`, Docker-Kommandos,
Build-/Testlogs und der Erfolg oder Fehler erhalten. `qualified` wird erst
nach erfolgreichem Abschluss aller fünf Phasen wahr: Basisimage bauen,
Methodenimage bauen, `test_algorithm.py` ausführen, `test_evaluate_model.py`
ausführen, eigene Adapterregressionen ausführen. Jede Phase läuft in einer eigenen Surefire-Execution mit dem
unveränderten 600-Sekunden-Deckel. Die frühere Idee eines gemeinsamen
Neun-Minuten-Forks wäre zu kurz: Schon die zwei ursprünglichen Fitbudgets
betragen zusammen bis zu 720 Sekunden, noch ohne Imagebau. Jetzt bleibt
jedem Originaltest sein 360-Sekunden-Fitbudget innerhalb seiner eigenen
Phase. Pro Phase gilt ein Neun-Minuten-Abbruch mit zusätzlicher Zeit zum
Aufräumen vor dem unveränderten Forkdeckel; langsame Vor-/Nachbereitung
kann weiterhin als Timeout fehlschlagen. Die originale Alarm-Grace von
weiteren 360 Sekunden ist keine zugesagte zusätzliche Fitzeit und wird
durch den Maven-Deckel nicht erweitert.

Eine einmalige, für den Maven-Aufruf erzeugte Kennung verbindet die fünf
Phasen. Das neue Ausgabeverzeichnis muss zuvor fehlen. Jede Folgestufe
verlangt alle vorangegangenen Erfolge derselben Kennung und Revision und
prüft die Quellhashes erneut; alte Erfolge werden nicht übernommen. Ein
langsamer oder fehlgeschlagener Build liefert keinen Qualifikationsnachweis.
Der vorhandene GitHub-Job für Maven und Docker ruft genau diesen Maven-Einstieg
seriell auf und bewahrt die kompakten Nachweise als Artefakt auf.

**Historischer Stand der lokalen Fortsetzung vom 12. Dezember 2026:** In dieser
Umgebung fehlten Docker/Podman und ein erreichbarer Docker-Socket. Der lokale
Versuch konnte deshalb keinen Containerlauf belegen. Die Kontrollen des neuen
Prüfers ersetzen diesen Lauf nicht; der getrennte erfolgreiche GitHub-Lauf ist
oben ausgewiesen. Die früheren Nachweise wurden nicht überschrieben.
Die [gebundenen lokalen Belege](receipts/2026-12-12-container-controls.json)
enthalten die 25 bestandenen Kontrollen, den tatsächlichen Maven-Ausführungsplan
und den erwarteten Abbruch vor Fetch, Build oder Fit. Die unveränderten
Rohlogs und Surefire-XML liegen im dort referenzierten ZIP.

## Vorhandene Vergleichsversuche

Der Adapter übergibt eine anonyme Trainingsmatrix an das Java-25-SDK.
Die Python-Seite prüft, ob die CLI das angeforderte Profil und die Auswahl
bestätigt hat. Sie wertet die zurückgegebene Formel in Originaleinheiten aus.
Die [Ergebnisse](RESULTS.md) trennen den bekannten Qualifikationsfall, vier
weitere PMLB-Datensätze und den ergänzenden Test mit 20 Vineyard-Aufteilungen.
Die [Folgestudie zur Kreuzvalidierung](CROSS_VALIDATION.md) vergleicht dieselben
Aufteilungen mit und ohne konkurrierende lineare Regression.
Die [Stabilitätsprüfung](REFIT_STABILITY.md) vergleicht die endgültige
Formel mit den Teilmodellen und prüft 26 weitere Vineyard-Beobachtungen.

Der [Versuch mit regularisierten Formeln](REGULARIZED.md) ergänzt drei
Modellfamilien und trennt die Auswahlgüte von der Qualität der erzeugten
Kandidaten. Vier weitere Tabellen dienen als zusätzlicher Test.

Der [historische Transfervergleich der neuen Formelsuche](formula-transfer/README.md)
prüft `translated` und `recovered` auf denselben zwölf Aufteilungen mit
unveränderter innerer Auswahl. Beide Erweiterungen ergeben dort zwölf
Gleichstände gegenüber `shared`; die vollständigen 48 Fits bleiben als
Nullresultat dokumentiert.

## Lokal mit Maven starten

Vorausgesetzt sind Linux mit CPU-Affinität, Python 3.12, Git, Maven ab 3.9.9
und JDK 25. Alle Befehle laufen im Stamm des gepatchten Checkouts.
Der Kurztest benötigt keine Julia-Installation.

```bash
python3.12 -m venv .venv-srbench
. .venv-srbench/bin/activate
python -m pip install -r research/srbench/requirements.txt
SRBENCH_SUITE=smoke mvn -B -ntp -pl regelsuche-discovery-sdk -am \
  -Psrbench -Dtest=EquationFitCliTest,SrbenchComparisonTest test
```

Der vollständige Vergleich verwendet zusätzlich Julia 1.10.10 auf dem PATH.
Die Vorbereitung installiert das festgeschriebene Julia-Projekt außerhalb
der Zeitmessung. Sie prüft dessen Manifest und wärmt die Paketimporte auf.
Jeder Messlauf startet danach einen neuen Prozess. Im Benchmark selbst
arbeitet JuliaPkg offline.

```bash
python -m pip install -r research/srbench/requirements-pysr.txt
export PYTHON_JULIAPKG_EXE="$(command -v julia)"
bash research/srbench/prepare-pysr.sh
export PYTHON_JULIAPKG_PROJECT="$PWD/target/srbench-julia"
mvn -B -ntp -pl regelsuche-discovery-sdk -am -Psrbench -Dtest=SrbenchComparisonTest test
SRBENCH_SUITE=vineyard mvn -B -ntp -pl regelsuche-discovery-sdk -am \
  -Psrbench -Dtest=SrbenchComparisonTest test
SRBENCH_SUITE=pmlb90 mvn -B -ntp -pl regelsuche-discovery-sdk -am \
  -Psrbench -Dtest=SrbenchComparisonTest test
```

Ohne installiertes PySR protokolliert der Hauptlauf alle betroffenen Zeilen
als `not_run`. Eine defekte Installation führt zu einem Fehler. Die
Rechenzeit hängt von Hardware und Last ab. Standardmäßig läuft ein Auftrag
zur Zeit. `SRBENCH_JOBS=5` nutzt im Hauptlauf fünf getrennte CPUs für
fünf verschiedene Aufträge. Der zusätzliche Vineyard-Lauf nutzt höchstens
zwei CPUs und wiederholt die Seeds 0 bis 19 mit dem Standard, den Varianten
`robust/parsimonious`, `robust/bounded`, der kombinierten Kontrolle und OLS.
Der separate Lauf `pmlb90` wiederholt alle zwölf PMLB-Splits mit dem Standard,
`robust/bounded`, OLS und PySR. Er verwendet höchstens drei parallele Aufträge
mit jeweils 90 Sekunden und schreibt in `target/srbench-pmlb90`. Pro Verfahren
bleibt die Grenze bei einer CPU. Der Zusatzlauf ersetzt keinen Hauptlauf.

- `SRBENCH_CACHE` benennt den Eingangsdatenordner. Der Standard ist
  `target/srbench-inputs`. Nach der ersten Befüllung verhindert
  `SRBENCH_OFFLINE=1` weitere Datendownloads. Maven kann nach dem ersten
  erfolgreichen Build mit `-o` arbeiten. Ein lokales `SRBENCH_REPOSITORY`
  muss den fixierten CAVA-Commit enthalten.
- `-Dsrbench.python=/pfad/zur/venv/bin/python` wählt den Interpreter.
  `-Dsrbench.output=...` setzt das Ausgabeverzeichnis. Kurztest und Hauptlauf
  schreiben standardmäßig nach `target/srbench-comparison` und ersetzen dort
  ihre gleichnamigen Dateien. Vineyard schreibt nach `target/srbench-vineyard`.
- `manifest.json` enthält die geordneten Zeilenindizes und Datenprüfsummen.
  Im Hauptlauf kommen Versionsangaben und Quellprüfsummen hinzu.
  `runs.jsonl` enthält pro Versuch den Status, die Testvorhersagen und
  gegebenenfalls die Formel. `scores.csv` dient der Einzelprüfung.
  `paired.csv` vergleicht jeweils nur beidseitig erfolgreiche Aufteilungen.
  Auf fehlgeschlagene Läufe entfallen keine Ersatzwerte.
- Maven startet anschließend `audit.py`. Die Prüfung rekonstruiert die Splits,
  kontrolliert die Vollständigkeit und berechnet R² und MAE aus den
  Vorhersagen neu. Die Prüfung gespeicherter Rohdaten benötigt keinen
  erneuten Fit. Dafür das Verzeichnis mit `manifest.json` und `runs.jsonl`
  angeben. Die Prüfung schreibt `paired.csv` in dieses Verzeichnis.

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am -Psrbench \
  -Dtest=SrbenchComparisonTest -Dsrbench.auditOnly=true \
  -Dsrbench.output=target/srbench-comparison test
```

## Wiederholte Kreuzvalidierung

Für die drei zusätzlichen Läufe gelten dieselben Voraussetzungen wie oben.
Nur der dritte benötigt PySR. Jeder Lauf nutzt bis zu drei CPU-Kerne für
getrennte Aufteilungen und höchstens einen Kern je Verfahren. Alle sechs
inneren Fits und die Neuanpassung teilen sich eine einzige Zeitgrenze.

```bash
for suite in cv45 cv-vineyard cv-pmlb90; do
  SRBENCH_SUITE="$suite" mvn -B -ntp -pl regelsuche-discovery-sdk -am \
    -Psrbench -Dtest=SrbenchComparisonTest,RepeatedEquationValidationTest,EquationFitCliTest test || exit 1
done
```

| Lauf | Äußere Aufteilungen | Verfahren | Limit je Versuch |
| --- | ---: | ---: | ---: |
| `cv45` | 6 Datensätze × 3 Seeds | 6 | 45 s |
| `cv-vineyard` | Vineyard, Seeds 0 bis 19 | 8 | 45 s |
| `cv-pmlb90` | 4 PMLB-Datensätze × 3 Seeds | 7 einschließlich PySR | 90 s |

Die Ausgaben stehen in `target/srbench-<suite>`. Das Manifest fixiert auch
die innere Teilung. Der Audit prüft die Anzahl zurückgehaltener Vorhersagen,
die protokollierten Fehler und die Wahl des Gewinners. Der bisherige
Hauptlauf mit 28 Verfahren bleibt als getrennte Kontrollmessung erhalten.

## Stabilität der neu angepassten Formel

`RegelsucheRegressor(profile="robust", selection="cv_stable")` und
`--profile robust --selection cv_stable` aktivieren die Prüfung.
`cv_rejected_` enthält die verworfenen Regeln. Ihre ursprünglichen
Validierungsfehler bleiben in `cv_mse_` erhalten. Alle Regeln einschließlich
der linearen Regression müssen die Prüfung bestehen, um gewählt zu werden.
Ohne zulässige Regel enthält sich das Verfahren.

Nach der oben beschriebenen Installation im Checkout ausführen. Die letzten
beiden Reihen erfordern für vollständige Werte die PySR-Umgebung.

```bash
export SRBENCH_JOBS=1
for suite in stable-vineyard stable-panel stable-confirm stable-unseen stable-pairs90; do
  SRBENCH_SUITE="$suite" mvn -B -ntp -pl regelsuche-discovery-sdk -am \
    -Psrbench -Dtest=SrbenchComparisonTest,RepeatedEquationValidationTest,EquationFitCliTest test || exit 1
done
```

| Reihe | Daten und Zweck | Grenze |
| --- | --- | ---: |
| `stable-vineyard` | 20 weitere Seeds, Standard, cv, cv_stable und OLS | 45 s |
| `stable-panel` | 10 Tabellen × 3 Seeds, cv, cv_stable und OLS | 45 s |
| `stable-confirm` | Galaxy und Nikuradse nach Festlegung der Prüfung | 45 s |
| `stable-unseen` | 20 bekannte Vineyard-Zeilen zum Lernen, 26 weitere zum Testen | 90 s |
| `stable-pairs90` | Direkter Vergleich mit PySR auf allen 30 Panel-Aufteilungen | 90 s |

Die beiden ergänzenden Reihen `stable45` und `stable-fresh` vergleichen den
Standard und beide CV-Varianten mit OLS und PySR. Die zweite Reihe enthält
sechs weitere scikit-learn-Verfahren. Die `stable`-Reihen starten jeweils
standardmäßig einen Worker. Ein höheres `SRBENCH_JOBS` erlaubt Parallelität
innerhalb der CPU-Affinität bis zum Maximum der jeweiligen Reihe. Ein Fit
behält einen Kern. Mehrere Julia-Starts können den Speicher stark belasten.
Die Reihen nacheinander starten. Die Artefakte landen in `target/srbench-<suite>`.

## Konfiguration im Adapter

```python
from methods.regelsuche.regressor import RegelsucheRegressor
est = RegelsucheRegressor(profile="robust", selection="bounded", max_time=45)
est.fit(X_train, y_train)
prediction = est.predict(X_test)
print(est.family_, est.rank_, est.candidate_count_, est.raw_model_)
```

Die CLI akzeptiert dieselben Namen über `--profile` und `--selection`.
Ohne Parameter bleibt das ursprüngliche Protokoll mit einer FORMULA-Zeile
erhalten. `joint/parsimonious` bleibt der Standard. Rang 1 ist das erste
Modell der regulären Validierungsrangliste. Die Anzahl zählt Einträge,
auch wenn mehrere dieselbe Formel darstellen.

| Profil | Neu hinzukommende Suche |
| --- | --- |
| joint | broadSearch mit gemeinsamen Koordinatenpaaren |
| recombined | Zwei nichtlineare Antworten gemeinsam anpassen |
| expanded | Weitere zusammengesetzte Koordinaten und gemischte Faktoren |
| projected | Additive Terme und Quotienten über Projektionen |
| decimal | Kurze Dezimalvarianten der Koeffizienten |
| nested | Verschachtelte Koordinatengesetze |
| inner | Koeffizienten innerhalb von Funktionsargumenten |
| shared | Gemeinsam verwendete Teilausdrücke |
| robust | Robuste Anpassungen einschließlich Wechselwirkungen |
| translated | Verschobene Wurzel- und Exponentialantworten auf Basis von shared |
| recovered | Rationale Koeffizientenrekonstruktion auf Basis von translated |

Die Profile bis `shared` bauen aufeinander auf. `robust` und `translated`
erweitern `shared` unabhängig voneinander; `recovered` erweitert `translated`.

| Auswahl | Regel ausschließlich anhand der Trainingsdaten |
| --- | --- |
| parsimonious | Einfachste kompatible Hypothese, ersatzweise regulärer Gewinner |
| best | Erster Validierungsrang |
| relative | Relative Randfehler und validierte einfache Konstanten |
| extrapolation | SDK-Heuristik für einen unbekannten äußeren Bereich |
| guarded | Intervallprüfung im Trainingsquader, je Seite um eine halbe Spannweite erweitert |
| bounded | Alle beobachteten Eingaben erneut auswerten, Zielbereich je Seite um eine Zielspannweite erweitern |
| cv_symbolic | Zwei dreifache Kreuzvalidierungen über bounded, parsimonious, best und relative |
| cv | Dieselbe Auswahl mit zusätzlicher linearer Regression samt Achsenabschnitt |
| cv_stable | Wie cv, zusätzlich müssen mindestens vier von sechs Teilmodellen die endgültigen Vorhersagen an jedem Prüfpunkt stützen |
| cv_regularized | Wie cv_stable, zusätzlich regularisierte lineare, Wechselwirkungs- und quadratische Modelle |

Bei `cv`, `cv_symbolic`, `cv_stable` und `cv_regularized` sind mindestens zwölf Trainingszeilen nötig.
`cv_winner_`, `cv_mse_` und `cv_predictions_` nennen die gewählte Regel,
den mittleren quadratischen Fehler je zulässiger Regel und die Zahl der
Prüfvorhersagen je Regel. Ein linearer Gewinner hat Familie `linear` und
Rang sowie Kandidatenzahl null. Dasselbe Rangschema gilt für die direkten
Fits `ridge`, `interaction` und `quadratic`. Bei `cv_regularized` enthält
`cv_models_` alle verfügbaren neuen Formeln nach Anpassung an die gesamten
Trainingsdaten, auch bei verworfenen Regeln. Nur `raw_model_` ist ausgewählt.
Ein neuer Fit löscht die alten Diagnosen.

Die optionalen Parameter `provider="none"` und `provider_config=None` erweitern
die gewählte native Suchstrategie um einen
[typisierten Providerplan](../../docs/discovery/equation-provider-portfolios.md).
`provider` akzeptiert die sieben Namen `bidirectional`, `projected-response`,
`polynomial-modulation`, `additive-knots`, `log-integral`, `knot-interactions`
und `dynamic-sparse`, deren Kommalisten oder `portfolio` für die bisherigen
ersten fünf Anbieter. `provider_config` transportiert stattdessen eine vollständige
kanonische v1-/v2-Konfiguration; beide Angaben werden nicht kombiniert.
`provider_configuration_`, `provider_names_` und `provider_evidence_` enthalten
die bestätigte Konfiguration und die indizierten SDK-Diagnosen.

Mit `export_candidates=True` stehen alle endgültigen Kandidaten in
`candidate_models_` beziehungsweise `candidates(est, X)` bereit, auch bei CV.
Der CV-Bestand enthält zuerst die vollständige symbolische Rangliste, dann die
verfügbaren aktivierten Referenzfits. `candidate_sources_` und
`candidate_symbolic_ranks_` benennen die Herkunft; Referenzfits haben Rang null.
`selected_pool_index_` ist der separate einsbasierte Platz der ausgewählten
Formel, `pool_count_` die vollständige Bestandsgröße. Die bisherigen Felder
`rank_` und `candidate_count_` bleiben unverändert, auch bei Referenzgewinnern.
Die sechs Fold-Suchen und die Abschlusssuche erhalten jeweils frische Provider
mit demselben Budget. `max_time` gilt weiterhin für den gesamten Adapter-Fit.

`guarded` und `bounded` prüfen bis zu 32 verschiedene validierte Ausdrücke.
Sie können sich enthalten. Die Intervallprüfung braucht eine maschinenlesbare
Darstellung und kann auch bei gültigen Formeln ergebnislos bleiben.
Die endliche Prüfung `bounded` garantiert keine Polstellenfreiheit zwischen
den Messpunkten. Die zusätzliche Benchmark-Kontrolle `robust/linear_guard`
nutzt bei Verletzung derselben Trainingsgrenzen eine neu angepasste lineare
Regression. Sie ist eine separat ausgewiesene Kombination aus SDK und
scikit-learn. Der Adapter ersetzt keinen Kandidaten stillschweigend durch OLS.

## Verfahren und Daten

Der Hauptlauf umfasst alle neun Profile mit `parsimonious`, die fünf
weiteren Auswahlen jeweils mit `joint` und `robust`, die kombinierte Kontrolle,
PySR und sieben scikit-learn-Verfahren. Das ergibt 28 Verfahren auf sechs
Datensätzen mit den Seeds 42, 137 und 2026. Keine Auswahl erfolgt anhand der
Testzielwerte. Jeder Worker erhält Trainingsdaten und Testeingaben. Die
Testzielwerte verbleiben bei der Auswertung. Jedes Verfahren bekommt
dieselben geordneten 75/25-Zeilensplits in Originaleinheiten, ohne
Zusatzrauschen und ohne Hyperparametersuche. Für PySR und stochastische
Referenzverfahren ist der Seed auch der Modellseed.

Die beiden Fixtures stammen aus
[CAVA](https://github.com/cavalab/srbench/tree/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/experiment/test).
Vier weitere Regressionstabellen stammen aus
[PMLB](https://github.com/EpistasisLab/pmlb/tree/7c1f4bdc00136dc2e55c87fa6b8ba6e8af6d1a68/datasets).
Die sechs komprimierten Dateien sind per SHA-256 fixiert.
Die [Referenzklassen](https://github.com/cavalab/srbench/tree/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/experiment/methods)
sind LinearRegression, KernelRidge mit linearem Kernel, LassoLars,
RandomForestRegressor, AdaBoostRegressor, SGDRegressor und MLPRegressor.
Die unskalierten Eingaben können insbesondere SGD und MLP benachteiligen.
PySR 1.5.9 läuft seriell und deterministisch mit maximal 12.000 Auswertungen,
1.000 Iterationen und vier Populationen. Die weiteren Parameter und Operatoren
stehen in [benchmark_worker.py](benchmark_worker.py). Der Versuch verwendet
die lokale PySR-Konfiguration aus dem Regelsuche-Umfeld statt des langen
CAVA-Wettbewerbsprofils.

Die harte Grenze von 45 Sekunden im Hauptlauf umfasst Start, Bibliotheksimporte, Fit,
Vorhersage und Prozessende. Bei Überschreitung beendet der Treiber die
Prozessgruppe. Die CPU-Affinität wird vor dem Import der numerischen
Bibliotheken gesetzt. BLAS, OpenMP und Julia verwenden einen Thread.
`wall_s` ist die vergleichbare Laufzeit. `fit_s` enthält bei Regelsuche den
JVM-Start und bei PySR keinen Julia-Import. Ein gemeinsames Zeitlimit bedeutet
weder identische Rechenarbeit noch identische Speichernutzung. Es gibt
keine zusätzliche Speichergrenze pro Prozess. Der lokale Vergleich dient
der Diagnose und begründet keine offizielle SRBench-Platzierung.

## Originaler CAVA-Testtreiber

```bash
bash research/srbench/verify.sh
```

Das Skript prüft das Methodenlayout, baut den aktuellen lokalen Quellstand
einschließlich nicht eingecheckter Änderungen, startet die Adaptertests und
die beiden Upstream-Testmodule. Anschließend führt es den Originalauswerter
mit Seed 42 für den bisherigen Standard, `robust/bounded`, `robust/cv`, `robust/cv_stable`,
`robust/cv_regularized` und die lineare
Referenz auf beiden Fixtures aus. Die JSON-Dateien liegen in
`target/srbench` oder in `SRBENCH_RESULTS`. Der CAVA-Auswerter hat eine
eigene Frist mit Kulanzzeit. Die strikte gemeinsame Frist gilt im obigen
Maven-Vergleich.

Für einen separaten CAVA-Checkout die Verzeichnisse `algorithms/regelsuche`
und `experiment/methods/regelsuche` entsprechend dem
[Beitragsleitfaden](https://github.com/cavalab/srbench/blob/1a15b21e78b2b2ae45e5c45679f53d00452e4b16/CONTRIBUTING.md)
kopieren. In der aktiven Umgebung `REGELSUCHE_SOURCE` auf den absoluten Pfad
zum gepatchten Checkout setzen. Nach Veröffentlichung kann stattdessen
`REGELSUCHE_REVISION` den vollständigen 40-stelligen Commit angeben, optional
mit `REGELSUCHE_REPOSITORY`. Ein kopierter Adapter ohne Quellangabe bricht ab.
Die Installation prüft, dass die SDK-Quelle die neuen Suchprofile und
die wiederholte Validierung unterstützt.

Die [ursprüngliche Qualifikation](https://github.com/carstenartur/Regelsuche/pull/1575)
verwendete das SDK bei `baea77640bc16cffa9809b93668ac769f0098efa`.
Die [vier archivierten Resultate](https://github.com/carstenartur/Regelsuche/actions/runs/48173051233/artifacts/16224045486)
und das [Originalprotokoll](https://github.com/carstenartur/Regelsuche/actions/runs/48173051233/job/147855765065)
bleiben historische Vergleichspunkte.
