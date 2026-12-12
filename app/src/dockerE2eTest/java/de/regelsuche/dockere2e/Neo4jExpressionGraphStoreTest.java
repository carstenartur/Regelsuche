package de.regelsuche.dockere2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.app.persistence.neo4j.Neo4jTranspositionTable;
import de.regelsuche.graph.GraphEdge;
import de.regelsuche.graph.Neo4jExpressionGraphStore;
import de.regelsuche.search.memory.TranspositionEntry;
import de.regelsuche.transform.RecordedExecution;
import de.regelsuche.transform.RewriteKind;
import de.regelsuche.transform.Transformation;
import de.regelsuche.validation.CandidateProofStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/** Exercises the actual Bolt/Cypher boundary, including stores predating execution identities. */
@Testcontainers(disabledWithoutDocker = true)
class Neo4jExpressionGraphStoreTest {
    private static final String PASSWORD = "regelsuche-test";
    private static final String FROM = "x + 0";
    private static final String TO = "x";

    @Container
    static final GenericContainer<?> NEO4J = new GenericContainer<>(DockerImageName.parse(
        "neo4j:5.26.30-community@sha256:037cf5756f0135cbfd66b739b6df7c7c4bb100f9ce11602f6f9538e17e02c74d"))
        .withEnv("NEO4J_AUTH", "neo4j/" + PASSWORD)
        .withEnv("NEO4J_server_memory_heap_initial__size", "256m")
        .withEnv("NEO4J_server_memory_heap_max__size", "256m")
        .withEnv("NEO4J_server_memory_pagecache_size", "64m")
        .withExposedPorts(7687)
        .waitingFor(Wait.forLogMessage(".*Started\\.\\s", 1))
        .withStartupTimeout(Duration.ofMinutes(2))
        .withCreateContainerCmdModifier(command -> command.getHostConfig()
            .withMemory(1024L * 1024L * 1024L)
            .withMemorySwap(1024L * 1024L * 1024L));

    @BeforeEach
    void clearDatabase() {
        query("MATCH (n) DETACH DELETE n", Map.of());
    }

    @Test
    void ruleInventoryRoundTripsUtilityAssumptionsAndActivityInputsAcrossReconnect() {
        var utility = new de.regelsuche.inventory.RuleUtilityEvidence(
            de.regelsuche.inventory.RuleUtilityEvidence.REVISION, 0, -1, false, 1, 5, 8,
            4, 2, 1, 1, 9, List.of("factor"), 1, 0.8, 6, null);
        var rule = new de.regelsuche.inventory.ReusableRule("learned-factor", "A*B+A*C", "A*(B+C)", List.of(),
            de.regelsuche.validation.CandidateProofStatus.OBSERVED, de.regelsuche.mining.RuleStatus.NEW,
            3, 8, java.time.Instant.EPOCH, "pattern-hash", null, 4, 6, List.of("path"), 0.8, List.of("x != 0"), utility);
        try (var inventory = new de.regelsuche.inventory.Neo4jRuleInventoryRepository(uri(), "neo4j", PASSWORD)) {
            inventory.save(rule);
            inventory.setEnabled(rule.id(), false);
        }
        try (var inventory = new de.regelsuche.inventory.Neo4jRuleInventoryRepository(uri(), "neo4j", PASSWORD)) {
            assertEquals(rule, inventory.findById(rule.id()).orElseThrow());
            org.junit.jupiter.api.Assertions.assertFalse(inventory.isEnabled(rule.id()));
            inventory.recordUsage(rule.id(), java.time.Instant.EPOCH);
            assertEquals(utility, inventory.findById(rule.id()).orElseThrow().utilityEvidence());
            assertEquals(de.regelsuche.validation.CandidateProofStatus.OBSERVED,
                inventory.findById(rule.id()).orElseThrow().proofStatus());
        }
    }

