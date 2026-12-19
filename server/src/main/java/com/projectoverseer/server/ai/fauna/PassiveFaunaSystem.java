package com.projectoverseer.server.ai.fauna;

import com.badlogic.gdx.math.MathUtils;
import com.esotericsoftware.kryonet.Connection;
import com.esotericsoftware.kryonet.Server;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.server.ai.AiConfig;
import com.projectoverseer.server.ai.AiEntity;
import com.projectoverseer.server.ai.AiSystem;
import com.projectoverseer.server.ai.PlayerTargetAdapter;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.server.combat.CombatSystem;
import com.projectoverseer.server.combat.CombatTarget;
import com.projectoverseer.shared.Network.FaunaPosition;
import com.projectoverseer.shared.Network.FaunaRemoved;
import com.projectoverseer.shared.Network.FaunaSpawned;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceGatheringRules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

public class PassiveFaunaSystem {
    private static final int MAX_FAUNA = 40;
    private static final float SPAWN_INTERVAL = 10;
    private static final float SYNC_INTERVAL = 0.1f;
    private static final int CHUNK_SIZE = detectChunkSize();


    private static final AiConfig RABBIT_CONFIG = new AiConfig(
        20f,   // maxHealth
        35f,   // wanderSpeed
        55f,   // chaseSpeed (folosit la RETURN)
        115f,  // fleeSpeed (mai rapid decât jucătorul de 100f)
        96f,   // wanderRadius
        110f,  // aggroRadius
        250f,  // leashRadius
        0f, 0f, 1f,
        1.0f,  // fleeHealthThreshold
        140f   // safeDistance
    );

    private static final AiConfig SQUIRREL_CONFIG = new AiConfig(
        15f,
        40f,
        60f,
        125f,
        80f,
        100f,
        220f,
        0f, 0f, 1f,
        1.0f,
        130f
    );

    private final AiSystem aiSystem = new AiSystem();
    private final Map<String, FaunaCombatAdapter> adapters = new HashMap<>();
    private final Map<Integer, PlayerTargetAdapter> playerTargets = new HashMap<>();
    private final CombatSystem combatSystem;
    private final BiFunction<Integer, Integer, Chunk> chunkFinder;

    private int nextId = 1;
    private float spawnTimer = SPAWN_INTERVAL;
    private float syncTimer = 0f;

    public PassiveFaunaSystem(CombatSystem combatSystem, BiFunction<Integer, Integer, Chunk> chunkFinder) {
        this.combatSystem = combatSystem;
        this.chunkFinder = chunkFinder;
    }

    public void update(
        float delta,
        Server server,
        List<Chunk> worldChunks,
        Map<Integer, CombatPlayer> combatPlayers,
        Map<Integer, Inventory> playerInventories,
        BiConsumer<Connection, Inventory> inventorySyncSender
    ) {
        playerTargets.keySet().retainAll(combatPlayers.keySet());
        for (CombatPlayer cp : combatPlayers.values()) {
            playerTargets.computeIfAbsent(cp.playerId(), id -> new PlayerTargetAdapter(cp));
        }

        spawnTimer += delta;
        if (spawnTimer >= SPAWN_INTERVAL && adapters.size() < MAX_FAUNA && !worldChunks.isEmpty()) {
            spawnTimer = 0f;
            trySpawnRandomFauna(server, combatPlayers);
        }

        aiSystem.update(delta, playerTargets.values());

        for (AiEntity dead : aiSystem.removeDead()) {
            FaunaCombatAdapter adapter = adapters.remove(dead.getId());
            combatSystem.remove(dead.getId());
            server.sendToAllTCP(new FaunaRemoved(dead.getId(), true));

            if (adapter != null && adapter.lastAttackerPlayerId() != -1) {
                grantDrops(adapter.lastAttackerPlayerId(), server, playerInventories, inventorySyncSender);
            }
        }

        syncTimer += delta;
        if (syncTimer >= SYNC_INTERVAL) {
            syncTimer = 0f;
            for (FaunaCombatAdapter adapter : adapters.values()) {
                PassiveFaunaEntity e = adapter.entity();
                server.sendToAllUDP(new FaunaPosition(
                    e.getId(),
                    e.getPosition().x,
                    e.getPosition().y,
                    e.getDirection(),
                    e.isMoving()
                ));
            }
        }
    }

    public void onTargetHit(CombatTarget target, int attackerPlayerId) {
        if (target instanceof FaunaCombatAdapter adapter) {
            adapter.markAttackedBy(attackerPlayerId, playerTargets.get(attackerPlayerId));
        }
    }

