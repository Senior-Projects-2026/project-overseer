package com.projectoverseer.server.gathering;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.shared.items.ItemType;

import java.util.function.DoubleSupplier;

public final class RockDrops {

    private static final double COAL_CHANCE = 0.30;

    private RockDrops() {}

    public static boolean tryCollect(
        Inventory inventory,
        int slot,
        DoubleSupplier roll
    ) {
        if (!Inventory.isHotbarSlot(slot)) {
            return false;
        }

        ItemStack held = inventory.getSlot(slot);

        if (inventory.addItem(ItemType.STONE.itemId(), 1) != 0) {
            return false;
        }

        if (held != null
            && ItemType.PICKAXE.itemId().equals(held.itemId())
            && inventory.hasRoomFor(ItemType.COAL.itemId())
            && roll.getAsDouble() < COAL_CHANCE) {

            inventory.addItem(ItemType.COAL.itemId(), 1);
        }

        return true;
    }
}
