package com.projectoverseer.server.ai;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.server.combat.CombatPlayer;
import java.util.Objects;
import java.util.function.Consumer;
import com.projectoverseer.shared.placement.PlacementActors;

/**
 * Mutable server-side view of a connected player for AI targeting.  It is kept
 * separate from network DTOs so AI never stores an incoming packet instance.
 */
public final class ServerPlayerTarget implements Targetable {
    private final CombatPlayer player;
    private final Consumer<CombatPlayer> damageListener;
    private final Vector2 position = new Vector2();
    private final Vector2 groundPosition = new Vector2();
    private boolean connected = true;

    public ServerPlayerTarget(CombatPlayer player, Consumer<CombatPlayer> damageListener) {
        this.player = Objects.requireNonNull(player , "player");
        this.damageListener = Objects.requireNonNull(damageListener, "damageListener");
    }

    public void disconnect() {
        connected = false;
    }

    public int getPlayerId() {
        return player.playerId();
    }

    public float getHealth() {
        return player.health();
    }

    @Override
    public Vector2 getPosition() {
        position.set(player.x() + player.width() / 2.0f, player.y() + player.height() / 2.0f);
        return position;
    }

    @Override
    public Vector2 getGroundPosition() {
        var feet = PlacementActors.playerFeet(
            player.x(),
            player.y()
        );

        return groundPosition.set(
            (float) (feet.x() + feet.width() / 2),
            (float) (feet.y() + feet.height() / 2)
        );
    }

    @Override
    public boolean isAlive() {
        return connected && player.isPositioned() && player.isAlive();
    }

    @Override
    public void takeDamage(float amount) {
        if (amount < 0f || !Float.isFinite(amount)) {
            throw new IllegalArgumentException("damage must be non-negative and finite");
        }
        if (!isAlive()) {
            return;
        }
        player.takeDamage(amount);
        damageListener.accept(player);
    }
}
