package com.projectoverseer.world;

import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementAnchor;
import com.projectoverseer.shared.placement.PlacementKey;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacedObject.State.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static org.junit.Assert.*;

public class PlacementTextureRegistryTest {

    private final Map<String, TextureRegion> loaded = new HashMap<>();

    private final TextureRegion first = new TextureRegion();
    private final TextureRegion second = new TextureRegion();
    private final TextureRegion off = new TextureRegion();

    private final PlacementTextureRegistry registry =
        new PlacementTextureRegistry(
            (type, path) -> {
                TextureRegion region = new TextureRegion();

                assertNull(loaded.put(path, region));

                return region;
            },
            new Animation<>(0.12f, first, second),
            off
        );

    private void check(
        ItemType type,
        PlacementAnchor anchor,
        PlacedObject.State state,
        String file
    ) {
        PlacementKey key = new PlacementKey(-16, 6, anchor);

        PlacedObject object = new PlacedObject(
            1,
            type,
            key,
            state
        );

        TextureRegion expected = loaded.get("world/" + file);

        assertNotNull(expected);
        assertSame(expected, registry.region(object, 0f));
    }

    @Test
    public void gateUsesBothAnchorAndState() {
        check(FENCE_GATE, EDGE_X, CLOSED, "fence_gate_x_closed.png");
        check(FENCE_GATE, EDGE_X, OPEN, "fence_gate_x_open.png");
        check(FENCE_GATE, EDGE_Y, CLOSED, "fence_gate_y_closed.png");
        check(FENCE_GATE, EDGE_Y, OPEN, "fence_gate_y_open.png");
    }

    @Test
    public void fencesAndWallsUseTheCorrectAxis() {
        check(WOODEN_FENCE, EDGE_X, NORMAL, "fence_x.png");
        check(WOODEN_FENCE, EDGE_Y, NORMAL, "fence_y.png");
        check(STONE_WALL, EDGE_X, NORMAL, "stone_wall_x.png");
        check(STONE_WALL, EDGE_Y, NORMAL, "stone_wall_y.png");
    }

    @Test
    public void staticTileObjectsKeepTheirOwnTextures() {
        check(TORCH, TILE, NORMAL, "torch.png");
        check(FURNACE, TILE, NORMAL, "furnace.png");
    }

    @Test
    public void campfireUsesExistingFramesAndStopsWhenExtinguished() {
        PlacementKey key = new PlacementKey(0, 0, TILE);

        PlacedObject lit = PlacedObject.create(
            1,
            CAMPFIRE,
            key
        );

        PlacedObject out = new PlacedObject(
            1,
            CAMPFIRE,
            key,
            EXTINGUISHED
        );

        assertSame(first, registry.region(lit, 0f));
        assertSame(second, registry.region(lit, 0.13f));

        assertSame(off, registry.region(out, 0f));
        assertSame(off, registry.region(out, 0.13f));
    }
}
