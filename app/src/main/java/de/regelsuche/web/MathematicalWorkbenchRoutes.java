package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.http.StreamingJsonRequestBody;
import java.io.IOException;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Typed mathematical requests delegated to the existing capability services. */
final class MathematicalWorkbenchRoutes {
    private final WebSecurityConfig securityConfig;
    private final WorkbenchRequestBodies requestBodies;
    private final CnfCountingRoute cnfCounting = new CnfCountingRoute();

    MathematicalWorkbenchRoutes(WebSecurityConfig securityConfig, WorkbenchRequestBodies requestBodies) {
        this.securityConfig = securityConfig;
        this.requestBodies = requestBodies;
    }

    void handlePairReductions(HttpExchange exchange) throws IOException {
        try {
            var input = new StreamingJsonRequestBody(Math.min(32 * 1024, securityConfig.maxRequestBytes()))
                .readObject(exchange);
            sendJson(exchange, 200, PairReductionWorkbench.analyze(input));
        } catch (IllegalArgumentException exception) {
            sendStatus(exchange, 400, exception.getMessage());
        }
    }

    void handleCertificateDemos(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String demoPath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        if (demoPath.startsWith(CnfCountingRoute.BASE)) {
            cnfCounting.handle(exchange, demoPath.substring(CnfCountingRoute.BASE.length()), securityConfig.maxRequestBytes());
            return;
        }
        String result = switch (demoPath) {
            case "/api/certificate-demos/hall" -> CertificateDemoWorkbench.hall();
            case "/api/certificate-demos/montgomery" -> CertificateDemoWorkbench.montgomery();
            case "/api/certificate-demos/pair-reduction" -> CertificateDemoWorkbench.pairReduction();
            default -> throw new IllegalStateException("Unknown certificate demo route: " + path);
        };
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, 200, result);
    }

    void handleMatrixRepresentations(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/api/representations/study")) {
            sendJson(exchange, 200, RepresentationStudy.json());
            return;
        }
        boolean replay = exchange.getRequestURI().getPath().endsWith("/replay");
        try {
            String json;
            if (path.equals("/api/representations/boundary")) {
                var input = new StreamingJsonRequestBody(Math.min(8192, securityConfig.maxRequestBytes()))
                    .readObject(exchange);
                json = BoundaryProblemWorkbench.analyze(input);
            } else if (path.startsWith("/api/representations/solve")) {
                var body = requestBodies.readLinearRepresentation(exchange);
                json = replay ? de.regelsuche.math.algorithms.linalg.LinearRepresentationJson.replay(body)
                    : de.regelsuche.math.algorithms.linalg.LinearRepresentationJson.solve(body);
                if (replay) exchange.getResponseHeaders().set("X-Representation-Replay", "VERIFIED");
            } else if (replay) {
                json = de.regelsuche.math.algorithms.linalg.MatrixPreparationJson.replay(
                    requestBodies.readMatrixRepresentationArtifact(exchange));
                exchange.getResponseHeaders().set("X-Representation-Replay", "VERIFIED");
            } else {
                var request = requestBodies.readMatrixPreparation(exchange);
                var analysis = new de.regelsuche.math.algorithms.linalg.MatrixPreparation().analyze(request);
                json = de.regelsuche.math.algorithms.linalg.MatrixPreparationJson.toJson(analysis);
            }
            sendJson(exchange, 200, json);
        } catch (IllegalArgumentException | ArithmeticException exception) {
            sendStatus(exchange, replay ? 409 : 400, exception.getMessage());
        }
    }
}
