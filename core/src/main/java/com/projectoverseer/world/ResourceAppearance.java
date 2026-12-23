package com.projectoverseer.world;

import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.world.WorldResource;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementAnchor;

/** Client-only sprite sizes and anchors; resource occupancy remains one tile. */
final class ResourceAppearance {
    private ResourceAppearance() {}

    record SpriteCrop(int x, int y, int width, int height) {}

    static final SpriteCrop WALL_X = new SpriteCrop(
        165, 512, 1712, 1024
    );

    static final SpriteCrop WALL_Y = new SpriteCrop(
        896, 0, 256, 2048
    );

    static int rockVariant(int tileX, int tileY) {
        long value = ((long) tileX << 32) | (tileY & 0xffffffffL);
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdL;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53L;
        value ^= value >>> 33;
        return (int) Math.floorMod(value, 3L);
    }

    static Placement placement(PlacedObject object) {
        Placement p = placement(object.type(), object.key());

        if (object.type() == ItemType.FENCE_GATE
            && object.state() == PlacedObject.State.OPEN
            && object.key().anchor() == PlacementAnchor.EDGE_Y) {

            return new Placement(
                p.x(),
                p.y(),
                p.width() * 2f,
                p.height(),
                p.groundY()
            );
        }

        return p;
    }

    static Placement placement(WorldResource resource) {
        int x = resource.tileX();
        int y = resource.tileY();

        return switch (resource.type()) {
            case TREE -> onTile(x, y, 64f, 80f, 4f);

            case BERRY_BUSH -> onTile(x, y, 32f, 32f, 4f);

            case CAMPFIRE -> campfire(x, y);

            case ROCK -> {
                float height = switch (rockVariant(x, y)) {
                    case 0 -> 26f;
                    case 1 -> 16f;
                    default -> 21f;
                };

                yield onTile(x, y, 32f, height, 4f);
            }
        };
    }

    static Placement placement(ItemType type, PlacementKey key) {
        if (!key.anchor().accepts(type)) {
            throw new IllegalArgumentException(
                "Invalid placement: " + type + " at " + key
            );
        }

        int x = key.tileX();
        int y = key.tileY();

        return switch (type) {
            case WOODEN_FENCE, FENCE_GATE -> onEdge(key, 18f);
            case STONE_WALL -> stoneWall(key);
            case FURNACE -> onTile(x, y, 28f, 40f, 16f);
            case TORCH -> onTile(x, y, 8f, 32f, 4f);
            case CAMPFIRE -> campfire(x, y);

            default -> throw new IllegalArgumentException(
                "Unsupported structure: " + type
            );
        };
    }

    private static Placement stoneWall(PlacementKey key) {
        float size = TileRenderer.TILE_SIZE;
        float x = key.tileX() * size;
        float y = key.tileY() * size;

        if (key.anchor() == PlacementAnchor.EDGE_Y) {
            float width = size * WALL_Y.width() / WALL_Y.height();

            return new Placement(
                x - width / 2f,
                y,
                width,
                size,
                y + size / 2f
            );
        }

        float height = size * WALL_X.height() / WALL_X.width();

        return new Placement(
            x,
            (float) key.bounds().y(),
            size,
            height,
            y
        );
    }

    private static Placement onEdge(
        PlacementKey key,
        float rise
    ) {
        PlacementKey.Bounds bounds = key.bounds();

        return new Placement(
            (float) bounds.x(),
            (float) bounds.y(),
            (float) bounds.width(),
            (float) bounds.height() + rise,
            (float) (bounds.y() + bounds.height() / 2)
        );
    }

    private static Placement campfire(int x, int y) {
        return onTile(x, y, 32f, 128f, 48f);
    }

    private static Placement onTile(
        int x,
        int y,
        float width,
        float height,
        float offsetY
    ) {
        float centerX = (x + 0.5f) * TileRenderer.TILE_SIZE;
        float groundY = (y + 0.5f) * TileRenderer.TILE_SIZE;

        return new Placement(
            centerX - width / 2f,
            groundY - offsetY,
            width,
            height,
            groundY
        );
    }

    record Placement(
        float x,
        float y,
        float width,
        float height,
        float groundY
    ) {
        boolean intersects(VisibleTileBounds view) {
            return x < view.right() && x + width > view.left()
                && y < view.top() && y + height > view.bottom();
        }
    }
}
