import Solution
import JacobsthalStrongProduct
import RelativeTransfer

/-! Discharge both analytic inputs with the pinned quantitative project. -/
open Real Filter Finset Jacobsthal.Signed.Boundary.Linear
namespace RelativeCount

theorem relative :
    ∃ a : ℝ, 0 < a ∧ ∀ᶠ Y : ℕ in atTop, ∀ m : ℕ, 0 < m →
      (m.primeFactors.card : ℝ) ≤ √(Y : ℝ) * exp (a * log (log Y)^2) →
      ∀ b : ℤ, a * Y * ((m.totient : ℝ) / m) * log (log Y)^2 / log Y ≤
        (count Y m b : ℝ) := by
  apply relativeOf
  · exact IntervalRate.arbitrary_of_beyond BanksFordTao.survivor_count
  · simpa only [Mertens, density, pow_one] using precise_log 1

#print axioms relative
end RelativeCount
