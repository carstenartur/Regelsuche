# Stündliche Regelung von Wärmepumpen und PV-Speichern

**Für beide Anwendungen findet die Rasterplanung im vorab festgelegten Vergleich
die günstigsten Pläne im Wochenmittel.** Bei der Wärmepumpe ist Regelsuche
gegenüber der einfachen Regel im Hauptlauf 10,37 % günstiger, bezieht jedoch
5,44 % mehr Strom. Beim PV-Speicher reduziert Regelsuche die Abregelung um
13,48 % gegenüber der einfachen Regel. Die Rasterplanung vermeidet noch mehr
Abregelung. Für die PV-Kosten ist eine im Anschluss untersuchte Änderung der
exakten Planung besonders wirksam.

Die [Zeitreihen](data/SOURCES.md) stammen aus Konstanz 2017. Wetter, Verbrauch
und PV-Erzeugung sind Beobachtungen. Die Anlagen, Tarife und Eingriffe sind
simuliert. Die Heizungsrechnung ist unabhängig von der gemessenen Haushaltslast,
die bereits eine Wärmepumpe enthält. Es gab keinen Eingriff in ein reales Gerät.

## Welche Vergleiche zählen?

Der [Versuchsplan](protocol.md) legt sechs Verfahren, drei Modelle pro Anwendung
und zwölf Wochen pro Modell fest. Je Stunde werden 24 Stunden geplant, nur der
erste Befehl ausgeführt und der erreichte Zustand zurückgeführt. Der Hauptlauf
nutzt die letzten 24 abgeschlossenen Stunden als Prognose, die zweite Reihe
den Mittelwert aus drei solchen Tagesprofilen. Damit ergeben sich 144 Fälle
mit jeweils sechs Läufen. Die Summe je Tabellenzelle umfasst 36 Modellwochen
mit gemeinsamem Startzustand von 50 %. Das sind weder Jahreswerte noch
unabhängige Stichproben verschiedener Haushalte.

| Verfahren | Wärme, Vortag | Wärme, 3 Tage | PV, Vortag | PV, 3 Tage |
| --- | ---: | ---: | ---: | ---: |
| Einfache Regel (BASIC) | 2.371,77 € | 2.372,33 € | 364,41 € | 364,41 € |
| Vorausschauende Faustregel (SMART) | 2.132,61 € | 2.134,91 € | 382,41 € | 387,67 € |
| Kontinuierliche Bellman-Planung (EXACT) | 2.081,17 € | 2.083,91 € | 366,17 € | 378,28 € |
| Rasterplanung (GRID) | **2.077,76 €** | **2.080,29 €** | **352,40 €** | **356,27 €** |
| Kreuzentropie (CEM) | 2.166,23 € | 2.168,84 € | 366,27 € | 366,81 € |
| Regelsuche (RULE) | 2.125,74 € | 2.128,21 € | 354,98 € | 357,22 € |

Die Kosten enthalten den Stromsaldo, bei PV zusätzlich 1 Cent pro kWh
Batteriedurchsatz. Vom Ergebnis wird der Wert der Speicheränderung abgezogen.
Der Endwert beträgt 16 Cent je elektrischer kWh bzw. 30/3,5 Cent je thermischer
kWh. So führt ein leerer Speicher am Wochenende zu einem Aufschlag. Die
[Einzelergebnisse](results.csv) enthalten auch den unbereinigten Saldo.
Bei PV liegen die Salden von RULE und GRID im Hauptlauf nur 0,063 € auseinander.
Die Wahl der Verschleiß- und Endpreise beeinflusst die Bewertung.

| Regelsuche gegenüber GRID | Kostenunterschied | günstiger / gleich / teurer | größter Mehrbetrag in einer Woche |
| --- | ---: | ---: | ---: |
| Wärme, Vortag | +47,98 € | 0 / 0 / 36 | 2,58 € |
| Wärme, 3 Tage | +47,91 € | 0 / 0 / 36 | 2,51 € |
| PV, Vortag | +2,58 € | 15 / 3 / 18 | 0,82 € |
| PV, 3 Tage | +0,95 € | 17 / 4 / 15 | 0,94 € |

Die [Zusammenfassung](summary.csv) gibt diese Paarungen für alle Referenzen
an. Differenzen bis 0,0000001 € gelten als Gleichstand. Ein nachträglicher
Datencheck entfernt die PV-Wochen im Januar, März, Mai und Dezember wegen
markierter Zählerlücken oder korrigierter Lasten einschließlich der dreitägigen
Vorgeschichte. In den verbleibenden 24 Modellwochen liegt RULE bei 60,42 €
gegenüber 57,41 € für GRID. Mit drei Tagen Historie sind es 61,88 € und 60,19 €.

## Warum günstiger nicht immer sparsamer ist

