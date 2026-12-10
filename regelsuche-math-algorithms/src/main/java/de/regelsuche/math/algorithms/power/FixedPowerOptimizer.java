package de.regelsuche.math.algorithms.power;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.function.BooleanSupplier;
import java.math.BigInteger;
import java.util.*;

/** Bounded addition-chain synthesis for fixed exponents. Search proposes a schedule without assuming an algebra. */
public final class FixedPowerOptimizer {
    public record SearchResult(Optional<FixedPowerPlan> plan,String reason,long work) { }
    /** Exact structural measurements of one independently checked candidate. */
    public record CandidateCost(int width, int multiplications, int squares, int liveSlots, BigInteger score) { }
    /** A resource stop may retain a fully checked winner. complete concerns only the
     * requested widths; it does not claim optimality over arbitrary addition chains.
     */
    public record SelectionResult(Optional<FixedPowerPlan> plan, Optional<CandidateCost> selectedCost,
            List<CandidateCost> candidates, boolean complete, String reason, long work) {
        public SelectionResult { candidates = List.copyOf(candidates); }
        public int selectedWidth() { return selectedCost.map(CandidateCost::width).orElse(0); }
    }

    /** Compare binary with widths 2..maximumWindowWidth using one budget and deadline.
     * Every returned plan has passed the independent exponent checker under the explicit
     * monoid premise. Equal scores keep the earlier width, so binary wins a tie.
     * Model costs do not predict a backend speedup. The caller must additionally establish
     * that a supplied specialized square agrees with multiplication by itself.
     */
    public SelectionResult searchBest(BigInteger exponent, int maximumWindowWidth, FixedPowerCostModel costs,
            boolean totalAssociativeMultiplicationWithIdentity, IterationLimits budget,
            BooleanSupplier cancellation) {
        return FixedPowerPortfolio.select(exponent, maximumWindowWidth, costs,
                totalAssociativeMultiplicationWithIdentity, budget, cancellation);
    }

    public SearchResult search(BigInteger exponent,IterationLimits budget,BooleanSupplier cancellation) {
        var work=new PowerWork(budget,cancellation);
        try { return new SearchResult(Optional.of(synthesize(exponent,work)),"CANDIDATE",work.used); }
        catch(PowerWork.Unavailable stop) { return new SearchResult(Optional.empty(),stop.getMessage(),work.used); }
    }
    /** Proposes a sliding-window chain for a public exponent. Width one uses the binary plan. */
    public SearchResult searchWindowed(BigInteger exponent, int width, IterationLimits budget,
            BooleanSupplier cancellation) {
        if (width < 1 || width > 6) throw new IllegalArgumentException("window width must be 1..6");
        if (width == 1) return search(exponent, budget, cancellation);
        var work = new PowerWork(budget, cancellation);
        try {
            return new SearchResult(Optional.of(windowed(exponent, width, work)), "CANDIDATE", work.used);
        } catch (PowerWork.Unavailable stop) {
            return new SearchResult(Optional.empty(), stop.getMessage(), work.used);
        }
    }

    /** Conservative peak live cells for callers sharing a cell budget with other work.
     * The ordinary search limit counts emitted steps. Its window table and plan transport
     * need separate storage even when the exponent emits no steps.
     */
    public static long maximumSynthesisCells(BigInteger exponent, int width) {
        FixedPowerPlan.boundedExponent(exponent);
        if (width < 1 || width > 6) throw new IllegalArgumentException("window width must be 1..6");
        int bits = exponent.bitLength();
        int table = width == 1 ? 0 : 1 << (width - 1);
        if (bits <= 1) return table;
        // At most a square and a multiply per bit, plus one step per odd-table entry.
        int steps = Math.min(FixedPowerPlan.MAX_STEPS, 2 * bits + table);
        // Includes step records, both growing ArrayLists (initial capacity ten),
        // their spare capacity, and temporary and final immutable snapshot arrays.
        return table + 6L * Math.max(10, steps);
    }

    static FixedPowerPlan windowed(BigInteger exponent, int width, PowerWork work) {
        work.exponent(exponent);
        var steps = new ArrayList<FixedPowerPlan.Multiplication>();
        // odd[k] is the node for base^(2k+1). Build only as far as the actual windows require.
        int tableSize = 1 << (width - 1);
        work.charge(tableSize);
        int[] odd = new int[tableSize];
        odd[0] = 1;
        int lastOdd = 0;
        int square = 0;
        int result = 0;
        for (int bit = exponent.bitLength() - 1; bit >= 0;) {
            work.charge(1);
            if (!exponent.testBit(bit)) {
                result = append(steps, result, result, work);
                bit--;
                continue;
            }
            int low = Math.max(0, bit - width + 1);
            work.charge(2L * (bit - low + 1));
            while (!exponent.testBit(low)) low++;
            int window = 0;
            for (int i = bit; i >= low; i--) window = 2 * window + (exponent.testBit(i) ? 1 : 0);
            int index = window / 2;
            if (index > lastOdd && lastOdd == 0) square = append(steps, 1, 1, work);
            while (lastOdd < index) {
                odd[lastOdd + 1] = append(steps, odd[lastOdd], square, work);
                lastOdd++;
            }
            if (result == 0) {
                result = odd[index];
            } else {
                for (int i = bit; i >= low; i--) result = append(steps, result, result, work);
                result = append(steps, result, odd[index], work);
            }
            bit = low - 1;
        }
        work.charge(1L + steps.size());
        return new FixedPowerPlan(exponent, steps, result);
    }

    static FixedPowerPlan synthesize(BigInteger exponent,PowerWork work) {
        work.exponent(exponent);
        var steps=new ArrayList<FixedPowerPlan.Multiplication>();
        int result=exponent.signum()==0 ? 0 : 1;
        for(int bit=exponent.bitLength()-2;bit>=0;bit--) {
            result=append(steps,result,result,work);
            work.charge(1);
            if(exponent.testBit(bit)) result=append(steps,result,1,work);
        }
        work.charge(1L+steps.size()); // bounded constructor transport is included in this request's debit
        return new FixedPowerPlan(exponent,steps,result);
    }
    private static int append(List<FixedPowerPlan.Multiplication> steps,int left,int right,PowerWork work) {
        work.charge(1);
        if(steps.size()>=FixedPowerPlan.MAX_STEPS || steps.size()>=work.budget.maximumTerms()) throw new PowerWork.Unavailable("STATE_LIMIT");
        steps.add(new FixedPowerPlan.Multiplication(left,right));
        return steps.size()+1;
    }
}
