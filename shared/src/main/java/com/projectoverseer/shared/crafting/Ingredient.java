package com.projectoverseer.shared.crafting;

import com.projectoverseer.shared.items.ItemType;

import java.util.Objects;

public record Ingredient(ItemType type, int quantity) {

    public Ingredient {
        Objects.requireNonNull(type, "type");

        if (quantity < 1) {
            throw new IllegalArgumentException("Ingredient quantity must be positive");
        }
    }
}
