package de.regelsuche.sdk.optimization.power;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reusable choice for an ordered set of public powers. The caller binds the measured backend,
 * executable versions and objective in a SHA-256 digest. Width zero selects its original code.
 * A loaded width is a performance hint; new plans still require the usual verifier.
 */
public record FixedPowerProfile(String backendDigest, List<BigInteger> exponents, int width) {
    private static final Pattern DIGEST = Pattern.compile("[0-9a-f]{64}");
    private static final int MAX_EXPONENTS = 32;
    private static final String PREFIX = "fixed-power-v1/";
    private static final int MAX_ENCODING_LENGTH = PREFIX.length() + 64
            + MAX_EXPONENTS * (1 + Math.ceilDiv(FixedPowerPlan.MAX_EXPONENT_BITS, 4)) + 2;

    public FixedPowerProfile {
        if (!DIGEST.matcher(backendDigest).matches()) throw new IllegalArgumentException("invalid backend digest");
        if (width < 0 || width > 6) throw new IllegalArgumentException("unsupported window width");
        var copy = new ArrayList<BigInteger>();
        for (BigInteger exponent : Objects.requireNonNull(exponents)) {
            if (copy.size() == MAX_EXPONENTS) throw new IllegalArgumentException("too many profile exponents");
            FixedPowerPlan.boundedExponent(exponent);
            copy.add(exponent);
        }
        if (copy.isEmpty()) throw new IllegalArgumentException("missing profile exponent");
        exponents = List.copyOf(copy);
    }

    public String encode() {
        var encoded = new StringBuilder(PREFIX).append(backendDigest);
        for (BigInteger exponent : exponents) encoded.append('/').append(exponent.toString(16));
        return encoded.append('/').append(width).toString();
    }

    public static Optional<FixedPowerProfile> restore(String encoded, String backendDigest,
            List<BigInteger> expectedExponents) {
        if (encoded == null || encoded.isEmpty() || encoded.length() > MAX_ENCODING_LENGTH) return Optional.empty();
        int width = encoded.charAt(encoded.length() - 1) - '0';
        if (width < 0 || width > 6) return Optional.empty();
        var profile = new FixedPowerProfile(backendDigest, expectedExponents, width);
        return profile.encode().equals(encoded) ? Optional.of(profile) : Optional.empty();
    }
}
