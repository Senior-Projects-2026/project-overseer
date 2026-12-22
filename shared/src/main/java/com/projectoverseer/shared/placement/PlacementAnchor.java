package com.projectoverseer.shared.placement;

import com.projectoverseer.shared.items.ItemType;

public enum PlacementAnchor {
    TILE,
    EDGE_X,
    EDGE_Y;

    public PlacementAnchor rotated() {
        return switch (this) {
            case TILE -> TILE;
            case EDGE_X -> EDGE_Y;
            case EDGE_Y -> EDGE_X;
        };
    }

    public boolean accepts(ItemType type) {
        if (type == null
            || type.category() != ItemType.Category.STRUCTURE) {

            return false;
        }

        return switch (type) {
            case WOODEN_FENCE, STONE_WALL, FENCE_GATE -> this != TILE;
            default -> this == TILE;
        };
    }
}
