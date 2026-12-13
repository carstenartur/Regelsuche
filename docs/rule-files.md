# Regeldateien

Regeldateien deklarieren Umformungen, ausführbare Bedingungen und
Aktivierungsprofile in einer kleinen mathematischen DSL. Diese Referenz
beschreibt die Syntax und CLI des aktuellen Checkouts mit Java 25. Die
Lean-inspirierte Schreibweise wird von Java gelesen; eine Lean-Installation
ist zum Laden und Anwenden der Regeln nicht erforderlich.

## Typisierte reelle Regeln

```text
namespace Algebra
@[simp]
rule cancel_self (x : Real) (nonzero : x != 0) :
  x / x = 1
  direction: forward
  priority: 4
end Algebra
```

`x` ist ein expliziter Pattern-Parameter. `nonzero` benennt eine Hypothese,
die bei jeder Anwendung mit dem tatsächlich passenden Ausdruck instanziiert
wird. Für `2 / 2` wird die Bedingung exakt erfüllt; `0 / 0` wird abgewiesen.
Bei `a / a` bleiben die noch offenen Annahmen `a ∈ R` und `a != 0` an der
Transformation erhalten.

Parameter akzeptieren ausschließlich `Real` oder `ℝ`. Mehrere Namen dürfen
denselben Binder verwenden, etwa `(x y : Real)`. Alle Ausdrucksnamen einer
typisierten Regel müssen deklariert sein. Doppelte Parameter- oder
Hypothesennamen sind Fehler. `Nat`, `Int`, abhängige Typen und beliebige
Lean-Binder werden nicht als reelle Arithmetik umgedeutet.

Hypothesen unterstützen jeweils genau einen arithmetischen Vergleich:
`=`, `!=`/`≠`, `<`, `<=`/`≤`, `>` oder `>=`/`≥`. Ein Wertebereich erhält
getrennte benannte Grenzen:

```text
rule bounded_add_zero (x : ℝ) (lower : 0 ≤ x) (upper : x < 1 / 3) :
  x + 0 = x
```

Hier gehört `0` zum Bereich, `1 / 3` nicht. Literale und Brüche werden exakt
repräsentiert. Eine Kette wie `0 ≤ x < 1 / 3` in einem einzelnen Binder wird
abgewiesen. Die Bedingung beschränkt die Anwendbarkeit; die Gleichung selbst
bekommt dadurch keinen geprüften Beweisstatus.

## Identitäten, Attribute und Richtungen

`namespace Algebra` qualifiziert die enthaltenen IDs; die erste Regel heißt
`Algebra.cancel_self`. Verschachtelte Namespaces und punktgetrennte Namen sind
möglich. `end Algebra` oder `end` schließt den jeweiligen Scope. Importierte
Dateien behalten ihre eigenen Namespaces.

Die Attribute `@[simp]`, `@[expand]`, `@[factor]` und `@[search]` werden als
gewöhnliche Tags gespeichert. Eine Liste wie `@[simp, search]` ist möglich.
Sie wird mit dem Feld `tags` zusammengeführt und von Profilen ausgewertet.
Ein Attribut führt keine Lean-Taktik aus und verleiht keine Beweisautorität.
Unbekannte Attribute werden abgewiesen.

Die Gleichung und ihre Ausführungsrichtung sind getrennte Angaben:

| `direction` | Registrierte ID | Anwendung |
| --- | --- | --- |
| `forward` (Standard) | deklarierte ID | linke auf rechte Seite |
| `backward` | deklarierte ID | rechte auf linke Seite |
| `both` | ID mit `.forward` und `.backward` | zwei getrennte ausführbare Regeln |

