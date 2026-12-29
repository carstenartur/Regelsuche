import Mathlib.Analysis.SpecialFunctions.Log.Basic
import Mathlib.NumberTheory.Harmonic.EulerMascheroni
import Mathlib.NumberTheory.PrimeCounting
import Mathlib.Tactic.FieldSimp
import Mathlib.Tactic.Linarith
import Mathlib.Tactic.Positivity
import Mathlib.Tactic.Ring
import Mathlib.Data.Int.ModEq
import Mathlib.Data.Nat.Totient

/-! A relative survivor bound for signed intervals, using Banthia v0.3.0.
The proof is independent of the discrete demonstration in Relative.lean.
Run inside survivors/quantitative with the pinned Lake project. -/

open Real Filter Finset
open scoped Classical
noncomputable section
namespace RelativeCount

def density (s : Finset ℕ) : ℝ := ∏ p ∈ s, (1 - (p : ℝ)⁻¹)

def remaining (Y : ℕ) (P : Finset ℕ) (r : ℕ → ℕ) : Finset ℕ :=
  (range Y).filter fun n => ∀ p ∈ P, n % p ≠ r p % p

def Absolute : Prop :=
  ∃ c : ℝ, 0 < c ∧ ∀ᶠ Y : ℕ in atTop, ∀ P : Finset ℕ, (∀ p ∈ P, p.Prime) →
    (P.card : ℝ) ≤ √(Y : ℝ) * exp (c * log (log Y)^2) → ∀ r : ℕ → ℕ,
    c * Y * log (log Y)^2 / log Y^2 ≤ ((remaining Y P r).card : ℝ)

def Mertens : Prop :=
  ∀ᶠ x : ℝ in atTop,
    |log (density (Nat.primesLE ⌊x⌋₊)) - (-log (log x) - eulerMascheroniConstant)| ≤ 6 / log x

private theorem product_range (T : Finset ℕ) (hp : ∀ p ∈ T, Nat.Prime p) :
    0 < density T ∧ density T ≤ 1 := by
  have pos (p) (h : p ∈ T) : 0 < 1 - (p : ℝ)⁻¹ := by
    have e : (1 : ℝ) < p := by exact_mod_cast (hp p h).one_lt
    exact sub_pos.mpr (inv_lt_one_of_one_lt₀ e)
  exact ⟨prod_pos pos, prod_le_one₀ (fun p h => (pos p h).le)
    (fun p _ => sub_le_self _ (by positivity))⟩

def count (Y m : ℕ) (b : ℤ) : ℕ :=
  ((range Y).filter fun i : ℕ => Nat.Coprime (b + (i : ℤ)).natAbs m).card

private theorem mass (s : Finset ℕ) (p : ℕ) (hp : 0 < p) :
    (∑ i ∈ range p, (((s.filter fun x => x % p ≠ i).card) : ℝ)) =
      (s.card : ℝ) * ((p : ℝ) - 1) := by
  simp only [Finset.natCast_card_filter]
  rw [sum_comm]
  have each (x : ℕ) :
      (∑ i ∈ range p, if x % p ≠ i then (1 : ℝ) else 0) = (p : ℝ) - 1 := by
    have e (i : ℕ) : (if x % p ≠ i then (1 : ℝ) else 0) =
        1 - (if x % p = i then 1 else 0) := by
      by_cases h : x % p = i <;> simp [h]
    simp_rw [e]
    rw [sum_sub_distrib, sum_ite_eq_of_mem _ _ (fun _ => (1 : ℝ)) (mem_range.mpr (Nat.mod_lt x hp))]
    simp
  simp_rw [each]
  simp [mul_sub]

