# Vorab festgelegter Komponentenvergleich

Stand: 10. Dezember 2026. Dieses Protokoll wird vor dem ersten Lauf der neuen
Vergleichsklasse festgelegt. Es prüft Mechanismen auf konstruierten Familien;
es verwendet keine öffentliche Wettbewerbswertung.

## Daten und Informationsgrenze

Drei Familien werden unabhängig erzeugt: vier mobile harmonisch gekoppelte
Teilchen mit gemeinsamen Quellen, drei Teilchen mit genau einer wirkenden
Quelle und vier mobile Teilchen mit inversen Distanzkräften, unterschiedlichen
Quellen und Massen. Die harmonischen und sparsamen Bahnen sind analytisch;
die inverse Distanzkraft stammt aus dem vorhandenen unabhängigen RK4-Generator
in `ParticleDynamicsTest`. Keine Familie verwendet den angepassten Integrator
als Wahrheitsquelle.

Je Familie gibt es zwei Ziehungen mit Basisseeds 20261220 und 20261221 sowie
Positionsrauschen mit Standardabweichung 0 und 0,01. Damit entstehen zwölf
gepaarte Fälle. Pro Fall stehen zwei unabhängige Anpassungsbahnen mit 49
Zeitpunkten und eine Auswahlbahn mit 49 Zeitpunkten bereit. Für die externe
Auswertung wird eine weitere, rauschfreie Bahn mit 97 Zeitpunkten erzeugt.
Die Seeds der Anpassungsbahnen sind `100*seed+1` und `100*seed+2`, der
Auswahlbahn `100*seed+3` und der Auswertungsbahn `100*seed+4`. Die Rauschseeds
sind jeweils `trajectorySeed+10000000`.

Additives normalverteiltes Positionsrauschen trifft alle Koordinaten;
Geschwindigkeiten erhalten unabhängig Rauschen mit der fünffachen
Standardabweichung. Anpassung und Auswahl erhalten unterschiedliche
Rauschziehungen. Die externe Bahn bleibt unangetastet. Alle Arme verwenden
dieselben jeweiligen Beobachtungen. Die Kovarianz erhält die im Versuch
bekannte Positionsstandardabweichung; das ist kein Test einer Rauschschätzung.

## Arme und Grenzen

Der unveränderte Geschwindigkeitsfit dient als historische Referenz. Die
übrigen acht Arme verwenden dieselben Strukturangebote: Potenzen `{-1,1}`,
Softening `{0.1}`, 16 Intervalle pro Fenster, Schrittweite acht, höchstens
64 Kandidaten, Toleranz 0,02, einzelne Quellen und kein affines Körperfeld.
Die gemeinsame Quelle und der volle Quellensatz sind stets zugelassen.

| Arm | Kovarianz | Testfunktionen | zusätzliche Quellenmengen | Auswahl | Mehrfachschießen |
| --- | --- | --- | --- | --- | --- |
| weak_ols | aus | Polynom | keine | schwache Bilanz | aus |
| covariance | ein | Polynom | keine | schwache Bilanz | aus |
| spectral | aus | Polynom, Kosinus 1, Sinus 1 | keine | schwache Bilanz | aus |
| sparse | aus | Polynom | alle einzelnen Quellen | schwache Bilanz | aus |
| rollout | aus | Polynom | keine | gesamte Bahn | aus |
| shooting | aus | Polynom | keine | schwache Bilanz | ein |
| combined_weak | ein | Polynom, Kosinus 1, Sinus 1 | alle einzelnen Quellen | gesamte Bahn | aus |
| combined | ein | Polynom, Kosinus 1, Sinus 1 | alle einzelnen Quellen | gesamte Bahn | ein |

Die Standardgrenzen der neuen Bausteine gelten: maximal 256 Kovarianzzeilen,
12 GLS-Schritte, relative Kovarianzregularisierung `1e-8`, höchstens eine
Million Integrationsschritte bei der Auswahl. Mehrfachschießen verwendet
24 Intervalle je Segment, die Standardgrenzen von `MultipleShooting.Options`,
Parametergrenze 10 und Zustandsgrenze 100. Jeder Fit erfolgt vollständig
vor seiner Auswahlbewertung. Nur ein konvergierter, auf Kontinuität geprüfter
Schießfit ersetzt die ursprünglichen Koeffizienten; sonst bleibt der
vorherige Fit samt ausdrücklichem Fehlerstatus erhalten.

Dies sind gleiche maximale Struktureinsätze und identische Daten,
keine gleichen tatsächlichen Rechenkosten. Zusätzliche Quellenmengen,
Kovarianzzeilen und Schießschritte werden getrennt gezählt. Der historische
Geschwindigkeitsfit verwendet seine bestehende Trajektorienkreuzvalidierung;
er erhält die neue Auswahlbahn nicht als Anpassungsdaten.

## Auswertung

Die Hauptgröße ist der mittlere quadrierte Positionsfehler über alle 96
zukünftigen Punkte der externen Bahn, normiert durch das Quadrat des
größten absoluten beobachteten Positionswerts, mindestens eins. Der gesamte
Rollout startet einmal am ersten externen Zustand und setzt danach nicht
zur Wahrheit zurück. Simulationsschrittweite ist 0,002.

Die Rohdatei enthält pro Fall und Arm Fehler, gewählte Kraftpotenz,
Quellengewichte, Komplexität, Kandidatenzahl, Kovarianzschritte, größte
Zeilenkorrelation, Auswahl- und Schießschritte, Grenzstatus und Wandzeit.
Fehlende oder numerisch ungültige Modelle erhalten unendlichen Fehler;
sie werden nicht aus dem Vergleich entfernt. Eine Paarung gilt bei relativer
Differenz bis `1e-6` und absoluter Differenz bis `1e-14` als Gleichstand.
Alle Gewinne und Verluste gegenüber `weak_ols` werden berichtet. Wandzeiten
stammen aus einem lokalen JVM-Lauf ohne Isolation von anderen Arbeiten und
dienen nur als Kostensignal.

Die zwölf Fälle sind klein und auf die Mechanismen zugeschnitten. Der
frühere öffentliche Befund W8 1/6 gegenüber V2 und V8 je 2/6 bleibt bestehen.
Ein Standardwechsel oder ein allgemeiner Ranggewinn ist nicht Gegenstand
dieses Versuchs.
