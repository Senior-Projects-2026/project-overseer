package com.projectoverseer.world;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.shared.Network.MobSnapshot;

import java.util.ArrayDeque;

/**
 * Renders wolf and bear animation frames from their 32px sprite sheets.
 */
public final class MobRenderer implements Disposable {
    public static final float SIZE = 32f;
    private static final int FRAME_SIZE = 32;

    private final Texture wolf;
    private final TextureRegion[][] wolfFrames;
    private final Texture bear;
    private final TextureRegion[][] bearFrames;

    public MobRenderer() {
        wolf = loadCleanSpriteSheet(Assets.WOLF_SPRITESHEET);
        wolfFrames = TextureRegion.split(wolf, FRAME_SIZE, FRAME_SIZE);

        bear = loadCleanSpriteSheet(Assets.BEAR_SPRITESHEET);
        bearFrames = TextureRegion.split(bear, FRAME_SIZE, FRAME_SIZE);
    }

    /**
     * Loads a sprite sheet and strips any residual white/light-gray anti-aliased
     * background halo outside the dark pixel-art outline via per-tile flood fill.
     */
    private static Texture loadCleanSpriteSheet(String internalPath) {
        Pixmap raw = new Pixmap(Gdx.files.internal(internalPath));
        Pixmap clean = new Pixmap(raw.getWidth(), raw.getHeight(), Pixmap.Format.RGBA8888);
        clean.setBlending(Pixmap.Blending.None);
        clean.drawPixmap(raw, 0, 0);
        raw.dispose();

        int cols = clean.getWidth() / FRAME_SIZE;
        int rows = clean.getHeight() / FRAME_SIZE;
        boolean[] visited = new boolean[FRAME_SIZE * FRAME_SIZE];
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                stripTileBackground(clean, c * FRAME_SIZE, r * FRAME_SIZE, visited, queue);
            }
        }

        Texture texture = new Texture(clean);
        clean.dispose();
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        return texture;
    }

    private static void stripTileBackground(
        Pixmap pixmap,
        int originX,
        int originY,
        boolean[] visited,
        ArrayDeque<Integer> queue
    ) {
        java.util.Arrays.fill(visited, false);
        queue.clear();

        for (int x = 0; x < FRAME_SIZE; x++) {
            tryEnqueue(pixmap, originX, originY, x, 0, visited, queue);
            tryEnqueue(pixmap, originX, originY, x, FRAME_SIZE - 1, visited, queue);
        }
        for (int y = 0; y < FRAME_SIZE; y++) {
            tryEnqueue(pixmap, originX, originY, 0, y, visited, queue);
            tryEnqueue(pixmap, originX, originY, FRAME_SIZE - 1, y, visited, queue);
        }

        while (!queue.isEmpty()) {
            int idx = queue.removeFirst();
            int lx = idx % FRAME_SIZE;
            int ly = idx / FRAME_SIZE;
            pixmap.drawPixel(originX + lx, originY + ly, 0x00000000);

            if (lx > 0) tryEnqueue(pixmap, originX, originY, lx - 1, ly, visited, queue);
            if (lx + 1 < FRAME_SIZE) tryEnqueue(pixmap, originX, originY, lx + 1, ly, visited, queue);
            if (ly > 0) tryEnqueue(pixmap, originX, originY, lx, ly - 1, visited, queue);
            if (ly + 1 < FRAME_SIZE) tryEnqueue(pixmap, originX, originY, lx, ly + 1, visited, queue);
        }
    }

    private static void tryEnqueue(
        Pixmap pixmap,
        int originX,
        int originY,
        int lx,
        int ly,
        boolean[] visited,
        ArrayDeque<Integer> queue
    ) {
        int idx = ly * FRAME_SIZE + lx;
        if (visited[idx]) return;
        visited[idx] = true;

        int rgba = pixmap.getPixel(originX + lx, originY + ly);
        int a = rgba & 0xFF;
        if (a == 0) {
            queue.addLast(idx);
            return;
        }
        int r = (rgba >>> 24) & 0xFF;
        int g = (rgba >>> 16) & 0xFF;
        int b = (rgba >>> 8) & 0xFF;

        // Strip bright neutral/white halo pixels while stopping at the dark sprite outline
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        boolean isLightNeutral = min >= 145 && (max - min) <= 35;
        if (isLightNeutral) {
            queue.addLast(idx);
        }
    }

    public void render(SpriteBatch batch, Iterable<MobSnapshot> mobs) {
        if (mobs == null) return;
        for (MobSnapshot mob : mobs) {
            renderOne(batch, mob);
        }
    }

    public void renderOne(SpriteBatch batch, MobSnapshot mob) {
        if (mob == null) return;
        TextureRegion region = switch (mob.type == null ? "" : mob.type) {
            case "WOLF" -> frameFor(wolfFrames, mob.state);
            case "BEAR" -> frameFor(bearFrames, mob.state);
            default -> null;
        };
        if (region != null) {
            batch.draw(region, mob.x - SIZE / 2f, mob.y - SIZE / 2f, SIZE, SIZE);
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
