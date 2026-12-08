package de.regelsuche.solver.portfolio;

import static de.regelsuche.solver.portfolio.Z3ProofSyntax.*;
import static de.regelsuche.solver.portfolio.Z3ProofValues.*;

import de.regelsuche.solver.ir.SolverIr.Obligation;
import de.regelsuche.solver.ir.SolverIr.Relation;
import de.regelsuche.solver.ir.SolverIr.Sort;
import de.regelsuche.solver.ir.SolverIr.Theory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Checks bounded native equality and real-order proofs without an external solver. */
public final class Z3EqualityProofReplay {
    static final int MAX_BYTES = 131_072;
    private Z3EqualityProofReplay() { }

    /** Require a complete contradiction using every supplied premise and the exact negated goal. */
    public static boolean verifies(Obligation obligation, String object) {
        if (obligation == null || object == null || object.length() > MAX_BYTES
                || object.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES
                || !obligation.theories().equals(List.of(Theory.REAL_ARITHMETIC))
                || obligation.assumptions().size() > 128 || obligation.declarations().size() > 128
                || obligation.declarations().stream().anyMatch(d -> d.sort() != Sort.REAL)) return false;
        try {
            var checker = new Checker(obligation);
            for (var premise : obligation.assumptions()) {
                checker.addAssertion(checker.relation(premise.relation(), premise.left(), premise.right()));
            }
            var goal = obligation.goal();
            checker.addAssertion(checker.values.negate(checker.relation(goal.relation(), goal.left(), goal.right())));
            return checker.check(Z3ProofSyntax.parse(object));
        } catch (Invalid | IllegalArgumentException | ArithmeticException unsupported) {
            return false;
        }
    }

    /** Dependencies are the actual asserted leaves used by this checked derivation. */
    private record Step(Formula conclusion, BitSet dependencies) { }

    private static final class Checker {
        private final Map<Formula, Integer> assertions = new HashMap<>();
        private final Map<String, Step> steps = new HashMap<>();
        private final Z3ProofValues values;
        private final Z3PolynomialProofRewrites rewrites;

        Checker(Obligation obligation) {
            values = new Z3ProofValues(obligation.declarations().stream().map(d -> d.name()).collect(Collectors.toSet()));
            rewrites = new Z3PolynomialProofRewrites(obligation, values);
        }

        Formula relation(Relation relation, de.regelsuche.solver.ir.SolverIr.Expression left,
                         de.regelsuche.solver.ir.SolverIr.Expression right) {
            Real a = values.expression(left), b = values.expression(right);
            return switch (relation) {
                case EQUALS -> values.equality(a, b);
                case LESS_OR_EQUAL -> values.order(a, b, false);
                case GREATER_OR_EQUAL -> values.order(b, a, false);
                case LESS_THAN -> values.order(a, b, true);
                case GREATER_THAN -> values.order(b, a, true);
                default -> throw new Invalid();
            };
        }

        void addAssertion(Formula assertion) {
            // Native asserted leaves cannot recover distinct IDs for indistinguishable premises.
            if (assertions.putIfAbsent(assertion, assertions.size()) != null) throw new Invalid();
        }

        boolean check(Node root) {
            var envelope = root.items(2);
            var logic = envelope.get(0).items(2);
            if (!logic.get(0).is("set-logic") || !logic.get(1).is("ALL")) throw new Invalid();
            var proof = envelope.get(1).items(2);
            if (!proof.get(0).is("proof")) throw new Invalid();
            Node body = proof.get(1);
            while (body.head("let")) {
                var let = body.items(3);
                bindParallel(let.get(1));
                body = let.get(2);
            }
            Step result = step(body);
            return result.conclusion() == Truth.FALSE && result.dependencies().cardinality() == assertions.size();
        }

        private void bindParallel(Node node) {
            if (node.children() == null || node.children().isEmpty()) throw new Invalid();
            var names = new HashSet<String>();
            var pendingValues = new HashMap<String, Value>();
            var pendingSteps = new HashMap<String, Step>();
            for (Node binding : node.children()) {
                var pair = binding.items(2);
                String name = pair.get(0).atom();
                if (!names.add(name) || values.bound(name) || steps.containsKey(name)) throw new Invalid();
                if (name.matches("\\?x[0-9]+")) {
                    pendingValues.put(name, asReal(values.value(pair.get(1))));
                } else if (name.matches("\\$x[0-9]+")) {
                    pendingValues.put(name, values.formula(pair.get(1)));
                } else if (name.matches("@x[0-9]+")) {
                    pendingSteps.put(name, step(pair.get(1)));
                } else throw new Invalid();
            }
            // SMT lets are parallel: no RHS can observe a newly introduced sibling.
            values.bindAll(pendingValues);
            steps.putAll(pendingSteps);
        }

