package com.projectoverseer.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.TileType;
import com.projectoverseer.world.TileRenderer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FootstepAudio implements Disposable {
    private final Sound grass;
    private final Map<Integer, Float> distances = new HashMap<>();
    private final float stride = Math.max(1f, ClientConfig.getFloat("audio.footsteps.stride", 30f));
    private final float volume = MathUtils.clamp(ClientConfig.getFloat("audio.sfx.volume", 1f), 0f, 1f)
        * MathUtils.clamp(ClientConfig.getFloat("audio.footsteps.volume", 0.45f), 0f, 1f);
    private final float range = Math.max(1f, ClientConfig.getFloat("audio.sfx.range", 500f));

    public FootstepAudio() {
        this(Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_FOOTSTEP_GRASS)));
    }

    FootstepAudio(Sound grass) { this.grass = grass; }

    /** Measure only movement during update, excluding network corrections and respawns. */
    public void update(int id, float beforeX, float beforeY, float x, float y, boolean walking,
                       List<Chunk> chunks, float listenerX, float listenerY) {
        float dx = x - beforeX;
        float dy = y - beforeY;
        float moved = (float) Math.sqrt(dx * dx + dy * dy);
        if (!walking || moved > stride * 3 || !onGrass(x + 16f, y + 8f, chunks)) {
            distances.remove(id);
            return;
        }
        // Interpolation can finish before the next network packet arrives.
        // Keep progress across those stationary frames without playing a sound.
        if (moved <= 0.001f) return;
        float distance = distances.getOrDefault(id, 0f) + moved;
        if (distance >= stride) {
            float offsetX = x - listenerX;
            float offsetY = y - listenerY;
            float separation = (float) Math.sqrt(offsetX * offsetX + offsetY * offsetY);
            float gain = volume * Math.max(0f, 1f - separation / range);
            if (gain > 0f) grass.play(gain, 1f, MathUtils.clamp(offsetX / range, -1f, 1f));
            distance %= stride;
        }
        distances.put(id, distance);
    }

    private boolean onGrass(float x, float y, List<Chunk> chunks) {
        int tileX = (int) Math.floor(x / TileRenderer.TILE_SIZE);
        int tileY = (int) Math.floor(y / TileRenderer.TILE_SIZE);
        for (Chunk chunk : chunks) {
            if (chunk.getChunkX() == Chunk.chunkCoordinate(tileX) && chunk.getChunkY() == Chunk.chunkCoordinate(tileY)) {
                return chunk.getTile(Chunk.localCoordinate(tileX), Chunk.localCoordinate(tileY)) == TileType.GRASS;
            }
        }
        return false;
    }

    public void forget(int id) { distances.remove(id); }
    public void reset() { distances.clear(); grass.stop(); }
    @Override public void dispose() { grass.dispose(); }
}
