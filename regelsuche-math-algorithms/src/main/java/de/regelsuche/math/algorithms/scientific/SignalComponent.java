package de.regelsuche.math.algorithms.scientific;

import java.util.List;

/** Parameters of a fitted component on one coordinate and its observed fit interval. */
public sealed interface SignalComponent {
    int coordinate();
    double minimum();
    double maximum();

    /** Exponent p of an offset power law b + a x^p for positive inputs. */
    record Power(int coordinate, double minimum, double maximum, double exponent) implements SignalComponent {
        public Power {
            requireRange(coordinate, minimum, maximum);
            if (!(minimum > 0) || !Double.isFinite(exponent)) throw new IllegalArgumentException("invalid power");
        }
    }

    /** Exponential rate k per unit of the input in b + a exp(k x). */
    record Exponential(int coordinate, double minimum, double maximum, double rate) implements SignalComponent {
        public Exponential {
            requireRange(coordinate, minimum, maximum);
            if (!Double.isFinite(rate)) throw new IllegalArgumentException("invalid rate");
        }
    }

    /** Positive angular frequencies in radians per unit of the input. A period is 2 pi / omega. */
    record Periodic(int coordinate, double minimum, double maximum,
                    List<Double> angularFrequencies) implements SignalComponent {
        public Periodic {
            requireRange(coordinate, minimum, maximum);
            angularFrequencies = List.copyOf(angularFrequencies);
            if (angularFrequencies.isEmpty() || angularFrequencies.stream().anyMatch(w -> !(w > 0) || !Double.isFinite(w))) {
                throw new IllegalArgumentException("expected finite positive angular frequencies");
            }
        }
    }

    private static void requireRange(int coordinate, double minimum, double maximum) {
        if (coordinate < 0 || !Double.isFinite(minimum) || !Double.isFinite(maximum) || !(minimum < maximum)) {
            throw new IllegalArgumentException("invalid fitted coordinate or interval");
        }
    }
}
