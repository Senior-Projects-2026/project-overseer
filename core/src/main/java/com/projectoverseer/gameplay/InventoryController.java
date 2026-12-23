package com.projectoverseer.gameplay;

import com.projectoverseer.shared.Network.InventorySync;
import com.projectoverseer.shared.Network.MoveItemRequest;

import java.util.function.Consumer;

public final class InventoryController {

    private final Inventory inventory;
    private final Consumer<MoveItemRequest> sendMove;

    private Integer serverRevision;
    private int sourceSlot = -1;

    public InventoryController(
        Inventory inventory,
        Consumer<MoveItemRequest> sendMove
    ) {
        this.inventory = inventory;
        this.sendMove = sendMove;
    }

    public void reset() {
        serverRevision = null;
        cancelMove();

        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            inventory.clearSlot(i);
        }
    }

    public boolean beginMove(int slot) {
        cancelMove();

        if (serverRevision == null
            || !Inventory.isValidSlot(slot)
            || inventory.getSlot(slot) == null) {

            return false;
        }

        sourceSlot = slot;
        return true;
    }

    public void cancelMove() {
        sourceSlot = -1;
    }

    public void finishMove(int toSlot) {
        int fromSlot = sourceSlot;
        cancelMove();

        if (serverRevision == null
            || fromSlot == -1
            || !Inventory.isValidSlot(toSlot)
            || fromSlot == toSlot) {

            return;
        }

        sendMove.accept(
            new MoveItemRequest(
                fromSlot,
                toSlot,
                serverRevision
            )
        );
    }

    public boolean apply(InventorySync sync) {
        if (serverRevision != null && sync.revision < serverRevision) {
            return false;
        }

        ItemStack[] slots = decode(sync);

        if (slots == null) {
            return false;
        }

        if (serverRevision == null || sync.revision != serverRevision) {
            cancelMove();
        }

        for (int i = 0; i < slots.length; i++) {
            inventory.setSlot(i, slots[i]);
        }

        serverRevision = sync.revision;
        return true;
    }

    private static ItemStack[] decode(InventorySync sync) {
        if (sync.itemIds == null
            || sync.quantities == null
            || sync.itemIds.length != Inventory.SLOT_COUNT
            || sync.quantities.length != Inventory.SLOT_COUNT) {

            return null;
        }

        ItemStack[] slots = new ItemStack[Inventory.SLOT_COUNT];

        try {
            for (int i = 0; i < slots.length; i++) {
                String itemId = sync.itemIds[i];
                int quantity = sync.quantities[i];

                if (itemId != null) {
                    slots[i] = new ItemStack(itemId, quantity);
                } else if (quantity != 0) {
                    return null;
                }
            }
        } catch (IllegalArgumentException e) {
            return null;
        }

        return slots;
    }
}
