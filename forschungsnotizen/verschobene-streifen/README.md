# The minimal width recurrence for shifted strips of any fixed height

English review draft, version 1, 8 December 2026. [Manuscript (PDF)](shifted-strips-v1.pdf) · [LaTeX source](shifted-strips-v1.tex) · [German summary](index.html) · [Proof and coefficient tables](../../research/shifted-strip-width/odd-width-results.md)

## Addendum: fixed boundary ranks, 14 December 2026

The [new proof](../../research/shifted-strip-width/fixed-rank-minimality.md) establishes the same exact minimal order for every odd number of copies and all fixed positive boundary-rank distances. It extends the earlier upper bound for these weighted sources. The [weighted projector](../../research/shifted-strip-width/weighted_rank_projection.py) and [independent verifier](../../research/shifted-strip-width/verify_weighted_rank_projection.py) include separately certified even cases. The general even case remains open. This dated addendum supplements the version 1 manuscript above.

[Focused proof audit](../../research/shifted-strip-width/tableau-audit-20261214.md) · [Complete exact verification output](../../research/shifted-strip-width/weighted-rank-verification.txt)

```sh
python3 -B -I docs/research/shifted-strip-width/verify_weighted_rank_projection.py
```

## Reproduction from the repository root

The first two checks use Python 3 and the standard library. The first enumerates labelled words and tableau order ideals independently at small widths and compares the eight-row results with the scalar recurrence. The second counts transitions of a continuous-time generator augmented by the number of exits, and checks its short-time coefficients against independently counted tableaux.

~~~sh
note=docs/forschungsnotizen/verschobene-streifen
src=docs/research/shifted-strip-width
python3 -I "$note/verify_rank_null.py" > /tmp/regelsuche-strip-rank.json
diff -u "$note/rank-null-results.json" /tmp/regelsuche-strip-rank.json
python3 -I "$note/verify_transport.py"
~~~

The benchmark requires a C++17 compiler with an unsigned 128-bit integer type, GMP with C++ bindings, and OpenSSL. It compares two complete exact integer endpoints. It exits on any disagreement and hashes the decimal representation including its trailing newline. The exact answers and digests can be compared on other machines. Timings depend on the machine. To reproduce the single-core protocol on Linux, select an available logical CPU with taskset. The recorded measurements used CPU 4.

~~~sh
c++ -O3 -DNDEBUG -Wall -Wextra -Werror -std=c++17 -I"$src/interpolation-study" \
    "$note/exact_endpoint.cpp" -lgmpxx -lgmp -lcrypto -o /tmp/regelsuche-strip-endpoint
taskset -c 4 /tmp/regelsuche-strip-endpoint "$src" 5 32 128 512 1024 > /tmp/regelsuche-strip-timings.tsv
cut -f1-5 "$note/exact-endpoint.tsv" > /tmp/regelsuche-strip-expected.tsv
cut -f1-5 /tmp/regelsuche-strip-timings.tsv | diff -u /tmp/regelsuche-strip-expected.tsv -
~~~

The [measured table](exact-endpoint.tsv) includes per-method setup and solve times, total CPU and wall-clock medians, solve-time quartiles and baseline-to-recurrence ratios. Setup includes reading the scalar operator or preparing the direct CRT plan. Operator construction and proof have already been performed. The direct bound uses the ordinary rectangular hook-length formula. The kernel code and coefficients used for the measurements are in [the proof revision](https://github.com/carstenartur/Regelsuche/tree/5c22a3fe437fd688083cd247ac6f6897fa68ac1c/docs/research/shifted-strip-width).

The manuscript builds with pdfLaTeX and standard TeX Live packages. Run the command from its directory until cross-references have settled.

~~~sh
cd "$note"
latexmk -pdf -interaction=nonstopmode -halt-on-error shifted-strips-v1.tex
~~~
