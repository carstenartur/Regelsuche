#!/usr/bin/env python3
"""Look up numerical candidates in a local LIReC named-constant CSV export."""
import argparse
import csv
from decimal import Decimal, InvalidOperation
from fractions import Fraction
from pathlib import Path
import sys


FIELDS = ("const_id", "name", "value", "precision")
# PostgreSQL NUMERIC supports up to 131072 integer digits and 16383 fraction digits.
MAX_DIGITS = 131072 + 16383


def finite_decimal(text):
    value = Decimal(text)
    if not value.is_finite():
        raise ValueError("a finite decimal value is required")
    if value and (value.adjusted() > MAX_DIGITS or value.adjusted() < -MAX_DIGITS):
        raise ValueError("decimal exponent exceeds the supported range")
    return value


def endpoint(text):
    """Read a decimal or an integer ratio without conversion through float."""
    if "/" not in text:
        return Fraction(finite_decimal(text))
    numerator, denominator = text.split("/")
    if not all(part.lstrip("+-").isascii() and part.lstrip("+-").isdigit()
               for part in (numerator, denominator)):
        raise ValueError("fraction endpoints require an integer numerator and denominator")
    return Fraction(int(finite_decimal(numerator)), int(finite_decimal(denominator)))


def numerical_candidates(stream, lower, upper):
    """Yield CSV fields and the reason for overlap, using closed rational endpoints."""
    if lower > upper:
        raise ValueError("lower endpoint exceeds upper endpoint")
    csv.field_size_limit(2 * MAX_DIGITS)
    reader = csv.DictReader(stream, strict=True)
    fields = reader.fieldnames or []
    if not set(FIELDS).issubset(fields) or len(set(fields)) != len(fields):
        raise ValueError("expected unique CSV headers including " + ", ".join(FIELDS))
    for row in reader:
        try:
            if None in row or any(not row[key] for key in FIELDS):
                raise ValueError("missing CSV fields or unexpected trailing fields")
            value = finite_decimal(row["value"])
            precision = int(row["precision"])
            if not 1 <= precision <= MAX_DIGITS:
                raise ValueError("precision must be a positive supported significant-digit count")
            center = Fraction(value)
            if lower <= center <= upper:
                reason = "stored_value_in_interval"
            elif center:
                radius = Fraction(10) ** (value.adjusted() - precision + 1)
                if center - radius > upper or center + radius < lower:
                    continue
                reason = "reported_precision_overlap"
            else:
                continue
            yield {key: row[key] for key in FIELDS} | {"candidate_reason": reason}
        except (ValueError, InvalidOperation) as exc:
            raise ValueError(f"CSV line {reader.line_num}: {exc}") from exc


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv", type=Path)
    parser.add_argument("lower")
    parser.add_argument("upper")
    args = parser.parse_args()
    try:
        with args.csv.open(encoding="utf-8-sig", newline="") as stream:
            lower, upper = endpoint(args.lower), endpoint(args.upper)
            rows = list(numerical_candidates(stream, lower, upper))
    except (OSError, csv.Error, ValueError, InvalidOperation, ZeroDivisionError) as exc:
        parser.exit(2, f"{parser.prog}: {exc}\n")
    writer = csv.DictWriter(sys.stdout, fieldnames=[*FIELDS, "candidate_reason"], lineterminator="\n")
    writer.writeheader()
    writer.writerows(rows)


if __name__ == "__main__":
    main()
