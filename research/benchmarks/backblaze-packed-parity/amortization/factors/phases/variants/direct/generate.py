"""Generate isolated PackedParityPlan controls, without dispatch inside production code."""
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[8]
src = root / 'regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration'
code = (src / 'PackedParityPlan.java').read_text()
begin = code.index('        SharedByteXor.Workspace workspace')
end = code.index('        for (int input', begin)
controls = code[:begin] + code[end:]
begin = controls.index('                if (workspace == null)')
end = controls.index('            if (missing) remember', begin)
common = '''                compiled = new int[ALPHABET];
'''
direct = '''                for (int x = 0; x < ALPHABET; x++) {
                    compiled[x] = packedSource(selected, coefficients, input, x);
                }
                if (compiled[0] != 0) return Optional.empty();
                for (int x = 1; x < ALPHABET; x++) {
                    int bit = Integer.numberOfTrailingZeros(x);
                    if (compiled[x] != (compiled[x & (x - 1)] ^ basis[bit])) return Optional.empty();
                }
            } else {
                for (int x = 0; x < ALPHABET; x++) {
                    if (compiled[x] != packedSource(selected, coefficients, input, x)) return Optional.empty();
                }
            }
'''
basis = '''                for (int x = 1; x < ALPHABET; x++) {
                    int bit = Integer.numberOfTrailingZeros(x);
                    compiled[x] = compiled[x & (x - 1)] ^ basis[bit];
                }
            }
            for (int x = 0; x < ALPHABET; x++) {
                if (compiled[x] != packedSource(selected, coefficients, input, x)) return Optional.empty();
            }
'''
for name, text in [('xor',code), ('basis', controls[:begin]+common+basis+controls[end:]),
                   ('direct', controls[:begin]+common+direct+controls[end:])]:
    dest = Path(sys.argv[1]) / name
    dest.mkdir()
    (dest/'PackedParityPlan.java').write_text(text)
