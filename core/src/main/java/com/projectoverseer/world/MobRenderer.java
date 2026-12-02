package com.projectoverseer.world;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.shared.Network.MobSnapshot;

/**
 * Renders wolf animation frames from the 32px sheet and retains a compact
 * fallback bear silhouette until bear artwork is supplied.
 */
public final class MobRenderer implements Disposable {
    private static final float SIZE = 32f;

    private final Texture wolf;
    private final TextureRegion[][] wolfFrames;
    private final Texture bear = createBearTexture();

    public MobRenderer() {
        wolf = new Texture("entities/wolf-sprites.png");
        wolf.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        wolfFrames = TextureRegion.split(wolf, 32, 32);
    }

    /** Caller owns the begun batch configured with the world camera projection. */
    public void render(SpriteBatch batch, Iterable<MobSnapshot> mobs) {
        for (MobSnapshot mob : mobs) {
            if ("WOLF".equals(mob.type)) {
                batch.draw(wolfFrame(mob), mob.x - SIZE / 2f, mob.y - SIZE / 2f, SIZE, SIZE);
            } else if ("BEAR".equals(mob.type)) {
                batch.draw(bear, mob.x - SIZE / 2f, mob.y - SIZE / 2f, SIZE, SIZE);
            }
        }
    }

    private TextureRegion wolfFrame(MobSnapshot mob) {
        int row = switch (mob.state) {
            case "ATTACK" -> 4;
            case "HURT" -> 6;
            case "DEAD" -> 8;
            case "CHASE", "WANDER", "RETURN", "FLEE" -> 2;
            default -> 0;
        };
        int frame = (int) (System.currentTimeMillis() / 120L % wolfFrames[row].length);
        return wolfFrames[row][frame];
    }

    private static Texture createBearTexture() {
        Pixmap pixmap = new Pixmap(32, 32, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        pixmap.setColor(0f, 0f, 0f, 0f);
        pixmap.fill();
        pixmap.setBlending(Pixmap.Blending.SourceOver);
        pixmap.setColor(0.36f, 0.20f, 0.10f, 1f);
        pixmap.fillCircle(16, 15, 11);
        pixmap.fillCircle(23, 20, 7);
        pixmap.fillCircle(19, 26, 4);
        pixmap.fillCircle(28, 26, 4);
        pixmap.setColor(0.72f, 0.53f, 0.31f, 1f);
        pixmap.fillCircle(26, 17, 3);
        pixmap.setColor(0f, 0f, 0f, 1f);
        pixmap.fillCircle(27, 21, 1);
        pixmap.fillRectangle(7, 3, 5, 7);
        pixmap.fillRectangle(20, 3, 5, 7);
        return texture(pixmap);
    }

    private static Texture texture(Pixmap pixmap) {
        Texture texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pixmap.dispose();
        return texture;
    }

    @Override
    public void dispose() {
        wolf.dispose();
        bear.dispose();
    }
}
