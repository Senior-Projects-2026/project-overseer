package com.projectoverseer.server.ai;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.server.combat.CombatPlayer;

public class PlayerTargetAdapter implements Targetable {
    private final CombatPlayer player;
    private final Vector2 pos = new Vector2();

    public PlayerTargetAdapter(CombatPlayer player) {
        this.player = player;
    }

    public int playerId() {
        return player.playerId();
    }

    @Override
    public Vector2 getPosition() {
        return pos.set(player.x(), player.y());
    }

    @Override
    public boolean isAlive() {
        return player.isAlive();
    }

    @Override
    public void takeDamage(float amount) {
        player.takeDamage(amount);
    }
}