        private Step step(Node node) {
            if (node.token() != null) {
                Step bound = steps.get(node.atom());
                if (bound == null) throw new Invalid();
                return bound;
            }
            if (!node.children().isEmpty() && node.children().getFirst().children() != null) {
                return farkas(node);
            }
            return switch (node.first()) {
                case "asserted" -> asserted(values.formula(node.items(2).get(1)));
                case "refl" -> reflexivity(node.items(2));
                case "symm" -> symmetry(node.items(3));
                case "trans", "trans*" -> transitivity(node);
                case "monotonicity" -> congruence(node);
                case "rewrite" -> rewrite(node.items(2));
                case "mp" -> modusPonens(node.items(4));
                case "unit-resolution" -> resolve(node);
                case "not-or-elim" -> notOrElimination(node.items(3));
                default -> throw new Invalid();
            };
        }

        /**
         * Bounded real-order contradiction. Each signed coefficient
         * must agree with the polarity of its actual premise. The resulting nonnegative
         * polynomial sum must be a strictly negative constant, or identically zero
         * despite a strictly positive summand.
         * The clause-only form proves the same contradiction on the complements of its literals,
         * without acquiring any asserted dependencies. For a bare arithmetic lemma with
         * explicit premises, try unit weights and then a bounded exact affine cancellation.
         */
        private Step farkas(Node node) {
            var parts = node.children();
            var header = parts.getFirst().children();
            Formula conclusion = values.formula(parts.getLast());
            boolean clauseOnly = parts.size() == 2 && conclusion instanceof Disjunction;
            List<Formula> literals = clauseOnly ? ((Disjunction) conclusion).operands() : List.of();
            int count = clauseOnly ? literals.size() : parts.size() - 2;
            if (count < 2 || count > 128 || header.size() < 3
                    || !header.get(0).is("_") || !header.get(1).is("th-lemma")
                    || !header.get(2).is("arith")
                    || !clauseOnly && conclusion != Truth.FALSE) throw new Invalid();
            boolean unitCombination = header.size() == 3 && !clauseOnly;
            if (!unitCombination && (header.size() != count + 4 || !header.get(3).is("farkas"))) {
                throw new Invalid();
            }
            var used = new BitSet();
            var directedTerms = new ArrayList<Real>();
            Real sum = null;
            boolean strict = false;
            for (int i = 0; i < count; i++) {
                Step premise = clauseOnly ? clauseComplement(literals.get(i)) : step(parts.get(i + 1));
                Formula formula = premise.conclusion();
                Node weight = unitCombination
                    ? new Node(formula instanceof Negation ? "-1" : "1", null)
                    : header.get(i + 4);
                String numeral = weight.atom();
                // Admit only small nonzero integer weights; other formats remain unsupported.
                if (!numeral.matches("-?[1-9][0-9]{0,5}")) throw new Invalid();
                boolean negative = numeral.startsWith("-");
                Order order;
                if (!negative && formula instanceof Order direct) {
                    order = direct;
                    strict |= direct.strict();
                } else if (negative && formula instanceof Negation negation
                        && negation.operand() instanceof Order reversed) {
                    order = reversed;
                    strict |= !reversed.strict();
                } else throw new Invalid();
                Real difference = values.difference(order.upper(), order.lower());
                Real term = values.product(asReal(values.value(weight)), difference);
                if (unitCombination) directedTerms.add(term);
                sum = sum == null ? term : values.sum(sum, term);
                used.or(premise.dependencies());
            }
            if (!rewrites.contradicts(sum, strict)
                    && !(unitCombination && rewrites.contradictsWithInferredWeights(directedTerms, strict))) throw new Invalid();
            return new Step(conclusion, used);
        }

        private Step clauseComplement(Formula literal) {
            Formula complement = literal instanceof Negation negation
                ? negation.operand() : values.negate(literal);
            return new Step(complement, new BitSet());
        }

        private Step asserted(Formula value) {
            Integer position = assertions.get(value);
            if (position == null) throw new Invalid();
            var used = new BitSet();
            used.set(position);
            return new Step(value, used);
        }

        private Step reflexivity(List<Node> nodes) {
            Equality equality = asEquality(values.formula(nodes.get(1)));
            if (!equality.left().equals(equality.right())) throw new Invalid();
            return new Step(equality, new BitSet());
        }

        private Step symmetry(List<Node> nodes) {
            Step source = step(nodes.get(1));
            Equality expected = asEquality(source.conclusion()).reverse();
            if (!expected.equals(values.formula(nodes.get(2)))) throw new Invalid();
            return new Step(expected, source.dependencies());
        }

