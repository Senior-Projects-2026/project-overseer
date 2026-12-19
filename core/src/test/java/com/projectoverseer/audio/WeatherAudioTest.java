package com.projectoverseer.audio;

import com.badlogic.gdx.audio.Music;
import com.projectoverseer.shared.world.WeatherType;
import java.lang.reflect.Proxy;
import org.junit.Test;
import static org.junit.Assert.*;

public class WeatherAudioTest {
    private static class Track {
        float volume;
        int starts;
        boolean playing;
        Music music = (Music) Proxy.newProxyInstance(Music.class.getClassLoader(),
            new Class<?>[]{Music.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getVolume": return volume;
                    case "setVolume": volume = (float) args[0]; break;
                    case "isPlaying": return playing;
                    case "play": playing = true; starts++; break;
                    case "stop": playing = false; break;
                }
                return null;
            });
    }

    @Test public void crossfadesOnceAndStopsOnClear() {
        Track rain = new Track(), wind = new Track();
        Track birds = new Track();
        Track crickets = new Track();
        WeatherAudio audio = new WeatherAudio(rain.music, wind.music, birds.music, crickets.music);
        audio.update(WeatherType.RAIN, false, true, 2f);
        float peak = rain.volume;
        audio.update(WeatherType.SNOW, false, true, 0.5f);
        assertTrue(rain.volume > 0 && rain.volume < peak);
        assertTrue(wind.volume > 0);
        audio.update(WeatherType.SNOW, false, true, 2f);
        assertFalse(rain.playing);
        assertEquals(1, wind.starts);
        assertEquals(0, birds.starts);
        audio.update(WeatherType.CLEAR, false, true, 2f);
        assertFalse(wind.playing);
        assertTrue(birds.playing);
        assertEquals(0, crickets.starts);
        audio.update(WeatherType.CLEAR, true, true, 2f);
        assertFalse(birds.playing);
        assertTrue(crickets.playing);
        audio.update(WeatherType.CLEAR, false, true, 2f);
        assertTrue(birds.playing);
        assertFalse(crickets.playing);
        audio.update(WeatherType.CLEAR, false, false, 2f);
        assertFalse(birds.playing);
        for (WeatherType weather : new WeatherType[]{WeatherType.RAIN, WeatherType.SNOW}) {
            audio.update(WeatherType.CLEAR, true, true, 2f);
            assertTrue(crickets.playing);
            audio.update(weather, true, true, 2f);
            assertFalse(crickets.playing);
        }
    }
}
