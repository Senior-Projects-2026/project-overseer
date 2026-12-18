package com.projectoverseer.world;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MobRendererTest {

    @Test
    public void resolvesFacingDirectionFromMovementDelta() {
        assertEquals(MobRenderer.Facing.LEFT, MobRenderer.facingFromDelta(-4f, 1f, MobRenderer.Facing.DOWN));
        assertEquals(MobRenderer.Facing.RIGHT, MobRenderer.facingFromDelta(4f, -1f, MobRenderer.Facing.DOWN));
        assertEquals(MobRenderer.Facing.UP, MobRenderer.facingFromDelta(1f, 5f, MobRenderer.Facing.DOWN));
        assertEquals(MobRenderer.Facing.DOWN, MobRenderer.facingFromDelta(-1f, -5f, MobRenderer.Facing.UP));
        assertEquals(MobRenderer.Facing.LEFT, MobRenderer.facingFromDelta(0f, 0f, MobRenderer.Facing.LEFT));
    }

    @Test
    public void mapsStatesAndFacingsToExpectedSpriteSheetRows() {
        assertEquals(0, MobRenderer.rowForStateAndFacing(null, MobRenderer.Facing.DOWN));
        assertEquals(0, MobRenderer.rowForStateAndFacing("IDLE", MobRenderer.Facing.DOWN));
        assertEquals(7, MobRenderer.rowForStateAndFacing("IDLE", MobRenderer.Facing.UP));
        assertEquals(2, MobRenderer.rowForStateAndFacing("IDLE", MobRenderer.Facing.LEFT));

        assertEquals(1, MobRenderer.rowForStateAndFacing("CHASE", MobRenderer.Facing.DOWN));
        assertEquals(7, MobRenderer.rowForStateAndFacing("CHASE", MobRenderer.Facing.UP));
        assertEquals(2, MobRenderer.rowForStateAndFacing("CHASE", MobRenderer.Facing.LEFT));
        assertEquals(2, MobRenderer.rowForStateAndFacing("WANDER", MobRenderer.Facing.RIGHT));

        assertEquals(12, MobRenderer.rowForStateAndFacing("ATTACK", MobRenderer.Facing.DOWN));
        assertEquals(13, MobRenderer.rowForStateAndFacing("ATTACK", MobRenderer.Facing.LEFT));
        assertEquals(13, MobRenderer.rowForStateAndFacing("ATTACK", MobRenderer.Facing.RIGHT));
        assertEquals(14, MobRenderer.rowForStateAndFacing("ATTACK", MobRenderer.Facing.UP));

        assertEquals(14, MobRenderer.rowForStateAndFacing("HURT", MobRenderer.Facing.DOWN));
        assertEquals(15, MobRenderer.rowForStateAndFacing("DEAD", MobRenderer.Facing.DOWN));
    }

    @Test
    public void clampsRowIndexSafelyForUndersizedSheets() {
        assertEquals(15, MobRenderer.clampedRow(15, 16));
        assertEquals(7, MobRenderer.clampedRow(15, 8));
        assertEquals(0, MobRenderer.clampedRow(12, 1));
        assertEquals(0, MobRenderer.clampedRow(12, 0));
    }
}
