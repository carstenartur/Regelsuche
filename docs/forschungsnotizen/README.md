# Forschungsnotizen und Preprints

Die Manuskripte aus Primachsenraum und Regelsuche dokumentieren ihre Beweise, Rechnungen und offenen Fragen. Die mathematischen Projektentwürfe sind mit erheblicher KI-Unterstützung entstanden. Eine unabhängige fachliche Begutachtung steht aus. [Öffentliche Leseseite](https://carstenartur.github.io/Regelsuche/forschungsnotizen/)

| Arbeit | Fassung und Gegenstand | Quellen und Prüfprogramme |
| --- | --- | --- |
| [The minimal width recurrence for shifted strips of any fixed height (PDF)](verschobene-streifen/shifted-strips-v1.pdf) | Forschungsentwurf vom 8. Dezember 2026. Exakte Minimalordnung für A181196, Laufzeitvergleich und Anwendungen auf Rangwahrscheinlichkeiten und Teilchentransport. | [Deutsche Lesefassung](verschobene-streifen/index.html) · [Quelltext und Reproduktion](verschobene-streifen/README.md) |
| [An unconditional upper bound for the Golomb–Keller exponent limsup (PDF)](golomb-keller/Golomb_Keller_v6_Review_Draft.pdf) | Review-Entwurf v6, 20. November 2026. Unbedingte obere Schranke C_GK ≤ c∗ mit c∗ ≈ 0,430038367231, bisher 0,4332. Ob Gleichheit gilt, bleibt offen. | [Quellen und Verifikation (ZIP)](golomb-keller/Golomb_Keller_v6_Source_Verification.zip) |
| [Which primes divide twice a greedy offset plus one? (PDF)](greedy-prime-offsets/Moree-2088-note.pdf) | Forschungsnotiz vom 28. November 2026. Primteiler von 2g + 1 für alle ungeraden Primzahlen unter 2.300.003 und Anwendung auf die 2.088 positiven Offsets von Ford, Luca und Moree. | [Daten, Zertifikate und unabhängige Rechenwege (ZIP)](greedy-prime-offsets/Moree-2088-reproduction.zip) |
| [Welche Primzahlen teilen 2g + 1? (PDF)](a135311/primteiler-a135311-v1.pdf) | Deutschsprachiger Einstieg vom 28. November 2026. Das Restklassenargument lässt sich für die 18 ungeraden Primzahlen bis 67 direkt nachrechnen. | [Prüfskript für A135311](a135311/pruefen.py) |
| [Regelsuche-Methodenmanuskript](../../paper/manuscript.md) | Englische Arbeitsfassung zur Entdeckung und Wiederverwendung symbolischer Regeln. | [Aussagen und Belege](../../paper/claims-and-evidence.md) |

## Zahlentheoretische Forschungsnotizen vom 8. Dezember 2026

| Arbeit | Ergebnis |
| --- | --- |
| [Die kleinste wiederkehrende Primzahllücke](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primzahlluecken/index.html) · [English proof](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primzahlluecken/english.html) · [PDF deutsch](primzahlluecken/primzahlluecken-v1.pdf) · [English PDF](primzahlluecken/golomb-keller-prime-gaps-v1.pdf) | Der Golomb–Keller-Limes-superior bestimmt die kleinste wiederkehrende Lücke zwischen aufeinanderfolgenden Primzahlen. Sein Wert überschreitet 0,31 genau dann, wenn es unendlich viele Primzahlzwillinge gibt. Welche Alternative eintritt, bleibt offen. |
| [Thompsons Wurzel und die Rangfolge zulässiger Offsetmengen](https://carstenartur.github.io/Regelsuche/forschungsnotizen/thompson-rangfolge/index.html) · [English proof](https://carstenartur.github.io/Regelsuche/forschungsnotizen/thompson-rangfolge/english.html) · [PDF deutsch](thompson-rangfolge/thompsons-wurzel-v2.pdf) · [English PDF](thompson-rangfolge/thompson-order-v2.pdf) | Bei einer zulässigen Offsetmenge entscheiden fünf minimale Muster bis Offset 34, ob Thompsons Kriterium den Rang sichert. Acht adaptive Einzelabfragen reichen aus und sind im ungünstigsten Fall erforderlich. Im Fenster von 0 bis 60 sind die ersten 102.293 von 364.545 Rängen garantiert. Die erste tatsächliche Abweichung liegt auf Rang 128.291. |

## Einordnung in Physik, Zahlentheorie und Kryptographie

Gemeinsame quadratische Gitterzellen, kleine Divisoren, additive Primzahlmuster, das Tupel von Ford–Luca–Moree und die Vierpunkttransformation modulo 65. Die gesonderten Bouncy-Castle-Messungen dokumentieren Laufzeit und Allokation konkreter Java-Varianten. [Einordnung](einordnung/index.html) · [PDF](einordnung/einordnung-v1.pdf) · [Prüfprogramm](einordnung/pruefen.py)

## Geprüfte Anwendungen in fünf Fachgebieten

Die Ergänzung vom 29. November 2026 enthält vollständige Gittervergleiche, die ideale Σ61-Geometrie mit chemischer Basis, den zertifizierten Riemann-Gas-Robustheitsradius, chemische Unsicherheitsintervalle und tatsächlich ausgeführte biologische Modelle. Das korrigierte Mimulus-Modell besitzt eine exakt geprüfte Rekurrenz zweiter Ordnung; die direkte Rechnung ist im Vergleich günstiger. Zwei veröffentlichte Stoffwechsel-Lehrnetze liefern unabhängig geprüfte LP-Zeugen. Eine interne mathematische Gegenprüfung präzisiert die Definition erster Exponenten; externe Begutachtung steht weiterhin aus. [Lesefassung](anwendungen/index.html) · [Three applications in English](anwendungen/english.html) · [PDF](anwendungen/anwendungen-v1.pdf) · [Programme und Ergebnisdateien](anwendungen/README.md) · [Reproduktionspaket](anwendungen/anwendungen-nachweis.zip)

## Begleitnotizen

- [Zählfunktion der Greedy-Folge (PDF)](begleitnotizen/zaehlfunktion.pdf)
- [Greedy-Optimalität an Thompsons Wurzel und der erste Rekord einer neuen Primachse (PDF)](begleitnotizen/thompsons-wurzel.pdf)
- [Optimalität und Sättigung (PDF)](begleitnotizen/optimalitaet-und-saettigung.pdf)

## Forschungsnotizen vom 28. November 2026

| Fragestellung | Text | Datierte PDF-Fassung |
| --- | --- | --- |
| Wann verbessert eine dritte Primzahl erstmals den Rekord der festen Basis 2 und 127? | [Beweis und rationale Zertifikate](primachsenrekord/index.html), Definition präzisiert am 29. November · [Auf welchen Teilbasen bleibt der Rekord erhalten? (DE/EN)](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primachsenrekord/teilbasen.html) | [Primachsenrekord v2](primachsenrekord/primachsenrekord-v2.pdf) · [v1 unverändert](primachsenrekord/primachsenrekord-v1.pdf) |
| Welche Primquadrate und multiplikativen Familien fehlen dauerhaft in der Greedy-Folge? | [Dichteschranke und endliche Faktorzeugen](primquadrate/index.html) | [Primquadrate v1](primquadrate/primquadrate-v1.pdf) |
| Welchen Anteil der Primzahlen erfasst eine feste Kofaktorliste? | Für jede feste Grenze geht der Anteil in beiden ungeraden Restklassen modulo 4 gegen null. Im Anfangsbereich bis 11.170.477 findet sich für jede Primzahl mit Rest 1 modulo 4 ein Kofaktor von höchstens 181. [Beweis und endliches Gegenbeispiel](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primquadrate/kofaktoren.html) · [English proof](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primquadrate/kofaktoren-en.html) | – |
| Wie schnell wächst die Folge, und wie früh sind fast alle Restklassen besetzt? | [Wachstum und Belegung](wachstum/index.html) | [Wachstum v1](wachstum/wachstum-v1.pdf) |
| Welche Entscheidungen erzwingen schon Regeln für kleinere Primzahlen? | [Chronologische Zertifikate](chronologie/index.html) | [Chronologie v1](chronologie/chronologie-v1.pdf) |
| Wie klein ist der mögliche Überschuss bei Verschiebung um drei? | [Datierter Nachtrag zu Golomb–Keller v6](verschiebung-drei/index.html) | [Verschiebung um drei v1](verschiebung-drei/verschiebung-drei-v1.pdf) |
| Was folgt aus dem quantitativen Siebsatz des OpenAI-Preprints für die Jacobsthal-Funktion? | [Herleitung und Literaturstand](jacobsthal/index.html) · [English proof sketch](jacobsthal/english.html) | [Jacobsthal v1](jacobsthal/jacobsthal-v1.pdf) |

Die Softwareversuche dokumentieren den [Strukturwert gekoppelter Wurzelprogramme im 381-Bit-Feld](https://github.com/carstenartur/Regelsuche/blob/5639e1af7c7e857b0c439cc3ab821d6c4c579714/docs/research/quadratic-root-programs.md) und den [prospektiven Transfer gelernter Taktiken auf zwei neue Aufgabenfamilien](https://github.com/carstenartur/Regelsuche/blob/5639e1af7c7e857b0c439cc3ab821d6c4c579714/docs/research/prospective-tactic-transfer/README.md).

## Versionsgeschichte des Golomb–Keller-Manuskripts

| Version | Manuskriptdatum 2026 | Entwicklung |
| --- | --- | --- |
| v1 | 10. September | Erste Arbeitsnotiz mit Prüfauftrag. |
| v2 | 13. September | Thompsons Vorarbeit sowie Korrekturen bei Einzelmengen, Rundung und Resttermen. |
| v3 | 13. September | Ergänzte Danksagung. Eine deutsche didaktische Begleitfassung vom 17. September gehört zu v3. |
| v4 | 2. Oktober | Zuletzt versandte Fassung mit Zulässigkeitsbeispiel und separater Frage zur Zählfunktion. |
| v5 | 17. November | Strukturelle Charakterisierung, Stabilität und gewichtete Dominanz an Thompsons Wurzel. |
| v6 | 20. November | Aktueller Review-Entwurf mit der vollständigen v5 und den Erweiterungen zu Optimalität, Primfaktoren und Verschiebung um drei. |

[SHA-256-Prüfsummen der Downloads](SHA256SUMS)

Das v6-Quellenpaket gibt den Stand vom 20. November einschließlich der damaligen Review-Anleitung wieder. Die öffentliche Freigabe dieser Fassung erfolgte am 28. November 2026. Im entpackten Ordner `golomb-keller-v6` prüft `sha256sum -c SHA256SUMS` die Dateien. `python3 docs/review/golomb-keller/v6-draft/review.py --check` startet die Prüfung mit Python 3.10 oder neuer und NumPy.

## Weitere Entwürfe ablegen

Jede Forschungsnotiz erhält ein eigenes Unterverzeichnis und einen Eintrag auf der [Übersichtsseite](index.html). Die Notiz nennt Fragestellung, Vorarbeiten, Beiträge von Menschen und KI, Prüfstand und offene Fragen. Datierte PDF-Fassungen bleiben unter ihrem jeweiligen Dateinamen zitierbar.
