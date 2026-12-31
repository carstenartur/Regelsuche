# Sensorkennlinien in Firmware verwenden

Der [Generator](firmware.js) übernimmt eine gültige [Kalibrierkurve](calibration.md) mit einem Eingang. Er erzeugt die Dateien aus den numerischen Modellparametern. Messwerttabellen, Spaltennamen und freier Quelltext werden nicht in den Code kopiert. Die Stützwerte einer interpolierten Kennlinie sind im Header sichtbar und können Messwerte enthalten. Der Testcode enthält berechnete Sollwerte.

## Vom Labor zum Gerät

1. Ziel, Zahlenformat und Toleranz wählen. Den Messbereich und die Abweichungen prüfen. Den Abschlusstest erst nach der Modellwahl öffnen.
2. `calibration.h` und `calibration_test.c` im selben Verzeichnis speichern. Mit dem folgenden Befehl auf dem Entwicklungsrechner prüfen.

   ```sh
   cc -std=c11 -O2 -ffp-contract=off calibration_test.c -lm -o check
   ./check
   ```

3. `calibration.h` in die Firmware einbinden. `calibration_eval(x, &y)` schreibt bei `CAL_OK` das Ergebnis. Der Typ `calibration_value_t` ist je nach Export `float` oder `int32_t`. `CAL_RANGE` kennzeichnet einen ungültigen Eingang, `CAL_NUMERIC` einen Rechenfehler, `CAL_NULL` einen fehlenden Ausgabepuffer. Bei einem Fehler bleibt die Ausgabe unverändert. Einen alten Wert nicht als neue Messung verwenden.
4. Zum Test auf dem Ziel die Testdatei mit `CAL_NO_MAIN` kompilieren und `calibration_test()` aufrufen. Null bedeutet Erfolg. Die Testvektoren prüfen Arithmetik und Bereichsgrenzen. Ob die Kennlinie zum Gerät passt, ist mit unabhängigen Messungen und der tatsächlichen Firmware zu prüfen.

### ADC-Anschluss

Den optionalen Header `calibration_adapter.h` nur für Kennlinien mit unveränderten, nichtnegativen ADC-Zählwerten als Eingabe verwenden. Auflösung, Referenz, Dämpfung und Messschaltung müssen der Kalibrierung entsprechen. Liegen den Daten bereits Volt, Ohm oder andere Größen zugrunde, zunächst in diese Einheit umrechnen und anschließend `calibration_eval` direkt aufrufen. Die Anwendung initialisiert die Hardware.

