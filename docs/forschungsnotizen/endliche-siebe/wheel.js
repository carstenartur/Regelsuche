"use strict";

// Only imported lower bounds, no output of bounds.js required.
const inputs = [
  [2,2], [3,6], [4,8], [5,12], [204,1302], [205,1308],
  [206,1316], [208,1328], [224,1432], [226,1448], [227,1456], [228,1462],
  [231,1482], [232,1486], [239,1552], [240,1560], [244,1590], [246,1604],
  [247,1610], [261,1716], [264,1736], [266,1752], [269,1772], [270,1782],
  [271,1790], [272,1796], [273,1802], [274,1812], [275,1822], [276,1826],
  [277,1836], [278,1842], [279,1848], [281,1862], [282,1870], [288,1914],
  [294,1962], [296,1980], [297,1986], [298,1992], [299,2000], [300,2010],
  [301,2016], [305,2046], [307,2060], [309,2072], [311,2086], [312,2100],
  [315,2124], [316,2132], [317,2136], [318,2144], [321,2166], [322,2174],
  [324,2190], [325,2200], [327,2210], [328,2220], [329,2226], [331,2244],
  [332,2252], [337,2286], [338,2298], [341,2322], [342,2328], [343,2334],
  [370,2530], [385,2656]
];
const primes = [3,5,7,11,13,17,19,23,29];
function countWheel(k, diameter, bounds, primes) {
  const size = bounds.length;
  const step = Int32Array.from(bounds, row => row[0]-1);
  const gap = Int32Array.from(bounds, row => row[1]);
  const x = new Int32Array(k);
  const next = new Int32Array(diameter + 3);
  const results = [];
  let starts = [1], W = 2;
  for (const p of primes) {
    const survivors = [];
    let trials = 0;
    for (const s of starts) for (let a = s; a < W*p; a += W) {
      if (a%p === 0) continue;
      trials++;
      next.fill(0);
      for (const q of primes) {
        if (q > p) break;
        for (let u = q-a%q; u <= diameter; u += q) next[u] = 1;
      }
      next[diameter+2] = diameter+2;
      for (let u = diameter; u >= 0; u -= 2) next[u] = next[u] ? next[u+2] : u;
      let i = 1;
      for (; i < k; i++) {
        let v = 0;
        for (let t = 0; t < size && step[t] <= i; t++) {
          const y = x[i-step[t]] + gap[t];
          if (y > v) v = y;
        }
        if (v > diameter || next[v] > diameter) break;
        x[i] = next[v];
      }
      if (i === k) survivors.push(a);
    }
    W *= p;
    if (!Number.isSafeInteger(W)) throw Error("Inexact modulus");
    results.push([p,trials,survivors.length]);
    if (survivors.length === 0) break;
    starts = survivors;
    if (starts.length > 2000) throw Error("No small certificate");
  }
  return results;
}
const log = countWheel(1000,6816,inputs,primes);
if (log.at(-1)[2] !== 0) throw Error("Inconclusive");
console.log("prime,starts_examined,starts_remaining");
for (const row of log) console.log(row.join(","));
