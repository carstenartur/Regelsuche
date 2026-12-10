# Vollständige Kalkül-Replays nach Wiederherstellung

Die Dateien im verlustlosen Archiv enthalten **420 A-Zeilen und 120 B-Zeilen
jeweils zweimal**, alle sechs zugehörigen Qualifikations-/Studienlogs und
Quellprüfsummen. Basis der Studien ist der vor dem neuen Lauf festgelegte
Quellstand `06d2e85387b64d3931f26bfa404f732ba954d0fa`.

```bash
python3 docs/research/validated-strategies/calculus-results/restore_raw.py \
  /tmp/regelsuche-calculus-results

python3 docs/research/validated-strategies/analyse.py \
  /tmp/regelsuche-calculus-results/calculus-a-recovered.tsv \
  /tmp/regelsuche-calculus-results/calculus-a-replay.tsv \
  --expected-rows 420

python3 docs/research/validated-strategies/analyse.py \
  /tmp/regelsuche-calculus-results/calculus-b-recovered.tsv \
  /tmp/regelsuche-calculus-results/calculus-b-replay.tsv \
  --expected-rows 120 --reference existing_outer
```

Der Zielordner muss neu sein. `restore_raw.py` prüft Größen, relative Pfade,
Dateitypen und sämtliche SHA-256-Werte vor dem Schreiben. Es überschreibt
keine Dateien und verwendet kein `extractall`.

[Manifest](raw-manifest.json) · [A-Auswertung](../calculus-a-summary.json) ·
[B-Auswertung](../calculus-b-summary.json) · [Provenienz](../RECOVERY.md)

Alle gespeicherten Werte, Formeln und Arbeitszähler stimmen im neuen Replay
überein. A besitzt 46 Diagnosezeichenfolgen mit anderer Eintragsreihenfolge
in Ablehnungs-Maps; `analyse.py` sortiert ausschließlich diese Schlüssel-Wert-
Einträge und erhält jeden Zähler. B benötigt diese Normalisierung nicht.
Die gemessenen Millisekunden sind ausdrücklich vom Gleichheitsvergleich
ausgenommen. Die unveränderten Rohzeilen bleiben vollständig erhalten.

Die Originaldatei des B-Datengenerators ging beim Executor-Wechsel verloren
und wurde anhand ihres eingefrorenen Protokolls und der erhaltenen RNG-
Konvention rekonstruiert. Die zwei maßgeblichen B-Fehlerpaare stimmen mit den
historisch protokollierten zwölfstelligen Werten überein. Daraus folgt kein
Bytegleichheitsnachweis für die verlorene Originaldatei oder deren gesamte
Ausgabe. Die neuen vollständigen Dateien besitzen eigene Prüfsummen.
