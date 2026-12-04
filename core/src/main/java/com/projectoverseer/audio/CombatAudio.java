package com.projectoverseer.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import java.util.HashMap;
import java.util.Map;

/** Client-side sword sounds; attack playback follows server acceptance. */
public final class CombatAudio implements Disposable {
    private final Sound equip, swing, punch, impact;
    private final Map<Integer, String> heldItems = new HashMap<>();
    private final float volume = MathUtils.clamp(ClientConfig.getFloat("audio.sfx.volume", 1f), 0f, 1f);
    private final float range = Math.max(1f, ClientConfig.getFloat("audio.sfx.range", 500f));

    public CombatAudio() {
        this(Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_SWORD_EQUIP)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_SWORD_SWING)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_PUNCH)),
            Gdx.audio.newSound(Gdx.files.internal(Assets.SFX_PLAYER_IMPACT)));
    }

    CombatAudio(Sound equip, Sound swing, Sound punch, Sound impact) {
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
        if ("sword".equals(item)) play(swing, x, y, listenerX, listenerY);
        else if (item == null || item.isEmpty()) play(punch, x, y, listenerX, listenerY);
    }

    public void impact(float x, float y, float listenerX, float listenerY) {
        play(impact, x, y, listenerX, listenerY);
    }

    private void play(Sound sound, float x, float y, float listenerX, float listenerY) {
        float dx = x - listenerX;
        float dy = y - listenerY;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        float gain = volume * Math.max(0f, 1f - distance / range);
        if (gain > 0f) sound.play(gain, 1f, MathUtils.clamp(dx / range, -1f, 1f));
    }

    public void forget(int id) { heldItems.remove(id); }

    public void reset() {
        heldItems.clear();
        equip.stop();
        swing.stop();
        punch.stop();
        impact.stop();
    }

    @Override public void dispose() {
        equip.dispose();
        swing.dispose();
        punch.dispose();
        impact.dispose();
    }
}