/-- Average one artificial class at a time. No pointwise independence. -/
theorem average (Q s : Finset ℕ) (B : ℝ) (prime : ∀ p ∈ Q, Nat.Prime p)
    (lower : ∀ r : ℕ → ℕ, B ≤
      ((s.filter fun x => ∀ p ∈ Q, x % p ≠ r p % p).card : ℝ)) :
    B ≤ s.card * density Q := by
  induction Q using Finset.induction_on generalizing s with
  | empty => simpa [density] using lower (fun _ => 0)
  | @insert p Q fresh ih =>
    have hp := (prime p (mem_insert_self _ _)).pos
    have hp' : (0 : ℝ) < p := by exact_mod_cast hp
    have step (i : ℕ) (hi : i ∈ range p) :
        B ≤ ((s.filter fun x => x % p ≠ i).card : ℝ) * density Q := by
      apply ih _ (fun q hq => prime q (mem_insert_of_mem hq))
      intro r
      refine (lower (Function.update r p i)).trans (Nat.cast_le.mpr (card_le_card ?_))
      intro x hx
      obtain ⟨xs, all⟩ := mem_filter.mp hx
      refine mem_filter.mpr ⟨mem_filter.mpr ⟨xs, ?_⟩, ?_⟩
      · simpa only [Function.update_self, Nat.mod_eq_of_lt (mem_range.mp hi)] using
          all p (mem_insert_self _ _)
      · intro q hq
        have ne : q ≠ p := by rintro rfl; contradiction
        simpa only [Function.update_of_ne ne] using all q (mem_insert_of_mem hq)
    have h := sum_le_sum step
    rw [sum_const, card_range, nsmul_eq_mul, ← sum_mul, mass s p hp] at h
    apply le_of_mul_le_mul_left _ hp'
    refine h.trans_eq ?_
    unfold density
    rw [prod_insert fresh]
    field_simp

/-- The excluded index for a genuine divisor is -b modulo p. -/
private theorem actual (m Y : ℕ) (hm : 0 < m) (b : ℤ) (Q : Finset ℕ)
    (disj : Disjoint Q m.primeFactors) (r : ℕ → ℕ) :
    ∃ a : ℕ → ℕ, remaining Y (m.primeFactors ∪ Q) a ⊆
      ((range Y).filter fun i : ℕ => Nat.Coprime (b + (i : ℤ)).natAbs m).filter
        fun i => ∀ p ∈ Q, i % p ≠ r p % p := by
  let a : ℕ → ℕ := fun p => if p ∈ Q then r p else (-b % (p : ℤ)).toNat
  refine ⟨a, ?_⟩
  intro i hi
  obtain ⟨iy, avoid⟩ := mem_filter.mp hi
  refine mem_filter.mpr ⟨mem_filter.mpr ⟨iy, ?_⟩, ?_⟩
  · apply Nat.coprime_of_dvd
    intro p hp hpi hpm
    have hd := hp.mem_primeFactors hpm hm.ne'
    have hq : p ∉ Q := fun h => Finset.disjoint_left.mp disj h hd
    apply avoid p (mem_union_left _ hd)
    change i ≡ a p [MOD p]
    apply Int.natCast_modEq_iff.mp
    have hpos : (p : ℤ) ≠ 0 := by exact_mod_cast hp.ne_zero
    have hdvd := Int.natCast_dvd.mpr hpi
    have he : (-b) ≡ (i : ℤ) [ZMOD (p : ℤ)] := by
      rw [Int.modEq_iff_dvd, sub_neg_eq_add, add_comm]
      exact hdvd
    simp only [a, ite_eq_right hq, Int.toNat_of_nonneg (Int.emod_nonneg (-b) hpos)]
    exact he.symm.trans (by simp [Int.ModEq])
  · intro p hp
    simpa only [a, ite_eq_left hp] using avoid p (mem_union_right _ hp)

/-- Mertens' estimate from the imported proof gives the one-sided bound
    needed here, since the Euler–Mascheroni constant exceeds 1/2. -/
