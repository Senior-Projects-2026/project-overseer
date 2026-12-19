package com.projectoverseer.audio;

import com.badlogic.gdx.audio.Sound;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.TileType;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class FootstepAudioTest {
    @Test public void packetGapsPreserveStrideWithoutPlayingWhileStationary() {
        int[] plays = {0};
        Sound sound = (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(),
            new Class<?>[]{Sound.class}, (proxy, method, args) -> {
                if (method.getName().equals("play")) { plays[0]++; return 1L; }
                return null;
            });
        FootstepAudio audio = new FootstepAudio(sound);
        List<Chunk> chunks = List.of(new Chunk(0, 0, TileType.GRASS));
        for (int x = 0; x < 30; x += 5) {
            audio.update(2, x, 0, x + 5, 0, true, chunks, 0, 0);
            int beforeGap = plays[0];
            audio.update(2, x + 5, 0, x + 5, 0, true, chunks, 0, 0);
            assertEquals(beforeGap, plays[0]);
        }
        assertEquals(1, plays[0]);
        audio.update(2, 30, 0, 60, 0, true, chunks, 1000, 0);
        assertEquals("Distant footsteps must be inaudible", 1, plays[0]);
    }
}
