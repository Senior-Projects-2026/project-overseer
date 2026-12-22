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
        if (type == ItemType.CAMPFIRE
            && weather.get().extinguishesCampfires()) {

            return new PlacedObject(
                id,
                type,
                key,
                PlacedObject.State.EXTINGUISHED
            );
        }

        return PlacedObject.create(id, type, key);
    }
}
