"use strict";

// H[j] is indexed by the number of points, not the number of gaps.
// Input through 342 from the pinned table, plus H(343), H(370), H(385).
const H = [
  0, 0, 2, 6, 8, 12, 16, 20, 26, 30, 32, 36, 42, 48, 50,
  56, 60, 66, 70, 76, 80, 84, 90, 94, 100, 110, 114, 120, 126, 130,
  136, 140, 146, 152, 156, 158, 162, 168, 176, 182, 186, 188, 196, 200, 210,
  212, 216, 226, 236, 240, 246, 252, 254, 264, 270, 272, 278, 282, 288, 300,
  304, 310, 320, 324, 330, 336, 342, 350, 356, 366, 370, 378, 384, 390, 392,
  398, 410, 420, 422, 426, 432, 438, 446, 450, 452, 462, 470, 476, 482, 486,
  494, 504, 506, 512, 516, 518, 530, 536, 546, 552, 558, 572, 576, 578, 590,
  600, 602, 606, 612, 616, 628, 634, 640, 646, 654, 656, 662, 672, 680, 686,
  692, 702, 708, 714, 722, 732, 740, 746, 750, 760, 768, 774, 780, 784, 794,
  804, 808, 812, 816, 818, 828, 840, 842, 848, 856, 864, 872, 878, 882, 892,
  902, 908, 912, 926, 930, 934, 946, 952, 960, 970, 974, 986, 990, 998, 1002,
  1012, 1022, 1026, 1032, 1036, 1044, 1050, 1058, 1066, 1070, 1074, 1082, 1086, 1104, 1110,
  1120, 1124, 1130, 1142, 1146, 1150, 1162, 1168, 1176, 1182, 1188, 1194, 1200, 1204, 1210,
  1218, 1230, 1238, 1258, 1262, 1266, 1274, 1280, 1290, 1302, 1308, 1316, 1320, 1328, 1332,
  1338, 1344, 1350, 1352, 1358, 1364, 1370, 1374, 1380, 1386, 1392, 1404, 1412, 1416, 1432,
  1440, 1448, 1456, 1462, 1470, 1476, 1482, 1486, 1494, 1508, 1512, 1522, 1530, 1536, 1552,
  1560, 1564, 1570, 1580, 1590, 1596, 1604, 1610, 1620, 1630, 1636, 1644, 1650, 1656, 1666,
  1672, 1680, 1686, 1692, 1700, 1706, 1716, 1720, 1728, 1736, 1746, 1752, 1760, 1764, 1772,
  1782, 1790, 1796, 1802, 1812, 1822, 1826, 1836, 1842, 1848, 1854, 1862, 1870, 1876, 1882,
  1890, 1894, 1900, 1914, 1920, 1926, 1932, 1940, 1944, 1962, 1966, 1980, 1986, 1992, 2000,
  2010, 2016, 2022, 2026, 2034, 2046, 2050, 2060, 2064, 2072, 2076, 2086, 2100, 2102, 2108,
  2124, 2132, 2136, 2144, 2148, 2154, 2166, 2174, 2178, 2190, 2200, 2204, 2210, 2220, 2226,
  2230, 2244, 2252, 2256, 2262, 2266, 2270, 2286, 2298, 2300, 2310, 2322, 2328, 2334
];
H[370] = 2530;
H[385] = 2656;
const bounds = H.map((v,j) => [j,v]).filter(([j]) => j>=2);

// Reflection about 4276/2 sends the start a to -4276-a modulo W.
// We keep one orientation when adjoining 17.
function initial(k, diameter, bounds, primes) {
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
    starts = p === 17 ?
      survivors.filter(a => a <= (2*W-4276-a)%W) : survivors;

  }
  return {results, starts, W};
}

// In half-units the forced blocks are [0,810] and [1328,2138].
function checkEdges(starts,H) {
  const primes = [23,29,31,37,41,43,47];
  const seen = new Uint8Array(2139);
  const forced = primes.concat(53).map(p => new Uint8Array(p));
  const stats = primes.concat(53).map(() => 0);
  const ends = [0,810,1328,2138];
  const max = Int32Array.from({length:17}, (_,i) => 810 - H[248-i]/2);
  let visits = 0, currentStart = 0;
  const path = [], terminal = [];
  function branch(level, left, right) {
    visits++;
    const p = primes[level] || 53;
    const locked = forced[level];
    locked.fill(0);
    for (let b=0; b<4; b++) {
      const start = ends[b], sign = b%2 ? -1 : 1;
      locked[start%p] = 1;
      let t = 1, previous = start;
      for (let i=1; i<=16; i++) {
        while (t<=max[i] && seen[start+sign*t]) t++;
        if (t>max[i]) return;
        // If this next point is already too far for rank i-1, all
        // earlier survivors (including previous) are indispensable.
        if (t>max[i-1]) locked[previous%p] = 1;
        previous = start+sign*t;
        t++;
      }
    }
    stats[level]++;
    if (p === 47) {
      const capacity = start => {
        const counts = Array(47).fill(0);
        for (let i=start;i<=start+810;i++) if (!seen[i]) counts[i%47]++;
        return Math.min(...counts);
      };
      terminal.push([currentStart, ...path.slice(0,level), left, right, capacity(0), capacity(1328)]);
    }
    if (level===primes.length) throw Error("Inconclusive branch");
    for (let r=1; r<p; r++) {
      if (locked[r]) continue;
      let A=left, B=right;
      for (let i=r; i<=810 && A>=248; i+=p) if (!seen[i]) A--;
      if (A<248) continue;
      const first=1328+(r+p-1328%p)%p;
      for (let i=first; i<=2138 && B>=248; i+=p) if (!seen[i]) B--;
      if (B<248) continue;
      for (let i=r; i<=810; i+=p) if (!seen[i]) seen[i]=p;
      for (let i=first; i<=2138; i+=p) if (!seen[i]) seen[i]=p;
      path[level] = r;
      branch(level+1,A,B);
      for (let i=r; i<=810; i+=p) if (seen[i]===p) seen[i]=0;
      for (let i=first; i<=2138; i+=p) if (seen[i]===p) seen[i]=0;
    }
  }
  function gcd(a,b) { while (b) { const t=a%b; a=b; b=t; } return a; }
  for (const a of starts) {
    currentStart = a;
    let A=0, B=0;
    for (let i=0; i<=810; i++) {
      seen[i] = gcd(a+2*i,9699690)===1 ? 0 : 1;
      seen[1328+i] = gcd(a+2*(1328+i),9699690)===1 ? 0 : 1;
      A += 1-seen[i];
      B += 1-seen[1328+i];
    }
    if (A>=248 && B>=248) branch(0,A,B);
  }
  if (terminal.length !== 1 || terminal[0].join() !== "4277461,10,8,8,19,5,4,249,249,3,2")
    throw Error("Unexpected terminal state");
  return {visits,stats,terminal};
}

const stage = initial(632,4276,bounds,[3,5,7,11,13,17,19]);
if (stage.W !== 9699690 || stage.starts.length !== 2494 ||
    stage.starts.reduce((a,b) => a+b,0) !== 11721714292) throw Error("Unexpected first stage");
console.log("prime,starts_examined,remaining_before_reflection");
for (const row of stage.results) console.log(row.join(","));
console.log("second stage", JSON.stringify(checkEdges(stage.starts,H)));
