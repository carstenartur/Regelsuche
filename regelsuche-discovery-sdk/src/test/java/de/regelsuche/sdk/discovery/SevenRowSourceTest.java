package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.ShiftedStripTableaux;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SevenRowSourceTest {
    @Test
    void matchesTheIndependentPfaffianAtWidth31() {
        var external = new BigInteger("587731129051900114400170180015766206003572894879910909188039386426233210768830509348897736516469885103422557020439286203048667704055148572096");
        assertEquals(external, RegelsucheDiscovery.countShiftedStripTableauxBySingleSum(7, 31));
    }

    @Test
    @EnabledIfSystemProperty(named = "sevenRowSourceStudy", matches = "true")
    void comparesUntunedWidthsWithIntegerAndPrimeFieldContinuation() throws Exception {
        int[][] sites = {
            {701, 558648145, 62686219},
            {1009, 195790338, 57422555},
            {65521, 861181315, 290555252},
            {65536, 628378011, 843250774}
        };
        for (int[] site : sites) {
            assertEquals(site[1], RegelsucheDiscovery.shiftedStripTableauxSingleSumResidue(7, site[0], 998244353));
            assertEquals(site[2], RegelsucheDiscovery.shiftedStripTableauxSingleSumResidue(7, site[0], 1004535809));
        }
        String decimal = RegelsucheDiscovery.countShiftedStripTableauxBySingleSum(7, 4093).toString();
        assertEquals(24119, decimal.length());
        var digest = MessageDigest.getInstance("SHA-256").digest((decimal + "\n").getBytes(StandardCharsets.US_ASCII));
        assertEquals("0d48e0aadebe067a507c7c081b64992b86a2313374853bc9c8792dcd3977ba01", HexFormat.of().formatHex(digest));
    }

    @Test
    @EnabledIfSystemProperty(named = "sevenRowSourceStudy", matches = "true")
    void comparesEvaluationTimesAtTheSameWidthsAndPrime() {
        int prime = 1_000_000_007;
        for (int width : new int[]{128, 256, 512, 1024}) {
            long[][] samples = new long[2][9];
            for (int trial = -3; trial < 9; trial++) {
                int[] results = new int[2];
                for (int i = 0; i < 2; i++) {
                    int arm = (trial + i) & 1;
                    long start = System.nanoTime();
                    results[arm] = arm == 0 ? ShiftedStripTableaux.residues(7, width, prime)[7]
                            : RegelsucheDiscovery.shiftedStripTableauxSingleSumResidue(7, width, prime);
                    long duration = System.nanoTime() - start;
                    if (trial >= 0) samples[arm][trial] = duration;
                }
                assertEquals(results[0], results[1]);
            }
            Arrays.sort(samples[0]);
            Arrays.sort(samples[1]);
            System.out.printf("width=%d winding_ns=%d single_sum_ns=%d%n", width, samples[0][4], samples[1][4]);
        }
    }
}
