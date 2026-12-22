package com.projectoverseer.server.gathering;

import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class RockDropsTest {

    @Test
    public void pickaxeAwardsCoalOnlyBelowThirtyPercent() {
        Inventory inventory = new Inventory();

        inventory.setSlot(2, new ItemStack("pickaxe", 1));

        assertTrue(
            RockDrops.tryCollect(inventory, 2, () -> 0.299999)
        );

        assertEquals(1, inventory.countItem("coal"));

        assertTrue(
            RockDrops.tryCollect(inventory, 2, () -> 0.30)
        );

        assertEquals(1, inventory.countItem("coal"));
        assertEquals(2, inventory.countItem("stone"));
        assertEquals(1, inventory.countItem("pickaxe"));
    }

    @Test
    public void carryingAPickaxeIsNotEnough() {
        Inventory inventory = new Inventory();

        inventory.setSlot(1, new ItemStack("axe", 1));
        inventory.setSlot(2, new ItemStack("pickaxe", 1));

        assertTrue(
            RockDrops.tryCollect(inventory, 0, () -> 0.0)
        );

        assertTrue(
            RockDrops.tryCollect(inventory, 1, () -> 0.0)
        );

        assertEquals(2, inventory.countItem("stone"));
        assertEquals(0, inventory.countItem("coal"));
    }

    @Test
    public void backpackSlotCannotAwardResources() {
        Inventory inventory = new Inventory();

        int slot = Inventory.HOTBAR_SIZE;

        inventory.setSlot(
            slot,
            new ItemStack("pickaxe", 1)
        );

        int revision = inventory.getRevision();

        assertFalse(
            RockDrops.tryCollect(inventory, slot, () -> 0.0)
        );

        assertEquals(revision, inventory.getRevision());
    }

    @Test
    public void stoneTakesPriorityAndCoalCanMergeIntoExistingStack() {
        Inventory inventory = new Inventory();

        inventory.setSlot(0, new ItemStack("pickaxe", 1));

        for (int i = 1; i < Inventory.SLOT_COUNT - 1; i++) {
            inventory.setSlot(i, new ItemStack("axe", 1));
        }

        assertTrue(
            RockDrops.tryCollect(inventory, 0, () -> 0.0)
        );

        assertEquals(1, inventory.countItem("stone"));
        assertEquals(0, inventory.countItem("coal"));

        inventory.setSlot(1, new ItemStack("coal", 63));

        assertTrue(
            RockDrops.tryCollect(inventory, 0, () -> 0.0)
        );

        assertEquals(2, inventory.countItem("stone"));
        assertEquals(64, inventory.countItem("coal"));
    }

    @Test
    public void noStoneSpaceRejectsTheEntireDrop() {
        Inventory inventory = new Inventory();

        inventory.setSlot(0, new ItemStack("pickaxe", 1));
        inventory.setSlot(1, new ItemStack("coal", 1));

        for (int i = 2; i < Inventory.SLOT_COUNT; i++) {
            inventory.setSlot(i, new ItemStack("axe", 1));
        }

        int revision = inventory.getRevision();

        assertFalse(
            RockDrops.tryCollect(inventory, 0, () -> 0.0)
        );

        assertEquals(revision, inventory.getRevision());
        assertEquals(1, inventory.countItem("coal"));
    }
}
