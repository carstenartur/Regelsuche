package de.regelsuche.egraph;

import com.fasterxml.jackson.databind.json.JsonMapper;
import de.regelsuche.assumption.Assumption;
import de.regelsuche.egraph.proof.ProofLimits;
import de.regelsuche.egraph.proof.ScalarCertificateCodec;
import de.regelsuche.egraph.proof.ScalarExtractionProof;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.TreeMap;

/** Uses only the historical public API so the same probe runs against independently compiled baseline sources. */
final class NativeScalarHistoricalSnapshot {
    static final String BASELINE = "da6ffdde95070b08bf1ada01702783372e0c19ec";
    private NativeScalarHistoricalSnapshot() { }

    static byte[] capture() {
        var json = new JsonMapper();
        var report = json.createObjectNode().put("schema", "regelsuche.native-scalar-historical-observation/v1")
            .put("contextRevision", BASELINE);
        var cases = report.putArray("cases");
        var rules = AstRewriteTransformationEngine.allBuiltInRules();
        var context = ScalarExtractionProof.Context.create(rules, List.of(Assumption.nonZero("a")), BASELINE);
        var parser = new ExpressionParser();
        var engine = new EqualitySaturation(rules);
        for (var schedule : NativeScalarSaturation.Schedule.values()) {
            for (String source : List.of("f(((b+0)*a)/a)", "f(a*b+c+a*b+a*b)")) {
                var budget = new NativeScalarSaturation.Budget(4, 128, 500, schedule);
                var observed = engine.observeExactScalars(parser.parseTerm(source), context, budget);
                var run = observed.result();
                var row = cases.addObject().put("source", source).put("schedule", schedule.name())
                    .put("contextHash", ScalarCertificateCodec.contextHash(context)).put("terminal", run.terminal())
                    .put("rounds", run.rounds()).put("graphNodes", run.graphNodes()).put("analysisEvaluations", run.analysisEvaluations());
                row.set("budget", json.valueToTree(budget));
                row.set("producerStages", json.valueToTree(new TreeMap<>(observed.producerStages())));
                row.set("nodesByKind", json.valueToTree(new TreeMap<>(observed.nodesByKind())));
                row.set("classesContainingKind", json.valueToTree(new TreeMap<>(observed.classesContainingKind())));
                row.set("ledger", json.valueToTree(new TreeMap<>(run.ledger())));
                row.set("analyses", json.valueToTree(run.analyses()));
                var guards = row.putArray("guards");
                run.guards().forEach(g -> guards.addObject().put("rule", g.rule()).put("factor", ExpressionFormatter.formatStructure(g.factor()))
                    .put("result", g.result()).put("applied", g.applied()));
                var witnesses = row.putArray("unionEvidence");
                run.unionEvidence().forEach(lemma -> witnesses.addObject().put("rule", lemma.ruleId())
                    .put("before", ExpressionFormatter.formatStructure(lemma.before())).put("after", ExpressionFormatter.formatStructure(lemma.after())));
                var outputs = row.putArray("extractions");
                run.extractions().forEach(output -> {
                    var item = outputs.addObject().put("objective", output.objective()).put("proposal", ExpressionFormatter.formatStructure(output.proposal()))
                        .put("expression", ExpressionFormatter.formatStructure(output.expression())).put("status", output.status())
                        .put("rawNodes", output.rawNodes()).put("proofSteps", output.proofSteps());
                    if (output.proof().isPresent()) item.put("certificateBytes", Base64.getEncoder().encodeToString(
                        ScalarCertificateCodec.encode(output.proof().orElseThrow(), ProofLimits.defaults())));
                    else item.putNull("certificateBytes");
                });
            }
        }
        return (report.toString() + "\n").getBytes(StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws IOException, ClassNotFoundException {
        if (args.length != 1) throw new IllegalArgumentException("one new output path required");
        System.out.println("java.version=" + System.getProperty("java.version"));
        System.out.println("java.class.path=" + System.getProperty("java.class.path"));
        for (String name : List.of("EGraph", "EqualitySaturation", "FlatAcMatchPlan", "NativeScalarRules",
                "NativeScalarSaturation", "ScalarClassAnalysis", "UnionFind", "proof.ExtractionProofBuilder",
                "proof.ExtractionProofChecker", "proof.ProofSupport", "proof.ScalarExtractionProof")) {
            var type = Class.forName("de.regelsuche.egraph." + name);
            System.out.println(type.getName() + "=" + type.getProtectionDomain().getCodeSource().getLocation());
        }
        Files.write(Path.of(args[0]), capture(), java.nio.file.StandardOpenOption.CREATE_NEW);
    }
}
