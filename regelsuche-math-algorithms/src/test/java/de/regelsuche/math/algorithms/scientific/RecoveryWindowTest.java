package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RecoveryWindowTest {
    private static double[][] samples(int d) {
        double[][] x = new double[80][d];
        for (int i=0;i<x.length;i++) {
            x[i][0] = i*0.05;
            if (d>1) x[i][1] = (i*37%83)*0.024;
        }
        return x;
    }
    private static double[] outputs(double[][] x, ScientificFormula f) {
        return java.util.Arrays.stream(x).mapToDouble(f).toArray();
    }
    private static void recover(double[][] x, ScientificFormula expected, double noise) {
        var y = outputs(x,expected);
        for (int i=0;i<y.length;i++) y[i] += noise*Math.sin(17*i);
        var p = RecoveryWindow.allocate(x,y,List.of(),new double[y.length],1000000000L,System::nanoTime);
        assertNotNull(p.choice());
        for (int i=0;i<30;i++) {
            double[] row = {0.315+i*0.027,0.82+i*0.013};
            assertEquals(expected.applyAsDouble(row),p.choice().applyAsDouble(row),1e-9);
        }
    }
    @Test void gate() {
        assertTrue(BudgetedReconstruction.retainIslands(10,1));
        assertFalse(BudgetedReconstruction.retainIslands(10,2));
        assertFalse(BudgetedReconstruction.retainIslands(30,1));
    }
    @Test void repeatedRowsDoNotCreateSupport() {
        var repeated = samples(1);
        assertFalse(BudgetedReconstruction.retainIslands(repeated));
        for (int i=0;i<repeated.length;i++) repeated[i][0] = i%8;
        assertTrue(BudgetedReconstruction.retainIslands(repeated));
        assertFalse(BudgetedReconstruction.retainIslands(samples(2)));
    }
    @Test void oldExactSurvives() {
        var x = samples(1);
        var y = outputs(x,input(0));
        assertNull(RecoveryWindow.allocate(x,y,List.of(input(0).sin()),y,90000,()->0).choice());
    }
    @Test void rollback() {
        var x = samples(1);
        var y = outputs(x,input(0));
        assertEquals("restore",RecoveryWindow.allocate(x,y,List.of(input(0)),new double[80],90000,()->0).source());
    }
    @Test void lateRollbackRejected() {
        var x = samples(1);
        var now = new AtomicLong();
        assertNull(RecoveryWindow.allocate(x,outputs(x,input(0)),List.of(input(0)),new double[80],
                90000,()->now.getAndAdd(50000)).choice());
    }
    @Test void expired() {
        assertTrue(BudgetedReconstruction.search(samples(1),new double[80],()->42,42).isEmpty());
    }
    @Test void noisyOscillator() {
        var arg = input(0).multiply(literal(4));
        recover(samples(1),literal(3).multiply(arg.sin()).add(literal(5).multiply(arg.cos())).add(literal(2)),0.01);
    }
    @Test void product() {
        recover(samples(2),input(0).sin().multiply(input(1).cos()),0);
    }
    @Test void composition() {
        recover(samples(2),input(0).add(input(1)).sin(),0);
    }
    @Test void recoverPower() {
        recover(samples(2),literal(7).multiply(literal(3).pow(input(0))).add(literal(1)),0);
    }
}
