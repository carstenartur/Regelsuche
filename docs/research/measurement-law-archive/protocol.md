# Festgelegter Vergleich zur Auswahl früherer Messgesetze

Die Einheit der Bewertung ist eine komplette Zielmessreihe. Die Entwicklung verwendet
den bekannten Mechanismus zur Komposition früherer Modelle. Zielantworten außerhalb
der Anpassungsstichprobe bleiben bis zur Auswertung verborgen.

- Seeds 1733, 5179 und 9209. Je Seed unabhängig erzeugte Quellmessungen, 128 Punkte je Quelle,
  mit Zielgesetzen `a*u*v + sin(w)`, `u + v + w`, `u*u + w` und `u*v - 0.4*w`.
  Der Faktor `a` variiert mit dem Seed. Der Sucher erhält ausschließlich Zahlen.
- Je Ziel stehen 48 neue Zeilen mit vier anonymen Spalten zur Verfügung. Drei
  Spalten enthalten permutierte Quellkoordinaten, die vierte eine unabhängige
  Störgröße. Je Seed wechselt die Anordnung. In einem zweiten Durchgang
  werden Skalen und Nullpunkte der Messungen geändert. In diesem Durchgang
  erhält der Sucher das Maßsystem jeder Spalte. Alle Spalten tragen dieselbe
  Dimension, sodass die Einheiten keine passende Zuordnung verraten.
- Vier unbekannte Zielstrukturen sind Sinus der Quellantwort, Sättigung der
  Quellantwort, Produkt der Quellantwort mit einer anderen Messgröße und
  Quadratwurzel des Betrags der Quellantwort. Zwei Kontrollen sind ein von
  der Quelle unabhängiges Produkt und unabhängiges Rauschen. Keine
  Zielmessreihe und kein fertiges Zielgesetz gelangen ins Archiv.
- Drei Arme: ohne Archiv, drei zuvor gelernte Gesetze einschließlich der relevanten
  Quelle, drei irrelevante Gesetze. Das reguläre SDK-Profil und die Daten
  bleiben gleich. Innerhalb des Archivs gibt es keine markierte Quelle.
  Erwerb und Zielsuche zählen pro Entscheidung zu derselben Grenze von
  45 Sekunden auf einem Kern. Überschreitungen zählen als Fehlversuche.
- Erfolg verlangt höchstens 10⁻⁶ Fehler relativ zu max(1, |y|) an **allen**
  256 neuen Eingaben aus einem erweiterten Bereich. Die Modellwahl endet
  vor der Erzeugung dieser Daten. Rohwerte schließen erfolglose Entscheidungen ein.

Die Aufgaben sind kontrollierte, generierte Zielstrukturen. Die Untersuchung
trennt die Fähigkeit zur Zuordnung von einer Aussage über fremde reale Labore.
