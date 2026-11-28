"""Kleine Beispiele zur Einordnung der Primachsenraum-Ergebnisse (Python 3.8+)."""

import argparse
import csv
import gzip
import hashlib
import io
from math import atan2, degrees, gcd, hypot, isclose, isqrt, log, log1p
from pathlib import Path
from zipfile import ZipFile


def pruefe(bedingung, meldung):
    if not bedingung:
        raise ValueError(meldung)


def kleinster_teiler(zahl):
    for teiler in range(2, isqrt(zahl) + 1):
        if zahl % teiler == 0:
            return teiler
    return zahl


def greedy_offsets(grenze, primzahlen):
    """Teste die Zulässigkeitsdefinition direkt für jeden Kandidaten."""
    folge = []
    for kandidat in range(grenze + 1):
        praefix = folge + [kandidat]
        moegliche_sperren = (p for p in primzahlen if p <= len(praefix))
        if all(len({g % p for g in praefix}) < p for p in moegliche_sperren):
            folge.append(kandidat)
    return folge


def pruefe_startreste(folge, primzahlen):
    """Für p > 59 muss jeder Offset p + g die Nullklasse vermeiden."""
    loesung, modul = 0, 1
    saettigungen = []
    for q in primzahlen:
        if q > len(folge) + 1:
            break
        frei = set(range(q)) - {g % q for g in folge}
        if len(frei) == 1:
            rest = (-frei.pop()) % q
            saettigungen.append((q, rest))
            schritt = ((rest - loesung) * pow(modul, -1, q)) % q
            loesung += modul * schritt
            modul *= q
    pruefe(len(saettigungen) == 17 and saettigungen[-1][0] == 59,
           "Unerwartete Anzahl oder Obergrenze der gesättigten Primzahlen.")
    pruefe((loesung, modul) == (817400692399839883451, 1922760350154212639070),
           "Abweichende notwendige Startklasse für die 131 Glieder.")
    print("Erzwungene Startreste (q, Rest):", saettigungen)
    print(f"Für Startprimzahlen p > 59 muss p ≡ {loesung} (mod {modul}) gelten.")

    for p in primzahlen:
        if p > 59:
            break
        for g in folge:
            zahl = p + g
            teiler = kleinster_teiler(zahl)
            if 1 < teiler < zahl:
                print(f"Ausnahmeprüfung p={p}: p+{g} = {teiler}·{zahl // teiler}")
                break
        else:
            raise ValueError(f"Kein zusammengesetztes p+g für p={p} gefunden.")


def pruefe_drehung(a, b):
    """Koordinaten und Index für die rationale Drehung (a+bi)/(a−bi)."""
    n = a*a + b*b
    c, s = a*a - b*b, 2*a*b
    pruefe(n == 485 and gcd(a, b) == 1 and gcd(gcd(c, s), n) == 1,
           "Darstellung oder Nenner der Drehung ist nicht primitiv.")
    pruefe(c*c + s*s == n*n, "Die Matrix ist keine Drehmatrix.")

    # Die Urbilder ganzzahliger Punkte enthalten das Teilgitter n·Z².
    # Jede zulässige Restklasse (x, y) ist eine seiner Nebenklassen.
    # Da c invertierbar ist, bestimmt c*x − s*y = 0 (mod n) genau ein x je y.
    invers = pow(c, -1, n)
    anzahl = 0
    for y in range(n):
        x = (invers * s * y) % n
        if (s*x + c*y) % n == 0:
            anzahl += 1
    pruefe(anzahl == n and n*n == 485 * anzahl, "Gitterindex ungleich 485.")
    winkel = degrees(atan2(s, c))
    print(f"{n} = {a}² + {b}²; (cos θ, sin θ) = ({c}, {s})/{n}; "
          f"θ ≈ {winkel:.6f}°; Gitterindex {n*n // anzahl}.")


def pruefe_fourier():
    n, wurzel = 65, 8
    pruefe(wurzel*wurzel % n == n-1, "8² ist nicht −1 modulo 65.")
    vor = [[pow(wurzel, i*j, n) for j in range(4)] for i in range(4)]
    rueck = [[pow(4, -1, n) * pow(wurzel, -i*j, n) % n
              for j in range(4)] for i in range(4)]
    for links, rechts in [(vor, rueck), (rueck, vor)]:
        for i in range(4):
            for j in range(4):
                eintrag = sum(links[i][k] * rechts[k][j] for k in range(4))
                pruefe(eintrag % n == int(i == j), "DFT-Matrizen nicht invers.")
    print(f"DFT der Länge 4 modulo {n}: x={wurzel}, 4⁻¹={pow(4, -1, n)}; "
          "beide Matrixprodukte ergeben die Einheitsmatrix.")


