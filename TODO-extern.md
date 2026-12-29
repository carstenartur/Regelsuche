# TODO: Aufgaben mit externer Mitwirkung

Diese Liste enthält offene Arbeit, die eine Person, einen unabhängigen Dritten, geschützte Daten oder eine Betriebsfreigabe braucht. Die verlinkten Issues verfolgen die separat ausführbare Technik. Ein geschlossenes Issue, eine Testinstallation oder eine erfolgreiche CI bedeutet **nicht**, dass eine hier aufgeführte Studie, Veröffentlichung oder Begutachtung stattgefunden hat.

Ist ein Beitrag verfügbar, im zugehörigen Eintrag den freigegebenen Beleg oder die öffentliche Referenz ergänzen und den nächsten ausführbaren Schritt verknüpfen. Keine Kontaktdaten, Schlüssel, unveröffentlichten Kandidaten, Gutachten oder versiegelten Testdaten in öffentliche Issues oder dieses Dokument kopieren.

## Aktuelle Hauptzweigbasis vor dem Merge erzwingen

**Stand 22.11.2026:** Das aktive [Mainprotection-Regelwerk](https://github.com/carstenartur/Regelsuche/rules/18191159) verlangt `Checkout-local ciCheck`, hat aber `strict_required_status_checks_policy=false`. Der gewünschte [Repository-Vertrag](../config/github-merge-governance-policy.json) verlangt bereits `strictUpToDate=true`. Daher kann ein grüner PR noch auf einer überholten Hauptzweigbasis beruhen.

- [ ] Ein Repository-Administrator aktiviert beim bestehenden Pflichtcheck **Require branches to be up to date before merging**. Der verbundene GitHub-Zugang kann das Regelwerk lesen, bietet hier aber keine Administrationsaktion zum Ändern an.

Bis dahin Änderungen einzeln gegen die aktuelle Hauptzweigbasis integrieren, den kombinierten Stand vollständig prüfen und unmittelbar vor dem regulären Merge beide Referenzen erneut abgleichen. Die Kopf-SHA-Sicherung eines PR-Merges allein sperrt die Hauptzweigreferenz nicht. Keine Schutzregel umgehen.

**Ergänzung vom 14.12.2026 — wirksame Merge-Regeln und Bypass-Berechtigung.** Herkunft: [#749, administrativer Befund](https://github.com/carstenartur/Regelsuche/issues/749#issuecomment-7711408615). Bei den damals blockierten PRs #1725 und #1726 waren jeweils 21 Checks erfolgreich, drei vorgesehen übersprungen und keine Reviewthreads offen. Der lesbare Ruleset meldete null erforderliche Zustimmungen und `current_user_can_bypass=always`; die separate Branch-Protection-Abfrage lieferte HTTP 403. Die tatsächliche Sperrursache konnte deshalb nicht eindeutig bestimmt werden. Der versionierte Vertrag verlangt `currentUserCanBypass=never`, keine routinemäßigen Bypass-Akteure und null erforderliche Zustimmungen. Die später erfolgten Merges sind kein Nachweis einer Änderung dieser Regeln ([Integrationsbefund](https://github.com/carstenartur/Regelsuche/issues/749#issuecomment-7714820610)).

- [ ] Ein berechtigter Repository-Administrator gleicht die effektiv auf `main` wirkenden Rulesets **und** klassischen Branch-Protection-Regeln mit dem versionierten Vertrag ab, einschließlich der Quelle des Pflichtchecks, der Aktualität der Basis, der Reviewthread-Auflösung und etwaiger zusätzlicher Merge-Sperren. Die blockierten historischen PRs nicht allein anhand fehlender Reviews erklären.
- [ ] Die routinemäßige Bypass-Berechtigung des für die Integration verwendeten Zugangs entsprechend dem bestehenden Vertrag entfernen bzw. einen regulären Zugang ohne Bypass bereitstellen; den gewünschten Pflichtcheck nicht abschwächen. Eine gegebenenfalls abweichende Governance-Entscheidung muss der zuständige Administrator ausdrücklich treffen und separat dokumentieren.
- [ ] Einen bereinigten, nicht vertraulichen Ist-Abgleich der effektiven Regeln gegen den versionierten Vertrag dokumentieren. Keine Zugangsdaten, Berechtigungstoken oder privaten Auditprotokolle ablegen. Bis zur Klärung bei unbekannter Sperre keinen Merge mit möglichem Bypass ausführen.

**Konkretisierung vom 15.12.2026 — separate GitHub-Qualitäts- und Abdeckungsregeln.** Herkunft: [#749, Plattformdiagnose](https://github.com/carstenartur/Regelsuche/issues/749#issuecomment-7719290896). Das aktive Regelwerk enthält `code_quality` (Schweregrad `errors`) und `code_coverage` (mindestens 80 %, höchstens 1 Prozentpunkt Rückgang). Der auf `main@ed1d9400` geltende [Coverage-Vertragstest](https://github.com/carstenartur/Regelsuche/blob/ed1d94006a63606ae36605faa42e9b3779d5116f/regelsuche-quality/src/test/java/de/regelsuche/quality/coverage/CoveragePagesContractTest.java) untersagt dagegen den mit [#1089](https://github.com/carstenartur/Regelsuche/pull/1089) entfernten nativen Uploadpfad und `code-quality: write`. Die erfolgreiche projektinterne JaCoCo-Abdeckung (87,48 % im [Main-Lauf 49393541121](https://github.com/carstenartur/Regelsuche/actions/runs/49393541121)) sowie CodeQL-Sicherheitschecks sind keine Nachweise für den Eingang und die Auswertung dieser separaten Plattformberichte. Die drei PRs [#1730](https://github.com/carstenartur/Regelsuche/pull/1730), [#1731](https://github.com/carstenartur/Regelsuche/pull/1731) und [#1732](https://github.com/carstenartur/Regelsuche/pull/1732) meldeten trotz konfliktfreier Bäume `blocked`; die genaue Regelauswertung ist nicht zugänglich. Das ist eine begründete Hypothese, keine bestätigte Sperrursache.

- [ ] Der Repository-Administrator prüft zunächst bei #1730 die konkrete Merge-Regelauswertung, die Verfügbarkeit/Konfiguration der separaten GitHub Code Quality-Analyse und die tatsächlich von GitHub empfangenen Abdeckungsberichte. Er entscheidet ausdrücklich, wie die Plattformregeln mit dem versionierten, checkout-eigenen Qualitätsvertrag vereinbart werden. Keine automatische Wiedereinführung eines externen Uploads, keine Änderung von Abonnements, keine Absenkung von Prüfgrenzen und kein Bypass. Die Entscheidung und ein nicht vertraulicher Nachweis der wirksamen Regeln sind vor der regulären Integration zu dokumentieren. Eine daraus gegebenenfalls erforderliche technische Anpassung wird anschließend in #749 verfolgt.

## Freigabe von Software-Releases und Maven Central

**Herkunft:** [#749](https://github.com/carstenartur/Regelsuche/issues/749) (Maven-/Build-Vertrag), [#1020](https://github.com/carstenartur/Regelsuche/issues/1020) (Release-/Public-Evidence-Komposition); technischer SDK-Publishing-Pfad: [PR #1290](https://github.com/carstenartur/Regelsuche/pull/1290).

- [ ] Die berechtigten Projektverantwortlichen entscheiden ausdrücklich, **ob und welche konkrete Version/Revision** mit welchen öffentlichen Artefakten, Abhängigkeiten, Metadaten und Quellen veröffentlicht werden darf. Auch Maven-Central-Uploads, ein Git-Tag und ein GitHub Release sind eigenständige Veröffentlichungsaktionen.
- [ ] Vor einer tatsächlichen Veröffentlichung die Berechtigung für Namespace, Signaturschlüssel, Quellen- und Lizenzweitergabe sowie die vorgesehenen externen Empfänger und Sichtbarkeit klären und dokumentieren; keine Schlüssel oder nicht freigegebenen Artefakte in diesem Repository hinterlegen.
- [ ] Erst nach dieser Entscheidung den konkreten Freigabeauftrag getrennt vom technischen CI-/Build-Nachweis erteilen. Ein grüner Maven-/Gradle-Job, eine bestandene Dry-Run-Verifikation oder ein vorhandener Veröffentlichungsworkflow sind **keine** Freigabe und dürfen nicht als automatische Veröffentlichungserlaubnis interpretiert werden.

**Technik bleibt in den Issues:** reproduzierbarer Maven-only-Build, Signatur-/Artefaktprüfung, negative Tests, Quellen- und Metadatenbindung sowie lokal zurückgehaltene Bundles sind ohne Veröffentlichung umsetzbar. Diese TODO-Liste autorisiert weder eine Ausführung des Release-Workflows noch eine Veröffentlichung.

## SDK-Erprobung

**Herkunft:** [#904](https://github.com/carstenartur/Regelsuche/issues/904) · [Versuchsablauf und Aufgaben](java-sdk-human-dx.md).

- [ ] Zwei bis drei unabhängige Personen aus der Zielgruppe bearbeiten die Aufgaben mit JDK 25, dem veröffentlichten SDK und dem Quickstart auf einer frischen Umgebung. Hilfe, Wartezeiten, Fehler und Abbrüche nach dem Protokoll erfassen.
- [ ] Anonymisiert festhalten, ob die Teilnehmenden das erste Ergebnis selbst reproduzieren und den Unterschied zwischen einem verifizierten Rechenschritt und einer unbelegten Aussage erklären konnten. Auch erfolglose Sitzungen aufnehmen.

**Stand:** Technischer Bezug und isolierte Consumer-Builds sind nachgewiesen. Es liegen keine Nutzerdaten vor, aus denen sich eine Bearbeitungszeit oder studentische Bedienbarkeit ableiten lässt.

## Flagship-Studie

**Herkunft:** [#533](https://github.com/carstenartur/Regelsuche/issues/533) (Vorabfestlegung) und [#220](https://github.com/carstenartur/Regelsuche/issues/220) (Ausführung) · [geschützte Vorbereitung](evolution-rewrite-program-flagship-freeze-execution.md) · [einmaliger Abschlusstest](evolution-final-test-once.md).

- [ ] Die wissenschaftlich Verantwortlichen wählen die Fragestellung vor der Auswertung: weniger Sucharbeit oder Entdeckung geeigneter Darstellungen. Sie prüfen die konkreten Schwellen für einen positiven oder negativen Befund, Fall- und Familienauswahl, Kontrollen, Ressourcen und zugelassene Implementierungsrevisionen, ohne die Ergebnisse zu kennen.
- [ ] Eine vertrauenswürdige Stelle verwahrt die echten, disjunkten VALIDATION- und FINAL-Testdaten außerhalb des öffentlichen Repositories. Vor jedem ausgewerteten Lauf müssen die geprüften Bindungen und ein echter `FROZEN_NOT_RUN`-Beleg vorliegen. Öffentliche TRAIN-Daten, der Showcase und synthetische Testdaten sind kein Ersatz.
- [ ] Erst nach Freigabe des passenden Studienstands: TRAIN ausführen, allein mit VALIDATION zwischen Alternativen wählen und die Auswahl einfrieren. Die verwahrende Stelle gibt den gebundenen FINAL-Versuch einmal frei. Reservierung vor Einsicht; auch ein Abbruch zählt. Alle Fälle und Gründe erhalten, Kontrollen und nachgelagerte Prüfungen getrennt ausweisen. Reproduktion aus den archivierten Belegen; den FINAL-Versuch dafür nicht erneut verbrauchen.

**Bis dahin:** Die öffentliche Integrationsarbeit am Freeze-Vertrag bleibt in #533, die öffentlichen Vergleichsverfahren in [#235](https://github.com/carstenartur/Regelsuche/issues/235). Ein positiver wissenschaftlicher Befund ist keine Voraussetzung für die Archivierung. Eine künftige unabhängige historische Blindstudie zu [#874](https://github.com/carstenartur/Regelsuche/issues/874) braucht eigene, bisher unzugängliche Fälle; öffentliche zielverdeckte Entwicklungstests können vorher laufen.

## Blinde Fachgutachten

**Herkunft:** [#389](https://github.com/carstenartur/Regelsuche/issues/389) · [Studienprotokoll](independent-interestingness-review.md) · [Prüfpakete](blinded-interestingness-review-packets.md).

- [ ] Studienleitung und Datenschutzverantwortliche bestätigen Einwilligung, Rollen, Interessenkonflikte, Aufbewahrung, Widerruf und Incident-Verfahren. Eine benannte Stelle verwahrt Identitäten, geheimes Salt und die private Zuordnung.
- [ ] Geeignete unabhängige Fachleute gewinnen, qualifizieren, Interessenkonflikte prüfen und einen getrennten Pilot durchführen. Pro gezähltem Kandidaten mindestens zwei blinde unabhängige Bewertungen einholen, oder die höhere vorab festgelegte Mindestzahl. Enthaltungen, ausgeschlossene und fehlende Urteile bleiben sichtbar.
- [ ] Den vollständigen gezählten Bestand vor der Auswertung einfrieren. Unberührte TEST-Bewertungen erst nach der Kalibrierung auswerten. Eine getrennte Auditrolle prüft Zuordnung, Unabhängigkeit, Auswahl und Auswertung.

Die Erfassungssoftware und ihre Negativtests bleiben in #389. Ein Testdatensatz oder ein KI-Urteil zählt nicht als Gutachten.

## Mathematische Neuheit

**Herkunft:** [#391](https://github.com/carstenartur/Regelsuche/issues/391), vorbereitet unter anderem durch [#750](https://github.com/carstenartur/Regelsuche/issues/750) · [Literaturdossiers](literature-references.md).

- [ ] Einen geeigneten, bereits eingefrorenen Kandidaten zur tatsächlichen externen Prüfung freigeben. Umfang der Offenlegung und zulässigen Quellenzugriff vorher bestimmen. Bis dahin private Dossiers behalten; keine automatische Übermittlung.
- [ ] Qualifizierte unabhängige Fachleute beurteilen die einschlägigen Quellen, äquivalente Formulierungen, Annahmen und offenen Treffer. Für `EXTERNALLY_NOVEL_CONFIRMED` sind die vollständigen Protokollbedingungen und mindestens zwei unabhängige qualifizierte Zustimmungen erforderlich. Bekannter Stand, ungeklärte Treffer und fehlender Zugang sind zulässige Ergebnisse.

Ein dokumentierter Suchlauf ohne Treffer belegt nur die durchsuchten Quellen. Quellkatalog, Suchprotokoll und technische Entscheidungsprüfungen bleiben in #391.

## Manuskript und Archiv

**Herkunft:** [#388](https://github.com/carstenartur/Regelsuche/issues/388) · [Manuskript](../paper/manuscript.md) · [Reproduktion](paper-foundation-verification.md).

- [ ] Die tatsächlichen Autorinnen und Autoren bestätigen Beiträge, Interessen, Offenlegung der eingesetzten Werkzeuge und die für diese Fassung erforderlichen Rechte. Technisch belegbare Provenienz und reproduzierbare Tabellen werden bereits im Issue erarbeitet.
- [ ] Die Verantwortlichen geben die konkrete Manuskript- und Evidenzrevision frei, hinterlegen das unveränderliche Paket und prüfen den DOI für genau dieses Paket. Der bestehende Software-DOI ersetzt diese Hinterlegung nicht.

Ein Methodenbericht mit begrenzten Aussagen kann ohne externe Neuheitsbestätigung oder positive Flagship-Ergebnisse erstellt werden.

## Öffentlicher Plugin-Katalog

**Herkunft:** [#104](https://github.com/carstenartur/Regelsuche/issues/104) · [Publishing und Governance](plugin-publishing-governance.md).

- [ ] Betreiber benennen und produktiven Endpunkt, Infrastruktur, Rollen für Publisher, Kuration und Vertrauensanker sowie Verwahrung und Wiederherstellung von Schlüsseln und Checkpoints festlegen.
- [ ] Betrieb, Backup-Wiederherstellung, Sperrung und Incident-Verfahren unter den tatsächlichen Zuständigkeiten abnehmen. Die berechtigten Herausgeber entscheiden über die Veröffentlichung echter Pakete. Unabhängige Community-Nutzung erst mit entsprechenden Belegen ausweisen.

Die [technische Testinstallation](plugin-distribution-client.md#verification-of-the-test-installation)
beschreibt den reproduzierbaren Testkatalog, die Herkunftsprüfung und den
Installationsablauf. Die [SDK-Qualifikation](released-sdk-maven-qualification.md)
dokumentiert die eigenständig baubaren Beispiele.

## Geschützte Qualifikation und prospektive Repräsentationsstudien

**Herkunft:** [#748](https://github.com/carstenartur/Regelsuche/issues/748) (Polynomtheorie), [#750](https://github.com/carstenartur/Regelsuche/issues/750) (Repräsentationen), [#874](https://github.com/carstenartur/Regelsuche/issues/874) (gelernte Beweispläne). Die technische Studie und ihre Freigabe sind getrennte Vorgänge; die öffentlichen Entwicklungskontrollen aus diesen Issues ersetzen keine unabhängig verwahrten Testdaten.

- [ ] Für eine tatsächlich geschützte oder versiegelte Qualifikation eine berechtigte Verwahrstelle, die Zugriffsrechte und die Freigabe der **konkreten** Datensatz-/Protokollrevision klären. Für #748 gilt dies insbesondere für die 600-Zeilen-Qualifikation. Vor vollständigem, überprüftem Kandidaten-Freeze keine Einsicht in die geschützten Ergebnisse; Hash, Länge und Pfad allein erlauben noch keinen Zugriff.
- [ ] Für eine prospektive unabhängige Evaluation in #750 beziehungsweise einen historischen Blind-/Transfervergleich in #874 durch eine unabhängige zuständige Stelle wirklich disjunkte Fälle und Familien auswählen, verwahren und erst nach dem gebundenen Freeze freigeben. Die bereits öffentlich bekannten Pilot-, Cassini- und Brahmagupta-Fälle gelten nicht als unabhängige Blindstichprobe.
- [ ] Nach einer ausdrücklich erteilten Freigabe den zugelassenen einmaligen Versuch samt Abbrüchen, Negativbefunden und vollständigen Arbeitszählern unabhängig auditieren lassen. Ohne diese externe Autorität dürfen keine Aussagen über unabhängigen Studienerfolg oder allgemeine Überlegenheit getroffen werden.

**Technik bleibt in den Issues:** Quellen-/Laufzeitfixierung, vollständige öffentliche Kandidaten-Freeze-Belege, fail-closed Freigabegrenzen, synthetische Negativtests, Reproduktionswerkzeuge und öffentliche, zielverdeckte Entwicklungskontrollen können ohne Zugriff auf geschützte Daten umgesetzt und qualifiziert werden. Diese Liste gibt keine Veröffentlichung, Datenöffnung oder Studienausführung frei.

## Veröffentlichte Metadaten und KI-Herkunft

**Herkunft:** [#1746](https://github.com/carstenartur/Regelsuche/issues/1746).

- [ ] Der berechtigte Inhaber entscheidet über datierte Korrekturen oder
  Addenda zu bereits veröffentlichten Zenodo-Einträgen, DOI-Metadaten und
  archivierten Fassungen; er prüft die Rechte und bestätigt die konkrete
  Änderung. Keine historische Datei überschreiben und keine Änderung oder
  externe Veröffentlichung als erfolgt melden, solange der Nachweis fehlt.

Der lesende Herkunfts- und Metadatenabgleich sowie die technische
Vorbereitung nachvollziehbarer Korrekturvorschläge bleiben in #1746.

**Ergänzung vom 22.12.2026 — bereits veröffentlichte GitHub-Releasebeschreibungen.** Herkunft: [#1746](https://github.com/carstenartur/Regelsuche/issues/1746), [datierte Release-Inventur](research/release-ai-provenance-20261222.md).

- [ ] Der berechtigte Repository-Inhaber entscheidet über einen datierten KI-Herkunftshinweis für die acht geprüften Releasebeschreibungen von v0.3.0 bis v0.5.5 ohne gefundenen ausdrücklichen KI-Hinweis. Der Vorschlag ist in der Inventur vorbereitet. Historische Tags, Releasebeschreibungen, Assets, Prüfsummen und externe Metadaten bis zur ausdrücklichen Freigabe unverändert lassen. Keine vollständige Einzelzuordnung oder unabhängige Begutachtung unterstellen.

**Ergänzung vom 23.12.2026 — bereits veröffentlichte Beschreibungen der zitierten Schwesterprojekte.** Herkunft: [#1746](https://github.com/carstenartur/Regelsuche/issues/1746), [datierte Quelleninventur](research/cross-project-ai-provenance-20261221.md#follow-up-2026-12-23--release-ancestry).

- [ ] Die jeweils berechtigten Repository-Inhaber entscheiden über datierte Offenlegungskorrekturen für Sandbox v1.3.12, Fresnel 0.1.9 und Audio Analyzer v0.1.0 sowie gegebenenfalls deren bereits veröffentlichte DOI-Metadaten. Die Inventur belegt historische Copilot-Beiträge und Tag-Abstammung, keine vollständige Einzelzuordnung. Historische Veröffentlichungen unverändert lassen. Technische README-/Policy-Korrekturen und Regressionsprüfungen bleiben davon getrennt.

**Ergänzung vom 28.12.2026 — Zenodo-Richtlinie.** Herkunft: [#1746](https://github.com/carstenartur/Regelsuche/issues/1746), [Zenodo-Richtlinie vom 17.12.2026](https://support.zenodo.org/help/en-gb/13-policies/227).

- [ ] Der berechtigte Inhaber prüft vor jeder externen Korrektur oder künftigen Einreichung die konkrete menschliche Forschungsgrundlage, die belegbaren KI-Werkzeuge und betroffenen Arbeitsteile sowie die Verantwortung für Inhalt und Ergebnisse. Automatisierte Verifikation und Projektverantwortung ersetzen diese Prüfung nicht. Eine vorbereitete Offenlegung in der Quellvorlage ist kein Nachweis der Konformität bereits veröffentlichter Datensätze. Keine Einreichung oder externe Änderung ohne ausdrückliche Entscheidung.

**Ergänzung vom 28.12.2026 — endliche Siebe und zulässige Tupeldurchmesser.** Herkunft: [#391](https://github.com/carstenartur/Regelsuche/issues/391) (mathematische Neuheit), [#1746](https://github.com/carstenartur/Regelsuche/issues/1746) (Herkunft), [#1819](https://github.com/carstenartur/Regelsuche/pull/1819), [Forschungsnotizen und Belege](forschungsnotizen/endliche-siebe/README.md).

- [ ] Qualifizierte unabhängige Fachleute prüfen die drei konkreten Arbeiten, ihre historischen Eingangsannahmen, die begrenzten Optimalitätsaussagen und die Literaturpriorität. Die vorhandenen Lean-Formalisierungen und automatisierten Replays sind technische Verifikation, keine unabhängigen Gutachten. Die Verantwortlichen entscheiden gesondert über eine externe Einreichung und die dafür erforderlichen Rechte und Herkunftsnachweise. Bis dahin keine Begutachtung, Priorität oder externe Publikationsfreigabe behaupten.
