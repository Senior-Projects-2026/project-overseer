package com.projectoverseer.gameplay;

import java.util.Objects;

import com.projectoverseer.shared.crafting.CraftingRecipe;
import com.projectoverseer.shared.crafting.Ingredient;

public final class Inventory {

    public static final int HOTBAR_SIZE = 9; // FIXME hardcoded values... naughty naughty
    public static final int BACKPACK_SIZE = 20;
    public static final int SLOT_COUNT = HOTBAR_SIZE + BACKPACK_SIZE;

    private final ItemStack[] slots = new ItemStack[SLOT_COUNT];

    private int selectedSlot = 0;
    private int revision = 0;

    public static boolean isHotbarSlot(int index) {
        return index >= 0 && index < HOTBAR_SIZE;
    }

    public void selectSlot(int index) {
        if (!isHotbarSlot(index)) {
            throw new IndexOutOfBoundsException(
                "Invalid hotbar slot: " + index
            );
        }

        selectedSlot = index;
    }

    public int getSelectedSlot() {
        return selectedSlot;
    }

    public ItemStack getSelectedItem() {
        return slots[selectedSlot];
    }

    public ItemStack getSlot(int index) {
        checkIndex(index);
        return slots[index];
    }

    public void setSlot(int index, ItemStack stack) {
        checkIndex(index);

        if (!Objects.equals(slots[index], stack)) {
            slots[index] = stack;
            revision++;
        }
    }

    public void clearSlot(int index) {
        setSlot(index, null);
    }

    public boolean tryMoveItem(int fromSlot, int toSlot) {
        if (!isValidSlot(fromSlot) || !isValidSlot(toSlot) || fromSlot == toSlot) {
            return false;
        }

        ItemStack source = slots[fromSlot];

        if (source == null) {
            return false;
        }

        ItemStack target = slots[toSlot];

        if (target == null || !source.itemId().equals(target.itemId())) {
            setSlot(fromSlot, target);
            setSlot(toSlot, source);
            return true;
        }

        String itemId = source.itemId();
        int space = ItemStack.maxStackSize(itemId) - target.quantity();

        if (space == 0) {
            return false;
        }

        int moved = Math.min(source.quantity(), space);
        int remaining = source.quantity() - moved;

        ItemStack remainder = remaining == 0
            ? null
            : new ItemStack(itemId, remaining);

        ItemStack merged = new ItemStack(
            itemId,
            target.quantity() + moved
        );

        setSlot(fromSlot, remainder);
        setSlot(toSlot, merged);

        return true;
    }

    public boolean tryConsumeHotbarItem(int index, String expectedItemId) {
        if (!isHotbarSlot(index)) {
            return false;
        }

        ItemStack stack = slots[index];

        if (stack == null || !stack.itemId().equals(expectedItemId)) {
            return false;
        }

        setSlot(index, stack.quantity() == 1
            ? null
            : new ItemStack(stack.itemId(), stack.quantity() - 1));

        return true;
    }


    public int addItem(String itemId, int quantity) {
        validateItem(itemId, quantity);

        int remaining = quantity;
        int maxStack = ItemStack.maxStackSize(itemId);

        for (int i = 0; i < SLOT_COUNT && remaining > 0; i++) {
            ItemStack stack = slots[i];

            if (stack != null
                && stack.itemId().equals(itemId)
                && stack.quantity() < maxStack) {

                int added = Math.min(
                    remaining,
                    maxStack - stack.quantity()
                );

                setSlot(i, new ItemStack(
                    itemId,
                    stack.quantity() + added
                ));

                remaining -= added;
            }
        }

        for (int i = 0; i < SLOT_COUNT && remaining > 0; i++) {

            if (slots[i] == null) {
                int added = Math.min(
                    remaining,
                    maxStack
                );

                setSlot(
                    i,
                    new ItemStack(itemId, added)
                );

                remaining -= added;
            }
        }

        return remaining;
    }


