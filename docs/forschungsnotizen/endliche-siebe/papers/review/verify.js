"use strict";

// Run from any directory. No search program, network or package install needed.
const { readFileSync } = require("node:fs");
const path = require("node:path");
const read = file => readFileSync(path.resolve(__dirname, file), "utf8").replace(/\r\n/g, "\n");
function insist(ok, message) { if (!ok) throw new Error(message); }

function parse(ordinary, paired) {
  const rows = [...ordinary.matchAll(/\((100|150|200),\s*(\d+),\s*int\(\s*((?:"\d+"\s*)+)\)\),/g)]
    .map(m => [+m[1], +m[2], BigInt(m[3].replace(/\D/g, ""))]);
  const m = paired.match(/^a = (\d+)\nb = (\d+)$/m);
  insist(rows.length===3 && m && paired.includes("good == [0, 2742]"), "Unexpected witness format");
  rows.push([22,2742,BigInt(m[1]),BigInt(m[2])]);
  return rows;
}

// Eratosthenes and a union of arithmetic progressions.
// No gcd, product construction, CRT or search heuristic is involved.
const sieve = new Uint8Array(1224);
const primes = [];
for(let p=2;p<sieve.length;p++) {
  if(sieve[p]) continue;
  primes.push(p);
  for(let k=p*p;k<sieve.length;k+=p) sieve[k]=1;
}
const expected = [[100,2058,541],[150,3562,863],[200,5190,1223],[22,2742,79]];

function survivors(n, length, starts) {
  const removed = new Uint8Array(length+1);
  for(const p of primes.slice(0,n)) {
    for(const a of starts) {
      const first=Number((BigInt(p)-a%BigInt(p))%BigInt(p));
      for(let t=first;t<=length;t+=p) removed[t]=1;
    }
  }
  return Array.from(removed.keys()).filter(t=>removed[t]===0);
}
function exact(n, B, starts) {
  const good=survivors(n,B,starts);
  return good.length===2 && good[0]===0 && good[1]===B;
}

const rows=parse(read("../ordinary.md"),read("../paired.md"));
const lean=read("../../lean/PrimorialGaps.lean");
let negative=0;
for(const [i,[n,B,...starts]] of rows.entries()) {
  insist([n,B,primes[n-1]].join()===expected[i].join(),"Index, prime or distance mismatch");
  insist(starts.every(a=>a>0n && a%2n===1n),"Nonpositive or even starting value");
  const names=n===22?["A","B"]:[String(n)];
  for(const [j,id] of names.entries()) {
    const re=new RegExp("def start"+id+" : Nat :=\\s*(\\d+)");
    const value=lean.match(re);
    insist(value && BigInt(value[1])===starts[j],"Lean integer mismatch "+id);
  }
  insist(exact(n,B,starts),"Coprimality gap failed at n="+n);
  console.log("n="+n,"prime="+primes[n-1],"survivors=0,"+B,"excluded="+(B-1));
  for (const [L,as] of [[B-2,starts],[B+2,starts],[B,starts.map(a=>a+2n)]]) {
    insist(!exact(n,L,as),"Mutation accepted at n="+n);
    negative++;
  }
}
console.log("negative controls rejected="+negative);
