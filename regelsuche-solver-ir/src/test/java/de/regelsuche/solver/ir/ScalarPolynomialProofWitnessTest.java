package de.regelsuche.solver.ir;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.assumption.Assumption;
import de.regelsuche.egraph.proof.*;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScalarPolynomialProofWitnessTest {
    @Test void verifiesTheExactBackendReceiptAndRejectsSubstitutedResultsAfterRehash() {
        var parser = new ExpressionParser();
        var a=parser.parseTerm("(x+1)*(x+1)"); var b=parser.parseTerm("x^2+2*x+1");
        var ctx=ScalarExtractionProof.Context.create(AstRewriteTransformationEngine.allBuiltInRules(),List.of(),"a".repeat(40));
        var port=new ScalarPolynomialProofWitness();
        var receipt=port.execute(ctx,a,b).orElseThrow();
        var step=new ScalarExtractionProof.Lemma(ScalarExtractionProof.BACKEND,a,b,receipt);
        var limits=ProofLimits.defaults();
        var bundle=ScalarExtractionProof.build(a,b,ctx,List.of(step),limits,port).orElseThrow();
        var bytes=ScalarCertificateCodec.encode(bundle,limits);
        var restored=ScalarCertificateCodec.read(bytes,ScalarCertificateCodec.hash(bytes),ctx,limits);
        assertTrue(ScalarExtractionProof.check(a,b,ctx,restored,limits,port));
        assertFalse(ScalarExtractionProof.check(a,b,ctx,restored,limits));
        var other=port.execute(ctx,b,b).orElseThrow();
        var bad=new ScalarExtractionProof.Lemma(step.ruleId(),a,b,new ScalarExtractionProof.BackendWitness(receipt.backend(),
            receipt.obligationJson(),receipt.executionJson(),other.resultJson()));
        var forged=new ScalarExtractionProof.Bundle(ctx,List.of(bad),restored.dag());
        byte[] rehashed=ScalarCertificateCodec.encode(forged,limits);
        var reopened=ScalarCertificateCodec.read(rehashed,ScalarCertificateCodec.hash(rehashed),ctx,limits);
        assertFalse(ScalarExtractionProof.check(a,b,ctx,reopened,limits,port));
    }

    @Test
    void replaysAPolynomialIdentityInsideGuardedCancellationAndCongruence(@TempDir Path directory) throws Exception {
        var parser = new ExpressionParser();
        var rules = AstRewriteTransformationEngine.allBuiltInRules();
        var premises = List.of(Assumption.nonZero("a"));
        String revision = "a".repeat(40);
        var context = ScalarExtractionProof.Context.create(rules, premises, revision);
        var backend = new ScalarPolynomialProofWitness();
        var square = parser.parseTerm("(x+1)*(x+1)");
        var expanded = parser.parseTerm("x^2+2*x+1");
        var receipt = backend.execute(context, square, expanded).orElseThrow();
        var otherContext = ScalarExtractionProof.Context.create(rules, List.of(), revision);
        assertFalse(backend.verify(otherContext, square, expanded, receipt));
        var conditional = ScalarExtractionProof.Context.create(rules,
            List.of(Assumption.customPredicate("x = 0", List.of("x"))), revision);
        assertTrue(backend.execute(conditional, parser.parseTerm("x"), parser.parseTerm("0")).isEmpty());

        String source = "f((a*((x+1)*(x+1)))/a)";
        String target = "f(x^2+2*x+1)";
        var ac = new ScalarExtractionProof.Lemma(ScalarExtractionProof.AC,
            parser.parseTerm("a*((x+1)*(x+1))"), parser.parseTerm("((x+1)*(x+1))*a"));
        var cancel = new ScalarExtractionProof.Lemma("ast_cancel_division_factor",
            parser.parseTerm("(((x+1)*(x+1))*a)/a"), square);
        var polynomial = new ScalarExtractionProof.Lemma(ScalarExtractionProof.BACKEND, square, expanded, receipt);
        var lemmas = List.of(ac, cancel, polynomial);
        var limits = ProofLimits.defaults();
        var proof = ScalarExtractionProof.build(parser.parseTerm(source), parser.parseTerm(target),
            context, lemmas, limits, backend).orElseThrow();
        var usedRules = proof.dag().steps().stream().filter(ExtractionCertificate.PatternInstance.class::isInstance)
            .map(ExtractionCertificate.PatternInstance.class::cast)
            .map(step -> proof.dag().rules().get(step.rule()).id()).toList();
        for (var lemma : lemmas) assertTrue(usedRules.stream().anyMatch(id -> id.endsWith("/" + lemma.ruleId())));
        assertTrue(proof.dag().steps().stream().anyMatch(ExtractionCertificate.Congruence.class::isInstance));

        Path file = directory.resolve("mixed.rsproof");
        byte[] bytes = ScalarCertificateCodec.encode(proof, limits);
        Files.write(file, bytes);
        String hash = ScalarCertificateCodec.hash(bytes);
        NativeScalarEvidence.checkCertificate(file, hash, source, target, premises, revision);
        assertThrows(IllegalArgumentException.class,
            () -> NativeScalarEvidence.checkCertificate(file, hash, source, target, List.of(), revision));
        // Rebind the polynomial witness and file hash to the guardless context.
        // The cancellation must still fail even though the polynomial proof is valid there.
        var guardlessPolynomial = new ScalarExtractionProof.Lemma(ScalarExtractionProof.BACKEND, square, expanded,
            backend.execute(otherContext, square, expanded).orElseThrow());
        var guardless = new ScalarExtractionProof.Bundle(otherContext, List.of(ac, cancel, guardlessPolynomial), proof.dag());
        byte[] guardlessBytes = ScalarCertificateCodec.encode(guardless, limits);
        Files.write(file, guardlessBytes);
        assertThrows(IllegalArgumentException.class, () -> NativeScalarEvidence.checkCertificate(
            file, ScalarCertificateCodec.hash(guardlessBytes), source, target, List.of(), revision));

        var alteredReceipt = backend.execute(context, square, square).orElseThrow();
        var falseBackend = new ScalarExtractionProof.Lemma(ScalarExtractionProof.BACKEND, square, expanded, alteredReceipt);
        var badRule = new ScalarExtractionProof.Lemma("ast_subtract_zero", cancel.before(), cancel.after());
        var wrongAc = new ScalarExtractionProof.Lemma(ScalarExtractionProof.AC, ac.before(), parser.parseTerm("a+(x+1)*(x+1)"));
        var corruptSteps = new ArrayList<>(proof.dag().steps());
        int congruence = java.util.stream.IntStream.range(0, corruptSteps.size())
            .filter(i -> corruptSteps.get(i) instanceof ExtractionCertificate.Congruence).findFirst().orElseThrow();
        var original = (ExtractionCertificate.Congruence) corruptSteps.get(congruence);
        corruptSteps.set(congruence, new ExtractionCertificate.Congruence(original.left(), original.right(), List.of()));
        var dag = proof.dag();
        var badDag = new ExtractionCertificate(dag.schemaVersion(), dag.terms(), dag.rules(), corruptSteps,
            dag.inputTerm(), dag.outputTerm(), dag.conclusion());
        for (var corrupted : List.of(
                new ScalarExtractionProof.Bundle(context, List.of(ac, cancel, falseBackend), dag),
                new ScalarExtractionProof.Bundle(context, List.of(ac, badRule, polynomial), dag),
                new ScalarExtractionProof.Bundle(context, List.of(wrongAc, cancel, polynomial), dag),
                new ScalarExtractionProof.Bundle(context, lemmas, badDag))) {
            byte[] altered = ScalarCertificateCodec.encode(corrupted, limits);
            Files.write(file, altered);
            assertThrows(IllegalArgumentException.class, () -> NativeScalarEvidence.checkCertificate(
                file, ScalarCertificateCodec.hash(altered), source, target, premises, revision));
        }
    }
}
