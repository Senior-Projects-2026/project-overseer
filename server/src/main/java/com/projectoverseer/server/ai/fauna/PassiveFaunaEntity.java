package com.projectoverseer.server.ai.fauna;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.server.ai.AiConfig;
import com.projectoverseer.server.ai.AiEntity;
import com.projectoverseer.server.ai.EntityState;
import com.projectoverseer.server.ai.Targetable;

import java.util.function.BiPredicate;

public class PassiveFaunaEntity extends AiEntity {
    public enum Species {
        RABBIT("rabbit"),
        SQUIRREL("squirrel");

        public final String id;
        Species(String id) { this.id = id; }
    }

    public static final int DIR_DOWN = 0;
    public static final int DIR_UP = 1;
    public static final int DIR_LEFT = 2;
    public static final int DIR_RIGHT = 3;

    private final Species species;
    private final BiPredicate<Float, Float> walkabilityChecker;
    private int direction = DIR_DOWN;
    private boolean moving = false;
    private float spookedTimer = 0f;

    public PassiveFaunaEntity(
        String id,
        Species species,
        float spawnX,
        float spawnY,
        AiConfig config,
        BiPredicate<Float, Float> walkabilityChecker
    ) {
        super(id, spawnX, spawnY, config);
        this.species = species;
        this.walkabilityChecker = walkabilityChecker;
    }

    @Override
    public void update(float dt) {
        if (spookedTimer > 0f) {
            spookedTimer = Math.max(0f, spookedTimer - dt);
        }
        float prevX = getPosition().x;
        float prevY = getPosition().y;

        super.update(dt);

        float dx = getPosition().x - prevX;
        float dy = getPosition().y - prevY;
        moving = (dx * dx + dy * dy) > 0.01f;
        if (moving) {
            if (Math.abs(dx) > Math.abs(dy)) {
                direction = dx < 0 ? DIR_LEFT : DIR_RIGHT;
            } else {
                direction = dy < 0 ? DIR_DOWN : DIR_UP;
            }
        }
    }

    @Override
    public void performAttack() {
        // Fauna pasivă nu atacă niciodată
    }

    @Override
    public boolean shouldFlee() {
        return hasValidTarget() && (isTargetInRange(getConfig().safeDistance()) || spookedTimer > 0f);
    }

    public void spookFrom(Targetable threat) {
        if (threat != null && threat.isAlive()) {
            setTargetEntity(threat);
        }
        spookedTimer = 4.0f;
        if (getCurrentState() != EntityState.FLEE && hasValidTarget()) {
            getStateMachine().changeState(EntityState.FLEE);
        }
    }

    @Override
    public void moveTowards(Vector2 destination, float speed) {
        float x = getPosition().x;
        float y = getPosition().y;
        float dx = destination.x - x;
        float dy = destination.y - y;
        float dist = (float) Math.hypot(dx, dy);
        if (dist <= 0.001f) return;

        float step = Math.min(dist, speed * getDeltaTime());
        applyWalkableStep((dx / dist) * step, (dy / dist) * step);
    }

    @Override
    public void moveAwayFrom(Vector2 threatPosition, float speed) {
        float x = getPosition().x;
        float y = getPosition().y;
        float dx = x - threatPosition.x;
        float dy = y - threatPosition.y;
        float dist = (float) Math.hypot(dx, dy);
        if (dist <= 0.001f) {
            dx = 1f;
            dy = 0f;
            dist = 1f;
        }
        float step = speed * getDeltaTime();
        applyWalkableStep((dx / dist) * step, (dy / dist) * step);
    }

    private void applyWalkableStep(float stepX, float stepY) {
        float curX = getPosition().x;
        float curY = getPosition().y;

        if (walkabilityChecker.test(curX + stepX, curY + stepY)) {
            getPosition().set(curX + stepX, curY + stepY);
        } else if (walkabilityChecker.test(curX + stepX, curY)) {
            getPosition().set(curX + stepX, curY);
        } else if (walkabilityChecker.test(curX, curY + stepY)) {
            getPosition().set(curX, curY + stepY);
        }
    }

    public Species getSpecies() { return species; }
    public int getDirection() { return direction; }
    public boolean isMoving() { return moving; }
}
