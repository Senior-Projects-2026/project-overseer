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
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Renders wolf and bear animation frames from their 32px sprite sheets,
 * selecting directional rows and horizontal flipping from movement deltas.
 */
public final class MobRenderer implements Disposable {
    public static final float SIZE = 32f;
    private static final int FRAME_SIZE = 32;
    private static final float MOVE_EPSILON = 0.05f;
    private static final long ACTIVE_FRAME_MS = 120L;
    private static final long IDLE_FRAME_MS = 240L;

    public enum Facing {
        DOWN,
        UP,
        LEFT,
        RIGHT
    }

    private static final class TrackedMob {
        float lastX;
        float lastY;
        Facing facing = Facing.DOWN;
        boolean initialized;
    }

    private final Texture wolf;
    private final TextureRegion[][] wolfFrames;
    private final Texture bear;
    private final TextureRegion[][] bearFrames;
    private final Map<String, TrackedMob> trackedMobs = new HashMap<>();

    public MobRenderer() {
        wolf = loadCleanSpriteSheet(Assets.WOLF_SPRITESHEET);
        wolfFrames = TextureRegion.split(wolf, FRAME_SIZE, FRAME_SIZE);

        bear = loadCleanSpriteSheet(Assets.BEAR_SPRITESHEET);
        bearFrames = TextureRegion.split(bear, FRAME_SIZE, FRAME_SIZE);
    }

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
        Arrays.fill(visited, false);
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

        // Clear enclosed white pockets (e.g. between legs) disconnected from the border
        for (int ly = 0; ly < FRAME_SIZE; ly++) {
            for (int lx = 0; lx < FRAME_SIZE; lx++) {
                int rgba = pixmap.getPixel(originX + lx, originY + ly);
                int a = rgba & 0xFF;
                if (a == 0) continue;
                int r = (rgba >>> 24) & 0xFF;
                int g = (rgba >>> 16) & 0xFF;
                int b = (rgba >>> 8) & 0xFF;
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                if (min >= 220 && (max - min) <= 25) {
                    pixmap.drawPixel(originX + lx, originY + ly, 0x00000000);
                }
            }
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

        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        boolean isLightNeutral = min >= 145 && (max - min) <= 35;
        if (isLightNeutral) {
            queue.addLast(idx);
        }
    }

    public void retainIds(Set<String> activeIds) {
        if (activeIds == null || activeIds.isEmpty()) {
            trackedMobs.clear();
            return;
        }
        trackedMobs.keySet().retainAll(activeIds);
    }

    public void clearTracked() {
        trackedMobs.clear();
    }

    public void render(SpriteBatch batch, Iterable<MobSnapshot> mobs) {
        if (mobs == null) return;
        for (MobSnapshot mob : mobs) {
            renderOne(batch, mob);
        }
    }

    public void renderOne(SpriteBatch batch, MobSnapshot mob) {
        if (mob == null) return;
        TextureRegion[][] frames = switch (mob.type == null ? "" : mob.type) {
            case "WOLF" -> wolfFrames;
            case "BEAR" -> bearFrames;
            default -> null;
        };
        if (frames == null) return;

        Facing facing = resolveFacing(mob);
        TextureRegion region = frameFor(frames, mob.state, facing);
        if (region == null) return;

        float drawX = mob.x - SIZE / 2f;
        float drawY = mob.y - SIZE / 2f;

        if (facing == Facing.LEFT) {
            batch.draw(region, drawX + SIZE, drawY, -SIZE, SIZE);
        } else {
            batch.draw(region, drawX, drawY, SIZE, SIZE);
        }
    }

    private Facing resolveFacing(MobSnapshot mob) {
        if (mob.id == null) {
            return Facing.DOWN;
        }
        TrackedMob tracked = trackedMobs.computeIfAbsent(mob.id, k -> new TrackedMob());
        if (!tracked.initialized) {
            tracked.lastX = mob.x;
            tracked.lastY = mob.y;
            tracked.initialized = true;
            return tracked.facing;
        }

        float dx = mob.x - tracked.lastX;
        float dy = mob.y - tracked.lastY;
        if (Math.abs(dx) > MOVE_EPSILON || Math.abs(dy) > MOVE_EPSILON) {
            tracked.facing = facingFromDelta(dx, dy, tracked.facing);
            tracked.lastX = mob.x;
            tracked.lastY = mob.y;
        }
        return tracked.facing;
    }

    static Facing facingFromDelta(float dx, float dy, Facing fallback) {
        if (Math.abs(dx) <= MOVE_EPSILON && Math.abs(dy) <= MOVE_EPSILON) {
            return fallback == null ? Facing.DOWN : fallback;
        }
        if (Math.abs(dx) >= Math.abs(dy)) {
            return dx < 0f ? Facing.LEFT : Facing.RIGHT;
        }
        return dy > 0f ? Facing.UP : Facing.DOWN;
    }

    private TextureRegion frameFor(TextureRegion[][] frames, String rawState, Facing facing) {
        if (frames.length == 0 || frames[0].length == 0) {
            return null;
        }
        String state = rawState == null ? "IDLE" : rawState;
        int row = clampedRow(rowForStateAndFacing(state, facing), frames.length);
        int cols = frames[row].length;
        if ("DEAD".equals(state)) {
            return frames[row][cols - 1];
        }
        long frameDuration = "IDLE".equals(state) ? IDLE_FRAME_MS : ACTIVE_FRAME_MS;
        int frame = (int) (System.currentTimeMillis() / frameDuration % cols);
        return frames[row][frame];
    }

    static int rowForStateAndFacing(String rawState, Facing facing) {
        String state = rawState == null ? "IDLE" : rawState;
        Facing dir = facing == null ? Facing.DOWN : facing;
        return switch (state) {
            case "ATTACK" -> switch (dir) {
                case DOWN -> 12;
                case LEFT, RIGHT -> 13;
                case UP -> 14;
            };
            case "HURT" -> 14;
            case "DEAD" -> 15;
            case "CHASE", "WANDER", "RETURN", "FLEE" -> switch (dir) {
                case UP -> 7;
                case DOWN -> 1;
                case LEFT, RIGHT -> 2;
            };
            default -> switch (dir) {
                case UP -> 7;
                case LEFT, RIGHT -> 2;
                case DOWN -> 0;
            };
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
        trackedMobs.clear();
    }
}
