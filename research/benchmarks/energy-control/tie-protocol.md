# Zusatzversuch zur Wahl zwischen gleichwertigen Plänen

Im Anschluss an den Hauptversuch fiel auf, dass mehrere exakt gleich
teure PV-Pläne für dieselbe Prognose unterschiedliche erste Befehle
enthalten. Die Wahl der kleinsten Füllung kann das Laden auf später
verschieben. Bei ausbleibendem Sonnenlicht fehlt diese Energie.

Der Zusatzversuch prüft für den ersten Befehl eine zweite Variante SELF.
Sie bevorzugt bei gleichen Grenzkosten den höchsten erreichbaren Ladestand
im Überschuss und den niedrigsten im Defizit. Für die restlichen Stunden
bleibt die Wertfunktion unverändert. Es gibt keine Toleranz zum Erzeugen
von Gleichständen.

Auf den alten PV-Wochen ab dem 8. ist dieser Vergleich explorativ.
Zur Nachprüfung dienen vor dem Zusatzlauf festgelegte disjunkte Wochen
ab dem 22. jedes Monats einschließlich Februar. Beide Prognosen, alle
drei Speicher, das Rechenbudget, das Kostenmaß und die Einspeisegrenzen
bleiben unverändert. Verglichen werden SELF, EXACT, GRID und RULE.
Die Zusatzwochen überlappen weder die vorigen PV-Wochen noch deren
dreitägige Vorgeschichte. Sie stammen weiterhin vom selben Standort.

Entscheidend sind die Kosten über je 36 neue Modellwochen. Berichtet
werden auch Paarverluste. Die Primärauswertung bleibt unverändert.
