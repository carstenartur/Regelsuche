# PR #1630: accepted-reference integration

The retained complete native extraction passes its previous reference at +14,400; the allowance remains +15,000. The exact measured Git tree and report origin are recorded in `previous-measurement.json`. This comparison is preserved unchanged. The common e5b45211 reference comes exclusively from the independently accepted main workflow described in the parent directory. No candidate metric supplies a reference value.

The final candidate is extracted again from its complete staged Git tree using the pinned unmodified v0.1.10 extractor and the same policies. Hosted full CI remains a separate requirement.

The retained accepted-reference extraction measures 1,145,890 context units, radius 152, and a +6,480 increase against accepted main. Native verification and the repository hotspot gate pass. `native-extraction.json` binds every retained report to its exact complete source tree and the seven unchanged policy hashes. The final tree is checked once more after attaching these reports.
