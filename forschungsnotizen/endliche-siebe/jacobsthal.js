"use strict";

function primesThrough(n) {
  const primes = [];
  for (let x = 2; x <= n; x++) if (primes.every(p => x % p)) primes.push(x);
  return primes;
}
const primes = primesThrough(1223);
if (primes.length !== 200 || primes[149] !== 863 || primes[21] !== 79) throw Error("Prime list");
const mod = (x,p) => ((x%p)+p)%p;
function gcd(a,b) { while (b) [a,b] = [b,a%b]; return a; }
function product(n) { return primes.slice(0,n).reduce((a,p) => a*BigInt(p),1n); }

// Direct integer check with no assumptions about how A was found.
function gap(n, B, A) {
  const P = product(n);
  for (let t = 0; t <= B; t++) {
    if ((gcd(A + BigInt(t),P) === 1n) !== (t === 0 || t === B))
      throw Error("Gap mismatch for n=" + n + " at " + t);
  }
  console.log("ordinary", n, ">=", B, "verified", B-1, "interior points");
}

// Eq. (4) and Table 6 of Weeks. The 71-prime board starts at zero.
const board71 = [1,1,1,6,7,6,17,6,2,25,0,30,37,24,34,25,53,40,31,68,0,45,5,63,18,95,62,12,90,122,69,42,38,44,132,54,48,3,117,32,27,133,47,58,34,187,35,135,55,192,164,77,106,243,129,195,14,110,279,65,34,9,269,104,168,152,275,300,224,219];
if (board71.length !== 70) throw Error("Wrong length");
for (let t = -1; t <= 648; t++) {
  if (board71.some((r,i) => (t-r)%primes[i+1] === 0) !== (0 <= t && t < 648))
    throw Error("71-prime board");
}
console.log("ordinary 71 >= 1298 checked on compressed board");

const weeks = [
  [100, 2054, 299619493854671681183327350399712201735658799438509086708427636259855269077446303554387781565576046384722629311985772414432170212912031793123214054530485578052213099722407564044959635698651820496487498205341191387422933n],
  [150, 3558, 43245677261268386062361008587320800992903387680843559185366594455513263656147804980229095827208129889519132397750203809166075042913070238047458867850856282669640020996485865766433883465577000165114960306072383728548419379265154065560885021437195775424418915391033493967370978383323332817383143929922495935686302827410665280924133330134192192406671544549220171989n],
  [200, 5172, 61774667902506888254617233186443373487089090366957179701707003399455245939352550485339573909494491932260611800658326737648508346197161905903438123244989782750618991944117572364001942748312675327047194238522753202250425215286711454800894173224046463782650113948778157955780667083472910294355992057524425223799003015380639690545226573033668687336469398551724023494750658836774718761477758098739253779175005409758393570277088481834779178659839110670186537638174433698357539116364651618511031230788140722288706094451n]
];
weeks.forEach(row => gap(...row));

const improved = [
  [100, 2058, 1748659567369664947294651051223958280630621227784239904611896304119060822385053311082939810932921652735756841423384954221509473864767310065790419000026574658626160814405973595300271787820036080992408483534450786584337879n],
  [150, 3562, 63953016853435110875434341334730117952000581361879294460774047459567312497850729756025356564567572876205563883153882190693776966919387033912435569673539718225065323302518161574407841143974571886931568098268376370311861254968479997227076625735526600199437530938249377933195178703916064335593158203759617120001251195067630252986552543775472022398392150314656258099n],
  [200, 5190, 85399181027018116416481918868639288556781204271962758865188752998104985205534258933466978833580331157469388854449702187794752965472860964531100666405093223570457926204417475128367477461462036451105826142769695089558721985129539798984434215730776537648921393656217917981519937241757927984811496288969466788197543667415085083519290554979769642728655630677615216528024144425924666786250039289031800612863253656626541840755183315504051071552771678658077945469015373096185497577284424334317958448929239367799793738919n]
];
improved.forEach(row => gap(...row));

