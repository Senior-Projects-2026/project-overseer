package com.projectoverseer.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;

import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.gameplay.ItemStack;
import com.projectoverseer.gameplay.PlayerStats;

public final class GameHUD implements Disposable {
    private static final int ICON_COUNT = 10;
    private static final int ICON_SIZE = 13;

    private static final int SLOT_SIZE = 30;
    private static final int SLOT_GAP = 2;

    private static final int EMPTY = 0;
    private static final int HALF = 1;
    private static final int FULL = 2;



    private final Image[] itemImages =
        new Image[Inventory.SLOT_COUNT];

    private final Texture woodTexture;
    private final Drawable woodDrawable;

    private final Texture stoneTexture;
    private final Drawable stoneDrawable;

    private final Texture berryTexture;
    private final Drawable berryDrawable;

    private final Texture axeTexture;
    private final Texture pickaxeTexture;
    private final Texture daggerTexture;

    private final Drawable axeDrawable;
    private final Drawable pickaxeDrawable;
    private final Drawable daggerDrawable;

    private final Texture campfireTexture;
    private final Texture woodenFenceTexture;
    private final Texture stoneWallTexture;

    private final Drawable campfireDrawable;
    private final Drawable woodenFenceDrawable;
    private final Drawable stoneWallDrawable;

    private final Texture rawMeatTexture;
    private final Drawable rawMeatDrawable;
    private final Texture leatherTexture;
    private final Drawable leatherDrawable;

    private static final int[] NUMBER_KEYS = {
        Input.Keys.NUM_1, Input.Keys.NUM_2, Input.Keys.NUM_3,
        Input.Keys.NUM_4, Input.Keys.NUM_5, Input.Keys.NUM_6,
        Input.Keys.NUM_7, Input.Keys.NUM_8, Input.Keys.NUM_9
    };

    private final Texture[] iconTextures = new Texture[6];

    private final Drawable[] heartIcons = new Drawable[3];
    private final Drawable[] foodIcons = new Drawable[3];


    private final PlayerStats stats;
    private final Inventory inventory;
    private final Stage stage;
    private final BitmapFont font;

    private final Texture normalSlotTexture;
    private final Texture selectedSlotTexture;
    private final Drawable normalSlot;
    private final Drawable selectedSlot;

    private final Image[] hearts = new Image[ICON_COUNT];
    private final Image[] food = new Image[ICON_COUNT];

    private final Table[] slotTables =
        new Table[Inventory.SLOT_COUNT];

    private final Label[] itemLabels =
        new Label[Inventory.SLOT_COUNT];

    private final Label[] quantityLabels =
        new Label[Inventory.SLOT_COUNT];

    private int shownHealth = -1;
    private int shownHunger = -1;
    private int shownSelected = -1;
    private int shownRevision = -1;