def pruefe_kleinen_divisor():
    zaehler, nenner = 3**12, 2**19
    pruefe((zaehler, nenner) == (531441, 524288), "Falsches Frequenzverhältnis.")
    # log1p bewahrt Genauigkeit bei einem Verhältnis nahe eins.
    divisor = log1p((zaehler - nenner) / nenner)
    pruefe(isclose(divisor, 12*log(3) - 19*log(2), abs_tol=5e-15),
           "Die beiden Darstellungen des kleinen Divisors weichen ab.")
    print(f"Kleiner Divisor ln({zaehler}/{nenner}) ≈ {divisor:.9f}; "
          f"Verstärkung für |A|=1 ≈ {hypot(19, 12) / divisor:.6f}.")


def pruefe_grosses_praefix(archiv):
    """Verwende die zertifizierten Sättigungszeiten des öffentlichen Katalogs."""
    mitglied = "reproduction/factor-support/factor-witnesses.csv.gz"
    with ZipFile(archiv) as paket:
        daten = gzip.decompress(paket.read(mitglied))
    pruefe(hashlib.sha256(daten).hexdigest() ==
           "54a6e6874fb3ac2c4c4080be682c25242fa51aa1ccb3b498f8cab588e9cb3d81",
           "Der Katalog unterscheidet sich von der zitierten Fassung.")
    moduln = []
    letzter_offset = 0
    for zeile in csv.DictReader(io.StringIO(daten.decode("ascii"))):
        p = int(zeile["prime"])
        if p % 4 == 3:
            moduln.append(p)
            letzter_offset = max(letzter_offset, int(zeile["witness_offset"]))
    pruefe((len(set(moduln)), len(moduln), max(moduln), letzter_offset) ==
           (84832, 84832, 2299963, 839638976), "Falsche Auswahl aus dem Katalog.")

    # Für jeden dieser Primmoduln ist (p−1)/2 die gesperrte Offsetklasse.
    # Also gilt 2t ≡ 1 für den Start t, gemeinsam modulo dem Produkt.
    faktoren = moduln
    while len(faktoren) > 1:
        gepaart = [faktoren[i] * faktoren[i+1] for i in range(0, len(faktoren)-1, 2)]
        if len(faktoren) % 2:
            gepaart.append(faktoren[-1])
        faktoren = gepaart
    produkt = faktoren[0]
    start = (produkt + 1) // 2
    pruefe(produkt % 4 == 1 and 2*start-1 == produkt and start % 2 == 1,
           "Fehler bei der notwendigen Startklasse.")
    pruefe(10**499564 <= start < 10**499565,
           "Die exakte dezimale Stellenzahl des kleinsten Kandidaten weicht ab.")
    print(f"Präfix bis Offset {letzter_offset}: {len(moduln)} katalogisierte "
          "Sperrprimzahlen 3 (mod 4); kleinster positiver Vertreter der "
          "notwendigen gemeinsamen Klasse hat exakt 499565 Dezimalstellen.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--katalog", type=Path, metavar="ZIP",
                        help="auch die 499565 Stellen mit Moree-2088-reproduction.zip prüfen")
    optionen = parser.parse_args()
    primzahlen = [p for p in range(2, 814) if kleinster_teiler(p) == p]
    folge = greedy_offsets(812, primzahlen)
    pruefe(len(folge) == 131 and folge[0] == 0 and folge[-1] == 812,
           "Das Präfix von A135311 weicht ab.")
    for index, g in [(9, 32), (48, 242)]:
        pruefe(folge[index] == g, f"Fehlender Greedy-Offset {g}.")
        print(f"g[{index}] = {g}, 2g+1 = {2*g+1} (Indexbeginn bei 0).")
    pruefe_startreste(folge, primzahlen)
    for a, b in [(22, 1), (17, 14)]:
        pruefe_drehung(a, b)
    pruefe_fourier()
    pruefe_kleinen_divisor()
    if optionen.katalog is not None:
        pruefe_grosses_praefix(optionen.katalog)


if __name__ == "__main__":
    main()
