# Additional six-record timing comparison

Use the [original protocol, dataset citation and license](../protocol.md). The first six records were already inspected. This comparison uses the next six records listed by PhysioNet, 106, 107, 108, 109, 111 and 112. Number 110 has no entry in the [official record list](https://physionet.org/files/mitdb/1.0.0/RECORDS) and its header returned HTTP 404. The list's SHA-256 is `fcdca7ead9fc93f612f7e025029241cb6429ba2fcd05327b661bdc6b26fbcb57`.

Keep the same 12 windows, offset schedule, spike generation, raw comparison and success criterion. Each unrelated control pairs with the next recording in this list, wrapping from 112 to 106. The Java driver only substitutes the list and its successor rule. The strict arm additionally requires absolute correlation of at least 0.55. The new arm may accept weaker peaks corroborated by the two halves. Do not select or exclude any windows based on outcomes.

Count a success when the absolute error is at most one sample, including all 72 windows in the denominator. The copy arms have a known absolute shift. For the two-channel arms subtract each method's own unshifted estimate first, reporting only the recovery of the added shift. Missing native or shifted estimates leave the pair unscored and count against coverage. Median and maximum errors describe only scorable windows. The native and unrelated controls have no assigned target. An estimate on unrelated recordings is a false alignment. Raw Pearson always issues one estimate by design.

With Java 25 and the scientific solver compiled, run `bash reproduce.sh /path/to/Regelsuche /path/to/output`. An optional third argument points to a separately compiled original solver root to check the strict arm against that implementation byte for byte. Original SensorLag.java SHA-256 is `4515ce2a371d454d2952a217015d53c10dcefbd6c283221a338aedb1094e312e`.

Source: G. Moody and R. Mark, MIT-BIH Arrhythmia Database v1.0.0, PhysioNet, [DOI 10.13026/C2F305](https://doi.org/10.13026/C2F305), [Open Data Commons Attribution License 1.0](https://physionet.org/content/mitdb/view-license/1.0.0/). The original measurements remain local.
