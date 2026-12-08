package de.regelsuche.math.algorithms.sequence;

/** Canonical residues, factorials and reciprocals in a checked prime field for this width. */
final class SmallPrimeFactorials {
    final int prime;
    private final int[] factorials;
    private final int[] inverseFactorials;
    private final int[] inverses;

    SmallPrimeFactorials(int width, int prime) {
        this(width, prime, 8);
    }

    SmallPrimeFactorials(int width, int prime, int multiple) {
        this.prime = prime;
        int size = multiple * width + 1;
        factorials = new int[size];
        inverseFactorials = new int[size];
        inverses = new int[size];
        factorials[0] = 1;
        inverseFactorials[0] = 1;
        inverses[1] = 1;
        for (int n = 1; n < size; n++) {
            if (n > 1) inverses[n] = prime - times(prime / n, inverses[prime % n]);
            factorials[n] = times(factorials[n - 1], n);
            inverseFactorials[n] = times(inverseFactorials[n - 1], inverses[n]);
        }
    }

    int factorial(int n) { return factorials[n]; }
    int inverseFactorial(int n) { return inverseFactorials[n]; }
    int inverse(int n) { return n > 0 ? inverses[n] : prime - inverses[-n]; }
    int times(int a, int b) { return (int) ((long) a * b % prime); }
    int subtract(int a, int b) { return a >= b ? a - b : prime - (b - a); }
    int add(int a, int b) { return a >= prime - b ? a - (prime - b) : a + b; }

}
