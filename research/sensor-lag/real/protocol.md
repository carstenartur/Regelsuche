# Estimating added time offsets on recorded sensor signals

The measurements are the first six numbered records (100 to 105) of the [MIT-BIH Arrhythmia Database, version 1.0.0](https://physionet.org/content/mitdb/1.0.0/). Each contains two actual channels recorded at 360 samples per second. The [database documentation](https://physionet.org/physiobank/database/html/mitdbdir/intro.htm) warns of interchannel skew from analog recording. The native offset and the two channels' differing shapes have no known timing ground truth here. This signal-processing exercise does not assess or interpret any medical condition.

Twelve non-overlapping five-second windows per recording begin at 20 + 145 j seconds, j = 0 through 11. The second input is read from measured neighboring samples, starting d samples earlier, without circular wrapping or changing the time axis. Repeat the balanced sequence d = −19, +7, +19, −7. A positive d delays the reference. The search bound is 0.1 seconds either way. Each method sees only the two arrays and the bound.

| Case | Assessment |
| --- | --- |
| native | Two original channels, unshifted. Count issued estimates only. |
| copy | Same first channel with a known offset. Compare the estimate to d. |
| pair | Different measured channels. Subtract each method's own native estimate for this window. Compare that change to d. |
| spike_copy, spike_pair | As above, adding 18 independently located signed errors of 15 within-window standard deviations per input, sampled with replacement. Keep the clean native reference for pair. |
| unrelated | First channel of each recording against the first channel of the next recording, wrapping 105 to 100. Count issued estimates. There is no common event chronology to align. |

The raw comparator maximizes absolute Pearson correlation on the overlap at each integer lag from −36 to +36, without clipping or abstention. Each row reports estimates issued, scorable pairs, changes recovered within one sample (about 2.78 ms), and median and maximum absolute errors on scored cases in sample periods. The success denominator is always 72, including abstentions. Native and unrelated pairs have no assigned target lag. The comparison on different channels assesses recovery of an added shift, not the physical delay. Overlapping recordings across scenarios make these paired diagnostics, not independent samples of people. All fixed cases are retained.

The [WFDB format 212](https://physionet.org/physiotools/wag/signal-5.htm) decoder checks signal lengths, initial values and checksums from the headers. The reproduction script pins all twelve source files by SHA-256, downloads them into a local working directory and writes only timing estimates and summary counts. No source measurements or headers are redistributed. Run with Java 25, Bash, curl, GNU coreutils and Python 3.10+ after compiling the Discovery SDK and its dependencies.

```bash
bash reproduce.sh /path/to/Regelsuche /path/to/new/output
```

## Source and attribution

This study uses the MIT-BIH Arrhythmia Database by George B. Moody and Roger G. Mark, PhysioNet, version 1.0.0 (2005), [DOI 10.13026/C2F305](https://doi.org/10.13026/C2F305), under the [Open Data Commons Attribution License v1.0](https://physionet.org/content/mitdb/view-license/1.0.0/). The time shifts and additional errors are study transformations.

- Moody GB, Mark RG. The impact of the MIT-BIH Arrhythmia Database. IEEE Engineering in Medicine and Biology Magazine, 20(3), 45–50, 2001. [PMID 11446209](https://pubmed.ncbi.nlm.nih.gov/11446209/).
- Goldberger AL et al. PhysioBank, PhysioToolkit, and PhysioNet. Circulation 101(23), e215–e220, 2000. [DOI 10.1161/01.CIR.101.23.e215](https://doi.org/10.1161/01.CIR.101.23.e215).
- Pollard T et al. PhysioNet as a global platform for biomedical research. Nature Health 1, 792–795, 2026. [DOI 10.1038/s44360-026-00096-z](https://doi.org/10.1038/s44360-026-00096-z).
