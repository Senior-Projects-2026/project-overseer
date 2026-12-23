package com.projectoverseer.shared.placement;

import com.projectoverseer.shared.items.ItemType;

import java.util.Objects;

public record PlacedObject(long id, ItemType type, PlacementKey key, State state) {

    public enum State {
        NORMAL,
        CLOSED,
        OPEN,
        LIT,
        EXTINGUISHED,
        UNLIT;

        boolean supports(ItemType type) {
            return switch (type) {
                case FENCE_GATE -> this == CLOSED || this == OPEN;
                case CAMPFIRE -> this == LIT || this == EXTINGUISHED;
                case FURNACE -> this == LIT || this == UNLIT;
                case TORCH -> this == LIT;
                default -> this == NORMAL;
            };
        }
    }

    public PlacedObject {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(state, "state");

        if (id <= 0 || !key.anchor().accepts(type)) {
            throw new IllegalArgumentException(
                "Invalid placement: " + id + ", " + type + ", " + key
            );
        }

        if (!state.supports(type)) {
            throw new IllegalArgumentException(
                "Invalid state for " + type + ": " + state
            );
        }
    }

    public static PlacedObject create(
        long id,
        ItemType type,
        PlacementKey key
    ) {
        State initial = switch (type) {
            case FENCE_GATE -> State.CLOSED;
            case CAMPFIRE, TORCH -> State.LIT;
            case FURNACE -> State.UNLIT;
            default -> State.NORMAL;
        };

        return new PlacedObject(id, type, key, initial);
    }

    public boolean blocksMovement() {
        return type != ItemType.TORCH && state != State.OPEN;
    }
}
