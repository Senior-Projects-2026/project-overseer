package com.projectoverseer.audio;

import com.badlogic.gdx.audio.Sound;
import com.projectoverseer.shared.world.ResourceGatheringRules;
import com.projectoverseer.shared.world.ResourceType;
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
        int[] equip = {0}, sword = {0}, punch = {0}, impact = {0}, hurt = {0};
        CombatAudio audio = new CombatAudio(sound(equip), sound(sword), sound(punch), sound(impact),
            sound(new int[1]), sound(new int[1]), sound(new int[1]),
            sound(new int[1]), sound(new int[1]), sound(new int[1]), sound(hurt));
        audio.attack("", 0, 0, 0, 0);
        assertEquals(1, punch[0]);
        assertEquals(0, impact[0]);
        audio.attack("sword", 0, 0, 0, 0);
        assertEquals(1, sword[0]);
        assertEquals(1, punch[0]);
        assertEquals(0, impact[0]);
        audio.impact(20, 0, 0, 0);
        assertEquals(1, impact[0]);
        assertEquals(0, hurt[0]);
        audio.hurt();
        assertEquals(1, hurt[0]);
        audio.impact(10000, 0, 0, 0);
        assertEquals(1, impact[0]);
        for (String item : new String[]{"axe", "pickaxe", "wood", "stone", "other"}) {
            int before = punch[0];
            audio.attack(item, 0, 0, 0, 0);
            assertEquals(item, before + 1, punch[0]);
        }
        assertEquals(1, sword[0]);
        assertEquals(1, impact[0]);
    }
    @Test public void rockBreakReplacesTheFinalHitAndRespectsDistance() {
        int[] hand = {0}, item = {0}, smash = {0};
        int required = ResourceGatheringRules.damageRequired(ResourceType.ROCK);
        Sound unused = sound(new int[1]);
        CombatAudio audio = new CombatAudio(unused, unused, unused, unused, unused, unused, unused,
            sound(hand), sound(item), sound(smash), unused);
        audio.rockHit(true, 1, 20, 0, 0, 0);
        assertEquals(1, hand[0]);
        assertEquals(0, item[0]);
        audio.rockHit(false, required - 1, 20, 0, 0, 0);
        assertEquals(1, item[0]);
        assertEquals(0, smash[0]);
        audio.rockHit(false, required + 1, 20, 0, 0, 0);
        audio.rockHit(true, required, 20, 0, 0, 0);
        audio.rockHit(true, required, 10000, 0, 0, 0);
        assertEquals(2, smash[0]);
        assertEquals(1, hand[0]);
        assertEquals(1, item[0]);
    }

    @Test public void treeHitsUseOnlyTheSelectedSoundWithinRange() {
        int[] hand = {0}, item = {0}, fall = {0};
        int required = ResourceGatheringRules.damageRequired(ResourceType.TREE);
        Sound unused = sound(new int[1]);
        CombatAudio audio = new CombatAudio(unused, unused, unused, unused, sound(hand), sound(item), sound(fall), unused, unused, unused, unused);
        audio.treeHit(true, required - 1, 20, 0, 0, 0);
        assertEquals(1, hand[0]);
        assertEquals(0, item[0]);
        assertEquals(0, fall[0]);
        audio.treeHit(false, required, 20, 0, 0, 0);
        assertEquals(1, fall[0]);
        audio.treeHit(false, required, 10000, 0, 0, 0);
        assertEquals(1, fall[0]);
        assertEquals(1, hand[0]);
        assertEquals(1, item[0]);
    }
}
