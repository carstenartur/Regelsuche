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

    /** A fitted wave amplitude * cos(angularFrequency * (x - reference) + phase). Phase is in radians. */
    record Tone(double angularFrequency, double amplitude, double phase, double reference) {
        public Tone {
            requirePositive(angularFrequency);
            if (amplitude < 0 || !Double.isFinite(amplitude) || !Double.isFinite(phase) || !Double.isFinite(reference)) {
                throw new IllegalArgumentException("expected finite tone parameters and nonnegative amplitude");
            }
        }

        public double valueAt(double x) {
            return amplitude * Math.cos(angularFrequency * (x - reference) + phase);
        }
    }

    /** Frequencies in radians per input unit. Older frequency-only results have an empty list of tones. */
    record Periodic(int coordinate, double minimum, double maximum,
                    List<Double> angularFrequencies, List<Tone> tones) implements SignalComponent {
        public Periodic(int coordinate, double minimum, double maximum, List<Double> angularFrequencies) {
            this(coordinate, minimum, maximum, angularFrequencies, List.of());
        }

        public Periodic {
            requireRange(coordinate, minimum, maximum);
            angularFrequencies = List.copyOf(angularFrequencies);
            tones = tones == null ? List.of() : List.copyOf(tones);
            if (!tones.isEmpty() && !angularFrequencies.equals(tones.stream().map(Tone::angularFrequency).toList())) {
                throw new IllegalArgumentException("fitted tones must match the reported frequencies");
            }
            if (angularFrequencies.isEmpty() || angularFrequencies.stream().anyMatch(w -> !(w > 0) || !Double.isFinite(w))) {
                throw new IllegalArgumentException("expected finite positive angular frequencies");
            }
        }
    }

    /** Exponential decay exp(-decayRate * t) and positive angular frequency in the original coordinate units. */
    record Damped(int coordinate, double minimum, double maximum, double angularFrequency,
                  double decayRate) implements SignalComponent {
        public Damped {
            requireRange(coordinate, minimum, maximum);
            requirePositive(angularFrequency);
            requirePositive(decayRate);
        }
    }

    /** Angular frequency at the midpoint of the fit interval and its signed change per input unit squared. */
    record Chirp(int coordinate, double minimum, double maximum, double angularFrequencyAtMidpoint,
                 double angularAcceleration) implements SignalComponent {
        public Chirp {
            requireRange(coordinate, minimum, maximum);
            requirePositive(angularFrequencyAtMidpoint);
            requireFiniteAcceleration(angularAcceleration);
        }
    }

    /** Exponential decay and signed linear frequency drift estimated together on the same coordinate. */
    record DampedChirp(int coordinate, double minimum, double maximum, double angularFrequencyAtMidpoint,
                       double angularAcceleration, double decayRate) implements SignalComponent {
        public DampedChirp {
            requireRange(coordinate, minimum, maximum);
            requirePositive(angularFrequencyAtMidpoint);
            requireFiniteAcceleration(angularAcceleration);
            requirePositive(decayRate);
        }
    }

    private static void requirePositive(double value) {
        if (!(value > 0) || !Double.isFinite(value)) throw new IllegalArgumentException("expected a finite positive rate");
    }

    private static void requireFiniteAcceleration(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("expected finite angular acceleration");
    }

    private static void requireRange(int coordinate, double minimum, double maximum) {
        if (coordinate < 0 || !Double.isFinite(minimum) || !Double.isFinite(maximum) || !(minimum < maximum)) {
            throw new IllegalArgumentException("invalid fitted coordinate or interval");
        }
    }
}
