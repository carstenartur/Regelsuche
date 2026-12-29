package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.RecoveryDiagnostics.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RecoveryDiagnosticsTest {
    @Test void missingColumn() {
        var rows = new double[20][2];
        var y = new double[20];
        for (int i=0; i<20; i++) {
            rows[i][0] = i+1;
            rows[i][1] = 3+i%3;
            y[i] = rows[i][0] + 2*rows[i][1];
        }
        var result = restore(input(0),1,rows,y,()->0L,100).orElseThrow();
        assertEquals(0.0,result.check());
        assertTrue(restore(input(0),1,rows,y,()->100L,100).isEmpty());
        y[4] += 1;
        assertTrue(restore(input(0),1,rows,y,()->0L,100).isEmpty());
    }

    @Test void signedRoot() {
        var f = scaledRoot(input(0),input(1),literal(4),false);
        assertEquals(12.0, f.applyAsDouble(new double[]{-3,3}));
    }

    @Test void shortRelation() {
        var p = relation(1+Math.sqrt(2),literal(1),literal(2).sqrt(),()->0L,10).orElseThrow();
        assertEquals(1+Math.sqrt(2),p.formula().applyAsDouble(new double[0]),1e-14);
        assertTrue(relation(3.14159,literal(1),literal(2).sqrt(),()->0L,10).isEmpty());
    }

    @Test void factorAndScale() {
        assertEquals(new Ratio(12,1), proportional(.25,1.5,3,2).get(2));
        var f = cubic(input(0),.5,4,1,6,12,8).orElseThrow();
        assertEquals(Math.pow(3,-1.5),f.applyAsDouble(new double[]{1}),1e-14);
        assertTrue(cubic(input(0),.5,4,1,6,12,9).isEmpty());
        var g = quadratic(input(0),1,2/Math.PI,1,.25,.5).orElseThrow();
        assertEquals(1/Math.PI,g.applyAsDouble(new double[]{1}),1e-14);
    }

    @Test void reciprocal() {
        var v = logVariant(literal(1).divide(input(0)).log(),1).orElseThrow();
        assertEquals(-Math.log(3),v.applyAsDouble(new double[]{3}),1e-14);
        assertTrue(logVariant(input(0),1).isEmpty());
    }

    @Test void precision() {
        var r = resolution(1,BigDecimal.ONE,BigDecimal.valueOf(-1000),80);
        assertTrue(r.lostOnAddition());
        assertTrue(r.term().signum()>0);
        assertEquals(0.0,r.term().doubleValue());
        assertFalse(resolution(1,BigDecimal.ONE,BigDecimal.ZERO,60).lostOnAddition());
    }

    @Test void recognizeScaledTreesWithoutReference() {
        var x = input(0);
        var u = x.divide(literal(1).divide(literal(2)));
        var q = literal(.618897956207).multiply(literal(.90768500009).divide(
            literal(.882417442591).add(literal(.220604360648).multiply(u).multiply(u))));
        var q2 = RecoveryAlternatives.density(q.tree()).orElseThrow();
        assertEquals(1/Math.PI,q2.applyAsDouble(new double[]{1}),1e-14);
        var p = literal(.0605514976692).add(literal(.363308986015).multiply(x))
            .add(literal(.72661797203).multiply(x).multiply(x))
            .add(literal(.484411981353).multiply(x).multiply(x).multiply(x));
        var f = literal(.308752331225).multiply(literal(.63519109155).divide(p).sqrt());
        assertEquals(Math.pow(3,-1.5),RecoveryAlternatives.density(f.tree())
            .orElseThrow().applyAsDouble(new double[]{1}),1e-14);
        var bad = literal(1).multiply(literal(1).divide(literal(1).add(x.multiply(input(1)))));
        assertTrue(RecoveryAlternatives.density(bad.tree()).isEmpty());
    }

    @Test void twoLogBranchesAndDeadline() {
        var x = input(0);
        var f = x.log().add(x.log()).subtract(x.sin());
        var rows = new double[16][1];
        var y = new double[16];
        for (int i=0; i<16; i++) {
            rows[i][0] = i+2;
            y[i] = f.applyAsDouble(rows[i]);
        }
        var report = f.recoveryAlternatives(rows,y,java.util.List.of(),()->0L,10);
        assertSame(f,report.original());
        assertEquals(2,report.candidates().size());
        assertTrue(f.recoveryAlternatives(rows,y,java.util.List.of(),()->10L,10).expired());
    }

    @Test void selectionIgnoresOrderAndNeverUsesTheReference() {
        var old = input(0).log();
        var all = literal(-1).multiply(literal(1).divide(input(0)).log());
        var firstOnly = new Proposal(old,old,"log-first",0,0);
        var alternate = new Proposal(old,all,"log-all",0,0);
        var both = java.util.List.of(firstOnly,alternate);
        var results = new RecoveryAlternatives.Report(old,both,java.util.List.of(),false);
        assertSame(all,results.selectedForReplay());
        var late = new RecoveryAlternatives.Report(old,both,java.util.List.of(),true);
        assertSame(old,late.selectedForReplay());
        var noMatch = new RecoveryAlternatives.Report(old,java.util.List.of(firstOnly),
                java.util.List.of(),false);
        assertSame(old,noMatch.selectedForReplay());
    }

    private static RecoveryAlternatives.Report inspect(ScientificFormula f) {
        var rows = new double[16][1];
        var y = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i][0] = i + 2;
            y[i] = f.applyAsDouble(rows[i]);
        }
        return f.recoveryAlternatives(rows, y, java.util.List.of(), () -> 0L, 10);
    }

    @Test void optInRemovesExistingReciprocalsOnly() {
        var x = input(0);
        var reciprocal = literal(1).divide(x).log();
        var f = reciprocal.add(literal(1).divide(x.add(literal(1))).log());
        var report = inspect(f);
        assertSame(f, report.selectedConservatively());
        assertNotSame(f, report.selectedForPositiveRealLogs());
        assertSame(report.selectedForReplay(), report.selectedForPositiveRealLogs());
        var negative = literal(-1);
        assertEquals(negative.multiply(x.log()).add(negative.multiply(x.add(literal(1)).log())).tree(),
                report.selectedForPositiveRealLogs().tree());
        var mixed = reciprocal.add(x.add(literal(10)).log());
        var nested = literal(1).divide(x.log()).log();
        assertEquals(negative.multiply(x.log().log()).tree(),
                inspect(nested).selectedForPositiveRealLogs().tree());
        for (var unsafe : java.util.List.of(x.log(), mixed, literal(2).divide(x).log())) {
            var result = inspect(unsafe);
            assertNotSame(unsafe, result.selectedForReplay());
            assertSame(unsafe, result.selectedForPositiveRealLogs());
            assertSame(unsafe, result.selectedConservatively());
        }
    }

    @Test void conservativeScaleAndExpiration() {
        var x = input(0);
        var q = literal(1 / Math.PI).multiply(literal(1).divide(literal(1).add(x.multiply(x))));
        var report = inspect(q);
        assertNotSame(q, report.selectedConservatively());
        assertSame(report.selectedForReplay(), report.selectedConservatively());
        assertSame(report.selectedForReplay(), report.selectedForPositiveRealLogs());
        var late = new RecoveryAlternatives.Report(q, report.candidates(), java.util.List.of(), true);
        assertSame(q, late.selectedConservatively());
        assertSame(q, late.selectedForPositiveRealLogs());
    }

    @Test void highPrecisionTermsAreDiagnosticOnly() {
        var model = input(0);
        var x = new double[10][1];
        var y = new double[10];
        for (int i = 0; i < y.length; i++) x[i][0] = y[i] = i + 1;
        var terms = java.util.List.of(new RecoveryAlternatives.TinyTerm(
                1.0, BigDecimal.ONE, BigDecimal.valueOf(-1000)));
        var report = model.recoveryAlternatives(x, y, terms, () -> 0L, 10);
        assertEquals(1, report.diagnostics().size());
        assertTrue(report.diagnostics().getFirst().lostOnAddition());
        assertSame(model, report.selectedForPositiveRealLogs());
        assertTrue(model.recoveryAlternatives(x, y, terms, () -> 10L, 10).diagnostics().isEmpty());
    }

    @Test void residualAndRelationAreNotAutomaticReplacements() {
        var model = input(0);
        var x = new double[20][2];
        var y = new double[20];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = i + 1;
            x[i][1] = 3 + i % 3;
            y[i] = x[i][0] + 2 * x[i][1];
        }
        var residual = model.recoveryAlternatives(x, y, java.util.List.of(), () -> 0L, 10);
        assertTrue(residual.candidates().stream().anyMatch(p -> "residual".equals(p.rationale())));
        assertSame(model, residual.selectedForPositiveRealLogs());
        var scaled = literal(1 + Math.sqrt(2)).multiply(input(0));
        var relation = inspect(scaled);
        assertTrue(relation.candidates().stream().anyMatch(p -> "integer-relation".equals(p.rationale())));
        assertSame(scaled, relation.selectedConservatively());
    }

    @Test void rootFactorizationKeepsAbsoluteValue() {
        var z = literal(-1).multiply(input(0));
        var square = z.multiply(z);
        var c = literal(4);
        var inside = c.multiply(square).add(c.multiply(square.multiply(literal(3))));
        var f = literal(2).multiply(literal(1).divide(inside.sqrt()));
        var report = inspect(f);
        var factored = report.candidates().stream().filter(p -> "root-scale".equals(p.rationale()))
                .findFirst().orElseThrow().alternative();
        assertEquals(0.25, factored.applyAsDouble(new double[]{2}));
        assertSame(f, report.selectedForPositiveRealLogs());
    }
}
