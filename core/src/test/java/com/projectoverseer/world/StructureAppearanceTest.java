package com.projectoverseer.world;

import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.WorldResource;
import org.junit.Test;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static com.projectoverseer.world.ResourceAppearance.placement;
import static org.junit.Assert.*;

public class StructureAppearanceTest {

    @Test
    public void fenceAndGateCoverAllFourCornersAtANegativeChunkBoundary() {
        for (int x : new int[]{-17, -16}) {
            for (int y : new int[]{-1, 0}) {
                assertCoversPost(
                    placement(
                        WOODEN_FENCE,
                        new PlacementKey(x, 0, EDGE_X)
                    )
                );

                assertCoversPost(
                    placement(
                        FENCE_GATE,
                        new PlacementKey(-16, y, EDGE_Y)
                    )
                );
            }
        }
    }

    private static void assertCoversPost(
        ResourceAppearance.Placement p
    ) {
        assertTrue(
            p.x() <= -515f
                && p.x() + p.width() >= -509f
        );

        assertTrue(
            p.y() <= -3f
                && p.y() + p.height() >= 3f
        );
    }

    @Test
    public void heightDoesNotMoveTheGroundAnchor() {
        var x = new PlacementKey(0, 0, EDGE_X);
        var y = new PlacementKey(0, 0, EDGE_Y);

        assertEquals(
            placement(WOODEN_FENCE, x),
            placement(FENCE_GATE, x)
        );

        assertEquals(
            placement(WOODEN_FENCE, y),
            placement(FENCE_GATE, y)
        );

        assertEquals(
            0f,
            placement(STONE_WALL, x).groundY(),
            0f
        );

        assertEquals(
            16f,
            placement(STONE_WALL, y).groundY(),
            0f
        );

        assertEquals(
            24f,
            placement(FENCE_GATE, x).height(),
            0f
        );

        var horizontal = placement(STONE_WALL, x);
        var vertical = placement(STONE_WALL, y);

        assertEquals(
            TileRenderer.TILE_SIZE,
            horizontal.width(),
            0f
        );

        assertEquals(
            TileRenderer.TILE_SIZE,
            vertical.height(),
            0f
        );

        assertEquals(16f, vertical.width(), 0f);

        assertEquals(
            0f,
            vertical.x() + vertical.width() / 2f,
            0f
        );

        assertEquals(0f, vertical.y(), 0f);
    }

    @Test
    public void cameraIncludesPartialSpritesAndExcludesTouchingEdges() {
        var gate = placement(
            FENCE_GATE,
            new PlacementKey(0, 0, EDGE_X)
        );

        assertTrue(
            gate.intersects(
                new VisibleTileBounds(34, 20, 40, 30)
            )
        );

        assertFalse(
            gate.intersects(
                new VisibleTileBounds(35, 0, 40, 30)
            )
        );

        assertFalse(
            gate.intersects(
                new VisibleTileBounds(0, 21, 40, 30)
            )
        );
    }

    @Test
    public void placedAndGeneratedCampfiresUseTheSameFrameBounds() {
        var key = new PlacementKey(-1, 2, TILE);

        var fire = new WorldResource(
            ResourceType.CAMPFIRE,
            -1,
            2
        );

        assertEquals(
            placement(fire),
            placement(CAMPFIRE, key)
        );
    }

    @Test
    public void tileObjectsAreCenteredAndInvalidAnchorsAreRejected() {
        var key = new PlacementKey(-1, 0, TILE);

        var torch = placement(TORCH, key);
        var furnace = placement(FURNACE, key);

        assertEquals(
            -16f,
            torch.x() + torch.width() / 2f,
            0f
        );

        assertEquals(
            -16f,
            furnace.x() + furnace.width() / 2f,
            0f
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> placement(FENCE_GATE, key)
        );
    }
}
