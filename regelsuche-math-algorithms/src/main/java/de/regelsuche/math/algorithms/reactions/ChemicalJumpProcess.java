package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * A chemical jump generator on all nonnegative integer populations in species order.
 * A reaction a -> b has intensity k product_i (x_i)_(a_i), with falling factorials
 * and no factorial divisor. Rates are constant nonnegative rationals. A reaction
 * with insufficient reactants has intensity zero, so every enabled successor is
 * nonnegative. Parallel, null and zero-rate reactions are permitted.
 */
public record ChemicalJumpProcess(List<String> species, List<Reaction> reactions) {
    public ChemicalJumpProcess {
        species = List.copyOf(species);
        reactions = List.copyOf(reactions);
        if (species.isEmpty() || species.stream().anyMatch(String::isBlank)
                || new HashSet<>(species).size() != species.size()) {
            throw new IllegalArgumentException("INVALID_SPECIES");
        }
        for (var reaction : reactions) {
            if (reaction.reactants().arity() != species.size()) {
                throw new IllegalArgumentException("REACTION_DIMENSION");
            }
        }
    }

    public record Reaction(Monomial reactants, Monomial products, ExactRational rate) {
        public Reaction {
            Objects.requireNonNull(reactants);
            Objects.requireNonNull(products);
            Objects.requireNonNull(rate);
            if (reactants.arity() == 0 || reactants.arity() != products.arity()) {
                throw new IllegalArgumentException("REACTION_DIMENSION");
            }
            if (rate.signum() < 0) throw new IllegalArgumentException("NEGATIVE_RATE");
        }
    }
}