| Hauptlauf | Netzbezug | Mittlere Raumtemperatur | Abregelung |
| --- | ---: | ---: | ---: |
| Wärme BASIC | 7.935,70 kWh | 20,03 °C | – |
| Wärme GRID | 8.176,05 kWh | 20,64 °C | – |
| Wärme RULE | 8.367,22 kWh | 21,08 °C | – |
| PV BASIC | 1.982,64 kWh | – | 1.092,36 kWh |
| PV GRID | 2.015,24 kWh | – | 861,47 kWh |
| PV RULE | 1.991,49 kWh | – | 945,07 kWh |

Vorgeheizt wird vor allem in billigen Stunden. Alle Räume blieben im
vorgegebenen Band. Das Temperaturniveau unterscheidet sich um bis zu rund
ein Kelvin im Mittel. Die Studie weist damit keine Einsparung bei identischem
Komfort nach. Auch PV-Ertrag und Abregelungsverluste sind getrennte Größen.

## Nachprüfung der PV-Planung

Mehrere PV-Ladepläne haben unter derselben Prognose exakt gleiche Kosten.
EXACT bevorzugt bei Gleichstand den kleinsten nächsten Füllstand. Die
[zusätzliche Variante SELF](tie-protocol.md) lädt bei Überschuss so früh
wie unter den optimalen Lösungen möglich. Bei Defizit entlädt sie früh.
Die nächste Stunde kann von der Prognose abweichen. Deshalb können verschiedene
optimale erste Befehle im Betrieb unterschiedliche Kosten verursachen.

| PV-Wochen | Historie | SELF | EXACT | GRID | RULE | RULE gegenüber SELF, günstiger / gleich / teurer |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| ab 8., explorativ | 1 Tag | **350,17 €** | 366,17 € | 352,40 € | 354,98 € | 5 / 12 / 19 |
| ab 8., explorativ | 3 Tage | **352,78 €** | 378,28 € | 356,27 € | 357,22 € | 5 / 13 / 18 |
| ab 22., neue Wochen | 1 Tag | **240,97 €** | 272,69 € | 248,17 € | 252,75 € | 5 / 8 / 23 |
| ab 22., neue Wochen | 3 Tage | **242,03 €** | 273,69 € | 244,73 € | 252,40 € | 2 / 9 / 25 |

Auf den neuen Wochen beträgt der Mehrpreis von RULE gegenüber SELF 4,89 %
und 4,29 %. Bei geringer Abregelung bleibt GRID vorn. Der Zusatzversuch
verwendet 72 zusätzliche Läufe auf bekannten Wochen und 288 auf neuen
Wochen. [Rohdaten](ties.csv) und [Auswertung](ties-summary.csv) bleiben
vom Hauptvergleich getrennt. Auch diese Wochen stammen aus demselben Haus.

## Modell und Entscheidung

[Plant.java](Plant.java) beschreibt die Anlagen. Der Zustand liegt zwischen 0
und 1. Die Stellgröße entspricht dem nächsten Füllstand innerhalb des für
diese Stunde physikalisch möglichen Intervalls. Die Prognose ist beim
Planungsaufruf vollständig vom Auswertungszeitraum getrennt.

- **Wärme.** Für Raumtemperatur T, Wärmekapazität C und Wärmeverlustkoeffizient
  U gilt für eine Stunde `C × (T_neu − T) = Q − U × (T − min(20, T_außen))`.
  Der Raum speichert Wärme zwischen 20 und 22 °C. Das reine Heizmodell
  begrenzt die Außentemperatur im Verlustterm auf 20 °C. Die Leistungszahl
  beträgt `2,7 + 0,065 × T_außen`, begrenzt auf 1,8 bis 4,6. Der Strom
  kostet vor 06 Uhr UTC 18 Cent, von 17 bis vor 21 Uhr 46 Cent, sonst
  30 Cent je kWh. Die lokale Regelung begrenzt die geplante Wärmemenge für
  die realisierte Stunde auf das zulässige Intervall. Hydraulik, Takten,
  Abtauung, Warmwasser und die thermische Trägheit mehrerer Räume fehlen.
- **PV.** Laden erfolgt ausschließlich aus Überschüssen, Entladen nur für
  lokale Last. Die Wirkungsgrade betragen je Richtung 95 %. Bezug kostet
  32 Cent, Einspeisung bringt 8 Cent je kWh. Der Befehl beschreibt die
  relative Position im prognostizierten Stellintervall. Der lokale Regler
  überträgt diesen Anteil auf das tatsächlich verfügbare Intervall. Bei
  Vorzeichenwechsel oder fehlendem Spielraum in der Prognose gilt die
  Eigenverbrauchsregel. Die Begrenzung berücksichtigt nur Stundenenergien.
  Kurze Lastspitzen und reale Reaktionszeiten bleiben unberücksichtigt.

