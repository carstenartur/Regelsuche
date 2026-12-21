# Mehrdeutige Phasen und drei gekoppelte Blöcke

## Hypothese und Grenzen

Für die Phase c + s·u + t·v einer Kosinusfunktion bestimmt die Suche drei
Ankerpunkte. Der erste Winkel liegt durch Symmetrie und Periodizität zwischen
0 und π. Die beiden anderen Anker maximieren die Dreiecksfläche unter den
ersten 16 Anpassungspunkten. Je Anker prüft das Verfahren ±acos(y) + 2πk
für k von −2 bis 2. Die Koeffizienten folgen aus zwei Differenzgleichungen.
Sinus ist durch eine Verschiebung von c enthalten. Die Suche setzt eine
Amplitude von eins und keine äußere Verschiebung voraus.

Für (a + b·u)(c + d·v)/(1 + e·w) liefert Multiplikation mit dem Nenner
ein lineares System mit den Spalten 1, u, v, uv und −yw. Die vier
Zählerkoeffizienten müssen die Rangbedingung p₀p₃ ≈ p₁p₂ erfüllen.
Die Ausgabe verwendet den ausmultiplizierten Zähler. Die fünf möglichen
Eingangstransformationen sind Identität, Sinus, Kosinus, Quadrat und Logarithmus.
Die Reihenfolge und die Grenze von 240.000 Einheiten beschränken die
erreichbaren Kombinationen. Beliebige Teilbäume werden damit nicht abgedeckt.

Beide Wege prüfen die Formel vorwärts auf allen Anpassungspunkten und auf
Bereichsproben. Konstante Antworten und Fehler über 10⁻¹⁰ der Spannweite
werden verworfen. Die zusätzliche Schranke entstand nach Analyse des
historischen Panels. Es ist daher ein Entwicklungsdatensatz.

## Isolierte Prüfung

Auf 444 bekannten Problemfällen gingen die Vorschläge durch die zusätzliche
Schranke von 18 auf 3 zurück. In beiden Durchläufen bestand keiner die externe
Prüfung. Bei 96 neu erzeugten Aufgaben waren 56 Vorschläge extern korrekt.
Je acht Treffer entfielen auf cosine, sine, nested, ratio, transformed,
quotient und cross. Kein Treffer gelang bei shift, outside, unseen, noise
oder control. Diese Zahl beschreibt die Abdeckung des einzelnen Anbieters.
Nur ein Vergleich des gesamten Portfolios zeigt den zusätzlichen Nutzen.

## Wiederholung

JDK 25, Python 3 mit NumPy und die bereits kompilierten Maven-Module des
[Blockversuchs](../joint-grammar-20261221/README.md) verwenden. In einem
leeren Arbeitsordner die gespeicherten Regeln rules.tsv aus dessen
Lernschritt bereitstellen. Fehlt diese Datei, erzeugt das Skript die 24 Lernaufgaben und leitet die Regeln erneut ab. Die synthetischen Familien verwenden zwei feste
Zufallsstarts, neue Koeffizienten und externe Bereiche außerhalb der
Anpassungsintervalle. Die zweite Gruppe entstand nach den ersten Beobachtungen.
Die Aufgaben enthalten absichtlich passende und unpassende Strukturen.

Mit dem absoluten Pfad zu diesem Verzeichnis als erstem Argument startet
`bash /pfad/zum/versuch/run.sh /pfad/zum/versuch` die Prüfung. Für die
historische Kontrolle zusätzlich die unveränderten 444 Matrixpaare in
history bereitstellen. Einzelmessungen werden nicht veröffentlicht.
Der Portfoliovergleich wechselt die Ausführungsreihenfolge pro Aufgabe.
Beide Seiten haben je 20 Millionen Generierungs- und Anpassungseinheiten
und eine kooperative Grenze von 30 Sekunden. Nach der gelernten Blocksuche
mit 120.000 Einheiten erhält nur die erweiterte Variante den neuen Anbieter.
Die Auswahl nutzt FamilyShortlist vor dem Lesen der externen Matrix.
Erfolg erfordert an jedem externen Punkt einen endlichen Wert mit
absolutem Fehler höchstens 10⁻⁸ + 10⁻⁶ · |y|. Die Prüfung belegt keine
symbolische Identität. Die Standardsuche bleibt unverändert.

## Gemeinsame Suche bei gleichem Budget

| Aufgaben | Bisher | Mit phase-blocks | Gewinne | Verluste |
|---|---:|---:|---:|---:|
| Historische Problemfälle (444) | 10 | 10 | 0 | 0 |
| Verschachtelter Kosinus (8) | 0 | 8 | 8 | 0 |
| Produkt aus Sinus- und Kosinustermen über einem affinen Nenner (8) | 0 | 8 | 8 | 0 |
| Übrige neue Aufgaben (80) | 48 | 48 | 0 | 0 |

Alle 444 ausgewählten Ausdrücke blieben gleich. Der Generierungsaufwand
stieg dort um 0,49 Prozent. Zwei Aufgaben erreichten das Anpassungslimit in
beiden Varianten. Alle 1.080 Aufrufe des abschließenden Einzelprozesses
blieben innerhalb der Zeitgrenze. Frühere parallele Versuche mit Abbrüchen
sind ausgeschlossen. Die 16 Gewinne konzentrieren sich auf zwei Familien.
Für eine erneute Wettbewerbseinreichung fehlt ein nachgewiesener Vorteil.

Die Ausgabe final.tsv enthält Variante, Fall-ID und Abbruchgrund in den
ersten drei Spalten. Spalte 19 enthält den externen Erfolg der ausgewählten
Formel, Spalte 23 den Ausdruck. Die Trainingsdaten bestimmen die Suche.
Ein externes Ergebnis fließt nicht in nachfolgende Suchläufe ein.
