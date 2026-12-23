package com.projectoverseer.gameplay;

import com.projectoverseer.shared.Network.InventorySync;
import com.projectoverseer.shared.Network.MoveItemRequest;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class InventoryControllerTest {

    private final Inventory inventory = new Inventory();

    private final List<MoveItemRequest> sent = new ArrayList<>();

    private final InventoryController controller =
        new InventoryController(inventory, sent::add);

    private static InventorySync snapshot(int revision) {
        InventorySync sync = new InventorySync();

        sync.revision = revision;
        sync.itemIds = new String[Inventory.SLOT_COUNT];
        sync.quantities = new int[Inventory.SLOT_COUNT];

        sync.itemIds[0] = "wood";
        sync.quantities[0] = 4;

        return sync;
    }

    @Test
    public void sendsServerRevisionAndWaitsForConfirmation() {
        assertTrue(controller.apply(snapshot(42)));
        assertTrue(controller.beginMove(0));

        controller.finishMove(9);
        controller.finishMove(9);

        assertEquals(1, sent.size());

        MoveItemRequest request = sent.get(0);

        assertEquals(0, request.fromSlot);
        assertEquals(9, request.toSlot);
        assertEquals(42, request.expectedRevision);

        assertEquals(
            new ItemStack("wood", 4),
            inventory.getSlot(0)
        );

        assertNull(inventory.getSlot(9));

        InventorySync confirmed = snapshot(44);

        confirmed.itemIds[0] = null;
        confirmed.quantities[0] = 0;
        confirmed.itemIds[9] = "wood";
        confirmed.quantities[9] = 4;

        assertTrue(controller.apply(confirmed));

        assertNull(inventory.getSlot(0));

        assertEquals(
            new ItemStack("wood", 4),
            inventory.getSlot(9)
        );
    }

    @Test
    public void newerSnapshotCancelsMoveAndOlderSnapshotIsIgnored() {
        controller.apply(snapshot(5));

        assertTrue(controller.beginMove(0));

        InventorySync newer = snapshot(6);
        newer.itemIds[0] = "stone";

        assertTrue(controller.apply(newer));

        controller.finishMove(9);

        assertTrue(sent.isEmpty());

        assertFalse(controller.apply(snapshot(5)));

        assertEquals(
            new ItemStack("stone", 4),
            inventory.getSlot(0)
        );
    }

    @Test
    public void malformedSnapshotChangesNeitherSlotsNorServerRevision() {
        controller.apply(snapshot(7));

        InventorySync broken = snapshot(8);

        broken.quantities[0] = 1;
        broken.quantities[Inventory.SLOT_COUNT - 1] = 3;

        assertFalse(controller.apply(broken));

        assertEquals(
            new ItemStack("wood", 4),
            inventory.getSlot(0)
        );

        assertTrue(controller.beginMove(0));

        controller.finishMove(9);

        assertEquals(7, sent.get(0).expectedRevision);
    }

    @Test
    public void resetAcceptsRevisionZeroAndDropsPendingMove() {
        controller.apply(snapshot(50));

        controller.beginMove(0);
        controller.reset();

        assertNull(inventory.getSlot(0));

        assertTrue(controller.apply(snapshot(0)));

        controller.finishMove(9);

        assertTrue(sent.isEmpty());
    }

    @Test
    public void invalidOrCancelledMovesSendNothing() {
        controller.apply(snapshot(1));

        assertFalse(controller.beginMove(-1));
        assertFalse(controller.beginMove(9));

        for (int target : new int[]{-1, 0, Inventory.SLOT_COUNT}) {
            assertTrue(controller.beginMove(0));
            controller.finishMove(target);
        }

        controller.beginMove(0);
        controller.cancelMove();
        controller.finishMove(9);

        assertTrue(sent.isEmpty());
    }
}
