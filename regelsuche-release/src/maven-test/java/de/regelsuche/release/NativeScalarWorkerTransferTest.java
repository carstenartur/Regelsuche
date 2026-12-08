package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

final class NativeScalarWorkerTransferTest {
    @Test
    void preservesBinaryBytesAndAcceptsExactlyTheLimit() throws Exception {
        byte[] payload = {0, -1, 13, 10};
        assertArrayEquals(payload, NativeScalarReproductionIT.decodeWorkerFile(
            Base64.getEncoder().encodeToString(payload), digest(payload), payload.length));
    }

    @Test
    void rejectsEmptyOverflowAndDigestMismatch() throws Exception {
        byte[] payload = {3, 4, 5, 6, 7};
        String encoded = Base64.getEncoder().encodeToString(payload);
        String expected = digest(payload);
        assertThrows(IOException.class, () -> NativeScalarReproductionIT.decodeWorkerFile(encoded, expected, 4));
        assertThrows(IOException.class, () -> NativeScalarReproductionIT.decodeWorkerFile(encoded, expected, 2));
        assertThrows(IOException.class, () -> NativeScalarReproductionIT.decodeWorkerFile("", digest(new byte[0]), 5));
        assertThrows(IOException.class, () -> NativeScalarReproductionIT.decodeWorkerFile(encoded, "0".repeat(64), 5));
    }

    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
