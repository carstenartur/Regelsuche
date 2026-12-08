package de.regelsuche.math.algorithms.numeric;

/** Unnormalised complex forward discrete Fourier transform on a power-of-two grid. */
public final class RadixTwoFourier {
    private RadixTwoFourier() {}

    /** In-place radix-two forward FFT. */
    public static void forward(double[] real, double[] imaginary) {
        int n = real.length;
        if (Integer.bitCount(n) != 1 || imaginary.length != n || real == imaginary) {
            throw new IllegalArgumentException("expected distinct equally sized power-of-two arrays");
        }
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >>> 1;
            while ((j & bit) != 0) {
                j ^= bit;
                bit >>>= 1;
            }
            j ^= bit;
            if (i < j) {
                double swap = real[i];
                real[i] = real[j];
                real[j] = swap;
                swap = imaginary[i];
                imaginary[i] = imaginary[j];
                imaginary[j] = swap;
            }
        }
        for (int size = 2; size > 0 && size <= n; size <<= 1) {
            int half = size / 2;
            double rotation = -2 * Math.PI / size;
            for (int k = 0; k < half; k++) {
                double c = Math.cos(rotation * k), s = Math.sin(rotation * k);
                for (int i = k; i < n; i += size) {
                    int j = i + half;
                    double re = c * real[j] - s * imaginary[j], im = s * real[j] + c * imaginary[j];
                    real[j] = real[i] - re;
                    imaginary[j] = imaginary[i] - im;
                    real[i] += re;
                    imaginary[i] += im;
                }
            }
        }
    }
}
