package com.projectoverseer.shared.crafting;

import com.projectoverseer.shared.items.ItemType;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.projectoverseer.shared.items.ItemType.STONE;
import static com.projectoverseer.shared.items.ItemType.WOOD;


public enum CraftingRecipe {

    AXE(ItemType.AXE, 1, new Ingredient(WOOD, 2), new Ingredient(STONE, 3)),
    PICKAXE(ItemType.PICKAXE, 1, new Ingredient(WOOD, 2), new Ingredient(STONE, 3)),
    SWORD(ItemType.SWORD, 1, new Ingredient(WOOD, 1), new Ingredient(STONE, 2)),
    CAMPFIRE(ItemType.CAMPFIRE, 1, new Ingredient(WOOD, 5), new Ingredient(STONE, 3)),
    WOODEN_FENCE(ItemType.WOODEN_FENCE, 64, new Ingredient(WOOD, 6)),
    STONE_WALL(ItemType.STONE_WALL, 64, new Ingredient(STONE, 6)),
    FENCE_GATE(ItemType.FENCE_GATE, 64, new Ingredient(WOOD, 4)),
    LIGHTER(ItemType.LIGHTER, 1, new Ingredient(STONE, 3)),
    FURNACE(ItemType.FURNACE,
    1, new Ingredient(STONE, 8)),
    TORCH(ItemType.TORCH, 1, new Ingredient(WOOD, 1), new Ingredient(ItemType.COAL, 1));

    private static final Map<String, CraftingRecipe> BY_ID = Arrays.stream(values())
        .collect(Collectors.toUnmodifiableMap(CraftingRecipe::getItemId, Function.identity()));

    private final ItemType result;
    private final int resultQuantity;
    private final List<Ingredient> ingredients;

    CraftingRecipe(ItemType result, int resultQuantity, Ingredient... ingredients) {
        this.result = Objects.requireNonNull(result, "result");

        if (resultQuantity < 1) {
            throw new IllegalArgumentException("Result quantity must be positive");
        }

        if (ingredients.length == 0) {
            throw new IllegalArgumentException("A recipe requires at least one ingredient");
        }

        EnumSet<ItemType> seen = EnumSet.noneOf(ItemType.class);

        for (Ingredient ingredient : ingredients) {
            if (!seen.add(ingredient.type())) {
                throw new IllegalArgumentException("Duplicate ingredient in " + name());
            }
        }

        this.resultQuantity = resultQuantity;
        this.ingredients = List.of(ingredients);
    }

    public ItemType result() {
        return result;
    }

    public int resultQuantity() {
        return resultQuantity;
    }

    public List<Ingredient> ingredients() {
        return ingredients;
    }

    public String getItemId() {
        return result.itemId();
    }

    public static CraftingRecipe fromId(String itemId) {
        return itemId == null ? null : BY_ID.get(itemId);
    }

}
