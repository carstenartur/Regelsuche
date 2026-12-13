package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.application.query.RuleInventoryQueryService;
import de.regelsuche.export.DefaultTransformationImportService;
import de.regelsuche.export.model.ExportBundle;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.json.JsonWriter;
import java.io.IOException;
import java.util.List;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Inventory and candidate HTTP representations and bundle import. */
final class InventoryRoutes {
    private final RuleInventoryRepository inventoryRepository;
    private final WorkbenchRequestBodies requestBodies;
    private final RuleInventoryQueryService inventoryQuery;

    InventoryRoutes(
        RuleInventoryRepository inventoryRepository,
        WorkbenchRequestBodies requestBodies,
        RuleInventoryQueryService inventoryQuery
    ) {
        this.inventoryRepository = inventoryRepository;
        this.requestBodies = requestBodies;
        this.inventoryQuery = inventoryQuery;
    }

    void handleCandidates(HttpExchange exchange) throws IOException {
        StringBuilder json = new StringBuilder("{\"candidates\":[");
        boolean first = true;
        for (var dto : inventoryQuery.ruleCandidateDtos()) {
            if (!first) {
                json.append(',');
            }
            first = false;
            JsonWriter writer = new JsonWriter();
            writer.beginObject();
            writer.property("leftPattern", dto.leftPattern());
            writer.property("rightPattern", dto.rightPattern());
            writer.property("examplesCount", dto.examplesCount());
            writer.property("averageScoreImprovement", dto.averageScoreImprovement());
            writer.property("maximumScoreImprovement", dto.maximumScoreImprovement());
            writer.property("equivalenceVerified", dto.equivalenceVerified());
            writer.property("status", dto.status());
            writer.property("proofStatus", dto.proofStatus());
            writer.endObject();
            json.append(writer);
        }
        json.append("]}");
        sendJson(exchange, 200, json.toString());
    }

    void handleInventory(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            StringBuilder json = new StringBuilder("{\"rules\":[");
            boolean first = true;
            for (var dto : inventoryQuery.reusableRules()) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                JsonWriter writer = new JsonWriter();
                writer.beginObject();
                writer.property("id", dto.id());
                writer.property("leftPattern", dto.leftPattern());
                writer.property("rightPattern", dto.rightPattern());
                writer.property("proofStatus", dto.proofStatus());
                writer.property("enabled", inventoryRepository.isEnabled(dto.id()));
                writer.stringArray("tags", List.copyOf(inventoryRepository.tagsOf(dto.id())));
                writer.endObject();
                json.append(writer);
            }
            json.append("]}");
            sendJson(exchange, 200, json.toString());
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            // POST /api/inventory with JSON body { "json": "..." } imports a bundle.
            WorkbenchRequestBodies.InventoryImportRequest body =
                requestBodies.readInventoryImport(exchange);
            String bundleJson = body.json();
            if (bundleJson.isBlank()) {
                sendStatus(exchange, 400, "missing 'json' field");
                return;
            }
            ExportBundle bundle = new DefaultTransformationImportService().importJson(bundleJson);
            inventoryRepository.importBundle(bundle);
            sendJson(exchange, 200, "{\"imported\":" + bundle.reusableRules().size() + "}");
            return;
        }
        sendStatus(exchange, 405, "method not allowed");
    }
}
