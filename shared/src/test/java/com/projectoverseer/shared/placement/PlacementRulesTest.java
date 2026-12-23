package com.projectoverseer.shared.placement;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.TileType;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static com.projectoverseer.shared.placement.PlacementResult.*;
import static org.junit.Assert.*;

public class PlacementRulesTest {

    private static final PlacementKey TILE_KEY =
        new PlacementKey(1, 1, TILE);

    private static final PlacementKey FENCE_KEY =
        new PlacementKey(1, 1, EDGE_X);

    private final Inventory inventory = new Inventory();
    private final PlacementMap map = new PlacementMap();

    private final Chunk home = new Chunk(
        0,
        0,
        TileType.GRASS
    );

    private final List<Bounds> players = new ArrayList<>();
    private final List<Bounds> mobs = new ArrayList<>();

    private final PlacementActors actors = new PlacementActors(
        0,
        0,
        players,
        mobs
    );

    private final PlacementRules rules = new PlacementRules(
        map,
        (x, y) -> home
    );

    private PlacementResult check(ItemType type, PlacementKey key) {
        inventory.setSlot(0, new ItemStack(type.itemId(), 1));

        return rules.validate(
            actors,
            inventory,
            0,
            type,
            key
        );
    }

    @Test
    public void previewReadsTheRequestedSlotWithoutChangingState() {
        ItemStack stack = new ItemStack(WOODEN_FENCE.itemId(), 3);

        inventory.setSlot(8, stack);

        int revision = inventory.getRevision();

        assertEquals(
            VALID,
            rules.validate(
                actors, inventory, 8, WOODEN_FENCE, FENCE_KEY
            )
        );

        assertEquals(
            ITEM_MISMATCH,
            rules.validate(
                actors, inventory, 8, FENCE_GATE, FENCE_KEY
            )
        );

        assertEquals(0, inventory.getSelectedSlot());
        assertSame(stack, inventory.getSlot(8));
        assertEquals(revision, inventory.getRevision());
        assertTrue(map.snapshot().isEmpty());
    }

    @Test
    public void backpackEmptySlotAndInvalidIndicesAreRejected() {
        inventory.setSlot(
            Inventory.HOTBAR_SIZE,
            new ItemStack(FURNACE.itemId(), 1)
        );

        for (int slot : new int[]{
            -1,
            Inventory.HOTBAR_SIZE,
            Inventory.SLOT_COUNT
        }) {
            assertEquals(
                INVALID_SLOT,
                rules.validate(
                    actors, inventory, slot, FURNACE, TILE_KEY
                )
            );
        }

        assertEquals(
            MISSING_ITEM,
            rules.validate(
                actors, inventory, 0, FURNACE, TILE_KEY
            )
        );
    }

    @Test
    public void onlyStructuresWithTheRightOrientationAreAllowed() {
        assertEquals(NOT_PLACEABLE, check(LIGHTER, TILE_KEY));

        assertEquals(INVALID_ANCHOR, check(FENCE_GATE, TILE_KEY));
        assertEquals(INVALID_ANCHOR, check(FURNACE, FENCE_KEY));

        assertEquals(VALID, check(CAMPFIRE, TILE_KEY));
        assertEquals(VALID, check(STONE_WALL, FENCE_KEY));
    }

    @Test
    public void invalidAndDistantTargetsDoNotTriggerChunkLoading() {
        PlacementRules unloaded = new PlacementRules(map, (x, y) -> {
            throw new AssertionError("Unexpected chunk lookup");
        });

        inventory.setSlot(0, new ItemStack(TORCH.itemId(), 1));

        PlacementActors invalid = new PlacementActors(
            Double.NaN,
            0,
            players,
            mobs
        );

        PlacementKey far = new PlacementKey(
            Integer.MAX_VALUE,
            0,
            TILE
        );

        assertEquals(
            INVALID_POSITION,
            unloaded.validate(
                invalid, inventory, 0, TORCH, TILE_KEY
            )
        );

        assertEquals(
            INVALID_POSITION,
            unloaded.validate(
                actors, inventory, 0, TORCH, null
            )
        );

        assertEquals(
            OUT_OF_RANGE,
            unloaded.validate(
                actors, inventory, 0, TORCH, far
            )
        );
    }

    @Test
    public void rangeIncludesTheLimitAndUsesEuclideanDistance() {
        assertEquals(
            VALID,
            check(FURNACE, new PlacementKey(2, 0, TILE))
        );

        assertEquals(
            OUT_OF_RANGE,
            check(FURNACE, new PlacementKey(2, 1, TILE))
        );
    }

    @Test
    public void terrainAndResourcesHaveDifferentRejectionReasons() {
        home.setTile(1, 1, TileType.WATER);

        assertEquals(
            INVALID_TERRAIN,
            check(TORCH, TILE_KEY)
        );

        home.setTile(1, 1, TileType.DIRT);

        for (ResourceType type : ResourceType.values()) {
            home.setResource(1, 1, type);

            assertEquals(
                RESOURCE_OCCUPIED,
                check(FURNACE, TILE_KEY)
            );
        }

        home.setResource(1, 1, ResourceType.BERRY_BUSH, 0);

        assertEquals(
            RESOURCE_OCCUPIED,
            check(TORCH, TILE_KEY)
        );

        home.removeResource(1, 1);

        assertEquals(VALID, check(TORCH, TILE_KEY));
    }