Jede Richtung muss alle Parameter für Ziel und Bedingungen bereits aus ihrem
Quellpattern binden können. `cancel_self` kann deshalb nicht einfach mit
`direction: both` geladen werden: Aus dem Rückwärts-Quellterm `1` lässt sich
`x` für `x / x` und `x != 0` nicht bestimmen. Solche Richtungen sind explizite
Ladefehler. Profile und CLI-Befehle verwenden die vollständigen registrierten
IDs, gegebenenfalls einschließlich Richtungssuffix.

## Legacy-Blöcke und Felder

Die bisherigen Einträge bleiben lesbar:

- `rule <id>:`
- `macro <id>:`
- `profile <id>:`

```text
rule difference_of_squares:
  pattern: A^2 - B^2
  replace: (A - B) * (A + B)
  direction: forward
  priority: 5
  tags:
    - factorization
  explanation: "Erkennt die Differenz zweier Quadrate."
```

Ohne typisierte Binder dienen die Namen im Quellpattern weiterhin als
Pattern-Parameter. Das Ziel darf auch hier keine ungebundenen Parameter
einführen. `pattern` und `replace` sind die Legacy-Schreibweise der beiden
Gleichungsseiten; sie dürfen nicht zusätzlich zu einer Gleichung angegeben
werden.

| Regel-Feld | Bedeutung |
| --- | --- |
| `pattern`, `replace` | Quell- und Zielpattern im Legacy-Block |
| `direction` | `forward`, `backward` oder `both` |
| `priority` | Ganzzahl; höhere Werte werden als geringere geschätzte Suchkosten registriert |
| `tags` | geordnete Tags zur Auswahl und Dokumentation |
| `conditions` | unterstützte Bedingungen oder bekannte Legacy-Annotationen |
| `difficulty` | beschreibende Schwierigkeit; Standard `unspecified` |
| `explanation` | erläuternder Text |

Die Felder `proof`, `proof_status`, `verified` und `equivalence_preserving`
können keinen Beweisstatus setzen und werden abgewiesen.

## Ausführbare Bedingungen

`conditions` verwendet Listen der Form `<name>: <ausdruck>`. Die folgenden
Prädikate werden beim Laden in dieselben typisierten Annahmen übersetzt wie
die benannten Hypothesen:

| Name | Anforderung an den Ausdruck |
| --- | --- |
| `nonzero`, `non_zero` | von null verschieden |
| `positive` | strikt positiv |
| `nonnegative`, `non_negative` | größer oder gleich null |
| `real` | reell |
| `integer` | ganzzahlig |
| `natural` | ganzzahlig und größer oder gleich null |
| `rational` | rational |
| `invertible` | im unterstützten skalaren Kontext invertierbar |

```text
rule cancel_legacy:
  pattern: A / A
  replace: 1
  conditions:
    - A: expression
    - real: A
    - nonzero: A
```

Die bekannten Annotationen `A: expression` für einen tatsächlich vorhandenen
Quellparameter sowie `commutative_addition: true` und
`commutative_multiplication: true` beschreiben die bisherige skalare Grammatik.
Sie bleiben zulässig. Unbekannte oder nicht unterstützte Bedingungen führen
zu einem Fehler; sie werden nicht stillschweigend ignoriert.

Bei einer Anwendung gelten folgende Regeln:

- Ein zu einer exakten rationalen Zahl reduzierbares Prädikat wird entschieden.
  Eine falsche Bedingung verhindert die Anwendung; eine erfüllte Bedingung
  muss nicht als offene Annahme mitgeführt werden.
- Eine noch nicht entscheidbare symbolische Bedingung bleibt an der
  Transformation erhalten. Die Rechenweg-Ausgabe zeigt sie weiterhin an.
- Erforderliche Nichtnull-Bedingungen für Nenner in Quelle, Ziel und
  expliziten Bedingungen werden zusätzlich berücksichtigt. Konkrete
  Divisionen durch null in gebundenen Ausdrücken werden abgewiesen.