theorem smallProduct (input : Mertens) : ∀ᶠ Y : ℕ in atTop,
    density (Nat.primesLE ⌊√(Y : ℝ)⌋₊) * log Y ≤ 2 := by
  have grow : Tendsto (fun Y : ℕ => √(Y : ℝ)) atTop atTop :=
    Real.tendsto_sqrt_atTop.comp tendsto_natCast_atTop_atTop
  filter_upwards [grow.eventually input,
    (tendsto_log_atTop.comp grow).eventually_ge_atTop 12] with Y raw big
  let T := Nat.primesLE ⌊√(Y : ℝ)⌋₊
  change 12 ≤ log (√(Y : ℝ)) at big
  have ht : 0 < log (√(Y : ℝ)) := by linarith
  have hd : 0 < density T :=
    (product_range T (fun _ h => Nat.prime_of_mem_primesLE h)).1
  have est := (abs_le.mp raw).2
  change log (density T) - (-log (log (√(Y : ℝ))) - eulerMascheroniConstant) ≤
    6 / log (√(Y : ℝ)) at est
  have tail : 6 / log (√(Y : ℝ)) ≤ 1 / 2 :=
    (div_le_iff₀ ht).mpr (by linarith)
  have bound : density T * log (√(Y : ℝ)) ≤ 1 := by
    apply (Real.log_le_log_iff (mul_pos hd ht) zero_lt_one).mp
    rw [log_mul hd.ne' ht.ne', log_one]
    linarith only [est, tail, Real.one_half_lt_eulerMascheroniConstant]
  rw [Real.log_sqrt (by positivity : 0 ≤ (Y : ℝ))] at bound
  change density T * log Y ≤ 2
  linarith only [bound]

theorem comparison (m : ℕ) (hm : 0 < m) (T : Finset ℕ)
    (ht : ∀ p ∈ T, Nat.Prime p) :
    density (T \ m.primeFactors) * ((m.totient : ℝ) / m) ≤ density T := by
  have htote : (m.totient : ℝ) = m * density m.primeFactors := by
    simpa [density] using congrArg (fun q : ℚ => (q : ℝ)) (Nat.totient_eq_mul_prod_factors m)
  have hm' : (0 : ℝ) < m := by exact_mod_cast hm
  rw [htote, mul_div_cancel_left₀ _ hm'.ne']
  have same : T \ m.primeFactors ∪ m.primeFactors = m.primeFactors \ T ∪ T := by
    rw [sdiff_union_self_eq_union, sdiff_union_self_eq_union, union_comm]
  have extra : density (m.primeFactors \ T) ≤ 1 :=
    (product_range _ (fun _ h => Nat.prime_of_mem_primeFactors (mem_sdiff.mp h).1)).2
  have hpos : 0 < density T := (product_range T ht).1
  refine le_trans ?_ (mul_le_of_le_one_left hpos.le extra)
  unfold density
  rw [← prod_union sdiff_disjoint, same, prod_union sdiff_disjoint]

private theorem budget {c L R k q : ℝ} (hc : 0 < c) (hr : 0 ≤ R)
    (hl : 1 ≤ L) (hb : 2 / c ≤ L)
    (hk : k ≤ R * exp (c / 2 * L^2)) (hq : q ≤ R) :
    k + q ≤ R * exp (c * L^2) := by
  have hx : 1 ≤ c / 2 * L^2 := by
    have e := (div_le_iff₀ hc).mp hb
    nlinarith only [e, mul_le_mul_of_nonneg_left (show L ≤ L^2 by nlinarith) hc.le]
  have two : 2 ≤ exp (c / 2 * L^2) := by linarith [Real.add_one_le_exp (c / 2 * L^2)]
  refine (add_le_add hk hq).trans ?_
  rw [show c * L^2 = c / 2 * L^2 + c / 2 * L^2 by ring, exp_add, ← mul_add_one]
  exact mul_le_mul_of_nonneg_left (by nlinarith only [two]) hr

private theorem finish {B d e n L : ℝ} (hd : 0 ≤ d) (hn : 0 ≤ n) (hl : 0 < L)
    (low : B ≤ n * e) (high : e * d * L ≤ 2) :
    B * d * L ≤ n * 2 := by
  calc
    _ ≤ n * e * d * L := mul_le_mul_of_nonneg_right
      (mul_le_mul_of_nonneg_right low hd) hl.le
    _ = n * (e * d * L) := by ring
    _ ≤ _ := mul_le_mul_of_nonneg_left high hn

