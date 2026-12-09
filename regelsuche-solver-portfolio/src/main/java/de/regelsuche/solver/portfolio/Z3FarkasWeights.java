package de.regelsuche.solver.portfolio;

import static de.regelsuche.solver.portfolio.Z3ProofSyntax.Invalid;

import java.util.List;

/** Clear denominators of native signed rational weights without expanding the proof budget. */
final class Z3FarkasWeights {
    private static final long MAX_WEIGHT = 999_999L;

    private Z3FarkasWeights() { }

    static int[] integerWeights(List<String> tokens) {
        if (tokens.size() < 2 || tokens.size() > 128) throw new Invalid();
        var numerators = new int[tokens.size()];
        var denominators = new int[tokens.size()];
        long common = 1;
        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);
            // Exactly the previous integer spelling, optionally with a positive bounded denominator.
            if (!token.matches("-?[1-9][0-9]{0,5}(/[1-9][0-9]{0,5})?")) throw new Invalid();
            int slash = token.indexOf('/');
            numerators[i] = Integer.parseInt(slash < 0 ? token : token.substring(0, slash));
            int denominator = slash < 0 ? 1 : Integer.parseInt(token.substring(slash + 1));
            denominators[i] = denominator;
            common = common / gcd(common, denominator) * denominator;
            if (common > MAX_WEIGHT) throw new Invalid();
        }
        // A common positive factor preserves signs, strictness and the contradiction.
        for (int i = 0; i < numerators.length; i++) {
            long scaled = numerators[i] * (common / denominators[i]);
            if (Math.abs(scaled) > MAX_WEIGHT) throw new Invalid();
            numerators[i] = (int) scaled;
        }
        return numerators;
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }
}
