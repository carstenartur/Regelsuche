# Erneute Qualifikation am 22. Dezember 2026

Öffentlicher Vergleich des eingereichten joint-Profils (b5b450ace959abe4892fc4694d846d8ddae694df) mit AdaptivePortfolio.sparse auf Basis von ade60778be2c9953aae5fead3018842c508dd711. Keine private Wertung.

Die Entwicklung verwendet 768 Aufgaben. Nach Export ergeben sich 162 gegenüber 378 strengen Treffern, 43 gegenüber 18 Extremfällen und 21 gegenüber 8 Aufgaben mit nichtendlichen Vorhersagen. Java liefert im alten Profil 161 Treffer. Zwölf alte Aufrufe überschritten unter Last 30 Sekunden, lieferten bei Wiederholung innerhalb der Frist dieselben Trefferentscheidungen. Die alte API besitzt keine kooperative Frist. Die neue Suche nutzt 30 Sekunden und jeweils 20 Millionen Einheiten für Erzeugung und Anpassung. Kein Vergleich gleicher CPU-Zeit.

Die 17 früher verbleibenden Extremfälle umfassen drei konstante Trainingsantworten, zwei quantisierte Potenzfälle, vier gekoppelte Exponentialnenner, zwei starke Ausschläge und sechs weitere Definitionsbereichsprobleme. Der experimentelle Medianersatz in qualified.py verschlechtert elf von zwölf betroffenen Fehlern. Die extremen Fälle bleiben gleich häufig. Keine Aktivierung als Standard. Exakt darstellbare kleine Brüche werden nur bei gleicher numerischer Auswertung auf Trainings- und Kontrollpunkten übernommen.

Für die frische Stichprobe wurden die bekannten 256 + 256 + 64 Familien ausgeschlossen. Pro neuer Familie eine permutierte Ziehung. Vorab festgelegte Kriterien siehe frozen. Der offizielle lokale Auswerter meldet 6 gegenüber 28 symbolischen Treffern, 22 Gewinne und keinen Verlust. Einseitiger exakter gepaarter Binomialtest p = 2,38e-7. Numerisch 18 gegenüber 56, extrem 9 gegenüber 7, nichtendlich 2 gegenüber 1. Kein Medianersatz ausgelöst. Die Familien stammen aus dem öffentlichen Korpus. Zeitlimits des Originalauswerters können Anerkennungen beeinflussen.

## Reproduktion

Im Arbeitsverzeichnis des [Summenversuchs](../feature-discovery-20261222/README.md) nach dessen Vorbereitung die Skripte aus diesem Verzeichnis ablegen. Mit demselben Python-Pfad und dem dort gepinnten autorenseitigen Quellstand python generate.py author ausführen. Die Liste fresh.list in zwei Verzeichnissen gleich auf Dateien p00 bis p03 aufteilen. Jede Datei im alten Klassenpfad an Replay sowie im neuen an SparseRun robust standard übergeben. Ausgaben je Eingabe pNN als pNN.tsv ablegen. Dann python score22.py fresh.json freshOld freshNew 5 und die Ausgabe an python summ.py als Datei übergeben.

hold.tsv enthält Kennung und Exportentscheidung, danach je fünf Felder für joint, sparse und den überprüften Export. Je Block folgen numerischer Treffer, symbolische Bestätigung, Extremindikator, nichtendliche Vorhersage und skalierter RMSE.

Der CAVA-Versuch verwendet den unveränderten Auswerter aus cavalab/srbench 1a15b21e78b2b2ae45e5c45679f53d00452e4b16 im Ordner experiment. Fit.java mit Learn, Train sowie Matrix aus dem dynamischen Versuch kompilieren, für den Matrixleser die Breite auf 16 setzen. CP auf diese Klassen und die Maven-Module setzen. Aufruf python cava.py 0 datasets/*.tsv.gz mit den PMLB-Dateien. Ein Seed, 75/25-Aufteilung, maximal 256 Trainingspunkte, vollständige Testmenge. Keine offizielle Rangliste.

Entwicklung und Auswertung mit OpenAI Codex.

## Weitere Prüfungen

Nach Maven test-compile in einem leeren Arbeitsordner bash /pfad/zum/checkout/docs/research/qualification-20261222/run-profile.sh /pfad/zum/checkout ausführen. Für spätere Aufrufe die Variablen CP und PYTHONPATH wie im Skript setzen. submit22.py liest ein neues privates Aufgabenpaket und schreibt nur lokal eine JSON-Datei. Der Selbsttest prüft die numerische Reihenfolge bei vertauschter Eingabereihenfolge und ungültige Indizes. Private Aufgaben und Einreichungskennungen gehören nicht ins Repository.

Der unveränderte SRBench-Auswerter erreicht mit dem Forschungsadapter bei 101 von 119 Feynman- und allen 14 Strogatz-Fällen ein Test-R² über 0,99. Drei Feynman-Ergebnisse sind negativ, darunter I_9_18 mit allen neun Eingaben. Das ist eine einzelne lokale Wiederholung. Der Layoutnachweis bezieht sich auf den bestehenden Upstream-Adapter und nicht auf den Forschungsadapter.

## Robuste dynamische Modelle

Impulse.java erzeugt 20 unabhängige Dreiergruppen. Die Trainingsausgabe enthält ab Index 27 alle 40 Messungen einen Fehler von ±8. Validierung und Prüfung bleiben sauber. Die robuste Variante verbessert alle 20 gestörten Versuche. Der Median des RMSE sinkt von 0,124927 auf 0,002455. Bei sauberen Reihen liegen beide Mediane unter 2e-15. Die robuste Variante benötigt vier QR-Anpassungen je Struktur statt einer.

Für die realen Messungen verwendet Dynamics.java dieselbe Aufteilung wie zuvor. Die Datei dynamic.tsv enthält in durch Leerzeichen getrennten Feldern Testmarkierung, Strecke, Verfahren, Abschnitt und RMSE in Volt. Die robuste Korrektur erzielt bei Silverbox 0,223972, 0,287901 und 0,236115 mV. Die ungewichtete Korrektur gewinnt in beiden Pfeilabschnitten. Bei Wiener-Hammerstein gewinnt der längere lineare Filter. Auf der Parallelstrecke gewinnt die robuste Variante nur in Abschnitt 0. Die Tests dienen der Berichterstattung und wählen keine Struktur aus.
