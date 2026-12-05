package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/** Complete aperiodic autocorrelation followed by squared DC readings after specified binary phase masks. */
public final class OpticalMaskDesign implements MeasurementDesign.Source {
    private final int length;
    private final List<Integer> masks;
    private final Optional<List<Integer>> catalogue;

    private OpticalMaskDesign(int length, List<Integer> masks, Optional<List<Integer>> catalogue) {
        if (length < 1 || length > 30) throw new IllegalArgumentException("WORD_LENGTH_OUT_OF_RANGE");
        this.length = length;
        this.masks = List.copyOf(masks);
        this.catalogue = catalogue.map(List::copyOf);
        if (new HashSet<>(masks).size() != masks.size()) throw new IllegalArgumentException("DUPLICATE_MASK");
        this.masks.forEach(this::checkWord);
        this.catalogue.ifPresent(words -> {
            if (words.isEmpty()) throw new IllegalArgumentException("EMPTY_OPTICAL_CATALOGUE");
            words.forEach(this::checkWord);
        });
    }

    /** Bit i denotes position i, starting at zero. A set word bit denotes -1, a set mask bit flips it. */
    public static OpticalMaskDesign allWords(int length, List<Integer> masks) {
        return new OpticalMaskDesign(length, masks, Optional.empty());
    }

    /** Only the supplied physical words are possible. Include their reversals when orientation is unknown. */
    public static OpticalMaskDesign catalogue(int length, List<Integer> masks, List<Integer> physicalWords) {
        return new OpticalMaskDesign(length, masks, Optional.of(physicalWords));
    }

    public static List<Integer> singleFlips(int length) {
        if (length < 1 || length > 30) throw new IllegalArgumentException("WORD_LENGTH_OUT_OF_RANGE");
        var masks = new ArrayList<Integer>(length);
        for (int i = 0; i < length; i++) masks.add(1 << i);
        return List.copyOf(masks);
    }

    @Override public MeasurementDesign.Table prepare(CertificateWork work) {
        int universe = 1 << length;
        long count = catalogue.map(words -> (long) words.size()).orElse((long) universe / 2);
        work.cells(count * (7L + length + masks.size()) + 3L * masks.size() + 16);
        var probes = new ArrayList<MeasurementDesign.Probe>();
        for (int mask : masks) probes.add(new MeasurementDesign.Probe("flip-" + mask, 1));
        var rows = new ArrayList<MeasurementDesign.State>();
        if (catalogue.isPresent()) {
            var seen = new HashSet<Integer>();
            for (int word : catalogue.orElseThrow()) {
                work.charge(1);
                int normalized = fixSign(word);
                if (seen.add(normalized)) rows.add(state(normalized, work));
            }
        } else {
            // Both the baseline and every allowed reading are invariant under a global sign.
            for (int word = 0; word < universe; word += 2) rows.add(state(word, work));
        }
        return new MeasurementDesign.Table(probes, rows);
    }

    private MeasurementDesign.State state(int word, CertificateWork work) {
        work.charge(1L + length + masks.size());
        StringBuilder spectrum = new StringBuilder();
        for (int lag = 1; lag < length; lag++) {
            int different = (word ^ (word >>> lag)) & ((1 << (length - lag)) - 1);
            spectrum.append(length - lag - 2 * Integer.bitCount(different)).append(',');
        }
        int reversed = Integer.reverse(word) >>> (Integer.SIZE - length);
        int target = Math.min(word, fixSign(reversed));
        var readings = new ArrayList<ExactRational>(masks.size());
        for (int mask : masks) {
            int sum = length - 2 * Integer.bitCount(word ^ mask);
            readings.add(ExactRational.integer((long) sum * sum));
        }
        return new MeasurementDesign.State(Integer.toString(word), Integer.toString(target), spectrum.toString(), readings);
    }

    private int fixSign(int word) { return (word & 1) == 0 ? word : word ^ ((1 << length) - 1); }
    private void checkWord(int word) {
        if (word < 0 || word >= (1 << length)) throw new IllegalArgumentException("WORD_OUT_OF_RANGE");
    }
}
