# Vorab festgelegter Versuch: diskrete Koeffizientenrekonstruktion

Stand: 10. Dezember 2026; Basis `36ead748d6874662d1d519a31b1dc8da6eef7586`.
Dieses Protokoll wird vor Implementierung und Auswertung festgelegt.

## Hypothese und Grenzen

Ein allgemeiner Reparaturschritt kann verrauschte binäre Schätzungen kurzer
rationaler Koeffizienten auf ihre diskrete Form zurückführen. Er soll die
symbolische Genauigkeit bereits gefundener Strukturen erhöhen. Er fügt keine
fehlende Struktur hinzu und belegt allein keinen Fortschritt in ERBench.

Nur vorhandene typisierte, kontinuierlich angepasste Formeln ohne separates
Signalmodell sind zugelassen. Ganze Exponenten-Teilbäume bleiben unverändert.
Kandidaten sind Null, ganze Zahlen und rationale Zahlen mit Nenner höchstens 16,
Betrag höchstens 1e6 und Abstand höchstens 1e-6 relativ zur größeren Skala aus
Betrag und eins. Die Kandidatenerzeugung sieht keine Testwerte. Ursprungsmodelle
bleiben verfügbar. Eine Variante muss auf jeder Anpassungs- und Validierungszeile
den Fehler erhalten: höchstens 0,1 Prozent des bisherigen Fehlers zusätzlich,
mit einer Rundungsreserve von 128 ULP auf der gemeinsamen Zeilenskala.
Sie darf nur die qualifizierte Variante der ohnehin ausgewählten Formel bevorzugen.

## Kontrollen

- Vorzeichen, ganze Zahlen, rationale Koeffizienten und Null in inneren und äußeren
  Funktionsargumenten; Ursprungsformel und Parameterzählung bleiben erhalten.
- Echte kleine bzw. fast rationale Koeffizienten dürfen nicht durch Verschlechterung
  auf exakten Beobachtungen verschwinden.
- Sämtliche Exponenten-Teilbäume, Pole, negative Wurzelargumente, undefinierte
  Zwischenwerte, subnormale Ziele und sehr große endliche Werte.
- Unbekannte oder nicht angepasste Parameterzählung, opake und Signalmodelle.
- Eine feste Studie mit acht Formelbäumen und drei Schätzstörungen (24 Fälle):
  affine Summe, gewichtetes Produkt, Quotient, Sinusargument, Exponentialargument,
  Logarithmusargument, Wurzelargument und gemischte Summe. Beurteilung anhand des
  rekonstruierten Ausdrucks sowie 129 separat generierten Extrapolationspunkten.
  Diese konstruierten Kontrollen sind keine blinde externe Wettbewerbsauswertung.
- SDK-Gesamtsuche auf festen generierten Eingaben vergleicht unverändertes Profil
  und zugeschaltete Reparatur. Es werden auch unveränderte und schlechtere Fälle berichtet.

## Literaturbezug

- Montazerin, Ortega, Srivastava: *SMILE: Bridging Continuous Optimization and
  Discrete Symbolic Recovery*, 4. September 2026,
  <https://arxiv.org/abs/2609.04639> und
  <https://www.networkscienceinstitute.org/publications/smile-bridging-continuous-optimization-and-discrete-symbolic-recovery>.
- Zheng et al.: *MOSAIC-SR: Transformer-Guided Symbolic Regression for Scientific
  Equation Recovery*, 17. September 2026, <https://arxiv.org/abs/2609.20997>.

Beide Arbeiten motivieren die Trennung von kontinuierlicher Anpassung und
diskreter Reparatur. Der begrenzte Baustein hier ist eine eigenständige
Implementierung, keine Reproduktion dieser vollständigen Verfahren.
