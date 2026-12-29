// Typst 0.15.2, bundled fonts
#let title = "Counting coprime integers in short intervals"
#let sub = "A relative lower bound verified in Lean and a finite sampling study"
#let ink = rgb("#172c40")
#let sea = rgb("#00655e")
#let root = "https://github.com/carstenartur/Regelsuche"
#let src = root + "/blob/29e72ed08cf6e76ea2101a665bca2de816acc68d/docs/forschungsnotizen/jacobsthal/"
#let upstream = "https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/"
#let audit = root + "/actions/runs/51338616796/job/158603843376"
#set document(title: title + ": " + sub, author: "Carsten Hammer", date: datetime(year:2026,month:12,day:23), keywords: ("Jacobsthal function","interval sieve","coprimality","Lean 4"))
#let tag(body) = text(size:8.3pt,weight:"bold",fill:sea,tracking:0.5pt,body)
#set page(paper:"a4",margin:(x:23mm,top:25mm,bottom:23mm),
  header: [#tag[REGELSUCHE  /  RESEARCH NOTE] #h(1fr) #text(size:9pt)[Number theory · December 2026]
    #v(-5pt)#line(length:100%,stroke:0.6pt+sea)],
  footer: [#line(length:100%,stroke:0.4pt+rgb("#b7c8c8"))#v(-4pt)
    #text(size:9pt)[C. Hammer  /  Coprime integers in short intervals] #h(1fr) #tag[V1.0   /   #context counter(page).display("1 / 1",both:true)]])
#set text(font:"Libertinus Serif",size:11.5pt,lang:"en",fill:ink)
#set par(leading:0.58em,justify:true,spacing:0.8em)
#show link: set text(fill:sea)
#show raw: set text(size:9.4pt)
#show heading.where(level:1): set text(size:21pt,fill:ink)
#show heading.where(level:2): set text(size:14pt,fill:sea)
#let boxnote(body)=block(fill:rgb("#edf6f4"),stroke:(left:2pt+sea),inset:11pt,width:100%,body)
#let kicker(n,body)=[#tag[#n   /   #body]#v(3pt)]
#kicker[01][RESULT]
#text(size:27pt,weight:"bold")[Counting coprime integers\
in short intervals]
#v(4pt)
#text(size:15pt,fill:sea)[#sub]
#v(9pt)
*Carsten Hammer*  ·  #link("https://orcid.org/0009-0005-1047-6381")[ORCID 0009-0005-1047-6381] #h(1fr) 23 December 2026

== Abstract
How many integers in a prescribed interval are coprime to a given modulus? We combine Banthia’s uniform count for arbitrary prime sets \[1\] with an averaging argument from an earlier Regelsuche note \[2\]. The result retains a factor proportional to the density of reduced residue classes. Lean 4 verifies the corollary for every signed starting point. A separate finite calculation illustrates what a count can guarantee when some candidates become unavailable.

== Statement
Let $Y$ and $m$ be positive integers, $b in ZZ$, and $I = {b, dots.c, b+Y-1}$. Write $omega(m)$ for the number of distinct prime divisors, $phi$ for Euler’s totient, and $rho(m)=phi(m)/m$. Put $L=log Y$ and $u=log L$, using natural logarithms. Define
$ C_m(I) = abs({n in I : gcd(n,m) = 1}). $
#boxnote[
  *Theorem 1 (relative count).* There are absolute constants $a > 0$ and $Y_0$ such that, for every $Y >= Y_0$, every positive $m$ satisfying
  $ omega(m) <= sqrt(Y) exp(a u^2), $
  and every $b in ZZ$, the following lower bound holds.
  $ C_m(I) >= a Y rho(m) u^2 / L. $
]
The same $a$ works in both inequalities. The threshold is independent of the modulus and interval location. The statement includes $m=1$. The proof gives no numerical threshold for use in a finite search.

== Why count rather than test existence?
If an interval contains at least $K$ coprime integers, any $K-1$ of its positions can be blocked while leaving a valid choice. For example, a cyclic scan of $m$ locations visits them all precisely when its stride is coprime to $m$. A lower bound on the number of such strides gives room for additional constraints.

#v(1fr)
#text(size:10pt)[*Status.* Research draft, version 1.0. Independent human review is pending. No claim of priority is made. The verification record and suggested citation appear on page 4.]
#pagebreak()
#kicker[02][PROOF]
= From an absolute count to a relative one
== 1. Reserve room for auxiliary primes
Banthia’s arbitrary-prime estimate \[1\] supplies an absolute $c>0$. For every sufficiently large $Y$, choose any set of at most $sqrt(Y) exp(c u^2)$ primes and forbid one residue class per prime. At least $c Y u^2/L^2$ indices in ${0,dots.c,Y-1}$ avoid all the forbidden classes, uniformly over their choice. This is the intermediate count used in the proof of equation (3) of \[1\].

