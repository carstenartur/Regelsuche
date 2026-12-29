import Std

/-! Explicit obstructions to short Jacobsthal intervals.
The predicate is the defining bounded-gap property, with the interval
starting one step after a. No assumptions on previously computed values.
The four finite evaluations use Lean's native_decide trust model. -/
set_option autoImplicit false
set_option maxHeartbeats 2000000
namespace FiniteSieve.Gaps

def primeTrial (p : Nat) : Bool :=
  decide (2 ≤ p) && (List.range p).all fun d => decide (d < 2 ∨ p % d ≠ 0)

def primesTo (p : Nat) : List Nat := (List.range (p+1)).filter primeTrial

def productTo (p : Nat) : Nat := (primesTo p).foldl (· * ·) 1

def Hits (m length : Nat) : Prop :=
  ∀ a : Nat, ∃ t : Nat, t < length ∧ Nat.gcd (a + (t+1)) m = 1

def PairHits (m length : Nat) : Prop :=
  ∀ a b : Nat, a % 2 = b % 2 → ∃ t : Nat, t < length ∧
    Nat.gcd (a + (t+1)) m = 1 ∧ Nat.gcd (b + (t+1)) m = 1

def check (p a len : Nat) : Bool :=
  let m := productTo p
  (List.range len).all fun t => decide (Nat.gcd (a + (t+1)) m ≠ 1)

def checkPair (p a b len : Nat) : Bool :=
  let m := productTo p
  (List.range len).all fun t => decide
    (¬(Nat.gcd (a + (t+1)) m = 1 ∧ Nat.gcd (b + (t+1)) m = 1))

theorem lower (p a len : Nat) (ok : check p a len = true)
    (u : Nat) (hit : Hits (productTo p) u) : len + 1 ≤ u := by
  obtain ⟨t, ht, hg⟩ := hit a
  unfold check at ok
  have hn : len ≤ t := by
    apply Nat.le_of_not_gt
    intro h
    have hh := List.all_eq_true.mp ok t (List.mem_range.mpr h)
    exact (of_decide_eq_true hh) hg
  omega

theorem pairLower (p a b len : Nat) (parity : a % 2 = b % 2)
    (ok : checkPair p a b len = true)
    (u : Nat) (hit : PairHits (productTo p) u) : len + 1 ≤ u := by
  obtain ⟨t, ht, ha, hb⟩ := hit a b parity
  unfold checkPair at ok
  have hn : len ≤ t := by
    apply Nat.le_of_not_gt
    intro h
    have hh := List.all_eq_true.mp ok t (List.mem_range.mpr h)
    exact (of_decide_eq_true hh) ⟨ha,hb⟩
  omega

def start100 : Nat :=
  1748659567369664947294651051223958280630621227784239904611896304119060822385053311082939810932921652735756841423384954221509473864767310065790419000026574658626160814405973595300271787820036080992408483534450786584337879

theorem index100 : (primesTo 541).length = 100 ∧ primeTrial 541 = true := by native_decide
theorem h100 (u : Nat) (hit : Hits (productTo 541) u) : 2058 ≤ u :=
  lower 541 start100 2057 (by native_decide) u hit
#print axioms h100

def start150 : Nat :=
  63953016853435110875434341334730117952000581361879294460774047459567312497850729756025356564567572876205563883153882190693776966919387033912435569673539718225065323302518161574407841143974571886931568098268376370311861254968479997227076625735526600199437530938249377933195178703916064335593158203759617120001251195067630252986552543775472022398392150314656258099

theorem index150 : (primesTo 863).length = 150 ∧ primeTrial 863 = true := by native_decide
theorem h150 (u : Nat) (hit : Hits (productTo 863) u) : 3562 ≤ u :=
  lower 863 start150 3561 (by native_decide) u hit
#print axioms h150

def start200 : Nat :=
  85399181027018116416481918868639288556781204271962758865188752998104985205534258933466978833580331157469388854449702187794752965472860964531100666405093223570457926204417475128367477461462036451105826142769695089558721985129539798984434215730776537648921393656217917981519937241757927984811496288969466788197543667415085083519290554979769642728655630677615216528024144425924666786250039289031800612863253656626541840755183315504051071552771678658077945469015373096185497577284424334317958448929239367799793738919

theorem index200 : (primesTo 1223).length = 200 ∧ primeTrial 1223 = true := by native_decide
theorem h200 (u : Nat) (hit : Hits (productTo 1223) u) : 5190 ≤ u :=
  lower 1223 start200 5189 (by native_decide) u hit
#print axioms h200

def startA : Nat := 982249842008152545676093917041
def startB : Nat := 2343853933904899158900567516529
theorem index22 : (primesTo 79).length = 22 ∧ primeTrial 79 = true := by native_decide
theorem paired22 (u : Nat) (hit : PairHits (productTo 79) u) : 2742 ≤ u :=
  pairLower 79 startA startB 2741 (by native_decide) (by native_decide) u hit
#print axioms paired22
end FiniteSieve.Gaps