Das ist eine begrenzte exakte Prüfung, kein allgemeiner Domänenbeweiser.
`integer: x` und `natural: x` sind zusätzliche Prädikate über den reellen
Ausdruck. Sie ändern weder Division noch Subtraktion in ganzzahlige oder
natürliche Operatoren. Die Semantik ist ebenso wenig eine Zusage über
Java-Überläufe oder IEEE-754-Gleitkommarechnungen.

## Makros

Ein `macro` beschreibt weiterhin `input` und `output` sowie `priority`,
`tags`, `difficulty` und `explanation`. Deklarierte Makros werden mit dem
gleichen Regelcompiler in bedingte Umformungen übersetzt. Ihre ausführbare
ID lautet `macro.<deklarierte ID>`. Auch dieser Pfad berücksichtigt
Nennerbedingungen, behält offene Voraussetzungen und behandelt die
Deklaration als ungeprüft. `PluginRuntime.macroTransformations()` liefert
dafür `List<RewriteRule>`.

Typisierte Regelbinder und Gleichungsköpfe sind `rule` vorbehalten; die DSL
ist kein frei programmierbares Makrosystem.

## Lokale Dateiimporte

```text
import "lean-real/basic.regelsuche"
```

Ein Import steht auf einer eigenen Zeile. Der Pfad wird relativ zur
importierenden Datei aufgelöst. Die Regeln werden an der Importstelle in
Tiefensuche-Reihenfolge eingebunden; wiederholte und rautenförmige Importe
laden jede Datei einmal. Zyklen, doppelte Eintrags-IDs und fehlende Dateien
sind Fehler. Diagnosen behalten den ursprünglichen Dateipfad und die
Zeilennummer. Die Dateien werden als UTF-8 gelesen.

Das reale Elternverzeichnis der Einstiegsdatei begrenzt das Paket.
Unterdateien dürfen mit `../` in dieses Verzeichnis zurückwechseln, aber
nicht darüber hinaus. Absolute Pfade, Windows-Laufwerkspfade und Symlinks in
Importpfaden sind unzulässig; das schließt verlinkte Zwischenverzeichnisse
ein. Pfade verwenden `/`. Ein vom Nutzer gewählter Einstiegspfad wird zuerst
kanonisch aufgelöst. Es werden keine entfernten Dateien heruntergeladen.

| Paketgrenze | Maximum |
| --- | ---: |
| Quell-Ebenen einschließlich Einstiegsdatei | 32 |
| verschiedene Dateien | 256 |
| UTF-8-Bytes pro Datei | 1 MiB |
| UTF-8-Bytes im gesamten Paket | 8 MiB |

`RuleFileParser.parse(Path)` liefert die expandierten Einträge.
`RulePackage.sourceOf(entry)` bezeichnet ihre Herkunft;
`RulePackage.files()` enthält die vollständige Quelldateiliste einschließlich
Dateien, die selbst nur importieren. `RuleFileCompiler.compile(definition)`
übersetzt eine Regeldeklaration in ausführbare `RewriteRule`-Objekte und
prüft die Bedingungen und Bindungen je Richtung. Der Parser allein ersetzt
diese semantische Prüfung nicht.

Ein Paket wird vollständig geprüft, bevor Einträge registriert werden. Das
gilt auch für Kollisionen zwischen Richtungssuffixen, Makro-IDs und bereits
geladenen Profilen. Der Laufzeit-Fingerprint berücksichtigt alle importierten
Quellen. Der Verzeichniswächter beobachtet auch vorhandene und neu angelegte
Unterverzeichnisse, damit Änderungen an importierten Dateien ein erneutes
Laden auslösen.

## Aktivierungsprofile

Profile aktivieren oder deaktivieren Regeln, Transformationen und Makros anhand ihrer `tags`
und können einzelne Regel-/Makro-IDs explizit erlauben oder sperren.

```text
profile Algebra.examples:
  enable_tags:
    - example-lean-real
  disable_tags:
    - complex_analysis
  whitelist:
    - Algebra.cancel_self
    - Algebra.swap_addends.forward
  blacklist:
    - Algebra.swap_addends.backward
```