Take $a=c/2$, $X=floor(sqrt(Y))$, and let $D$ be the set of primes dividing $m$. Let $T$ contain all primes up to and including $X$, and set $Q=T without D$. For $exp(a u^2) >= 2$ the hypothesis on $omega(m)$ gives
$ abs(D union Q) <= sqrt(Y) (exp(a u^2)+1) <= sqrt(Y) exp(c u^2). $
The last inequality uses $t+1<=t^2$ for $t>=2$. Prime divisors larger than $X$ remain in $D$.

== 2. Average the artificial exclusions
For $p in D$, forbid the index class $-b$ modulo $p$. Exactly $C_m(I)$ indices remain. For each $q in Q$, independently choose a uniform forbidden class. A fixed index survives this step for $q-1$ of the $q$ choices. With $P=product_(q in Q)(1-1/q)$, linearity of expectation yields
$ P C_m(I) >= c Y u^2 / L^2. $
The lower bound holds for every assignment. Distinct indices may have dependent survival events. Empty products equal one.

#boxnote[*Example.* Among the indices $0,dots.c,29$, exactly 20 are coprime to 3. Exclude one class modulo 2 and one modulo 5. Each index among the 20 survives four of the ten assignments. The average final count is $20 dot 4/10 = 8$. Here each assignment leaves exactly eight indices, since the block spans a full period.]

== 3. Recover the density
All products indexed by $p$ below range over primes. Separating the genuine divisors from the artificial primes gives
$ 1/P = product_(p <= X) (1-1/p)^(-1) dot product_(p in D inter T) (1-1/p)
    >= (sum_(n=1)^X 1/n) rho(m). $
The geometric expansion of the first product includes every reciprocal through $X$ by unique factorisation. Extending the second product to all of $D$ can only decrease it. The resulting product equals $rho(m)$. Finally,
$ sum_(n=1)^X 1/n >= log(X+1) >= L/2. $
Multiplication gives $C_m(I) >= (c/2) Y rho(m) u^2/L$, as claimed. #h(1fr) $square.stroked$

#v(1fr)
#text(size:10pt)[*Comparison.* On their common domain, the guaranteed lower bound gains a factor of order $log log Y$ over the earlier relative estimate \[2\]. The gain comes from the stronger absolute input. It measures the change in a guarantee. The actual count is unchanged.]
#pagebreak()
#kicker[03][FINITE APPLICATION]
= Choosing a stride for a cyclic scan
Consider $m = 614889782588491410$, the product of the first fifteen primes. A stride $s$ returns to the starting position after $m/gcd(s,m)$ steps. How many strides in any block of 4,096 integers visit all $m$ positions? We answer this finite question by an independent calculation \[3\], without substituting numbers into Theorem 1.

== A bound valid for every start
For an initial prime product $d <= 2310$, slide a window of length $y$ over all start residues modulo $d$. Record the minimum $L_d(y)$ and maximum $U_d(y)$ of the coprime counts. When a new prime $p$ is added, the removed candidates are precisely $p j$ with $gcd(j,d)=1$. Before the coprimality test, the indices $j$ with $p j$ in the window form a block of length $floor(y/p)$ or $ceil(y/p)$. Thus valid recursive bounds are
$ L_(d p)(y) &= max(0,L_d(y) - U_d(ceil(y/p))), \
  U_(d p)(y) &= U_d(y) - L_d(floor(y/p)). $
After the first extension these are bounds, possibly loose. The calculation keeps the best lower bound across the tested initial products. Related recursions for primorials appear in \[4\].

#let tab(rows)=block(width:100%)[
#set text(size:10.7pt)
#table(columns:(1.2fr,1fr,1fr,1fr,1fr,1fr),align:right,stroke:none,inset:5pt,
fill:(x,y)=>if y==0 {rgb("#dceeea")} else if calc.odd(y){rgb("#f3f6f7")},..rows)]
#tab(([*Length*],[64],[256],[1,024],[4,096],[65,536],
[Lower bound],[0],[12],[100],[*484*],[8,803],
[At $b=0$],[4],[40],[158],[561],[9,085]))
For $Y=4096$, the wheel $d=2310$ leaves $N >= 848$ candidates. The recursive bounds remove at most 364, so at least 484 remain. Even if 483 strides are forbidden, one valid stride survives. Without such extra restrictions, independent uniform draws with replacement from the wheel succeed with probability at least $1 - 364/848$ per draw. Six attempts suffice for 99% success because $(364/848)^6 < 0.01$. Uniform sampling of the full block needs at most 37 attempts for the same guarantee.

