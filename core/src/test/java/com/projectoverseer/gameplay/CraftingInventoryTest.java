package com.projectoverseer.gameplay;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

import com.projectoverseer.shared.crafting.Ingredient;
import com.projectoverseer.shared.crafting.CraftingRecipe;

public class CraftingInventoryTest {

    @Test
    public void craftingEachRecipeConsumesExactMaterials() {
        assertCraftWithSurplus(3);
    }

    @Test
    public void craftingAtExactCostRemovesRequiredMaterials() {
        assertCraftWithSurplus(0);
    }

    @Test
    public void oneMissingUnitOfAnyIngredientPreventsCrafting() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            for (Ingredient ingredient : recipe.ingredients()) {
                Inventory inventory = inventoryFor(recipe, 0);

                assertEquals(
                    1,
                    inventory.removeItem(ingredient.type().itemId(), 1)
                );

                assertUnchangedAfterFailure(inventory, recipe);
            }
        }
    }

    @Test
    public void fullInventoryUsesSmallerStackToFreeASlot() {
        Inventory inventory = fullInventoryWith(
            new ItemStack("wood", 6)
        );

        assertPreview(
            inventory,
            CraftingRecipe.WOODEN_FENCE,
            true
        );

        assertTrue(
            inventory.tryCraft(CraftingRecipe.WOODEN_FENCE)
        );

        assertEquals(
            new ItemStack("wood", 64),
            inventory.getSlot(0)
        );

        assertEquals(
            new ItemStack("wooden_fence", 1),
            inventory.getSlot(1)
        );
    }

    @Test
    public void fullInventoryCanMergeResultUntilStackIsFull() {
        Inventory inventory = fullInventoryWith(
            new ItemStack("wooden_fence", 15)
        );

        assertPreview(
            inventory,
            CraftingRecipe.WOODEN_FENCE,
            true
        );

        assertTrue(
            inventory.tryCraft(CraftingRecipe.WOODEN_FENCE)
        );

        assertEquals(
            new ItemStack("wood", 58),
            inventory.getSlot(0)
        );

        assertEquals(
            new ItemStack("wooden_fence", 16),
            inventory.getSlot(1)
        );

        assertUnchangedAfterFailure(
            inventory,
            CraftingRecipe.WOODEN_FENCE
        );
    }

    @Test
    public void craftingWithoutWoodDoesNotMutateInventory() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 1);
        inventory.addItem("stone", 20);
        assertUnchangedAfterFailure(inventory, CraftingRecipe.AXE);
    }

    @Test
    public void craftingWithoutStoneDoesNotMutateInventory() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 20);
        inventory.addItem("stone", 2);
        assertUnchangedAfterFailure(inventory, CraftingRecipe.PICKAXE);
    }

    @Test
    public void craftingWithEmptyInventoryDoesNothing() {
        Inventory inventory = new Inventory();
        assertUnchangedAfterFailure(inventory, CraftingRecipe.SWORD);
    }

    @Test
    public void craftingFailsAtomicallyWhenAllSlotsRemainOccupied() {
        Inventory inventory = new Inventory();
        inventory.setSlot(0, new ItemStack("wood", 3));
        inventory.setSlot(1, new ItemStack("stone", 4));
        for (int i = 2; i < Inventory.SLOT_COUNT; i++) {
            inventory.setSlot(i, new ItemStack("sword", 1));
        }

        assertUnchangedAfterFailure(inventory, CraftingRecipe.AXE);
    }

    @Test
    public void craftingSucceedsWithFullInventoryIfMaterialsFreeASlot() {
        Inventory inventory = new Inventory();
        inventory.setSlot(0, new ItemStack("wood", 3));
        inventory.setSlot(1, new ItemStack("stone", 3));
        for (int i = 2; i < Inventory.SLOT_COUNT; i++) {
            inventory.setSlot(i, new ItemStack("sword", 1));
        }

        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));
        assertEquals(1, inventory.countItem("wood"));
        assertEquals(0, inventory.countItem("stone"));
        assertEquals(1, inventory.countItem("axe"));
        assertEquals(new ItemStack("axe", 1), inventory.getSlot(1));
    }

    @Test
    public void eachCraftedToolOccupiesItsOwnSlot() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 10);
        inventory.addItem("stone", 10);

        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));
        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));

        assertEquals(2, inventory.countItem("axe"));
        int axeSlots = 0;
        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            ItemStack stack = inventory.getSlot(i);
            if (stack != null && stack.itemId().equals("axe")) {
                assertEquals(1, stack.quantity());
                axeSlots++;
            }
        }
        assertEquals(2, axeSlots);
    }

    @Test
    public void nonStackableToolsCannotFillAnAlreadyFullHotbar() {
        Inventory inventory = new Inventory();
        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            inventory.setSlot(i, new ItemStack("axe", 1));
        }

        int revision = inventory.getRevision();
        assertEquals(1, inventory.addItem("axe", 1));
        assertEquals(revision, inventory.getRevision());
    }

    @Test
    public void multipleCraftsStopWhenMaterialsRunOut() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 4);
        inventory.addItem("stone", 6);

        assertTrue(inventory.tryCraft(CraftingRecipe.PICKAXE));
        assertTrue(inventory.tryCraft(CraftingRecipe.PICKAXE));
        assertFalse(inventory.tryCraft(CraftingRecipe.PICKAXE));
        assertEquals(0, inventory.countItem("wood"));
        assertEquals(0, inventory.countItem("stone"));
        assertEquals(2, inventory.countItem("pickaxe"));
    }

    @Test
    public void craftingDifferentRecipesSharesMaterialBudget() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 3);
        inventory.addItem("stone", 5);

        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));
        assertTrue(inventory.tryCraft(CraftingRecipe.SWORD));
        assertFalse(inventory.tryCraft(CraftingRecipe.PICKAXE));
        assertEquals(1, inventory.countItem("axe"));
        assertEquals(1, inventory.countItem("sword"));
        assertEquals(0, inventory.countItem("wood"));
        assertEquals(0, inventory.countItem("stone"));
    }

    @Test
    public void craftingPreservesUnrelatedItems() {
        Inventory inventory = new Inventory();
        inventory.setSlot(5, new ItemStack("pickaxe", 1));
        inventory.addItem("wood", 5);
        inventory.addItem("stone", 5);

        assertTrue(inventory.tryCraft(CraftingRecipe.SWORD));
        assertEquals(new ItemStack("pickaxe", 1), inventory.getSlot(5));
        assertEquals(1, inventory.countItem("pickaxe"));
        assertEquals(1, inventory.countItem("sword"));
    }

    @Test
    public void craftingDoesNotChangeTheSelectedHotbarSlot() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 5);
        inventory.addItem("stone", 5);
        inventory.selectSlot(8);

        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));
        assertEquals(8, inventory.getSelectedSlot());
        assertNull(inventory.getSelectedItem());
    }

    @Test
    public void failedCraftKeepsSelectedSlotAndRevision() {
        Inventory inventory = new Inventory();
        inventory.selectSlot(7);
        inventory.addItem("wood", 5);

        int revision = inventory.getRevision();
        assertFalse(inventory.tryCraft(CraftingRecipe.SWORD));
        assertEquals(7, inventory.getSelectedSlot());
        assertEquals(revision, inventory.getRevision());
    }

    @Test
    public void successfulCraftIncreasesRevision() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 3);
        inventory.addItem("stone", 3);

        int revision = inventory.getRevision();
        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));
        assertTrue(inventory.getRevision() > revision);
    }

    @Test
    public void craftingWithMaterialsSpreadAcrossStacksWorks() {
        Inventory inventory = new Inventory();
        inventory.setSlot(0, new ItemStack("wood", 1));
        inventory.setSlot(3, new ItemStack("wood", 2));
        inventory.setSlot(5, new ItemStack("stone", 1));
        inventory.setSlot(7, new ItemStack("stone", 3));

        assertTrue(inventory.tryCraft(CraftingRecipe.AXE));
        assertEquals(1, inventory.countItem("wood"));
        assertEquals(1, inventory.countItem("stone"));
        assertEquals(1, inventory.countItem("axe"));
    }

    @Test
    public void twoPlayerInventoriesCannotSpendEachOthersMaterials() {
        Inventory playerA = new Inventory();
        Inventory playerB = new Inventory();
        playerA.addItem("wood", 2);
        playerA.addItem("stone", 3);
        playerB.addItem("wood", 2);

        assertTrue(playerA.tryCraft(CraftingRecipe.AXE));
        assertFalse(playerB.tryCraft(CraftingRecipe.AXE));
        assertEquals(1, playerA.countItem("axe"));
        assertEquals(0, playerB.countItem("axe"));
        assertEquals(2, playerB.countItem("wood"));
    }

    @Test
    public void craftingDoesNotModifyAnotherPlayersInventory() {
        Inventory playerA = new Inventory();
        Inventory playerB = new Inventory();
        playerA.addItem("wood", 2);
        playerA.addItem("stone", 3);
        playerB.addItem("stone", 12);

        ItemStack[] otherBefore = snapshot(playerB);
        assertTrue(playerA.tryCraft(CraftingRecipe.PICKAXE));
        assertArrayEquals(otherBefore, snapshot(playerB));
    }

    @Test
    public void nullRecipeIsRejectedWithoutChangingInventory() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 2);
        inventory.addItem("stone", 3);
        ItemStack[] before = snapshot(inventory);
        int revision = inventory.getRevision();

        assertThrows(NullPointerException.class, () -> inventory.tryCraft(null));
        assertArrayEquals(before, snapshot(inventory));
        assertEquals(revision, inventory.getRevision());
    }

    @Test
    public void craftingDoesNotAffectWoodStoneCountsOfOtherItems() {
        Inventory inventory = new Inventory();
        inventory.addItem("wood", 64);
        inventory.addItem("stone", 64);
        inventory.setSlot(8, new ItemStack("sword", 1));

        assertTrue(inventory.tryCraft(CraftingRecipe.PICKAXE));
        assertEquals(62, inventory.countItem("wood"));
        assertEquals(61, inventory.countItem("stone"));
        assertEquals(1, inventory.countItem("sword"));
        assertEquals(1, inventory.countItem("pickaxe"));
    }

    @Test
    public void inventoryStateCanBeCopiedExactlyAfterCrafting() {
        Inventory server = new Inventory();
        Inventory client = new Inventory();
        server.addItem("wood", 6);
        server.addItem("stone", 7);
        client.addItem("wood", 20);

        assertTrue(server.tryCraft(CraftingRecipe.AXE));
        ItemStack[] authoritativeSlots = snapshot(server);
        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            client.setSlot(i, authoritativeSlots[i]);
        }

        assertArrayEquals(snapshot(server), snapshot(client));
    }

    private static Inventory inventoryFor(
        CraftingRecipe recipe,
        int surplus
    ) {
        Inventory inventory = new Inventory();

        for (Ingredient ingredient : recipe.ingredients()) {
            int remaining = inventory.addItem(
                ingredient.type().itemId(),
                ingredient.quantity() + surplus
            );

            assertEquals(recipe.name(), 0, remaining);
        }

        return inventory;
    }

    private static void assertCraftWithSurplus(int surplus) {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            Inventory inventory = inventoryFor(recipe, surplus);

            inventory.selectSlot(2);

            assertPreview(inventory, recipe, true);

            assertTrue(
                recipe.name(),
                inventory.tryCraft(recipe)
            );

            assertEquals(2, inventory.getSelectedSlot());

            for (Ingredient ingredient : recipe.ingredients()) {
                String id = ingredient.type().itemId();

                assertEquals(
                    recipe.name(),
                    surplus,
                    inventory.countItem(id)
                );
            }

            assertEquals(
                recipe.name(),
                recipe.resultQuantity(),
                inventory.countItem(recipe.getItemId())
            );
        }
    }

    private static Inventory fullInventoryWith(ItemStack secondSlot) {
        Inventory inventory = new Inventory();

        inventory.setSlot(0, new ItemStack("wood", 64));
        inventory.setSlot(1, secondSlot);

        for (int i = 2; i < Inventory.SLOT_COUNT; i++) {
            inventory.setSlot(i, new ItemStack("axe", 1));
        }

        return inventory;
    }

    private static void assertPreview(
        Inventory inventory,
        CraftingRecipe recipe,
        boolean expected
    ) {
        ItemStack[] before = snapshot(inventory);
        int revision = inventory.getRevision();
        int selection = inventory.getSelectedSlot();

        assertEquals(
            recipe.name(),
            expected,
            inventory.canCraft(recipe)
        );

        assertArrayEquals(before, snapshot(inventory));
        assertEquals(revision, inventory.getRevision());
        assertEquals(selection, inventory.getSelectedSlot());
    }

    private static void assertUnchangedAfterFailure(
        Inventory inventory,
        CraftingRecipe recipe
    ) {
        assertPreview(inventory, recipe, false);

        ItemStack[] before = snapshot(inventory);
        int revision = inventory.getRevision();
        int selection = inventory.getSelectedSlot();

        assertFalse(
            recipe.name(),
            inventory.tryCraft(recipe)
        );

        assertArrayEquals(before, snapshot(inventory));
        assertEquals(revision, inventory.getRevision());
        assertEquals(selection, inventory.getSelectedSlot());
    }
    private static ItemStack[] snapshot(Inventory inventory) {
        ItemStack[] state = new ItemStack[Inventory.SLOT_COUNT];
        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            state[i] = inventory.getSlot(i);
        }
        return state;
    }
}
