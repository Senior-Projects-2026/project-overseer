package com.projectoverseer.server.ai.fauna;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.server.ai.AiConfig;
import com.projectoverseer.server.ai.EntityState;
import com.projectoverseer.server.ai.Targetable;
import org.junit.jupiter.api.Test;

class PassiveFaunaEntityTest {

    private static final float DT = 0.05f;
    private static final AiConfig CONFIG = new AiConfig(
        20f, 35f, 55f, 115f, 96f, 110f, 250f, 0f, 0f, 1f, 1f, 140f
    );

    @Test
    void keepsTheSpeciesItWasCreatedWith() {
        PassiveFaunaEntity rabbit = create(PassiveFaunaEntity.Species.RABBIT, (x, y) -> true);
        PassiveFaunaEntity squirrel = create(PassiveFaunaEntity.Species.SQUIRREL, (x, y) -> true);

        assertEquals(PassiveFaunaEntity.Species.RABBIT, rabbit.getSpecies());
        assertEquals(PassiveFaunaEntity.Species.SQUIRREL, squirrel.getSpecies());
    }

    @Test
    void spookingWithALivingThreatImmediatelyStartsFleeing() {
        PassiveFaunaEntity rabbit = create(PassiveFaunaEntity.Species.RABBIT, (x, y) -> true);
        FakeTarget threat = new FakeTarget(1f, 0f);

        rabbit.spookFrom(threat);

        assertEquals(EntityState.FLEE, rabbit.getCurrentState());
        assertSame(threat, rabbit.getTargetEntity());
    }

    @Test
    void deadThreatDoesNotBecomeTheTarget() {
        PassiveFaunaEntity squirrel = create(PassiveFaunaEntity.Species.SQUIRREL, (x, y) -> true);
        FakeTarget threat = new FakeTarget(1f, 0f);
        threat.takeDamage(100f);

        squirrel.spookFrom(threat);

        assertNull(squirrel.getTargetEntity());
        assertEquals(EntityState.IDLE, squirrel.getCurrentState());
    }

    @Test
    void passiveFaunaDoesNotDamageItsTarget() {
        PassiveFaunaEntity rabbit = create(PassiveFaunaEntity.Species.RABBIT, (x, y) -> true);
        FakeTarget target = new FakeTarget(1f, 0f);
        rabbit.setTargetEntity(target);

        rabbit.performAttack();

        assertEquals(100f, target.health, 0.001f);
    }

    @Test
    void cannotMoveIntoBlockedTerrain() {
        PassiveFaunaEntity squirrel = create(PassiveFaunaEntity.Species.SQUIRREL, (x, y) -> false);
        squirrel.update(DT); // sets the movement delta used by moveTowards

        squirrel.moveTowards(new Vector2(10f, 0f), 10f);

        assertEquals(0f, squirrel.getPosition().x, 0.001f);
        assertEquals(0f, squirrel.getPosition().y, 0.001f);
    }

    @Test
    void movesWhenTheNextPositionIsWalkable() {
        PassiveFaunaEntity rabbit = create(PassiveFaunaEntity.Species.RABBIT, (x, y) -> true);
        rabbit.update(DT);

        rabbit.moveTowards(new Vector2(10f, 0f), 10f);

        assertEquals(0.5f, rabbit.getPosition().x, 0.001f);
        assertEquals(0f, rabbit.getPosition().y, 0.001f);
    }

    private static PassiveFaunaEntity create(
        PassiveFaunaEntity.Species species,
        java.util.function.BiPredicate<Float, Float> walkabilityChecker
    ) {
        return new PassiveFaunaEntity("fauna:test", species, 0f, 0f, CONFIG, walkabilityChecker);
    }

    private static final class FakeTarget implements Targetable {
        private final Vector2 position = new Vector2();
        private float health = 100f;

        private FakeTarget(float x, float y) {
            position.set(x, y);
        }

        @Override
        public Vector2 getPosition() {
            return position;
        }

        @Override
        public boolean isAlive() {
            return health > 0f;
        }

        @Override
        public void takeDamage(float amount) {
            health -= amount;
        }
    }
}