== Timings with precomputed residues
#tab(([*Wheel*],[None],[2],[30],[210],[2,310],
[GCD tests],[7.210],[3.606],[1.916],[1.643],[1.500],
[Time (µs)],[4.369],[2.276],[2.367],[*1.852*],[2.226]))
Each entry is the median of ten run averages per successful draw. Each run used the same 20,000 starting positions with $Y=4096$ and a rotating method order. CPython 3.12.16 on an AMD EPYC 9V74 timed interval lookup, sampling and GCD tests. Moving from 210 to 2310 reduced GCD calls but increased median time. Timing ranges overlap. The modulus favours small primes, and setup costs are excluded.

#v(1fr)
#text(size:10pt)[*Scope.* These are measurements of a sampling algorithm. The asymptotic theorem alone supplies neither these numerical guarantees nor a speedup.]
#pagebreak()
#kicker[04][VERIFICATION AND SOURCES]
= What Lean checked
The final declaration #link(src+"RelativeCount.lean")[#raw("RelativeCount.relative")] quantifies over all positive moduli and all integer origins, including negative origins. Its proof has no outstanding analytic hypotheses. The imported results and the transfer are linked as follows.

+ #link(upstream+"IntervalRate/Arbitrary.lean")[#raw("IntervalRate.arbitrary_of_beyond")] applied to #link(upstream+"Solution.lean")[#raw("BanksFordTao.survivor_count")] supplies the absolute count. The intermediate form controls the size of the prime set directly.
+ #link(src+"RelativeTransfer.lean")[#raw("RelativeTransfer.lean")] translates genuine classes, counts artificial choices and compares the two Euler products. For the small-prime product Lean uses #link(upstream+"h2/JacobsthalStrongProduct.lean")[#raw("precise_log 1")] in place of the harmonic sum on page 2. At $x=sqrt(Y)$ the logarithmic error is at most $6/log x$. Eventually this is at most $1/2$, below Euler’s constant $gamma$. Hence $product_(p <= x) (1-1/p) <= 1/log x = 2/L$.
+ The #link(audit)[Lean 4.34.1 verification run] on 23 December 2026 completed 7,728 upstream build jobs. The final axiom report lists exactly #raw("propext"), #raw("Classical.choice") and #raw("Quot.sound"). The finite study and the earlier November derivation are outside this declaration.

== Reproduction and attribution
From the #link(src+"REVIEW.md")[pinned research directory], run #raw("bash verify.sh") with Git, elan and GNU coreutils on Linux. Run #raw("python3 finite.py") with Python 3.10 or later for the separate finite checks and timings. The verification script checks the upstream input manifest and pins the quantitative project to #raw("f2f0c90ef8c3"). The three Lean files match those tested at #raw("140f68f93d54").

Generative AI contributed substantially to the derivation, literature search, exposition and code. Mechanical verification establishes the formal statement. Independent human review and the question of novelty remain open.

== References
#set text(size:10.5pt)
#set par(leading:0.48em,spacing:0.55em)
\[1\] R. Banthia. #link(upstream+"paper/rate.pdf")[_A quantitative lower bound for the interval sieve of Banks, Ford and Tao._] Prime coverings and the number of survivors, v0.3.0, 21 December 2026, §§1, 4–5.

\[2\] C. Hammer. #link(root+"/pull/1436")[_Regelsuche, Jacobsthal research note._] German original, 28 November 2026. See also the #link("https://github.com/mathcommunity/oai-math-revised/issues/97#issuecomment-7684842581")[discussion of the relative count].

\[3\] C. Hammer. #link(src+"finite.py")[_Finite interval counts and sampling benchmark._] Regelsuche, commit #raw("29e72ed08cf6"), 23 December 2026. #link(src+"applications.html")[Detailed measurements in German].

\[4\] F. Costello and P. Watts. #link("https://researchrepository.ucd.ie/rest/bitstreams/17125/retrieve")[_An upper bound on Jacobsthal’s function._] University College Dublin repository manuscript, Theorem 2.1.
#v(1fr)
#boxnote[*Suggested citation* \
Hammer, Carsten (2026). _#title: #sub._ Regelsuche Research Note, v1.0, 23 December. #link(root+"/pull/1802")[github.com/carstenartur/Regelsuche/pull/1802]]

