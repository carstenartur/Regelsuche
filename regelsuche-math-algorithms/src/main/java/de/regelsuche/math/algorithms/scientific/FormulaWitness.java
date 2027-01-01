package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Diagnostic replay of a straight-line let/offer body, one assignment at a time.
 * This tests operator coverage independently of whole-program admission.
 * Scratch values never enter a search archive. Only finite rows are supported.
 */
public final class FormulaWitness {
    private final int width;
    private final List<ScientificFormula> code;

    private FormulaWitness(int width, List<ScientificFormula> code) {
        this.width = width;
        this.code = List.copyOf(code);
    }

    public static FormulaWitness compile(String body, int width) {
        if (width < 1 || width > ScientificFormula.MAX_INPUTS) throw new IllegalArgumentException("Invalid width");
        var scope = new SearchProgram(width);
        var code = new ArrayList<ScientificFormula>();
        boolean offered = false;
        for (var lines = body.lines().iterator(); lines.hasNext();) {
            String line = lines.next().strip();
            if (line.isEmpty()) continue;
            if (offered || code.size() >= 100_000) throw new IllegalArgumentException("Invalid witness length");
            var term = scope.witnessTerm(line,width + code.size());
            code.add(term);
            offered = line.startsWith("offer ");
        }
        if (!offered) throw new IllegalArgumentException("Missing offer");
        return new FormulaWitness(width,code);
    }

    public int operations() {
        return code.stream().mapToInt(ScientificFormula::operationCount).sum();
    }

    public double evaluate(double[] row) {
        if (row.length != width || !Arrays.stream(row).allMatch(Double::isFinite))
            throw new IllegalArgumentException("Invalid input row");
        var registers = Arrays.copyOf(row,width + code.size());
        for (int i = 0; i < code.size(); i++) {
            double value = code.get(i).applyAsDouble(registers);
            if (!Double.isFinite(value)) throw new ArithmeticException("Nonfinite assignment " + i);
            registers[width+i] = value;
        }
        return registers[registers.length-1];
    }
}
