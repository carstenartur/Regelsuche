package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ConfiguredFormulaProviderTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String INPUT = "{\"formulas\":[{\"input\":0}]}";

    @Test void makesOnlyExplicitRequestsAndSendsBoundedFittingRows() throws Exception {
        try (var server = endpoint(INPUT)) {
            var authCalls = new AtomicInteger();
            try (var provider = new ConfiguredFormulaProvider(server.uri(), "local-model", () -> {
                authCalls.incrementAndGet(); return "Bearer test-private-value";
            }, limits(4, 2, 65_536, 4_096, 1, Duration.ofSeconds(2)))) {
                assertEquals(0, server.calls.get());
                assertEquals(0, authCalls.get());
                assertEquals(ConfiguredFormulaProvider.Status.NOT_REQUESTED, provider.diagnostics().status());
                var result = provider.propose(context(12));
                assertEquals(1, result.size());
                assertEquals(0.75, result.getFirst().applyAsDouble(new double[]{0.75}));
                assertEquals(1, authCalls.get());
                assertTrue(server.authorized.get());
                var request = server.request.get();
                assertEquals("local-model", request.get("model").textValue());
                assertFalse(request.get("stream").booleanValue());
                assertEquals(256, request.get("max_tokens").intValue());
                var data = JSON.readTree(request.get("messages").get(1).get("content").textValue());
                assertEquals(4, data.get("rows").size());
                assertEquals(0, data.get("rows").get(0).get("x").get(0).doubleValue());
                assertEquals(11, data.get("rows").get(3).get("x").get(0).doubleValue());
                assertEquals(25, data.get("rows").get(3).get("y").doubleValue());
                assertEquals(4, provider.diagnostics().inputRows());
                assertEquals(ConfiguredFormulaProvider.Status.PROPOSED, provider.diagnostics().status());
                assertTrue(provider.diagnostics().responseBytes() > 0);
                assertFalse(provider.diagnostics().toString().contains("test-private-value"));
                assertTrue(provider.propose(context(12)).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.REQUEST_LIMIT, provider.diagnostics().status());
                assertEquals(1, server.calls.get());
            }
        }
    }

    @Test void decodesOnlyTypedOperatorsWithoutExecutingStrings() throws Exception {
        String content = "{\"formulas\":[{\"op\":\"sin\",\"args\":[{\"op\":\"multiply\",\"args\":[{\"constant\":2},{\"input\":0}]}]}]}";
        try (var server = endpoint(content); var provider = provider(server, ConfiguredFormulaProvider.Limits.standard())) {
            var formulas = provider.propose(context(8));
            assertEquals(1, formulas.size());
            assertEquals(Math.sin(0.6), formulas.getFirst().applyAsDouble(new double[]{0.3}));
            assertTrue(formulas.getFirst().portableTree().isPresent());
        }
    }

    @Test void transportsAtanAndSignWithCoreNumericalSemantics() throws Exception {
        String content = """
                {"formulas":[{"op":"atan","args":[{"input":0}]},
                             {"op":"sign","args":[{"input":0}]}]}
                """;
        try (var server = endpoint(content); var provider = provider(server, ConfiguredFormulaProvider.Limits.standard())) {
            var formulas = provider.propose(context(8));
            assertEquals(2, formulas.size());
            assertTrue(formulas.stream().allMatch(formula -> formula.portableTree().isPresent()));
            for (double value : new double[]{-Double.MAX_VALUE, -1, -0.0, 0.0, 1, Double.MAX_VALUE,
                    Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN}) {
                assertEquals(Double.doubleToLongBits(Math.atan(value)),
                        Double.doubleToLongBits(formulas.get(0).applyAsDouble(new double[]{value})));
                assertEquals(Double.doubleToLongBits(Math.signum(value)),
                        Double.doubleToLongBits(formulas.get(1).applyAsDouble(new double[]{value})));
            }
            String instruction = server.request.get().get("messages").get(0).get("content").textValue();
            assertTrue(instruction.contains("atan,sign"));
        }
    }

    @Test void rejectsSchemaOperatorsNonfiniteNumbersAndDuplicateFields() throws Exception {
        var content = new AtomicReference<>(INPUT);
        try (var server = new Endpoint(exchange -> send(exchange, 200, envelope(content.get())));
             var provider = provider(server, limits(8, 2, 65_536, 4_096, 16, Duration.ofSeconds(2)))) {
            for (String invalid : List.of(
                    "{\"formulas\":[{\"op\":\"exec\",\"args\":[{\"input\":0}]}]}",
                    "{\"formulas\":[{\"op\":\"sin\",\"args\":[{\"input\":0},{\"input\":0}]}]}",
                    "{\"formulas\":[{\"op\":\"atan\",\"args\":[]}]}",
                    "{\"formulas\":[{\"op\":\"sign\",\"args\":[{\"input\":0},{\"input\":0}]}]}",
                    "{\"formulas\":[{\"input\":1}]}",
                    "{\"formulas\":[{\"constant\":1e309}]}",
                    "{\"formulas\":[{\"constant\":\"NaN\"}]}",
                    "{\"formulas\":[{\"input\":0,\"input\":0}]}",
                    "{\"formulas\":[{\"input\":0,\"constant\":2}]}",
                    "{\"formulas\":[\"sin(x0)\"]}",
                    "{\"formulas\":[{\"input\":0}],\"explanation\":\"hidden text\"}",
                    "```json\n" + INPUT + "\n```", INPUT + INPUT)) {
                content.set(invalid);
                assertTrue(provider.propose(context(8)).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.INVALID_RESPONSE, provider.diagnostics().status());
            }
        }
    }

    @Test void enforcesProposalNodeAndDepthLimitsBeforeReturningAnyTree() throws Exception {
        var content = new AtomicReference<>(INPUT);
        var bounded = new EquationCandidateBudget(2, 5, 2, 8, 4, 10_000, 4, 2, 7);
        var context = new EquationCandidateContext(context(8).measurements(), context(8).targets(), List.of(), bounded);
        try (var server = new Endpoint(exchange -> send(exchange, 200, envelope(content.get())));
             var provider = provider(server, limits(8, 2, 65_536, 4_096, 4, Duration.ofSeconds(2)))) {
            for (String invalid : List.of(
                    "{\"formulas\":[{\"input\":0},{\"input\":0},{\"input\":0}]}",
                    "{\"formulas\":[{\"op\":\"sin\",\"args\":[{\"op\":\"sin\",\"args\":[{\"op\":\"sin\",\"args\":[{\"input\":0}]}]}]}]}",
                    "{\"formulas\":[{\"op\":\"add\",\"args\":[{\"op\":\"add\",\"args\":[{\"input\":0},{\"input\":0}]},{\"op\":\"add\",\"args\":[{\"input\":0},{\"input\":0}]}]}]}")) {
                content.set(invalid);
                assertTrue(provider.propose(context).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.INVALID_RESPONSE, provider.diagnostics().status());
            }
        }
    }

    @Test void boundsChunkedAndDeclaredResponseBodies() throws Exception {
        for (boolean chunked : new boolean[]{false, true}) {
            try (var server = new Endpoint(exchange -> {
                exchange.sendResponseHeaders(200, chunked ? 0 : 8_192);
                exchange.getResponseBody().write(new byte[8_192]);
            }); var provider = provider(server, limits(8, 2, 65_536, 256, 1, Duration.ofSeconds(2)))) {
                assertTrue(provider.propose(context(8)).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.RESPONSE_LIMIT, provider.diagnostics().status());
                assertTrue(provider.diagnostics().responseBytes() <= 257);
            }
        }
    }

    @Test void timeoutIncludesASlowBodyAfterSuccessfulHeaders() throws Exception {
        var release = new CountDownLatch(1);
        var headersSent = new AtomicBoolean();
        try (var server = new Endpoint(exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            headersSent.set(true);
            try { release.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        }); var provider = provider(server, limits(8, 2, 65_536, 4_096, 1, Duration.ofMillis(500)))) {
            long started = System.nanoTime();
            assertTrue(provider.propose(context(8)).isEmpty());
            assertTrue(headersSent.get());
            assertEquals(ConfiguredFormulaProvider.Status.TIMEOUT, provider.diagnostics().status());
            assertEquals(200, provider.diagnostics().httpStatus());
            assertTrue(System.nanoTime() - started < Duration.ofSeconds(2).toNanos());
        } finally { release.countDown(); }
    }

    @Test void expiredSharedDeadlineNeverConsultsAuthenticationOrStartsARequest() throws Exception {
        try (var server = endpoint(INPUT)) {
            var authCalls = new AtomicInteger();
            try (var provider = new ConfiguredFormulaProvider(server.uri(), "local-model", () -> {
                authCalls.incrementAndGet(); return "";
            }, ConfiguredFormulaProvider.Limits.standard())) {
                var deadline = EquationSearchDeadline.afterMillis(0);
                assertTrue(provider.generate(context(8), 100, deadline).proposals().isEmpty());
                assertEquals(0, authCalls.get());
                assertEquals(0, server.calls.get());
                assertEquals(0, provider.diagnostics().requests());
                assertEquals(ConfiguredFormulaProvider.Status.TIMEOUT, provider.diagnostics().status());
                assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, deadline.termination());
            }
        }
    }

    @Test void sharedDeadlineCoversTheResponseBodyBeforeTheLongerEndpointTimeout() throws Exception {
        var release = new CountDownLatch(1);
        try (var server = new Endpoint(exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            try { release.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        }); var provider = provider(server, limits(8, 2, 65_536, 4_096, 1, Duration.ofSeconds(4)))) {
            var deadline = EquationSearchDeadline.afterMillis(500);
            long started = System.nanoTime();
            assertTrue(provider.generate(context(8), 100, deadline).proposals().isEmpty());
            assertEquals(ConfiguredFormulaProvider.Status.TIMEOUT, provider.diagnostics().status());
            assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, deadline.termination());
            assertTrue(System.nanoTime() - started < Duration.ofSeconds(2).toNanos());
        } finally { release.countDown(); }
    }

    @Test void explicitCancellationStopsAWaitingUnlimitedProvider() throws Exception {
        assertWaitingProviderCancelled(false);
        assertWaitingProviderCancelled(true);
    }

    private static void assertWaitingProviderCancelled(boolean interrupt) throws Exception {
        var bodyStarted = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var finished = new AtomicBoolean();
        try (var server = new Endpoint(exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            bodyStarted.countDown();
            try { release.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        }); var provider = provider(server, limits(8, 2, 65_536, 4_096, 1, Duration.ofSeconds(4)))) {
            var deadline = EquationSearchDeadline.unlimited();
            var caller = Thread.ofPlatform().start(() -> {
                provider.generate(context(8), 100, deadline);
                finished.set(true);
            });
            try {
                assertTrue(bodyStarted.await(2, TimeUnit.SECONDS));
                if (interrupt) caller.interrupt();
                else deadline.cancel();
                caller.join(Duration.ofSeconds(2));
                assertTrue(finished.get());
                assertEquals(ConfiguredFormulaProvider.Status.CANCELLED, provider.diagnostics().status());
                assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, deadline.termination());
            } finally { release.countDown(); caller.interrupt(); caller.join(Duration.ofSeconds(2)); }
        } finally { release.countDown(); }
    }

    @Test void neverFollowsRedirectsOrForwardsAuthorization() throws Exception {
        try (var destination = endpoint(INPUT); var redirect = new Endpoint(exchange -> {
            exchange.getResponseHeaders().set("Location", destination.uri().toString());
            exchange.sendResponseHeaders(307, -1);
        }); var provider = provider(redirect, ConfiguredFormulaProvider.Limits.standard())) {
            assertTrue(provider.propose(context(8)).isEmpty());
            assertEquals(ConfiguredFormulaProvider.Status.HTTP_ERROR, provider.diagnostics().status());
            assertEquals(307, provider.diagnostics().httpStatus());
            assertEquals(0, destination.calls.get());
        }
    }

    @Test void disabledAndOversizedRequestsNeverConsultAuthenticationOrSend() throws Exception {
        try (var server = endpoint(INPUT)) {
            var auth = new AtomicInteger();
            try (var disabled = new ConfiguredFormulaProvider(server.uri(), "model", () -> {
                auth.incrementAndGet(); return "";
            }, ConfiguredFormulaProvider.Limits.standard())) {
                var budget = new EquationCandidateBudget(0, 31, 8, 8, 8, 10_000, 8, 2, 7);
                var context = new EquationCandidateContext(context(8).measurements(), context(8).targets(), List.of(), budget);
                assertTrue(disabled.propose(context).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.DISABLED, disabled.diagnostics().status());
            }
            try (var limited = new ConfiguredFormulaProvider(server.uri(), "model", () -> {
                auth.incrementAndGet(); return "";
            }, limits(8, 2, 256, 4_096, 1, Duration.ofSeconds(2)))) {
                assertTrue(limited.propose(context(8)).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.INPUT_LIMIT, limited.diagnostics().status());
            }
            assertEquals(0, auth.get());
            assertEquals(0, server.calls.get());
        }
    }

    @Test void authenticationExceptionsAreSanitizedAndInvalidEndpointsFailBeforeRequests() throws Exception {
        for (String endpoint : List.of("file:///tmp/private", "https://user:secret@localhost/path", "https://localhost/path#fragment", "/relative")) {
            assertThrows(IllegalArgumentException.class, () -> new ConfiguredFormulaProvider(URI.create(endpoint), "model", () -> "", ConfiguredFormulaProvider.Limits.standard()));
        }
        try (var server = endpoint(INPUT); var provider = new ConfiguredFormulaProvider(server.uri(), "model", () -> {
            throw new IllegalStateException("credential-must-stay-private");
        }, ConfiguredFormulaProvider.Limits.standard())) {
            assertTrue(provider.propose(context(8)).isEmpty());
            assertEquals(ConfiguredFormulaProvider.Status.AUTHENTICATION_ERROR, provider.diagnostics().status());
            assertFalse(provider.diagnostics().toString().contains("credential-must-stay-private"));
            assertEquals(0, server.calls.get());
        }
    }

    @Test void interruptionIsPreservedWithoutStartingTransport() throws Exception {
        try (var server = endpoint(INPUT); var provider = provider(server, ConfiguredFormulaProvider.Limits.standard())) {
            try {
                Thread.currentThread().interrupt();
                assertTrue(provider.propose(context(8)).isEmpty());
                assertEquals(ConfiguredFormulaProvider.Status.CANCELLED, provider.diagnostics().status());
                assertTrue(Thread.currentThread().isInterrupted());
                assertEquals(0, server.calls.get());
            } finally { Thread.interrupted(); }
        }
    }

    private static ConfiguredFormulaProvider provider(Endpoint server, ConfiguredFormulaProvider.Limits limits) {
        return new ConfiguredFormulaProvider(server.uri(), "model", () -> "Bearer test-private-value", limits);
    }

    private static ConfiguredFormulaProvider.Limits limits(int rows, int proposals, int requestBytes, int responseBytes,
                                                          int requests, Duration timeout) {
        return new ConfiguredFormulaProvider.Limits(rows, proposals, requestBytes, responseBytes, 256, requests,
                Duration.ofSeconds(1), timeout);
    }

    private static EquationCandidateContext context(int count) {
        var x = new double[count][1];
        var y = new double[count];
        for (int i = 0; i < count; i++) { x[i][0] = i; y[i] = 3 + 2 * i; }
        return new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
    }

    private static Endpoint endpoint(String content) throws IOException {
        return new Endpoint(exchange -> send(exchange, 200, envelope(content)));
    }

    private static byte[] envelope(String content) throws IOException {
        var root = JSON.createObjectNode();
        root.putArray("choices").addObject().putObject("message").put("content", content);
        return JSON.writeValueAsBytes(root);
    }

    private static void send(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private static final class Endpoint implements AutoCloseable {
        private final HttpServer server;
        private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        private final AtomicInteger calls = new AtomicInteger();
        private final AtomicReference<JsonNode> request = new AtomicReference<>();
        private final AtomicBoolean authorized = new AtomicBoolean();

        private Endpoint(HttpHandler action) throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(executor);
            server.createContext("/v1/chat/completions", exchange -> {
                calls.incrementAndGet();
                authorized.set("Bearer test-private-value".equals(exchange.getRequestHeaders().getFirst("Authorization")));
                try {
                    request.set(JSON.readTree(exchange.getRequestBody().readNBytes(1_048_577)));
                    action.handle(exchange);
                } catch (IOException ex) {
                    // A deliberately cancelled/limited client may close the local test connection.
                } finally { exchange.close(); }
            });
            server.start();
        }

        private URI uri() { return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions"); }

        @Override public void close() {
            server.stop(0);
            executor.shutdownNow();
        }
    }
}