        private Step transitivity(Node node) {
            var chain = node.children();
            if (chain.size() < 4 || node.head("trans") && chain.size() != 4) throw new Invalid();
            Step start = step(chain.get(1));
            Equality first = asEquality(start.conclusion());
            var used = (BitSet) start.dependencies().clone();
            Value end = first.right();
            for (int i = 2; i < chain.size() - 1; i++) {
                Step next = step(chain.get(i));
                Equality link = asEquality(next.conclusion());
                if (!end.equals(link.left())) throw new Invalid();
                end = link.right();
                used.or(next.dependencies());
            }
            Equality expected = values.equality(first.left(), end);
            if (!expected.equals(values.formula(chain.getLast()))) throw new Invalid();
            return new Step(expected, used);
        }

        private Step congruence(Node node) {
            var parts = node.children();
            if (parts.size() < 2) throw new Invalid();
            Equality result = asEquality(values.formula(parts.getLast()));
            if (!sameOperator(result.left(), result.right())) throw new Invalid();
            var left = arguments(result.left());
            var right = arguments(result.right());
            if (left.size() != right.size()) throw new Invalid();
            var covered = new BitSet();
            var used = new BitSet();
            for (int i = 1; i < parts.size() - 1; i++) {
                Step premise = step(parts.get(i));
                Equality equality = asEquality(premise.conclusion());
                boolean relevant = false;
                boolean newChange = false;
                for (int j = 0; j < left.size(); j++) {
                    if (equality.left().equals(left.get(j)) && equality.right().equals(right.get(j))) {
                        newChange |= !covered.get(j) && !left.get(j).equals(right.get(j));
                        covered.set(j);
                        relevant = true;
                    }
                }
                if (!relevant || !premise.dependencies().isEmpty() && !newChange) throw new Invalid();
                used.or(premise.dependencies());
            }
            for (int i = 0; i < left.size(); i++) {
                if (!left.get(i).equals(right.get(i)) && !covered.get(i)) throw new Invalid();
            }
            return new Step(result, used);
        }

        private Step rewrite(List<Node> nodes) {
            Equality result = asEquality(values.formula(nodes.get(1)));
            if (!rewrites.verifies(result)) throw new Invalid();
            return new Step(result, new BitSet());
        }

        private Step modusPonens(List<Node> nodes) {
            Step premise = step(nodes.get(1)), bridge = step(nodes.get(2));
            Equality implication = asEquality(bridge.conclusion());
            Formula result = values.formula(nodes.get(3));
            if (!implication.left().equals(premise.conclusion()) || !implication.right().equals(result)) throw new Invalid();
            return new Step(result, union(premise, bridge));
        }

        /** A negated disjunction entails the negation of each of its actual operands. */
        private Step notOrElimination(List<Node> nodes) {
            Step source = step(nodes.get(1));
            Formula result = values.formula(nodes.get(2));
            if (!(source.conclusion() instanceof Negation negation)
                    || !(negation.operand() instanceof Disjunction disjunction)
                    || disjunction.operands().stream().noneMatch(operand -> complements(operand, result))) {
                throw new Invalid();
            }
            return new Step(result, source.dependencies());
        }

        private Step resolve(Node node) {
            var nodes = node.children();
            if (nodes.size() < 4 || nodes.size() > 131) throw new Invalid();
            Step first = step(nodes.get(1));
            Formula result = values.formula(nodes.getLast());
            Step second = step(nodes.get(2));
            if (nodes.size() == 4) {
                if (complements(first.conclusion(), second.conclusion())) {
                    if (result != Truth.FALSE) throw new Invalid();
                    return new Step(result, union(first, second));
                }
            }
            if (!(first.conclusion() instanceof Disjunction clause)) throw new Invalid();
            var remaining = new ArrayList<>(clause.operands());
            var used = (BitSet) first.dependencies().clone();
            for (int i = 2; i < nodes.size() - 1; i++) {
                Step unit = i == 2 ? second : step(nodes.get(i));
                int matched = -1;
                for (int j = 0; j < remaining.size(); j++) {
                    if (complements(remaining.get(j), unit.conclusion())) {
                        matched = j;
                        break;
                    }
                }
                if (matched < 0) throw new Invalid();
                remaining.remove(matched);
                used.or(unit.dependencies());
            }
            boolean exact = switch (remaining.size()) {
                case 0 -> result == Truth.FALSE;
                case 1 -> result.equals(remaining.getFirst());
                default -> result instanceof Disjunction rest && rest.operands().equals(remaining);
            };
            if (!exact) throw new Invalid();
            return new Step(result, used);
        }

        private static BitSet union(Step first, Step second) {
            var result = (BitSet) first.dependencies().clone();
            result.or(second.dependencies());
            return result;
        }

        private static Equality asEquality(Formula formula) {
            if (!(formula instanceof Equality equality)) throw new Invalid();
            return equality;
        }
    }
}
