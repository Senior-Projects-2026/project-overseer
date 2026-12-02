package com.projectoverseer.server.ai;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.gameplay.Inventory;
import com.projectoverseer.server.combat.AttackValidator;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.server.combat.CombatSystem;
import com.projectoverseer.server.combat.CombatTarget;
import com.projectoverseer.shared.Network.AttackRequest;
import com.projectoverseer.shared.combat.CombatConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AiCombatIntegrationTest {

    private AiConfig wolfConfig;
    private AiSystem aiSystem;
    private CombatSystem combatSystem;

    private record TestPlayerTarget(CombatPlayer player) implements Targetable {
        @Override
        public Vector2 getPosition() {
            // Center of 32x32 player hitbox
            return new Vector2(player.x() + 16f, player.y() + 16f);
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

    @BeforeEach
    void setUp() {
        wolfConfig = new AiConfig(
            50f,   // maxHealth
            40f,   // wanderSpeed
            90f,   // chaseSpeed
            110f,  // fleeSpeed
            64f,   // wanderRadius
            120f,  // aggroRadius
            300f,  // leashRadius
            28f,   // attackRange
            10f,   // attackDamage
            1.0f,  // attackCooldown
            0.2f,  // fleeHealthThreshold (<= 10 HP)
            150f   // safeDistance
        );
        aiSystem = new AiSystem();
        combatSystem = new CombatSystem();
    }

    @Test
    void playerMeleeAttackDamagesAndProvokesWolfEvenOutsideAggroRadius() {
        AiEntity wolf = aiSystem.spawn("wolf-1", 100f, 100f, wolfConfig);
        combatSystem.register(wolf);

        CombatPlayer player = new CombatPlayer(1);
        player.updatePosition(60f, 84f); // Center at (76, 100) -> 24 units left of wolf
        TestPlayerTarget playerTarget = new TestPlayerTarget(player);
        Inventory inventory = new Inventory();

        AttackValidator validator = new AttackValidator(CombatConfig.defaults());
        // AttackRequest takes (selectedSlot, aimX, aimY) in world coordinates
        AttackRequest req = new AttackRequest(0, 100f, 100f);

        AttackValidator.Swing swing = validator.accept(1, inventory, 76f, 100f, true, req, 1_000_000_000L);
        assertNotNull(swing);

        List<CombatTarget> hits = combatSystem.resolve(player.combatId(), swing);
        assertEquals(1, hits.size());
        assertEquals(wolf.combatId(), hits.getFirst().combatId());
        assertTrue(wolf.getHealth() < 50f);
        assertEquals(EntityState.HURT, wolf.getCurrentState());

        wolf.onDamagedBy(playerTarget);
        assertSame(playerTarget, wolf.getTargetEntity());

        // After 0.15s HURT stun expires, wolf must transition to CHASE
        aiSystem.update(0.20f, List.of(playerTarget));
        assertEquals(EntityState.CHASE, wolf.getCurrentState());
    }

    @Test
    void wolfChasesAttacksAndDamagesPlayerWithinRange() {
        AiEntity wolf = aiSystem.spawn("wolf-1", 100f, 100f, wolfConfig);
        CombatPlayer player = new CombatPlayer(1);
        player.updatePosition(134f, 84f); // Center at (150, 100) -> 50 units away (inside aggro, outside attackRange)
        TestPlayerTarget playerTarget = new TestPlayerTarget(player);

        float initialHealth = player.health();

        // Tick 1: scan acquires target -> IDLE transitions to CHASE
        aiSystem.update(0.05f, List.of(playerTarget));
        assertEquals(EntityState.CHASE, wolf.getCurrentState());

        // Advance enough time for wolf (90 u/s) to close 22+ units into attackRange (28) and attack
        for (int i = 0; i < 10; i++) {
            aiSystem.update(0.05f, List.of(playerTarget));
        }

        assertEquals(EntityState.ATTACK, wolf.getCurrentState());
        assertEquals(initialHealth - wolfConfig.attackDamage(), player.health(), 0.001f);
    }

    @Test
    void fatalHitTransitionsToDeadAndPurgesFromBothSystems() {
        AiEntity wolf = aiSystem.spawn("wolf-1", 100f, 100f, wolfConfig);
        combatSystem.register(wolf);

        CombatPlayer player = new CombatPlayer(1);
        player.updatePosition(68f, 84f);
        TestPlayerTarget playerTarget = new TestPlayerTarget(player);

        wolf.takeDamage(999f);
        wolf.onDamagedBy(playerTarget); // Must not assign target to dead entity

        assertFalse(wolf.isAlive());
        assertEquals(EntityState.DEAD, wolf.getCurrentState());
        assertNull(wolf.getTargetEntity());

        List<AiEntity> removed = aiSystem.removeDead();
        assertEquals(1, removed.size());
        for (AiEntity dead : removed) {
            combatSystem.remove(dead.combatId());
        }

        assertTrue(aiSystem.getEntities().isEmpty());
    }

    @Test
    void respawnClearsStaleTargetAndRestoresFullHealth() {
        AiEntity wolf = aiSystem.spawn("wolf-1", 100f, 100f, wolfConfig);
        CombatPlayer player = new CombatPlayer(1);
        player.updatePosition(100f, 100f);
        TestPlayerTarget playerTarget = new TestPlayerTarget(player);

        wolf.setTargetEntity(playerTarget);
        wolf.takeDamage(50f);
        assertEquals(EntityState.DEAD, wolf.getCurrentState());

        wolf.respawn(200f, 200f);

        assertTrue(wolf.isAlive());
        assertEquals(50f, wolf.getHealth(), 0.001f);
        assertEquals(EntityState.IDLE, wolf.getCurrentState());
        assertNull(wolf.getTargetEntity());
        assertEquals(212f, wolf.getPosition().x, 0.001f); // center = x + COMBAT_SIZE/2
        assertEquals(212f, wolf.getPosition().y, 0.001f);
    }
}
