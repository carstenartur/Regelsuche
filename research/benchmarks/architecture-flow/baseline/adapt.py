"""Reproduce the two all-row substitutions of the original 41-series Full harness.
Only writes copies into the run directory. The baseline checkout stays untouched.
"""
from pathlib import Path
import sys


def substitute(name, start, end, replacement):
    text = (Path(sys.argv[1]) / name).read_text()
    i = text.index(start)
    j = text.index(end, i)
    (Path(sys.argv[2]) / name).write_text(text[:i] + replacement + text[j:])


substitute('ScientificEquationSearch.java', '        int[] sampled = sampleRows(',
           '    }\n\n    private static void validateProviders',
           '''        int[] all = java.util.stream.IntStream.range(0,targets.length).toArray();
        // Internal diagnostics only. Every fit and the final loss use all rows.
        int[][] folds = ValidationDesign.split(measurements);
        return new SampledObservations(all, measurements, targets, folds, seriesIds, null, measurements, targets);
''')
substitute('GroupedFormulaSearch.java', '            var random = new Random(seed);',
           '        }\n\n        void surfaces()',
           '''            // Keep the six scoring slots but never hold observations out of fitting.
            for (int k = 0; k < 6; k++) {
                int slot = k % 3;
                folds.add(new Fold(data, IntStream.range(0,y.length).filter(i -> i%3==slot).toArray()));
            }
''')
