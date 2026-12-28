"use strict";

// Fixed-base controls for both Jacobsthal notes.
// Original starting integers as printed by Weeks, pp. 33-34.


function primesThrough(n) {
  const primes = [];
  for (let x = 2; x <= n; x++) if (primes.every(p => x % p)) primes.push(x);
  return primes;
}
const primes = primesThrough(1223);
if (primes.length !== 200 || primes[149] !== 863 || primes[21] !== 79) throw Error("Prime list");

const weeks = [
  [100, 2054, 299619493854671681183327350399712201735658799438509086708427636259855269077446303554387781565576046384722629311985772414432170212912031793123214054530485578052213099722407564044959635698651820496487498205341191387422933n],
  [150, 3558, 43245677261268386062361008587320800992903387680843559185366594455513263656147804980229095827208129889519132397750203809166075042913070238047458867850856282669640020996485865766433883465577000165114960306072383728548419379265154065560885021437195775424418915391033493967370978383323332817383143929922495935686302827410665280924133330134192192406671544549220171989n],
  [200, 5172, 61774667902506888254617233186443373487089090366957179701707003399455245939352550485339573909494491932260611800658326737648508346197161905903438123244989782750618991944117572364001942748312675327047194238522753202250425215286711454800894173224046463782650113948778157955780667083472910294355992057524425223799003015380639690545226573033668687336469398551724023494750658836774718761477758098739253779175005409758393570277088481834779178659839110670186537638174433698357539116364651618511031230788140722288706094451n]
];
const tested = [2048,3550,5170];
weeks.forEach(([n, published, a], index) => {
  const d = tested[index];
  const base = primes.slice(1,n-5), extra = primes.slice(n-5,n);
  const residues = base.map(p => Number(a%BigInt(p)));
  const hit = t => base.some((p,i) => (residues[i]+t)%p === 0);
  const holes = [];
  for (let t=2; t<d; t+=2) if (!hit(t)) holes.push(t);
  if (holes.length!==5) throw Error("Unexpected holes");
  const distinct = extra.every(p => new Set(holes.map(t => t%p)).size===5);
  let count=0, best=0;
  function visit(chosen) {
    if (chosen.length<5) {
      for (const t of holes) if (!chosen.includes(t)) visit(chosen.concat(t));
      return;
    }
    const covered = t => hit(t) || extra.some((p,i) => (t-chosen[i])%p===0);
    let lo=0,hi=d;
    while (covered(lo)) lo-=2;
    while (covered(hi)) hi+=2;
    count++;
    best=Math.max(best,hi-lo);
  }
  visit([]);
  if (!distinct || count!==120 || best!==published) throw Error("Reserve comparison");
  console.log("ordinary",n,"holes",holes.join(","),"distinct",distinct,"trials",count,"best",best);
});

// Paired rows 1 and 2, Ziller & Morack, remainders_2.txt, n=21.
const seeds = [[1,3,2,6,1,5,7,9,10,9,4,5,6,9,18,26,30,9,2,16,17,38,19,27,15,10,11,48,38,51,50,25,54,48,14,7,57,16],[1,4,1,4,3,7,1,12,2,3,15,14,17,14,13,5,4,25,28,14,10,30,31,23,46,4,2,18,32,45,21,46,48,54,68,4,56,15]];
for (const [index,row] of seeds.entries()) {
  const base = t => row.some((v,i) => (t-v)%primes[2+(i>>1)]===0);
  for (let t=0;t<=437;t++) if (base(t)!==(0<t && t<437)) throw Error("Seed");
  let best=0, total=0, patterns=[];
  for (let i=0;i<79;i++) for (let j=i+1;j<79;j++) {
    const hit = t => base(t)||(t-i)%79===0||(t-j)%79===0;
    let a=1,b=436;
    while (hit(a-1)) a--;
    while (hit(b+1)) b++;
    total++;
    if (b-a+1>best) { best=b-a+1; patterns=[]; }
    if (b-a+1===best) patterns.push([i,j,a,b]);
  }
  if (best!==456 || total!==3081 || patterns.length!==2) throw Error("Pair comparison");
  console.log("paired",index+1,"trials",total,"best",best,JSON.stringify(patterns));
}
