package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SparseRationalSearch.Axis;
import de.regelsuche.math.algorithms.scientific.SparseRationalSearch.Polynomial;
import de.regelsuche.math.algorithms.scientific.SparseRationalSearch.Term;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small coefficient-ratio groups after undoing the numerical polynomial input transformations. */
record OriginalPolynomialBasis(List<Group> groups, boolean restricted) {
    private static final double OMIT_RELATIVE_CONTRIBUTION = 1e-5;
    private static final Monomial UNIT = new Monomial(-1, -1, -1);

    record Monomial(int a, int b, int c) {
        static Monomial of(Term term) {
            return new Monomial(term.a().index(), term.b() == null ? -1 : term.b().index(),
                    term.c() == null ? -1 : term.c().index());
        }

        Monomial append(int i) {
            if (a < 0) return new Monomial(i, -1, -1);
            return b < 0 ? new Monomial(a, i, -1) : new Monomial(a, b, i);
        }

        double value(double[] row) {
            if (a < 0) return 1;
            double value = row[a];
            if (b >= 0) value *= row[b];
            if (c >= 0) value *= row[c];
            return value;
        }

        ScientificNativeProgram program() {
            if (a < 0) return ScientificNativeProgram.literal(1);
            var value = ScientificNativeProgram.input(a);
            if (b >= 0) value = value.multiply(ScientificNativeProgram.input(b));
            if (c >= 0) value = value.multiply(ScientificNativeProgram.input(c));
            return value;
        }

        String expression() {
            if (a < 0) return "1";
            String result = "x" + a;
            if (b >= 0) result += "*x" + b;
            if (c >= 0) result += "*x" + c;
            return result;
        }

        int complexity() { return a < 0 || b < 0 ? 1 : c < 0 ? 3 : 5; }
    }

    record Member(Monomial monomial, SmallRatio ratio) {
        String expression() {
            if (ratio.numerator() == ratio.denominator()) return monomial.expression();
            if (monomial.equals(UNIT)) return ratio.expression();
            if (ratio.numerator() == -ratio.denominator()) return "-" + monomial.expression();
            return ratio.expression() + "*" + monomial.expression();
        }

        int complexity() {
            if (monomial.equals(UNIT)) return ratio.denominator() == 1 ? 1 : 3;
            return monomial.complexity() + (Math.abs(ratio.numerator()) == ratio.denominator() ? 0 : 2)
                    + (ratio.denominator() == 1 ? 0 : 2);
        }
    }

    record Group(List<Member> members) {
        double value(double[] x) {
            double sum = 0;
            for (Member m : members) sum += m.ratio.value() * m.monomial.value(x);
            return sum;
        }

        double magnitude(double[] x) {
            double sum = 0;
            for (Member m : members) sum += Math.abs(m.ratio.value() * m.monomial.value(x));
            return sum;
        }

        ScientificNativeProgram program(boolean magnitude) {
            var sum = ScientificNativeProgram.literal(0);
            for (Member member : members) {
                var value = ScientificNativeProgram.literal(member.ratio.value()).multiply(member.monomial.program());
                sum = sum.add(magnitude ? value.abs() : value);
            }
            return sum;
        }

        String expression() {
            if (members.size() == 1) return members.getFirst().expression();
            return "(" + String.join("+", members.stream().map(Member::expression).toList()) + ")";
        }

        boolean unit() { return members.size() == 1 && members.getFirst().monomial.equals(UNIT); }

        int complexity() {
            return members.stream().mapToInt(Member::complexity).sum() + members.size() - 1;
        }
    }

    private record Estimate(Monomial monomial, double coefficient, double maximumContribution) {}

    static OriginalPolynomialBasis of(Polynomial polynomial, double[] inputMagnitudes, double tolerance) {
        var coefficients = new LinkedHashMap<Monomial, Double>();
        var support = new HashSet<Monomial>();
        support.add(UNIT);
        coefficients.put(UNIT, polynomial.constant());
        for (var part : polynomial.parts()) {
            support.add(Monomial.of(part.term()));
            expand(part.term(), part.coefficient(), coefficients);
        }
        // Without closure under translation, moving coefficients in raw coordinates could enlarge the free support.
        if (!support.containsAll(coefficients.keySet())) return null;
        var estimates = new ArrayList<Estimate>();
        for (var entry : coefficients.entrySet()) {
            double contribution = Math.abs(entry.getValue() * entry.getKey().value(inputMagnitudes));
            if (!Double.isFinite(contribution)) return null;
            estimates.add(new Estimate(entry.getKey(), entry.getValue(), contribution));
        }
        estimates.sort(Comparator.comparingDouble(Estimate::maximumContribution).reversed());
        double cutoff = estimates.getFirst().maximumContribution * OMIT_RELATIVE_CONTRIBUTION;
        int before = estimates.size();
        estimates.removeIf(term -> term.maximumContribution <= cutoff);
        if (estimates.isEmpty()) return null;
        var groups = new ArrayList<Group>();
        while (!estimates.isEmpty()) groups.add(nextGroup(estimates, tolerance));
        return new OriginalPolynomialBasis(List.copyOf(groups), groups.size() < before);
    }

    private static Group nextGroup(List<Estimate> estimates, double tolerance) {
        Estimate anchor = estimates.removeFirst();
        var members = new ArrayList<Member>();
        members.add(new Member(anchor.monomial, new SmallRatio(1, 1)));
        var rest = estimates.iterator();
        while (rest.hasNext()) {
            Estimate candidate = rest.next();
            SmallRatio ratio = SmallRatio.near(candidate.coefficient / anchor.coefficient, tolerance);
            if (ratio != null) {
                members.add(new Member(candidate.monomial, ratio));
                rest.remove();
            }
        }
        return new Group(List.copyOf(members));
    }

    private static void expand(Term term, double coefficient, Map<Monomial, Double> result) {
        Map<Monomial, Double> expansion = Map.of(UNIT, coefficient);
        expansion = multiply(expansion, term.a());
        if (term.b() != null) expansion = multiply(expansion, term.b());
        if (term.c() != null) expansion = multiply(expansion, term.c());
        expansion.forEach((key, value) -> result.merge(key, value, Double::sum));
    }

    private static Map<Monomial, Double> multiply(Map<Monomial, Double> parts, Axis axis) {
        var result = new LinkedHashMap<Monomial, Double>();
        for (var entry : parts.entrySet()) {
            double slope = entry.getValue() / axis.scale();
            result.merge(entry.getKey().append(axis.index()), slope, Double::sum);
            if (axis.origin() != 0) result.merge(entry.getKey(), -axis.origin() * slope, Double::sum);
        }
        return result;
    }
}
