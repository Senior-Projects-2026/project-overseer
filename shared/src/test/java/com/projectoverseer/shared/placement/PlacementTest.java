package com.projectoverseer.shared.placement;

import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject.State;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import org.junit.Test;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static org.junit.Assert.*;

public class PlacementTest {

    @Test
    public void rotationAndAllowedItemsMatchTheirFootprints() {
        assertEquals(EDGE_Y, EDGE_X.rotated());
        assertEquals(EDGE_X, EDGE_Y.rotated());
        assertEquals(TILE, TILE.rotated());

        for (ItemType type : ItemType.values()) {
            boolean edge = type == WOODEN_FENCE
                || type == FENCE_GATE
                || type == STONE_WALL;

            boolean tile = type == CAMPFIRE
                || type == TORCH
                || type == FURNACE;

            assertEquals(edge, EDGE_X.accepts(type));
            assertEquals(edge, EDGE_Y.accepts(type));
            assertEquals(tile, TILE.accepts(type));
        }
    }

    @Test
    public void snappingWorksAcrossNegativeCoordinatesAndChunkBoundaries() {
        assertEquals(
            new PlacementKey(-1, -1, TILE),
            PlacementKey.snap(-1, -1, TILE)
        );

        assertEquals(
            new PlacementKey(-1, 0, EDGE_X),
            PlacementKey.snap(-1, -1, EDGE_X)
        );

        assertEquals(
            new PlacementKey(0, -1, EDGE_Y),
            PlacementKey.snap(-1, -1, EDGE_Y)
        );

        assertEquals(
            PlacementKey.snap(511, 10, EDGE_Y),
            PlacementKey.snap(513, 10, EDGE_Y)
        );

        assertEquals(
            new PlacementKey(16, 0, EDGE_Y),
            PlacementKey.between(15, 0, 16, 0)
        );

        assertEquals(
            PlacementKey.between(15, 0, 16, 0),
            PlacementKey.between(16, 0, 15, 0)
        );
    }

    @Test
    public void allFourCornersMeetAtTheSamePost() {
        for (int x : new int[]{-1, 0}) {
            for (int y : new int[]{-1, 0}) {
                Bounds horizontal = new PlacementKey(
                    x, 0, EDGE_X
                ).bounds();

                Bounds vertical = new PlacementKey(
                    0, y, EDGE_Y
                ).bounds();

                assertTrue(horizontal.overlaps(vertical));
            }
        }
    }

    @Test
    public void differentEdgesCanShareACornerButNotTheSamePosition() {
        PlacementMap map = new PlacementMap();

        PlacementKey x = new PlacementKey(2, 3, EDGE_X);
        PlacementKey y = new PlacementKey(2, 3, EDGE_Y);

        assertTrue(
            map.tryAdd(PlacedObject.create(1, WOODEN_FENCE, x))
        );

        assertTrue(
            map.tryAdd(PlacedObject.create(2, WOODEN_FENCE, y))
        );

        assertFalse(
            map.tryAdd(PlacedObject.create(3, STONE_WALL, x))
        );

        assertFalse(map.blocksTile(2, 3));

        assertTrue(map.blocksEdge(2, 2, 2, 3));
        assertTrue(map.blocksEdge(1, 3, 2, 3));
    }

    @Test
    public void openGateReleasesThePassageButKeepsItsEdge() {
        PlacementMap map = new PlacementMap();

        PlacementKey key = PlacementKey.between(
            -1, 0, 0, 0
        );

        PlacedObject gate = PlacedObject.create(
            1, FENCE_GATE, key
        );

        assertTrue(map.tryAdd(gate));

        assertTrue(map.blocksEdge(-1, 0, 0, 0));
        assertTrue(map.blocksEdge(0, 0, -1, 0));

        assertTrue(map.trySetState(gate, State.OPEN));

        assertFalse(map.blocksEdge(-1, 0, 0, 0));
        assertFalse(map.blocksEdge(0, 0, -1, 0));

        assertFalse(
            map.tryAdd(PlacedObject.create(2, WOODEN_FENCE, key))
        );

        assertTrue(
            map.trySetState(map.get(key), State.CLOSED)
        );

        assertTrue(map.blocksEdge(-1, 0, 0, 0));
    }

    @Test
    public void staleRemovalCannotDestroyAReplacement() {
        PlacementMap map = new PlacementMap();

        PlacementKey key = new PlacementKey(
            0, 0, EDGE_X
        );

        PlacedObject first = PlacedObject.create(
            1, FENCE_GATE, key
        );

        PlacedObject second = PlacedObject.create(
            2, FENCE_GATE, key
        );

        assertTrue(map.tryAdd(first));
        assertTrue(map.remove(first));
        assertTrue(map.tryAdd(second));

        assertFalse(map.remove(first));
        assertFalse(map.trySetState(first, State.OPEN));

        assertEquals(second, map.get(key));
    }

    @Test
    public void torchAllowsMovementAndExtinguishedCampfireStillBlocks() {
        PlacementMap map = new PlacementMap();

        PlacementKey tile = new PlacementKey(
            3, 4, TILE
        );

        PlacedObject torch = PlacedObject.create(
            1, TORCH, tile
        );

        assertTrue(map.tryAdd(torch));
        assertFalse(map.blocksTile(3, 4));
        assertFalse(map.trySetState(torch, State.OPEN));
        assertTrue(map.remove(torch));

        PlacedObject fire = PlacedObject.create(
            2, CAMPFIRE, tile
        );

        assertTrue(map.tryAdd(fire));

        assertTrue(
            map.trySetState(fire, State.EXTINGUISHED)
        );

        assertTrue(map.blocksTile(3, 4));
    }

    @Test
    public void invalidCoordinatesAndPlacementsAreRejected() {
        PlacementKey tile = new PlacementKey(
            0, 0, TILE
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PlacementKey.snap(Double.NaN, 0, TILE)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PlacementKey.between(0, 0, 1, 1)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PlacedObject.create(1, WOOD, tile)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PlacedObject.create(1, FENCE_GATE, tile)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new PlacedObject(1, TORCH, tile, State.OPEN)
        );
    }
    @Test
    public void valuesAreReadOnlyAndReflectLiveChanges() {
        PlacementMap map = new PlacementMap();

        var values = map.values();
        var key = new PlacementKey(0, 0, EDGE_Y);
        var gate = PlacedObject.create(1, FENCE_GATE, key);

        assertTrue(map.tryAdd(gate));
        assertTrue(values.contains(gate));

        assertThrows(
            UnsupportedOperationException.class,
            values::clear
        );

        assertTrue(map.trySetState(gate, State.OPEN));

        assertEquals(
            State.OPEN,
            values.iterator().next().state()
        );

        assertTrue(map.remove(map.get(key)));
        assertTrue(values.isEmpty());
    }
}
