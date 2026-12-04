package com.projectoverseer.server.ai.fauna;

import com.projectoverseer.server.ai.Targetable;
import com.projectoverseer.server.combat.CombatTarget;

public class FaunaCombatAdapter implements CombatTarget {
    private static final float WIDTH = 20f;
    private static final float HEIGHT = 20f;

    private final PassiveFaunaEntity entity;
    private int lastAttackerPlayerId = -1;

    public FaunaCombatAdapter(PassiveFaunaEntity entity) {
        this.entity = entity;
    }

    public PassiveFaunaEntity entity() {
        return entity;
    }

    public void markAttackedBy(int playerId, Targetable attackerTarget) {
        this.lastAttackerPlayerId = playerId;
        entity.spookFrom(attackerTarget);
    }

    public int lastAttackerPlayerId() {
        return lastAttackerPlayerId;
    }

    @Override
    public String combatId() {
        return entity.getId();
    }

    @Override
    public float x() {
        return entity.getPosition().x;
    }

    @Override
    public float y() {
        return entity.getPosition().y;
    }

    @Override
    public float width() {
        return WIDTH;
    }

    @Override
    public float height() {
        return HEIGHT;
    }

    @Override
    public boolean isAlive() {
        return entity.isAlive();
    }

    @Override
    public void takeDamage(float damage) {
        entity.takeDamage(damage);
    }

    @Override
    public void moveTo(float x, float y) {
        entity.getPosition().set(x, y);
    }

    @Override
    public void respawn(float x, float y) {
        entity.getPosition().set(x, y);
        entity.setHealth(entity.getConfig().maxHealth());
    }

    @Override
    public void restoreHealth(float amount) {
        entity.setHealth(entity.getHealth() + amount);
    }
}