- `enable_tags`: Whitelist. Ist sie nicht leer, bleibt ein Eintrag nur aktiv, wenn er
  mindestens einen dieser Tags trägt.
- `disable_tags`: Blacklist. Ein Eintrag mit einem dieser Tags wird immer deaktiviert.
- `whitelist`/`enable_rules`: explizite IDs, die trotz Tag-Filter aktiv bleiben.
- `blacklist`/`disable_rules`: explizite IDs, die immer deaktiviert werden. Bei
  Konflikten mit `whitelist` gewinnt die Blacklist.

Ein Profil wird über `PluginRuntimeConfig#activeProfile` bzw. `rules list --profile <id>`
aktiviert. Geladene Profile lassen sich mit `rules profiles` anzeigen; `rules profiles
--profile <id>` markiert zusätzlich das aktive Profil.

Profilreferenzen werden nicht automatisch durch den umgebenden Namespace
qualifiziert. Verwende deshalb auch innerhalb eines Namespace die vollständige
ID, etwa `Algebra.cancel_self` oder `Algebra.swap_addends.forward`.

## Beispiel-Regelpakete

Das neue Paket [lean-real-rules.regelsuche](../examples/lean-real-rules.regelsuche)
importiert [lean-real/basic.regelsuche](../examples/lean-real/basic.regelsuche).
Es enthält die obigen Nichtnull- und Intervallbedingungen, eine Regel mit zwei
Richtungen und das Profil `Algebra.examples`. Kopiere beide Dateien unter
Erhalt ihrer relativen Verzeichnisse.

Daneben liegen in `examples/` Legacy-Pakete für Schulmathematik:

- `binomial-formulas.regelsuche` – binomische Formeln
- `factorization.regelsuche` – Ausklammern und Differenz zweier Quadrate
- `power-laws.regelsuche` – Potenzgesetze
- `trig-identities.regelsuche` – einfache trigonometrische Identitäten

Die bestehenden Schulmathematik-Pakete besitzen Aktivierungsprofile und
Ladetests in `RuleFileLoaderTest`.

## Import, Export und Debugging

- `rules validate <datei>` prüft Syntax, Imports und die ausführbaren Regelbedingungen.
- `rules import <datei-oder-verzeichnis> [--into <ziel>]` validiert die beteiligten Pakete vor dem Kopieren und übernimmt ihre vollständigen Quelldateien unter Erhalt der relativen Pfade (standardmäßig nach `rules/`).
- `rules export --profile <id> [--dir <rules>] [--out <ziel>]` schreibt die aktuell aktiven Regeln als `.regelsuche`-Datei heraus. Parameter, Hypothesen und Bedingungen bleiben erhalten.
- `rules debug <ausdruck> [--dir <rules>]` führt die pluginbewusste Regel-Engine im Debug-Modus aus und zeigt Regelversuche, erfolgreiche Anwendungen sowie Rejektionen durch Wachstums- oder Kandidatenlimits.
  Zusätzlich werden Laufzeitdiagnosen als Rejektionsgründe sichtbar: `DISABLED_BY_CONFIG`, `DISABLED_BY_PROFILE`, `CONDITION_FAILED` und `CYCLE_RISK` erscheinen mit Kontext in der Diagnose- und Attempt-Ausgabe.

Der CLI-Export schreibt bereits registrierte ausführbare Richtungen: Eine
`both`-Deklaration wird zu zwei Regeln mit ihren registrierten IDs und jeweils
`direction: forward`; eine ursprüngliche Rückwärtsrichtung enthält ihre
tatsächlich ausgeführte Quell- und Zielseite. Dadurch bleibt die Bedeutung
beim erneuten Laden erhalten. `RuleFileWriter.write(definition)` und
`writeRules(definitions)` bieten denselben verlustfreien Schreibvertrag für
Java-Aufrufer; sie erhalten die Richtung der übergebenen Definition.
Mehrzeilige Metadaten oder andere nicht verlustfrei darstellbare Werte werden
ausdrücklich abgewiesen. Ursprüngliche Einrückung und Zeilennummern sind kein
Bestandteil dieses Rundlaufs.