| Plattform | Aufruf bei vorhandener Variable `calibration_value_t y` |
| --- | --- |
| [Arduino AVR](https://github.com/arduino/ArduinoCore-avr/blob/master/cores/arduino/Arduino.h) | `calibration_read(A0, &y)` verwendet `analogRead`. Der Header legt die Datenfelder auf AVR in `PROGMEM` ab. Bei großen Programmen die Platzierung im mit `memcpy_P` erreichbaren Flashbereich prüfen. |
| [ESP32 mit ESP-IDF 5](https://docs.espressif.com/projects/esp-idf/en/v5.4.3/esp32/api-reference/peripherals/adc_oneshot.html) | `calibration_read(unit, channel, &y)` verwendet die eingerichtete OneShot-Einheit und den Kanal. Im Anwendungsthread aufrufen. |
| [STM32Cube HAL](https://github.com/STMicroelectronics/stm32f4xx-hal-driver/blob/master/Inc/stm32f4xx_hal_adc.h) | `calibration_read(&hadc1, timeout_ms, &y)` startet und beendet eine Einzelwandlung auf dem eingerichteten Kanal. Das Projekt muss die ADC-Deklarationen über `main.h` einbinden. |

Der Adapter prüft den ganzzahligen ADC-Wert vor der Kodierung und meldet erkannte Treiberfehler mit `CAL_IO`. Bei direkter Verwendung von `calibration_eval` den physikalischen Messbereich **vor** der Rundung prüfen. Nach dem Runden können leicht außerhalb liegende Messwerte wie gültige Grenzwerte aussehen.

## Zahlenformate

**Gleitkomma.** Koeffizienten, Knoten und Rechenschritte werden auf binäre 32-Bit-Gleitkommazahlen gerundet. Die Tabelle verwendet eine binäre Suche und für positive logarithmische Abschnitte `logf` und `expf`. Die Zielbibliothek kann geringfügig andere Ergebnisse als die Browser-Emulation liefern. Die Tests erlauben dafür eine relative Abweichung bis 0,00005 bei logarithmischen Tabellen und 0,000001 bei den übrigen Varianten, jeweils zuzüglich `FLT_MIN`. Ohne Fast-Math bauen. Der Generator weist ununterscheidbare Knoten und nicht normal darstellbare, von null verschiedene Konstanten zurück.

**Festkomma.** Für jede Größe gilt `physikalischer Wert = Ganzzahl × 2^(−SHIFT)`. Die Konstanten `CAL_INPUT_SHIFT` und `CAL_OUTPUT_SHIFT` stehen im Header. Der Code rundet auf die nächste ganze Zahl, bei exakt halbem Abstand von null weg. Für einen Ausgabeschritt von 0,0009765625 entspricht beispielsweise der Code 1536 dem Wert 1,5. Die Eingabe muss bereits vor `calibration_eval` im richtigen Maßstab vorliegen. Ein negativer Exponent für die Kodierung bedeutet Division.

Knoten und Koeffizienten sind betragsmäßig auf 2²⁹ begrenzt. Produkte von Knotendifferenzen benötigen höchstens 2⁶⁰. Polynomwerte werden mit dem Horner-Schema berechnet. Das Produkt zweier vorab auf `int32_t` begrenzter Faktoren hat höchstens den Betrag 2⁶². Produkte und die Rundungsaddition erfolgen in `int64_t`. Die nächste Verengung wird geprüft. Die JavaScript-Emulation verwendet für die Produkte `BigInt`.

Logarithmische Kurven erhalten im Festkommamodus weitere Stützpunkte, verteilt nach der Änderung von ln(y), mit insgesamt höchstens 2.048 Knoten. Zur Laufzeit werden die kodierten Werte linear interpoliert. Jeder ursprüngliche Knoten bleibt enthalten. Zusätzliche Knoten benötigen Platz und reduzieren den Näherungsfehler. Eine feste Fehlerschranke für das gesamte Intervall folgt daraus nicht.

## Abweichungen und Kosten richtig lesen

- Der größte Unterschied zur ungerundeten Kennlinie gilt für die ausgewerteten Messpunkte, ein Raster mit 257 Punkten, Tabellenknoten und Intervallmitten einschließlich der neu entstandenen Abschnitte. Fehlgeschlagene Prüfpunkte werden separat gezählt. Der Test ist eine Stichprobe.
- Der Messfehler vergleicht den emulierten Gerätewert mit dem Referenzwert. Eine Verletzung liegt bei einem absoluten Fehler oberhalb von `absolut + relativ × |Referenzwert|` vor. Ohne Toleranzvorgabe entfällt die Bewertung. Ein Eingang außerhalb der Kennlinie wird getrennt gezählt.
- Die Modellgröße zählt vier Byte je Kennwert, einschließlich beider Grenzen. Bei Polynomen kommen Zentrum, Skala und Koeffizienten hinzu, bei Tabellen je zwei Werte pro Knoten. Compileroptimierungen, Code, Stack, Einbindung von Mathematikbibliotheken und Ausrichtung können den tatsächlichen Speicherbedarf ändern.
- Die arithmetischen Operationen zählen die grundlegenden Additionen, Subtraktionen, Multiplikationen und Divisionen des längsten regulären Auswertungspfads. Bereichsprüfungen, Indexrechnung und die Rundungslogik einer Festkommadivision sind ausgeklammert. Vergleichsschritte der binären Suche sowie Aufrufe von Logarithmus und Exponentialfunktion werden separat angegeben. Auf kleinen Prozessoren kann eine 64-Bit-Division teuer sein.

## Prüfen und messen

Im Verzeichnis `browser/formellabor` mit Node.js 24 ausführen.

```sh
node firmware_test.js
node firmware_test.js --host
node firmware_test.js --cross
node firmware_test.js --study
```

Der [Test](firmware_test.js) prüft ohne Optionen die Zahlenformate und Bereichsgrenzen. `--host` benötigt Linux mit `cc`, `g++`, UBSan und GNU `size`. Er übersetzt C11 und C++11, führt Testvektoren aus und prüft je Ziel und Zahlenformat den Adapter gegen eine Treibernachbildung. `--cross` erzeugt mit Clang freistehende C11-Objekte für ARM Cortex-M4 und RV32IMC im Festkommamodus. Das prüft die Übersetzbarkeit des Rechenkerns ohne SDK, Linker und Hardware. `--study` führt mit `g++` die generierten Selbsttests und einen Vergleich der Vorhersagen gegen den Emulator an den 570 zurückgehaltenen Messpunkten der [Sensorstudie](calibration-study/README.md) für beide Zahlenformate aus.

Die Hostmessung in `--host` verwendet einen separat übersetzten Rechenkern mit `-O2 -ffp-contract=off`. Nach einem Aufwärmdurchlauf misst sie fünf Durchläufe zu je 514.000 Aufrufen über dieselben 257 permutierten Eingaben. Ausgewiesen wird der Median der Prozess-CPU-Zeit pro Aufruf. `size -A` liefert die Abschnitte `.text*`, `.rodata*` sowie `.data*` und `.bss*` der einzelnen Objektdatei. Hinzugelinkte Bibliotheken und der Messtreiber sind ausgeschlossen. Aussagen zu Taktzyklen, RAM und Flash auf einer Zielplatine erfordern dort eigene Messungen.
