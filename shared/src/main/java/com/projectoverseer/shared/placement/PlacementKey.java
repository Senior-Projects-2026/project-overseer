package com.projectoverseer.shared.placement;

import java.util.Objects;

import static com.projectoverseer.shared.world.ResourceGatheringRules.TILE_SIZE;

public record PlacementKey(
    int tileX,
    int tileY,
    PlacementAnchor anchor
) {

    private static final int HALF_THICKNESS = 3;

    public PlacementKey {
        Objects.requireNonNull(anchor, "anchor");
    }

    public static PlacementKey snap(
        double worldX,
        double worldY,
        PlacementAnchor anchor
    ) {
        return new PlacementKey(
            gridCoordinate(
                worldX,
                anchor == PlacementAnchor.EDGE_Y
            ),
            gridCoordinate(
                worldY,
                anchor == PlacementAnchor.EDGE_X
            ),
            anchor
        );
    }

    private static int gridCoordinate(
        double position,
        boolean nearest
    ) {
        double value = Math.floor(
            position / TILE_SIZE + (nearest ? 0.5 : 0.0)
        );

        if (!Double.isFinite(value)
            || value < Integer.MIN_VALUE
            || value > Integer.MAX_VALUE) {

            throw new IllegalArgumentException(
                "Invalid world coordinate: " + position
            );
        }

        return (int) value;
    }

    public static PlacementKey between(
        int x,
        int y,
        int nextX,
        int nextY
    ) {
        long dx = Math.abs((long) nextX - x);
        long dy = Math.abs((long) nextY - y);

        if (dx + dy != 1) {
            throw new IllegalArgumentException(
                "Tiles must share an edge"
            );
        }

        return dx == 1
            ? new PlacementKey(
            Math.max(x, nextX),
            y,
            PlacementAnchor.EDGE_Y
        )
            : new PlacementKey(
            x,
            Math.max(y, nextY),
            PlacementAnchor.EDGE_X
        );
    }

    public Bounds bounds() {
        double x = (double) tileX * TILE_SIZE;
        double y = (double) tileY * TILE_SIZE;

        int thickness = 2 * HALF_THICKNESS;
        int length = TILE_SIZE + thickness;

        return switch (anchor) {
            case TILE -> new Bounds(
                x,
                y,
                TILE_SIZE,
                TILE_SIZE
            );

            case EDGE_X -> new Bounds(
                x - HALF_THICKNESS,
                y - HALF_THICKNESS,
                length,
                thickness
            );

            case EDGE_Y -> new Bounds(
                x - HALF_THICKNESS,
                y - HALF_THICKNESS,
                thickness,
                length
            );
        };
    }

    public record Bounds(
        double x,
        double y,
        double width,
        double height
    ) {

        public boolean overlaps(Bounds other) {
            return x < other.x + other.width
                && x + width > other.x
                && y < other.y + other.height
                && y + height > other.y;
        }
    }
}
