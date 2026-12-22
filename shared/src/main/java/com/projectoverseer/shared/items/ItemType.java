package com.projectoverseer.shared.items;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum ItemType {
    WOOD("wood", "Wood", Category.MATERIAL),
    STONE("stone", "Stone", Category.MATERIAL),
    BERRY("berry", "Berry", Category.FOOD),
    AXE("axe", "Axe", Category.TOOL, 1),
    PICKAXE("pickaxe", "Pickaxe", Category.TOOL, 1),
    SWORD("sword", "Sword", Category.WEAPON, 1),
    CAMPFIRE("campfire", "Campfire", Category.STRUCTURE, 1),
    WOODEN_FENCE("wooden_fence", "Wooden Fence", Category.STRUCTURE, 16),
    STONE_WALL("stone_wall", "Stone Wall", Category.STRUCTURE, 16),
    FENCE_GATE("fence_gate", "Fence Gate", Category.STRUCTURE, 16),
    LIGHTER("lighter", "Lighter", Category.TOOL, 1),
    FURNACE("furnace", "Furnace", Category.STRUCTURE, 1),
    COAL("coal", "Coal", Category.MATERIAL),
    TORCH("torch", "Torch", Category.STRUCTURE, 16);

    public enum Category {
        MATERIAL, FOOD, TOOL, WEAPON, STRUCTURE
    }

    public static final int DEFAULT_MAX_STACK_SIZE = 64;

    private static final Map<String, ItemType> BY_ID = Arrays.stream(values())
        .collect(Collectors.toUnmodifiableMap(ItemType::itemId, Function.identity()));

    private final String itemId;
    private final String displayName;
    private final Category category;
    private final int maxStackSize;

    ItemType(String itemId, String displayName, Category category) {
        this(itemId, displayName, category, DEFAULT_MAX_STACK_SIZE);
    }

    ItemType(String itemId, String displayName, Category category, int maxStackSize) {
        this.itemId = itemId;
        this.displayName = displayName;
        this.category = category;
        this.maxStackSize = maxStackSize;
    }

    public String itemId() {
        return itemId;
    }

    public String displayName() {
        return displayName;
    }

    public Category category() {
        return category;
    }

    public int maxStackSize() {
        return maxStackSize;
    }

    public static ItemType fromId(String itemId) {
        return itemId == null ? null : BY_ID.get(itemId);
    }
}
