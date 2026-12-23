package com.projectoverseer.shared.placement;

public enum PlacementResult {
    VALID,
    INVALID_POSITION,
    INVALID_SLOT,
    MISSING_ITEM,
    NOT_PLACEABLE,
    ITEM_MISMATCH,
    INVALID_ANCHOR,
    OUT_OF_RANGE,
    CHUNK_UNAVAILABLE,
    INVALID_TERRAIN,
    RESOURCE_OCCUPIED,
    OCCUPIED,
    PLAYER_BLOCKING,
    MOB_BLOCKING,
    STALE_OBJECT,
    INVALID_INTERACTION,
    INVENTORY_FULL,
    BAD_WEATHER,
    ALREADY_LIT;

    public boolean isValid() {
        return this == VALID;
    }
}
