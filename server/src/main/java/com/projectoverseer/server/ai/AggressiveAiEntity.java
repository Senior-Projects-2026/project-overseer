package com.projectoverseer.server.ai;

import com.projectoverseer.shared.pathfinding.Pathfinder;
import com.projectoverseer.shared.world.Chunk;
import java.util.List;
import java.util.Objects;

/** A pathfinding hostile mob with the balance values of its wildlife type. */
public final class AggressiveAiEntity extends PathingAiEntity {
    private final AggressiveMobType type;

    public AggressiveAiEntity(
        String id,
        float spawnX,
        float spawnY,
        AggressiveMobType type,
        Pathfinder pathfinder,
        List<Chunk> chunks,
        float tileSize
    ) {
        super(id, spawnX, spawnY, Objects.requireNonNull(type, "type").config(), pathfinder, chunks, tileSize);
        this.type = type;
    }

    public AggressiveMobType getType() {
        return type;
    }
}
