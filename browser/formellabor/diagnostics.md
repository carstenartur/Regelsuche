# Messabweichungen verstehen und weiter messen

Die [Diagnose](diagnostics.js) wertet die Vorhersagen des gewählten Modells aus. Nur die Anpassungsdaten bestimmen die Parameter. Die Auswahlzeilen haben die Wahl des Modells beeinflusst. Das Labor bezeichnet ihre Auswertung deshalb als vorläufig. Der Abschlusstest prüft neue Daten nur so lange unabhängig, bis seine Ergebnisse die Modellwahl oder Anpassung beeinflussen. Bei mehreren Messungen desselben Geräts oder bei Zeitfolgen sollte man vollständige unabhängige Versuche zurückhalten.

## Fehler und Toleranz

Für jede Gruppe nennt das Labor die Anzahl gültiger Vorhersagen, den mittleren absoluten Fehler (MAE), den quadratischen Mittelwert der Fehler (RMSE), das mittlere Residuum (Bias), den größten absoluten Fehler und R². Positive Residuen bedeuten, dass der Messwert über der Vorhersage liegt. R² bezieht sich auf den Mittelwert der jeweiligen Gruppe und kann negativ sein. Bei konstanten Zielwerten bleibt es offen. Undefinierte Prognosen werden separat ausgewiesen.

Die Toleranz gilt einschließlich ihrer Grenzen. Für eine absolute Messunsicherheit ±u im Zielwert und einen festen Modellwert bedeutet „innerhalb“, dass das ganze Messintervall die Toleranz einhält. Liegt es vollständig jenseits der Toleranz, zählt es als „außerhalb“. In den übrigen Fällen bleibt das Urteil offen. Die Eingabe u ist eine angenommene Schranke, keine Standardabweichung. Unsicherheit in den Eingaben müsste separat modelliert werden.

Für exakt wiederholte Eingabekombinationen vor dem Abschlusstest berechnet das Labor die gemeinsame Streuung innerhalb der Gruppen. Dazu teilt es die Summe der quadratischen Abstände zu den jeweiligen Gruppenmitteln durch die Summe der Freiheitsgrade (je Gruppe Anzahl minus eins) und zieht die Wurzel. Die Kennzahl beschreibt Wiederholbarkeit und kann auch zeitliche Veränderungen enthalten.

Die Musterhinweise betrachten die geöffnete Testgruppe oder vorläufig die Auswahlgruppe. Das Labor prüft gleichgerichtete Fehler ab vier Werten. Ab acht Werten sucht es nach starker linearer Korrelation (Betrag mindestens 0,8) mit der Zeilenfolge oder einer quadrierten zentrierten Eingabe. Es vergleicht zusätzlich Fehlerbeträge mit der Vorhersage und den größten Betrag mit dem Sechsfachen des oberen Medians. Ab zwölf Werten prüft es Lag-Korrelationen auf Wiederholung nach 2 bis 64 Zeilen über mindestens drei Zyklen. Die Korrelation muss mindestens 0,85 und bei etwa halber Periode höchstens −0,6 betragen. Diese Hinweise beschreiben Auffälligkeiten in der jeweiligen Gruppe. Sie belegen weder eine Ursache noch eine physikalische Frequenz.

## Geraden und Einheiten

Bei einer Geraden mit einer Eingabe überprüft das Labor anhand der Anpassungszeilen, ob die Vorhersagen zur gewöhnlichen unvergewichteten Regression mit freiem Achsenabschnitt passen. Bei ausreichender Streuung und mindestens drei Anpassungszeilen gibt es für Steigung und Achsenabschnitt je ein zweiseitiges 95-%-Konfidenzintervall aus. Das [Vorhersageintervall](https://www.itl.nist.gov/div898/handbook/pmd/section5/pmd512.htm) für eine einzelne neue Messung enthält zusätzlich die geschätzte Reststreuung. Die Berechnung verwendet die [Student-Verteilung](https://www.itl.nist.gov/div898/handbook/eda/section3/eda3672.htm) mit n−2 Freiheitsgraden. Sie setzt ein vorab festgelegtes lineares Modell, bekannte Eingaben und unabhängige normalverteilte Fehler gleicher Varianz voraus. Nach automatischer Modellwahl sind die Intervalle als Orientierung zu lesen.

Einheiten in eckigen Klammern am Ende der Spaltennamen aktivieren die Dimensionsprüfung. Beispielsweise passen Spannung [V] mal Strom [A] zu Leistung [W]. Der Prüfer unterstützt Masse, Länge, Zeit, Stromstärke und Temperatur sowie ausgewählte abgeleitete Einheiten, Produkte, Quotienten und kleine ganzzahlige Exponenten. Zahlen gelten als dimensionslos. Eine Warnung kann bedeuten, dass einem Koeffizienten eine Einheit fehlt. Präfixe und Nullpunkte werden nicht umgerechnet. Auch bei passenden Dimensionen müssen die Zahlenwerte in zueinander passenden Einheiten vorliegen.

## Welche Messung trennt zwei Modelle?

Unter **Wo als Nächstes messen?** ein zweites Modell wählen und für jede Eingabe den tatsächlich zugänglichen Bereich eintragen. Das Raster umfasst bei einer Eingabe 101 Punkte und bei zwei Eingaben 21 × 21 Punkte. Ab drei Eingaben prüft das Labor jeweils 21 Punkte je Achse durch den Mittelpunkt und auf der Hauptdiagonale. Beide Modelle müssen am Vergleichspunkt endliche Werte liefern. Prüfen Sie vor der Messung insbesondere Extrapolationen, Polstellen und unzulässige Kombinationen.

Für jedes Modell addiert das Labor den größten absoluten Fehler der Auswahlzeilen zur angegebenen Messunsicherheit. Fehlt diese, ist der Vergleich vorläufig. Am Punkt mit dem größten Prognoseabstand erscheint nur dann ein Trennvorschlag, wenn sich die beiden Spannen auch unter Berücksichtigung der numerischen Auflösung nicht berühren. Diese empirischen Spannen sind keine statistischen Vorhersageintervalle. Ein ergebnisloses Raster belegt keine mathematische Gleichheit.

Eine neue Beobachtung lässt sich direkt mit beiden Spannen vergleichen. Sie ändert weder die Ausgangsdaten noch die Modelle. Der Abschlusstest liefert weder die Suchgrenzen noch die empirischen Spannen.

Mit `node diagnostics_test.js` im Verzeichnis `browser/formellabor` die [Referenzfälle](diagnostics_test.js) prüfen. Sie umfassen auch gesperrte Testzeilen und einen extern reproduzierten linearen Vergleich.