Auch direkt in Java registrierte `ConditionalPatternRewriteRule`-Instanzen
werden mit ihren tatsächlich ausführbaren Bedingungen exportiert. Dazu gehören
offene und geschlossene `RuleValueRange`-Grenzen sowie exakte Bruchgrenzen.
Der Export trägt keine Beweisautorität in die Datei: Beim erneuten Laden bleibt
die Regel eine ungeprüfte Deklaration. Ein Java-Muster, dessen Struktur sich
nicht verlustfrei in der Dateigrammatik ausdrücken lässt, führt zu einem
Fehler mit Regel-ID. Das betrifft beispielsweise feste Variablenliterale und
nicht endlich dezimal darstellbare Zahlenliterale im strukturellen Muster;
Brüche innerhalb von Bedingungen sind weiterhin zulässig. Eine solche Regel
wird nicht stillschweigend aus einer ansonsten erfolgreichen Exportdatei
weggelassen.

## Rechenwege ausführen

Mit einer CLI-Distribution aus dem aktuellen Checkout lässt sich das Beispiel
vom Repository-Stamm aus ausführen. `CLI` bezeichnet deren Startskript:

```bash
CLI=/absoluter/pfad/zur/aktuellen-distribution/bin/regelsuche
sh "$CLI" rules validate examples/lean-real-rules.regelsuche
sh "$CLI" rules calc '2/2 + 0' \
  --file examples/lean-real-rules.regelsuche \
  --steps Algebra.cancel_self,Algebra.remove_zero
sh "$CLI" rules calc 'x/x + 0' \
  --file examples/lean-real-rules.regelsuche \
  --steps Algebra.cancel_self,Algebra.remove_zero
```

Der konkrete Rechenweg lautet `2 / 2 + 0 → 1 + 0 → 1`; seine Bedingungen
werden erfüllt. Beim symbolischen Weg `x / x + 0 → 1 + 0 → 1` bleiben
`x ∈ R` und `x != 0` sichtbar. Die Ausgabe enthält die tatsächlichen
geordneten Ausdrücke, Regel-IDs, offenen Annahmen je Schritt und die am Ende
gesammelten Bedingungen. Sie kennzeichnet Deklarationen als ungeprüft.

`--steps` wählt ausschließlich registrierte Regeln aus der angegebenen Datei
und ihren Imports aus. Jeder Schritt muss genau eine Transformation der
bestehenden AST-Engine liefern. Keine anwendbare Transformation oder mehrere
passende Positionen führen zu `Calculation failed` mit Schritt und Regel-ID
(Exitcode 2). Eine fehlende oder leere Schrittliste ist ein Aufruffehler
(Exitcode 1). Eine solche Ausgabe stellt einen ausgeführten Rechenweg unter
seinen Bedingungen dar; sie ist kein von Lean geprüfter Beweis.

Der offene Intervallrand lässt sich separat prüfen:

```bash
sh "$CLI" rules calc '1/4 + 0' \
  --file examples/lean-real-rules.regelsuche --steps Algebra.bounded_add_zero
sh "$CLI" rules calc '1/3 + 0' \
  --file examples/lean-real-rules.regelsuche --steps Algebra.bounded_add_zero
```

Der erste Aufruf liefert `1 / 4`; beim zweiten ist die obere Bedingung falsch,
also gibt es keinen anwendbaren Schritt.

## Lean-Export

```bash
sh "$CLI" rules lean-export examples/lean-real-rules.regelsuche \
  --rule Algebra.cancel_self --out exports/cancel-self.lean
```

