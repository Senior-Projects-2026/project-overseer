package com.projectoverseer.gameplay;

import org.junit.Test;

import static org.junit.Assert.*;

public class InventoryMovementTest {

    private static final int FIRST_BACKPACK = Inventory.HOTBAR_SIZE;
    private static final int LAST_SLOT = Inventory.SLOT_COUNT - 1;

    @Test
    public void movesBetweenHotbarAndBackpackWithoutChangingSelection() {
        Inventory inventory = new Inventory();
        ItemStack axe = new ItemStack("axe", 1);

        inventory.selectSlot(8);
        inventory.setSlot(8, axe);

        int revision = inventory.getRevision();

        assertTrue(inventory.tryMoveItem(8, FIRST_BACKPACK));

        assertNull(inventory.getSelectedItem());
        assertEquals(8, inventory.getSelectedSlot());
        assertEquals(axe, inventory.getSlot(FIRST_BACKPACK));
        assertEquals(revision + 2, inventory.getRevision());

        assertTrue(inventory.tryMoveItem(FIRST_BACKPACK, 8));

        assertEquals(axe, inventory.getSelectedItem());
        assertNull(inventory.getSlot(FIRST_BACKPACK));
    }

    @Test
    public void swapsDifferentItemsInTheSelectedSlot() {
        Inventory inventory = new Inventory();

        ItemStack wood = new ItemStack("wood", 42);
        ItemStack sword = new ItemStack("sword", 1);

        inventory.setSlot(0, wood);
        inventory.setSlot(LAST_SLOT, sword);

        assertTrue(inventory.tryMoveItem(LAST_SLOT, 0));

        assertEquals(sword, inventory.getSelectedItem());
        assertEquals(wood, inventory.getSlot(LAST_SLOT));
    }

    @Test
    public void mergesEntireStackWithinHotbar() {
        Inventory inventory = new Inventory();

        inventory.setSlot(1, new ItemStack("stone", 10));
        inventory.setSlot(2, new ItemStack("stone", 20));

        assertTrue(inventory.tryMoveItem(1, 2));

        assertNull(inventory.getSlot(1));

        assertEquals(
            new ItemStack("stone", 30),
            inventory.getSlot(2)
        );
    }

    @Test
    public void partialMergeRespectsTheItemLimitInsideBackpack() {
        Inventory inventory = new Inventory();

        inventory.setSlot(
            FIRST_BACKPACK,
            new ItemStack("wooden_fence", 7)
        );

        inventory.setSlot(
            LAST_SLOT,
            new ItemStack("wooden_fence", 14)
        );

        assertTrue(inventory.tryMoveItem(FIRST_BACKPACK, LAST_SLOT));

        assertEquals(
            new ItemStack("wooden_fence", 5),
            inventory.getSlot(FIRST_BACKPACK)
        );

        assertEquals(
            new ItemStack("wooden_fence", 16),
            inventory.getSlot(LAST_SLOT)
        );

        assertEquals(21, inventory.countItem("wooden_fence"));
    }

    @Test
    public void rejectsFullStacksAndIdenticalTools() {
        Inventory inventory = new Inventory();

        inventory.setSlot(0, new ItemStack("wood", 5));
        inventory.setSlot(1, new ItemStack("wood", 64));
        inventory.setSlot(2, new ItemStack("axe", 1));
        inventory.setSlot(3, new ItemStack("axe", 1));

        int revision = inventory.getRevision();

        assertFalse(inventory.tryMoveItem(0, 1));
        assertFalse(inventory.tryMoveItem(2, 3));

        assertEquals(revision, inventory.getRevision());
        assertEquals(69, inventory.countItem("wood"));
        assertEquals(2, inventory.countItem("axe"));
    }

    @Test
    public void rejectsEmptySourceAndSameSlot() {
        Inventory inventory = new Inventory();

        ItemStack berries = new ItemStack("berry", 6);

        inventory.setSlot(0, berries);

        int revision = inventory.getRevision();

        assertFalse(inventory.tryMoveItem(FIRST_BACKPACK, 0));
        assertFalse(inventory.tryMoveItem(0, 0));

        assertEquals(berries, inventory.getSlot(0));
        assertEquals(revision, inventory.getRevision());
    }

    @Test
    public void rejectsInvalidIndicesWithoutChangingInventory() {
        Inventory inventory = new Inventory();

        ItemStack wood = new ItemStack("wood", 8);

        inventory.setSlot(0, wood);

        int revision = inventory.getRevision();

        for (int invalid : new int[]{-1, Inventory.SLOT_COUNT}) {
            assertFalse(inventory.tryMoveItem(invalid, 0));
            assertFalse(inventory.tryMoveItem(0, invalid));
        }

        assertEquals(wood, inventory.getSlot(0));
        assertEquals(revision, inventory.getRevision());
    }
}
