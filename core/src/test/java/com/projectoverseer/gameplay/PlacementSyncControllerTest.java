package com.projectoverseer.gameplay;

import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementMap;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectRemoved;
import com.projectoverseer.shared.placement.PlacementProtocol.PlacedObjectSync;
import org.junit.Test;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacedObject.State.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static org.junit.Assert.*;

public class PlacementSyncControllerTest {

    private static final PlacementKey EDGE =
        new PlacementKey(-16, 6, EDGE_Y);

    private static final PlacedObject GATE =
        PlacedObject.create(42, FENCE_GATE, EDGE);

    private final PlacementMap map = new PlacementMap();

    private final PlacementSyncController controller =
        new PlacementSyncController(map);

    private boolean sync(PlacedObject object) {
        return controller.apply(new PlacedObjectSync(object));
    }

    private boolean remove(PlacedObject object) {
        return controller.apply(new PlacedObjectRemoved(object));
    }

    @Test
    public void repeatedSnapshotCreatesOneGate() {
        assertTrue(sync(GATE));
        assertFalse(sync(GATE));
        assertEquals(1, map.snapshot().size());
        assertEquals(GATE, map.get(EDGE));
    }

    @Test
    public void gateOpensAndClosesWithoutLosingItsEdge() {
        PlacedObject open =
            new PlacedObject(42, FENCE_GATE, EDGE, OPEN);

        assertTrue(sync(GATE));
        assertTrue(map.blocksEdge(-17, 6, -16, 6));

        assertTrue(sync(open));
        assertFalse(map.blocksEdge(-16, 6, -17, 6));
        assertEquals(open, map.get(EDGE));

        assertTrue(sync(GATE));
        assertTrue(map.blocksEdge(-17, 6, -16, 6));
        assertEquals(1, map.snapshot().size());
    }

    @Test
    public void twoEdgesCanShareACornerEvenWithUnorderedSnapshotIds() {
        PlacementKey horizontal =
            new PlacementKey(-16, 6, EDGE_X);

        PlacedObject fence =
            PlacedObject.create(9, WOODEN_FENCE, horizontal);

        assertTrue(sync(GATE));
        assertTrue(sync(fence));
        assertTrue(remove(GATE));
        assertNull(map.get(EDGE));
        assertEquals(fence, map.get(horizontal));
    }

    @Test
    public void staleMessagesCannotOverwriteARebuiltFence() {
        PlacedObject fence =
            PlacedObject.create(43, WOODEN_FENCE, EDGE);

        assertTrue(sync(GATE));
        assertTrue(sync(fence));
        assertFalse(remove(GATE));
        assertFalse(sync(GATE));
        assertEquals(fence, map.get(EDGE));
    }

    @Test
    public void repeatedRemovalAndOldSyncCannotRestoreDestroyedObjects() {
        assertTrue(sync(GATE));
        assertTrue(remove(GATE));
        assertFalse(remove(GATE));
        assertFalse(sync(GATE));
        assertNull(map.get(EDGE));

        assertTrue(sync(
            PlacedObject.create(43, STONE_WALL, EDGE)
        ));
    }

    @Test
    public void removalBeforeFirstSyncKeepsHighestRemovedIdForThatKey() {
        assertFalse(remove(GATE));
        assertFalse(remove(
            PlacedObject.create(2, WOODEN_FENCE, EDGE)
        ));

        assertFalse(sync(GATE));
        assertTrue(map.snapshot().isEmpty());
    }

    @Test
    public void sameIdCannotChangeStructureType() {
        assertTrue(sync(GATE));

        assertFalse(sync(
            PlacedObject.create(42, WOODEN_FENCE, EDGE)
        ));

        assertEquals(GATE, map.get(EDGE));
    }

    @Test
    public void resetAcceptsLowerIdsFromANewServer() {
        PlacementKey tile = new PlacementKey(4, 5, TILE);

        assertTrue(sync(
            PlacedObject.create(10, TORCH, tile)
        ));

        assertTrue(sync(GATE));
        assertTrue(remove(GATE));

        controller.reset();

        assertTrue(map.snapshot().isEmpty());

        assertTrue(sync(
            PlacedObject.create(1, WOODEN_FENCE, EDGE)
        ));
    }
}
