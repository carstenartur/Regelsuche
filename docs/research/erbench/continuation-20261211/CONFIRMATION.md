# Festgelegte Folgeentscheidung für das Profil translated

Stand: 11. Dezember 2026. Dieser Plan beschreibt den nächsten unabhängigen
Bestätigungsversuch. Seine Durchführung wird gesondert protokolliert; ein
Protokoll allein ist kein erfolgreiches Ergebnis.

## Kandidat und Vergleich

Der vorgesehene Kandidat ist das kumulative native Profil `translated` ohne
bidirektionalen Provider. Referenz ist der tatsächlich eingereichte historische
Solver `b5b450ace959abe4892fc4694d846d8ddae694df` mit Profil `joint`.
Die normale Auswahl bleibt `parsimonious().or(best)`. Die Wiederverwendung des
Namens `joint` aus einem aktuellen Checkout ersetzt den historischen Solver
nicht.

Vor einer Durchführung werden Kandidat, vollständige ausführbare Klassen,
Abhängigkeiten, Auswahlregel und Exportpfad unveränderlich gebunden. Eine
Änderung der Definitionsbereichsprüfung, robusten Gewichtung oder Auswahl ist
eine neue Kandidatendefinition und erfordert einen neuen Plan vor neuen Daten.
Die untersuchten lokalen Ausreißerfilter werden nicht nachträglich in diesen
Kandidaten eingefügt.

## Öffentliche Bestätigungsstichprobe

Der vorhandene Autorendatensatz und seine syntaktische Familiengruppierung
bleiben unverändert. Von den 1.065 öffentlichen Holdout-Familien werden die
256 Familien des ersten Vorqualifikationspanels ausgeschlossen. Aus den
verbleibenden 809 Familien werden vor dem Erzeugen von Beobachtungen die
256 kleinsten Hashwerte von
`SHA256("erbench-translated-confirmation-20261211:" + family_digest)` gewählt;
bei Gleichstand entscheidet der Familienhash. Der Repräsentant bleibt die
Aufgabe mit dem kleinsten `SHA256(task_ID)`.

Seeds: `2026121201`, `2026121202`, `2026121203`. Es gelten dieselbe
familienabhängige NumPy-Seed-Abbildung, 64 Samples pro Dimension, kein
hinzugefügtes Rauschen und Alpha 0,5 wie im ursprünglichen Protokoll.
Damit entstehen 768 gepaarte Ziehungen. Diese öffentlichen Familien wurden
teilweise in früherer Forschung untersucht; sie werden ausdrücklich nicht als
unbekannte Wettbewerbsfamilien bezeichnet. Generatorausfälle bleiben im Nenner.

Jeder Fit erhält einen logischen CPU-Kern, 768 MiB JVM-Heap und ein hartes
45-Sekunden-Limit. Beide Methoden verwenden identische Trainingsmatrizen.
Die Reihenfolge wechselt zwischen Familienblöcken. Höchstens zwei JVMs laufen
gleichzeitig. Externe Matrizen und Quellformeln sind vom Anpassungsprozess
getrennt. Alle Fits und ausgewählten Formeln werden vor der Auswertung
eingefroren; fehlgeschlagene Fits werden nicht zugunsten einer günstigeren
Ziehung wiederholt.

## Entscheidung

Eine Neueinreichung setzt auf diesem getrennten Panel mindestens fünf
Prozentpunkte absoluten und 20 Prozent relativen Gewinn bei strenger numerischer
Wiedergewinnung voraus. Das familienweise 95%-Bootstrapintervall muss einen
positiven unteren Rand haben. Alle drei Ziehungen einer Familie bilden eine
Resampling-Einheit. Der Bootstrap verwendet 20.000 Wiederholungen und Seed
`2026121299`.

Prozessausfälle, nichtendliche Ausgaben und extreme Fehler dürfen sich jeweils
um höchstens 0,5 Prozentpunkte verschlechtern. Die p95-/p99-Grenzen bleiben
`max(1.1 * baseline, baseline + 1e-8)`. Unendlich gegen unendlich ist weiterhin
unentschieden und besteht die Gesamtqualifikation nicht. Vollständige
symbolische Auswertung und Prüfung des Formelexports bleiben zusätzliche
Voraussetzungen. Konstruierte Kontrollfälle, interne Fits und einzelne
Fähigkeitsgewinne ersetzen diese Bedingungen nicht.

Der bisherige öffentliche Vergleich ist ein Grund, `translated` zu prüfen:
292/768 statt 132/768 strenge native Treffer. Er enthält jedoch weiterhin
nichtendliche Vorhersagen und ein unendliches p99. Solange diese Risiken und die
offenen Auswertungsgrenzen die Qualifikation verhindern, wird keine neue
geheime Aufgabenserie angefordert und kein Ergebnis eingereicht.

