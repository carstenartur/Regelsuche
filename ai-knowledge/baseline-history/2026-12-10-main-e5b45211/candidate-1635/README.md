# PR #1635: accepted-reference integration

The retained complete native extraction fails its previous reference at +16,860; the allowance remains +15,000. The exact measured Git tree and report origin are recorded in `previous-measurement.json`. This comparison is preserved unchanged. The original failed CI reports are retained separately and their complete parsed content was reproduced exactly before changing the reference. The common e5b45211 reference comes exclusively from the independently accepted main workflow described in the parent directory. No candidate metric supplies a reference value.

The final candidate is extracted again from its complete staged Git tree using the pinned unmodified v0.1.10 extractor and the same policies. Hosted full CI remains a separate requirement.

The retained accepted-reference extraction measures 1,145,850 context units, radius 152, and a +6,440 increase against accepted main. Native verification and the repository hotspot gate pass. `native-extraction.json` binds every retained report to its exact complete source tree and the seven unchanged policy hashes. The final tree is checked once more after attaching these reports.
