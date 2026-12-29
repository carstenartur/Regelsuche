# Forschungsnotizen und Preprints

[Leseseite](https://carstenartur.github.io/Regelsuche/forschungsnotizen/) · [Prüfstatus](#prüfstatus-der-mathematischen-notizen) · [Prüfsummen](SHA256SUMS)

## Direkt zum Thema

| Themenbereich | Arbeiten und Materialien |
| --- | --- |
| [Golomb–Keller](#golombkeller-und-primzahllücken) | **[Review-Entwurf v7 · PDF EN](golomb-keller/Golomb_Keller_v7_Review_Draft.pdf)** · [Quellen und Verifikation](golomb-keller/Golomb_Keller_v7_Source_Verification.zip) · [Versionsgeschichte](#versionsgeschichte-des-golombkeller-manuskripts) |
| [Siebe und zulässige Tupel](#siebe-und-zulässige-tupel) | Jacobsthal, relative Zählung und drei Arbeiten zu endlichen Sieben |
| [Primachsen und Greedy-Folgen](#primachsen-und-greedy-folgen) | Rekorde, Primteiler, Sättigung und Wachstum |
| [Kombinatorik und Anwendungen](#kombinatorik-und-anwendungen) | Verschobene Tableaux und fachübergreifende Untersuchungen |
| [Regelsuche und Silverbox](#regelsuche-und-silverbox) | Methoden, Versuchsberichte und Einreichungen |

DE und EN kennzeichnen die Sprache. Die HTML-Seiten enthalten auch datierte Ergänzungen. Die PDF-Dateien und Quellenarchive bewahren den Stand der jeweiligen Ausgabe.

## Golomb–Keller und Primzahllücken

**Review-Entwurf v7 · 10. Dezember 2026 · Englisch**

[Manuskript (PDF)](golomb-keller/Golomb_Keller_v7_Review_Draft.pdf) · [Quellen und Prüfprogramme (ZIP)](golomb-keller/Golomb_Keller_v7_Source_Verification.zip) · [SHA-256 für PDF und ZIP](golomb-keller/Golomb_Keller_v7_SHA256SUMS.txt)

Das Manuskript leitet die obere Schranke C_GK ≤ c∗ mit c∗ ≈ 0,430038367231 für den Limes superior der normierten Exponenten her. Ob Gleichheit gilt, bleibt offen.

Die siebte Fassung arbeitet die Auswertung der ersten 140 Millionen Positionen ein. Für alle Greedy-Offsets g bis 123 487 544 555 haben sämtliche Primteiler von 2g + 1 den Rest 1 modulo 4. Ob 123 487 544 556 zur Folge gehört, ist offen. Für einen Gleichstand oder Gewinn bei Verschiebung um drei sind vier verschiedene Sperrprimzahlen notwendig. Der mögliche Gewichtsvorsprung liegt unter 10<sup>−14 764 337</sup>.

### Verwandte Arbeiten vom 8. Dezember 2026

| Arbeit | Ergebnis |
| --- | --- |
| [Die kleinste wiederkehrende Primzahllücke](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primzahlluecken/index.html) · [Beweis EN](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primzahlluecken/english.html) · [PDF DE](primzahlluecken/primzahlluecken-v1.pdf) · [PDF EN](primzahlluecken/golomb-keller-prime-gaps-v1.pdf) | Der Golomb–Keller-Limes-superior bestimmt die kleinste wiederkehrende Lücke zwischen aufeinanderfolgenden Primzahlen. Sein Wert überschreitet 0,31 genau dann, wenn es unendlich viele Primzahlzwillinge gibt. Welche Alternative eintritt, bleibt offen. |
| [Thompsons Wurzel und die Rangfolge zulässiger Offsetmengen](https://carstenartur.github.io/Regelsuche/forschungsnotizen/thompson-rangfolge/index.html) · [Beweis EN](https://carstenartur.github.io/Regelsuche/forschungsnotizen/thompson-rangfolge/english.html) · [PDF DE](thompson-rangfolge/thompsons-wurzel-v2.pdf) · [PDF EN](thompson-rangfolge/thompson-order-v2.pdf) | Bei einer zulässigen Offsetmenge entscheiden fünf minimale Muster bis Offset 34, ob Thompsons Kriterium den Rang sichert. Acht adaptive Einzelabfragen reichen aus und sind im ungünstigsten Fall erforderlich. Im Fenster von 0 bis 60 sind die ersten 102.293 von 364.545 Rängen garantiert. Die erste tatsächliche Abweichung liegt auf Rang 128.291. |

### Reproduktion der v7

Alle drei Dateien im selben Verzeichnis speichern. Die ersten beiden Prüfschritte vergleichen die Downloads und die entpackten Quellen mit ihren Prüfsummen. Für die kleinen Rechenproben werden Python ab 3.10 und NumPy benötigt.

```sh
sha256sum -c Golomb_Keller_v7_SHA256SUMS.txt
unzip Golomb_Keller_v7_Source_Verification.zip
cd golomb-keller-v7
sha256sum -c SHA256SUMS
draft=docs/review/golomb-keller/v7-draft
python3 "$draft/review.py" --check
python3 -m unittest discover -s "$draft" -p 'test_*.py' -v
```

Die vollständige Präfix- und Siebprüfung ist ein eigener, größerer Lauf. Die Anleitung steht in `docs/review/golomb-keller/v7-draft/README.md` im Archiv. Dessen ursprüngliche Hinweise zum privaten Build beschreiben den Herstellungsweg. Die drei öffentlichen Dateien oben sind bytegleich mit den geprüften Build-Artefakten.

## Siebe und zulässige Tupel

| Thema | Einstieg und Fassungsstand |
| --- | --- |
| Jacobsthal | [Bestehende Herleitung](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/index.html) · [EN](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/english.html). Erstfassung vom 28. November; [Konstanten und Quantoren](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/index.html#konstanten) als HTML-Ergänzung vom 13. Dezember. [PDF v1](jacobsthal/jacobsthal-v1.pdf) bleibt unverändert. |
| Relative Zählung | [Korollar vom 23. Dezember](jacobsthal/index.html#relative) vollständig in Lean verifiziert · [PDF v1.0 (EN)](jacobsthal/coprime-intervals-v1.pdf) · [BibTeX](jacobsthal/coprime-intervals-v1.bib) · [Lean-Satz](jacobsthal/RelativeCount.lean) · [Messwerte](anwendungen/index.html#relative-count) · [Prüfauftrag](jacobsthal/REVIEW.md). |
| Endliche Siebe | [Drei Forschungsnotizen vom 28. Dezember 2026](endliche-siebe/README.md) · [Prüfarchiv](endliche-siebe/evidence-2026-12-28-v1.zip) |

### Endliche Siebe · 28. Dezember 2026

| Arbeit | Fassung und Gegenstand | Quellen und Prüfprogramme |
| --- | --- | --- |
| [Drei größere Lücken bei Primorialen](endliche-siebe/papers/ordinary-de.md) · [EN](endliche-siebe/papers/ordinary.md) | v1 · h(100) ≥ 2058 · h(150) ≥ 3562 · h(200) ≥ 5190 · [PDF DE](endliche-siebe/papers/ordinary-2026-12-28-v1-de.pdf) · [PDF EN](endliche-siebe/papers/ordinary-2026-12-28-v1-en.pdf) | [Lean](endliche-siebe/lean/PrimorialGaps.lean) · [Prüfprogramm](endliche-siebe/jacobsthal.js) · [Reproduktion](endliche-siebe/README.md) |
| [Paarweise Überdeckung bis 79](endliche-siebe/papers/paired-de.md) · [EN](endliche-siebe/papers/paired.md) | v1 · h₂(22) ≥ 2742 · [PDF DE](endliche-siebe/papers/paired-2026-12-28-v1-de.pdf) · [PDF EN](endliche-siebe/papers/paired-2026-12-28-v1-en.pdf) | [Lean](endliche-siebe/lean/PrimorialGaps.lean) · [Prüfprogramm](endliche-siebe/papers/review/controls.js) · [Reproduktion](endliche-siebe/README.md) |
| [Durchmesser zulässiger Tupel](endliche-siebe/papers/diameters-de.md) · [EN](endliche-siebe/papers/diameters.md) | v1 · H(632) ≥ 4278 · H(1000) ≥ 6818 · [PDF DE](endliche-siebe/papers/diameters-2026-12-28-v1-de.pdf) · [PDF EN](endliche-siebe/papers/diameters-2026-12-28-v1-en.pdf) | [Lean](endliche-siebe/lean/Blocks632.lean) · [Prüfprogramm](endliche-siebe/audit632.js) · [Reproduktion](endliche-siebe/README.md) |

## Primachsen und Greedy-Folgen

Erstfassungen vom 28. November 2026 mit datierten Ergänzungen.

| Fragestellung | Text | Datierte PDF-Fassung |
| --- | --- | --- |
| Wann verbessert eine dritte Primzahl erstmals den Rekord der festen Basis 2 und 127? | [Beweis und rationale Zertifikate](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primachsenrekord/index.html), Definition präzisiert am 29. November · [Auf welchen Teilbasen bleibt der Rekord erhalten? (DE/EN)](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primachsenrekord/teilbasen.html) | [Primachsenrekord v2](primachsenrekord/primachsenrekord-v2.pdf) · [v1 unverändert](primachsenrekord/primachsenrekord-v1.pdf) |
| Welche Primquadrate und multiplikativen Familien fehlen dauerhaft in der Greedy-Folge? | [Dichteschranke und endliche Faktorzeugen](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primquadrate/index.html) | [Primquadrate v1](primquadrate/primquadrate-v1.pdf) |
| Welchen Anteil der Primzahlen erfasst eine feste Kofaktorliste? | Für jede feste Grenze geht der Anteil in beiden ungeraden Restklassen modulo 4 gegen null. Im Anfangsbereich bis 11.170.477 findet sich für jede Primzahl mit Rest 1 modulo 4 ein Kofaktor von höchstens 181. [Beweis und endliches Gegenbeispiel](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primquadrate/kofaktoren.html) · [Beweis EN](https://carstenartur.github.io/Regelsuche/forschungsnotizen/primquadrate/kofaktoren-en.html) | – |
| Wie schnell wächst die Folge, und wie früh sind fast alle Restklassen besetzt? | [Wachstum und Belegung](https://carstenartur.github.io/Regelsuche/forschungsnotizen/wachstum/index.html) | [Wachstum v1](wachstum/wachstum-v1.pdf) |
| Welche Entscheidungen erzwingen schon Regeln für kleinere Primzahlen? | [Chronologische Zertifikate](https://carstenartur.github.io/Regelsuche/forschungsnotizen/chronologie/index.html) | [Chronologie v1](chronologie/chronologie-v1.pdf) |
| Wie klein ist der mögliche Überschuss bei Verschiebung um drei? | [Datierter Nachtrag zu Golomb–Keller v6](https://carstenartur.github.io/Regelsuche/forschungsnotizen/verschiebung-drei/index.html) | [Verschiebung um drei v1](verschiebung-drei/verschiebung-drei-v1.pdf) |

### Primteiler der Greedy-Folge

| Arbeit | Fassung und Gegenstand | Quellen und Prüfprogramme |
| --- | --- | --- |
| [Welche Primzahlen teilen 2g + 1? (PDF)](a135311/primteiler-a135311-v1.pdf) | Deutschsprachiger Einstieg vom 28. November 2026. Das Restklassenargument lässt sich für die 18 ungeraden Primzahlen bis 67 direkt nachrechnen. | [Prüfskript für A135311](a135311/pruefen.py) |
| [Primteiler von 2g + 1 (PDF EN)](greedy-prime-offsets/Moree-2088-note.pdf) | Forschungsnotiz vom 28. November 2026. Primteiler von 2g + 1 für alle ungeraden Primzahlen unter 2.300.003 und Anwendung auf die 2.088 positiven Offsets von Ford, Luca und Moree. | [Daten, Zertifikate und unabhängige Rechenwege (ZIP)](greedy-prime-offsets/Moree-2088-reproduction.zip) |

### Begleitnotizen

- [Zählfunktion der Greedy-Folge (PDF)](begleitnotizen/zaehlfunktion.pdf)
- [Greedy-Optimalität an Thompsons Wurzel und der erste Rekord einer neuen Primachse (PDF)](begleitnotizen/thompsons-wurzel.pdf)
- [Optimalität und Sättigung (PDF)](begleitnotizen/optimalitaet-und-saettigung.pdf)

## Kombinatorik und Anwendungen

| Arbeit | Fassung und Gegenstand | Quellen und Prüfprogramme |
| --- | --- | --- |
| [Minimale Breitenrekurrenz für verschobene Streifen fester Höhe (PDF EN)](verschobene-streifen/shifted-strips-v1.pdf) | Forschungsentwurf vom 8. Dezember 2026. Exakte Minimalordnung für A181196, Laufzeitvergleich und Anwendungen auf Rangwahrscheinlichkeiten und Teilchentransport. | [Deutsche Lesefassung](https://carstenartur.github.io/Regelsuche/forschungsnotizen/verschobene-streifen/index.html) · [Quelltext und Reproduktion](verschobene-streifen/README.md) |

### Einordnung in Physik, Zahlentheorie und Kryptographie

Gemeinsame quadratische Gitterzellen, kleine Divisoren, additive Primzahlmuster, das Tupel von Ford–Luca–Moree und die Vierpunkttransformation modulo 65. Die gesonderten Bouncy-Castle-Messungen dokumentieren Laufzeit und Allokation konkreter Java-Varianten. [Einordnung](https://carstenartur.github.io/Regelsuche/forschungsnotizen/einordnung/index.html) · [PDF](einordnung/einordnung-v1.pdf) · [Prüfprogramm](einordnung/pruefen.py)

### Geprüfte Anwendungen in fünf Fachgebieten

Die Ergänzung vom 29. November 2026 enthält vollständige Gittervergleiche, die ideale Σ61-Geometrie mit chemischer Basis, den zertifizierten Riemann-Gas-Robustheitsradius, chemische Unsicherheitsintervalle und tatsächlich ausgeführte biologische Modelle. Das korrigierte Mimulus-Modell besitzt eine exakt geprüfte Rekurrenz zweiter Ordnung; die direkte Rechnung ist im Vergleich günstiger. Zwei veröffentlichte Stoffwechsel-Lehrnetze liefern unabhängig geprüfte LP-Zeugen. Eine interne mathematische Gegenprüfung präzisiert die Definition erster Exponenten; externe Begutachtung steht weiterhin aus. [Lesefassung](https://carstenartur.github.io/Regelsuche/forschungsnotizen/anwendungen/index.html) · [Drei Anwendungen EN](https://carstenartur.github.io/Regelsuche/forschungsnotizen/anwendungen/english.html) · [PDF](anwendungen/anwendungen-v1.pdf) · [Programme und Ergebnisdateien](anwendungen/README.md) · [Reproduktionspaket](anwendungen/anwendungen-nachweis.zip)

## Regelsuche und Silverbox

| Thema | Einstieg und Fassungsstand |
| --- | --- |
| Silverbox | [Bericht v2](../research/silverbox/technical-report-v2.md) · [PDF v2](../research/silverbox/technical-report-v2.pdf) · [Einreichung vom 12. Dezember](../research/silverbox/submission-v2.md) · [Eingangsbeleg](../research/silverbox/submission-v2-receipt-20261212.md). Prüfung durch die Kuratoren ausstehend; [DOI der älteren v1](https://doi.org/10.5281/zenodo.25021937). |
| Methoden und Versuche der Software | [Methodenmanuskript](../../paper/manuscript.md) und [Strategien-Index](../research/strategies.md). Die Versuchsberichte liegen unter `docs/research/`, ihre jeweiligen Programme und Daten sind dort verlinkt. |

| Arbeit | Fassung und Gegenstand | Quellen und Prüfprogramme |
| --- | --- | --- |
| [Regelsuche-Methodenmanuskript](../../paper/manuscript.md) | Englische Arbeitsfassung zur Entdeckung und Wiederverwendung symbolischer Regeln. | [Aussagen und Belege](../../paper/claims-and-evidence.md) |

Die Softwareversuche dokumentieren den [Strukturwert gekoppelter Wurzelprogramme im 381-Bit-Feld](https://github.com/carstenartur/Regelsuche/blob/5639e1af7c7e857b0c439cc3ab821d6c4c579714/docs/research/quadratic-root-programs.md) und den [prospektiven Transfer gelernter Taktiken auf zwei neue Aufgabenfamilien](https://github.com/carstenartur/Regelsuche/blob/5639e1af7c7e857b0c439cc3ab821d6c4c579714/docs/research/prospective-tactic-transfer/README.md).

## Versionsgeschichte des Golomb–Keller-Manuskripts

[Manuskript v7](golomb-keller/Golomb_Keller_v7_Review_Draft.pdf) · **Archiv** [Manuskript v6](golomb-keller/Golomb_Keller_v6_Review_Draft.pdf) · [Quellenpaket v6](golomb-keller/Golomb_Keller_v6_Source_Verification.zip)

| Version | Manuskriptdatum 2026 | Entwicklung |
| --- | --- | --- |
| v1 | 10. September | Erste Arbeitsnotiz mit Prüfauftrag. |
| v2 | 13. September | Thompsons Vorarbeit sowie Korrekturen bei Einzelmengen, Rundung und Resttermen. |
| v3 | 13. September | Ergänzte Danksagung. Eine deutsche didaktische Begleitfassung vom 17. September gehört zu v3. |
| v4 | 2. Oktober | Zuletzt versandte Fassung mit Zulässigkeitsbeispiel und separater Frage zur Zählfunktion. |
| v5 | 17. November | Strukturelle Charakterisierung, Stabilität und gewichtete Dominanz an Thompsons Wurzel. |
| v6 | 20. November | Hier öffentlich archivierter Review-Entwurf mit der vollständigen v5 und den Erweiterungen zu Optimalität, Primfaktoren und Verschiebung um drei. |
| **v7** | **10. Dezember** | Aktueller Review-Entwurf mit neuer Faktorgrenze und verschärfter Schranke für die Verschiebung um drei. |

Das v6-Quellenpaket gibt den Stand vom 20. November einschließlich der damaligen Review-Anleitung wieder. Die öffentliche Freigabe dieser Fassung erfolgte am 28. November 2026. Im entpackten Ordner `golomb-keller-v6` prüft `sha256sum -c SHA256SUMS` die Dateien. `python3 docs/review/golomb-keller/v6-draft/review.py --check` startet die Prüfung mit Python 3.10 oder neuer und NumPy.

## Prüfstatus der mathematischen Notizen

Die Manuskripte aus Primachsenraum und Regelsuche dokumentieren ihre Beweise, Rechnungen und offenen Fragen. Die mathematischen Projektentwürfe sind mit erheblicher KI-Unterstützung entstanden. Eine unabhängige fachliche Begutachtung steht aus. [Öffentliche Leseseite](https://carstenartur.github.io/Regelsuche/forschungsnotizen/)

[KI- und Herkunftsnachweise](../ai-use.md) erläutern die getrennten Kategorien
und die Regeln für datierte Ergänzungen. Die allgemeine Offenlegung ersetzt
nicht den Nachweis der Herkunft eines einzelnen Manuskripts.

Für die mathematischen Entwürfe gilt, sofern am einzelnen Text kein datierter Nachweis steht, folgender Stand. Die unabhängige menschliche Begutachtung ist offen. Eine formale Prüfung gilt nur für die ausdrücklich genannten Sätze und Voraussetzungen. Die Neuheit ist ungeklärt. Für Änderungen sind Fassung, Datum, Prüfumfang und ein öffentlicher Beleg anzugeben.

[Prüffragen und Nachweisformat am Beispiel Jacobsthal](jacobsthal/REVIEW.md)

[Software- und Forschungsstatus](../discovery-status.md) · [Ablage erklärt](../README.md#wo-was-liegt)
· [Build und Qualitätsberichte](../quality-dashboards.md).

## Weitere Entwürfe ablegen

Ein neues Thema erhält ein eigenes Unterverzeichnis und einen Eintrag in diesem
Katalog sowie auf der [öffentlichen Übersichtsseite](https://carstenartur.github.io/Regelsuche/forschungsnotizen/index.html). Eine Ergänzung
zu einer vorhandenen Arbeit gehört in deren bestehendes Verzeichnis. Sie nennt
ihren Bezug zur bisherigen Fassung, Datum, geänderte Aussage und Prüfstand.

Datierte PDFs und Reproduktionspakete bleiben unter ihrem jeweiligen Dateinamen
zitierbar. Eine neue Ausgabe erhält einen neuen Versionsnamen und aktualisierte
[Prüfsummen](SHA256SUMS); die bisherige Ausgabe bleibt erreichbar. Der Katalog
verlinkt Lesefassung, Ausgabe und Nachweise zusammen. Softwareversuche verbleiben
bei ihrem Protokoll unter `docs/research/` und werden von hier aus verlinkt.

Vor der Veröffentlichung prüft `mvn -pl maven-build-contract -Dtest=MavenResearchNotesContractTest test` aus dem Projektstamm die Verweise und Prüfsummen. Derselbe Test läuft beim Zusammenstellen der Website.

### Eigene Veröffentlichung der Forschungsnotizen

Bleiben sämtliche Änderungen innerhalb von `docs/forschungsnotizen/`, prüft die CI für normale PRs nach `main` nur die Kataloge, Verweise, Prüfsummen und Herkunftsnachweise. Die lokale Prüfung gelingt mit

```sh
mvn -pl maven-build-contract -Dtest=MavenResearchNotesContractTest,MavenWebsiteAiDisclosureContractTest,MavenAiDisclosureContractTest test
```

Neue HTML-Seiten mit den passenden Standardhinweisen werden in [reading-pages.txt](reading-pages.txt) eingetragen. Beide Aussagen müssen im selben Absatz stehen. Die konkrete Beteiligung gehört ebenfalls in diesen Absatz.

- DE · „mit erheblicher KI-Unterstützung“ und „Eine unabhängige fachliche Begutachtung steht aus“
- EN · „substantial AI assistance“ und „Independent mathematical review is pending“

Bei abweichender Herkunft oder abgeschlossener Begutachtung braucht die Seite einen individuellen Prüfvertrag. Der Kurzlauf führt weder Lean noch die mitgelieferten Rechenprogramme aus. Deren Ergebnisse sind vor Veröffentlichung gesondert zu prüfen.

Nach dem Merge ersetzt GitHub nur das Verzeichnis `forschungsnotizen/` auf dem Pages-Zweig. Voraussetzung ist, dass die veröffentlichten Berichte zum unmittelbar vorherigen Stand von `main` gehören. Bei fehlender Grundlage oder Änderungen außerhalb des Verzeichnisses greift der vollständige Build. Die Pflichtprüfung heißt auf beiden Wegen `Checkout-local ciCheck`.
