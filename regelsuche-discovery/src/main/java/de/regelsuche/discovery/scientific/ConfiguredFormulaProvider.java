package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Explicitly configured Chat-Completions-compatible proposals. Construction performs no request.
 * Only fitting rows are transmitted, only bounded typed formulas are accepted, and discovery
 * subsequently fits and validates them. No endpoint or authentication is read from the environment.
 */
public final class ConfiguredFormulaProvider implements EquationCandidateProvider, AutoCloseable {
    public enum Status { NOT_REQUESTED, PROPOSED, EMPTY, DISABLED, CLOSED, REQUEST_LIMIT, INPUT_LIMIT,
        AUTHENTICATION_ERROR, HTTP_ERROR, TIMEOUT, RESPONSE_LIMIT, INVALID_RESPONSE, TRANSPORT_FAILURE, CANCELLED }

    /** Explicit bounds; the request timeout covers the full response body, not only headers. */
    public record Limits(int maxRows, int maxProposals, int maxRequestBytes, int maxResponseBytes,
                         int maxOutputTokens, int maxRequests, Duration connectTimeout, Duration requestTimeout) {
        public Limits {
            range(maxRows, 2, 256);
            range(maxProposals, 1, 64);
            range(maxRequestBytes, 256, 1_048_576);
            range(maxResponseBytes, 128, 1_048_576);
            range(maxOutputTokens, 1, 16_384);
            range(maxRequests, 0, 32);
            duration(connectTimeout, Duration.ofSeconds(60));
            duration(requestTimeout, Duration.ofSeconds(120));
        }

        public static Limits standard() {
            return new Limits(64, 8, 65_536, 131_072, 2_048, 1, Duration.ofSeconds(3), Duration.ofSeconds(10));
        }

        private static void range(int value, int minimum, int maximum) {
            if (value < minimum || value > maximum) throw new IllegalArgumentException("proposal limit outside supported range");
        }

        private static void duration(Duration value, Duration maximum) {
            Objects.requireNonNull(value, "timeout");
            if (value.compareTo(Duration.ofMillis(1)) < 0 || value.compareTo(maximum) > 0) {
                throw new IllegalArgumentException("proposal timeout outside supported range");
            }
        }
    }

    /**
     * Snapshot of the latest completed call. The requests field counts reserved lifetime invocations,
     * including authentication failures, not network transmissions or transparent HTTP-client retries.
     * The provider initiates no application-level retries. The responseBytes field is capped at
     * maxResponseBytes+1 (overflow sentinel).
     * No endpoint, model response, authentication value or exception message is retained here.
     */
    public record Diagnostics(Status status, int requests, int inputRows, int proposed, long responseBytes, int httpStatus) {
        public Diagnostics { Objects.requireNonNull(status, "status"); }
    }

    private final String id;
    private final URI endpoint;
    private final String model;
    private final Supplier<String> authorization;
    private final Limits limits;
    private final HttpClient client;
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicReference<Diagnostics> diagnostics = new AtomicReference<>(
            new Diagnostics(Status.NOT_REQUESTED, 0, 0, 0, 0, 0));

    /** Authorization supplies the complete header value; an empty value omits the header. */
    public ConfiguredFormulaProvider(URI endpoint, String model, Supplier<String> authorization, Limits limits) {
        this("configured_endpoint", endpoint, model, authorization, limits);
    }

    public ConfiguredFormulaProvider(String id, URI endpoint, String model, Supplier<String> authorization, Limits limits) {
        if (id == null || !id.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,63}")) throw new IllegalArgumentException("invalid provider identifier");
        validateEndpoint(endpoint);
        if (model == null || model.isBlank() || model.length() > 256) throw new IllegalArgumentException("invalid model identifier");
        this.id = id;
        this.endpoint = endpoint;
        this.model = model;
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.limits = Objects.requireNonNull(limits, "limits");
        client = HttpClient.newBuilder().connectTimeout(limits.connectTimeout()).followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @Override public String id() { return id; }
    public Diagnostics diagnostics() { return diagnostics.get(); }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        if (closed.get()) return fail(Status.CLOSED, 0, null);
        if (Thread.currentThread().isInterrupted()) return fail(Status.CANCELLED, 0, null);
        if (context.budget().maxCandidates() == 0 || context.budget().maxEvaluations() == 0) return fail(Status.DISABLED, 0, null);
        FormulaProposalJson.Request payload;
        try { payload = FormulaProposalJson.request(context, model, limits); }
        catch (RuntimeException ex) { return fail(Status.INPUT_LIMIT, 0, null); }
        if (!reserve()) return fail(Status.REQUEST_LIMIT, payload.rows(), null);
        HttpRequest request;
        try { request = request(payload.body()); }
        catch (RuntimeException ex) { return fail(Status.AUTHENTICATION_ERROR, payload.rows(), null); }
        return exchange(request, payload.rows(), payload.maxProposals(), context);
    }

    private boolean reserve() {
        int current = requests.get();
        while (current < limits.maxRequests()) {
            if (requests.compareAndSet(current, current + 1)) return true;
            current = requests.get();
        }
        return false;
    }

