package com.projectoverseer.audio;

import com.badlogic.gdx.audio.Sound;
import java.lang.reflect.Proxy;
import org.junit.Test;
import static org.junit.Assert.*;

public class CombatAudioTest {
    private Sound sound(int[] calls) {
        return (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(),
            new Class<?>[]{Sound.class}, (proxy, method, args) -> {
                if (method.getName().equals("play")) { calls[0]++; return 1L; }
                return null;
            });
    }

    @Test public void swingsDoNotImplyHitsAndImpactIsPositional() {
        int[] equip = {0}, sword = {0}, punch = {0}, impact = {0};
        CombatAudio audio = new CombatAudio(sound(equip), sound(sword), sound(punch), sound(impact));
        audio.attack("", 0, 0, 0, 0);
        assertEquals(1, punch[0]);
        assertEquals(0, impact[0]);
        audio.attack("sword", 0, 0, 0, 0);
        assertEquals(1, sword[0]);
        assertEquals(1, punch[0]);
        assertEquals(0, impact[0]);
        audio.impact(20, 0, 0, 0);
        assertEquals(1, impact[0]);
        audio.impact(10000, 0, 0, 0);
        assertEquals(1, impact[0]);
        audio.attack("wood", 0, 0, 0, 0);
        assertEquals(1, punch[0]);
    }
}
