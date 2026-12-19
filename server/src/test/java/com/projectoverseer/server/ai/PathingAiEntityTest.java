package com.projectoverseer.server.ai;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.shared.pathfinding.Pathfinder;
import com.projectoverseer.shared.pathfinding.TilePosition;
import com.projectoverseer.shared.world.Chunk;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class PathingAiEntityTest {

    private static final float TILE_SIZE = 32f;

    private AiConfig config() {
        return AggressiveMobType.WOLF.config();
    }

    @Test
    void knockbackInvalidatesCachedPathAndForcesRepath() {
        AtomicInteger findPathCalls = new AtomicInteger();
        Pathfinder countingPathfinder = (start, end, chunks) -> {
            findPathCalls.incrementAndGet();
            return List.of(start, end);
        };

        List<Chunk> chunks = new ArrayList<>();
        PathingAiEntity wolf = new PathingAiEntity(
            "wolf-1", 16f, 16f, config(), countingPathfinder, chunks, TILE_SIZE
        );

        Vector2 destination = new Vector2(80f, 16f); // tile (2, 0)
        wolf.update(0.05f);
        wolf.moveTowards(destination, 96f);
        assertEquals(1, findPathCalls.get());

        // Subsequent tick within REPATH_INTERVAL (0.25s) uses cached path
        wolf.moveTowards(destination, 96f);
        assertEquals(1, findPathCalls.get());

        // Knockback calls moveTo(), which must clear cached path immediately
        wolf.moveTo(0f, 0f);
        wolf.moveTowards(destination, 96f);
        assertEquals(2, findPathCalls.get());
    }

    @Test
    void movesDirectlyWhenAlreadyOnDestinationTileWithoutInvokingPathfinder() {
        AtomicInteger findPathCalls = new AtomicInteger();
        Pathfinder countingPathfinder = (start, end, chunks) -> {
            findPathCalls.incrementAndGet();
            return List.of(start, end);
        };

        PathingAiEntity wolf = new PathingAiEntity(
            "wolf-1", 10f, 10f, config(), countingPathfinder, List.of(), TILE_SIZE
        );

        wolf.update(0.1f);
        wolf.moveTowards(new Vector2(25f, 10f), 96f); // same tile (0, 0)

        assertEquals(0, findPathCalls.get());
        assertEquals(19.6f, wolf.getPosition().x, 0.01f);
    }

    @Test
    void stallsSafelyWhenPathfinderReturnsEmptyPath() {
        Pathfinder blockedPathfinder = (start, end, chunks) -> List.of();
        PathingAiEntity wolf = new PathingAiEntity(
            "wolf-1", 16f, 16f, config(), blockedPathfinder, List.of(), TILE_SIZE
        );

        wolf.update(0.1f);
        wolf.moveTowards(new Vector2(160f, 16f), 96f);

        assertEquals(16f, wolf.getPosition().x, 0.001f);
        assertEquals(16f, wolf.getPosition().y, 0.001f);
    }
}
