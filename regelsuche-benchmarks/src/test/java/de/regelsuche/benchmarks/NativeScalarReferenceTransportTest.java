package de.regelsuche.benchmarks;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

final class NativeScalarReferenceTransportTest {
    @Test
    void forwardsOneRequestLineAndRetainsExactUtf8ResponseIncludingNewline() throws Exception {
        var request = new ByteArrayOutputStream();
        String response = "{\"expression\":\"α\"}\n";
        assertEquals(response, NativeScalarComparison.exchange("[]",
            new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8)), request));
        assertEquals("[]\n", request.toString(StandardCharsets.UTF_8));
    }

    @Test
    void refusesMissingAndOversizedResponses() {
        for (int size : new int[] {0, 65537})
            assertThrows(IOException.class, () -> NativeScalarComparison.exchange("[]",
                new ByteArrayInputStream(new byte[size]), new ByteArrayOutputStream()));
    }
}
