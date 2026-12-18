package com.projectoverseer.server.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.math.Vector2;
import com.projectoverseer.shared.pathfinding.AStarPathfinder;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.TileType;
import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.server.combat.CombatSystem;
import com.projectoverseer.server.combat.AttackValidator;
import com.projectoverseer.shared.combat.MeleeHitbox;
import com.projectoverseer.shared.combat.WeaponStats;
import java.util.List;
import org.junit.jupiter.api.Test;

class AggressiveAiEntityTest {
    private static final float TILE_SIZE = 32f;

    @Test
    void pathingMobRoutesAroundBlockedTileWhileChasing() {
        Chunk chunk = new Chunk(0, 0, TileType.GRASS);
        chunk.setTile(1, 0, TileType.WATER);
        AiConfig config = new AiConfig(100f, 20f, 32f, 0f, 64f, 200f, 500f, 1f, 1f, 1f, 0f, 0f);
        PathingAiEntity wolf = new PathingAiEntity(
            "wolf", 16f, 16f, config, new AStarPathfinder(), List.of(chunk), TILE_SIZE
        );
        wolf.setTargetEntity(new FakeTarget(80f, 16f));

        run(wolf, 12);

        // A direct chase would remain on y=16 and cross the water tile at (1, 0).
        assertTrue(wolf.getPosition().y > 20f);
    }

    @Test
    void aggressiveMobUsesItsSpeciesConfiguration() {
        Chunk chunk = new Chunk(0, 0, TileType.GRASS);
        AggressiveAiEntity bear = new AggressiveAiEntity(
            "bear", 16f, 16f, AggressiveMobType.BEAR, new AStarPathfinder(), List.of(chunk), TILE_SIZE
        );

        assertEquals(AggressiveMobType.BEAR, bear.getType());
        assertEquals(AggressiveMobType.BEAR.config(), bear.getConfig());
    }

    @Test
    void serverPlayerTargetStopsBeingAttackableAfterDisconnect() {
        CombatPlayer combatPlayer = new CombatPlayer(7);
        combatPlayer.updatePosition(10f, 20f);
        ServerPlayerTarget player = new ServerPlayerTarget(combatPlayer, ignored -> { });
        player.takeDamage(4f);
        player.disconnect();

        assertEquals(16f, player.getHealth());
        assertFalse(player.isAlive());
        assertEquals(new Vector2(26f, 36f), player.getPosition());
    }

    @Test
    void playerMeleeHitboxDamagesEnemyAndTransitionsItToDead() {
        AiConfig config = new AiConfig(5f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, 0f);
        AiEntity wolf = new AiEntity("wolf", 48f, 16f, config);
        CombatPlayer player = new CombatPlayer(1);
        player.updatePosition(0f, 0f);
        CombatSystem combat = new CombatSystem();
        combat.register(player);
        combat.register(wolf);

        WeaponStats sword = new WeaponStats(5f, 64f, 32f, 0.5f, 0f);
        AttackValidator.Swing swing = new AttackValidator.Swing(
            sword, MeleeHitbox.toward(16f, 16f, 80f, 16f, sword), "sword", 16f, 16f, 1f, 0f
        );

        assertEquals(1, combat.resolve(player.combatId(), swing).size());
        assertEquals(0f, wolf.getHealth());
        assertEquals(EntityState.DEAD, wolf.getCurrentState());
    }

    private static void run(AiEntity entity, int ticks) {
        for (int i = 0; i < ticks; i++) {
            entity.update(0.05f);
        }
    }

    private static final class FakeTarget implements Targetable {
        private final Vector2 position;

        FakeTarget(float x, float y) {
            position = new Vector2(x, y);
        }

        @Override
        public Vector2 getPosition() {
            return position;
        }

        @Override
        public boolean isAlive() {
            return true;
        }

        @Override
        public void takeDamage(float amount) {
        }
    }
}
