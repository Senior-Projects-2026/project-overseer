package com.projectoverseer.server.ai;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.shared.pathfinding.Pathfinder;
import com.projectoverseer.shared.pathfinding.TilePosition;
import com.projectoverseer.shared.world.Chunk;
import java.util.List;
import java.util.Objects;

public class PathingAiEntity extends AiEntity {
    private static final float WAYPOINT_RADIUS = 0.1f;
    private static final float REPATH_INTERVAL = 0.25f;

    private final Pathfinder pathfinder;
    private final List<Chunk> chunks;
    private final float tileSize;
    private final Vector2 waypointCenter = new Vector2();

    private List<TilePosition> path = List.of();
    private int nextWaypoint;
    private TilePosition plannedDestination;
    private float repathTimer;

    public PathingAiEntity(
        String id,
        float spawnX,
        float spawnY,
        AiConfig config,
        Pathfinder pathfinder,
        List<Chunk> chunks,
        float tileSize
    ) {
        super(id, spawnX, spawnY, config);
        this.pathfinder = Objects.requireNonNull(pathfinder, "pathfinder");
        this.chunks = Objects.requireNonNull(chunks, "chunks");
        if (!Float.isFinite(tileSize) || tileSize <= 0f) {
            throw new IllegalArgumentException("tileSize must be positive and finite");
        }
        this.tileSize = tileSize;
    }

    public void clearPath() {
        this.path = List.of();
        this.plannedDestination = null;
        this.nextWaypoint = 0;
        this.repathTimer = 0f;
    }

    @Override
    public void moveTo(float x, float y) {
        super.moveTo(x, y);
        clearPath();
    }

    @Override
    public void respawn(float x, float y) {
        super.respawn(x, y);
        clearPath();
    }

    @Override
    public void moveTowards(Vector2 destination, float speed) {
        TilePosition start = toTile(getPosition());
        TilePosition end = toTile(destination);

        if (start.equals(end)) {
            clearPath();
            super.moveTowards(destination, speed);
            return;
        }

        repathTimer -= getDeltaTime();

        if (!end.equals(plannedDestination) || repathTimer <= 0f) {
            path = pathfinder.findPath(start, end, chunks);
            plannedDestination = end;
            nextWaypoint = firstWaypoint(start);
            repathTimer = REPATH_INTERVAL;
        }

        if (path.isEmpty()) {
            return;
        }

        while (nextWaypoint < path.size()) {
            TilePosition waypoint = path.get(nextWaypoint);
            tileCenter(waypoint, waypointCenter);
            if (!hasReachedPosition(waypointCenter, WAYPOINT_RADIUS)) {
                super.moveTowards(waypointCenter, speed);
                return;
            }
            nextWaypoint++;
        }

        super.moveTowards(destination, speed);
    }

    private int firstWaypoint(TilePosition start) {
        if (path.size() < 2) {
            return 0;
        }

        tileCenter(start, waypointCenter);

        boolean vertical = path.get(1).x() == start.x();

        float offset = vertical
            ? getPosition().x - waypointCenter.x
            : getPosition().y - waypointCenter.y;

        return Math.abs(offset) <= WAYPOINT_RADIUS ? 1 : 0;
    }

    private TilePosition toTile(Vector2 position) {
        return new TilePosition(
            (int) Math.floor(position.x / tileSize),
            (int) Math.floor(position.y / tileSize)
        );
    }

    private void tileCenter(TilePosition tile, Vector2 output) {
        output.set((tile.x() + 0.5f) * tileSize, (tile.y() + 0.5f) * tileSize);
    }
}
