package com.projectoverseer.gameplay;

import com.projectoverseer.shared.items.ItemType;

public record ItemStack(String itemId, int quantity) {

    public static final int MAX_STACK_SIZE = ItemType.DEFAULT_MAX_STACK_SIZE;

    public ItemStack {
        int maxStack = maxStackSize(itemId);

        if (quantity < 1 || quantity > maxStack) {
            throw new IllegalArgumentException(
                "Invalid quantity for " + itemId
            );
        }
    }

    public static int maxStackSize(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException(
                "Item ID must not be blank"
            );
        }

        ItemType type = ItemType.fromId(itemId);
        return type == null ? MAX_STACK_SIZE : type.maxStackSize();
    }
}
