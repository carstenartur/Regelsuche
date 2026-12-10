# Vorab festgelegter Versuch: verschobene nichtlineare Antworten

Stand: 10. Dezember 2026; Basis `36ead748d6874662d1d519a31b1dc8da6eef7586`.
Vor Implementierung und erster Auswertung festgelegt.

## Hypothese

Ein unbekannter Ausgangsoffset kann verhindern, dass die Inversion einer
nichtlinearen Antwort zu einer einfachen inneren Formel führt. Die neue Suche
bestimmt diesen Offset zusammen mit einer affinen Kombination aller Eingaben.
Sie sieht nur Anpassungsdaten; beide bisherigen Validierungsanteile und die
Auswahl bleiben unverändert. Die Erweiterung bleibt zunächst optional.

## Verfahren

Für `y = a + s*sqrt(b0 + sum bj*xj)` mit `s` gleich +1 oder -1 wird die
Relation `y*y = 2*a*y + affine(x)` mit pivotiertem QR angepasst. Eine einheitliche
Vorzeichenwahl von `y-a` ist notwendig. Die direkte rekonstruierte Formel wird
auf allen Anpassungszeilen geprüft.

Für `y = a + s*exp(b0 + sum bj*xj)` sucht ein begrenztes eindimensionales Profil
nach dem Offset `a`. Jeder Versuch schätzt die inneren Gewichte neu auf
`log(s*(y-a))`. Der Zielfehler wird in den ursprünglichen Antwortkoordinaten
verglichen. Skalen, Zeilen, Anzahl Eingaben, Iterationen und Ausgabemodelle
werden begrenzt; Abbruchstatus des Threads bleibt erhalten.

## Feste Vergleichspanels

Drei unabhängige Saatwerte 721, 1207, 2601, je 160 Anpassungsbeobachtungen mit
zufälligen Eingaben aus [-1,1], je 192 externe Beobachtungen aus [-1.5,1.5].
Vier Familien (positive/negative verschobene Wurzel, positive/negative
verschobene Exponentialfunktion), mit drei bzw. vier unterschiedlich gewichteten
Eingaben, zusammen zwölf Ziehungen. Koeffizienten werden aus dem Saatwert
gezogen; kein Datensatzname und kein Zielausdruck wird an die Suche gegeben.
Wurzelargumente bleiben durch einen positiven Sockel auf beiden Bereichen
positiv. Erfolg: jede externe Vorhersage endlich und maximaler skaliert-relativer
Fehler ≤1e-6. Zusätzlich werden Fehler ≤0,1 und Kandidatenabdeckung ausgewiesen.

Kontrollen: drei Rauschzie­hungen und drei bereits einfach lösbare affine
Ziehungen mit denselben Saatwerten, redundante/konstante Eingaben, zu wenige
Zeilen, widersprechende Wiederholungen, sehr große/kleine Ziele, ungültige
Wurzelzweige und Unterbrechung. Alle Ergebnisse einschließlich Nullbefunden
werden gespeichert. Die konstruierten, zum Verfahren passenden Familien
begründen keine allgemeine Rangverbesserung gegen Wettbewerber.

## Ausgangspunkt

Vorhandene `OuterFunctionSearch` und `ImplicitPowerSearch` invertieren die
Antwort ohne frei geschätzten Ausgangsoffset. `InnerCoordinateSearch` ergänzt
viele verschobene Argumente, aber keine allgemeine gleichzeitige Regression
aller Eingaben in dieser Antwortfamilie. Die neue Suche bleibt unabhängig
von Benchmarkbezeichnungen und bekannten Zielgleichungen.
