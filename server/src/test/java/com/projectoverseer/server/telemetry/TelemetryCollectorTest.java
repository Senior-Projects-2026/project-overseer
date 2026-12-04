package com.projectoverseer.server.telemetry;

import com.google.gson.Gson;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.server.config.ServerConfig;
import com.projectoverseer.shared.combat.CombatRules;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import com.projectoverseer.shared.world.WeatherType;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryCollectorTest {

    private static final float COLLECTION_INTERVAL =
        ServerConfig.getFloat("overseer.collection.interval", 30f);

    private HttpServer mockServer;

    @AfterEach
    void tearDown() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @Test
    void returnsDayAndNightFallbackDecisionsWhenDirectorHasNotResponded() {
        TelemetryCollector collector = new TelemetryCollector("http://127.0.0.1:1/unreachable");

        OverseerDecision.SpawnDecisionData dayDecision = collector.getSpawnDecision(false);
        assertTrue(dayDecision.enabled);
        assertEquals(1, dayDecision.recommended_count);
        assertEquals(12.0f, dayDecision.interval_seconds, 0.001f);
        assertEquals(6, dayDecision.max_alive);

        OverseerDecision.SpawnDecisionData nightDecision = collector.getSpawnDecision(true);
        assertTrue(nightDecision.enabled);
        assertEquals(2, nightDecision.recommended_count);
        assertEquals(8.0f, nightDecision.interval_seconds, 0.001f);
        assertEquals(12, nightDecision.max_alive);
    }

    @Test
    void postsAccurateTelemetryPayloadAndAppliesPythonSpawnDecision() throws Exception {
        CompletableFuture<String> rawBodyFuture = new CompletableFuture<>();
        Gson gson = new Gson();

        mockServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockServer.createContext("/evaluate", exchange -> {
            byte[] requestBytes = exchange.getRequestBody().readAllBytes();
            String body = new String(requestBytes, StandardCharsets.UTF_8);
            rawBodyFuture.complete(body);

            String responseJson = """
                {
                  "difficulty_score": 0.65,
                  "spawn": {
                    "enabled": true,
                    "recommended_count": 4,
                    "interval_seconds": 5.5,
                    "max_alive": 18
                  }
                }
                """;
            byte[] responseBytes = responseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, responseBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(responseBytes);
            }
        });
        mockServer.start();

        int port = mockServer.getAddress().getPort();
        TelemetryCollector collector = new TelemetryCollector("http://127.0.0.1:" + port + "/evaluate");

        collector.recordPlayerDeath();
        collector.recordEnemyKill();
        collector.recordEnemyKill();

        CombatPlayer alivePlayer = new CombatPlayer(1);
        alivePlayer.updatePosition(100f, 100f);
        alivePlayer.takeDamage(5f);
        float expectedHealth = CombatRules.PLAYER_MAX_HEALTH - 5f;

        CombatPlayer deadPlayer = new CombatPlayer(2);
        deadPlayer.takeDamage(999f);

        Map<Integer, CombatPlayer> players = Map.of(1, alivePlayer, 2, deadPlayer);

        Inventory equippedInventory = new Inventory();
        equippedInventory.setSlot(0, new ItemStack("dagger", 1));
        equippedInventory.selectSlot(0);
        Map<Integer, Inventory> inventories = new HashMap<>();
        inventories.put(1, equippedInventory);
        inventories.put(2, new Inventory());

        collector.update(COLLECTION_INTERVAL + 1f, 4.5f, 3, true, 5, players, inventories);

        String rawJson = rawBodyFuture.get(3, TimeUnit.SECONDS);
        TelemetryData sent = gson.fromJson(rawJson, TelemetryData.class);
        assertNotNull(sent);
        assertEquals(1, sent.tick);
        assertEquals(3, sent.world.day);
        assertEquals("night", sent.world.phase);

        assertEquals(1, sent.players.alive);
        assertEquals(expectedHealth, sent.players.average_health, 0.01f);
        assertEquals(1.0f, sent.players.average_equipment_level, 0.01f);
        assertEquals(1, sent.players.deaths_last_5_minutes);
        assertEquals(2, sent.players.kills_last_5_minutes);

        assertEquals(5, sent.enemies.alive);
        assertEquals(2, sent.enemies.killed_last_5_minutes);
        assertEquals(4.5f, sent.performance.server_tick_ms, 0.01f);
        assertTrue(sent.performance.server_load < 0.85f);

        long deadline = System.currentTimeMillis() + 2000L;
        while (System.currentTimeMillis() < deadline
            && collector.getSpawnDecision(true).max_alive != 18) {
            Thread.sleep(20L);
        }

        OverseerDecision.SpawnDecisionData applied = collector.getSpawnDecision(true);
        assertTrue(applied.enabled);
        assertEquals(4, applied.recommended_count);
        assertEquals(5.5f, applied.interval_seconds, 0.001f);
        assertEquals(18, applied.max_alive);
    }

    @Test
    void retainsFallbackWhenDirectorReturnsServerError() throws Exception {
        CompletableFuture<Boolean> hitServer = new CompletableFuture<>();
        mockServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockServer.createContext("/evaluate", exchange -> {
            exchange.getRequestBody().readAllBytes();
            hitServer.complete(true);
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        mockServer.start();
            // Simulate 10 seconds passing (Daytime)
            collector.update(10f, 1, false, 0, players, inventories, WeatherType.CLEAR.name());

        int port = mockServer.getAddress().getPort();
        TelemetryCollector collector = new TelemetryCollector("http://127.0.0.1:" + port + "/evaluate");

        collector.update(COLLECTION_INTERVAL + 0.1f, 2.0f, 1, false, 0, Map.of(), Map.of());
        assertTrue(hitServer.get(3, TimeUnit.SECONDS));

        OverseerDecision.SpawnDecisionData decision = collector.getSpawnDecision(false);
        assertEquals(OverseerDecision.defaultFallback(false).max_alive, decision.max_alive);
            // Simulate 25 more seconds (Nighttime, triggers HTTP request)
            collector.update(25f, 1, true, 0, players, inventories, WeatherType.CLEAR.name());
        }, "The collector should gracefully handle updates and event tracking without crashing");
    }
}
