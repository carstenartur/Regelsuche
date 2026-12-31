# 30 Temperaturkennlinien aus einer Klimakammer

[Messdaten](curves.csv) · [Konverter](prepare.py) · [Versuchsaufbau und Originaldaten](https://github.com/JTorvela/nested_chamber_calibrate/tree/5d4454c31f01f53b00e375eccb74f92336bc7df6)

## Herkunft und Lizenz

Die Messdaten stammen von **Janne Erik Torvela, University of Oulu**, *nested_chamber_calibrate*, 2026.
Die [Quelldatei](https://github.com/JTorvela/nested_chamber_calibrate/blob/5d4454c31f01f53b00e375eccb74f92336bc7df6/inputs/example_data.csv)
und die hier abgeleitete Datei `curves.csv` stehen unter
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) ([Lizenzhinweis des Autors](https://github.com/JTorvela/nested_chamber_calibrate/blob/5d4454c31f01f53b00e375eccb74f92336bc7df6/LICENSE)).
Für die Weitergabe der Daten bitte die Quelle, den Lizenzhinweis und die folgenden Änderungen beibehalten.

Der Versuch vom 7. bis 9. Mai 2025 umfasst 135 einzelne DS18B20 und einen Präzisionsreferenzfühler in derselben Klimakammer.
Der Autor hat die Messungen auf die stationären Abschnitte der Temperaturstufen beschränkt.
Sein [Auswertungsskript](https://github.com/JTorvela/nested_chamber_calibrate/blob/5d4454c31f01f53b00e375eccb74f92336bc7df6/process_data.py)
bezeichnet den Referenzfühler als Vaisala TMP1.

## Auswahl und Verarbeitung

Vor dem Modellvergleich wurden in jeder Gruppe `g0` bis `g4` die ersten sechs IDs `ID0` bis `ID5` festgelegt.
Je Sensor und Sollstufe mittelt der Konverter alle 400 zeitgleichen Paare und ordnet die Stufen aufsteigend.
Es gibt 30 verschiedene Kennlinien mit jeweils 21 Punkten. Die Mittelwerte verwenden dezimale Arithmetik ohne Zwischenrundung.

| Spalte | Bedeutung |
| --- | --- |
| `sensor` | Kennung des einzelnen DS18B20 im Original |
| `level` | Nominelle Kammerstufe `temp.nom` in °C, nur für die Gruppierung |
| `x` | Mittel der angezeigten Sensortemperaturen in °C |
| `y` | Mittel der gemessenen Referenztemperaturen `temp.vai` in °C |
| `n` | Anzahl der Wertepaare auf dieser Stufe |

Die nominellen Stufen reichen von −40 bis +40 °C. Die gemessenen Referenzmittel reichen von rund −40,09 bis +41,35 °C.
Die vielen Dezimalstellen erhalten die Rechengenauigkeit der Mittelwerte und erlauben keine Aussage über die Messunsicherheit.
Die Werte eines Plateaus liegen zeitlich dicht beieinander. Alle Sensoren teilen sich Versuch, Typ und Referenz.
Der Vergleich untersucht die Korrektur stationärer Mittelwerte. Für einzelne Rohmessungen, andere Sensortypen,
Langzeitdrift oder dynamische Temperaturwechsel braucht es eigene Versuche.

## Reproduktion mit Python 3

Im Verzeichnis dieser Datei den Konverter mit einer lokalen Kopie der unveränderten CSV-Datei in der ursprünglichen CRLF-Schreibweise starten.
Alternativ lädt `python3 prepare.py --download > replay.csv` die festgelegte Revision. Es sind keine Zusatzpakete erforderlich.

```sh
python3 prepare.py --source /pfad/zu/example_data.csv > replay.csv
cmp curves.csv replay.csv
```

Der Konverter prüft die SHA-256-Prüfsumme der Quelldatei und die Anzahl der Messungen je Stufe.

| Datei | SHA-256 |
| --- | --- |
| `inputs/example_data.csv` | `6d1e225242f7448e51c2ef511a5519975566f3f44f97cc724f94646bf4057338` |
| `curves.csv` mit LF | `6157e1f5df6d03d6e32e223b4669b8a3fed156cbc2e6619e40d981cf8b02fc25` |
