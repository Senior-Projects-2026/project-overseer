package com.projectoverseer.ui;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.ItemIconRegistry;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.InventoryController;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.shared.items.ItemType;

public final class InventoryMenu extends InputListener implements Disposable {

    private static final int COLUMNS = 5;
    private static final String HINT = "Drag to move    E / ESC to close";

    private final GameHUD hud;
    private final Stage stage;
    private final Inventory inventory;
    private final InventoryController controller;
    private final ItemIconRegistry icons;

    private final Table root = new Table();
    private final Image preview = new Image();
    private final BitmapFont font = new BitmapFont();

    private final Texture pixel;
    private final Label capacity;
    private final Label hint;

    private final InventorySlotView[] slots =
        new InventorySlotView[Inventory.BACKPACK_SIZE];

    private InventorySlotView source;
    private InventorySlotView target;

    private int activePointer = -1;

    public InventoryMenu(
        GameHUD hud,
        Inventory inventory,
        InventoryController controller,
        ItemIconRegistry icons
    ) {
        this.hud = hud;
        this.stage = hud.getStage();
        this.inventory = inventory;
        this.controller = controller;
        this.icons = icons;

        Pixmap map = new Pixmap(
            1, 1, Pixmap.Format.RGBA8888
        );

        map.setColor(Color.WHITE);
        map.fill();

        pixel = new Texture(map);
        map.dispose();

        TextureRegionDrawable background =
            new TextureRegionDrawable(pixel);

        root.setFillParent(true);
        root.setTouchable(Touchable.enabled);
        root.setBackground(
            background.tint(Color.valueOf("080F19B8"))
        );
        root.padBottom(85);
        root.setVisible(false);

        Table frame = new Table();

        frame.setBackground(
            background.tint(Color.valueOf("647389"))
        );

        frame.pad(2);

        Table panel = new Table();

        panel.setBackground(
            background.tint(Color.valueOf("1B2635"))
        );

        panel.pad(10);

        Table header = new Table();

        capacity = label("", "BFC9D8", 0.75f);

        header.add(
            label("BACKPACK", "E7BA55", 0.9f)
        ).left();

        header.add(capacity)
            .expandX()
            .right();

        hint = label(HINT, "BFC9D8", 0.65f);

        panel.add(header)
            .growX()
            .padBottom(6)
            .row();

        panel.add(createGrid())
            .row();

        panel.add(hint)
            .padTop(6);

        frame.add(panel);
        root.add(frame);

        stage.addActor(root);

        preview.setSize(24, 24);
        preview.setTouchable(Touchable.disabled);
        preview.setVisible(false);

        stage.addActor(preview);
    }

    private Label label(String text, String color, float scale) {
        Label label = new Label(
            text,
            new Label.LabelStyle(
                font,
                Color.valueOf(color)
            )
        );

        label.setFontScale(scale);

        return label;
    }

    private Table createGrid() {
        Table grid = new Table();

        grid.defaults()
            .size(InventorySlotView.SIZE)
            .pad(2);

        for (int i = 0; i < slots.length; i++) {
            if (i > 0 && i % COLUMNS == 0) {
                grid.row();
            }

            slots[i] = hud.createSlotView(
                Inventory.HOTBAR_SIZE + i
            );

            grid.add(slots[i]);
        }

        return grid;
    }

    public boolean isOpen() {
        return root.isVisible();
    }

    public void show() {
        if (isOpen()) return;

        root.setVisible(true);
        root.toFront();

        hud.bringToFront();
        preview.toFront();

        stage.addCaptureListener(this);

        refresh();
    }

    public void hide() {
        if (!isOpen()) return;

        cancelDrag();

        stage.removeCaptureListener(this);

        root.setVisible(false);
    }

    public void refresh() {
        if (!isOpen()) return;

        cancelDrag();

        int used = 0;

        for (InventorySlotView slot : slots) {
            ItemStack item = inventory.getSlot(
                slot.getSlotIndex()
            );

            slot.setItem(item);

            if (item != null) {
                used++;
            }
        }

        capacity.setText(used + " / " + slots.length);
    }

    @Override
    public boolean touchDown(
        InputEvent event,
        float x,
        float y,
        int pointer,
        int button
    ) {
        event.stop();

        if (button != Input.Buttons.LEFT
            || source != null
            || !(event.getTarget() instanceof InventorySlotView slot)
            || !controller.beginMove(slot.getSlotIndex())) {

            return false;
        }

        source = slot;
        activePointer = pointer;

        source.getColor().a = 0.45f;

        ItemStack item = inventory.getSlot(
            slot.getSlotIndex()
        );

        ItemType type = ItemType.fromId(item.itemId());

        String name = type == null
            ? item.itemId()
            : type.displayName();

        hint.setText(name + "  x" + item.quantity());

        preview.setDrawable(
            type == null ? null : icons.drawable(type)
        );

        preview.setVisible(
            preview.getDrawable() != null
        );

        updateDrag(event);

        return true;
    }

    @Override
    public void touchDragged(
        InputEvent event,
        float x,
        float y,
        int pointer
    ) {
        if (source != null && pointer == activePointer) {
            updateDrag(event);
        }
    }

    private void updateDrag(InputEvent event) {
        float x = event.getStageX();
        float y = event.getStageY();

        preview.setPosition(x, y, Align.center);

        Actor hit = stage.hit(x, y, true);

        setTarget(
            hit instanceof InventorySlotView slot && slot != source
                ? slot
                : null
        );
    }

    private void setTarget(InventorySlotView next) {
        if (target == next) return;

        if (target != null) {
            target.setSelected(
                target.getSlotIndex() == inventory.getSelectedSlot()
            );
        }

        target = next;

        if (target != null) {
            target.setSelected(true);
        }
    }

    @Override
    public void touchUp(
        InputEvent event,
        float x,
        float y,
        int pointer,
        int button
    ) {
        if (source == null || pointer != activePointer) {
            return;
        }

        if (!event.isTouchFocusCancel()) {
            updateDrag(event);

            if (target != null) {
                controller.finishMove(
                    target.getSlotIndex()
                );
            }
        }

        cancelDrag();
    }

    private void cancelDrag() {
        if (source == null) return;

        stage.removeTouchFocus(
            this,
            stage.getRoot(),
            source,
            activePointer,
            Input.Buttons.LEFT
        );

        controller.cancelMove();

        source.getColor().a = 1f;

        source = null;
        activePointer = -1;

        setTarget(null);

        preview.setVisible(false);
        hint.setText(HINT);
    }

    @Override
    public void dispose() {
        hide();

        preview.remove();
        root.remove();

        pixel.dispose();
        font.dispose();
    }
}
