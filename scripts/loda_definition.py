"""Check frozen LODA code against an independently transcribed sequence definition."""
from dataclasses import dataclass
from hashlib import sha256
from math import lcm
import re

MAX_DEGREE = 32
MAX_PERIOD = 4096
MAX_BITS = 8192
OPERAND = r"(?:\$(?:0|[1-9][0-9]{0,2})|-?[0-9]{1,80})"
INSTRUCTION = re.compile(rf"([a-z]+)\s+(\$(?:0|[1-9][0-9]{{0,2}}))\s*,\s*({OPERAND})")


@dataclass(frozen=True)
class Definition:
    offset: int
    kind: str
    values: tuple
    denominator: int
    source: str
    digest: str
    statement: str

    def term(self, index):
        if self.kind == "carryless":
            if index < 0:
                raise ValueError("carryless law outside its nonnegative domain")
            base, addend = self.values
            value, place = 0, 1
            while index or addend:
                index, left = divmod(index, base)
                addend, right = divmod(addend, base)
                value += place * ((left + right) % base)
                place *= base
            return value
        if self.kind == "digit-recurrence":
            base, power, initial = self.values
            if index < 0:
                raise ValueError("digit recurrence outside its nonnegative domain")
            value = initial
            while index:
                index, residue = divmod(index, base)
                value += residue ** power
            return value
        if self.kind == "period":
            return self.values[(index - self.offset) % len(self.values)]
        value = 0
        for coefficient in reversed(self.values):
            value = value * index + coefficient
        quotient, remainder = divmod(value, self.denominator)
        if remainder:
            raise ValueError(f"nonintegral reference polynomial at {index}")
        return quotient


def instructions(program, offset):
    result = []
    declared = None
    for row in program.splitlines():
        line = row.partition(";")[0].strip()
        if not line:
            continue
        if line.startswith("#"):
            if declared is not None or result or not re.fullmatch(r"#offset\s+-?[0-9]+", line):
                return []
            declared = int(line.split()[1])
            continue
        match = INSTRUCTION.fullmatch(line)
        if match is None or len(result) >= 256:
            return []
        result.append(match.groups())
    if (0 if declared is None else declared) != offset:
        return []
    return result


