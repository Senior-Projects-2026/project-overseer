package com.projectoverseer.shared.crafting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CraftingRecipeTest {

    @Test
    public void exactlySixRecipesExist() {
        assertEquals(6, CraftingRecipe.values().length);
    }

    @Test
    public void axeRecipeHasExpectedCosts() {
        assertEquals("axe", CraftingRecipe.AXE.getItemId());
        assertEquals(2, CraftingRecipe.AXE.getWoodCost());
        assertEquals(3, CraftingRecipe.AXE.getStoneCost());
    }

    @Test
    public void pickaxeRecipeHasExpectedCosts() {
        assertEquals("pickaxe", CraftingRecipe.PICKAXE.getItemId());
        assertEquals(2, CraftingRecipe.PICKAXE.getWoodCost());
        assertEquals(3, CraftingRecipe.PICKAXE.getStoneCost());
    }

    @Test
    public void swordRecipeHasExpectedCosts() {
        assertEquals("sword", CraftingRecipe.SWORD.getItemId());
        assertEquals(1, CraftingRecipe.SWORD.getWoodCost());
        assertEquals(2, CraftingRecipe.SWORD.getStoneCost());
    }

    @Test
    public void campfireRecipeHasExpectedCosts() {
        assertEquals("campfire", CraftingRecipe.CAMPFIRE.getItemId());
        assertEquals(5, CraftingRecipe.CAMPFIRE.getWoodCost());
        assertEquals(3, CraftingRecipe.CAMPFIRE.getStoneCost());
    }

    @Test
    public void woodenFenceRecipeHasExpectedCosts() {
        assertEquals("wooden_fence", CraftingRecipe.WOODEN_FENCE.getItemId());
        assertEquals(6, CraftingRecipe.WOODEN_FENCE.getWoodCost());
        assertEquals(0, CraftingRecipe.WOODEN_FENCE.getStoneCost());
    }

    @Test
    public void stoneWallRecipeHasExpectedCosts() {
        assertEquals("stone_wall", CraftingRecipe.STONE_WALL.getItemId());
        assertEquals(0, CraftingRecipe.STONE_WALL.getWoodCost());
        assertEquals(6, CraftingRecipe.STONE_WALL.getStoneCost());
    }

    @Test
    public void everyRecipeCanBeLookedUpByItemId() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertSame(recipe, CraftingRecipe.fromId(recipe.getItemId()));
        }
    }

    @Test
    public void invalidItemIdsDoNotResolveToRecipes() {
        assertNull(CraftingRecipe.fromId(null));
        assertNull(CraftingRecipe.fromId(""));
        assertNull(CraftingRecipe.fromId("wood"));
        assertNull(CraftingRecipe.fromId("dagger"));
        assertNull(CraftingRecipe.fromId("AXE"));
    }

    @Test
    public void exactMaterialRequirementsAllowCrafting() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertTrue(recipe.canCraft(
                recipe.getWoodCost(), recipe.getStoneCost()
            ));
        }
    }

    @Test
    public void extraMaterialsAllowCrafting() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertTrue(recipe.canCraft(
                recipe.getWoodCost() + 50, recipe.getStoneCost() + 50
            ));
        }
    }

    @Test
    public void missingWoodPreventsCrafting() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertFalse(recipe.canCraft(
                recipe.getWoodCost() - 1, recipe.getStoneCost()
            ));
        }
    }

    @Test
    public void missingStonePreventsCrafting() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertFalse(recipe.canCraft(
                recipe.getWoodCost(), recipe.getStoneCost() - 1
            ));
        }
    }

    @Test
    public void noMaterialsPreventCrafting() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertFalse(recipe.canCraft(0, 0));
        }
    }
}