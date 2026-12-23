package com.projectoverseer.server.movement;

import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.world.Chunk;

import static com.projectoverseer.shared.world.ResourceGatheringRules.TILE_SIZE;

public final class WorldCollision {

    private static final int MAX_UPDATE_DISTANCE = 2 * TILE_SIZE;
    private static final int MAX_SLIDE_DISTANCE = TILE_SIZE / 2;

    @FunctionalInterface
    public interface Terrain {
        boolean isWalkable(int tileX, int tileY);
    }

    public record Spawn(float x, float y) {}

    private final PlacementMap placements;
    private final Terrain terrain;

    public WorldCollision(PlacementMap placements, Terrain terrain) {
        this.placements = placements;
        this.terrain = terrain;
    }

    public boolean canOccupy(Bounds area) {
        if (placements.blocksMovement(area)) {
            return false;
        }

        int left = tile(area.x());
        int right = tile(area.x() + area.width());
        int bottom = tile(area.y());
        int top = tile(area.y() + area.height());

        for (long y = bottom; y <= top; y++) {
            for (long x = left; x <= right; x++) {
                if (!terrain.isWalkable((int) x, (int) y)) {
                    return false;
                }
            }
        }

        return true;
    }

    public boolean canMovePlayer(
        float x,
        float y,
        float nextX,
        float nextY
    ) {
        double dx = (double) nextX - x;
        double dy = (double) nextY - y;
        double distance = Math.hypot(dx, dy);

        if (!Double.isFinite(distance) || distance > MAX_UPDATE_DISTANCE) {
            return false;
        }

        if (clearSegment(x, y, nextX, nextY)) {
            return true;
        }

        if (dx == 0
            || dy == 0
            || Math.abs(dx) + Math.abs(dy) > MAX_SLIDE_DISTANCE) {
            return false;
        }

        return (clearSegment(x, y, nextX, y)
            && clearSegment(nextX, y, nextX, nextY))
            || (clearSegment(x, y, x, nextY)
            && clearSegment(x, nextY, nextX, nextY));
    }

    private boolean clearSegment(
        double x,
        double y,
        double nextX,
        double nextY
    ) {
        double dx = nextX - x;
        double dy = nextY - y;

        int steps = Math.max(
            1,
            (int) Math.ceil(Math.hypot(dx, dy))
        );

        for (int i = 1; i <= steps; i++) {
            double px = x + dx * i / steps;
            double py = y + dy * i / steps;

            if (!canOccupy(PlacementActors.playerFeet(px, py))) {
                return false;
            }
        }

        return true;
    }

    public Spawn findSpawn(float x, float y) {
        if (!Float.isFinite(x) || !Float.isFinite(y)) {
            return null;
        }

        if (canOccupy(PlacementActors.playerFeet(x, y))) {
            return new Spawn(x, y);
        }

        Bounds feet = PlacementActors.playerFeet(x, y);

        double centerX = feet.x() + feet.width() / 2;
        double centerY = feet.y() + feet.height() / 2;

        float baseX = x + (float) (
            (tile(centerX) + 0.5) * TILE_SIZE - centerX
        );

        float baseY = y + (float) (
            (tile(centerY) + 0.5) * TILE_SIZE - centerY
        );

        for (int r = 0; r <= Chunk.SIZE; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != r) {
                        continue;
                    }

                    float px = baseX + dx * TILE_SIZE;
                    float py = baseY + dy * TILE_SIZE;

                    if (canOccupy(PlacementActors.playerFeet(px, py))) {
                        return new Spawn(px, py);
                    }
                }
            }
        }

        return null;
    }

    private static int tile(double coordinate) {
        return (int) Math.floor(coordinate / TILE_SIZE);
    }
}
