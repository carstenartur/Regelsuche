package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Finite rational periodic MPS synthesis, exact transfer contractions and all-length ground-state witnesses. */
public final class MatrixProductStates {
    private MatrixProductStates() {}
    /** Amplitude of word s_1...s_N is trace(A[s_1]...A[s_N]); tensors are real rational. */
    public record State(List<List<List<ExactRational>>> tensors) {
        public State {
            Objects.requireNonNull(tensors);
            if (tensors.isEmpty() || tensors.getFirst().isEmpty()) throw new IllegalArgumentException("EMPTY_MPS");
            int d = tensors.getFirst().size();
            var owned = new ArrayList<List<List<ExactRational>>>();
            for (var matrix : tensors) {
                if (matrix.size() != d) throw new IllegalArgumentException("MPS_SHAPE");
                for (var row : matrix) if (row.size() != d) throw new IllegalArgumentException("MPS_SHAPE");
                owned.add(QuantumMatrices.copy(matrix));
            }
            tensors = List.copyOf(owned);
        }
        public int bondDimension() { return tensors.getFirst().size(); }
    }
    public record Problem(LocalProjectorChains.Source chain, LocalProjectorChains.Certificate gap, State state, int length) {
        public Problem { Objects.requireNonNull(chain); Objects.requireNonNull(gap); Objects.requireNonNull(state); if (length < 2) throw new IllegalArgumentException("INVALID_LENGTH"); }
    }
    /** GroundWeightLower concerns projection onto the whole zero-energy space, not fidelity with a unique vector. */
    public record Certificate(Problem source, ExactRational normSquared, ExactRational unweightedEnergy,
                              ExactRational groundWeightLower) {
        public Certificate { Objects.requireNonNull(source); Objects.requireNonNull(normSquared); Objects.requireNonNull(unweightedEnergy); Objects.requireNonNull(groundWeightLower); }
    }
    public record Result(Optional<Certificate> certificate, String reason, long work) {}
    public record Request(LocalProjectorChains.Source chain, LocalProjectorChains.Certificate gap, int bondDimension,
                          List<ExactRational> alphabet, int length, ExactRational requiredGroundWeight) {
        public Request {
            Objects.requireNonNull(chain); Objects.requireNonNull(gap); alphabet = List.copyOf(alphabet); Objects.requireNonNull(requiredGroundWeight);
            if (bondDimension < 1 || alphabet.isEmpty() || length < 2 || requiredGroundWeight.signum() < 0 || requiredGroundWeight.compareTo(ONE) > 0)
                throw new IllegalArgumentException("INVALID_MPS_SEARCH");
        }
    }
    public record SearchResult(Optional<Certificate> certificate, boolean complete, String reason, long work, int candidatesChecked) {}
    /** The word prefix followed by repeatedSymbol has nonzero amplitude at every length >= minimumLength. */
    public record GroundFamily(LocalProjectorChains.Source chain, State state, List<Integer> prefix,
                               int repeatedSymbol, ExactRational multiplier, int minimumLength) {
        public GroundFamily { Objects.requireNonNull(chain); Objects.requireNonNull(state); prefix = List.copyOf(prefix); Objects.requireNonNull(multiplier); }
    }
    public record FamilyResult(Optional<GroundFamily> certificate, boolean complete, String reason, long work, int candidatesChecked) {}

