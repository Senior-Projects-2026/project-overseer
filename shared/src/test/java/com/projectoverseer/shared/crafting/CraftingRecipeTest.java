package com.projectoverseer.shared.crafting;

import com.projectoverseer.shared.items.ItemType;
import org.junit.Test;

import java.util.List;

import static com.projectoverseer.shared.items.ItemType.STONE;
import static com.projectoverseer.shared.items.ItemType.WOOD;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

public class CraftingRecipeTest {

    @Test
    public void existingRecipesKeepTheirCostsAndResults() {
        assertRecipe(
            CraftingRecipe.AXE,
            "axe",
            1,
            new Ingredient(WOOD, 2),
            new Ingredient(STONE, 3)
        );

        assertRecipe(
            CraftingRecipe.PICKAXE,
            "pickaxe",
            1,
            new Ingredient(WOOD, 2),
            new Ingredient(STONE, 3)
        );

        assertRecipe(
            CraftingRecipe.SWORD,
            "sword",
            1,
            new Ingredient(WOOD, 1),
            new Ingredient(STONE, 2)
        );

        assertRecipe(
            CraftingRecipe.CAMPFIRE,
            "campfire",
            1,
            new Ingredient(WOOD, 5),
            new Ingredient(STONE, 3)
        );

        assertRecipe(
            CraftingRecipe.WOODEN_FENCE,
            "wooden_fence",
            1,
            new Ingredient(WOOD, 6)
        );

        assertRecipe(
            CraftingRecipe.STONE_WALL,
            "stone_wall",
            1,
            new Ingredient(STONE, 6)
        );
    }

    @Test
    public void everyRecipeCanBeLookedUpByItemId() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertSame(
                recipe,
                CraftingRecipe.fromId(recipe.getItemId())
            );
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
    public void ingredientsCannotBeModified() {
        for (CraftingRecipe recipe : CraftingRecipe.values()) {
            assertThrows(
                UnsupportedOperationException.class,
                () -> recipe.ingredients().clear()
            );
        }
    }

    @Test
    public void invalidIngredientsAreRejected() {
        assertThrows(
            NullPointerException.class,
            () -> new Ingredient(null, 1)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new Ingredient(WOOD, 0)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new Ingredient(STONE, -1)
        );
    }

    private static void assertRecipe(
        CraftingRecipe recipe,
        String itemId,
        int quantity,
        Ingredient... ingredients
    ) {
        assertEquals(itemId, recipe.getItemId());
        assertSame(ItemType.fromId(itemId), recipe.result());
        assertEquals(quantity, recipe.resultQuantity());

        assertEquals(
            recipe.name(),
            List.of(ingredients),
            recipe.ingredients()
        );
    }
    @Test
    public void placementAndLightingRecipesHaveTheExpectedCosts() {
        assertRecipe(
            CraftingRecipe.FENCE_GATE,
            "fence_gate",
            1,
            new Ingredient(WOOD, 4)
        );

        assertRecipe(
            CraftingRecipe.LIGHTER,
            "lighter",
            1,
            new Ingredient(STONE, 3)
        );

        assertRecipe(
            CraftingRecipe.FURNACE,
            "furnace",
            1,
            new Ingredient(STONE, 8)
        );

        assertRecipe(
            CraftingRecipe.TORCH,
            "torch",
            1,
            new Ingredient(WOOD, 1),
            new Ingredient(ItemType.COAL, 1)
        );

        assertNull(CraftingRecipe.fromId("coal"));
    }
}
