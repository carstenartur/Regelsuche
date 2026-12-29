"use strict";

// Each certificate is independent of every other output row.
// Only these imported inequalities are used, not the comparison table.
const anchors = [[338,2298], [341,2322], [342,2328], [343,2334], [370,2530], [385,2656]];
const primes = [3,5,7,11,13,17,19,23,29,31];
const target = [
  2336, 2340, 2344, 2350, 2354, 2358, 2364, 2366, 2372, 2376,
  2382, 2390, 2394, 2400, 2402, 2410, 2418, 2424, 2430, 2436,
  2442, 2448, 2454, 2460, 2462, 2468, 2530, 2534, 2538, 2544,
  2546, 2550, 2554, 2560, 2564, 2570, 2576, 2580, 2582, 2590,
  2596, 2656, 2660, 2664, 2670, 2672, 2676, 2680, 2686, 2690,
  2696, 2702, 2708, 2714, 2720, 2724, 2730
];
const reference = [
  2334, 2336, 2340, 2344, 2348, 2354, 2358, 2360, 2364, 2370,
  2376, 2378, 2384, 2388, 2394, 2398, 2404, 2408, 2412, 2418,
  2422, 2432, 2438, 2442, 2448, 2454, 2530, 2532, 2536, 2538,
  2542, 2546, 2550, 2556, 2560, 2562, 2566, 2572, 2578, 2580,
  2586, 2656, 2658, 2662, 2664, 2668, 2672, 2676, 2682, 2686,
  2688, 2692, 2698, 2704, 2706, 2712, 2716
];
const upper = [
  2342, 2354, 2358, 2364, 2376, 2382, 2388, 2394, 2400, 2406,
  2410, 2418, 2440, 2444, 2452, 2460, 2474, 2480, 2484, 2490,
  2496, 2502, 2516, 2520, 2522, 2528, 2544, 2550, 2556, 2582,
  2586, 2592, 2600, 2610, 2612, 2618, 2630, 2642, 2652, 2654,
  2660, 2674, 2684, 2690, 2702, 2706, 2712, 2718, 2730, 2732,
  2736, 2750, 2756, 2762, 2772, 2786, 2790
];

// Search for an obstruction to every placement of k points in [0,D].
// The first point equals zero. The last may be less than D.
function exclude(k, D) {
  const constraints = anchors.filter(([j]) => j <= k);
  const width = 1 + k - constraints[0][0];
  const left = new Int32Array(width), right = new Int32Array(width);
  const blocked = new Uint8Array(D + 1);
  let nodes = 0;
  function visit() {
    nodes++;
    let x = 0, y = 0;
    for (let i = 0; i < width; ++i) {
      while (x <= D && blocked[x]) x += 2;
      while (y <= D && blocked[D-y]) y += 2;
      if (x + y > D) return true;
      left[i] = x;
      right[i] = y;
      for (const [j, lower] of constraints) {
        const t = k - j - i;
        if (0 <= t && t <= i &&
            (x + right[t] > D - lower || left[t] + y > D - lower)) return true;
      }
      x += 2;
      y += 2;
    }
    // A genuine tuple must omit some nonzero class. Branch on every
    // such class, even if it would block the right edge of the window.
    for (const p of primes) {
      const seen = new Uint8Array(p);
      for (let i = 0; i < width; i++) {
        seen[left[i] % p] = 1;
        seen[(D - right[i]) % p] = 1;
      }
      if (seen.includes(0)) continue;
      for (let f = 1; f < p; f++) {
        for (let z = f; z <= D; z += p) blocked[z]++;
        const impossible = visit();
        for (let z = f; z <= D; z += p) blocked[z]--;
        if (!impossible) return false;
      }
      return true;
    }
    return false; // Inconclusive. Never treated as evidence of existence.
  }
  return {excluded: visit(), nodes};
}

// Independent 400-point certificate: one anchor and a fixed wheel.
function check400(D) {
  const counts = [0,0,0,0];
  function gcd(a,b) { return b ? gcd(b,a%b) : a; }
  const slack = D - 2656;
  for (let a = 1; a < 2310; a++) {
    if (gcd(a,2310) !== 1) continue;
    const L = [], R = [];
    for (let t = 0; t <= slack; t++) {
      if (gcd(a+t,2310) === 1) L.push(t);
      if (gcd(a+D-t,2310) === 1) R.push(t);
    }
    if (L.length < 16) counts[0]++;
    else if (R.length < 16) counts[1]++;
    else if (L.slice(0,16).some((t,i) => t + R[15-i] > slack)) counts[2]++;
    else counts[3]++;
  }
  return counts;
}

if (check400(2728).join() !== "176,222,82,0" || !check400(2730)[3])
  throw Error("400-point control failed");
if (exclude(400,2790).excluded) throw Error("Excluded a known feasible diameter");
const rows = ["k,reference_lower,verified_lower,reference_upper,excluded_through_even,nodes"];
let improved = 0;
for (let i = 0; i < target.length; i++) {
  const k = 344+i, bound = target[i];
  if (k === 370 || k === 385) continue; // input, never a result
  const {excluded, nodes} = exclude(k, bound-2);
  if (!excluded || bound % 2 || !(reference[i] < bound && bound <= upper[i]))
    throw Error("Unproved row " + k);
  rows.push([k,reference[i],bound,upper[i],bound-2,nodes].join(","));
  improved++;
}
if (improved !== 55) throw Error("Incomplete table");
console.log(rows.join("\n"));
