# Lokaler Intervallabgleich mit benannten LIReC-Konstanten

Das optionale [Python-Skript](../../../scripts/lirec_interval.py) liest eine lokale CSV-Datei und gibt alle numerischen Kandidaten samt UUID, Name, gespeichertem Wert, Präzision und Treffergrund aus. Es verwendet ausschließlich die Python-Standardbibliothek. Die Rekurrenzsuche und der Konvergenznachweis benötigen diesen Schritt nicht.

## Export aus einer vorhandenen lokalen LIReC-Installation

Im geprüften LIReC-Commit `f0c2b42725294f39b8a11d9b9c6d26c363829b3e` verknüpft `named_constant.const_id` einen Namen mit `constant.const_id`. Die zweite Tabelle speichert `value` als PostgreSQL-NUMERIC und `precision` als INT. Der LIReC-Rechner beschreibt seine Präzision als Anzahl dezimaler signifikanter Stellen. Der Schema-Commit bezeichnet den Aufbau der Tabellen. Für die Zuordnung zu einem bestimmten Datenbestand zusätzlich den Stand der lokalen Datenbank und die Prüfsumme des Exports festhalten. [CREATE TABLE](https://github.com/RamanujanMachine/LIReC/blob/f0c2b42725294f39b8a11d9b9c6d26c363829b3e/LIReC/db/create.sql#L14-L29) · [LIReC-Rechner](https://github.com/RamanujanMachine/LIReC/blob/f0c2b42725294f39b8a11d9b9c6d26c363829b3e/LIReC/lib/calculator.py#L20-L24)

Mit dem Datenbanknamen einer bereits vorhandenen lokalen Installation in `LIREC_LOCAL_DB` und dem Pfad zu ihrem Unix-Socket kann ein Benutzer folgenden Export erstellen. Die Filter schließen Einträge ohne endlichen Wert oder positive Stellenangabe aus. Das Kommando wurde am veröffentlichten Schema abgeglichen. Für diesen Versuch stand kein lokaler LIReC-Datenexport zur Verfügung.

```sh
psql -X -h /var/run/postgresql -d "$LIREC_LOCAL_DB" -v ON_ERROR_STOP=1 -c "
  COPY (
    SELECT c.const_id, n.name, c.value, c.precision
    FROM named_constant AS n JOIN constant AS c ON c.const_id = n.const_id
    WHERE c.value IS NOT NULL AND c.precision > 0
      AND c.value::text NOT IN ('NaN', 'Infinity', '-Infinity')
    ORDER BY n.name, c.const_id
  ) TO STDOUT WITH (FORMAT csv, HEADER true)" > lirec-named.csv
sha256sum lirec-named.csv
python3 scripts/lirec_interval.py lirec-named.csv 3.14159 3.14160
```

## Vergleichsregel

Die Grenzen sind einschließlich. Dezimalschreibweise, Zehnerpotenzen und Quotienten ganzer Zahlen wie `22/7` werden exakt rational gelesen. Bei negativen Bruchgrenzen können alle Positionsargumente nach dem Optionsende `--` stehen. Der Treffergrund `stored_value_in_interval` bedeutet, dass der exportierte Dezimalwert selbst im Intervall liegt. Bei einem von null verschiedenen gespeicherten Wert v und p signifikanten Stellen berücksichtigt `reported_precision_overlap` außerdem eine symmetrische Umgebung mit Radius 10^(⌊log₁₀|v|⌋−p+1). Das ist eine Einheit der letzten angegebenen Stelle. Bei gespeichertem Wert null prüft das Skript nur, ob das Intervall null enthält. Zwei Treffer können denselben Zahlenbereich abdecken. Weder die Präzisionsangabe noch ein Kandidat belegt eine mathematische Identität. Die Ausgabedatei enthält bei null Treffern nur die Kopfzeile.

## Durchgerechnetes Beispiel für Aufgabe 2.1

Die Quelle behauptet für den Kettenbruchgrenzwert L die Gleichung L=6/(3−π). Um diese **vorgegebene** Identifikation numerisch zu prüfen, bilden wir g(L)=3−6/L. Die beiden negativen Konvergenten der Tiefen 7 und 8 lauten −91531210734013050/2160024502352579 und −147522826299412934370/3481358073466669199. Auf ihrem Intervall ist g streng wachsend. Die beiden unten eingesetzten rationalen Grenzen ergeben sich durch direktes Einsetzen und haben einen Abstand von etwa 3,14·10⁻¹⁸. Das Intervall enthält g(L) aufgrund des separaten Konvergenznachweises. [Aufgabe 2.1](https://arxiv.org/html/2607.09721v1#S2.SS1) · [Unabhängiger Vergleich der Konvergenten](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RamanujanConvergenceTest.java)

Der [Demogenerator](../../../scripts/lirec_demo_pi.py) berechnet π unabhängig mit der Machin-Formel 16 arctan(1/5)−4 arctan(1/239). Er summiert jeweils 48 Terme rational, beschränkt den Rest der alternierenden Reihen durch den ersten ausgelassenen Term und akzeptiert die Rundung nur bei übereinstimmenden Intervallenden auf 60 signifikante Stellen. Name und UUID der einzelnen CSV-Zeile sind ausdrücklich lokale Beispieldaten. Eine reale LIReC-Datenbank wurde für diesen Versuch weder abgefragt noch nachgebildet.

```sh
python3 scripts/lirec_demo_pi.py > lirec-demo.csv
python3 scripts/lirec_interval.py lirec-demo.csv \
  47925629869359104/15255201789002175 \
  77242771223173136384/24587137716568822395
python3 scripts/test_lirec_interval.py -v
```

Der Lauf lieferte einen Treffer für `LOCAL-DEMO-pi` mit dem Grund `stored_value_in_interval` und dem lokal berechneten Wert 3.14159265358979323846264338327950288419716939937510582097494. Vier Tests bestanden. Sie enthalten synthetische Grenzfälle für signifikante Stellen bei großen und kleinen Zahlen, negative Werte, Null, unzulässige Eingaben, exakte Brüche und die vollständige Kommandozeile für das π-Beispiel.
