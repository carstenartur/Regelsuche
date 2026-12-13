package de.regelsuche.web;

import de.regelsuche.application.discovery.DomainDiscoveryApplicationService;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.http.StreamingJsonRequestBody;
import java.io.IOException;
import java.nio.file.Path;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Host-enabled domain discovery HTTP adapter. */
final class DiscoveryDomainRoutes {
    private final WebSecurityConfig securityConfig;
    private final Path representationRunDirectory;

    DiscoveryDomainRoutes(WebSecurityConfig securityConfig, Path representationRunDirectory) {
        this.securityConfig = securityConfig;
        this.representationRunDirectory = representationRunDirectory;
    }

    void handleDiscoveryDomains(HttpExchange exchange) throws IOException {
        if (exchange.getRequestURI().getPath().startsWith(DomainExportWorkspaceActions.BASE)) {
            DomainExportWorkspaceActions.handle(exchange,
                representationRunDirectory.resolveSibling(representationRunDirectory.getFileName() + "-domain-exports"),
                securityConfig.maxRequestBytes());
            return;
        }
        try {
            var workbench = DomainDiscoveryApplicationService.forHost(getClass().getClassLoader(),
                System.getProperty("regelsuche.discovery.providers", ""));
            if ("GET".equals(exchange.getRequestMethod())) {
                sendJson(exchange, 200, workbench.catalogJson());
            } else {
                var input = new StreamingJsonRequestBody(Math.min(
                    1024 * 1024, securityConfig.maxRequestBytes())).readObject(exchange);
                sendJson(exchange, 200, workbench.run(input));
            }
        } catch (IllegalArgumentException | IllegalStateException | java.util.ServiceConfigurationError exception) {
            sendStatus(exchange, 400, exception.getMessage());
        }
    }
}
