# Stronger-reference check

Declared after both primary confirmation runs, before this additional comparison.
Provider and data source remain frozen at `d380af6`; no retuning is permitted.
This is a robustness check on already exposed confirmation cases, not additional
fresh structural evidence.

The sixteen signal draws (families 10–13, seeds 19001/19009, clean and noisy)
are run through three arms:

- `recursive`: current standard portfolio plus the original recursive search,
  with the same 768-candidate/20-million-node allowance as projection fitting;
- `shared`: the existing cumulative CLI SHARED profile, including broad search,
  joint/recombined/expanded/projected/nested/inner/shared-coordinate strategies;
- `shared_projection`: exactly that profile plus the frozen projection provider.

The latter two have identical base work and the same additional common-fit
ceilings. Actual work differs: the base has no new provider, while projection
preprocessing is an additional bounded cost. Full wall times, recorded stage
counts and preprocessing AST counts remain separate. Existing generators do
not all meter AST-node work; recorded stage counts are not a complete FLOP count.
The original chosen/oracle NMSE rules and external rows remain unchanged.

Run with `-Dtest=ProjectedResponseReferenceTest -Dprojection.references=true`.
