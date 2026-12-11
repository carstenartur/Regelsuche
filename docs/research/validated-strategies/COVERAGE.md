# Abdeckung der diskutierten Vorschläge und bewusste Grenzen

> **Aktueller Nachweisstand:** Vollständige neue Kalkül- und FAIR-Läufe sind
> jeweils zweimal ausgeführt und archiviert. Die Produktion enthält nur die
> übernommenen Kalkülklassen; vier Prototypen bleiben im optionalen Testprofil.
> Historische Originalzeitdateien bleiben verloren. Die genaue Trennung von
> Wiederherstellung, neuen Messungen und offenen Veröffentlichungsschritten
> steht im [Ergebnisbericht](RESULTS.md).

Stand: 10. Dezember 2026. Die folgende Matrix beantwortet, was von den
diskutierten Vorschlägen tatsächlich geprüft ist und welcher begrenzte Umfang
übernommen wurde. **Geprüfter Teilmechanismus, vorhandene Schnittstelle und vollständiger
Wettbewerber sind unterschiedliche Aussagen.** Ein gemeinsamer Anbieterpfad
ist beispielsweise noch kein ausgeführter neuronaler Symbolregressionslauf.

Für die aktuelle Entscheidung gelten die [eingefrorenen Ergebnisse und neuen Replays](RESULTS.md).
Die erste Ableitung besitzt nach lokalen numerischen Korrekturen eine höhere
Oracleabdeckung, aber keinen zusätzlichen ausgewählten Treffer. Die
B-Datendatei wurde vor neuem Scoring aus ihrem Originalprotokoll rekonstruiert;
ihre Identität mit dem verlorenen Originalblob wird nicht behauptet.
Verweise auf Fragmentlernen, gemeinsame Relationen, konfigurierte
Formelvorschläge und rauschbewusste Dynamik zeigen ausdrücklich separate
Forschungsbranches beziehungsweise PR #1635. Daraus folgt kein ungeprüfter
Merge- oder Releasezustand dieser Arbeiten.

Historische Angaben zu anderen Bereichen stammen aus den unten verlinkten
Repositoryberichten. Die Literaturzuordnung übernimmt den datierten
[Quellenaudit vom 10. Dezember 2026](../frontier-2026-12-10.md) und den
[OpenAI-Math-Audit](../openai-math-transfer-audit.md); diese Matrix behauptet
keine neue Web-, Publikations-, Release- oder Wettbewerbsprüfung.

## Unmittelbar geprüfte Strategien

