# Zwei externe Prüfungen des Java-SDK

Die breite Gleichungssuche gewinnt aus einer Kameraaufnahme eine zur Publikation passende Dämpfungsrate. Auf den 680 späteren Kamerabildern liefert der einfachere gedämpfte Einfrequenz-Fit den kleineren Vorhersagefehler. Das Optimierungs-SDK bestätigt unabhängig ein publiziertes rationales SOS-Zertifikat in drei Variablen. Die eigene Suche aus dem Polynom erreicht ihr Arbeitslimit. Beide Versuche verwenden Regelsuche `2d05c3144626765734687440f4ec2dc96627635c` und Java 25.

Das [vor dem ersten Lauf festgehaltene Protokoll](protocol.md) hat SHA-256 `988f7533c6b85c4247315c58601605f305b1b616c3bf187bf685dfc3a7f34308`. Die Publikationen, die Referenzdämpfung und die Existenz des Gram-Zeugen waren bei der Auswahl der Aufgaben bekannt. Getrennt blieben jeweils der spätere Zeitblock bzw. die Matrix während der eigenständigen Synthese. Die festen Aufgaben sind nach dieser Veröffentlichung als Regressionen wiederverwendbar.

## Kameramessung am Federpendel

Marco Polo Moreno de Souza hat eine Smartphone-Kamera auf die schwingende Masse gerichtet und Zeit, Auslenkung und abgeleitete Geschwindigkeit veröffentlicht. Verwendet wurden nur die unveränderten Zeitpunkte in Sekunden und die Auslenkung in Bildpixeln der Hauptaufnahme `fig4_damped_record/record_fig4.txt`. Die 15 Wiederholungsmessungen und die Aufnahme nahe der 2:1-Resonanz sind eigene Datenteile und gehören nicht zu dieser Stichprobe. [Zenodo, Version 1, DOI 10.5281/zenodo.23121777](https://zenodo.org/records/23121777) · [Lizenz CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) · [Methoden des Autors](https://zenodo.org/records/23121777/preview/METHODS.md?include_deleted=0)

Die ersten 1.026 Beobachtungen von 0 bis 34,187 s gingen an `RegelsucheDiscovery.discoverEquationsWithOptions` mit `EquationSearchOptions.broadSearch()`. Das Paket führt seine übliche interne Stichprobenwahl und Validierung durch. Ausgewertet wurde seine reguläre Wahl `best()`. Die 680 späteren Beobachtungen von 34,220 bis 56,986 s waren bis zur Prognose gesperrt. Die Vergleichsrechnung passt auf denselben angebotenen frühen Beobachtungen einen Offset und ein einziges exponentiell gedämpftes Paar von Sinus-/Kosinuskoeffizienten an. Startfrequenz und Dämpfung folgen allein aus den Trainingswerten. Der Referenzfit hat Zugriff auf alle 1.026 Trainingszeilen. Das SDK darf seinen eigenen Stichprobenhöchstwert anwenden.

| Messung | Reguläre Auswahl | Unabhängiger Einfrequenz-Fit |
| --- | ---: | ---: |
| RMSE im späteren Zeitblock (Pixel) | 2,500951 | 2,252787 |
| Dämpfungsrate γ (1/s) | 0,046428 | 0,046363 |
| Modell | `damped_harmonic` | gedämpfter Sinus mit Offset |

Der Autor erhält aus den Hüllkurvenamplituden von 71 Zyklen oberhalb der Auflösungsgrenze γ = 0,0467 ± 0,0003/s. Der SDK-Schätzwert liegt innerhalb dieser publizierten Spanne. Die unterschiedliche Auswertungsmethode und das abweichende Trainingsfenster sind bei der Interpretation zu berücksichtigen. Der RMSE der SDK-Prognose liegt in diesem einen externen Zeitblock rund 11 % über dem Einfrequenz-Fit. Hier zeigte sich der Nutzen in der automatischen Auswahl der Dämpfungsform. [Ergebnisse](oscillator.tsv)

Bei zwei reinen 1,4-Hz-Sinustönen mit Amplitude eins und denselben Kamera-Zeitstempeln wählt das SDK `spectral_trend`. In den späteren SDK-Prognosen wird die Amplitude bei der vorab festgelegten zweiten und dritten Harmonischen gemeinsam mit Grundton und Offset geschätzt. Bei den Phasen 0,3 und 1,7 rad bleiben alle vier gemessenen Obertonamplituden unter 1,2 × 10⁻¹⁵. Null der vier überschreiten die Schwelle 0,01. Die beiden späteren RMSE liegen bei 3,38 × 10⁻¹⁴ und 1,83 × 10⁻¹⁴. Diese Kontrolle prüft die vorhergesagte Kurve bei exakten, rauschfreien Eingangswerten. Die Zahl schwacher physikalischer Moden in der Kameraaufnahme bleibt offen.

## Exaktes SOS-Zertifikat von Heaton und Shankar

Alexander Heaton und Isabelle Shankar stellen auf MathRepo eine rationale 45 × 45-Gram-Matrix und die Permutation der Monombasis bereit. Die Testtabelle enthält die exakten rationalen Zahlen und Monomexponenten in der publizierten Reihenfolge. Die MathRepo-Projektseite nennt für die Originaldateien keine eigene Lizenz. Das Notebook verwendet das Polynom

\[
  \left(H_{(4,4)}-H_{(5,2,1)}\right)(x^2,y^2,z^2),
\]

mit auf den Wert eins bei (1,1,1) normierten vollständigen homogenen symmetrischen Funktionen. Der Test konstruiert dieses Polynom aus den beiden Partitionen, ohne die Matrix zu lesen. In seinem Syntheseversuch erhält das SDK alle 45 Monome vom Grad acht in drei Variablen in gewöhnlicher Ordnung, das freie Gitter 0, 1, −1, eine Million Arbeitseinheiten und eine Million Zustandseinheiten. Anschließend prüft das SDK die separat importierte Matrix in der veröffentlichten Reihenfolge. Die Definition des Polynoms ist damit von den eingesetzten Matrixwerten unabhängig. [Heaton und Shankar, JPAA, DOI 10.1016/j.jpaa.2020.106656](https://doi.org/10.1016/j.jpaa.2020.106656) · [MathRepo mit Originaldateien](https://mathrepo.mis.mpg.de/soscounterexample/) · [Sage-Nachrechnung der Autoren](https://mathrepo.mis.mpg.de/soscounterexample/verifysoscertificate.html)

| Prüfung | Beobachtung | Belastete Arbeitseinheiten |
| --- | --- | ---: |
| Vorgelegte Matrix | positiv semidefinit | 101.714 |
| Vollständige Identität in drei Variablen | exakt verifiziert | 115.818 |
| Matrix mit um eins erhöhtem ersten Diagonaleintrag | weiterhin positiv semidefinit | 102.252 |
| Behauptete Identität nach dieser Änderung | wegen abweichendem Koeffizienten abgewiesen | 116.356 |
| Unabhängige Synthese ohne vorgelegte Matrix | `INCONCLUSIVE / WORK_LIMIT` | 1.000.000 |

Das Beispiel prüft den Unterschied zwischen einer positiven Matrix und dem behaupteten Polynom. Der veränderte Zeuge besteht die isolierte PSD-Prüfung. Erst die Rekonstruktion aller Koeffizienten verwirft ihn. Für die Replays standen je 100 Millionen Arbeitseinheiten, eine Million Zustandseinheiten und 60 Sekunden zur Verfügung. Die Arbeitseinheiten werden je SDK-Aufruf gezählt. Der begrenzte Syntheseversuch lässt die Eignung anderer Gitter, besserer Symmetrieausnutzung oder größerer Budgets offen. [Ergebnisse](gram.tsv)

## Reproduktion

Aus dem Projektwurzelverzeichnis führt ein normaler Maven-Aufruf beide Tests mit den beiliegenden numerischen Eingaben aus. Mit bereits gefülltem Maven-Cache kann `-o` ergänzt werden. Die Tests brauchen keinen Abruf der wissenschaftlichen Archive.

```sh
mvn -B -ntp -pl regelsuche-discovery-sdk,regelsuche-optimization-sdk -am \
    -Dtest=ExternalOscillatorAcceptanceTest,ExternalGramAcceptanceTest \
    -Dsurefire.failIfNoSpecifiedTests=false test
```

Der Lauf schreibt `regelsuche-discovery-sdk/target/zenodo23121777/results.tsv` und `regelsuche-optimization-sdk/target/mathrepo-sos/results.tsv`. Die archivierten TSV-Dateien oben stammen aus dem eingefrorenen Checkout. Ein anderer Compiler oder eine spätere Modellwahl kann insbesondere Gleitkomma- und Prognoseergebnisse verändern.

[prepare_fixtures.py](prepare_fixtures.py) rekonstruiert beide Testeingaben aus den drei mit SHA-256 gebundenen Originaldateien. Es übernimmt zwei der drei Spalten aus der Kameraaufnahme. Für die Matrix reproduziert es die Basisreihenfolge und die Permutation des veröffentlichten Sage-Notebooks. Die numerischen Einträge bleiben rational. Die Java-Tests prüfen die Hashes beider abgeleiteten Dateien. Das Python-Programm benötigt nur die Standardbibliothek und verwendet beim erneuten Lauf bereits geladene Originaldateien.

```sh
python3 docs/research/external-source-validation/prepare_fixtures.py target/external-source-cache
```

| Originaldatei | SHA-256 |
| --- | --- |
| mass_spring_data.zip | `f56d4d597311bb5cb8b53512a5d1108f36409794d383fbb9070f0d7ebdc5e6e6` |
| counterexample-A.sobj | `80e2cfd2dfb2e12a17c4e95b6d9023c82bbff732ae02e3790d6d59804ae4654d` |
| counterexample-P.sobj | `9307cc54babf06246f85b61663acd2807f58c0962e0b85e15e0e4013820742c6` |