/-- Uniform in every positive modulus and every signed interval start.
    One and the same absolute constant works in both places. -/
theorem relativeOf (input : Absolute) (mertens : Mertens) :
    ∃ a : ℝ, 0 < a ∧ ∀ᶠ Y : ℕ in atTop, ∀ m : ℕ, 0 < m →
      (m.primeFactors.card : ℝ) ≤ √(Y : ℝ) * exp (a * log (log Y)^2) →
      ∀ b : ℤ, a * Y * ((m.totient : ℝ) / m) * log (log Y)^2 / log Y ≤
        (count Y m b : ℝ) := by
  have log_budget_limit : Tendsto (fun Y : ℕ => log Y) atTop atTop :=
    tendsto_log_atTop.comp tendsto_natCast_atTop_atTop
  have loglog_budget_limit : Tendsto (fun Y : ℕ => log (log Y)) atTop atTop :=
    tendsto_log_atTop.comp log_budget_limit
  obtain ⟨c, hc, hs⟩ := input
  refine ⟨c / 2, half_pos hc, ?_⟩
  filter_upwards [hs, smallProduct mertens, log_budget_limit.eventually_gt_atTop 0,
    loglog_budget_limit.eventually_ge_atTop 1,
    loglog_budget_limit.eventually_ge_atTop (2 / c)] with Y sieve small hl hu hb
  intro m hm hk b
  let T := Nat.primesLE ⌊√(Y : ℝ)⌋₊
  let Q := T \ m.primeFactors
  have ht : ∀ p ∈ T, Nat.Prime p := fun _ h => Nat.prime_of_mem_primesLE h
  have hq : ∀ p ∈ Q, Nat.Prime p := fun p h => ht p (mem_sdiff.mp h).1
  have size : (Q.card : ℝ) ≤ √(Y : ℝ) := by
    have sub : Q ⊆ Icc 1 ⌊√(Y : ℝ)⌋₊ := by
      intro p hp
      exact mem_Icc.mpr ⟨(hq p hp).pos, (Nat.mem_primesLE.mp (mem_sdiff.mp hp).1).1⟩
    have sc := card_le_card sub
    rw [Nat.card_Icc, Nat.add_sub_cancel] at sc
    exact (Nat.cast_le.mpr sc).trans (Nat.floor_le (Real.sqrt_nonneg _))
  have cap : ((m.primeFactors ∪ Q).card : ℝ) ≤ √(Y : ℝ) * exp (c * log (log Y)^2) := by
    refine le_trans ?_ (budget hc (Real.sqrt_nonneg _) hu hb hk size)
    exact_mod_cast card_union_le m.primeFactors Q
  have hp : ∀ p ∈ m.primeFactors ∪ Q, Nat.Prime p := by
    intro p h
    exact (mem_union.mp h).elim Nat.prime_of_mem_primeFactors (hq p)
  have low : c * Y * log (log Y)^2 / log Y^2 ≤ (count Y m b : ℝ) * density Q := by
    unfold count
    apply average _ _ _ hq
    intro r
    obtain ⟨a, sub⟩ := actual m Y hm b Q sdiff_disjoint r
    exact (sieve _ hp cap a).trans (Nat.cast_le.mpr (card_le_card sub))
  have high := (mul_le_mul_of_nonneg_right (comparison m hm T ht) hl.le).trans small
  have key := finish (d := (m.totient : ℝ) / m) (n := (count Y m b : ℝ))
    (by positivity) (by positivity) hl low high
  refine le_trans ?_ (show (count Y m b : ℝ) * 2 / 2 ≤ count Y m b by linarith)
  refine le_trans ?_ (div_le_div_of_nonneg_right key (by norm_num : (0 : ℝ) ≤ 2))
  apply le_of_eq
  field_simp

#print axioms relativeOf
end RelativeCount
