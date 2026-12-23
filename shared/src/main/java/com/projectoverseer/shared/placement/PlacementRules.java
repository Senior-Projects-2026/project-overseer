package com.projectoverseer.shared.placement;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.TileType;

import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static com.projectoverseer.shared.placement.PlacementResult.*;
import static com.projectoverseer.shared.world.ResourceGatheringRules.TILE_SIZE;

public final class PlacementRules {

    public static final int RANGE = 2 * TILE_SIZE;

    @FunctionalInterface
    public interface ChunkLookup {
        Chunk atTile(int tileX, int tileY);
    }

    private final PlacementMap placements;
    private final ChunkLookup chunks;

    public PlacementRules(PlacementMap placements, ChunkLookup chunks) {
        this.placements = placements;
        this.chunks = chunks;
    }

    public PlacementResult validate(
        PlacementActors actors,
        Inventory inventory,
        int selectedSlot,
        ItemType expected,
        PlacementKey key
    ) {
        if (key == null
            || !Double.isFinite(actors.playerX())
            || !Double.isFinite(actors.playerY())) {
            return INVALID_POSITION;
        }

        PlacementResult item = checkItem(
            inventory,
            selectedSlot,
            expected,
            key.anchor()
        );

        if (!item.isValid()) {
            return item;
        }

        Bounds bounds = key.bounds();

        if (!actors.withinReach(bounds, RANGE)) {
            return OUT_OF_RANGE;
        }

        PlacementResult space = checkFootprint(key);

        return space.isValid()
            ? actors.checkClearance(bounds)
            : space;
    }

    private static PlacementResult checkItem(
        Inventory inventory,
        int slot,
        ItemType expected,
        PlacementAnchor anchor
    ) {
        if (!Inventory.isHotbarSlot(slot)) {
            return INVALID_SLOT;
        }

        ItemStack stack = inventory == null
            ? null
            : inventory.getSlot(slot);

        if (stack == null) {
            return MISSING_ITEM;
        }

        ItemType actual = ItemType.fromId(stack.itemId());

        if (actual == null || actual.category() != ItemType.Category.STRUCTURE) {
            return NOT_PLACEABLE;
        }

        if (actual != expected) {
            return ITEM_MISMATCH;
        }

        return anchor.accepts(actual)
            ? VALID
            : INVALID_ANCHOR;
    }
    private PlacementResult checkFootprint(PlacementKey key) {
        int x = key.tileX();
        int y = key.tileY();

        PlacementAnchor anchor = key.anchor();

        if (placements.get(key) != null) {
            return OCCUPIED;
        }

        if ((anchor == EDGE_X && y == Integer.MIN_VALUE)
            || (anchor == EDGE_Y && x == Integer.MIN_VALUE)) {
            return INVALID_POSITION;
        }

        int cellCount = anchor == TILE ? 1 : 2;
        boolean hasLand = false;

        for (int side = 0; side < cellCount; side++) {
            int tx = anchor == EDGE_Y ? x - side : x;
            int ty = anchor == EDGE_X ? y - side : y;

            if (anchor != TILE
                && placements.get(new PlacementKey(tx, ty, TILE)) != null) {
                return OCCUPIED;
            }

            Chunk chunk = chunks.atTile(tx, ty);

            if (chunk == null
                || chunk.getChunkX() != Chunk.chunkCoordinate(tx)
                || chunk.getChunkY() != Chunk.chunkCoordinate(ty)) {
                return CHUNK_UNAVAILABLE;
            }

            int localX = Chunk.localCoordinate(tx);
            int localY = Chunk.localCoordinate(ty);

            TileType terrain = chunk.getTile(localX, localY);

            if (terrain.isWalkable()) {
                hasLand = true;
            } else if (terrain != TileType.WATER || anchor == TILE) {
                return INVALID_TERRAIN;
            }

            if (chunk.getResource(localX, localY) != null) {
                return RESOURCE_OCCUPIED;
            }
        }

        if (!hasLand) {
            return INVALID_TERRAIN;
        }

        return anchor == TILE
            ? checkBorders(x, y)
            : VALID;
    }
    private PlacementResult checkBorders(int x, int y) {
        if (x == Integer.MAX_VALUE || y == Integer.MAX_VALUE) {
            return INVALID_POSITION;
        }

        boolean occupied =
            placements.get(new PlacementKey(x, y, EDGE_X)) != null
                || placements.get(new PlacementKey(x, y + 1, EDGE_X)) != null
                || placements.get(new PlacementKey(x, y, EDGE_Y)) != null
                || placements.get(new PlacementKey(x + 1, y, EDGE_Y)) != null;

        return occupied ? OCCUPIED : VALID;
    }
}
