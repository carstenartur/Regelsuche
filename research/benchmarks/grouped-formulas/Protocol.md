# Festlegung vor dem Modellvergleich vom 1. Januar 2027

Das Ziel ist eine Fehlerreduktion bei unabhängigen Messungen. Für die engere
Auswahl gelten Praxisnutzen, Eignung für kurze Formeln, Testbarkeit und belegter
Restfehler (je 0–3). Bei vergleichbarer Eignung haben Experimente mit realen
Messreihen, abtrennbaren Prüfeinheiten, veröffentlichten leistungsfähigen
Verfahren und kompakten numerischen Eingängen Vorrang. Pro Anwendungsart ein
Hauptversuch. Reine Fehlerraten von Klassifikatoren, Rohbilder und aufwendige
neue Signalabbildungen passen weniger gut zum bereits vorhandenen Formelkern.
Der Fokus liegt auf bislang unzureichend gelösten Übertragungsfragen.
Die Priorisierung ist eine fachliche Auswahl und keine Marktprognose.

## Fünf Hauptversuche

1. **CNC**. Ra in µm, arithmetisches Mittel der sechs Messpositionen je Schnitt.
   Beide Versuche, ap, vc, f, F, ap × f. Keine Werkzeugnummer als Prädiktor.
   Sechs Durchgänge mit je einem Werkzeug aus jedem Versuch im Test.
   Aufsteigend sortierte IDs je Versuch, nächstes Paar zyklisch zur Validierung.
2. **Beton**. Druckfestigkeit in MPa. Ganze Rezepturen gruppieren, Alter als
   Merkmal, 25 identische Zeilen entfernen. Fünf äußere Gruppenfalten.
3. **Gasturbine**. NOx in mg/m³ aus den neun Betriebsgrößen ohne CO.
   Hauptprüfung 2015, Fit 2011–2013, Validierung 2014. Frühere
   Prognoseursprünge für 2013 und 2014 als Stabilitätskontrolle. Im jeweiligen
   Jahr ausschließlich Daten bis einschließlich Vorjahr verwenden.
4. **Batterie**. Zyklenzahl aus den ersten 100 Zyklen. Die 41 Entwicklungszellen
   werden mit festem Seed 20270101 in 33 Fit- und 8 Validierungszellen geteilt.
   Beide Originaltests getrennt und zusammen auswerten, alle 43 und 40
   Testzellen behalten. Gemeinsames logarithmisches Ziel und acht Merkmale
   aus der Differenz der Entladekurven im Zyklus 100 und 10. Der bekannte
   Varianzansatz wird zusätzlich auf allen 41 Entwicklungszellen geprüft.
5. **Profilgeräusch**. Skalierter Schallpegel in dB. Alle Frequenzen einer
   Windkanalbedingung in einer Gruppe. Fünf äußere Gruppenfalten.

Für Beton und Profilgeräusch dient die zyklisch nächste Gruppenfalte zur
Validierung. Die übrigen drei bilden das Fitset. Gruppen nach GroupKFold(5)
ohne Mischen. Zusätzliche Kontrollen ohne Änderung der Hauptauswahl sind
Delfter Rumpfwiderstand (nach Rumpf gruppiert) und italienischer CO-Sensor
(rollende Zeitfenster, letzte vollständige Kalendermonate). Das ist kein
öffentlich vorregistrierter Wettbewerb.

## Vergleich

- Regelsuche am Commit af32166abffca41ac2584081e381b720fe926545. Der Java-Kern
  erzeugt Kandidaten in drei Suchprofilen, ergänzt durch seine regulären
  Antwortflächen. Maximal die ersten 32 Gleichungen je Profil, seine
  verfeinerte Formel und die regulären Flächen stehen zur Auswahl. Die
  Validierungsdaten wählen die Gleichung nach RMSE. Die Java-Suche hat
  zusätzlich ihre internen Prüfmengen und höchstens 1.024 Stichproben
  je symbolischer Suche. Die unselektierte erste Formel separat protokollieren.
- Referenzen sind u. a. Extra Trees, Random Forest, Gradientenboosting, XGBoost,
  CatBoost, LightGBM, quadratische Ridge-Regression, RBF-Kernmodelle und
  neuronale Netze. Für CNC zusätzlich gruppiertes Stacking aus kNN, RF
  und Extra Trees, für Beton ein RF-XGBoost-Stack, für Batterie lineare
  Regression mit der logarithmierten Varianz. Parameterwahl ausschließlich
  über die innere Prüfung. Bei NOx und CO stehen unveränderte und mit einem
  linearen Abgleich auf der Validierungsperiode kalibrierte Vorhersagen allen
  Verfahren offen. Keine Testwerte zum Lernen oder zur Modellwahl.
- Gleiche Grenze je Algorithmusfamilie und äußerer Aufteilung. Ein CPU-Kern,
  45 Prozess-CPU-Sekunden einschließlich Fit, Abstimmung und Vorhersage,
  ohne gemeinsames Einlesen, feste Merkmalsbildung, Bibliotheksimport und
  Auswertung der Tests. Gemessene Zeiten und Kandidaten angeben. Kein
  Zusammenrechnen von Referenzbudgets zu einem zusätzlichen lernenden Modell.
  Die Referenz mit dem niedrigsten zusammengefassten Testfehler ist eine
  konservative Vergleichshürde. Sie wird nicht pro Messpunkt gewechselt.
- Primärmaß ist gepoolter RMSE in Originaleinheiten, für NOx primär nur 2015.
  Erfolg erfordert mindestens 10 % weniger RMSE als die stärkste ausgeführte
  Referenz, keinen höheren MAE, mindestens zwei Drittel gewonnene Teilprüfungen
  und eine positive Untergrenze der Verbesserung im gepaarten 95%-Bootstrap
  (5.000 Wiederholungen, ganze Gruppen, Zellen oder Siebentageblöcke).
  Der Bootstrap schätzt Unsicherheit bei feststehenden Vorhersagen.
  Testfehler verschiedener Publikationen werden nur bei identischem Protokoll
  numerisch verglichen. Kein Projekt erhält einen Weltrekord zugeschrieben.