    @Test
    void concurrentTranspositionObservationsOnOneAdapterSurviveReconnect() throws Exception {
        int workers = 8;
        int visitsPerWorker = 8;
        int observations = workers * visitsPerWorker;
        Set<String> expectedRules = new HashSet<>();
        expectedRules.add("seed");
        for (int i = 0; i < observations; i++) {
            expectedRules.add("rule-" + i);
        }

        try (var table = new Neo4jTranspositionTable(uri(), "neo4j", PASSWORD);
             var executor = Executors.newFixedThreadPool(workers)) {
            table.record(new TranspositionEntry("shared", "x", observations + 1,
                observations + 1, "seed-path", Set.of("seed"), 1, Instant.EPOCH, Instant.EPOCH));
            var ready = new CountDownLatch(workers);
            var start = new CountDownLatch(1);
            List<Future<?>> writes = new ArrayList<>();
            for (int worker = 0; worker < workers; worker++) {
                int offset = worker * visitsPerWorker;
                writes.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    for (int j = 0; j < visitsPerWorker; j++) {
                        int index = offset + j;
                        table.record(new TranspositionEntry("shared", "x", observations - index,
                            observations - index, "path-" + index, Set.of("rule-" + index),
                            1, Instant.EPOCH, Instant.EPOCH));
                    }
                    return null;
                }));
            }
            try {
                assertTrue(ready.await(10, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            for (Future<?> write : writes) {
                write.get(30, TimeUnit.SECONDS);
            }
            assertEquals(1, table.size());
            assertEquals(observations + 1, table.lookup("shared").orElseThrow().visitCount());
        }
        try (var reopened = new Neo4jTranspositionTable(uri(), "neo4j", PASSWORD)) {
            var entry = reopened.lookup("shared").orElseThrow();
            assertEquals(observations + 1, entry.visitCount());
            assertEquals(expectedRules, entry.reachedByRuleIds());
            assertEquals(1, entry.bestScore());
            assertEquals(1, entry.minDepthSeen());
            assertEquals("path-" + (observations - 1), entry.bestKnownPathId());
            reopened.clear();
            assertEquals(0, reopened.size());
        }
        try (var reopened = new Neo4jTranspositionTable(uri(), "neo4j", PASSWORD)) {
            assertEquals(0, reopened.size());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void reusesLegacyOrEmptyIdentityWithoutOverwritingParallelExecutions(boolean initialized) {
        seedLegacy(FROM, TO, "r", "original");
        if (initialized) {
            query("MATCH ()-[r:TRANSFORMATION {marker: 'original'}]->() SET r.executionIdentity = ''", Map.of());
        }
        var first = recordedEdge("application-a");
        var second = recordedEdge("application-b");
        var observation = new GraphEdge(FROM, TO, "r", 7, 9);
        try (var store = store()) {
            store.saveEdge(first);
            store.saveEdge(second);
            assertEquals(3, store.snapshot().edges().size());
            assertTrue(store.snapshot().edges().contains(new GraphEdge(FROM, TO, "r", 0, 0)),
                "Saving recorded executions must leave the legacy observation without invented lineage");

            store.saveEdge(observation);
            store.saveEdge(observation);
            var edges = store.snapshot().edges();
            assertEquals(3, edges.size(), "Repeated saves must reuse the original relationship");
            assertEquals(Set.of(first, second, observation), Set.copyOf(edges));
        }
        var original = query("MATCH ()-[r:TRANSFORMATION {marker: 'original'}]->() RETURN properties(r) AS properties",
            Map.of()).getFirst().get("properties");
        assertEquals("", ((Map<?, ?>) original).get("executionIdentity"));
        assertEquals(7L, ((Map<?, ?>) original).get("depth"));
        assertNull(((Map<?, ?>) original).get("execution"));
    }

    @Test
    void bestScoreDepthIsPersistedAndLegacyAggregatesRemainUnknown() {
        var now = java.time.Instant.EPOCH;
        try (var table = new de.regelsuche.app.persistence.neo4j.Neo4jTranspositionTable(uri(), "neo4j", PASSWORD)) {
            table.record(new de.regelsuche.search.memory.TranspositionEntry(
                "h", "x", 10, 1, "shallow-worse", Set.of("r"), 1, now, now));
            table.record(new de.regelsuche.search.memory.TranspositionEntry(
                "h", "x", 5, 10, "deep-best", Set.of("r"), 1, now, now));
        }
        try (var table = new de.regelsuche.app.persistence.neo4j.Neo4jTranspositionTable(uri(), "neo4j", PASSWORD)) {
            assertEquals(10, table.lookup("h").orElseThrow().bestScoreDepth());
            table.record(new de.regelsuche.search.memory.TranspositionEntry(
                "h", "x", 5, 2, "shorter-best", Set.of("r"), 1, now, now));
            assertEquals("shorter-best", table.lookup("h").orElseThrow().bestKnownPathId());
            assertEquals(2, table.lookup("h").orElseThrow().bestScoreDepth());
        }
        query("MATCH (t:TranspositionEntry {canonicalHash:'h'}) REMOVE t.bestScoreDepth", Map.of());
        try (var table = new de.regelsuche.app.persistence.neo4j.Neo4jTranspositionTable(uri(), "neo4j", PASSWORD)) {
            var legacy = table.lookup("h").orElseThrow();
            assertEquals("shorter-best", legacy.bestKnownPathId());
            assertEquals(1, legacy.minDepthSeen());
            assertEquals(-1, legacy.bestScoreDepth());
            table.record(new de.regelsuche.search.memory.TranspositionEntry(
                "h", "x", 5, 3, "known", Set.of("r"), 1, now, now));
        }
        try (var table = new de.regelsuche.app.persistence.neo4j.Neo4jTranspositionTable(uri(), "neo4j", PASSWORD)) {
            var result = table.lookup("h").orElseThrow();
            assertEquals(1, result.minDepthSeen());
            assertEquals(3, result.bestScoreDepth());
            assertEquals("known", result.bestKnownPathId());
            assertEquals(4, result.visitCount());
        }
    }

    @Test
    void createsObservationAlongsideRecordedEdgesAndRetainsThemAfterReconnect() {
        var first = recordedEdge("application-a");
        var second = recordedEdge("application-b");
        var observation = new GraphEdge(FROM, TO, "r", 1, 1);
        try (var store = store()) {
            store.saveEdge(first);
            store.saveEdge(second);
            store.saveEdge(observation);
            store.saveEdge(first);
            store.saveEdge(observation);
        }
        try (var restarted = store()) {
            assertEquals(3, restarted.snapshot().edges().size());
            assertEquals(Set.of(first, second, observation), Set.copyOf(restarted.snapshot().edges()));
        }
    }

    @Test
    void leavesLegacyRelationshipsForOtherRulesEndpointsAndDirectionsUntouched() {
        seedLegacy(FROM, "y", "r", "other-target");
        seedLegacy("y", TO, "r", "other-source");
        seedLegacy(FROM, TO, "other-rule", "other-rule");
        seedLegacy(TO, FROM, "r", "reverse");
        String legacyQuery = "MATCH (a)-[r:TRANSFORMATION]->(b) WHERE r.marker IS NOT NULL "
            + "RETURN a.value AS source, b.value AS target, properties(r) AS properties ORDER BY r.marker";
        var before = query(legacyQuery, Map.of());
        var observation = new GraphEdge(FROM, TO, "r", 1, 1);
        try (var store = store()) {
            store.saveEdge(observation);
            store.saveEdge(observation);
            assertEquals(5, store.snapshot().edges().size());
            assertTrue(store.snapshot().edges().contains(observation));
        }
        assertEquals(before, query(legacyQuery, Map.of()));
    }

    private static GraphEdge recordedEdge(String applicationKey) {
        var transformation = new Transformation("r", TO, RewriteKind.NORMALIZE, false, 0, true,
            applicationKey, List.of(), "pack", "PROJECT", List.of("r"));
        var execution = RecordedExecution.capture(FROM, List.of(transformation));
        return new GraphEdge(FROM, TO, "r", 1, 1, "path", "canonical", 2, 1,
            RewriteKind.NORMALIZE, false, 0, true, CandidateProofStatus.OBSERVED, null, execution);
    }

    private static void seedLegacy(String from, String to, String rule, String marker) {
        query("MERGE (a:Expression {value: $from}) MERGE (b:Expression {value: $to}) "
            + "CREATE (a)-[:TRANSFORMATION {rule: $rule, marker: $marker}]->(b)",
            Map.of("from", from, "to", to, "rule", rule, "marker", marker));
    }

    private static List<Map<String, Object>> query(String cypher, Map<String, Object> parameters) {
        try (var driver = GraphDatabase.driver(uri(), AuthTokens.basic("neo4j", PASSWORD));
             var session = driver.session()) {
            return session.run(cypher, parameters).list(record -> record.asMap());
        }
    }

    private static Neo4jExpressionGraphStore store() {
        return new Neo4jExpressionGraphStore(uri(), "neo4j", PASSWORD);
    }

    private static String uri() {
        return "bolt://" + NEO4J.getHost() + ":" + NEO4J.getMappedPort(7687);
    }
}
