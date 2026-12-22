package com.projectoverseer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.shared.items.ItemType;

import java.util.EnumMap;

public final class ItemIconRegistry implements Disposable {

    private final EnumMap<ItemType, TextureRegionDrawable> icons =
        new EnumMap<>(ItemType.class);

    public ItemIconRegistry() {
        try {
            for (ItemType type : ItemType.values()) {
                Texture texture = new Texture(Gdx.files.internal(pathFor(type)));
                icons.put(type, new TextureRegionDrawable(new TextureRegion(texture)));
                texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            }
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
    }

    private static String pathFor(ItemType type) {
        return switch (type) {
            case WOOD -> Assets.ITEM_WOOD;
            case STONE -> Assets.ITEM_STONE;
            case BERRY -> Assets.ITEM_BERRY;
            case AXE -> Assets.ITEM_AXE;
            case PICKAXE -> Assets.ITEM_PICKAXE;
            case SWORD -> Assets.ITEM_SWORD;
            case CAMPFIRE -> Assets.ITEM_CAMPFIRE;
            case WOODEN_FENCE -> Assets.ITEM_WOODEN_FENCE;
            case STONE_WALL -> Assets.ITEM_STONE_WALL;
            case FENCE_GATE -> Assets.ITEM_FENCE_GATE;
            case LIGHTER -> Assets.ITEM_LIGHTER;
            case FURNACE -> Assets.ITEM_FURNACE;
            case COAL -> Assets.ITEM_COAL;
            case TORCH -> Assets.ITEM_TORCH;
        };
    }

    public Drawable drawable(ItemType type) {
        return icons.get(type);
    }

    public Texture texture(ItemType type) {
        return icons.get(type).getRegion().getTexture();
    }

    @Override
    public void dispose() {
        for (ItemType type : icons.keySet()) {
            texture(type).dispose();
        }
        icons.clear();
    }
}
