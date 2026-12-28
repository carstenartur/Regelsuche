package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Single-use experiment. Supply as the sole provider with the standard candidate ceiling. */
public final class AdaptivePortfolio implements EquationCandidateProvider {
    private final JointBlockCandidates learned;
    private final Map<String,ResidualBlocks.Rule> sources;
    private final List<ScientificFormula> proposals=new ArrayList<>();
    private final List<String> origins=new ArrayList<>();
    private final Map<ScientificFormula,ScientificFormulaFit.Result> fits=new java.util.IdentityHashMap<>();
    private final Map<String,Long> counters=new HashMap<>();
    private boolean started;
    private final boolean transfer;
    private final boolean preserve;
    private final boolean ratios;
    private final boolean profiles;
    private ScientificFormula profiled;
    private boolean linked;
    private boolean fm;
    private boolean inversePhase;
    private boolean reserveComposition;
    private boolean signalAware;
    private boolean reversible;
    private AdaptiveInverseCandidates inverseProvider=new AdaptiveInverseCandidates();

    /** Use the chosen phase strategy within the same recursive stage grant. */
    public static AdaptivePortfolio reversible(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources,
                                               AdaptiveInverseCandidates provider) {
        var portfolio=reversible(learned,sources);
        portfolio.inverseProvider=java.util.Objects.requireNonNull(provider);
        return portfolio;
    }
    private boolean robust;
    private boolean sparse;
    private long sparseSpent;
    private ScientificFormula discovered;

    /** Share the joint screening allowance for fitting-only sparse identities. */
    public static AdaptivePortfolio sparse(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=robust(learned,sources);
        portfolio.sparse=true;
        return portfolio;
    }

    public Optional<ScientificFormula> sparseProposal() { return Optional.ofNullable(discovered); }
    public long sparseWork() { return sparseSpent; }

    /** Compare a fitted sparse candidate in relative units when the ordinary
     * absolute tolerance would mark even the zero function as a complete fit. */
    public TailSelection selectSparse(EquationSearchResult result,double[][] x,double[] y) {
        var base=TailSelection.select(result,x,y,row->true);
        var candidate=originals.get(discovered);
        if (!sparse || candidate==null || candidate==base.selected()
                || base.checks()+2L*y.length>100_000
                || !java.util.Arrays.stream(y).allMatch(v->Math.abs(v)<1e-10)
                || result.ranked().stream().noneMatch(r->r.model()==candidate)) return base;
        int checks=base.checks();
        boolean exact=true, previous=true;
        for (int i=0;i<y.length;i++) {
            double tolerance=1e-9*Math.abs(y[i])+1e-300;
            exact &= Math.abs(candidate.predict(x[i])-y[i])<=tolerance;
            previous &= Math.abs(base.selected().predict(x[i])-y[i])<=tolerance;
            checks+=2;
        }
        return new TailSelection(base.original(),exact && !previous ? candidate : base.selected(),
                checks,base.inspected()+1,base.warning());
    }

    /** Opt in to noisy inverse proposals inside the existing generation grant. */
    public static AdaptivePortfolio robust(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        var portfolio = reversible(learned, sources);
        portfolio.robust = true;
        return portfolio;
    }

    /** Try reversible joins on non-oscillatory fitting data inside the generation allowance. */
    public static AdaptivePortfolio reversible(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=signalAware(learned,sources);
        portfolio.reversible=true;
        return portfolio;
    }

    /** Spend the screening margin on signal structure before allocating the final stages. */
    public static AdaptivePortfolio signalAware(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=recursiveModulated(learned,sources);
        portfolio.signalAware=true;
        return portfolio;
    }

    /** Opt in to inverse composition and phase recursion within the remaining grant. */
    public static AdaptivePortfolio recursiveModulated(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        return recursiveModulated(learned,sources,false);
    }

    /** A reserved share trades denominator exploration for earlier access to inverse composition. */
    public static AdaptivePortfolio recursiveModulated(JointBlockCandidates learned,
            Map<String,ResidualBlocks.Rule> sources,boolean reserveComposition) {
        var portfolio=modulated(learned,sources);
        portfolio.reserveComposition=reserveComposition;
        portfolio.inversePhase=true;
        return portfolio;
    }

    public static AdaptivePortfolio modulated(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=linked(learned,sources);
        portfolio.fm=true;
        return portfolio;
    }