Die lokale Umsetzung ist für alle Verfahren identisch und idealisiert die
innerstündliche Nachführung. Kein Planer sieht die tatsächlich eintretende
Stunde. Die Quelldaten können bereits interpolierte Zählerstände enthalten.
Eine Prüfung mit unveränderten Rohdaten im Feld bleibt offen.

## Rechenbudget und Referenzen

- BASIC fordert im Heizmodell den niedrigsten prognostizierten Füllstand an
  und maximiert bei PV den Eigenverbrauch. SMART reserviert bei PV Platz für
  prognostizierte Einspeisespitzen. Für Wärme berücksichtigt es den Bedarf
  der nächsten acht Stunden, wenn Vorheizen nach Speicherverlusten lohnt.
- [FeedbackSearch](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics/FeedbackSearch.java)
  vergleicht 246 Regeln über jeweils 24 Schritte. Die Suchform ist eine
  affine Funktion plus Schaltterm mit anschließender Begrenzung. Sie greift
  auf BASIC, SMART, eine relative Preis- oder Überschussgröße und den
  simulierten Zustand zurück. Die Regeln werden stündlich neu gesucht.
- [Rasterplanung und Kreuzentropie](Optimizers.java) verwenden jeweils genau
  5.904 Übergänge wie RULE. GRID interpoliert die Folgekosten zwischen 16
  Zuständen und prüft je Zustand 16 Aktionen, im ersten Schritt nur vom
  aktuellen Zustand aus. CEM optimiert sechs Generationen mit je 41 Plänen
  und sechs Eliten. Der Startwert des Zufallsgenerators ist 20270101 plus
  Stundenindex. Es gibt eine Realisierung pro Entscheidung.
- [EXACT](ExactMpc.java) minimiert die konvexen stückweise linearen Kosten
  kontinuierlich für die gegebene Prognose. Für den Übergang von x zu y mit
  Speicherfaktor r und Änderung d gilt `y − d = r × x`. Die sortierten
  Grenzkosten von y und −d lassen sich verschmelzen. Das Ergebnis wird auf
  das erreichbare Intervall eingeschränkt und rückwärts weitergegeben.
  Die Lösung ist bis auf Rundung optimal für den Prognosehorizont. Eine
  perfekte Wetter- oder Lastvorhersage setzt sie nicht voraus.
- Alle Verfahren laufen mit einem Planungsthread und höchstens sechs
  Thread-CPU-Sekunden pro Woche inklusive Prognose und Simulation.
  Diese Grenze wurde nie erreicht. Die einfachen und analytischen Regeln
  benötigen keine abgezählten Aufrufe von `advance`. Die Null in der Spalte
  `transitions` bezeichnet daher keine kostenlose Berechnung.
  Im Hauptlauf lag die mediane CPU-Zeit für RULE bei Wärme bei 24,2 ms pro
  Modellwoche, für GRID bei 12,5 ms und für EXACT bei 0,91 ms. Bei PV
  waren es 33,8, 14,8 und 1,26 ms. [Laufzeiten](timing.csv) und
  [Zusatzmessungen](ties-timing.csv) sind maschinenabhängig, ohne
  Hintergrundarbeit der JVM. Gleiche Arbeitsgrenzen bedeuten keine gleiche
  Laufzeit.

Der Vergleich umfasst selbst implementierte Referenzverfahren für diese
Modelle. Zur Einordnung dienen Arbeiten über [prädiktive Heizungsregelung](https://www.sciencedirect.com/science/article/pii/S0306261919300996),
[PV-Speicherstrategien](https://www.sciencedirect.com/science/article/pii/S0306261918312133)
und [Kreuzentropie für die Planung](https://proceedings.mlr.press/v155/pinneri21a.html).
Es gibt hier keinen Vergleich mit Herstellerfirmware, OpenEMS oder einem
offiziellen BOPTEST-Testfall und keine Rangfolge aller publizierten Regler.

## Reproduktion

Unter Linux im Repository-Stamm mit JDK 25 und Python ab 3.10 ausführen.

```sh
sh research/benchmarks/energy-control/run.sh
```

Der Aufruf kompiliert mit strikter Warnungsprüfung, testet Übergänge,
Kausalität, Energiebilanzen und beide numerischen Planer, validiert die
Eingabedatei und vergleicht die neuen Kosten- und Ergebnisdateien byteweise.
`--test` führt nur die Java-Tests aus. `--record` ersetzt die Messdateien.
`--lp` startet zusätzlich zu den Tests einen unabhängigen Vergleich mit
SciPy und HiGHS. In 500 zufälligen linearen Problemen mit 24 Schritten
lag die maximale Abweichung im Zielwert bei 3,55 × 10⁻¹⁵. Weitere 500
kurze Fälle prüft der Java-Test per vollständiger Aufzählung.
