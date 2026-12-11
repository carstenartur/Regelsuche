# Veröffentlichung und Integrationsstand

Aufgezeichneter Stand: **10. Dezember 2026, 22:56 Uhr Europe/Berlin**.
Die Umsetzung und die unabhängigen lokalen Reviews sind abgeschlossen.
Die folgenden Pull Requests sind veröffentlicht; sie sind zu diesem
Zeitpunkt offen, konfliktfrei und noch nicht gemergt. Ihre späteren
GitHub-Zustände können sich ändern.

| PR | Inhalt | Zielbranch | Gehosteter Prüfstand bei Veröffentlichung |
| --- | --- | --- | --- |
| [#1638](https://github.com/carstenartur/Regelsuche/pull/1638) | Optionale feste FAIR-Reservierungen, Regressionstests und vollständige Budget-/Auswahlstudie | `main` | [CI-Lauf](https://github.com/carstenartur/Regelsuche/actions/runs/48656734818) in der Warteschlange |
| [#1639](https://github.com/carstenartur/Regelsuche/pull/1639) | Begrenzte Stammfunktionen, Log-Integral-Anbieter, Graphvertrag und zentrales SDK | Branch von #1638 | Kein `pull_request`-CI-Lauf für diesen Feature-Zielbranch |
| [#1640](https://github.com/carstenartur/Regelsuche/pull/1640) | Optionales Forschungsprofil, vollständige Kalkülbelege, Methodenabdeckung und unabhängige Reviews | Branch von #1639 | Kein `pull_request`-CI-Lauf für diesen Feature-Zielbranch |
| [#1641](https://github.com/carstenartur/Regelsuche/pull/1641) | Unabhängige Transfer-v3-Bestätigung mit negativem Ergebnis; keine Produktionslernänderung | Branch von [#1632](https://github.com/carstenartur/Regelsuche/pull/1632) | Kein `pull_request`-CI-Lauf für diesen Feature-Zielbranch |

Die vorhandene [CI-Konfiguration](../../../.github/workflows/gradle.yml)
führt Pull-Request-Prüfungen nur für `main`, `codex/learned-*` und
`codex/typed-*` als Zielbranch aus. Deshalb bedeutet ein fehlender Lauf bei
den gestapelten PRs keinen bestandenen Lauf. Nach dem Merge des jeweiligen
Eltern-PRs muss der Folge-PR auf `main` umgestellt und dort regulär geprüft
werden. Für #1641 gilt dies nach seinem getrennten Eltern-PR #1632.
Keine Schutzregel oder Prüfschwelle wurde geändert oder umgangen.

## Geprüfte Quellen und Veröffentlichung

Der [Abschlussreview](REVIEW.md) und der zusätzliche
[Produkt-/Numerikreview](ADOPTION_REVIEW.md) bewerten den Code als technisch
bereit für diese getrennte Veröffentlichung. Beide haben **PASS / APPROVED**
und keine offenen Befunde. Der Abschlussreview prüft außerdem alle 28
geänderten Java-Dateien gegen das Qualifikationsmanifest, die
Produktaufteilung und die vollständigen Studienarchive.

Alle vier anfänglich veröffentlichten Git-Bäume wurden nach der
Veröffentlichung wieder von GitHub gelesen und stimmen exakt mit den
lokalen geprüften Zusammenstellungen überein. Die
[Veröffentlichungsquittung](publication-verification.json) enthält die
Commit-/Baumkennungen, PR-Ziele, den beobachteten Konfliktzustand und
Workflowstatus. Nach dieser Quittung ergänzt #1640 nur die Reviewberichte
und den tatsächlichen Veröffentlichungsstand; ausführbare Quellen,
Protokolle und Messdaten bleiben unverändert.

Die lokalen Ausführungs- und Review-Commitkennungen in den Berichten sind
Provenienz der jeweiligen Messung. Die GitHub-Veröffentlichung besitzt
eigene Commitkennungen. Reproduzierbarkeit beruht auf den veröffentlichten
Quellen, exakten Baumvergleichen und archivierten Datei-Prüfsummen; eine
Identität unterschiedlicher Commitobjekte wird nicht behauptet.

## Was noch aussteht

Die normalen gehosteten Pflichtprüfungen, nötige externe Reviewfreigaben,
das Umstellen der gestapelten PRs und die Merges sind gesonderte Schritte.
Die 90 bestandenen gezielten Tests, 1.492 gemessenen Suchläufe einschließlich
der Wiederholungen, elf echten Produkt-JARs und der native Hotspot-Untercheck
ersetzen diese GitHub-Gates nicht. Eine neue Wettbewerbsplatzierung oder
allgemeine Überlegenheit wird aus ihnen ebenfalls nicht abgeleitet.