    private HttpRequest request(byte[] body) {
        var builder = HttpRequest.newBuilder(endpoint).timeout(limits.requestTimeout())
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body));
        var value = Objects.requireNonNull(authorization.get(), "authorization value");
        if (value.length() > 8_192) throw new IllegalArgumentException("invalid authorization value");
        if (!value.isEmpty()) builder.header("Authorization", value);
        return builder.build();
    }

    private List<ScientificFormula> exchange(HttpRequest request, int rows, int maxProposals, EquationCandidateContext context) {
        var metrics = new Transfer(limits.maxResponseBytes());
        CompletableFuture<HttpResponse<byte[]>> pending;
        try { pending = client.sendAsync(request, metrics.handler()); }
        catch (RuntimeException ex) { return fail(Status.TRANSPORT_FAILURE, rows, metrics); }
        try {
            // sendAsync(ofByteArray) completes only after the entire bounded body has arrived.
            var response = pending.get(limits.requestTimeout().toNanos(), TimeUnit.NANOSECONDS);
            if (response.statusCode() < 200 || response.statusCode() >= 300) return fail(Status.HTTP_ERROR, rows, metrics);
            return decode(response.body(), rows, maxProposals, context, metrics);
        } catch (TimeoutException ex) {
            pending.cancel(true);
            return fail(Status.TIMEOUT, rows, metrics);
        } catch (InterruptedException ex) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            return fail(Status.CANCELLED, rows, metrics);
        } catch (ExecutionException ex) {
            pending.cancel(true);
            return fail(failureStatus(ex, metrics), rows, metrics);
        } catch (CancellationException ex) {
            return fail(Status.CANCELLED, rows, metrics);
        }
    }

    private List<ScientificFormula> decode(byte[] bytes, int rows, int maxProposals,
            EquationCandidateContext context, Transfer metrics) {
        try {
            var result = FormulaProposalJson.response(bytes, context, maxProposals);
            diagnostics.set(new Diagnostics(result.isEmpty() ? Status.EMPTY : Status.PROPOSED, requests.get(),
                    rows, result.size(), metrics.bytes.get(), metrics.status.get()));
            return result;
        } catch (java.io.IOException | IllegalArgumentException ex) {
            return fail(Status.INVALID_RESPONSE, rows, metrics);
        }
    }

    private List<ScientificFormula> fail(Status status, int rows, Transfer transfer) {
        diagnostics.set(new Diagnostics(status, requests.get(), rows, 0,
                transfer == null ? 0 : transfer.bytes.get(), transfer == null ? 0 : transfer.status.get()));
        return List.of();
    }

    private static Status failureStatus(ExecutionException exception, Transfer transfer) {
        if (transfer.exceeded.get()) return Status.RESPONSE_LIMIT;
        Throwable cause = exception.getCause();
        for (int level = 0; cause != null && level < 8; level++, cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException) return Status.TIMEOUT;
        }
        return Status.TRANSPORT_FAILURE;
    }

    private static void validateEndpoint(URI endpoint) {
        Objects.requireNonNull(endpoint, "endpoint");
        boolean http = "http".equalsIgnoreCase(endpoint.getScheme()) || "https".equalsIgnoreCase(endpoint.getScheme());
        if (!http || endpoint.getHost() == null || endpoint.getUserInfo() != null || endpoint.getFragment() != null
                || endpoint.isOpaque() || endpoint.getPort() > 65_535 || endpoint.toASCIIString().length() > 8_192) {
            throw new IllegalArgumentException("endpoint must be an absolute HTTP(S) URI without user info or fragment");
        }
    }

    /** Cancels this provider's outstanding transport work without waiting for a slow peer. */
    @Override public void close() {
        if (closed.compareAndSet(false, true)) client.shutdownNow();
    }

    private static final class Transfer {
        private final long limit;
        private final AtomicLong bytes = new AtomicLong();
        private final AtomicInteger status = new AtomicInteger();
        private final AtomicBoolean exceeded = new AtomicBoolean();

        private Transfer(long limit) { this.limit = limit; }

        private HttpResponse.BodyHandler<byte[]> handler() {
            var bounded = HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), limit);
            return info -> {
                status.set(info.statusCode());
                if (info.headers().firstValueAsLong("Content-Length").orElse(0) > limit) exceeded.set(true);
                return new CountingSubscriber(bounded.apply(info), this);
            };
        }

        private void received(List<ByteBuffer> buffers) {
            long count = 0;
            for (var buffer : buffers) count += buffer.remaining();
            long increment = count;
            // The sentinel limit+1 reports overflow without retaining an unbounded counter/body.
            if (bytes.updateAndGet(value -> Math.min(limit + 1, value + increment)) > limit) exceeded.set(true);
        }
    }

    private record CountingSubscriber(HttpResponse.BodySubscriber<byte[]> delegate, Transfer transfer)
            implements HttpResponse.BodySubscriber<byte[]> {
        @Override public CompletionStage<byte[]> getBody() { return delegate.getBody(); }
        @Override public void onSubscribe(Flow.Subscription subscription) { delegate.onSubscribe(subscription); }
        @Override public void onNext(List<ByteBuffer> item) { transfer.received(item); delegate.onNext(item); }
        @Override public void onError(Throwable throwable) { delegate.onError(throwable); }
        @Override public void onComplete() { delegate.onComplete(); }
    }
}