    @Test
    public void verticalGateChecksTheChunkWestOfZero() {
        Chunk west = new Chunk(-1, 0, TileType.GRASS);

        PlacementRules seam = new PlacementRules(
            map,
            (x, y) -> x < 0 ? west : home
        );

        PlacementKey gate = new PlacementKey(0, 1, EDGE_Y);

        inventory.setSlot(
            0,
            new ItemStack(FENCE_GATE.itemId(), 1)
        );

        assertEquals(
            CHUNK_UNAVAILABLE,
            rules.validate(
                actors, inventory, 0, FENCE_GATE, gate
            )
        );

        assertEquals(
            VALID,
            seam.validate(
                actors, inventory, 0, FENCE_GATE, gate
            )
        );

        west.setResource(15, 1, ResourceType.TREE);

        assertEquals(
            RESOURCE_OCCUPIED,
            seam.validate(
                actors, inventory, 0, FENCE_GATE, gate
            )
        );
    }

    @Test
    public void horizontalFenceRequiresBothChunksAndAtLeastOneLandTile() {
        Chunk south = new Chunk(0, -1, TileType.WATER);

        PlacementRules seam = new PlacementRules(
            map,
            (x, y) -> y < 0 ? south : home
        );

        PlacementRules missing = new PlacementRules(
            map,
            (x, y) -> y < 0 ? null : home
        );

        PlacementKey edge = new PlacementKey(1, 0, EDGE_X);

        inventory.setSlot(
            0,
            new ItemStack(WOODEN_FENCE.itemId(), 1)
        );

        assertEquals(
            CHUNK_UNAVAILABLE,
            missing.validate(
                actors, inventory, 0, WOODEN_FENCE, edge
            )
        );

        assertEquals(
            VALID,
            seam.validate(
                actors, inventory, 0, WOODEN_FENCE, edge
            )
        );

        home.setTile(1, 0, TileType.WATER);

        assertEquals(
            INVALID_TERRAIN,
            seam.validate(
                actors, inventory, 0, WOODEN_FENCE, edge
            )
        );

        south.setTile(1, 15, TileType.GRASS);

        assertEquals(
            VALID,
            seam.validate(
                actors, inventory, 0, WOODEN_FENCE, edge
            )
        );
    }

    @Test
    public void cornersAreAllowedButAnOpenGateStillOwnsItsEdge() {
        PlacedObject gate = PlacedObject.create(
            1,
            FENCE_GATE,
            FENCE_KEY
        );

        assertTrue(map.tryAdd(gate));

        assertEquals(
            VALID,
            check(
                WOODEN_FENCE,
                new PlacementKey(1, 1, EDGE_Y)
            )
        );

        assertEquals(
            VALID,
            check(
                STONE_WALL,
                new PlacementKey(0, 1, EDGE_X)
            )
        );

        assertTrue(
            map.trySetState(gate, PlacedObject.State.OPEN)
        );

        assertEquals(
            OCCUPIED,
            check(WOODEN_FENCE, FENCE_KEY)
        );
    }

    @Test
    public void tileAndBorderConflictInEitherPlacementOrder() {
        for (PlacementKey edge : List.of(
            FENCE_KEY,
            new PlacementKey(1, 2, EDGE_X),
            new PlacementKey(1, 1, EDGE_Y),
            new PlacementKey(2, 1, EDGE_Y)
        )) {
            PlacedObject fence = PlacedObject.create(
                1,
                WOODEN_FENCE,
                edge
            );

            PlacedObject torch = PlacedObject.create(
                2,
                TORCH,
                TILE_KEY
            );

            assertTrue(map.tryAdd(fence));

            assertEquals(
                OCCUPIED,
                check(TORCH, TILE_KEY)
            );

            assertTrue(map.remove(fence));
            assertTrue(map.tryAdd(torch));

            assertEquals(
                OCCUPIED,
                check(FURNACE, TILE_KEY)
            );

            assertEquals(
                OCCUPIED,
                check(WOODEN_FENCE, edge)
            );

            assertTrue(map.remove(torch));
        }
    }

    @Test
    public void playerFeetBlockPlacementButTheUpperSpriteDoesNot() {
        assertEquals(
            PLAYER_BLOCKING,
            check(
                FURNACE,
                new PlacementKey(0, 0, TILE)
            )
        );

        players.add(PlacementActors.playerFeet(32, 24));

        assertEquals(
            VALID,
            check(FURNACE, TILE_KEY)
        );

        players.add(PlacementActors.playerFeet(32, 28));

        assertEquals(
            PLAYER_BLOCKING,
            check(FURNACE, TILE_KEY)
        );
    }

    @Test
    public void touchingAMobIsAllowedButOnePixelOfOverlapIsRejected() {
        mobs.add(PlacementActors.mobBounds(48, 47));

        assertEquals(
            VALID,
            check(FENCE_GATE, FENCE_KEY)
        );

        mobs.add(PlacementActors.mobBounds(48, 46));

        assertEquals(
            MOB_BLOCKING,
            check(FENCE_GATE, FENCE_KEY)
        );
    }
}
