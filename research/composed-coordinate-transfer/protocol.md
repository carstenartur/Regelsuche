# Zusätzlicher Transfer auf zusammengesetzte Messgesetze

Verglichen werden unverändert das breite Profil von 2d05c314 und dasselbe Profil mit der neuen Koordinatensuche. Die Implementierung bleibt während des Versuchs eingefroren. Dem SDK werden numerische Trainingsdaten übergeben. Familiennamen, Generator, Prüfdaten und Formeln werden nicht an die Suche übergeben. Dieser Versuch prüft Familien, die für dieses Panel zusammengestellt wurden. Die allgemeine Ausrichtung auf zusammengesetzte Gesetze war vor der Auswahl bekannt.

Java Random mit Seeds 183, 2027, 4651. Je Ziehung eine zufällige Permutation der Spalten und Parameter k in [0.7,1.4), d in [1,2). Pro Familie 256 Trainingspunkte und zwei getrennte Prüfbereiche mit jeweils 256 Punkten. Unabhängige latente a,b,c jeweils gleichverteilt in [0.25,2) für Training und innere Prüfung. Bei der äußeren Prüfung liegt wechselweise eine der drei Koordinaten in [2,3). Dies hält insbesondere die nichtganzzahligen Potenzen im reellen Definitionsbereich.

1. Differenzdruck mit positivem Arbeitspunkt: k sqrt(d+3+a-b)
2. Dämpfungsfaktor: k / sqrt(d+a*b)
3. Abstand: sqrt((a-b)^2+(k*c)^2)
4. Verhältnis zweier Energieskalen: sqrt((a+b)/(d+c^2))
5. Rationales Kontrollgesetz: d+k*a/(1+b)
6. Sättigung: d+a/(1+exp(-k*(b-c)))
7. Schwingung mit veränderlicher Phase: d+sin(a+k*a^2)
8. Negativkontrolle: von den Eingängen unabhängiges gleichverteiltes Ziel in [1,2).

Ein Modell wird anhand der relativen SDK-Auswahl festgeschrieben. Alle ausgewählten Modelle stehen fest, bevor externe Zielwerte geprüft werden. Ein Treffer erfordert am schlechtesten Punkt beider Prüfbereiche höchstens 10 Prozent relativen Fehler. Für Ziele null ist exakt null erforderlich. Ergänzend werden maximale Abweichungen, Modellfamilie, Formel, Kandidatenzahl und Anpassungszeit je Lauf ausgegeben. Gewinne und Verluste bei identischen Daten paarweise berichten. Keine Nachjustierung anhand der Ergebnisse.