    public static AdaptivePortfolio linked(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=profiled(learned,sources);
        portfolio.linked=true;
        return portfolio;
    }
    private final Map<ScientificFormula,EquationModel> originals=new java.util.IdentityHashMap<>();
    private final Map<Integer,String> skipped=new HashMap<>();
    private long used;

    public AdaptivePortfolio(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        this(learned,sources,false);
    }

    /** Transfer unused grammar and projection work to the inverse-tree stage. */
    public AdaptivePortfolio(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources, boolean transfer) {
        this(learned,sources,transfer,false);
    }

    /** Optionally retain a fitting-consistent original in competition with its refit. */
    public AdaptivePortfolio(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources,
                             boolean transfer,boolean preserve) {
        this(learned,sources,transfer,preserve,false);
    }

    /** Use the previously unspent generation allowance, retaining the ten percent reserve. */
    public AdaptivePortfolio(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources,
                             boolean transfer,boolean preserve,boolean ratios) {
        this(learned,sources,transfer,preserve,ratios,false);
    }

    public static AdaptivePortfolio profiled(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources) {
        return new AdaptivePortfolio(learned,sources,true,true,true,true);
    }

    private AdaptivePortfolio(JointBlockCandidates learned, Map<String,ResidualBlocks.Rule> sources,
                              boolean transfer,boolean preserve,boolean ratios,boolean profiles) {
        this.profiles=profiles;
        this.ratios=ratios;
        this.preserve=preserve;
        this.transfer=transfer;
        this.learned=java.util.Objects.requireNonNull(learned);
        this.sources=Map.copyOf(sources);
    }
    @Override public String id() { return "adaptive_portfolio_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        if (started || c.budget().maxCandidates()>768 || units<0 || units>1_000_000_000_000L)
            throw new IllegalArgumentException("single run with bounded candidate count required");
        started=true;
        var blocks=new ResidualBlocks(c,sources,deadline);
        run(learned.withGenerationLimit(Math.min(120_000,units/20)),c,units/20,deadline);
        blocks.prefix(units/20-used);
        used+=blocks.used();
        long prefix=blocks.used();
        counters.put("grammar",used);
        if (sparse && !deadline.stopRequested()) {
            long available=Math.max(0,units-used);
            // Tiny responses need a second pass in rescaled coordinates.
            boolean damped=java.util.Arrays.stream(c.targets()).allMatch(y->Math.abs(y)<1e-10);
            var generator=new SparseEnvelope(c,Math.min(damped ? units/8 : units/12,available),deadline);
            discovered=generator.search();
            used+=generator.spent();
            sparseSpent=generator.spent();
        }
        long joint=units/4-sparseSpent;
        long before=used;
        run(new PhaseBlockCandidates(),c,Math.min(joint,240_000),deadline);
        blocks.screen(joint-(used-before));
        used+=blocks.used()-prefix;
        // Keep stage totals additive even when the optional sparse pass shares this grant.
        counters.put("joint",used-before+sparseSpent);
        counters.put("screened",(long)blocks.screens());
        // Compute transferable work before charging the independent signal probe.
        long slack=transfer ? units/20+joint+sparseSpent-used : 0;
        // Protect a slice for composition even when the denominator stages saturate.
        long reserve=reserveComposition ? units*9/100 : 0;
        long margin=units/200;
        ScientificFormula early=null;
        if (signalAware) {
            var signal=SignalAllocation.probe(c,units,deadline);
            used+=signal.spent();
            margin-=signal.spent();
            reserve=signal.reserve();
            early=signal.exact();
            counters.put("signalWork",signal.spent());
            counters.put("signalCrossings",(long)signal.crossings());
            counters.put("signalExact",early==null ? 0L : 1L);
        }
        if (inversePhase) counters.put("inverseReserve",reserve);
        recursiveStages(c,units,deadline,blocks,slack,reserve,early);
        if (ratios && !deadline.stopRequested()) {
            long available=Math.max(0,units*9/10-used+(units/200-margin));
            var shared=new SharedRatioSearch(c,available,deadline);
            var added=shared.search();
            append("shared_"+shared.source(),added);
            long extra=available-shared.remaining();
            used+=extra;
            counters.put("sharedWork",extra);
            counters.put("sharedSystems",(long)shared.systems());
            counters.put("sharedRefinements",(long)shared.refinements());
            counters.put("sharedProposals",(long)added.size());
        }
        completeSearch(c,units,deadline,margin,reserve,early);
        recoverStructure(c,units,deadline,margin);
        counters.put("proposed",(long)proposals.size());
        String status=deadline.stopRequested() ? deadline.termination().name() : "COMPLETED";
        return new Generation(proposals,Optional.of(new EquationGenerationEvidence(id(),"adaptive/v1",status,
                EquationCandidateWorkBudget.GENERATION_UNIT,units,used,
                Map.of("reserve",profiles ? margin : units/10,"sources",(long)sources.size()),counters,
                status.equals("COMPLETED") ? Set.of() : Set.of(status))));
    }

