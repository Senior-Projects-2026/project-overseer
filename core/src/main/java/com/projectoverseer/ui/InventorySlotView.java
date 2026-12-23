package com.projectoverseer.ui;

import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.projectoverseer.ItemIconRegistry;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.shared.items.ItemType;

public final class InventorySlotView extends Table {

    public static final int SIZE = 30;

    public record Style(
        Drawable normal,
        Drawable selected,
        Label.LabelStyle text
    ) {}

    private final int slotIndex;
    private final ItemIconRegistry itemIcons;
    private final Style style;

    private final Image itemImage = new Image();
    private final Label itemLabel;
    private final Label quantityLabel;

    public InventorySlotView(
        int slotIndex,
        ItemIconRegistry itemIcons,
        Style style
    ) {
        if (!Inventory.isValidSlot(slotIndex)) {
            throw new IndexOutOfBoundsException(
                "Invalid inventory slot: " + slotIndex
            );
        }

        this.slotIndex = slotIndex;
        this.itemIcons = itemIcons;
        this.style = style;

        itemLabel = new Label("", style.text());
        quantityLabel = new Label("", style.text());

        setTouchable(Touchable.enabled);
        setSelected(false);

        Stack content = new Stack();
        content.setTouchable(Touchable.disabled);

        Table iconLayer = new Table();

        iconLayer.add(itemImage)
            .size(24)
            .padBottom(4);

        content.add(iconLayer);

        Table itemLayer = new Table();
        itemLayer.add(itemLabel).center();

        content.add(itemLayer);

        if (Inventory.isHotbarSlot(slotIndex)) {
            Label number = new Label(
                Integer.toString(slotIndex + 1),
                style.text()
            );

            number.setFontScale(0.4f);

            Table keyLayer = new Table();
            keyLayer.top().left();

            keyLayer.add(number)
                .padTop(1)
                .padLeft(2);

            content.add(keyLayer);
        }

        Table quantityLayer = new Table();
        quantityLayer.bottom().right();

        quantityLayer.add(quantityLabel)
            .padRight(2)
            .padBottom(1);

        content.add(quantityLayer);

        add(content).grow();
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public void setSelected(boolean selected) {
        setBackground(
            selected ? style.selected() : style.normal()
        );
    }

    public void setItem(ItemStack item) {
        String id = item == null ? "" : item.itemId();

        ItemType type = ItemType.fromId(id);
        Drawable icon = type == null
            ? null
            : itemIcons.drawable(type);

        itemImage.setDrawable(icon);
        itemImage.setVisible(icon != null);

        itemLabel.setText(
            icon == null
                ? id.substring(0, Math.min(6, id.length()))
                : ""
        );

        quantityLabel.setText(
            item != null && item.quantity() > 1
                ? Integer.toString(item.quantity())
                : ""
        );
    }
}
