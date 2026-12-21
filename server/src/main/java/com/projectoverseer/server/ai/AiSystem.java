package com.projectoverseer.server.ai;

import com.projectoverseer.server.config.ServerConfig;
import com.projectoverseer.shared.pathfinding.Pathfinder;
import com.projectoverseer.shared.world.Chunk;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Owns all AI entities. Call {@link #update(float, Collection)} once per server tick
 * from the game loop, on the game-loop thread only.
 */
public class AiSystem {

    /**
     * Target scanning is relatively expensive, so it runs a few times per second, not every tick.
     */
    private static final float SCAN_INTERVAL = ServerConfig.getFloat("ai.scan.interval", 0.3f);

    private final List<AiEntity> entities = new ArrayList<>();
    private final Pathfinder pathfinder;
    private final List<Chunk> chunks;
    private final float tileSize;
    private float scanTimer;

    /** Creates a system for generic, non-pathing AI entities. */
    public AiSystem() {
        pathfinder = null;
        chunks = null;
        tileSize = 0.0f;
    }

    /** Creates a system that can spawn A*-driven hostile wildlife. */
    public AiSystem(Pathfinder pathfinder, List<Chunk> chunks, float tileSize) {
        if (!Float.isFinite(tileSize) || tileSize <= 0.0f) {
            throw new IllegalArgumentException("tileSize must be positive and finite");
        }
        this.pathfinder = java.util.Objects.requireNonNull(pathfinder, "pathfinder");
        this.chunks = java.util.Objects.requireNonNull(chunks, "chunks");
        this.tileSize = tileSize;
    }

    public AiEntity spawn(String id, float x, float y, AiConfig config) {
        AiEntity entity = new AiEntity(id, x, y, config);
        entities.add(entity);
        return entity;
    }
    public void addEntity(AiEntity entity) {
        entities.add(entity);
    }

    public boolean removeEntity(String id) {
        Iterator<AiEntity> it = entities.iterator();

        while (it.hasNext()) {
            AiEntity entity = it.next();

            if (entity.getId().equals(id)) {
                it.remove();
                return true;
            }
        }

        return false;
    }

    public AggressiveAiEntity spawnAggressive(String id, float x, float y, AggressiveMobType type) {
        if (pathfinder == null) {
            throw new IllegalStateException("Pathfinding configuration is required for aggressive mobs");
        }
        AggressiveAiEntity entity = new AggressiveAiEntity(id, x, y, type, pathfinder, chunks, tileSize);
        entities.add(entity);
        return entity;
    }

    public void update(float dt, Collection<? extends Targetable> players) {
        scanTimer -= dt;
        boolean scan = scanTimer <= 0.0f;
        if (scan) {
            scanTimer = SCAN_INTERVAL;
        }

        for (AiEntity entity : entities) {
            // A target that left the players collection (disconnect, removal) must be dropped,
            // even if its isAlive() still returns true. The FSM then falls back to IDLE / RETURN.
            Targetable current = entity.getTargetEntity();
            if (current != null && !players.contains(current)) {
                entity.setTargetEntity(null);
            }

            if (scan && !entity.hasValidTarget() && entity.canAcquireTarget()) {
                entity.setTargetEntity(findNearestInAggroRange(entity, players));
            }
            entity.update(dt);
        }
    }

    /**
     * Removes and returns dead entities so the caller can notify clients / schedule respawns.
     */
    public List<AiEntity> removeDead() {
        List<AiEntity> removed = new ArrayList<>();
        Iterator<AiEntity> it = entities.iterator();
        while (it.hasNext()) {
            AiEntity entity = it.next();
            if (!entity.isAlive()) {
                removed.add(entity);
                it.remove();
            }
        }
        return removed;
    }

    public List<AiEntity> getEntities() {
        return Collections.unmodifiableList(entities);
    }

    private static Targetable findNearestInAggroRange(AiEntity entity, Collection<? extends Targetable> candidates) {
        float aggro = entity.getConfig().aggroRadius();
        float bestDst2 = aggro * aggro;
        Targetable best = null;

        for (Targetable candidate : candidates) {
            if (!candidate.isAlive()) {
                continue;
            }
            float dst2 = entity.getPosition().dst2(candidate.getPosition());
            if (dst2 <= bestDst2) {
                bestDst2 = dst2;
                best = candidate;
            }
        }
        return best;
    }
}
