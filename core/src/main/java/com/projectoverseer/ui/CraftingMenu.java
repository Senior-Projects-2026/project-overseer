package com.projectoverseer.ui;

import java.util.Locale;
import java.util.StringJoiner;
import java.util.function.Consumer;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.ItemIconRegistry;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.shared.crafting.CraftingRecipe;
import com.projectoverseer.shared.crafting.Ingredient;

public final class CraftingMenu implements Disposable {

    private final Inventory inventory;
    private final Consumer<String> onCraft;
    private final Table root;
    private final BitmapFont font;
    private final Stage stage;

    private ScrollPane scrollPane;

    private final CraftingRecipe[] recipes = CraftingRecipe.values();
    private final TextButton[] craftButtons = new TextButton[recipes.length];
    private final Texture[] backgroundTextures = new Texture[6];

    public CraftingMenu(
        Stage stage,
        Inventory inventory,
        ItemIconRegistry itemIcons,
        Consumer<String> onCraft
    ) {
        this.stage = stage;
        this.inventory = inventory;
        this.onCraft = onCraft;

        font = new BitmapFont();
        font.getData().setScale(0.85f);

        Label.LabelStyle titleStyle =
            new Label.LabelStyle(font, Color.WHITE);

        Label.LabelStyle costStyle =
            new Label.LabelStyle(font, Color.valueOf("BFC9D8"));

        Drawable overlay = createBackground(0, "000000B8");
        Drawable panelBackground = createBackground(1, "1B2635FF");
        Drawable rowBackground = createBackground(2, "2A394CFF");

        TextButton.TextButtonStyle buttonStyle =
            new TextButton.TextButtonStyle();

        buttonStyle.up = createBackground(3, "45617EFF");
        buttonStyle.down = createBackground(4, "30465FFF");
        buttonStyle.disabled = createBackground(5, "343B45FF");
        buttonStyle.font = font;
        buttonStyle.fontColor = Color.WHITE;
        buttonStyle.disabledFontColor = Color.GRAY;

        root = new Table();
        root.setFillParent(true);
        root.setBackground(overlay);
        root.setVisible(false);

        Table panel = new Table();
        panel.setBackground(panelBackground);
        panel.pad(12);

        Label title = new Label("CRAFTING", titleStyle);

        panel.add(title)
            .padBottom(10)
            .row();

        Table recipeList = new Table();
        recipeList.defaults().padBottom(5);

        for (int i = 0; i < recipes.length; i++) {

            CraftingRecipe recipe = recipes[i];

            Image icon = new Image(
                itemIcons.drawable(recipe.result())
            );

            String titleText =
                recipe.result().displayName().toUpperCase(Locale.ROOT);

            if (recipe.resultQuantity() > 1) {
                titleText += " x" + recipe.resultQuantity();
            }

            Label name = new Label(titleText, titleStyle);
            Label cost = new Label(formatCost(recipe), costStyle);

            name.setWrap(true);
            cost.setWrap(true);

            Table information = new Table();
            information.add(name).growX().row();
            information.add(cost).growX();

            TextButton craftButton = new TextButton(
                "Craft",
                buttonStyle
            );

            craftButtons[i] = craftButton;

            craftButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    if (!craftButton.isDisabled()) {
                        onCraft.accept(recipe.getItemId());
                    }
                }
            });

            Table row = new Table();
            row.setBackground(rowBackground);

            row.add(icon)
                .size(30)
                .padLeft(8)
                .padRight(10);

            row.add(information)
                .growX()
                .padRight(6);

            row.add(craftButton)
                .size(65, 28)
                .padRight(8);

            recipeList.add(row)
                .width(295)
                .minHeight(56)
                .row();
        }

        scrollPane = new ScrollPane(recipeList);
        scrollPane.setFadeScrollBars(false);
        scrollPane.setScrollingDisabled(true, false);
        scrollPane.setOverscroll(false, false);
        scrollPane.setScrollbarsOnTop(true);

        panel.add(scrollPane)
            .width(315)
            .height(260);

        root.add(panel);
        stage.addActor(root);

        refresh();
    }

    public void toggle() {
        if (root.isVisible()) {
            hide();
        } else {
            show();
        }
    }

    public void show() {
        refresh();
        root.setVisible(true);
        root.toFront();
        stage.setScrollFocus(scrollPane);
    }

    public void hide() {
        root.setVisible(false);

        if (stage.getScrollFocus() == scrollPane) {
            stage.setScrollFocus(null);
        }
    }

    public boolean isOpen() {
        return root.isVisible();
    }

    private static String formatCost(CraftingRecipe recipe) {
        StringJoiner cost = new StringJoiner(" + ");

        for (Ingredient ingredient : recipe.ingredients()) {
            cost.add(
                ingredient.quantity()
                    + " "
                    + ingredient.type().displayName()
            );
        }

        return cost.toString();
    }

    public void refresh() {
        for (int i = 0; i < recipes.length; i++) {
            craftButtons[i].setDisabled(
                !inventory.canCraft(recipes[i])
            );
        }
    }

    private Drawable createBackground(int index, String color) {

        Pixmap pixmap = new Pixmap(
            1, 1, Pixmap.Format.RGBA8888
        );

        pixmap.setColor(Color.valueOf(color));
        pixmap.fill();

        Texture texture = new Texture(pixmap);
        backgroundTextures[index] = texture;

        pixmap.dispose();

        return new TextureRegionDrawable(
            new TextureRegion(texture)
        );
    }

    @Override
    public void dispose() {
        root.remove();

        for (Texture texture : backgroundTextures) {
            if (texture != null) {
                texture.dispose();
            }
        }

        font.dispose();
    }
}
