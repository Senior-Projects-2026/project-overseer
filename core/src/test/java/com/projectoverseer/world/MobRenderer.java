package com.projectoverseer.world;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.shared.Network.MobSnapshot;

/**
 * Renders wolf and bear animation frames from their 32px sprite sheets.
 */
public final class MobRenderer implements Disposable {
    private static final float SIZE = 32f;

    private final Texture wolf;
    private final TextureRegion[][] wolfFrames;
    private final Texture bear;
    private final TextureRegion[][] bearFrames;

    public MobRenderer() {
        wolf = new Texture("entities/wolf-sprites.png");
        wolf.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        wolfFrames = TextureRegion.split(wolf, 32, 32);

        bear = new Texture("entities/bear-sprites.png");
        bear.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        bearFrames = TextureRegion.split(bear, 32, 32);
    }

    public void render(SpriteBatch batch, Iterable<MobSnapshot> mobs) {
        if (mobs == null) return;
        for (MobSnapshot mob : mobs) {
            if (mob == null) continue;
            TextureRegion region = switch (mob.type == null ? "" : mob.type) {
                case "WOLF" -> frameFor(wolfFrames, mob.state);
                case "BEAR" -> frameFor(bearFrames, mob.state);
                default -> null;
            };
            if (region != null) {
                batch.draw(region, mob.x - SIZE / 2f, mob.y - SIZE / 2f, SIZE, SIZE);
            }
        }
    }

    private TextureRegion frameFor(TextureRegion[][] frames, String rawState) {
        if (frames.length == 0 || frames[0].length == 0) {
            return null;
        }
        int row = clampedRow(rowForState(rawState), frames.length);
        int frame = (int) (System.currentTimeMillis() / 120L % frames[row].length);
        return frames[row][frame];
    }

    static int rowForState(String rawState) {
        String state = rawState == null ? "IDLE" : rawState;
        return switch (state) {
            case "ATTACK" -> 12;
            case "HURT" -> 14;
            case "DEAD" -> 15;
            case "CHASE", "WANDER", "RETURN", "FLEE" -> 2;
            default -> 0;
        };
    }

    static int clampedRow(int desiredRow, int totalRows) {
        if (totalRows <= 0) return 0;
        return Math.max(0, Math.min(desiredRow, totalRows - 1));
    }

    @Override
    public void dispose() {
        wolf.dispose();
        bear.dispose();
    }
}