    public int removeItem(String itemId, int quantity) {
        validateItem(itemId, quantity);

        int remaining = quantity;

        for (int i = 0; i < SLOT_COUNT && remaining > 0; i++) {
            ItemStack stack = slots[i];

            if (stack != null && stack.itemId().equals(itemId)) {
                int removed = Math.min(remaining, stack.quantity());
                int newQuantity = stack.quantity() - removed;

                setSlot(i, newQuantity == 0
                    ? null
                    : new ItemStack(itemId, newQuantity));

                remaining -= removed;
            }
        }

        return quantity - remaining;
    }
    public int getRevision() {
        return revision;
    }

    public static boolean isValidSlot(int index) {
        return index >= 0 && index < SLOT_COUNT;
    }

    private static void checkIndex(int index) {
        if (!isValidSlot(index)) {
            throw new IndexOutOfBoundsException(
                "Invalid inventory slot: " + index
            );
        }
    }

    private static void validateItem(String itemId, int quantity) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Invalid item ID");
        }

        if (quantity < 1) {
            throw new IllegalArgumentException(
                "Quantity must be positive"
            );
        }
    }

    public int countItem(String itemId) {

        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException(
                "Invalid item ID"
            );
        }

        int total = 0;

        for (ItemStack stack : slots) {
            if (stack != null
                && stack.itemId().equals(itemId)) {

                total += stack.quantity();
            }
        }

        return total;
    }

    public boolean canCraft(CraftingRecipe recipe) {
        return simulateCraft(recipe) != null;
    }

    public boolean tryCraft(CraftingRecipe recipe) {
        Inventory candidate = simulateCraft(recipe);

        if (candidate == null) {
            return false;
        }

        for (int i = 0; i < slots.length; i++) {
            setSlot(i, candidate.slots[i]);
        }

        return true;
    }

    private Inventory simulateCraft(CraftingRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");

        Inventory candidate = new Inventory();
        System.arraycopy(slots, 0, candidate.slots, 0, slots.length);

        for (Ingredient ingredient : recipe.ingredients()) {
            if (!candidate.consumeIngredient(ingredient, recipe)) {
                return null;
            }
        }

        int remaining = candidate.addItem(
            recipe.getItemId(),
            recipe.resultQuantity()
        );

        return remaining == 0 ? candidate : null;
    }

    private boolean consumeIngredient(
        Ingredient ingredient,
        CraftingRecipe recipe
    ) {
        String itemId = ingredient.type().itemId();
        int remaining = ingredient.quantity();

        while (remaining > 0 && !hasRoomFor(recipe.getItemId(), recipe.resultQuantity())) {
            int index = findSmallestStack(itemId);

            if (index < 0) {
                return false;
            }

            int quantity = slots[index].quantity();

            if (quantity > remaining) {
                break;
            }

            clearSlot(index);
            remaining -= quantity;
        }

        return remaining == 0 || removeItem(itemId, remaining) == remaining;
    }

    private int findSmallestStack(String itemId) {
        int smallest = -1;

        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = slots[i];

            if (stack == null || !stack.itemId().equals(itemId)) {
                continue;
            }

            if (smallest < 0 || stack.quantity() < slots[smallest].quantity()) {
                smallest = i;
            }
        }

        return smallest;
    }

    public boolean hasRoomFor(String itemId) {
        int maxStack = ItemStack.maxStackSize(itemId);

        for (ItemStack stack : slots) {
            if (stack == null || (stack.itemId().equals(itemId)
                    && stack.quantity() < maxStack)) {
                return true;
            }
        }

        return false;
    }

    public boolean hasRoomFor(String itemId, int quantity) {
        int maxStack = ItemStack.maxStackSize(itemId);
        int available = 0;

        for (ItemStack stack : slots) {
            if (stack == null) {
                available += maxStack;
            } else if (stack.itemId().equals(itemId)) {
                available += maxStack - stack.quantity();
            }

            if (available >= quantity) {
                return true;
            }
        }

        return false;
    }
}