    public void sendAllToClient(Connection connection) {
        for (FaunaCombatAdapter adapter : adapters.values()) {
            PassiveFaunaEntity e = adapter.entity();
            connection.sendTCP(new FaunaSpawned(
                e.getId(),
                e.getSpecies().id,
                e.getPosition().x,
                e.getPosition().y,
                e.getDirection()
            ));
        }
    }

    private void grantDrops(
        int killerPlayerId,
        Server server,
        Map<Integer, Inventory> playerInventories,
        BiConsumer<Connection, Inventory> inventorySyncSender
    ) {
        Inventory inv = playerInventories.get(killerPlayerId);
        if (inv == null) return;

        int meatCount = MathUtils.random(1, 2);
        int leatherCount = 1;

        if (inv.hasRoomFor("raw_meat", meatCount)) {
            inv.addItem("raw_meat", meatCount);
        }
        if (inv.hasRoomFor("leather", leatherCount)) {
            inv.addItem("leather", leatherCount);
        }

        for (Connection conn : server.getConnections()) {
            if (conn.getID() == killerPlayerId) {
                inventorySyncSender.accept(conn, inv);
                break;
            }
        }
    }
    private void trySpawnRandomFauna(Server server, Map<Integer, CombatPlayer> combatPlayers) {
        List<CombatPlayer> positionedPlayers = combatPlayers.values().stream()
            .filter(player -> player.isAlive() && player.isPositioned())
            .toList();
        if (positionedPlayers.isEmpty()) return;

        CombatPlayer player = positionedPlayers.get(MathUtils.random(positionedPlayers.size() - 1));
        float centerX = player.x() + player.width() / 2f;
        float centerY = player.y() + player.height() / 2f;

        for (int attempt = 0; attempt < 20; attempt++) {
            float angle = MathUtils.random(0f, MathUtils.PI2);
            float distance = MathUtils.random(
                4f * ResourceGatheringRules.TILE_SIZE,
                12f * ResourceGatheringRules.TILE_SIZE
            );
            float candidateX = centerX + MathUtils.cos(angle) * distance;
            float candidateY = centerY + MathUtils.sin(angle) * distance;
            int tileX = (int) Math.floor(candidateX / ResourceGatheringRules.TILE_SIZE);
            int tileY = (int) Math.floor(candidateY / ResourceGatheringRules.TILE_SIZE);

            // chunkFinder also generates the chunk if the player's surroundings have not been visited yet.
            Chunk chunk = chunkFinder.apply(tileX, tileY);
            if (chunk == null) continue;

            int localX = Chunk.localCoordinate(tileX);
            int localY = Chunk.localCoordinate(tileY);
            if (!chunk.isWalkable(localX, localY)) continue;

            float worldX = tileX * ResourceGatheringRules.TILE_SIZE + 6f;
            float worldY = tileY * ResourceGatheringRules.TILE_SIZE + 6f;
            if (!isWorldPointWalkable(worldX, worldY)) continue;

            PassiveFaunaEntity.Species species = MathUtils.randomBoolean()
                ? PassiveFaunaEntity.Species.RABBIT
                : PassiveFaunaEntity.Species.SQUIRREL;

            String id = "fauna:" + (nextId++);
            AiConfig config = (species == PassiveFaunaEntity.Species.RABBIT) ? RABBIT_CONFIG : SQUIRREL_CONFIG;

            PassiveFaunaEntity entity = new PassiveFaunaEntity(id, species, worldX, worldY, config, this::isWorldPointWalkable);
            aiSystem.addEntity(entity);

            FaunaCombatAdapter adapter = new FaunaCombatAdapter(entity);
            adapters.put(id, adapter);
            combatSystem.register(adapter);

            server.sendToAllTCP(new FaunaSpawned(id, species.id, worldX, worldY, entity.getDirection()));
            System.out.println("SERVER: Spawned " + species.id + " (" + id + ") at " + worldX + ", " + worldY);
            return;
        }
    }

    private boolean isWorldPointWalkable(float worldX, float worldY) {
        return isTilePointWalkable(worldX + 4f, worldY + 2f)
            && isTilePointWalkable(worldX + 16f, worldY + 2f)
            && isTilePointWalkable(worldX + 4f, worldY + 10f)
            && isTilePointWalkable(worldX + 16f, worldY + 10f);
    }

    private boolean isTilePointWalkable(float x, float y) {
        int tileX = (int) Math.floor(x / ResourceGatheringRules.TILE_SIZE);
        int tileY = (int) Math.floor(y / ResourceGatheringRules.TILE_SIZE);
        Chunk chunk = chunkFinder.apply(tileX, tileY);
        return chunk != null && chunk.isWalkable(Chunk.localCoordinate(tileX), Chunk.localCoordinate(tileY));
    }

    private static int detectChunkSize() {
        int size = 1;
        while (Chunk.chunkCoordinate(size) == 0 && size < 256) {
            size++;
        }
        return size;
    }
}