    private void recursiveStages(EquationCandidateContext c,long units,EquationSearchDeadline deadline,
            ResidualBlocks blocks,long slack,long reserve,ScientificFormula early) {
        var stages=List.<EquationCandidateProvider>of(new StructureReconstructionCandidates(),
                new RecursiveStructureCandidates(),NestedDecompositionCandidates.guarded(),
                NestedDecompositionCandidates.chains(7),new CoupledSubtreeCandidates(),
                new RecursiveDenominatorCandidates(),new InverseTreeCandidates(),
                inverseProvider,new AdaptiveBranchCandidates());
        ScientificFormula joined=null;
        boolean affine=false;
        long joinWork=0;
        long before=used;
        long remaining=units*35/100;
        counters.put("slack",slack);
        int left=stages.size();
        for (var stage:stages) {
            long start=used;
            long share=remaining/left--;
            if (stage instanceof InverseTreeCandidates) {
                share+=slack;
                remaining+=slack;
            }
            // Debit the join from the last recursive branch itself. Its unused
            // grant can still flow downstream to the denominator stages.
            if (stage instanceof AdaptiveBranchCandidates && reversible && early==null
                    && reserve==0 && !deadline.stopRequested()) {
                var join=new ReversibleJoin(c,Math.min(units/25,share),deadline);
                joined=join.search();
                affine=join.affineHit();
                joinWork=join.spent();
                used+=joinWork;
                share-=joinWork;
                counters.put("joinWork",joinWork);
                counters.put("joinChecks",(long)join.checks());
                counters.put("joinAdded",joined==null ? 0L : 1L);
            }
            if (robust && stage instanceof AdaptiveBranchCandidates && joined == null && early == null) {
                var fit = RobustInverse.search(c, Math.min(share, units/40), deadline);
                used += fit.work();
                share -= fit.work();
                counters.put("robustWork", fit.work());
                if (fit.formula() != null) append("robust_inverse", List.of(fit.formula()));
            }
            run(stage,c,share,deadline);
            remaining-=used-start;
        }
        counters.put("recursive",used-before-joinWork);
        long initial=blocks.used();
        blocks.deepen(units/4);
        long deep=blocks.used()-initial;
        used+=deep;
        counters.put("deep",deep);
        counters.put("steps",(long)blocks.steps());
        counters.put("improvements",(long)blocks.improvements());
        append("residual",blocks.proposals());
        if (joined!=null) append(affine ? "reversible_affine" : "reversible",List.of(joined));
    }

    private void run(EquationCandidateProvider provider,EquationCandidateContext c,long grant,EquationSearchDeadline deadline) {
        if (grant==0 || deadline.stopRequested()) return;
        var output=provider.generate(c,grant,deadline);
        var evidence=output.evidence().orElseThrow();
        if (evidence.consumedUnits()>grant || !EquationCandidateWorkBudget.GENERATION_UNIT.equals(evidence.unit()))
            throw new IllegalStateException("generation ledger");
        used+=evidence.consumedUnits();
        counters.put("stage"+counters.size(),evidence.consumedUnits());
        append(provider.id(),output.proposals());
    }
    private void append(String id,List<ScientificFormula> list) {
        proposals.addAll(list);
        for (int i=0;i<list.size();i++) origins.add(id);
    }
    Optional<EquationModel> original(ScientificFormula proposal, double[][] x, double[] y,
                                     EquationCandidateBudget budget, FormulaSearchWork work) {
        if (!preserve || work.stopped()) return Optional.empty();
        var assessment=ScientificFormulaFit.assessStructure(proposal,x[0].length,x.length,budget);
        if (!assessment.eligible()) return Optional.empty();
        int nodes=FormulaTreeOps.nodes(proposal.tree());
        for (int i=0;i<y.length;i++) {
            if (!work.evaluate(nodes)) return Optional.empty();
            double error=Math.abs(proposal.applyAsDouble(x[i])-y[i]);
            if (!Double.isFinite(error) || (proposal!=profiled && error>1e-8+1e-6*Math.abs(y[i]))) return Optional.empty();
        }
        if (!work.candidate()) return Optional.empty();
        int parameters=assessment.parameterCount();
        var model=new EquationModel("original_portfolio_v1",proposal.expression(),
                Math.max(1,proposal.operationCount()+parameters),parameters,proposal);
        originals.put(proposal,model);
        return Optional.of(model);
    }

