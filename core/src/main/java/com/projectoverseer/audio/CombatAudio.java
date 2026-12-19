package com.projectoverseer.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.projectoverseer.shared.world.ResourceGatheringRules;
import com.projectoverseer.shared.world.ResourceType;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import java.util.HashMap;
import java.util.Map;

/** Client-side combat and gathering sounds; attack playback follows server acceptance. */
public final class CombatAudio implements Disposable {
    private final Sound equip, swing, punch, impact, treePunch, treeItem, treeFall;
    private final Sound rockPunch, rockItem, rockBreak, hurt;
    private final float hurtVolume = MathUtils.clamp(ClientConfig.getFloat("audio.hurt.volume", 0.65f), 0f, 1f);
    private final float rockVolume = MathUtils.clamp(ClientConfig.getFloat("audio.rock.hit.volume", 0.3f), 0f, 1f);
    private final float rockPunchVolume = MathUtils.clamp(ClientConfig.getFloat("audio.rock.punch.volume", 0.85f), 0f, 1f);
    private final float breakVolume = MathUtils.clamp(ClientConfig.getFloat("audio.rock.break.volume", 0.35f), 0f, 1f);
    private final float fallVolume = MathUtils.clamp(ClientConfig.getFloat("audio.tree.fall.volume", 0.12f), 0f, 1f);
    private final Map<Integer, String> heldItems = new HashMap<>();
    private final float volume = MathUtils.clamp(ClientConfig.getFloat("audio.sfx.volume", 1f), 0f, 1f);
    private final float range = Math.max(1f, ClientConfig.getFloat("audio.sfx.range", 500f));

    public CombatAudio() {
        this(Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_SWORD_EQUIP)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_SWORD_SWING)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_PUNCH)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_PLAYER_IMPACT)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_TREE_PUNCH)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_TREE_ITEM)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_TREE_FALL)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_ROCK_PUNCH)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_ROCK_ITEM)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_ROCK_BREAK)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_PLAYER_HURT)));
    }

    CombatAudio(Sound equip, Sound swing, Sound punch, Sound impact, Sound treePunch, Sound treeItem, Sound treeFall,
                Sound rockPunch, Sound rockItem, Sound rockBreak, Sound hurt) {
        this.hurt = hurt;
        this.rockPunch = rockPunch;
        this.rockItem = rockItem;
        this.rockBreak = rockBreak;
        this.treeFall = treeFall;
        this.treePunch = treePunch;
        this.treeItem = treeItem;
        this.equip = equip; this.swing = swing; this.punch = punch; this.impact = impact;
    }

    public void heldItem(int id, String item, boolean local, float x, float y, float listenerX, float listenerY) {
        String previous = heldItems.put(id, item == null ? "" : item);
        // A remote player's first snapshot describes existing equipment, not a new equip action.
        if ("sword".equals(item) && !"sword".equals(previous) && (local || previous != null)) {
            play(equip, x, y, listenerX, listenerY);
        }
    }

    public void attack(String item, float x, float y, float listenerX, float listenerY) {
        play("sword".equals(item) ? swing : punch, x, y, listenerX, listenerY);
    }

    public void treeHit(boolean emptyHand, int hitCount, float x, float y, float listenerX, float listenerY) {
        play(emptyHand ? treePunch : treeItem, x, y, listenerX, listenerY);
        if (hitCount >= ResourceGatheringRules.damageRequired(ResourceType.TREE)) {
            play(treeFall, x, y, listenerX, listenerY, fallVolume);
        }
    }

    public void rockHit(boolean emptyHand, int hitCount, float x, float y, float listenerX, float listenerY) {
        if (hitCount >= ResourceGatheringRules.damageRequired(ResourceType.ROCK)) {
            play(rockBreak, x, y, listenerX, listenerY, breakVolume);
        } else {
            play(emptyHand ? rockPunch : rockItem, x, y, listenerX, listenerY,
                emptyHand ? rockPunchVolume : rockVolume);
        }
    }

    public void hurt() {
        if (volume * hurtVolume > 0f) hurt.play(volume * hurtVolume);
    }

    public void impact(float x, float y, float listenerX, float listenerY) {
        play(impact, x, y, listenerX, listenerY);
    }

    private void play(Sound sound, float x, float y, float listenerX, float listenerY) {
        play(sound, x, y, listenerX, listenerY, 1f);
    }

    private void play(Sound sound, float x, float y, float listenerX, float listenerY, float scale) {
        float dx = x - listenerX;
        float dy = y - listenerY;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        float gain = volume * scale * Math.max(0f, 1f - distance / range);
        if (gain > 0f) sound.play(gain, 1f, MathUtils.clamp(dx / range, -1f, 1f));
    }

    public void forget(int id) { heldItems.remove(id); }

    public void reset() {
        heldItems.clear();
        equip.stop();
        swing.stop();
        punch.stop();
        impact.stop();
        treePunch.stop();
        treeItem.stop();
        treeFall.stop();
        rockPunch.stop();
        rockItem.stop();
        rockBreak.stop();
        hurt.stop();
    }

    @Override public void dispose() {
        equip.dispose();
        swing.dispose();
        punch.dispose();
        impact.dispose();
        treePunch.dispose();
        treeItem.dispose();
        treeFall.dispose();
        rockPunch.dispose();
        rockItem.dispose();
        rockBreak.dispose();
        hurt.dispose();
    }
}
