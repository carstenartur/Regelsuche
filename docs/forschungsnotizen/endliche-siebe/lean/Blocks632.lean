import Bridge632

namespace FiniteSieve.Blocks

theorem excluded : search 15 mods 0 = true := by native_decide

theorem bound632 (x : Nat → Nat) (h : Base x)
    (last : ∃ r, r < 47 ∧ ∀ i, i < 632 → x i % 47 ≠ r) : 4278 ≤ 2*x 631 :=
  finish excluded x h last

/-- Every increasing admissible 632-tuple has diameter at least 4278,
    conditional only on the historical lower bounds at smaller sizes. -/
theorem H632 (hist : Historical) : Lower 632 4278 :=
  originalUnits excluded hist

#print axioms bound632
#check H632
#print Lower
#print Historical
#print axioms H632
end FiniteSieve.Blocks