    void skipped(int index,String reason) { skipped.put(index,reason); }

    @Override public void observe(EquationCandidateFeedback feedback) { fits.put(feedback.proposal(),feedback.fit()); }

    public record Path(int index,String source,ScientificFormula proposal,String fitStatus,
                       Optional<EquationModel> fitted,int rank,boolean retained,boolean selected,
                       int originalRank,boolean originalRetained,boolean originalSelected) {}
    public record Variant(int proposalIndex,boolean original,int rank,boolean retained,boolean selected) {}

    /** Trace decimal simplifications separately. They do not inherit their parent's rank or selection. */
    public List<Variant> variants(EquationSearchResult result,FamilyShortlist view) {
        var ranks=new java.util.IdentityHashMap<EquationModel,Integer>();
        int rank=0;
        for (var entry:result.ranked()) ranks.put(entry.model(),++rank);
        var variants=new ArrayList<Variant>();
        for (var path:paths(result,view)) {
            if (path.rank()==0 && path.originalRank()==0) continue;
            for (var pair:result.coefficientComparisons()) {
                var parent=pair.unrestricted().model();
                var child=pair.restricted().model();
                boolean original=parent==originals.get(path.proposal());
                if (original || parent==path.fitted().orElse(null)) {
                    variants.add(new Variant(path.index(),original,ranks.get(child),
                            view.entries().stream().anyMatch(r->r.model()==child),view.selected().model()==child));
                }
            }
        }
        return List.copyOf(variants);
    }

    /** Resolve identity against the actual validated models, never by approximate expression matching. */
    public List<Path> paths(EquationSearchResult result,FamilyShortlist view) {
        var ranks=new java.util.IdentityHashMap<EquationModel,Integer>();
        int rank=0;
        for (var entry:result.ranked()) ranks.put(entry.model(),++rank);
        var paths=new ArrayList<Path>();
        var seen=new java.util.HashSet<de.regelsuche.ast.Expr>();
        for (int i=0;i<proposals.size();i++) {
            var proposal=proposals.get(i);
            boolean duplicate=!seen.add(proposal.tree());
            var fit=duplicate ? null : fits.get(proposal);
            var model=fit==null ? Optional.<EquationModel>empty() : fit.model();
            var value=model.orElse(null);
            String status=duplicate ? "DUPLICATE" : fit==null ? skipped.getOrDefault(i,"NOT_ATTEMPTED") : fit.status().name();
            var original=duplicate ? null : originals.get(proposal);
            paths.add(new Path(i,origins.get(i),proposal,status,model,ranks.getOrDefault(value,0),
                    view.entries().stream().anyMatch(r->r.model()==value),view.selected().model()==value,
                    ranks.getOrDefault(original,0),view.entries().stream().anyMatch(r->r.model()==original),
                    view.selected().model()==original));
        }
        return List.copyOf(paths);
    }

