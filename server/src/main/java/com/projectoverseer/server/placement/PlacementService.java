package com.projectoverseer.server.placement;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.placement.PlacementResult;
import com.projectoverseer.shared.placement.PlacementRules;
import com.projectoverseer.shared.world.WeatherType;
import java.util.List;

import java.util.function.Supplier;

import static com.projectoverseer.shared.placement.PlacementResult.*;

public final class PlacementService {

    public record Result(PlacementResult status, PlacedObject object) {
        public Result {
            if (status.isValid() != (object != null)) {
                throw new IllegalArgumentException("Invalid placement result");
            }
        }
    }

    private final PlacementMap placements;
    private final PlacementRules rules;
    private final Supplier<WeatherType> weather;

    private long lastId;

    public PlacementService(
        PlacementMap placements,
        PlacementRules.ChunkLookup chunks,
        Supplier<WeatherType> weather
    ) {
        this.placements = placements;
        this.rules = new PlacementRules(placements, chunks);
        this.weather = weather;

        this.lastId = placements.snapshot().stream()
            .mapToLong(PlacedObject::id)
            .max()
            .orElse(0L);
    }

    public List<PlacedObject> snapshot() {
        return placements.snapshot();
    }

    public Result tryInteract(
        PlacementActors actors,
        long objectId,
        PlacementKey key,
        PlacedObject.State expectedState
    ) {
        if (key == null) {
            return new Result(INVALID_POSITION, null);
        }

        PlacedObject current = placements.get(key);

        if (current == null
            || current.id() != objectId
            || current.state() != expectedState) {
            return new Result(STALE_OBJECT, null);
        }

        if (!actors.withinReach(key.bounds(), PlacementRules.RANGE)) {
            return new Result(OUT_OF_RANGE, null);
        }

        return switch (current.type()) {
            case FENCE_GATE -> toggleGate(actors, current);
            default -> new Result(INVALID_INTERACTION, null);
        };
    }

    private Result toggleGate(
        PlacementActors actors,
        PlacedObject gate
    ) {
        boolean closing = gate.state() == PlacedObject.State.OPEN;

        if (closing) {
            PlacementResult clearance =
                actors.checkClearance(gate.key().bounds());

            if (!clearance.isValid()) {
                return new Result(clearance, null);
            }
        }

        PlacedObject.State next = closing
            ? PlacedObject.State.CLOSED
            : PlacedObject.State.OPEN;

        if (!placements.trySetState(gate, next)) {
            return new Result(STALE_OBJECT, null);
        }

        return new Result(VALID, placements.get(gate.key()));
    }

    public Result tryPlace(
        PlacementActors actors,
        Inventory inventory,
        int selectedSlot,
        ItemType expected,
        PlacementKey key
    ) {
        PlacementResult status = rules.validate(
            actors,
            inventory,
            selectedSlot,
            expected,
            key
        );

        if (!status.isValid()) {
            return new Result(status, null);
        }

        long id = Math.incrementExact(lastId);

        PlacedObject object = createObject(
            id,
            expected,
            key
        );

        if (!placements.tryAdd(object)) {
            return new Result(OCCUPIED, null);
        }

        if (!inventory.tryConsumeHotbarItem(
            selectedSlot,
            expected.itemId()
        )) {
            placements.remove(object);

            return new Result(
                inventory.getSlot(selectedSlot) == null
                    ? MISSING_ITEM
                    : ITEM_MISMATCH,
                null
            );
        }

        lastId = id;

        return new Result(VALID, object);
    }

    private PlacedObject createObject(
        long id,
        ItemType type,
        PlacementKey key
    ) {
        return new PlacedObject(
            id,
            type,
            key,
            PlacedObject.initialState(type, weather.get())
        );
    }
}
