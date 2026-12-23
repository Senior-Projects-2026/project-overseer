package com.projectoverseer.gameplay;

import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementAnchor;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.placement.PlacementResult;
import com.projectoverseer.shared.placement.PlacementRules;

import java.util.function.Supplier;

import static com.projectoverseer.shared.placement.PlacementAnchor.EDGE_X;
import static com.projectoverseer.shared.placement.PlacementAnchor.TILE;

public final class PlacementPreviewController {

    public record Preview(
        int selectedSlot,
        ItemType type,
        PlacementKey key,
        PlacementResult result
    ) {
        public boolean canPlace() {
            return result.isValid();
        }
    }

    private final PlacementRules rules;
    private final Supplier<PlacementActors> actors;

    private PlacementAnchor edge = EDGE_X;

    public PlacementPreviewController(
        PlacementRules rules,
        Supplier<PlacementActors> actors
    ) {
        this.rules = rules;
        this.actors = actors;
    }

    public Preview update(
        Inventory inventory,
        double worldX,
        double worldY,
        boolean rotatePressed
    ) {
        ItemStack stack = inventory.getSelectedItem();

        if (stack == null) {
            return null;
        }

        ItemType type = ItemType.fromId(stack.itemId());
        PlacementAnchor anchor;

        if (TILE.accepts(type)) {
            anchor = TILE;
        } else if (edge.accepts(type)) {
            anchor = rotatePressed ? edge.rotated() : edge;
        } else {
            return null;
        }

        PlacementKey key;

        try {
            key = PlacementKey.snap(worldX, worldY, anchor);
        } catch (IllegalArgumentException invalidPosition) {
            return null;
        }

        if (anchor != TILE) {
            edge = anchor;
        }

        int slot = inventory.getSelectedSlot();

        PlacementResult result = rules.validate(
            actors.get(),
            inventory,
            slot,
            type,
            key
        );

        return new Preview(slot, type, key, result);
    }

    public void reset() {
        edge = EDGE_X;
    }
}
