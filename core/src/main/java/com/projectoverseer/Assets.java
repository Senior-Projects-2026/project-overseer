package com.projectoverseer;

/**
 * Centralized asset path constants for textures and audio files in the client module.
 */
public final class Assets {
    private Assets() {}

    // --- Entities ---
    public static final String PLAYER_SPRITESHEET = "player.png";
    public static final String WOLF_SPRITESHEET = "entities/wolf-sprites.png";
    public static final String BEAR_SPRITESHEET = "entities/bear-sprites.png";

    // --- Items ---
    public static final String ITEM_AXE = "ui/items/axe.png";
    public static final String ITEM_PICKAXE = "ui/items/pickaxe.png";
    public static final String ITEM_SWORD = "ui/items/dagger.png";
    public static final String ITEM_WOOD = "ui/items/wood.png";
    public static final String ITEM_STONE = "ui/items/stone.png";
    public static final String ITEM_BERRY = "ui/items/berry.png";
    public static final String ITEM_CAMPFIRE = "ui/items/campfire.png";
    public static final String ITEM_WOODEN_FENCE = "ui/items/fence.png";
    public static final String ITEM_STONE_WALL = "ui/items/stone_wall.png";

    // --- HUD ---
    public static final String HUD_HEART_EMPTY = "ui/hud/health/container.png";
    public static final String HUD_HEART_HALF = "ui/hud/health/half.png";
    public static final String HUD_HEART_FULL = "ui/hud/health/full.png";
    public static final String HUD_FOOD_EMPTY = "ui/hud/hunger/food_empty.png";
    public static final String HUD_FOOD_HALF = "ui/hud/hunger/food_half.png";
    public static final String HUD_FOOD_FULL = "ui/hud/hunger/food_full.png";

    // --- World ---
    public static final String WORLD_TREE = "world/tree.png";
    public static final String WORLD_ROCK_1 = "world/rock-1.png";
    public static final String WORLD_ROCK_2 = "world/rock-2.png";
    public static final String WORLD_ROCK_3 = "world/rock-3.png";
    public static final String WORLD_BERRY_BUSH = "world/berry_bush.png";
    public static final String WORLD_BUSH = "world/bush.png";
    public static final String WORLD_CAMPFIRE = "world/campfire.png";
    public static final String WORLD_CAMPFIRE_EXTINGUISHED = "world/campfire_extinguished.png";

    // --- Audio ---
    public static final String SFX_TREE_PUNCH = "sounds/sfx/tree_punch.wav";
    public static final String SFX_PLAYER_HURT = "sounds/sfx/player_hurt.ogg";
    public static final String SFX_PLAYER_DEATH = "sounds/sfx/player_death.wav";
    public static final String SFX_ROCK_PUNCH = "sounds/sfx/rock_punch.wav";
    public static final String SFX_ROCK_ITEM = "sounds/sfx/rock_item.wav";
    public static final String SFX_ROCK_BREAK = "sounds/sfx/rock_break.wav";
    public static final String SFX_TREE_FALL = "sounds/sfx/tree_fall.wav";
    public static final String SFX_TREE_ITEM = "sounds/sfx/tree_item.wav";
    public static final String MUSIC_MENU = "sounds/background/menu_background.mp3";
    public static final String MUSIC_RESPAWN = "sounds/background/respawn.wav";
    public static final String SFX_SWORD_EQUIP = "sounds/sfx/sword_equip.mp3";
    public static final String SFX_FOOTSTEP_GRASS = "sounds/sfx/footstep_grass_000.ogg";
    public static final String SFX_SWORD_SWING = "sounds/sfx/sword_swing.mp3";
    public static final String SFX_PUNCH = "sounds/sfx/punch.mp3";
    public static final String SFX_PLAYER_IMPACT = "sounds/sfx/player_impact.mp3";
    public static final String SFX_MENU_CLICK = "sounds/sfx/menu_click.mp3";
    public static final String SFX_MENU_HOVER = "sounds/sfx/menu_button_hover.mp3";

    // --- Weather ---
    public static final String SFX_CRICKETS = "sounds/sfx/crickets.wav";
    public static final String SFX_BIRDS = "sounds/sfx/forest_birds.wav";
    public static final String SFX_CAMPFIRE = "sounds/sfx/campfire.wav";
    public static final String SFX_RAIN = "sounds/sfx/rain.wav";
    public static final String SFX_SNOW_WIND = "sounds/sfx/snow_wind.wav";
    public static final String WORLD_RAIN_SHEET = "world/rain_sheet.png";
    public static final String WORLD_SNOW_SHEET = "world/snow_sheet.png";
}
