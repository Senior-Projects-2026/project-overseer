package com.projectoverseer.shared.placement;

import com.projectoverseer.shared.placement.PlacementKey.Bounds;

import static com.projectoverseer.shared.combat.CombatRules.PLAYER_SIZE;
import static com.projectoverseer.shared.placement.PlacementResult.*;

public record PlacementActors(
    double playerX,
    double playerY,
    Iterable<Bounds> otherPlayers,
    Iterable<Bounds> mobs
) {
    private static final int MOB_SIZE = 24;

    public static Bounds playerFeet(double x, double y) {
        return new Bounds(x + 10, y, 12, 6);
    }

    public static Bounds mobBounds(double centerX, double centerY) {
        double half = MOB_SIZE / 2.0;
        return new Bounds(centerX - half, centerY - half, MOB_SIZE, MOB_SIZE);
    }

    public boolean withinReach(Bounds target, double range) {
        double dx = target.x() + target.width() / 2 - (playerX + PLAYER_SIZE / 2);
        double dy = target.y() + target.height() / 2 - (playerY + PLAYER_SIZE / 2);
        return dx * dx + dy * dy <= range * range;
    }

    public PlacementResult checkClearance(Bounds area) {
        if (area.overlaps(playerFeet(playerX, playerY)) || overlaps(area, otherPlayers)) {
            return PLAYER_BLOCKING;
        }

        return overlaps(area, mobs) ? MOB_BLOCKING : VALID;
    }

    private static boolean overlaps(Bounds area, Iterable<Bounds> actors) {
        for (Bounds actor : actors) {
            if (area.overlaps(actor)) {
                return true;
            }
        }

        return false;
    }
}