| Vorschlag | Tatsächlich geprüfter Umfang | Befund und Entscheidung | Weiterhin offene Grenze |
| --- | --- | --- | --- |
| Zuerst eine erste Ableitung erkennen und zurückintegrieren | Lokale Polynomschätzung aus ausschließlich univariaten Anpassungszeilen; begrenzte rekursive Formelsuche; unterstützte Stammfunktion mit freier Konstante; erneute Anpassung am Originalgraphen | A: sauber 12/16 wie Standard; verrauscht ausgewählt 7/16 wie Standard, Oracle aktuell 14/16 statt 12/16, historisch 13/16; keine materiellen ausgewählten Gewinne. **Forschungsprototyp erhalten.** | Keine allgemeine Verbesserung; keine gemischten partiellen Ableitungen oder beliebigen Ableitungsordnungen; Differentiationsrauschen bleibt relevant. [A](RESULTS.md#panel-a-ableiten-und-integrieren-im-originalgraphen) |
| Zweite Ableitung erkennen und zweimal integrieren | Derselbe Informationsvertrag; Rekonstruktion mit zwei Freiheiten `C0 + C1*x` | A: sauber 12/16; verrauscht 5/16 statt 7/16, zwei materielle Verluste. **Forschungsprototyp erhalten.** | Kein Nutzen als neuer Produktionspfad; eine niedrigere Ableitungs-Fitanpassung garantiert keinen besseren Originalgraphen. [A](RESULTS.md#panel-a-ableiten-und-integrieren-im-originalgraphen) |
| Allgemeine symbolische Stammfunktionen als Baustein | Begrenzte skalare Regeln für Linearität, konstante Faktoren, unterstützte affine Potenzen, reziproke und elementare affine Argumente; natürliche Logarithmen; explizite Grenzen und Nichtunterstützung | **Begrenzten mathematischen Baustein übernommen.** Der direkte Nutzen ist die ausführbare Rekonstruktion mit richtigen Integrationsfreiheiten. | Kein vollständiger Integrationsalgorithmus; Produkte zweier nichtkonstanter Ausdrücke und beliebige Kompositionen sind nicht allgemein abgedeckt. Pole, zusammenhängende Intervalle und Binary64-Rundung bleiben Bestandteil des Vertrags. [Produktumfang](RESULTS.md#reproduzierbarkeit-und-mathematischer-produktumfang) |
| Direkt am Integral fitten statt Beobachtungen differenzieren | Begrenzte generische Strukturvorschläge, primitive Rekonstruktion und Originalgraphanpassung für Ordnungen eins und zwei | A: beide 12/16 sauber und 7/16 verrauscht; erster Ordnung ein zusätzlicher verrauschter Oraclefall, kein ausgewählter materieller Gewinn. **Beide allgemeinen Modi in Forschung behalten.** | Der endliche Katalog erschöpft seine Strukturgrenze. Kein Nachweis, dass jede mögliche Integralstrategie nutzlos wäre. [A und Kosten](RESULTS.md) |
| Schwache skalare Integralform | Begrenzte kompakte Momente aus denselben Anpassungszeilen; Ordnungen eins und zwei; primitive Rekonstruktion; gemeinsame Originalauswahl | A: dieselben ausgewählten Treffer wie Standard; erster Ordnung ein zusätzlicher verrauschter Oraclefall. **Forschung erhalten.** | Dieser skalare Graphvertrag ist keine allgemeine autonome Dynamikgleichung und kein vollständiges Weak-SINDy. [A](RESULTS.md#panel-a-ableiten-und-integrieren-im-originalgraphen) |
| Logarithmische Ableitung | Vorzeichenkonsistentes, von null verschiedenes `y`; lokale Ableitung von `log(abs(y))`, Rekonstruktion und Originaldatenfit | A: 14/16 sauber statt 12/16, aber ein zusätzlicher verrauschter Verlust und keine bessere Abdeckung als Log-Integral. **Forschung erhalten.** | Vorzeichenwechsel und Nullwerte sind nicht unterstützt; keine Überlegenheit gegenüber vorhandenem inversen Antwortfit nachgewiesen. [A](RESULTS.md#panel-a-ableiten-und-integrieren-im-originalgraphen) |
| Logarithmisches Integral ohne Punktableitungen | Derselbe Vorzeichenvertrag; begrenzte primitive Vorschläge und Rücktransformation; vorhandener Originaldatenfitter und Selektor | **Eng begrenzt als Option übernommen.** B: Ergänzung zu `withOuterFunctions()` verbessert zwei verrauschte Exponentialkubiken um etwa Faktor 41 und 343, ohne materiellen Zusatzverlust; sauber weiter 7/12. | Nutzen der tatsächlich ausgewählten Formeln auf einer neuen Familie mit zwei Seeds; keine zusätzliche saubere Wiedergewinnung gegenüber dem bereits vorhandenen inversen Pfad. Die beiden verrauschten Gewinne verfehlen weiterhin `1e-3`. [B](RESULTS.md#panel-b-vergleich-mit-der-vorhandenen-inversen-antwortsuche) |
| Faire Verteilung zwischen Kandidatenanbietern | Vorab reservierte Versuchs- und AST-Anteile für Anbieter und optionale rekursive Stufe; alte Konstruktoren und sequentielle Vorgabe bleiben erhalten | **FAIR opt-in übernommen.** Powers zuerst: sauber 0/6 → 4/6; umgekehrte Reihenfolge: 6/6 → 4/6. | Keine universell bessere Vergabe; ungenutzte Reserven bleiben ungenutzt; beliebige Callbackarbeit und I/O werden nicht durch den Kernzähler sandboxiert. [Budgetbericht](portfolio/README.md) |
| Bessere Endauswahl auf identischen Kandidaten | Fünf vorab festgelegte Regeln auf 126 unveränderten Mengen; interne Werte und externe Bewertung getrennt | **Produktionsselektor unverändert.** Drei Forschungsregeln verlieren Fälle; sieben Vorteile der bereits vorhandenen parsimonischen Regel wiederholen zwei Datensätze. | Große Extrapolationslücken bleiben trotz guter Interpolation. Oraclelabels dürfen keine ausführbare Auswahl steuern. [Auswahlbericht](portfolio/README.md#selection-on-unchanged-recorded-candidates) |
| Gelernte Teilformeln und Aktionsprioritäten übertragen | Gefrorene relevante und irrelevante Archive; gemeinsame fitting-only Rückmeldung; neue rationale/exponentielle Eltern in Transfer v3 | Bestehenden optionalen Fragmentmechanismus erhalten, **keine zusätzliche Lernänderung**. Die separat vor Messung rekonstruierte V3-Prüfung liefert in beiden neuen Läufen in allen Armen 0/12 Signal- und Oracletreffer; 880/880 Nicht-Zeit-Felder stimmen überein. Der separate Beleg ist in [PR #1641](https://github.com/carstenartur/Regelsuche/pull/1641) veröffentlicht. | V2 mit 6/12 betraf neue Stichproben bekannter Entwicklungsfamilien; breiter Transfer auf neue Eltern ist nicht belegt. [V2](https://github.com/carstenartur/Regelsuche/blob/feature/scientific-learning-certificates-20261210/docs/research/competitive-discovery/fragments.md), [V3](RESULTS.md#lerntransfer-neue-äußere-strukturen-widerlegen-die-breite-folgerung) |

Der beschlossene Produktumfang dieser Kalkülarbeit besteht aus
`ScientificAntiderivatives` und dem eng zugeschnittenen
`LogIntegralEquationCandidates`, mit zentraler SDK-Delegation. Die
vollständigen Ableitungs-/Integralprototypen liegen in
`docs/research/validated-strategies/src/test/java` unter dem optionalen
Profil `calculus-research`. Der [Integrationsnachweis](RESULTS.md#abschließender-integrationsnachweis)
belegt den Quellstand `06d2e85387b64d3931f26bfa404f732ba954d0fa`,
58 bestandene Produktions- und 32 Forschungstests, die vollständigen neuen
Replays und 11 echte Produkt-JARs mit 4504 Klassen ohne diese Prototypen.
Der native Hotspot-Untercheck besteht mit 17 Hotspots und null Verletzungen
oder aktiven Ausnahmen. Ein vollständiger AI-Knowledge-Lifecycle sowie
gehostete CI werden daraus nicht abgeleitet. Der separat ausgeführte
[Abschlussreview](REVIEW.md) ist bestanden; die [PRs #1638–#1641](PUBLICATION.md)
sind veröffentlicht und warten auf ihre regulären Integrationsschritte.

## Bereits vorhandene oder separat geprüfte Bausteine

| Diskutierte Richtung | Vorhandene Umsetzung und Evidenz | Was daraus nicht folgt |
| --- | --- | --- |
| Gemeinsamer Kandidatenvertrag, Parameteranpassung, Definitionsprüfung und unabhängige Holdouts | `EquationCandidateProvider`, gemeinsame begrenzte Anpassung und fitting-only Feedback; bereits durch [rekursive Suche](../recursive-formula-search/README.md) und [Fragmentintegration](https://github.com/carstenartur/Regelsuche/blob/feature/scientific-learning-certificates-20261210/docs/research/competitive-discovery/fragments.md) genutzt | Die Schnittstelle selbst erzeugt keine fehlenden Strukturen und begrenzt keine beliebigen Berechnungen eines fremden Callbacks. |
| Tiefe Strukturvariation, Rekombination und lokale Reparatur | Begrenzte [rekursive Formelsuche](../recursive-formula-search/README.md) mit portablem AST und gemeinsamem Fit; ursprüngliches gepaartes Panel sinkt von 6/12 auf 3/12 Signal- und Oracletreffer trotz einzelner stetiger Verbesserungen | Keine allgemeine Suchüberlegenheit und keine vollständige neuronale Reparaturpipeline. Der negative Ausgang bleibt erhalten; A liefert zusätzlich 2 materielle Gewinne und 2 Verluste der direkten Suche. |
| Explizit konfigurierter LLM-/vLLM-Vorschlagsgeber | [HTTP-Anbieter](https://github.com/carstenartur/Regelsuche/blob/feature/configured-formula-proposals-20261210/docs/research/configured-formula-proposals.md) für begrenzte typisierte JSON-Bäume, Anpassungsdaten und explizite Konfiguration; lokale Loopback- und SDK-Integrationstests | Kein tatsächlicher externer Modelllauf, keine geprüfte Vorschlagsqualität, kein gemessener GPU-/Token- oder Modellstartaufwand; reale Endpointversion und Zugang bleiben für einen Leistungsversuch erforderlich. |
| Wiederverwendbare Fragmente und Suchgedächtnis | [Archiv, fitting-only Aktionsfeedback und begrenzter Daten-Codec](https://github.com/carstenartur/Regelsuche/blob/feature/scientific-learning-certificates-20261210/docs/research/competitive-discovery/fragments.md); Quellprovenienz und Koordinatenzuordnung | Keine automatische Gewinnung relevanter Ursprungsgesetze aus unbekannten Rohdaten; Dimensionszuordnung ist kein vollständiger Dimensionsbeweis für beliebige Operatoren; Prioritäten lieferten in v2/v3 keinen zusätzlichen Wiedergewinnungsgewinn. |
| Schwache Dynamik, Rauschen auf beiden Gleichungsseiten, Zustandsfit | [Rauschbewusste Dynamik](https://github.com/carstenartur/Regelsuche/pull/1635): volle linearisierte Kovarianz, begrenzte spektrale Testfunktionen, sparse Quellen, zurückgehaltene Bahnen und Mehrfachschießen | Separater Trajektorienvertrag. Volle Kombination gewinnt 9/12 und verliert 1/12 gegen schwaches OLS, benötigt aber etwa 50.624 statt 0.057 Sekunden; der vorhandene Geschwindigkeitsvergleich besitzt im gemischten Panel den kleinsten Median. Kein neuer öffentlicher Wettbewerbslauf. |
| FFT-gestützte Rauschschätzung und robuste Anpassung | [Robustes Spektralpanel](../robust-spectral-fitting/README.md) trennt Huber/MAD, AUTO/FFT und Standardfit; deutlicher Nutzen gegen große künstliche Ausreißer | FFT allein verbessert die Vorhersage gegenüber MAD nicht systematisch; echte Impulse können abgeschwächt werden. Kein Beleg für allgemeines Entfernen niedriger Gewichte oder bessere freie Suche in jedem Fall. |
| Adaptive Monomfronten und mehrere exakte Relationen | [Gemeinsame exakte Relationen](https://github.com/carstenartur/Regelsuche/blob/feature/joint-exact-relations-20261210/docs/research/joint-exact-relations/README.md) mit modularen Vorschlägen, rationaler Rekonstruktion, exakter Annahme und separaten reservierten Werten | Begrenzter Grad-/Ordnungsraum, keine vollständige Gröbner-Basis. Kleines Mechanismenpanel trifft bei beiden Verfahren 3/3 Signale und enthält sich auf 3/3 Zufallskontrollen; kein allgemeiner Genauigkeitsgewinn. Gemeinsame Eindeutigkeit ist bedingt auf die gelieferten Relationen. |
| Algebraische Reihen modulo Primzahlpotenzen | [Cartier-Konstruktion](https://github.com/carstenartur/Regelsuche/blob/feature/joint-exact-relations-20261210/docs/research/joint-exact-relations/README.md) aus explizitem Polynom und nichtsingulärem Anfangswert, mit unabhängiger modularer Präfixprüfung | Keine automatische Entdeckung des Ausgangspolynoms, keine vollständige kompakte Referenzimplementierung; Rückgewinnung ganzer Zahlen verlangt eine separat gerechtfertigte Schranke. |
| Bibliotheksrang, Kondition und exakte Prüfer | Gemeinsame numerische Anpassung verwendet rangprüfende QR-Rechnung; exakte Relationspfade nehmen nur separat exakt bestätigte Vorschläge an. [Dynamik](https://github.com/carstenartur/Regelsuche/pull/1635), [Relationen](https://github.com/carstenartur/Regelsuche/blob/feature/joint-exact-relations-20261210/docs/research/joint-exact-relations/README.md) | Kleine Residuen beweisen keine korrekte Termauswahl oder Identifizierbarkeit. Eine vorgegebene Zielschablone wäre kein allgemeiner Entdeckungsnachweis. |
| Vollständige Nenner, Ausfälle, Abbruch und reproduzierbare Evidenz | [Frontier-Audit](../frontier-2026-12-10.md) beschreibt den bisherigen DiscoverPhysics-Evidenzprüfer; diese Studie erhält alle Zeilen, nichtfinite Kontrollen, Grenzen und getrennte Replays | Ein besserer Prüfer ist ein Verlässlichkeitsgewinn, keine zusätzliche entdeckte Gleichung. Lokale Qualifikation ist kein offizieller Score oder Beleg des Merge-Zustands. |

## Quellenabdeckung: Teilmechanismen und fehlende vollständige Verfahren

Die Einordnung dieser Tabelle folgt dem datierten
[Frontier-Quellenbericht](../frontier-2026-12-10.md) und, für Fragmente, dem
[Fragmentbericht](https://github.com/carstenartur/Regelsuche/blob/feature/scientific-learning-certificates-20261210/docs/research/competitive-discovery/fragments.md). Sie ist ein Audit
des hier übernommenen Umfangs, kein neuer Bericht über aktuelle Leistungen
der genannten Systeme.

| Quelle oder Methodenfamilie | In Regelsuche abgedeckter Teil | Fehlender vollständiger Vergleich oder konkrete Voraussetzung | Entscheidung |
| --- | --- | --- | --- |
| Library Design and Support Recovery in Sparse Symbolic Regression | Rangprüfende Fits, getrennte Anpassung/Auswahl und sichtbare Oraclelücke adressieren Teile des beschriebenen Identifizierbarkeitsproblems | Keine vollständige Implementierung eines fremden Support-Recovery-Verfahrens; keine Garantie korrekter Terme aus kleinem Residuum | Befund bei Interpretation und Prüfung berücksichtigen; kein ungemessener Genauigkeitsanspruch |
| Deep Divide-and-Reduce / allgemeinere Zerlegung | Bestehende Kompositionen und rekursive Vorschläge decken einzelne Strukturmechanismen ab | Vollständige Divide-and-Reduce-Pipeline mit überlappenden Variablen und die im Audit nicht vollständig verfügbare Revisionsfassung wurden nicht portiert | Als fehlendes Verfahren benennen; kein Ersatz durch bloße Mehrzeit |
| MOSAIC-SR | Typisierte Skizzen können durch die gemeinsame Schnittstelle angepasst werden; lokale deterministische Strukturvariation existiert | Keine ausgeführte Transformer-Skizzenmenge samt skalenbewusster Reparaturpipeline und Trainingsprüfung | Integration vorbereitet, vollständiger Nutzen `NOT_EVALUATED` |
| GenSR | Gemeinsame Kandidatenaufnahme und numerische Konstantenanpassung | Kein konditionaler Variationsautoencoder, kein getesteter latenter Ausdrucksraum und keine vollständige CMA-ES-Pipeline mit eingefrorenen Gewichten | Eigenständiger Modell-/Ressourcenvergleich erforderlich |
| Deliberate Evolution | Getrennte Vorschläge, fitting-only Rückmeldung, Diagnostik und begrenzte Aktionsstatistiken | Kein vollständiger LLM-gesteuerter Suchablauf, keine fremde Benchmarkreproduktion; v3 zeigt keinen zusätzlichen Transfergewinn | Teilmechanismen vorhanden; keine Überlegenheitsbehauptung |
| Bayesian Program Learning / ReGAL | Begrenzte wiederverwendbare Teilbäume mit Quellprovenienz und persistentem Gedächtnis | Keine vollständige bayessche Inferenz, Decompilation oder Refactoring-Lernpipeline der Referenzsysteme | Engen Fragmentmechanismus erhalten; breite Generalisierung durch v3 nicht bestätigt |
| SimpliPy / Flash-ANSR | Bereits vorhandene Vereinfachungs-/Exaktheitsmechanismen können portable Formeln normalisieren | Kein vollständiger SimpliPy-Port, kein Flash-ANSR-Training, kein gemeinsames Profiling oder umfassende algebraische Trainings-/Test-Decontamination | Kein pauschaler Ersatz und kein übernommener Autoren-Speedup |
| Fourier Weak SINDy und datenabhängige Testfunktionen | Separater schwacher Dynamikkern und feste begrenzte Sinus-/Kosinusmodulationen; skalare schwache Modi in A geprüft | Keine automatische Multitaper-Spektralschätzung oder vollständige Fourier-Weak-SINDy-Pipeline; skalare Graphen ersetzen keine allgemeinen ODE-Bibliotheken | Vorhandenen optionalen Umfang dokumentieren; skalare Nullbefunde erhalten |
| WENDy / Errors-in-Variables und Mehrfachschießen | Separate volle linearisierte Zeilenkovarianz sowie generischer begrenzter Zustands-/Parameterfit | Kein identischer vollständiger Autorenworkflow; farbiges Sensorrauschen, geschätzte Varianzen und große öffentliche Messbänder nicht durch das synthetische Panel abgedeckt | Bereits separat optional; Kosten und Verluste maßgeblich |
| MoadeeB / Diofantos / SINDy für exakte Folgen | Modulare adaptive Front, mehrere exakt bestätigte Relationen und gemeinsame Fortsetzung | Kein vollständiger MoadeeB-Port und kein neues blindes TM-OEIS-Panel gegen alle drei Verfahren auf gleicher Maschine | Mathematische Teilfähigkeit vorhanden; Wettbewerb `NOT_EVALUATED` |
| Prior-Guided Symbolic Regression | Explizite Typ-, Definitionsbereichs-, Dimensionszuordnungs- und Ressourcenverträge liefern begrenzte zulässige Voraussetzungen | Keine allgemeine Pipeline ausführbarer Fachprioren mit schrittweiser Gewichtung; Testformeln dürfen nicht als Vorwissen eingespeist werden | Nur tatsächlich deklarierte Voraussetzungen verwenden |
| PISR und SymFM | Generischer Anbieterpfad erlaubt spätere Integration | Im datierten Audit fehlten geprüfte Gewichte/Artefakte und geklärte Trainingsüberschneidungen; bei SymFM war die beschriebene Vortrainingsstufe laut Quelle noch nicht implementiert | Kein ausgeführter Vergleich; keine Gleichsetzung einer Beschreibung mit vorhandenem Modell |

Die übliche Aussage „alle Methoden abgedeckt“ wäre damit zu stark. Die
Implementierung deckt mehrere nützliche **Verträge und Teilmechanismen** ab.
Für vollständige neuronale oder fremde Suchpipelines fehlen konkret
ausgeführte Modelle, eingefrorene Trainings-/Testabgrenzungen, gemeinsame
Ressourcenrechnung und unabhängige Vergleichsfamilien. Keine dieser Lücken
wird durch Umbenennung eines bestehenden Bausteins geschlossen.

## Weitere diskutierte Quellen und Transfergrenzen

| Richtung aus den bisherigen Quellenprüfungen | Prüfung beziehungsweise vorhandener Teil | Entscheidung und Grenze |
| --- | --- | --- |
| AMS: Wurzeln gebrochener Ideale | Der [Audit](../frontier-2026-12-10.md#ams-mathematics-of-computation) identifiziert einen anderen algebraischen Datentyp ohne konkreten damaligen Discovery-Verbraucher | Zurückgestellt bis zu einem passenden Eingabevertrag und Verbraucher; keine behauptete Verbesserung der Formelsuche |
| AMS: SoS-Transportdichten | Als Ansatz für Unsicherheit/Versuchsplanung eingeordnet | Kein implementierter Kandidatenqualitätsgewinn; neue Dichteschätzung behebt keine nachgewiesene fehlende Modellklasse allein |
| AMS: Tree-Tensor-Network-Approximation | Möglicher kompakter Raum für viele Variablen | Kein vollständiger Anbieter oder Leistungsversuch; Approximation bleibt von symbolischer Wiederentdeckung verschieden |
| AMS: interpolatorische dynamische Low-Rank-Verfahren / DEIM | Mögliche Kostenreduktion für große Matrix-/PDE-Dynamik | Erst nach Nachweis eines dominierenden hochdimensionalen Kostenanteils; kein Ersatz für fehlende Skalarstrukturen |
| AMS: algebraische Potenzreihen modulo Primzahlpotenzen | Die [begrenzte expandierte Cartier-Konstruktion](https://github.com/carstenartur/Regelsuche/blob/feature/joint-exact-relations-20261210/docs/research/joint-exact-relations/README.md) ist separat implementiert und geprüft | Kompakte Basis-p/Q-Darstellung, stärkere asymptotische Zustandsgrenzen und automatische Polynomfindung fehlen |
| OpenAI Math: endliche exakte Zertifikate und Suchbausteine | Der [eigene Transferaudit](../openai-math-transfer-audit.md) dokumentiert modulare Kerne, Positivitätsprüfer, endliche Beweis-/Matching-Verträge, rationale Identitäten, LP-Belege und begrenzte Sucherweiterungen | Vorhandene begrenzte mathematische Fähigkeiten; kein pauschaler Port aller Manuskripte oder ihrer asymptotischen Hauptbehauptungen |
| OpenAI Math: stark polynomiales LP, universelle Trefferlisten, deterministische große Primkörperfaktorisierung, Tensor-/FFT-Exponenten | Im Audit werden Voraussetzungen, Kosten und fehlender Unterbau getrennt aufgeführt. Spätere endliche Simplex-, BigInteger-Faktorisierungs- und Reparatursuchen haben eigene Verträge | Standard-Simplex ist kein stark polynomialer Quellenalgorithmus; begrenzte/randomisierte Faktorisierung ist kein deterministischer Bitkomplexitätsbeweis; endliche Reparaturpläne sind kein allgemeiner praktischer Multiplikationsvorsprung |
| DLMF | Versionierte Referenz für Identitäten, Rekurrenzen und Definitionsbereiche im [Quellenbericht](../frontier-2026-12-10.md) | Keine neue Suche allein aus einer Referenzaktualisierung |
| OEIS | Quelle für Hypothesen und spätere Prüfung; getrennte exakte Folgebausteine vorhanden | Gelesene Definitionen werden keine neuen blinden Testfälle; keine ID-spezifische Routingregel. Größerer fairer externer Vergleich bleibt eigenständig |
| Ramanujan Machine, konservative Matrixfelder, Ore-Algebren, Euler2AI, ASyMOB | Im Quellenbericht als Quellen weiterer übertragbarer Algebra und Robustheitsprüfungen eingeordnet | Kein vollständiger Import oder neu ausgeführter Challengevergleich; bekannte veröffentlichte Lösungen sind keine ungesehenen Siege |
| Erdős-Katalog / Minimum-Overlap, freie Unterräume, FFT-Gradienten, exakte Massenprojektion | Der Quellenbericht benennt stärkere externe Schranken und einen noch ausstehenden Vergleich der nächsten Varianten | In dieser Studie nicht ausgeführt; ein kleinerer Gleitkommawert ersetzt keinen exakten unabhängig geprüften Rekordzeugen |

## Was eine spätere Erweiterung nachweisen müsste

Eine weitere Übernahme braucht einen ausdrücklich begrenzten Eingabevertrag,
eine eingefrorene Methode und neue deklarierte Familien. Bereits gelesene
Fehler können Entwicklung lenken, werden dadurch aber nicht zu unberührter
Bestätigung. Neue Auswahl- oder Lernregeln benötigen eigene Bestätigungen;
der Oracle ist ausschließlich Diagnose.

Für multivariate Integration müssten die „Konstanten“ als Funktionen der
übrigen Variablen behandelt werden. Für dynamische Gesetze braucht es
getrennte Trajektorien, Anfangsbedingungen, Randterme und einen expliziten
Zustandsvertrag. Keine dieser Aufgaben wird stillschweigend als einzelner
skalarer Graph behandelt. Externe Modelle benötigen reale Konfiguration,
vollständige Modell-/Datenprovenienz und zusätzlich CPU-/GPU-, Start- und
gegebenenfalls Tokenkosten. Ein gleicher AST-Deckel allein macht solche
Systeme nicht kostengleich.

Die jetzige Übernahme bleibt deshalb bewusst bedingt: mathematisch nützliche
begrenzte Primitive, ein enger optionaler Log-Integralweg und faire
Reservierungen. Unveränderte Defaults, erhaltene Fehlversuche und präzise
fehlende Umfänge gehören zur Entscheidung, nicht zu nachträglichen Ausnahmen.
