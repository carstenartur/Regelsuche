# Separater symbolischer Audit nach dem abgebrochenen ERBench-Lauf

Festgelegt am 11. Dezember 2026 vor der erneuten Auswertung der öffentlichen
Formeln. Dieser Audit ergänzt eine Diagnose. Er ersetzt weder den eingefrorenen
Fünf-Arm-Versuch noch dessen nachträgliche, ausschließlich numerische
Wiederherstellung.

## Anlass und unveränderliche Grenze

Der ursprüngliche symbolische Prozesspool brach nach dem zuletzt protokollierten
Fortschritt von 704/768 Ziehungen ab. Die gesammelten symbolischen Urteile wurden
nicht dauerhaft geschrieben. Die separat genehmigte numerische Wiederherstellung
behielt diese Urteile als unbekannt und untersagte einen erneuten symbolischen
Versuch innerhalb dieser Wiederherstellung. Diese historischen Dateien und ihre
Entscheidung bleiben unverändert.

Der anschließende Auftrag umfasst die ausstehende symbolische Auswertung und die
Prüfung der exportierten Formeln. Dafür erhält dieser neue Audit eine eigene
Quellidentität, ein neues Ausgabeverzeichnis und eigene Ergebnisdateien. Er führt
keinen Fit durch, ändert keine Formel, Auswahlregel, Eingabematrix oder frühere
numerische Wertung und beantragt keine geheimen Wettbewerbsaufgaben.

## Eingaben und Herkunft

Alle fünf ursprünglichen Arme und alle 768 geplanten Ziehungen bleiben enthalten:
`submitted-joint`, `joint`, `translated`, `forward`, `bidirectional`. Identische
Rohformeln dürfen innerhalb derselben Ziehung gemeinsam symbolisch bewertet
werden. Native Ergebnisse verschiedener Arme werden dadurch nicht geteilt.

Quelle ist das unverändert erhaltene Archiv
`erbench-prequalification-20261211-audit.tar.gz`, 234.910.800 Byte, SHA-256
`125e14fdbd65115f25207f64c1f6d5a3639264dbf0d359675eb45246a9097fe1`.
Die wiederhergestellten Dateien werden gegen dessen vollständiges `MEMBERS.tsv`
geprüft. Das Archiv bindet den eingereichten Solver
`b5b450ace959abe4892fc4694d846d8ddae694df`, das damalige aktuelle Produkt
`52fb159bf73cb649e34798516cee9e086c851f1e` und den ursprünglichen Auswerter.

Der unveränderte Autorenauswerter stammt aus
`EquationDiscovery/Equation_Recovery_Benchmark`, Revision
`95bf15c27de68c3f170ca6140d2e4a811c60344f`. Seine Dateien werden gegen das
vorhandene `initial-source-manifest.json` geprüft. Ein wiederhergestellter
Dateibestand ohne `.git` wird nicht als neuer Git-Checkout ausgegeben.

Die neue Ausführung bindet die konkret gelesenen Modelltabellen, die
Auswertungsmatrizen, deren Manifest, Autorendateien, eigene Auswerterquellen,
Python-Paketversionen und Einstellungen. Eine vorhandene native Ergebnistabelle
wird unverändert übernommen und gesondert gebunden. Die historischen
Quellmanifeste mit ihren inzwischen veralteten absoluten Pfaden werden nicht
umgeschrieben.

## Prozesse und Wiederaufnahme

Jede eindeutige Rohformel einer Ziehung erhält einen neuen Kindprozess. Dieser
umfasst auch Syntaxumwandlung, SymPy-Ausdrucksaufbau, numerische Exportprüfung,
die unveränderte offizielle Recovery-Funktion und die bisherige strenge
Identitätsdiagnose. Es werden höchstens zwei Kinder gleichzeitig ausgeführt.

Die bisherigen inneren Limits bleiben 10 Sekunden für Recovery und 4 Sekunden
für die Identitätsdiagnose. Zusätzlich gilt ein äußeres Limit von 30 Sekunden
für den gesamten Kindprozess und ein Adressraumlimit von 768 MiB. Diese neuen
Infrastrukturgrenzen werden als solche ausgewiesen; sie sind keine nachträgliche
Änderung der ursprünglichen Versuchsbeschreibung. Ein tödliches Signal,
Prozessfehler, unlesbares Ergebnis oder Zeitlimit führt zu einem ausdrücklich
unbekannten betroffenen Urteil, niemals zu einem behaupteten Gegenbeweis.

Jedes abgeschlossene Ergebnis wird atomar dauerhaft geschrieben. Wiederaufnahme
verwendet nur vollständige, unveränderte und zu denselben Eingaben, Quellen und
Einstellungen passende Belege. Ein geänderter oder beschädigter Beleg wird
abgewiesen. Bereits gespeicherte numerische Ergebnisse bleiben bei einem
symbolischen Ausfall erhalten. Erfolgreiche Fälle werden nach einer
Unterbrechung nicht erneut berechnet.

## Auswertung und Aussagegrenzen

Berichtet werden sämtliche geplanten Arm-/Ziehungs-Paare, bekannte und unbekannte
Recovery-Urteile, Identitäten auf gemeinsamem Definitionsbereich,
Infrastrukturfehler, Zeitlimits und verfügbare numerische Exporturteile. Ein
Timeout beweist keine Ungleichheit. Die offizielle Recovery erlaubt konstante
Verschiebung oder Skalierung und ist deshalb keine strenge Gleichheitsprüfung.

Die numerische Exportprüfung wird mit den vorhandenen nativen
Trefferentscheidungen verglichen. Gleiche Trefferentscheidungen sind kein
Nachweis bitgleicher Vorhersagevektoren. Ein fehlender nativer Vektor bleibt
fehlend. Nichtendliche oder extreme historische Fehler werden nicht entfernt.
Alle nachträglichen Diagnosen dieses bekannten Panels bleiben explorativ; sie
liefern keine neue unabhängige Bestätigung der Formelsuche.

Die frühere No-go-Entscheidung über den bidirektionalen Provider wird nicht neu
definiert. Für `translated` ist ein eigener, vorher festgelegter
Bestätigungsversuch erforderlich. Dieser Audit allein autorisiert weder eine
neue Wettbewerbsanmeldung noch eine Neueinreichung.

## Vor der Ausführung notwendige Kontrollen

Die neue Infrastruktur muss an konstruierten Fällen zeigen, dass ein
Prozessabsturz oder ein hängendes Urteil andere Ergebnisse nicht verliert, dass
unbekannte Werte keine negativen Urteile werden und dass veränderte oder
beschädigte Wiederaufnahmedateien erkannt werden. Zusätzlich wird eine einfache
bekannte Identität durch den tatsächlich wiederhergestellten Autorenauswerter
geprüft. Erst danach werden die eingefrorenen öffentlichen Formeln ausgewertet.

