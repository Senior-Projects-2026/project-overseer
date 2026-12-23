package com.projectoverseer.server.combat;

import com.projectoverseer.server.movement.WorldCollision;
import com.projectoverseer.shared.placement.PlacementActors;
import com.projectoverseer.shared.placement.PlacementKey.Bounds;
import com.projectoverseer.shared.placement.PlacementMap;

/** Sweeps in steps of at most one world unit so displacement cannot skip a tile obstacle. */
public final class Knockback {

    @FunctionalInterface
    public interface Terrain extends WorldCollision.Terrain {}

    private Knockback() {}

    public static void apply(
        CombatTarget target,
        float dx,
        float dy,
        float distance,
        Terrain terrain
    ) {
        apply(
            target,
            dx,
            dy,
            distance,
            new WorldCollision(new PlacementMap(), terrain)
        );
    }

    public static void apply(
        CombatTarget target,
        float dx,
        float dy,
        float distance,
        WorldCollision world
    ) {
        if (distance == 0) return;

        if (!Float.isFinite(distance)
            || distance < 0
            || !Float.isFinite(dx)
            || !Float.isFinite(dy)) {
            throw new IllegalArgumentException("Invalid knockback");
        }

        double length = Math.hypot(dx, dy);

        if (length == 0) return;

        int steps = (int) Math.ceil(distance);

        float stepX = (float) (dx / length * distance / steps);
        float stepY = (float) (dy / length * distance / steps);

        float x = target.x();
        float y = target.y();

        for (int i = 0; i < steps; i++) {
            if (!fits(target, x + stepX, y + stepY, world)) {
                break;
            }

            x += stepX;
            y += stepY;
        }

        target.moveTo(x, y);
    }

    private static boolean fits(
        CombatTarget target,
        float x,
        float y,
        WorldCollision world
    ) {
        // Match Player.canMoveTo's foot collision box; other entities use their supplied bounds.
        Bounds area = target instanceof CombatPlayer
            ? PlacementActors.playerFeet(x, y)
            : new Bounds(x, y, target.width(), target.height());

        return world.canOccupy(area);
    }
}
