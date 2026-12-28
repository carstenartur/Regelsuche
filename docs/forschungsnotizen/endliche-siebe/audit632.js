"use strict";

// Recompute the rank tables from the historical inputs in blocks.js.
// All coordinates here are half-distances. Node.js, no dependencies.
// The Lean proof does not read or execute this audit.
const { readFileSync } = require("node:fs");
const source = name => readFileSync(__dirname + "/" + name, "utf8").replace(/\r\n/g,"\n");
const lean = source("lean/Sieve632.lean");
const raw = source("blocks.js");
const B = JSON.parse(raw.split("const H = ")[1].split(";\n")[0]).map(b => b/2);
for (const [,i,v] of raw.matchAll(/^H\[(\d+)\] = (\d+);/gm)) B[+i] = +v/2;
for (let i=0; i<B.length; i++) B[i] ??= 0;

// The largest known additive decomposition for each rank difference.
// Only the exhibited decomposition needs checking in the proof.
const h = new Int32Array(632), split = new Int32Array(632);
const P = [3,5,7,11,13,17,19,23,29,31,37,41,43,47];
for (let i=1;i<632;i++) {
  for (let j=1;j<=i && j<=384;j++) {
    if (B[j+1] && h[i]<h[i-j]+B[j+1]) {
      h[i]=h[i-j]+B[j+1];
      split[i]=j;
    }
  }
}

// The predecessor heuristic selects jumps between the four ends and the
// middle window. Missing a useful edge only weakens the propagated bounds.
const pred = Array.from({length:632},(_,b) => {
  const row=[];
  for (let u=0;u<b;u++) {
    const s=b-u;
    if (s===1 || s>384 || !B[s+1] || 2138-h[631-u]+h[s]<=h[b]) continue;
    const middle = (u<=8 && b>=289 && b<=342) || (b>=623 && u>=289 && u<=342);
    const across = [384,369,341,342].includes(s);
    const ends = (u<=8 || (u>=384 && u<=392)) && ((b>=239 && b<=247) || b>=623);
    if (middle || across || ends) row.push(u);
  }
  return row;
});

function compare(key,values) {
  const rhs = lean.split("def "+key+" : ")[1].split(":= #")[1].split("\ndef ")[0].split("\n\n")[0];
  if (JSON.stringify(JSON.parse(rhs))!==JSON.stringify(Array.from(values)))
    throw Error("Table mismatch in "+key);
}
compare("B",B);
compare("heights",h);
compare("cuts",split);
compare("plan",pred);
if (!lean.includes("def mods : List Nat := ["+P.join(",")+"]")) throw Error("Moduli");
console.log("checked rank differences",h.length,"extra predecessors",pred.flat().length);
if (process.argv.includes("--tables-only")) process.exit(0);

const fixed=new Int32Array(632), blocked=new Uint8Array(2139);
const x=new Int32Array(632), y=new Int32Array(632);
const tab=P.map(()=>new Uint8Array(48)), states=P.map(()=>0);
let visits=0;
function visit(remaining) {
  visits++;
  for (const rev of [false,true]) {
    const z=rev?y:x;
    let t=0;
    for (let i=0;i<632;i++) {
      if (t<h[i]) t=h[i];
      const row=pred[i];
      for (let k=0;k<row.length;k++) {
        const j=row[k], v=z[j]+h[i-j];
        if (v>t) t=v;
      }
      while (blocked[rev?2138-t:t]) t++;
      if (t+h[631-i]>2138) return;
      z[i]=t++;
    }
  }
  if (!remaining.length) throw Error("Open branch");
  let nf=0;
  for (let i=0;i<632;i++) if (x[i]+y[631-i]===2138) fixed[nf++]=x[i];
  let p=remaining[0],best=1000;
  for (const q of remaining) {
    if (q!==remaining[0] && (nf<remaining[0] || best+nf<=q)) break;
    const used=tab[P.indexOf(q)];
    used.fill(0);
    let count=q;
    for (let i=0;i<nf && count;i++) {
      const r=fixed[i]%q;
      if (!used[r]) { used[r]=1; count--; }
    }
    if (!count) return;
    if (count<best) { best=count; p=q; }
  }
  states[P.indexOf(p)]++;
  const rest=remaining.filter(u=>u!==p), used=tab[P.indexOf(p)];
  // Zero is always forced. Recursive calls only touch rows for other primes.
  if (!used[0]) throw Error("Origin not pinned");
  for (let v=1;v<p;v++) {
    if (used[v]) continue;
    for (let j=v;j<=2138;j+=p) blocked[j]++;
    visit(rest);
    for (let j=v;j<=2138;j+=p) blocked[j]--;
  }
}
visit(P);
console.log("nodes",visits);
console.log("moduli",P.join(","));
console.log("nonempty splits",states.join(","));
