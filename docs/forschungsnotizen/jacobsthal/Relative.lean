import Std

/-! Exact finite transfer for a uniform lower bound under residue deletions.
    No independence hypothesis on the points of the initial list. -/
namespace RelativeSieve

def total (f : Nat → Nat) : Nat → Nat
  | 0 => 0
  | n+1 => total f n + f n

private theorem lower (f : Nat → Nat) (k n : Nat)
    (h : ∀ i < n, k ≤ f i) : n*k ≤ total f n := by
  induction n with
  | zero => simp [total]
  | succ n ih =>
    rw [Nat.succ_mul, total]
    exact Nat.add_le_add (ih fun i hi => h i (by omega)) (h n (by omega))

private theorem scale (f : Nat → Nat) (k n : Nat) :
    total (fun i => f i * k) n = total f n * k := by
  induction n with
  | zero => simp [total]
  | succ n ih => simp only [total, ih, Nat.add_mul]

private theorem oneMissing (a n : Nat) :
    total (fun i => if a = i then 0 else 1) n = if a < n then n-1 else n := by
  induction n with
  | zero => simp [total]
  | succ n ih =>
    rw [total, ih]
    split <;> split <;> split <;> omega

def dropClass (xs : List Nat) (p i : Nat) :=
  xs.filter fun x => x % p != i

private theorem mass (xs : List Nat) (p : Nat) (hp : 0 < p) :
    total (fun i => (dropClass xs p i).length) p = xs.length * (p-1) := by
  induction xs with
  | nil =>
    suffices ∀ n, total (fun i => (dropClass [] p i).length) n = 0 by simpa using this p
    intro n
    induction n <;> simp_all [total, dropClass]
  | cons x xs ih =>
    have step (n : Nat) :
        total (fun i => (dropClass (x::xs) p i).length) n =
        total (fun i => (dropClass xs p i).length) n +
        total (fun i => if x % p = i then 0 else 1) n := by
      induction n with
      | zero => simp [total]
      | succ n hn =>
        rw [total, hn, total, total]
        by_cases e : x % p = n <;> simp [dropClass, e] <;> omega
    rw [step, ih, oneMissing, ite_eq_left (Nat.mod_lt x hp), List.length_cons, Nat.succ_mul]

def num : List Nat → Nat
  | [] => 1
  | p::ps => p * num ps

def den : List Nat → Nat
  | [] => 1
  | p::ps => (p-1) * den ps

def uniform (B D : Nat) (xs : List Nat) : List Nat → Prop
  | [] => B ≤ xs.length * D
  | p::ps => ∀ i < p, uniform B D (dropClass xs p i) ps

/-- B/D may be any rational lower bound on every final count. -/
theorem transfer (B D : Nat) (ps xs : List Nat)
    (hp : ∀ p ∈ ps, 1 < p) (h : uniform B D xs ps) :
    num ps * B ≤ xs.length * den ps * D := by
  induction ps generalizing xs with
  | nil => simpa [num, den, uniform] using h
  | cons p ps ih =>
    have pos := hp p (by simp)
    have t := lower (fun i => (dropClass xs p i).length * den ps * D)
      (num ps * B) p (fun i hi =>
        ih _ (fun q hq => hp q (by simp [hq])) (h i hi))
    rw [scale, scale, mass xs p (by omega)] at t
    simpa only [num, den, Nat.mul_assoc] using t



def coprimeBlock (b Y m : Nat) :=
  (List.range Y).filter fun i => Nat.gcd (b+i) m == 1

def phi (m : Nat) := (coprimeBlock 0 m m).length

private theorem denPos (ps : List Nat) (hp : ∀ p ∈ ps, 1 < p) : 0 < den ps := by
  induction ps with
  | nil => exact Nat.zero_lt_one
  | cons p ps ih =>
    have := hp p (by simp)
    exact Nat.mul_pos (by omega) (ih fun q hq => hp q (by simp [hq]))

/-- Discrete log scales L and l. Inputs are the uniform absolute sieve
    bound and the Euler product comparison, both with denominators cleared. -/
theorem relative (b Y m C L l : Nat) (ps : List Nat)
    (hL : 0 < L) (hp : ∀ p ∈ ps, 1 < p)
    (sieve : uniform (Y * l^2) (C * L^2) (coprimeBlock b Y m) ps)
    (euler : L * phi m * den ps ≤ m * num ps) :
    Y * phi m * l^2 ≤ (coprimeBlock b Y m).length * m * C * L := by
  have t := transfer _ _ ps _ hp sieve
  apply Nat.le_of_mul_le_mul_right _ (Nat.mul_pos hL (denPos ps hp))
  calc
    _ = Y * l^2 * (L * phi m * den ps) := by ac_rfl
    _ ≤ Y * l^2 * (m * num ps) := Nat.mul_le_mul_left _ euler
    _ = m * (num ps * (Y * l^2)) := by ac_rfl
    _ ≤ m * ((coprimeBlock b Y m).length * den ps * (C * L^2)) :=
      Nat.mul_le_mul_left _ t
    _ = _ := by rw [Nat.pow_two]; ac_rfl