    public static Result analyze(Problem problem, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(problem);
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = inputCells(problem);
            reserve(problem.state(), retained, work);
            validate(problem, work, cancellation, retained);
            var state = problem.state();
            int n = state.bondDimension() * state.bondDimension();
            var transfer = normTransfer(state, work);
            var norm = QuantumMatrices.trace(QuantumMatrices.power(transfer, problem.length(), work), work);
            if (norm.signum() <= 0) return new Result(Optional.empty(), "ZERO_STATE", work.used());
            var insertion = energyTransfer(problem, work);
            var energy = work.mul(integer(problem.length()), QuantumMatrices.trace(QuantumMatrices.multiply(insertion,
                QuantumMatrices.power(transfer, problem.length() - 2, work), work), work));
            var lower = groundBound(problem, norm, energy, work);
            var certificate = new Certificate(problem, norm, energy, lower);
            var checked = MatrixProductStateVerifier.verify(problem, certificate, work.remainingLimits(retained + 10L * QuantumMatrices.cells(n)), cancellation);
            work.chargeCompleted(checked.work());
            if (!checked.valid()) throw new CertificateWork.Stop("OUTPUT_" + checked.reason());
            work.charge(0);
            return new Result(Optional.of(certificate), "VERIFIED_TRANSFER_AND_GROUND_WEIGHT", work.used());
        } catch (CertificateWork.Stop stop) { return new Result(Optional.empty(), stop.getMessage(), work.used()); }
    }

    private static ExactRational[][] normTransfer(State state, CertificateWork work) {
        int b = state.bondDimension();
        var transfer = QuantumMatrices.zero(b * b, work);
        for (var tensor : state.tensors()) for (int row = 0; row < b * b; row++) for (int col = 0; col < b * b; col++)
            transfer[row][col] = work.add(transfer[row][col], work.mul(tensor.get(row / b).get(col / b), tensor.get(row % b).get(col % b)));
        return transfer;
    }

    private static ExactRational[][] energyTransfer(Problem problem, CertificateWork work) {
        var state = problem.state(); int b = state.bondDimension(); int d = state.tensors().size();
        var insertion = QuantumMatrices.zero(b * b, work);
        for (int s = 0; s < d * d; s++) for (int t = 0; t < d * d; t++) {
            var weight = work.check(problem.chain().localProjector().get(s).get(t));
            if (weight.isZero()) continue;
            var left = pairProduct(state, s, work); var right = pairProduct(state, t, work);
            addTensorProduct(insertion, left, right, weight, work);
        }
        return insertion;
    }

    private static ExactRational[][] pairProduct(State state, int pair, CertificateWork work) {
        int d = state.tensors().size();
        return QuantumMatrices.multiply(QuantumMatrices.array(state.tensors().get(pair / d), work),
            QuantumMatrices.array(state.tensors().get(pair % d), work), work);
    }

    private static void addTensorProduct(ExactRational[][] target, ExactRational[][] left, ExactRational[][] right,
            ExactRational weight, CertificateWork work) {
        int b = left.length;
        for (int row = 0; row < b * b; row++) for (int col = 0; col < b * b; col++)
            target[row][col] = work.add(target[row][col], work.mul(weight, work.mul(left[row / b][col / b], right[row % b][col % b])));
    }

    public static SearchResult search(Request request, int maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        int checked = 0;
        Certificate best = null;
        try {
            if (request.bondDimension() > 1000) throw new CertificateWork.Stop("TERM_LIMIT");
            long entries = (long) request.chain().onSiteDimension() * request.bondDimension() * request.bondDimension();
            long retained = 5 * entries + 2L * request.alphabet().size() + LocalProjectorChains.certificateCells(request.gap()) + 64;
            work.cells(retained);
            work.check(request.requiredGroundWeight()); for (var value : request.alphabet()) work.check(value);
            int[] indices = new int[(int) entries];
            boolean more = true;
            while (more) {
                work.charge(1);
                if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                var tensors = new ArrayList<List<List<ExactRational>>>();
                int position = 0;
                for (int s = 0; s < request.chain().onSiteDimension(); s++) {
                    var matrix = new ArrayList<List<ExactRational>>();
                    for (int i = 0; i < request.bondDimension(); i++) {
                        var row = new ArrayList<ExactRational>();
                        for (int j = 0; j < request.bondDimension(); j++) row.add(request.alphabet().get(indices[position++]));
                        matrix.add(row);
                    }
                    tensors.add(matrix);
                }
                var problem = new Problem(request.chain(), request.gap(), new State(tensors), request.length());
                var result = analyze(problem, work.remainingLimits(retained), cancellation);
                work.chargeCompleted(result.work());
                if (result.certificate().isEmpty() && !result.reason().equals("ZERO_STATE")) throw new CertificateWork.Stop(result.reason());
                if (result.certificate().isPresent()) {
                    var certificate = result.certificate().orElseThrow();
                    if (certificate.groundWeightLower().compareTo(request.requiredGroundWeight()) >= 0
                            && (best == null || certificate.groundWeightLower().compareTo(best.groundWeightLower()) > 0)) best = certificate;
                }
                checked++;
                more = advance(indices, request.alphabet().size(), work);
            }
            work.charge(0);
            return new SearchResult(Optional.ofNullable(best), true, "COMPLETE_TENSOR_GRAMMAR", work.used(), checked);
        } catch (CertificateWork.Stop stop) { return new SearchResult(Optional.ofNullable(best), false, stop.getMessage(), work.used(), checked); }
    }

    public static FamilyResult findGroundFamily(LocalProjectorChains.Source chain, State state,
            int maximumPrefixLength, int maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(chain); Objects.requireNonNull(state);
        if (maximumPrefixLength < 0 || maximumCandidates < 1) throw new IllegalArgumentException("INVALID_FAMILY_SEARCH");
        var work = new CertificateWork(limits, cancellation);
        int[] checked = {0};
        try {
            long retained = stateCells(state) + QuantumMatrices.cells(chain.localProjector().size()) + maximumPrefixLength + 32L;
            reserve(state, retained, work);
            validateState(chain, state, work);
            QuantumMatrices.validateProjector(chain, work);
            for (int size = 0; size <= maximumPrefixLength; size++) {
                int[] word = new int[size]; boolean more = true;
                while (more) {
                    var result = wordWitness(chain, state, word, maximumCandidates, checked, retained, work, cancellation);
                    if (result != null) return result;
                    more = advance(word, state.tensors().size(), work);
                }
            }
            return new FamilyResult(Optional.empty(), true, "NO_WORD_RECURRENCE_IN_GRAMMAR", work.used(), checked[0]);
        } catch (CertificateWork.Stop stop) { return new FamilyResult(Optional.empty(), false, stop.getMessage(), work.used(), checked[0]); }
    }

    private static FamilyResult wordWitness(LocalProjectorChains.Source chain, State state, int[] word,
            int maximumCandidates, int[] checked, long retained, CertificateWork work, BooleanSupplier cancellation) {
        var prefix = new ArrayList<Integer>();
        var product = QuantumMatrices.zero(state.bondDimension(), work);
        for (int i = 0; i < product.length; i++) product[i][i] = ONE;
        for (int symbol : word) { prefix.add(symbol); product = QuantumMatrices.multiply(product, QuantumMatrices.array(state.tensors().get(symbol), work), work); }
        for (int symbol = 0; symbol < state.tensors().size(); symbol++) {
            if (checked[0] == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            checked[0]++; work.charge(1);
            if (QuantumMatrices.trace(product, work).isZero()) continue;
            var extended = QuantumMatrices.multiply(product, QuantumMatrices.array(state.tensors().get(symbol), work), work);
            var multiplier = proposedMultiplier(product, extended, work);
            if (multiplier == null || multiplier.isZero()) continue;
            var proposed = new GroundFamily(chain, state, prefix, symbol, multiplier, Math.max(2, word.length));
            var verified = MatrixProductStateVerifier.verifyGroundFamily(chain, state, proposed, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(verified.work());
            if (verified.valid()) return new FamilyResult(Optional.of(proposed), false, "VERIFIED_ALL_LENGTHS_WITNESS", work.used(), checked[0]);
            if (verified.reason().equals("LOCAL_ANNIHILATION_FAILED")) return new FamilyResult(Optional.empty(), true, verified.reason(), work.used(), checked[0]);
            if (!verified.reason().equals("INVALID_WORD_RECURRENCE")) throw new CertificateWork.Stop(verified.reason());
        }
        return null;
    }

    private static ExactRational proposedMultiplier(ExactRational[][] product, ExactRational[][] extended, CertificateWork work) {
        for (int i = 0; i < product.length; i++) for (int j = 0; j < product.length; j++) {
            work.charge(1);
            if (!product[i][j].isZero()) return work.div(extended[i][j], product[i][j]);
        }
        return null;
    }

    static long stateCells(State state) { return (long) state.tensors().size() * QuantumMatrices.cells(state.bondDimension()); }
    static long inputCells(Problem problem) { return stateCells(problem.state()) + LocalProjectorChains.certificateCells(problem.gap()) + QuantumMatrices.cells(problem.chain().localProjector().size()) + 32; }
    static void reserve(State state, long retained, CertificateWork work) {
        int b = state.bondDimension();
        if ((long) b * b > 1_000_000) throw new CertificateWork.Stop("TERM_LIMIT");
        work.cells(retained + 24L * QuantumMatrices.cells(b * b) + 10L * QuantumMatrices.cells(b));
    }
    static void validateState(LocalProjectorChains.Source chain, State state, CertificateWork work) {
        if (state.tensors().size() != chain.onSiteDimension()) throw new CertificateWork.Stop("PHYSICAL_DIMENSION_MISMATCH");
        for (var matrix : state.tensors()) for (var row : matrix) for (var value : row) work.check(value);
    }
    static void validate(Problem problem, CertificateWork work, BooleanSupplier cancellation, long retained) {
        validateState(problem.chain(), problem.state(), work);
        if (problem.length() < problem.gap().minimumLength()) throw new CertificateWork.Stop("LENGTH_OUTSIDE_GAP_CERTIFICATE");
        var checked = LocalProjectorChainVerifier.verify(problem.chain(), problem.gap(), work.remainingLimits(retained), cancellation);
        work.chargeCompleted(checked.work());
        if (!checked.valid()) throw new CertificateWork.Stop("GAP_" + checked.reason());
    }
    static ExactRational groundBound(Problem problem, ExactRational norm, ExactRational energy, CertificateWork work) {
        if (energy.signum() < 0) throw new CertificateWork.Stop("NEGATIVE_ENERGY");
        var lower = work.sub(ONE, work.div(work.mul(problem.chain().upperCoupling(), energy), work.mul(problem.gap().uniformGap(), norm)));
        return lower.signum() < 0 ? ZERO : lower;
    }
    private static boolean advance(int[] indices, int radix, CertificateWork work) {
        for (int i = indices.length - 1; i >= 0; i--) { work.charge(1); if (++indices[i] < radix) return true; indices[i] = 0; }
        return false;
    }
}
