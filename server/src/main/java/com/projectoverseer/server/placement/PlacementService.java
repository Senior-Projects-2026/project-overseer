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
import com.projectoverseer.shared.world.ResourceGatheringRules;
import com.projectoverseer.shared.world.ResourceType;

import com.projectoverseer.shared.placement.PlacementAnchor;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.WorldResource;

import static com.projectoverseer.shared.placement.PlacementProtocol.LightCampfireRequest.GENERATED;

import java.util.HashMap;
import java.util.Map;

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
    public record HitResult(
        PlacementResult status,
        boolean destroyed
    ) {
    }

    private final PlacementRules.ChunkLookup chunks;
    private final PlacementMap placements;
    private final PlacementRules rules;
    private final Supplier<WeatherType> weather;
    private final Map<Long, Integer> damageById = new HashMap<>();

    private long lastId;

    public PlacementService(
        PlacementMap placements,
        PlacementRules.ChunkLookup chunks,
        Supplier<WeatherType> weather
    ) {
        this.placements = placements;
        this.chunks = chunks;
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

    PlacedObject get(PlacementKey key) {
        return placements.get(key);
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

    public HitResult tryHit(
        PlacementActors actors,
        Inventory inventory,
        int selectedSlot,
        long objectId,
        PlacementKey key
    ) {
        if (key == null) {
            return new HitResult(INVALID_POSITION, false);
        }

        if (inventory == null || !Inventory.isHotbarSlot(selectedSlot)) {
            return new HitResult(INVALID_SLOT, false);
        }

        PlacedObject target = placements.get(key);

        if (target == null || target.id() != objectId) {
            return new HitResult(STALE_OBJECT, false);
        }

        if (!actors.withinReach(
            key.bounds(),
            ResourceGatheringRules.PUNCH_RANGE
        )) {
            return new HitResult(OUT_OF_RANGE, false);
        }

        ResourceType profile = switch (target.type()) {
            case WOODEN_FENCE, FENCE_GATE, TORCH -> ResourceType.TREE;
            case STONE_WALL, FURNACE -> ResourceType.ROCK;
            case CAMPFIRE -> ResourceType.CAMPFIRE;
            default -> null;
        };

        if (profile == null) {
            return new HitResult(INVALID_INTERACTION, false);
        }

        int damage = ResourceGatheringRules.hitDamage(
            profile,
            inventory,
            selectedSlot
        );

        int required = target.type() == ItemType.TORCH
            ? 1
            : ResourceGatheringRules.damageRequired(profile);

        int total = damageById.getOrDefault(objectId, 0) + damage;

        if (total < required) {
            damageById.put(objectId, total);
            return new HitResult(VALID, false);
        }

        return destroy(target, inventory);
    }

    public PlacementResult tryLightCampfire(
        PlacementActors actors,
        Inventory inventory,
        int slot,
        long objectId,
        PlacementKey key
    ) {
        if (key == null || key.anchor() != PlacementAnchor.TILE) {
            return INVALID_POSITION;
        }

        if (!Inventory.isHotbarSlot(slot)) {
            return INVALID_SLOT;
        }

        if (inventory == null) {
            return MISSING_ITEM;
        }

        if (!actors.withinReach(
            key.bounds(),
            PlacementRules.RANGE
        )) {
            return OUT_OF_RANGE;
        }

        if (weather.get().extinguishesCampfires()) {
            return BAD_WEATHER;
        }

        PlacedObject fire = placements.get(key);

        if (objectId == GENERATED && fire == null) {
            return lightGeneratedCampfire(inventory, slot, key);
        }

        if (fire == null || fire.id() != objectId) {
            return STALE_OBJECT;
        }

        if (fire.type() != ItemType.CAMPFIRE) {
            return INVALID_INTERACTION;
        }

        if (fire.state() == PlacedObject.State.LIT) {
            return ALREADY_LIT;
        }

        if (!placements.trySetState(
            fire,
            PlacedObject.State.LIT
        )) {
            return STALE_OBJECT;
        }

        if (!inventory.tryConsumeHotbarItem(
            slot,
            ItemType.LIGHTER.itemId()
        )) {
            placements.trySetState(
                placements.get(key),
                fire.state()
            );

            return ITEM_MISMATCH;
        }

        return VALID;
    }

    private PlacementResult lightGeneratedCampfire(
        Inventory inventory,
        int slot,
        PlacementKey key
    ) {
        Chunk chunk = chunks.atTile(
            key.tileX(),
            key.tileY()
        );

        if (chunk == null) {
            return CHUNK_UNAVAILABLE;
        }

        int x = Chunk.localCoordinate(key.tileX());
        int y = Chunk.localCoordinate(key.tileY());

        WorldResource fire = chunk.getResource(x, y);

        if (fire == null || fire.type() != ResourceType.CAMPFIRE) {
            return STALE_OBJECT;
        }

        if (fire.count() > 0) {
            return ALREADY_LIT;
        }

        if (!inventory.tryConsumeHotbarItem(
            slot,
            ItemType.LIGHTER.itemId()
        )) {
            return ITEM_MISMATCH;
        }

        chunk.setResource(
            x,
            y,
            ResourceType.CAMPFIRE,
            1
        );

        return VALID;
    }

    private HitResult destroy(
        PlacedObject target,
        Inventory inventory
    ) {
        if (!placements.remove(target)) {
            return new HitResult(STALE_OBJECT, false);
        }

        if (inventory.addItem(target.type().itemId(), 1) != 0) {
            placements.tryAdd(target);
            return new HitResult(INVENTORY_FULL, false);
        }

        damageById.remove(target.id());

        return new HitResult(VALID, true);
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
