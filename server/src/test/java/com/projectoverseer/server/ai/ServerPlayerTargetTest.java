package com.projectoverseer.server.ai;

import com.projectoverseer.server.combat.CombatPlayer;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ServerPlayerTargetTest {

    @Test
    void getPositionReturnsCenterOfPlayerBounds() {
        CombatPlayer player = new CombatPlayer(1);
        player.updatePosition(100f, 200f);

        ServerPlayerTarget target = new ServerPlayerTarget(player, p -> {});

        assertEquals(100f + player.width() / 2f, target.getPosition().x, 0.001f);
        assertEquals(200f + player.height() / 2f, target.getPosition().y, 0.001f);
    }

    @Test
    void isAliveRequiresConnectedPositionedAndPositiveHealth() {
        CombatPlayer player = new CombatPlayer(1);
        AtomicInteger notifications = new AtomicInteger();
        ServerPlayerTarget target = new ServerPlayerTarget(player, p -> notifications.incrementAndGet());

        // Not positioned yet
        assertFalse(target.isAlive());

        player.updatePosition(50f, 50f);
        assertTrue(target.isAlive());

        target.takeDamage(10f);
        assertEquals(1, notifications.get());

        target.disconnect();
        assertFalse(target.isAlive());

        // Damage after disconnect is ignored
        target.takeDamage(10f);
        assertEquals(1, notifications.get());
    }
}
