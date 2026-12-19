package com.projectoverseer.audio;

import com.badlogic.gdx.audio.Music;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.TileType;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class CampfireAudioTest {
    private boolean playing;
    private float pan, gain;

    @Test public void followsNearestLitFireAndStopsOutsideRange() {
        Music music = (Music) Proxy.newProxyInstance(Music.class.getClassLoader(),
            new Class<?>[]{Music.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "isPlaying": return playing;
                    case "play": playing = true; break;
                    case "stop": playing = false; break;
                    case "setPan": pan = (float) args[0]; gain = (float) args[1]; break;
                }
                return null;
            });
        CampfireAudio audio = new CampfireAudio(music);
        Chunk chunk = new Chunk(0, 0, TileType.GRASS);
        chunk.setResource(0, 0, ResourceType.CAMPFIRE, 1);
        chunk.setResource(4, 0, ResourceType.CAMPFIRE, 1);
        audio.update(List.of(chunk), 48, 16, 1);
        assertTrue(playing && pan < 0);
        float near = gain;
        chunk.setResource(0, 0, ResourceType.CAMPFIRE, 0);
        audio.update(List.of(chunk), 48, 16, 1);
        assertTrue(playing && pan > 0 && gain < near);
        audio.update(List.of(chunk), 1000, 16, 1);
        assertFalse(playing);
        audio.update(List.of(chunk), 48, 16, 1);
        assertTrue(playing);
        chunk.removeResource(4, 0);
        audio.update(List.of(chunk), 48, 16, 1);
        assertFalse(playing);
    }
}
