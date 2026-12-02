package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.scalar.ExactRational;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * An ordered complex pool (including optional unused complexes), closed parameter box,
 * and original reactions between distinct complexes. The source rates must be nonnegative
 * over the box, and may vanish at its boundary. Complex and parameter indices have the same
 * meaning in the witness.
 */
public record MassActionNetwork(List<Complex> complexes, Box box, List<Reaction> reactions) {
    public MassActionNetwork {
        complexes = List.copyOf(complexes);
        reactions = List.copyOf(reactions);
        Objects.requireNonNull(box);
        if (complexes.isEmpty() || new HashSet<>(complexes).size() != complexes.size())
            throw new IllegalArgumentException("INVALID_COMPLEX_POOL");
        int dimension = complexes.getFirst().exponents().size();
        for (var c : complexes) if (c.exponents().size() != dimension)
            throw new IllegalArgumentException("SPECIES_DIMENSION");
        for (var r : reactions) if (r.edge().from() >= complexes.size() || r.edge().to() >= complexes.size()
                || r.rate().slopes().size() != box.lower().size())
            throw new IllegalArgumentException("REACTION_DIMENSION");
    }

    /** Exponents of a mass-action monomial, in species order. */
    public record Complex(List<Integer> exponents) {
        public Complex {
            exponents = List.copyOf(exponents);
            if (exponents.isEmpty() || exponents.stream().anyMatch(x -> x < 0))
                throw new IllegalArgumentException("INVALID_COMPLEX");
        }
    }

    public record Box(List<ExactRational> lower, List<ExactRational> upper) {
        public Box {
            lower = List.copyOf(lower);
            upper = List.copyOf(upper);
            if (lower.size() != upper.size()) throw new IllegalArgumentException("BOX_DIMENSION");
            for (int p = 0; p < lower.size(); p++) if (lower.get(p).compareTo(upper.get(p)) > 0)
                throw new IllegalArgumentException("EMPTY_INTERVAL");
        }
    }

    public record Edge(int from, int to) {
        public Edge {
            if (from < 0 || to < 0 || from == to) throw new IllegalArgumentException("INVALID_EDGE");
        }
    }

    public record AffineRate(ExactRational constant, List<ExactRational> slopes) {
        public AffineRate {
            Objects.requireNonNull(constant);
            slopes = List.copyOf(slopes);
        }

        ExactRational coefficient(int slot) { return slot == 0 ? constant : slopes.get(slot - 1); }
    }

    public record Reaction(Edge edge, AffineRate rate) {
        public Reaction {
            Objects.requireNonNull(edge);
            Objects.requireNonNull(rate);
        }
    }

    /**
     * Each realized rate is at least margin at every point of the box. Span equality compares
     * the realization with the source edges that are nonzero somewhere on the box.
     */
    public record Evidence(MassActionNetwork source, List<Reaction> realization, ExactRational margin) {
        public Evidence {
            Objects.requireNonNull(source);
            realization = List.copyOf(realization);
            Objects.requireNonNull(margin);
        }
    }

    int species() { return complexes.getFirst().exponents().size(); }
    int parameters() { return box.lower().size(); }

    long storageCells() {
        return 2L * parameters() + complexes.size() * (species() + 2L)
            + reactions.size() * (parameters() + 5L) + 4;
    }

    ExactRational displacement(Edge edge, int speciesIndex) {
        int start = complexes.get(edge.from()).exponents().get(speciesIndex);
        int end = complexes.get(edge.to()).exponents().get(speciesIndex);
        return ExactRational.integer((long) end - start);
    }
}
