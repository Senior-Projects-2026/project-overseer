package com.projectoverseer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.projectoverseer.Assets;

import java.util.HashMap;
import java.util.Map;

public class Fauna {
    private static final Map<String, Texture> TEXTURE_CACHE = new HashMap<>();

    private final String id;
    private final String type;
    private float x;
    private float y;
    private float health;
    private float maxHealth;
    private float startX;
    private float startY;
    private float targetX;
    private float targetY;
    private float interpElapsed = 0f;
    private boolean interpolating = false;
    private int direction;
    private boolean moving;
    private float stateTime = 0f;

    private final Texture sheet;
    private final Animation<TextureRegion>[] idleAnims;
    private final Animation<TextureRegion>[] moveAnims;

    @SuppressWarnings("unchecked")
    public Fauna(String id, String type, float x, float y, int direction) {
        this.id = id;
        this.type = type;
        this.x = x;
        this.y = y;
        this.direction = MathUtils.clamp(direction, 0, 3);

        String assetPath = "squirrel".equals(type)
            ? Assets.SQUIRREL_SPRITESHEET
            : Assets.RABBIT_SPRITESHEET;

        this.sheet = TEXTURE_CACHE.computeIfAbsent(assetPath, path -> {
            Texture texture = new Texture(path);
            texture.setFilter(
                Texture.TextureFilter.Nearest,
                Texture.TextureFilter.Nearest
            );
            return texture;
        });

        TextureRegion[][] grid = TextureRegion.split(
            sheet,
            sheet.getWidth() / 6,
            sheet.getHeight() / 11
        );

        idleAnims = new Animation[4];
        moveAnims = new Animation[4];

        for (int dir = 0; dir < 4; dir++) {
            idleAnims[dir] = new Animation<>(0.18f, grid[dir]);
            moveAnims[dir] = new Animation<>(0.10f, grid[dir + 4]);
        }
    }

    public void setNetworkState(
        float newX,
        float newY,
        int direction,
        boolean moving
    ) {
        this.startX = this.x;
        this.startY = this.y;
        this.targetX = newX;
        this.targetY = newY;
        this.interpElapsed = 0f;
        this.interpolating = true;
        this.direction = MathUtils.clamp(direction, 0, 3);
        this.moving = moving;
    }

    public void update(float dt) {
        stateTime += dt;

        if (interpolating) {
            interpElapsed += dt;
            float alpha = Math.min(1f, interpElapsed / 0.1f);

            x = MathUtils.lerp(startX, targetX, alpha);
            y = MathUtils.lerp(startY, targetY, alpha);

            if (alpha >= 1f) {
                interpolating = false;
            }
        }
    }

    public void render(SpriteBatch batch) {
        Animation<TextureRegion> anim = moving
            ? moveAnims[direction]
            : idleAnims[direction];

        TextureRegion frame = anim.getKeyFrame(stateTime, true);
        batch.draw(frame, x, y, 24f, 24f);
    }

    public void setHealth(float health, float maxHealth) {
        this.maxHealth = Math.max(0f, maxHealth);
        this.health = Math.max(0f, Math.min(health, this.maxHealth));
    }

    public String getId() {
        return id;
    }

    public float getY() {
        return y;
    }

    public String getType() {
        return type;
    }

    public float getX() {
        return x;
    }
    
    public float getHealth() {
        return health;
    }

    public float getMaxHealth() {
        return maxHealth;
    }

    /**
     * Disposes all shared spritesheet textures.
     * Must be called when the client shuts down.
     */
    public static void disposeCachedTextures() {
        for (Texture texture : TEXTURE_CACHE.values()) {
            texture.dispose();
        }

        TEXTURE_CACHE.clear();
    }
}