// Ziller and Morack, remainders_2.txt, n=21, sequence 1.
const original = [1,3,2,6,1,5,7,9,10,9,4,5,6,9,18,26,30,9,2,16,17,38,19,27,15,10,11,48,38,51,50,25,54,48,14,7,57,16];
const moduli = primes.slice(2,22).flatMap(p => [p,p]);
function covers(r, t) { return r.some((v,i) => (t-v)%moduli[i] === 0); }
const missing = [];
for (let t = -17; t <= 438; t++) if (!covers(original,t)) missing.push(t);
if (missing.join() !== "0,437") throw Error("Original coverage");
const paired = original.concat(missing).map((v,i) => mod(v+18,moduli[i]));
for (let t = 0; t <= 457; t++) {
  if (covers(paired,t) !== (0 < t && t < 457)) throw Error("Paired coverage");
}
// Uncompress. Exclude odd steps and both nonzero residues mod 3.
// Solve for two starts, then test the literal paired gcd condition.
function pairStart(index) {
  let a = 1n, M = 2n;
  for (let j = 1; j < 22; j++) {
    const p = BigInt(primes[j]);
    const v = BigInt(j === 1 ? 1 + index : 6 * paired[2*(j-2)+index]);
    while ((a+v)%p !== 0n) a += M;
    M *= p;
  }
  return a;
}
const a = pairStart(0), b = pairStart(1), P = product(22);
if ((b-a)%2n) throw Error("Odd start difference");
for (let t = 0n; t <= 2742n; t++) {
  const free = gcd(a+t,P) === 1n && gcd(b+t,P) === 1n;
  if (free !== (t === 0n || t === 2742n)) throw Error("Pair mismatch " + t);
}
console.log("paired 22 >= 2742", "starts", a.toString(), b.toString());

// Optional deterministic replay of the three successful search paths.
// Each variable prime pays one unit to select a class hitting >= 2 sites.
// An unused prime can always handle one remaining site.
function search(p, r, cost, lo, hi, seed, tries, base, ramp, period, limit) {
  const size = hi-lo;
  const free = p.map((_,j) => j).filter(j => cost[j] <= 2);
  const uncovered = Array.from({length:size}, (_,i) => i).filter(i =>
    !p.some((q,j) => cost[j] > 2 && (i+lo-r[j])%q === 0));
  const options = [], at = Array.from({length:size}, () => []);
  const byPrime = free.map(() => []), active = free.map(() => -1);
  free.forEach((j,k) => {
    const q = p[j], classes = Array.from({length:q}, () => []);
    for (const i of uncovered) classes[i%q].push(i);
    for (const points of classes) if (points.length >= 2) {
      const z = options.length;
      options.push({k,points});
      for (const i of points) at[i].push(z);
      byPrime[k].push(z);
      if ((points[0]+lo-r[j])%q === 0) active[k] = z;
    }
  });
  const count = new Int32Array(size);
  let score = uncovered.length - free.length;
  for (const z of active) if (z >= 0) {
    score++;
    for (const i of options[z].points) if (!count[i]++) score--;
  }

  function random() {
    seed ^= seed << 13;
    seed ^= seed >>> 17;
    seed ^= seed << 5;
    return (seed >>> 0) / 4294967296;
  }
  const pick = arr => arr[Math.floor(random()*arr.length)];
  let beta, step = 0;
  while (score > 0 && step < limit) {
    step++;
    if (step%512 === 1) beta = base + ramp*(step%period)/period;
    let k = Math.floor(random()*free.length);
    const choices = byPrime[k];
    if (!choices.length) continue;
    let y = choices[Math.floor(random()*(choices.length+1))] ?? -1;
    if (random() < .7) for (let t = 0; t < tries; t++) {
      const i = pick(uncovered);
      if (!count[i] && at[i].length) {
        y = pick(at[i]);
        k = options[y].k;
        break;
      }
    }
    const x = active[k];
    if (x === y) continue;
    let delta = 0;
    if (x >= 0) {
      delta--;
      for (const i of options[x].points) if (count[i] === 1) delta++;
    }
    if (y >= 0) {
      delta++;
      for (const i of options[y].points) if (!count[i]) delta--;
    }
    if (delta > 0 && random() > Math.exp(-beta*delta)) continue;
    if (x >= 0) for (const i of options[x].points) count[i]--;
    if (y >= 0) for (const i of options[y].points) count[i]++;
    active[k] = y;
    score += delta;
  }
  if (score > 0) throw Error("No replay witness");
  const holes = uncovered.filter(i => !count[i]);
  free.forEach((j,k) => {
    const i = active[k] === -1 ? (holes.pop() ?? 0) : options[active[k]].points[0];
    r[j] = mod(i+lo,p[j]);
  });
  const hit = t => p.some((q,j) => (t-r[j])%q === 0);
  for (let t = lo; t < hi; t++) if (!hit(t)) throw Error("Hole in replay");
  while (hit(lo-1)) lo--;
  while (hit(hi)) hi++;
  let A = 1n, M = 2n;
  for (let j = 0; j < p.length; j++) {
    const q = BigInt(p[j]), d = BigInt(2*(r[j]+1-lo));
    while ((A+d)%q) A += M;
    M *= q;
  }
  return {A, B:2*(hi-lo+1), step};
}

