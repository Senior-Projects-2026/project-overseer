package com.projectoverseer.server.telemetry;

import com.google.gson.Gson;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.server.config.ServerConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public class TelemetryCollector {
    private static final String PYTHON_API_URL =
        ServerConfig.getString("overseer.api.url", "http://localhost:8000/evaluate");
    private static final float COLLECTION_INTERVAL =
        ServerConfig.getFloat("overseer.collection.interval", 30f);
    private static final long FIVE_MINUTES_NS = 300_000_000_000L;

    private final String apiUrl;
    private final HttpClient httpClient;
    private final Gson gson;
    private final AtomicReference<OverseerDecision.SpawnDecisionData> latestSpawnDecision =
        new AtomicReference<>();
    private float timer = 0f;
    private int currentTick = 0;

    private final List<Long> playerDeathTimestamps = new ArrayList<>();
    private final List<Long> enemyKillTimestamps = new ArrayList<>();

    public TelemetryCollector() {
        this(PYTHON_API_URL);
    }

    public TelemetryCollector(String apiUrl) {
        this.apiUrl = Objects.requireNonNull(apiUrl, "apiUrl");
        this.httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .build();
        this.gson = new Gson();
    }

    public void recordPlayerDeath() {
        playerDeathTimestamps.add(System.nanoTime());
    }

    public void recordEnemyKill() {
        enemyKillTimestamps.add(System.nanoTime());
    }

    public OverseerDecision.SpawnDecisionData getSpawnDecision(boolean isNight) {
        OverseerDecision.SpawnDecisionData decision = latestSpawnDecision.get();
        return decision != null ? decision : OverseerDecision.defaultFallback(isNight);
    }

    private void cleanOldEvents(long currentTimeNs) {
        playerDeathTimestamps.removeIf(timestamp -> (currentTimeNs - timestamp) > FIVE_MINUTES_NS);
        enemyKillTimestamps.removeIf(timestamp -> (currentTimeNs - timestamp) > FIVE_MINUTES_NS);
    }

    public void update(
        float delta,
        int currentDay,
        boolean isNight,
        int enemiesCount,
        Map<Integer, CombatPlayer> players,
        Map<Integer, Inventory> inventories
    ) {
        update(delta, 5.0f, currentDay, isNight, enemiesCount, players, inventories, "CLEAR");
    }

    public void update(
        float delta,
        float actualTickMs,
        int currentDay,
        boolean isNight,
        int enemiesCount,
        Map<Integer, CombatPlayer> players,
        Map<Integer, Inventory> inventories
    ) {
        update(delta, actualTickMs, currentDay, isNight, enemiesCount, players, inventories, "CLEAR");
    }

    public void update(
        float delta,
        float actualTickMs,
        int currentDay,
        boolean isNight,
        int enemiesCount,
        Map<Integer, CombatPlayer> players,
        Map<Integer, Inventory> inventories,
        String weather
    ) {
        timer += delta;
        if (timer < COLLECTION_INTERVAL) return;

        timer = 0f;
        currentTick++;

        long currentTimeNs = System.nanoTime();
        cleanOldEvents(currentTimeNs);

        TelemetryData data = new TelemetryData();
        data.tick = currentTick;

        data.world = new TelemetryData.WorldTelemetry();
        data.world.day = currentDay;
        data.world.elapsed_seconds = currentTick * COLLECTION_INTERVAL;
        data.world.phase = isNight ? "night" : "day";

        data.players = new TelemetryData.PlayerTelemetry();
        float totalHealth = 0;
        int aliveCount = 0;
        float equipmentScore = 0;

        for (Map.Entry<Integer, CombatPlayer> entry : players.entrySet()) {
            CombatPlayer cp = entry.getValue();
            if (cp.isAlive()) {
                aliveCount++;
                totalHealth += cp.health();
                Inventory inv = inventories.get(entry.getKey());
                if (inv != null && inv.getSlot(inv.getSelectedSlot()) != null) {
                    equipmentScore += 1.0f;
                }
            }
        }

        data.players.alive = aliveCount;
        data.players.average_health = aliveCount > 0 ? (totalHealth / aliveCount) : 0;
        data.players.average_equipment_level = aliveCount > 0 ? (equipmentScore / aliveCount) : 0;
        data.players.deaths_last_5_minutes = playerDeathTimestamps.size();
        data.players.kills_last_5_minutes = enemyKillTimestamps.size();

        data.enemies = new TelemetryData.EnemyTelemetry();
        data.enemies.alive = enemiesCount;
        data.enemies.killed_last_5_minutes = enemyKillTimestamps.size();

        data.performance = new TelemetryData.PerformanceTelemetry();
        data.performance.server_tick_ms = actualTickMs;
        data.performance.server_load = Math.min(1.0f, actualTickMs / 50.0f);

        String jsonPayload = gson.toJson(data);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(apiUrl))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
            .build();

        httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenAccept(response -> {
                if (response.statusCode() == 200) {
                    OverseerDecision decision = gson.fromJson(response.body(), OverseerDecision.class);
                    if (decision != null && decision.spawn != null) {
                        latestSpawnDecision.set(decision.spawn);
                    }
                } else {
                    System.err.println("OVERSEER: HTTP error: " + response.statusCode());
                }
            })
            .exceptionally(e -> null);
    }
}