def polynomial_output(code, offset):
    # Consecutive values determine a degree-bounded polynomial in the Newton basis.
    grid = tuple(range(offset, offset + MAX_DEGREE + 1))
    zero = (0,) * len(grid)
    registers = {"$0": (1, grid)}
    for op, target, source in code:
        degree, lhs = registers.get(target, (0, zero))
        if source.startswith("$"):
            rhs_degree, rhs = registers.get(source, (0, zero))
        else:
            rhs_degree, rhs = 0, (int(source),) * len(grid)
        if op == "mov":
            degree, values = rhs_degree, rhs
        elif op in ("add", "sub"):
            degree = max(degree, rhs_degree)
            values = tuple(a + b if op == "add" else a - b for a, b in zip(lhs, rhs))
        elif op == "mul":
            degree += rhs_degree
            if degree > MAX_DEGREE:
                return None
            values = tuple(a * b for a, b in zip(lhs, rhs))
        elif op == "div" and rhs_degree == 0 and rhs[0] != 0:
            # Divisibility at d+1 consecutive integers implies divisibility everywhere
            # by the finite-difference expansion. Otherwise LODA division can truncate.
            if any(value % rhs[0] for value in lhs[:degree + 1]):
                return None
            values = tuple(a // rhs[0] for a in lhs)
        else:
            return None
        if any(v.bit_length() > MAX_BITS for v in values):
            return None
        registers[target] = degree, values
    return registers["$0"]


def compare_definition(ref, program, native_rows):
    evidence = dict(source=ref.source, definition_sha256=ref.digest,
                    program_sha256=sha256(program.encode()).hexdigest(), kind=ref.kind, statement=ref.statement)
    for expected_index, (index, actual) in enumerate(native_rows, ref.offset):
        if index != expected_index:
            raise ValueError("native indices disagree with definition")
        expected = ref.term(index)
        if actual != expected:
            return dict(evidence, status="counterexample", index=index, expected=expected, actual=actual)
    if ref.kind == "carryless" and proves_carryless(ref, program):
        return dict(evidence, status="proved", method="carryless-digit-induction", domain="n >= 0",
                    base_value=ref.values[1], divisor=ref.values[0])
    if ref.kind == "digit-recurrence" and proves_digit_recurrence(ref, program):
        return dict(evidence, status="proved", method="decreasing-digit-quotient-induction", domain="n >= 0",
                    base_value=ref.values[2], divisor=ref.values[0], exponent=ref.values[1])
    code = instructions(program, ref.offset)
    if ref.kind == "polynomial" and code:
        result = polynomial_output(code, ref.offset)
        if result is not None:
            degree, values = result
            count = max(degree + 1, len(ref.values))
            for pos, actual in enumerate(values[:count]):
                index = ref.offset + pos
                if ref.term(index) != actual:
                    return dict(evidence, status="counterexample", index=index,
                                expected=ref.term(index), actual=actual)
            return dict(evidence, status="proved", method="polynomial-identity", nodes=count)
    if ref.kind == "period" and ref.offset >= 0 and code:
        op, target, arg = code[0]
        pure = {"mov", "add", "sub", "mul", "div", "mod", "pow", "bin", "equ"}
        if op == "mod" and target == "$0" and arg.isdecimal() and 0 < int(arg) <= MAX_PERIOD and all(
                op in pure for op, _, _ in code):
            # After this first instruction identical residues have identical complete
            # machine states. Successful native runs establish each required result.
            common = lcm(int(arg), len(ref.values))
            if common <= len(native_rows):
                return dict(evidence, status="proved", method="complete-residue-states", residues=common)
    return dict(evidence, status="finite-match", terms=len(native_rows))


def proves_carryless(ref, program):
    base, addend = ref.values
    lines = [row.partition(";")[0].strip() for row in program.splitlines()]
    lines = [row for row in lines if row]
    if lines and lines[0] == "#offset 0":
        lines = lines[1:]
    if base == 2 and lines == [f"bxo $0,{addend}"]:
        return True
    # Start from ordinary addition. Each pair of digits removes exactly one carry of
    # weight b^(i+1) if their sum exceeds b-1. Higher digits of the addend remain in
    # the initial sum; they cannot produce a carry once the input quotient reaches zero.
    return lines == ["mov $1,$0", f"add $1,{addend}", f"mov $2,{addend}", f"mov $3,{base}",
                     "lpb $0", "mov $4,$0", f"mod $4,{base}", "mov $5,$2", f"mod $5,{base}",
                     "add $4,$5", f"div $4,{base}", "mul $4,$3", "sub $1,$4", f"div $0,{base}",
                     f"div $2,{base}", f"mul $3,{base}", "lpe", "mov $0,$1"]


def proves_digit_recurrence(ref, program):
    # Check the complete control flow. Every committed step removes one digit, adds r^p and divides
    # the nonnegative input by the constant b >= 2. Thus induction on the quotient covers all n.
    lines = [row.partition(";")[0].strip() for row in program.splitlines()]
    lines = [row for row in lines if row]
    if lines and lines[0] == "#offset 0":
        lines = lines[1:]
    base, power, initial = ref.values
    expected = ["lpb $0", "mov $2,$0", f"mod $2,{base}"]
    if power != 1:
        expected.append(f"pow $2,{power}")
    expected.extend(["add $1,$2", f"div $0,{base}", "lpe", "mov $0,$1"])
    if initial:
        expected.append(f"add $0,{initial}")
    return ref.offset == 0 and 2 <= base <= 16 and 1 <= power <= 3 and lines == expected


def digit_recurrence(lines, identifier, offset, statement):
    if offset != 0:
        return None
    # Accept only a complete residue domain and a simple, attributed formula. A source-specific
    # exception or conjecture after the formula must not be mistaken for an author attribution.
    formula = statement.split(" ", 2)[2]
    match = re.fullmatch(r"a\(([1-9][0-9]?)n\+k\)\s*=\s*a\(n\)\s*\+\s*k(?:\^([1-3]))?,"
                         r"\s*0\s*<=\s*k\s*<\s*([1-9][0-9]?)\.(?: - _[^_]+_, [A-Z][a-z]{2} [0-9]{1,2} [0-9]{4})?", formula)
    initial = [line.split(" ", 2)[2].split(",")[0] for line in lines if line.startswith(f"%S {identifier} ")]
    if (not match or match[1] != match[3] or not 2 <= int(match[1]) <= 16 or len(initial) != 1
            or not re.fullmatch(r"-?[0-9]{1,80}", initial[0])):
        return None
    return int(match[1]), int(match[2] or "1"), int(initial[0])


def catalogue_definition(raw, identifier, offset):
    """Read only complete explicit power polynomials and period declarations in an OEIS entry."""
    lines = raw.decode("utf-8").splitlines()
    offsets = [line.split()[2].split(",")[0] for line in lines if line.startswith(f"%O {identifier} ")]
    if offsets != [str(offset)]:
        raise ValueError("catalogue entry has a different or missing offset")
    source = f"https://oeis.org/{identifier}"
    digest = sha256(raw).hexdigest()
    formula_lines = [line for line in lines if line.startswith(f"%F {identifier} ")]
    qualification = re.compile(r"conjectur|empiric|unprov|apparently|presum|hypothes|\?|"
                               r"\b(?:for|if|when|unless|provided|valid|assuming|except|where|otherwise)\b", re.I)
    qualified = any(qualification.search(line) for line in formula_lines)
    for line in lines:
        if line.startswith(f"%N {identifier} "):
            carryless = re.fullmatch(r"(Nimsum|Tersum) n \+ ([0-9]{1,10})\.", line.split(" ", 2)[2])
            if carryless and offset == 0:
                base = 2 if carryless[1] == "Nimsum" else 3
                return Definition(offset, "carryless", (base, int(carryless[2])), 1, source + " (%N)", digest, line)
            cycle = re.fullmatch(r"Period ([1-9][0-9]*): repeat \[(-?\d+(?:,\s*-?\d+)*)\]\.?", line.split(" ", 2)[2])
            if cycle:
                values = tuple(map(int, cycle[2].split(",")))
                if len(values) == int(cycle[1]) and len(values) <= MAX_PERIOD:
                    return Definition(offset, "period", values, 1, source + " (%N)", digest, line)
        if qualified or not line.startswith(f"%F {identifier} "):
            continue
        radix = digit_recurrence(lines, identifier, offset, line)
        if radix is not None:
            return Definition(offset, "digit-recurrence", radix, 1, source + " (%F, %S)", digest, line)
        statement = re.fullmatch(r"a\(n\)\s*=\s*([^=.]+)\.?", line.split(" ", 2)[2])
        if not statement:
            continue
        if re.search(r"\d\s+\d", statement[1]):
            continue
        formula = statement[1].replace(" ", "")
        quotient = re.fullmatch(r"\(([^()]+)\)/([1-9][0-9]{0,12})", formula)
        numerator, denominator = (quotient[1], int(quotient[2])) if quotient else (formula, 1)
        coefficients = {}
        position = 0
        for term in re.finditer(r"([+-]?)(?:(?:([0-9]{1,80})\*)?n(?:\^([0-9]{1,2}))?|([0-9]{1,80}))", numerator):
            if term.start() != position or (position and not term[1]):
                break
            degree = 0 if term[4] else int(term[3] or 1)
            if degree > MAX_DEGREE:
                break
            value = int(term[4] or term[2] or 1) * (-1 if term[1] == "-" else 1)
            coefficients[degree] = coefficients.get(degree, 0) + value
            position = term.end()
        if coefficients and position == len(numerator):
            values = tuple(coefficients.get(i, 0) for i in range(max(coefficients) + 1))
            ref = Definition(offset, "polynomial", values, denominator, source + " (%F)", digest, line)
            if all(sum(c * n**i for i, c in enumerate(values)) % denominator == 0
                   for n in range(offset, offset + len(values))):
                return ref
    return None
