import Sieve632

/-! Relate the half-unit computation to increasing admissible tuples in
    the original units. The sole mathematical input is the table of
    earlier smaller lower bounds. No assumption concerns size 632. -/
set_option autoImplicit false
set_option maxHeartbeats 3000000
namespace FiniteSieve.Blocks

def trial (p : Nat) : Bool :=
  decide (2 ≤ p) && (List.range p).all fun d => decide (d < 2 ∨ p % d ≠ 0)

def Increasing (y : Nat → Nat) (k : Nat) : Prop :=
  ∀ i j, i < j → j < k → y i < y j

def Admissible (y : Nat → Nat) (k : Nat) : Prop :=
  ∀ p : Nat, trial p = true → ∃ v, v < p ∧ ∀ i, i < k → y i % p ≠ v

def Lower (k d : Nat) : Prop :=
  ∀ y : Nat → Nat, Increasing y k → Admissible y k → y 0 + d ≤ y (k-1)

/-- For each nontrivial entry of the indicated table, assumed in ordinary units. -/
def Historical : Prop :=
  ∀ s : Nat, s+1 < B.size → 0 < atD B (s+1) → Lower (s+1) (2 * atD B (s+1))

theorem inputSize : B.size = 386 := by native_decide

theorem block (hist : Historical) {y : Nat → Nat} (inc : Increasing y 632)
    (adm : Admissible y 632) (i s : Nat) (hi : i+s < 632) :
    y i + 2 * atD B (s+1) ≤ y (i+s) := by
  have monotone : y i ≤ y (i+s) := by
    by_cases h : s = 0
    · simp [h]
    · exact Nat.le_of_lt (inc _ _ (by omega) hi)
  by_cases pos : 0 < atD B (s+1)
  · have inrange : s+1 < B.size := by
      apply Nat.lt_of_not_ge
      intro ge
      simp [atD, Array.getElem?_eq_none ge] at pos
    let z := fun j => y (i+j)
    have subInc : Increasing z (s+1) := by
      intro a b hab hb
      exact inc (i+a) (i+b) (by omega) (by omega)
    have subAdm : Admissible z (s+1) := by
      intro p hp
      obtain ⟨v,hv,avoid⟩ := adm p hp
      exact ⟨v,hv,fun j hj => avoid (i+j) (by omega)⟩
    exact hist s inrange pos z subInc subAdm
  · omega

theorem primeList : mods.all trial = true := by native_decide

/-- Translation and multiplication by two permute the classes of each odd modulus. -/
theorem onto : mods.all (fun p => (List.range p).all fun a =>
    (List.range p).all fun v => (List.range p).any fun r =>
      decide ((a + 2*r) % p = v)) = true := by native_decide

def half (y : Nat → Nat) (i : Nat) := (y i - y 0)/2

theorem recover {y : Nat → Nat} (inc : Increasing y 632) (adm : Admissible y 632)
    (i : Nat) (hi : i < 632) : y i = y 0 + 2 * half y i := by
  obtain ⟨v,hv,avoid⟩ := adm 2 (by decide)
  have a := avoid 0 (by decide)
  have b := avoid i hi
  have le : y 0 ≤ y i := by
    by_cases e : i = 0
    · simp [e]
    · exact Nat.le_of_lt (inc _ _ (by omega) hi)
  unfold half
  omega

theorem omitHalf {y : Nat → Nat} (inc : Increasing y 632)
    (adm : Admissible y 632) : Omit (half y) := by
  intro p hp
  have prim := List.all_eq_true.mp primeList p hp
  obtain ⟨v,hv,avoid⟩ := adm p prim
  have one := List.all_eq_true.mp onto p hp
  have two := List.all_eq_true.mp one (y 0 % p)
    (List.mem_range.mpr (Nat.mod_lt _ (by omega)))
  have three := List.all_eq_true.mp two v (List.mem_range.mpr hv)
  obtain ⟨r,hr,hit⟩ := List.any_eq_true.mp three
  have eq : (y 0 % p + 2*r) % p = v := of_decide_eq_true hit
  refine ⟨r,List.mem_range.mp hr,?_⟩
  intro i hi heq
  apply avoid i hi
  rw [recover inc adm i hi]
  calc
    (y 0 + 2 * half y i) % p = (y 0 % p + (2 * half y i) % p) % p :=
      Nat.add_mod _ _ _
    _ = (y 0 % p + (2 * r) % p) % p := by
      have m : (2 * half y i) % p = (2 * r) % p := by
        calc
          _ = (2 % p * (half y i % p)) % p := Nat.mul_mod _ _ _
          _ = (2 % p * (r % p)) % p := by rw [heq, Nat.mod_eq_of_lt (List.mem_range.mp hr)]
          _ = (2*r) % p := (Nat.mul_mod _ _ _).symm
      rw [m]
    _ = (y 0 % p + 2*r) % p := by
      have z := Nat.add_mod (y 0 % p) (2*r) p
      rw [Nat.mod_mod] at z
      exact z.symm
    _ = v := eq

theorem originalUnits (check : search 15 mods 0 = true) (hist : Historical) :
    Lower 632 4278 := by
  intro y inc adm
  have missing := omitHalf inc adm
  have h : Base (half y) := by
    constructor
    · simp [half]
    · intro i j hij hj
      have a := recover inc adm i (by omega)
      have b := recover inc adm j hj
      have c := inc i j hij hj
      omega
    · intro i s hi
      have a := recover inc adm i (by omega)
      have b := recover inc adm (i+s) hi
      have c := block hist inc adm i s hi
      change half y i + atD B (s+1) ≤ half y (i+s)
      omega
    · intro p hp
      apply missing
      change p ∈ [3,5,7,11,13,17,19,23,29,31,37,41,43] ++ [47]
      exact List.mem_append_left _ hp
  have bound := finish check (half y) h (missing 47 (by decide))
  have recov := recover inc adm 631 (by decide)
  change y 0 + 4278 ≤ y 631
  omega

#print axioms originalUnits
end FiniteSieve.Blocks
