# Stundenwerte für Konstanz 2017

Die abgeleitete Datei `konstanz.csv` steht unter [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
Sie enthält 8.760 aufeinanderfolgende Stunden in UTC, beginnend am
1. Januar 2017 um 00 Uhr. UTC vermeidet doppelte oder fehlende Ortsstunden
beim Wechsel der Sommerzeit.

## Herkunft und Bearbeitung

- Open Power System Data. 2020. [Data Package Household Data, Version 2020-04-15](https://data.open-power-system-data.org/household_data/2020-04-15/).
  Primärdaten von CoSSMic, aufbereitet von Adrian Minde, ISC Konstanz.
  [Metadaten und Lizenz](https://data.open-power-system-data.org/household_data/2020-04-15/datapackage.json).
- Deutscher Wetterdienst, Climate Data Center, [Stundenwerte der Lufttemperatur](https://opendata.dwd.de/climate_environment/CDC/observations_germany/climate/hourly/air_temperature/historical/),
  Station 02712 Konstanz, Archiv 19710101 bis 20251231.
  [Nutzungsbedingungen](https://opendata.dwd.de/climate_environment/CDC/Nutzungsbedingungen_German.pdf).

Die Spalte `outdoorC` enthält den DWD-Stationswert `TT_TU` in °C zur
angegebenen Stunde. Zwischen 14. und 18. September fehlen 56 Werte.
Dort gilt jeweils die letzte vorhandene Beobachtung, längstens 16 Stunden.
Die Temperatur ist eine lokale Wetterbeobachtung. Es liegen keine
Innenraumtemperaturen oder Messungen des Komforts in diesem Haus vor.

Die beiden Energiespalten stammen aus dem städtischen Wohngebäude
`DE_KN_residential4`. Der [OPSD-Prozess](https://github.com/isc-konstanz/household_data/blob/2020-04-15/processing.ipynb)
speichert unter dem Stundenanfang den letzten kumulativen Zählerstand
dieser Stunde. Die Differenz zur Vorzeile ergibt die Energie der
bezeichneten Stunde, für den ersten Wert mit dem Stand vom 31.12.2016 um 23 Uhr.

- `pvKwh` entspricht der Differenz des PV-Zählers. Insgesamt sind es
  11.710,034 kWh. Die größte Stundenmenge von 8,785 kWh ist keine
  Nennleistung. Die Metadaten geben keine kWp an.
- `loadKwh` entspricht Netzbezug plus PV-Erzeugung abzüglich Einspeisung
  einschließlich des Eigenverbrauchs. Die Bilanz erfasst die gesamte Last
  einschließlich vorhandener Verbraucher wie Wärmepumpe und E-Auto.
  26 negative Stundenbilanzen sind auf null begrenzt. Dadurch wächst
  die Jahressumme um 36,270 kWh auf 6.779,254 kWh.
- Die Quelle ergänzt Lücken linear oder anhand früherer Tage. In 38 Stunden
  ist mindestens einer der drei Zähler entsprechend markiert. 56 Differenzen
  haben mindestens einen markierten Randwert. Die Reihe eignet sich zum
  historischen Vergleich unter einheitlichen Eingaben. Stundenenergiemengen
  liegen erst am Stundenende vollständig vor.

## Reproduktion mit Python ab 3.10

Im Verzeichnis dieser Datei erzeugt der folgende Aufruf eine Vergleichsdatei.
Das Skript prüft vor der Ausgabe den SHA-256-Wert der erzeugten CSV.

```sh
python3 extract.py > generated.csv
cmp generated.csv konstanz.csv
```

Der DWD aktualisiert seine Archive. Falls sich der Dateiname ändert,
können die OPSD-Datei `household_data_60min_singleindex.csv` und das
Stationsarchiv als lokale Pfade übergeben werden. Auch dann muss der
abgeleitete Stand übereinstimmen.

```sh
python3 extract.py household_data_60min_singleindex.csv stundenwerte_TU_02712_19710101_20251231_hist.zip > generated.csv
```

SHA-256 von `konstanz.csv` ist
`2196db35a8d6408b04606080ec40a6c83589082675248ca355d9fccc7eae3b86`.