    private void completeSearch(EquationCandidateContext c,long units,EquationSearchDeadline deadline,
            long margin,long reserve,ScientificFormula early) {
        if (profiles && !deadline.stopRequested()) {
            var stage=new ProfiledRatios(c,Math.min(4_000_000L,Math.max(0,units-used-margin-reserve)),deadline);
            var extra=stage.search();
            if (!extra.isEmpty()) profiled=extra.getFirst();
            append("profile_"+stage.kind(),extra);
            used+=stage.used();
            counters.put("profileWork",stage.used());
            counters.put("profileTrials",(long)stage.trials());
            counters.put("profileRefinements",(long)stage.refinements());
            counters.put("profileAdded",(long)extra.size());
            counters.put("profileRobust",(long)stage.robust());
            counters.put("profileRecursive",(long)stage.recursive());
            counters.put("profileWeighted",stage.robustWinner()?1L:0L);
        }
        if (linked && !deadline.stopRequested()) {
            var stage=new LinkedDenominators(c,Math.max(0,units-used-margin-reserve),deadline);
            var extra=stage.search();
            append("linked_"+stage.kind(),extra);
            used+=stage.used();
            counters.put("linkedWork",stage.used());
            counters.put("linkedTrials",(long)stage.trials());
            counters.put("linkedChecks",(long)stage.checks());
            counters.put("linkedAdded",(long)extra.size());
            counters.put("linkedRejected",(long)stage.rejected());
        }
        if (fm && !deadline.stopRequested()) {
            var stage=new FrequencyModulationCandidates().generate(c,Math.max(0,units-used-margin-reserve),deadline);
            var info=stage.evidence().orElseThrow();
            used+=info.consumedUnits();
            append("fm_"+info.counters().get("modes"),stage.proposals());
            counters.put("fmWork",info.consumedUnits());
            counters.put("fmAdded",(long)stage.proposals().size());
            info.counters().forEach((name,value)->counters.put("fm"+name,value));
        }
        if (early!=null && !deadline.stopRequested()) {
            append("fm_inverse",List.of(early));
            counters.put("inverseWork",0L);
            counters.put("invadded",1L);
        } else if (inversePhase && !deadline.stopRequested()) {
            long grant=Math.max(0,units-used-margin);
            var extra=new InverseCompositionCandidates().generate(c,grant,deadline);
            var info=extra.evidence().orElseThrow();
            used+=info.consumedUnits();
            counters.put("inverseWork",info.consumedUnits());
            info.counters().forEach((key,value)->counters.put("inv"+key,value));
            append("fm_inverse",extra.proposals());
        }
    }

    private boolean structured;
    private String structuredSource="none";
    private long structuredWork;

    public String structuredSource() { return structuredSource; }
    public long structuredWork() { return structuredWork; }

    /** Opt in to interval-based simplification, joint fitting and bounded recursive composition. */
    public static AdaptivePortfolio structured(JointBlockCandidates learned,Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=subtreeJoin(learned,sources);
        portfolio.structured=true;
        return portfolio;
    }

    private boolean subtrees;

    /** Join generated operands using the unspent allowance after the inverse stages. */
    public static AdaptivePortfolio subtreeJoin(JointBlockCandidates learned,Map<String,ResidualBlocks.Rule> sources) {
        var portfolio=recursiveInverse(learned,sources,3);
        portfolio.subtrees=true;
        return portfolio;
    }

    private int inverseDepth;

    /** Optional fitting-only search using just the unspent generation allowance. */
    public static AdaptivePortfolio recursiveInverse(JointBlockCandidates learned,
            Map<String,ResidualBlocks.Rule> sources,int depth) {
        if (depth<1 || depth>3) throw new IllegalArgumentException("expected depth 1 to 3");
        var portfolio=sparse(learned,sources);
        portfolio.inverseDepth=depth;
        return portfolio;
    }

    private void recoverStructure(EquationCandidateContext c,long units,EquationSearchDeadline deadline,long margin) {
        if (discovered!=null) append("sparse_envelope",List.of(discovered));
        if (inverseDepth>0 && discovered==null && proposals.size()<c.budget().maxCandidates()
                && units-used>margin && !deadline.stopRequested()) {
            var extra=new SparseEnvelope(c,units-used-margin,deadline);
            discovered=extra.inverse(inverseDepth);
            used+=extra.spent();
            sparseSpent+=extra.spent();
            counters.merge("inverseWork",extra.spent(),Long::sum);
            if (discovered!=null) append("recursive_inverse_pairs",List.of(discovered));
        }
        if (subtrees && discovered==null && proposals.size()<c.budget().maxCandidates()
                && units-used>margin && !deadline.stopRequested()) {
            var join=new SubtreeJoin(c,Math.min(3_000_000L,units-used-margin),deadline);
            discovered=join.search();
            used+=join.spent();
            counters.merge("inverseWork",join.spent(),Long::sum);
            if (discovered!=null) append("subtree_join",List.of(discovered));
        }
        if (structured && discovered==null && proposals.size()<c.budget().maxCandidates()
                && units-used>margin && !deadline.stopRequested()) {
            var stage=new StructuredRecovery(c,Math.min(6_000_000L,units-used-margin),deadline);
            discovered=stage.search();
            used+=stage.spent();
            structuredWork=stage.spent();
            counters.merge("inverseWork",structuredWork,Long::sum);
            if (discovered!=null) {
                structuredSource=stage.source();
                append("structured_"+structuredSource,List.of(discovered));
            }
        }
    }
}