    public GameHUD(PlayerStats stats, Inventory inventory) {
        this.stats = stats;
        this.inventory = inventory;
        int viewportWidth = ClientConfig.getInt("ui.hud.viewport.width", 640);
        int viewportHeight = ClientConfig.getInt("ui.hud.viewport.height", 360);
        stage = new Stage(new FitViewport(viewportWidth, viewportHeight));

        font = new BitmapFont();
        font.getData().setScale(ClientConfig.getFloat("ui.hud.font.scale", 0.65f));
        this.rawMeatTexture = new Texture(Gdx.files.internal(Assets.ITEM_RAW_MEAT));
        this.rawMeatTexture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        this.rawMeatDrawable = new TextureRegionDrawable(new TextureRegion(this.rawMeatTexture));

        this.leatherTexture = new Texture(Gdx.files.internal(Assets.ITEM_LEATHER));
        this.leatherTexture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        this.leatherDrawable = new TextureRegionDrawable(new TextureRegion(this.leatherTexture));
        heartIcons[EMPTY] = loadIcon(
            Assets.HUD_HEART_EMPTY, 0
        );

        heartIcons[HALF] = loadIcon(
            Assets.HUD_HEART_HALF, 1
        );

        heartIcons[FULL] = loadIcon(
            Assets.HUD_HEART_FULL, 2
        );

        foodIcons[EMPTY] = loadIcon(
            Assets.HUD_FOOD_EMPTY, 3
        );

        foodIcons[HALF] = loadIcon(
            Assets.HUD_FOOD_HALF, 4
        );

        foodIcons[FULL] = loadIcon(
            Assets.HUD_FOOD_FULL, 5
        );

        woodTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_WOOD)
        );

        woodTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        woodDrawable = new TextureRegionDrawable(
            new TextureRegion(woodTexture)
        );

        stoneTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_STONE)
        );

        stoneTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        berryTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_BERRY)
        );

        berryTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        berryDrawable = new TextureRegionDrawable(
            new TextureRegion(berryTexture)
        );

        axeTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_AXE)
        );
        axeTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );
        axeDrawable = new TextureRegionDrawable(
            new TextureRegion(axeTexture)
        );

        pickaxeTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_PICKAXE)
        );
        pickaxeTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );
        pickaxeDrawable = new TextureRegionDrawable(
            new TextureRegion(pickaxeTexture)
        );

        daggerTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_SWORD)
        );
        daggerTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );
        daggerDrawable = new TextureRegionDrawable(
            new TextureRegion(daggerTexture)
        );

        stoneDrawable = new TextureRegionDrawable(
            new TextureRegion(stoneTexture)
        );

        campfireTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_CAMPFIRE)
        );
        campfireTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );
        campfireDrawable = new TextureRegionDrawable(
            new TextureRegion(campfireTexture)
        );

        woodenFenceTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_WOODEN_FENCE)
        );
        woodenFenceTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );
        woodenFenceDrawable = new TextureRegionDrawable(
            new TextureRegion(woodenFenceTexture)
        );

        stoneWallTexture = new Texture(
            Gdx.files.internal(Assets.ITEM_STONE_WALL)
        );
        stoneWallTexture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );
        stoneWallDrawable = new TextureRegionDrawable(
            new TextureRegion(stoneWallTexture)
        );

        normalSlotTexture = createSlotTexture(false);
        selectedSlotTexture = createSlotTexture(true);

        normalSlot = new TextureRegionDrawable(
            new TextureRegion(normalSlotTexture)
        );
        selectedSlot = new TextureRegionDrawable(
            new TextureRegion(selectedSlotTexture)
        );

        Label.LabelStyle textStyle =
            new Label.LabelStyle(font, Color.WHITE);

        Table healthRow = new Table();
        Table hungerRow = new Table();

        for (int i = 0; i < ICON_COUNT; i++) {
            hearts[i] = new Image(heartIcons[FULL]);
            food[i] = new Image(foodIcons[FULL]);

            healthRow.add(hearts[i])
                .size(ICON_SIZE)
                .pad(0);

            hungerRow.add(food[i])
                .size(ICON_SIZE)
                .pad(0);
        }

        Table statsRow = new Table();
        statsRow.add(healthRow).left();
        statsRow.add().expandX();
        statsRow.add(hungerRow).right();

        Table hotbarRow = new Table();

        for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
            final int slotIndex = i;

            Table slot = new Table();
            slot.setBackground(normalSlot);
            slot.top();
            slotTables[i] = slot;

            Label number = new Label(
                Integer.toString(i + 1), textStyle
            );
            number.setFontScale(0.4f);
            itemLabels[i] = new Label("", textStyle);
            itemImages[i] = new Image();
            quantityLabels[i] = new Label("", textStyle);

            Stack slotContent = new Stack();

            Table iconLayer = new Table();
            iconLayer.add(itemImages[i])
                .size(24)
                .padBottom(4);

            slotContent.add(iconLayer);

            Table itemLayer = new Table();
            itemLayer.add(itemLabels[i]).center();

            slotContent.add(itemLayer);
            Table keyLayer = new Table();
            keyLayer.top().left();

            keyLayer.add(number)
                .padTop(1)
                .padLeft(2);

            slotContent.add(keyLayer);
            Table quantityLayer = new Table();
            quantityLayer.bottom().right();

            quantityLayer.add(quantityLabels[i])
                .padRight(2)
                .padBottom(1);
            slotContent.add(quantityLayer);
            slot.add(slotContent).grow();

            slot.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    if (stage.getKeyboardFocus() instanceof TextField) {
                        return;
                    }

                    inventory.selectSlot(slotIndex);
                }
            });

            hotbarRow.add(slot).size(SLOT_SIZE);

            if (i < Inventory.SLOT_COUNT - 1) {
                hotbarRow.add().width(SLOT_GAP);
            }
        }

        int hotbarWidth =
            Inventory.SLOT_COUNT * SLOT_SIZE
                + (Inventory.SLOT_COUNT - 1) * SLOT_GAP;

        Table content = new Table();

        content.add(statsRow)
            .width(hotbarWidth)
            .padBottom(6)
            .row();

        content.add(hotbarRow);

        Table anchor = new Table();
        anchor.setFillParent(true);
        anchor.bottom();
        anchor.add(content).padBottom(30);

        stage.addActor(anchor);

        refresh();
    }


    private Drawable loadIcon(String path, int index) {

        Pixmap source = new Pixmap(
            Gdx.files.internal(path)
        );

        Pixmap outlined = new Pixmap(
            source.getWidth() + 2,
            source.getHeight() + 2,
            Pixmap.Format.RGBA8888
        );

        outlined.setBlending(Pixmap.Blending.None);
        outlined.setColor(0, 0, 0, 0);
        outlined.fill();

        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {

                int pixel = source.getPixel(x, y);
                int alpha = pixel & 0xFF;

                if (alpha == 0) {
                    continue;
                }

                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        outlined.drawPixel(
                            x + 1 + dx,
                            y + 1 + dy,
                            0x000000FF
                        );
                    }
                }
            }
        }

        outlined.setBlending(Pixmap.Blending.SourceOver);
        outlined.drawPixmap(source, 1, 1);

        Texture texture = new Texture(outlined);

        texture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        iconTextures[index] = texture;

        source.dispose();
        outlined.dispose();

        return new TextureRegionDrawable(
            new TextureRegion(texture)
        );
    }


    public void render(float delta) {
        render(delta, true);
    }

    public void render(float delta, boolean allowHotbarInput) {
        if (allowHotbarInput) {
            for (int i = 0; i < NUMBER_KEYS.length; i++) {
                if (Gdx.input.isKeyJustPressed(NUMBER_KEYS[i])) {
                    inventory.selectSlot(i);
                }
            }
        }

        stage.act(delta);
        refresh();
        stage.draw();
    }

    private void refresh() {
        if (shownHealth != stats.getHealth()) {
            shownHealth = stats.getHealth();

            for (int i = 0; i < ICON_COUNT; i++) {
                hearts[i].setDrawable(
                    heartIcons[fillLevel(shownHealth - i * 2)]
                );
            }
        }

        if (shownHunger != stats.getHunger()) {
            shownHunger = stats.getHunger();

            for (int i = 0; i < ICON_COUNT; i++) {
                food[i].setDrawable(
                    foodIcons[fillLevel(
                        shownHunger - (ICON_COUNT - 1 - i) * 2
                    )]
                );
            }
        }

        if (shownSelected != inventory.getSelectedSlot()) {
            shownSelected = inventory.getSelectedSlot();

            for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
                slotTables[i].setBackground(
                    i == shownSelected
                        ? selectedSlot : normalSlot
                );
            }
        }

        if (shownRevision != inventory.getRevision()) {
            shownRevision = inventory.getRevision();

            for (int i = 0; i < Inventory.SLOT_COUNT; i++) {
                ItemStack item = inventory.getSlot(i);

                if (item == null) {
                    itemImages[i].setDrawable(null);
                    itemImages[i].setVisible(false);
                    itemLabels[i].setText("");
                    quantityLabels[i].setText("");
                    continue;
                }


                if ("wood".equals(item.itemId())) {

                    itemImages[i].setDrawable(woodDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("stone".equals(item.itemId())) {

                    itemImages[i].setDrawable(stoneDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("berry".equals(item.itemId())) {

                    itemImages[i].setDrawable(berryDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");
                } else if ("axe".equals(item.itemId())) {

                    itemImages[i].setDrawable(axeDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("pickaxe".equals(item.itemId())) {

                    itemImages[i].setDrawable(pickaxeDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("sword".equals(item.itemId())) {

                    itemImages[i].setDrawable(daggerDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("campfire".equals(item.itemId())) {

                    itemImages[i].setDrawable(campfireDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("wooden_fence".equals(item.itemId())) {

                    itemImages[i].setDrawable(woodenFenceDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                } else if ("stone_wall".equals(item.itemId())) {

                    itemImages[i].setDrawable(stoneWallDrawable);
                    itemImages[i].setVisible(true);
                    itemLabels[i].setText("");

                }else if ("raw_meat".equals(item.itemId())) {
                    this.itemImages[i].setDrawable(this.rawMeatDrawable);
                    this.itemImages[i].setVisible(true);
                    this.itemLabels[i].setText("");
                } else if ("leather".equals(item.itemId())) {
                    this.itemImages[i].setDrawable(this.leatherDrawable);
                    this.itemImages[i].setVisible(true);
                    this.itemLabels[i].setText("");
                } else {

                    itemImages[i].setDrawable(null);
                    itemImages[i].setVisible(false);

                    String name = item.itemId();
                    itemLabels[i].setText(
                        name.length() > 6
                            ? name.substring(0, 6)
                            : name
                    );
                }



                quantityLabels[i].setText(
                    item.quantity() > 1
                        ? Integer.toString(item.quantity())
                        : ""
                );
            }
        }
    }

    private static int fillLevel(int points) {
        if (points >= 2) return FULL;
        if (points == 1) return HALF;
        return EMPTY;
    }

    public Stage getStage() {
        return stage;
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    private static Texture createSlotTexture(boolean selected) {
        Pixmap map = new Pixmap(
            SLOT_SIZE, SLOT_SIZE, Pixmap.Format.RGBA8888
        );

        map.setColor(Color.valueOf(
            selected ? "E7BA55" : "647389"
        ));
        map.fill();

        map.setColor(Color.valueOf("1B2635"));
        map.fillRectangle(
            2, 2, SLOT_SIZE - 4, SLOT_SIZE - 4
        );

        map.setColor(Color.valueOf("2B3A4B"));
        map.fillRectangle(
            4, 4, SLOT_SIZE - 8, SLOT_SIZE - 8
        );

        Texture texture = new Texture(map);
        texture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        map.dispose();
        return texture;
    }

    @Override
    public void dispose() {
        stage.dispose();
        font.dispose();

        for (Texture texture : iconTextures) {
            if (texture != null) {
                texture.dispose();
            }
        }

        normalSlotTexture.dispose();
        selectedSlotTexture.dispose();
        if (woodTexture != null) {
            woodTexture.dispose();
        }

        if (stoneTexture != null) {
            stoneTexture.dispose();
        }

        if (berryTexture != null) {
            berryTexture.dispose();
        }

        axeTexture.dispose();
        pickaxeTexture.dispose();
        daggerTexture.dispose();

        campfireTexture.dispose();
        woodenFenceTexture.dispose();
        stoneWallTexture.dispose();
        if (this.rawMeatTexture != null) {
            this.rawMeatTexture.dispose();
        }
        if (this.leatherTexture != null) {
            this.leatherTexture.dispose();
        }
    }

}
