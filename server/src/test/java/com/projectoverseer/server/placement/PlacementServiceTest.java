package com.projectoverseer.server.placement;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.server.placement.PlacementService.Result;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.TileType;
import com.projectoverseer.shared.world.WeatherType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacedObject.State.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static com.projectoverseer.shared.placement.PlacementResult.*;
import static org.junit.jupiter.api.Assertions.*;

public class PlacementServiceTest {

    private static final PlacementKey EDGE =
        new PlacementKey(1, 1, EDGE_X);

    private static final PlacementKey CELL =
        new PlacementKey(1, 1, TILE);

    private final PlacementActors actors = new PlacementActors(
        0,
        0,
        List.of(),
        List.of()
    );

    private final PlacementMap map = new PlacementMap();
    private final Inventory inventory = new Inventory();

    private final Chunk chunk = new Chunk(
        0,
        0,
        TileType.GRASS
    );

    private WeatherType weather = WeatherType.CLEAR;

    private final PlacementService service = new PlacementService(
        map,
        (x, y) -> chunk,
        () -> weather
    );

    private Result place(ItemType type, PlacementKey key) {
        inventory.setSlot(
            0,
            new ItemStack(type.itemId(), 1)
        );

        return service.tryPlace(
            actors,
            inventory,
            0,
            type,
            key
        );
    }

    @Test
    public void consumesExactlyOneItemFromTheRequestedSlot() {
        inventory.setSlot(
            0,
            new ItemStack(WOODEN_FENCE.itemId(), 4)
        );

        inventory.setSlot(
            8,
            new ItemStack(WOODEN_FENCE.itemId(), 2)
        );

        inventory.setSlot(
            9,
            new ItemStack(WOOD.itemId(), 10)
        );

        int revision = inventory.getRevision();

        Result result = service.tryPlace(
            actors,
            inventory,
            8,
            WOODEN_FENCE,
            EDGE
        );

        assertEquals(VALID, result.status());
        assertSame(result.object(), map.get(EDGE));
        assertEquals(NORMAL, result.object().state());

        assertEquals(4, inventory.getSlot(0).quantity());
        assertEquals(1, inventory.getSlot(8).quantity());
        assertEquals(10, inventory.getSlot(9).quantity());

        assertEquals(
            revision + 1,
            inventory.getRevision()
        );
    }

    @Test
    public void placingTheLastGateClearsTheSlotAndClosesTheGate() {
        Result result = place(FENCE_GATE, EDGE);

        assertEquals(VALID, result.status());
        assertNull(inventory.getSlot(0));

        assertEquals(
            CLOSED,
            result.object().state()
        );

        assertTrue(map.blocksEdge(1, 0, 1, 1));
    }

    @Test
    public void onlyTheFirstPlayerPaysForAContestedEdge() {
        Inventory second = new Inventory();

        second.setSlot(
            0,
            new ItemStack(STONE_WALL.itemId(), 1)
        );

        int revision = second.getRevision();

        Result first = place(WOODEN_FENCE, EDGE);

        Result rejected = service.tryPlace(
            actors,
            second,
            0,
            STONE_WALL,
            EDGE
        );

        assertEquals(VALID, first.status());
        assertNull(inventory.getSlot(0));

        assertEquals(OCCUPIED, rejected.status());
        assertNull(rejected.object());

        assertSame(first.object(), map.get(EDGE));

        assertEquals(1, second.getSlot(0).quantity());
        assertEquals(revision, second.getRevision());
    }

    @Test
    public void rejectedPlacementLeavesInventoryAndMapUnchanged() {
        chunk.setTile(1, 1, TileType.WATER);

        ItemStack stack = new ItemStack(
            FURNACE.itemId(),
            1
        );

        inventory.setSlot(0, stack);

        int revision = inventory.getRevision();

        Result result = service.tryPlace(
            actors,
            inventory,
            0,
            FURNACE,
            CELL
        );

        assertEquals(INVALID_TERRAIN, result.status());
        assertNull(result.object());

        assertTrue(map.snapshot().isEmpty());

        assertSame(stack, inventory.getSlot(0));
        assertEquals(revision, inventory.getRevision());
    }

    @Test
    public void campfireUsesTheWeatherAtPlacementTime() {
        assertEquals(
            LIT,
            place(CAMPFIRE, CELL).object().state()
        );

        weather = WeatherType.RAIN;

        PlacementKey east = new PlacementKey(
            1,
            0,
            TILE
        );

        assertEquals(
            EXTINGUISHED,
            place(CAMPFIRE, east).object().state()
        );

        weather = WeatherType.SNOW;

        PlacementKey north = new PlacementKey(
            0,
            1,
            TILE
        );

        assertEquals(
            EXTINGUISHED,
            place(CAMPFIRE, north).object().state()
        );
    }

    @Test
    public void rebuildingNeverReusesThePreviousId() {
        PlacedObject first = place(
            TORCH,
            CELL
        ).object();

        assertTrue(map.remove(first));

        PlacedObject second = place(
            FURNACE,
            CELL
        ).object();

        assertTrue(second.id() > first.id());

        assertFalse(map.remove(first));

        assertSame(second, map.get(CELL));
    }

    @Test
    public void newIdsStartAboveExistingObjects() {
        PlacementMap loaded = new PlacementMap();

        loaded.tryAdd(
            PlacedObject.create(
                42,
                TORCH,
                new PlacementKey(5, 5, TILE)
            )
        );

        PlacementService restored = new PlacementService(
            loaded,
            (x, y) -> chunk,
            () -> weather
        );

        inventory.setSlot(
            0,
            new ItemStack(FURNACE.itemId(), 1)
        );

        Result result = restored.tryPlace(
            actors,
            inventory,
            0,
            FURNACE,
            CELL
        );

        assertEquals(43L, result.object().id());
    }

    @Test
    public void aChangedSlotRollsBackThePendingPlacement() {
        inventory.setSlot(
            0,
            new ItemStack(FURNACE.itemId(), 1)
        );

        ItemStack replacement = new ItemStack(
            TORCH.itemId(),
            3
        );

        PlacementService interrupted = new PlacementService(
            map,
            (x, y) -> {
                inventory.setSlot(0, replacement);
                return chunk;
            },
            () -> weather
        );

        Result result = interrupted.tryPlace(
            actors,
            inventory,
            0,
            FURNACE,
            CELL
        );

        assertEquals(ITEM_MISMATCH, result.status());
        assertNull(result.object());

        assertTrue(map.snapshot().isEmpty());

        assertSame(replacement, inventory.getSlot(0));
    }

    @Test
    public void aLateConflictKeepsTheOriginalObjectAndTheItem() {
        PlacedObject existing = PlacedObject.create(
            15,
            TORCH,
            CELL
        );

        inventory.setSlot(
            0,
            new ItemStack(FURNACE.itemId(), 1)
        );

        int revision = inventory.getRevision();

        PlacementService interrupted = new PlacementService(
            map,
            (x, y) -> {
                map.tryAdd(existing);
                return chunk;
            },
            () -> weather
        );

        Result result = interrupted.tryPlace(
            actors,
            inventory,
            0,
            FURNACE,
            CELL
        );

        assertEquals(OCCUPIED, result.status());

        assertSame(existing, map.get(CELL));

        assertEquals(revision, inventory.getRevision());
        assertEquals(1, inventory.getSlot(0).quantity());
    }
}
