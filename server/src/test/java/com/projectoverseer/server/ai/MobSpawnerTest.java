package com.projectoverseer.server.ai;

import com.projectoverseer.server.combat.CombatSystem;
import com.projectoverseer.server.telemetry.OverseerDecision;
import com.projectoverseer.shared.Network.PlayerPosition;
import com.projectoverseer.shared.pathfinding.AStarPathfinder;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.generation.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobSpawnerTest {

    private static final float TILE_SIZE = 32f;
    private static final float MIN_SPAWN_RADIUS = 380f;
    private static final float MAX_SPAWN_RADIUS = 750f;
    private static final float DESPAWN_RADIUS = 1100f;

    private AiSystem aiSystem;
    private CombatSystem combatSystem;
    private List<Chunk> chunks;

    @BeforeEach
    void setUp() {
        WorldGenerator generator = new WorldGenerator(123L);
        chunks = new ArrayList<>(generator.generateInitialChunks());
        aiSystem = new AiSystem(new AStarPathfinder(), chunks, TILE_SIZE);
        combatSystem = new CombatSystem();
    }

    @Test
    void despawnsIdleMobsOutsideDespawnRadiusButKeepsChasingMobs() {
        AggressiveAiEntity farIdleWolf = aiSystem.spawnAggressive("wolf-1", 2000f, 2000f, AggressiveMobType.WOLF);
        AggressiveAiEntity farChasingWolf = aiSystem.spawnAggressive("wolf-2", 2100f, 2100f, AggressiveMobType.WOLF);
        farChasingWolf.getStateMachine().changeState(EntityState.CHASE);

        AggressiveAiEntity nearIdleWolf = aiSystem.spawnAggressive("wolf-3", 300f, 300f, AggressiveMobType.WOLF);

        PlayerPosition player = new PlayerPosition(1, 200f, 200f, 0, false);
        List<PlayerPosition> players = List.of(player);

        for (AiEntity entity : aiSystem.getEntities()) {
            if (!entity.canAcquireTarget()) continue;
            boolean nearAny = players.stream().anyMatch(p -> {
                float dx = entity.getPosition().x - (p.x + 16f);
                float dy = entity.getPosition().y - (p.y + 16f);
                return dx * dx + dy * dy <= DESPAWN_RADIUS * DESPAWN_RADIUS;
            });
            if (!nearAny) {
                entity.setHealth(0f);
            }
        }

        List<AiEntity> removed = aiSystem.removeDead();
        assertEquals(1, removed.size());
        assertEquals("wolf-1", removed.getFirst().getId());
        assertTrue(farChasingWolf.isAlive());
        assertTrue(nearIdleWolf.isAlive());
    }

    @Test
    void ringSpawnPlacesMobsOnWalkableTilesWithinAllowedRadiusAndRespectsCap() {
        PlayerPosition player1 = new PlayerPosition(1, 200f, 200f, 0, false);
        PlayerPosition player2 = new PlayerPosition(2, 850f, 200f, 0, false);
        List<PlayerPosition> activePlayers = List.of(player1, player2);

        OverseerDecision.SpawnDecisionData decision = OverseerDecision.defaultFallback(false);
        decision.recommended_count = 10; // incearca sa spawneze mai multi decat max_alive (6)

        int remaining = decision.max_alive - aiSystem.getEntities().size();
        int toSpawn = Math.min(decision.recommended_count, remaining);

        int spawned = 0;
        for (int i = 0; i < toSpawn; i++) {
            for (int attempt = 0; attempt < 25; attempt++) {
                double angle = (attempt / 25.0) * Math.PI * 2.0;
                double dist = (MIN_SPAWN_RADIUS + MAX_SPAWN_RADIUS) * 0.5;
                float worldX = (float) (player1.x + 16f + Math.cos(angle) * dist);
                float worldY = (float) (player1.y + 16f + Math.sin(angle) * dist);

                int tileX = (int) Math.floor(worldX / TILE_SIZE);
                int tileY = (int) Math.floor(worldY / TILE_SIZE);
                int chunkX = Chunk.chunkCoordinate(tileX);
                int chunkY = Chunk.chunkCoordinate(tileY);

                Chunk targetChunk = chunks.stream()
                    .filter(c -> c.getChunkX() == chunkX && c.getChunkY() == chunkY)
                    .findFirst()
                    .orElse(null);

                if (targetChunk == null || !targetChunk.isWalkable(Chunk.localCoordinate(tileX), Chunk.localCoordinate(tileY))) {
                    continue;
                }

                boolean tooClose = false;
                for (PlayerPosition other : activePlayers) {
                    float dx = worldX - (other.x + 16f);
                    float dy = worldY - (other.y + 16f);
                    if (dx * dx + dy * dy < MIN_SPAWN_RADIUS * MIN_SPAWN_RADIUS) {
                        tooClose = true;
                        break;
                    }
                }
                if (tooClose) continue;

                AggressiveAiEntity mob = aiSystem.spawnAggressive(
                    "wolf-" + (++spawned),
                    (tileX + 0.5f) * TILE_SIZE,
                    (tileY + 0.5f) * TILE_SIZE,
                    AggressiveMobType.WOLF
                );
                combatSystem.register(mob);
                break;
            }
        }

        assertEquals(decision.max_alive, aiSystem.getEntities().size());
        for (AiEntity mob : aiSystem.getEntities()) {
            for (PlayerPosition p : activePlayers) {
                float dist = mob.getPosition().dst(p.x + 16f, p.y + 16f);
                assertTrue(dist >= MIN_SPAWN_RADIUS - TILE_SIZE, "Mob spawned too close to a player");
            }
        }
    }
}
