"use strict";

// Invoke from the research directory. No npm dependencies.
// Optional argument: the pinned literature/bounds/admissible-tuple.csv.
const { readFileSync } = require("node:fs");
const read = path => readFileSync(path,"utf8");
const lean = read("lean/RankBounds.lean");
const published = JSON.parse(read("blocks.js").split("const H = ")[1].split(";\n")[0]);
published[370]=2530;
published[385]=2656;
const targets = new Map(), open = new Map();
for (const line of read("comparison.csv").trim().split("\n").slice(1)) {
  const [k,old,value,gain,upper]=line.split(",").map(Number);
  if (value-old!==gain || value>upper || old>=upper || open.has(k)) throw Error(line);
  open.set(k,[old,upper]);
  if (gain>0 && k!==632) targets.set(k,value);
}
if (targets.size!==56 || open.size!==63) throw Error("Unexpected table size");

if (process.argv[2]) {
  const ref = new Map();
  for (const line of read(process.argv[2]).trim().split("\n").slice(1)) {
    const [label,lower,upper] = line.split(",");
    const k=Number(label.replace("admissible-tuple-",""));
    if (!Number.isInteger(k)) throw Error(label);
    const [lo,hi]=ref.get(k)||[0,Infinity];
    ref.set(k,[Math.max(lo,+lower),upper ? Math.min(hi,+upper) : hi]);
  }
  let count=0;
  for (const [k,[a,b]] of ref) {
    if (a>b || !Number.isFinite(b)) throw Error("Inconsistent source "+k);
    if (published[k]!=null && a!==published[k]) throw Error("Input "+k);
    if (a<b) {
      count++;
      if (open.get(k)?.join()!==[a,b].join()) throw Error("Comparison "+k);
    }
  }
  if (ref.size!==404 || count!==63) throw Error("Source changed");
  console.log("source sizes",ref.size,"open",count);
}

const mods = [3,5,7,11,13,17,19,23,29,31];
const gap={};
for(const name of ["smallGap","wideGap"]) {
  const def=lean.split("def "+name+" : Nat → Nat\n")[1].split("  | _ => 0")[0];
  const g=new Map();
  for(const [,s,v] of def.matchAll(/\| (\d+) => (\d+)/g)) {
    if (published[+s+1]!==+v || g.has(+s)) throw Error(name+" "+s);
    g.set(+s,+v);
  }
  if (g.size!==(name==="smallGap"?7:68)) throw Error("Gap table");
  gap[name]=g;
}
let visits=0,maxSeek=0,distinct=0;
for(const [k,target] of targets) {
  const part=lean.split("def guide"+k+" : String :=\n")[1].split("\n\n")[0];
  const code=[...part.matchAll(/"([0-9 ,]+)"/g)].map(m=>m[1]).join("");
  const data=code.split(",").map(r=>r.split(" ").map(Number));
  distinct+=data.length;
  const proof=lean.split("theorem h"+k+" (")[1].split("\n\n")[0];
  const [,name,points,d,root,id]=proof.match(/certified (\w+) (\d+) (\d+) (\d+) guide(\d+)/);
  if (+points!==k || +id!==k || +d!==target) throw Error("Theorem "+k);
  const omit=[[2,1]];
  function check(idx) {
    visits++;
    if (omit.length>16 || !data[idx]) throw Error("Invalid branch");
    const [p,...row]=data[idx];
    if (p) {
      if (!mods.includes(p) || row.length!==p-1) throw Error("Split "+p);
      for(let r=1;r<p;r++) {
        omit.push([p,r]);
        check(row[r-1]);
        omit.pop();
      }
    } else {
      let i=0,v=0;
      for(const s of row) {
        i+=s;
        if (!gap[name].has(s) || i>=k) throw Error("Step "+s);
        v+=gap[name].get(s);
        let skip=0;
        while (skip<256 && omit.some(([m,r])=>v%m===r)) { v++; skip++; }
        maxSeek=Math.max(maxSeek,skip);
      }
      if (v<target) throw Error("Insufficient bound "+k);
    }
  }
  check(+root);
}
console.log("rank bounds",targets.size,"stored rows",distinct,"visits",visits,"max seek",maxSeek);