function replay() {
  const params = [
    [-1,1026,12345,15,3.3,3,20000,130000],
    [0,1780,12345,15,3.3,3,20000,130000],
    [-1,2591,17192,18,3.5,3,16384,100000]
  ];
  weeks.forEach(([n,B,A],i) => {
    const p = primes.slice(1,n);
    const r = p.map(q => Number(mod(-(A+2n)*BigInt((q+1)/2),BigInt(q))));
    const counts = new Int32Array(B/2 - 1);
    p.forEach((q,j) => {
      for (let t = r[j]; t < counts.length; t += q) counts[t]++;
    });
    const cost = p.map((q,j) => {
      let exclusive = 0;
      for (let t = r[j]; t < counts.length; t += q) if (counts[t] === 1) exclusive++;
      return exclusive;
    });
    if (n === 100) r[p.indexOf(193)] = 29;
    if (n === 150) r[p.indexOf(271)] = 99;
    const result = search(p,r,cost,...params[i]);
    if (result.A !== improved[i][2] || result.B !== improved[i][1])
      throw Error("Search replay differs for n=" + n);
    console.log("replayed", n, "step", result.step);
  });
}
if (typeof process !== "undefined" && process.argv.includes("--replay")) replay();

// Optional check of all 80 compressed witnesses in Ziller and Morack's
// text file, including the two uncovered neighbouring positions.
function checkSupplement(source) {
  let n=2, length, left=0, total=0;
  for (const raw of source.split(/\r?\n/)) {
    const line=raw.trim();
    const header=line.match(/^n=(\d+),\s*p_n=(\d+),\s*omega_2\(n\)=(\d+),\s*n_seq=(\d+)$/);
    if (header) {
      if (left || +header[1]!==n+1 || primes[n]!==+header[2]) throw Error("Block order");
      n++;
      length=+header[3];
      left=+header[4];
    } else if (n>2 && /^\d+\s+\d+\s+\*/.test(line)) {
      const row=line.split("*")[1].trim().split(/\s+/).map(Number);
      if (--left<0 || row.length!==2*(n-2) ||
          row.some((r,i) => !Number.isInteger(r) || r<0 || r>=moduli[i])) throw Error("Bad row");
      if (n===21 && left===1 && row.join()!==original.join()) throw Error("Seed mismatch");
      for (let t=0; t<=length+1; t++) {
        if (covers(row,t)!==(0<t && t<=length)) throw Error("Coverage error");
      }
      total++;
    }
  }
  if (n!==21 || left || total!==80) throw Error("Incomplete supplement");
  console.log("paired supplement", total, "rows checked");
}
if (typeof process!=="undefined" && process.argv.includes("--supplement")) {
  const pos=process.argv.indexOf("--supplement");
  checkSupplement(require("node:fs").readFileSync(process.argv[pos+1],"utf8"));
}