Dieser Befehl erzeugt über die gemeinsame `LeanProofBridge` und Solver-IR ein
Artefakt für genau die gewählte registrierte Richtung einschließlich ihrer
Bedingungen. Er startet keinen Prover. Die Erfolgsmeldung lautet
`Lean artifact generated/unverified: <absoluter Pfad>`.
Eine vom Backend nicht unterstützte Semantik ist ein Fehler; dabei wird eine
bestehende Zieldatei nicht durch ein Ersatzartefakt überschrieben.

Der Export importiert keinen beliebigen Lean-Quelltext und führt keine
benutzerdefinierten Lean-Makros aus. Die Prüfgrenze, das gepinnte Lean/mathlib-
Projekt und die Bedingungen für eine echte Bestätigung beschreibt die
[Proof-Bridge](proof-bridge.md#generation-is-not-confirmation).
Die neue Syntax und die Rechenweg-Ausgabe begründen keinen gemessenen
Benchmarkvorteil.

## Historisches portables Faktorisierungspaket mit 0.5.2

Der folgende Reproduktionsweg betrifft ausschließlich das Legacy-Format der
veröffentlichten Version 0.5.2. Die typisierten Binder, Dateiimporte,
`rules calc` und `rules lean-export` oben setzen die neuere Implementierung
dieses Checkouts voraus.

Kopiere [factorization.regelsuche](../examples/factorization.regelsuche) und
[factorization-export-profile.rules](../examples/factorization-export-profile.rules)
in ein leeres Arbeitsverzeichnis. Mit Java 25 und der entpackten
[Anwendungsdistribution 0.5.2](https://github.com/carstenartur/Regelsuche/releases/download/v0.5.2/regelsuche-0.5.2.zip)
lässt sich das Paket über die veröffentlichte CLI verwenden.

```bash
CLI=/absoluter/pfad/regelsuche-0.5.2/bin/regelsuche
sh "$CLI" rules validate factorization.regelsuche
sh "$CLI" rules import factorization.regelsuche --into rules
cmp factorization.regelsuche rules/factorization.regelsuche
sh "$CLI" rules profiles --dir rules --profile factorization_basics

sh "$CLI" rules import factorization-export-profile.rules --into rules
sh "$CLI" rules export --dir rules --profile factorization_export --out exports
EXPORT=exports/exported-rules-factorization_export.regelsuche
sh "$CLI" rules validate "$EXPORT"
sh "$CLI" rules import "$EXPORT" --into roundtrip
cmp "$EXPORT" roundtrip/exported-rules-factorization_export.regelsuche
sh "$CLI" rules list --dir roundtrip
sh "$CLI" rules debug '2*x+3*x' --dir roundtrip
```

Das Exportprofil hält die zwei ausgewählten IDs samt ihren Vorwärts- und
Rückwärtsrichtungen aktiv. Das Tag `community-factorization-template` begrenzt
den Tag-Filter, und die Whitelist nimmt genau die beiden IDs auf. Das breitere
Profil `factorization_basics` lässt auch eingebaute Regeln mit passenden Tags zu.
Ein solcher Export kann beim Laden mit gleichnamigen eingebauten Regeln
kollidieren.

Im geprüften Linux-Lauf mit Java 25.0.5 und dem Anwendungs-ZIP mit SHA-256
`fbe150fe751177d026d1a08d79ce5a81abbfb00e639e41bbe9a60a573d303cfc`
meldete `rules list --dir roundtrip` alle vier Richtungen als aktiv aus der
importierten Exportdatei. `rules debug` wendete `extract_common_factor.forward`
auf `2*x+3*x` an. Der Export hatte SHA-256
`25cbdf54786ca822a24820b9936ee6465b7c0b98307f05017e13e327ae16daa4`.
Die [SDK-Qualifikation](released-sdk-maven-qualification.md#data-only-rule-package)
prüft die Formatvorlagen mit der veröffentlichten Plugin-API.
