package com.projectoverseer.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.WorldResource;
import com.projectoverseer.world.TileRenderer;
import java.util.List;

public final class CampfireAudio implements Disposable {
    private final Music fire;
    private final float range = Math.max(1f, ClientConfig.getFloat("audio.campfire.range", 256f));
    private final float volume = Math.clamp(ClientConfig.getFloat("audio.sfx.volume", 1f), 0f, 1f)
        * Math.clamp(ClientConfig.getFloat("audio.campfire.volume", 0.55f), 0f, 1f);
    private float delay;

    public CampfireAudio() {
        this(Gdx.audio.newMusic(Gdx.files.internal(Assets.SFX_CAMPFIRE)));
    }

    CampfireAudio(Music fire) {
        this.fire = fire;
        fire.setLooping(true);
    }

    public void update(List<Chunk> chunks, float x, float y, float delta) {
        delay -= delta;
        if (delay > 0f || volume == 0f) return;
        delay = 0.1f;
        float nearest = range * range;
        float pan = 0f;
        int size = Chunk.SIZE * TileRenderer.TILE_SIZE;
        for (Chunk chunk : chunks) {
            float left = chunk.getChunkX() * (float) size;
            float bottom = chunk.getChunkY() * (float) size;
            if (left > x + range || left + size < x - range
                || bottom > y + range || bottom + size < y - range) continue;
            for (WorldResource resource : chunk.getResources()) {
                if (resource.type() != ResourceType.CAMPFIRE || resource.count() <= 0) continue;
                float dx = (resource.tileX() + 0.5f) * TileRenderer.TILE_SIZE - x;
                float dy = (resource.tileY() + 0.5f) * TileRenderer.TILE_SIZE - y;
                float squared = dx * dx + dy * dy;
                if (squared < nearest) {
                    nearest = squared;
                    pan = dx / range;
                }
            }
        }
        if (nearest >= range * range) {
            if (fire.isPlaying()) fire.stop();
            return;
        }
        fire.setPan(pan, volume * (1f - (float) Math.sqrt(nearest) / range));
        if (!fire.isPlaying()) fire.play();
    }

    public void stop() {
        delay = 0f;
        if (fire.isPlaying()) fire.stop();
    }

    @Override public void dispose() { fire.dispose(); }
}