/-- floor(log₂ Y / 4) ≤ log(sqrt Y). -/
def scaleY (Y : Nat) := Y.log2 / 4

/-- Uniform corollary for any admissibility predicate on length and modulus.
    The two inputs must hold for the same auxiliary list, independently of b. -/
theorem relativeFamily (admit : Nat → Nat → Prop) (C Y₀ : Nat)
    (inputs : ∀ Y ≥ Y₀, ∀ m, 0 < m → admit Y m →
      ∃ ps : List Nat, 0 < scaleY Y ∧ (∀ p ∈ ps, 1 < p) ∧
        scaleY Y * phi m * den ps ≤ m * num ps ∧
        ∀ b, uniform (Y * (scaleY Y).log2 ^ 2) (C * scaleY Y ^ 2)
          (coprimeBlock b Y m) ps) :
    ∀ Y ≥ Y₀, ∀ m, 0 < m → admit Y m → ∀ b,
      Y * phi m * (scaleY Y).log2 ^ 2 ≤
        (coprimeBlock b Y m).length * m * C * scaleY Y := by
  intro Y hY m hm ha b
  obtain ⟨ps, hL, hp, he, hs⟩ := inputs Y hY m hm ha
  exact relative b Y m C _ _ ps hL hp (hs b) he

-- Elementary definitions keep this file independent of Mathlib.
def isPrime (p : Nat) : Bool :=
  decide (1 < p) && (List.range p).all fun d => decide (d ≤ 1 ∨ ¬ d ∣ p)

def primeDivisors (m : Nat) :=
  ((List.range m).map Nat.succ).filter fun p => isPrime p && decide (p ∣ m)

def auxiliary (Y m : Nat) :=
  ((List.range Y.sqrt).map Nat.succ).filter fun p => isPrime p && decide (¬ p ∣ m)

def budget (Y K : Nat) :=
  Y.sqrt * 2 ^ ((scaleY Y).log2 ^ 2 / K)

theorem padded (Y m K : Nat) (h : (primeDivisors m).length ≤ budget Y K) :
    (primeDivisors m).length + (auxiliary Y m).length ≤ 2 * budget Y K := by
  have hq : (auxiliary Y m).length ≤ Y.sqrt := by
    unfold auxiliary
    exact Nat.le_trans (List.length_filter_le _ _) (by simp)
  have hy : Y.sqrt ≤ budget Y K :=
    Nat.le_mul_of_pos_right _ (Nat.pow_pos (by decide))
  omega

/-- The two named premises are the external quantitative count (in discrete
    units after translation) and the elementary Euler comparison. -/
theorem relativeCount (C K Y₀ : Nat) (hY₀ : 16 ≤ Y₀)
    (absolute : ∀ Y ≥ Y₀, ∀ m, 0 < m →
      (primeDivisors m).length + (auxiliary Y m).length ≤ 2 * budget Y K →
      ∀ b, uniform (Y * (scaleY Y).log2 ^ 2) (C * scaleY Y ^ 2)
        (coprimeBlock b Y m) (auxiliary Y m))
    (productBound : ∀ Y ≥ Y₀, ∀ m, 0 < m →
      scaleY Y * phi m * den (auxiliary Y m) ≤ m * num (auxiliary Y m)) :
    ∀ Y ≥ Y₀, ∀ m, 0 < m →
      (primeDivisors m).length ≤ budget Y K → ∀ b,
      Y * phi m * (scaleY Y).log2 ^ 2 ≤
        (coprimeBlock b Y m).length * m * C * scaleY Y := by
  apply relativeFamily (fun Y m => (primeDivisors m).length ≤ budget Y K) C Y₀
  intro Y hY m hm ha
  have hl : 4 ≤ Y.log2 := (Nat.le_log2 (by omega)).mpr (by omega)
  refine ⟨auxiliary Y m, by unfold scaleY; omega, ?_, productBound Y hY m hm,
    absolute Y hY m hm (padded Y m K ha)⟩
  intro p hp
  have hh := (List.mem_filter.mp hp).2
  simp only [isPrime, Bool.and_eq_true, decide_eq_true_eq] at hh
  exact hh.1.1

example : primeDivisors 60 = [2,3,5] ∧ auxiliary 121 60 = [7,11] := by decide +kernel
example : primeDivisors 1 = [] ∧ auxiliary 25 1 = [2,3,5] := by decide +kernel

#print axioms relativeCount

-- On a full period modulo 30 every pair of classes at 2 and 5
-- leaves exactly eight of the twenty integers coprime to 3.
example : uniform 8 1 (coprimeBlock 0 30 3) [2,5] := by
  simp only [uniform]
  decide +kernel
example : ¬ uniform 9 1 (coprimeBlock 0 30 3) [2,5] := by
  intro h
  have t := transfer 9 1 [2,5] _ (by simp) h
  revert t
  decide +kernel
example : (coprimeBlock 37 10 1).length = 10 ∧ phi 1 = 1 := by decide
example : uniform 3 1 (coprimeBlock 5 6 4) [] := by simp only [uniform]; decide

#print axioms relativeFamily
#print axioms transfer
#print axioms relative
end RelativeSieve
