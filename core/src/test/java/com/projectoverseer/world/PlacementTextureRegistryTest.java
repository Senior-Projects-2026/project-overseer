package com.projectoverseer.world;

import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementAnchor;
import com.projectoverseer.shared.placement.PlacementKey;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacedObject.State.*;
import static com.projectoverseer.shared.placement.PlacementAnchor.*;
import static org.junit.Assert.*;

public class PlacementTextureRegistryTest {

    private static final PlacementKey CELL = new PlacementKey(0, 0, TILE);
    private static final float FIRE_DURATION = 0.12f;
    private static final float TORCH_DURATION = 0.10f;

    private final Map<String, TextureRegion> loaded = new HashMap<>();

    private final TextureRegion[] campfireFrames = frames();
    private final TextureRegion[] furnaceFrames = frames();
    private final TextureRegion[] torchFrames = frames();

    private final TextureRegion extinguished = new TextureRegion();

    private final PlacementTextureRegistry registry =
        new PlacementTextureRegistry(
            (type, path) -> {
                TextureRegion region = new TextureRegion();

                assertNull(loaded.put(path, region));

                return region;
            },
            new Animation<>(FIRE_DURATION, campfireFrames),
            extinguished,
            new Animation<>(FIRE_DURATION, furnaceFrames),
            new Animation<>(TORCH_DURATION, torchFrames)
        );

    private static TextureRegion[] frames() {
        TextureRegion[] frames = new TextureRegion[6];

        Arrays.setAll(frames, i -> new TextureRegion());

        return frames;
    }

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

    private void assertLoops(
        PlacedObject object,
        TextureRegion[] frames,
        float frameDuration
    ) {
        assertSame(
            frames[0],
            registry.region(object, 0f)
        );

        for (int i = 0; i < frames.length * 2; i++) {
            float time = (i + 0.5f) * frameDuration;

            assertSame(
                frames[i % frames.length],
                registry.region(object, time)
            );
        }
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
    public void furnaceStartsUnlitAndKeepsItsStaticTexture() {
        PlacedObject furnace = PlacedObject.create(
            1,
            FURNACE,
            CELL
        );

        TextureRegion unlit = loaded.get(
            "world/furnace_unlit.png"
        );

        assertEquals(UNLIT, furnace.state());
        assertNotNull(unlit);

        assertSame(unlit, registry.region(furnace, 0f));
        assertSame(unlit, registry.region(furnace, 10f));
    }

    @Test
    public void furnaceStopsAnimatingWhenSwitchedOff() {
        PlacedObject lit = new PlacedObject(
            1,
            FURNACE,
            CELL,
            LIT
        );

        PlacedObject unlit = new PlacedObject(
            1,
            FURNACE,
            CELL,
            UNLIT
        );

        assertLoops(lit, furnaceFrames, FIRE_DURATION);

        assertSame(
            loaded.get("world/furnace_unlit.png"),
            registry.region(unlit, 2f)
        );
    }

    @Test
    public void torchLoopsFromPlacement() {
        PlacedObject torch = PlacedObject.create(
            1,
            TORCH,
            CELL
        );

        assertEquals(LIT, torch.state());

        assertLoops(
            torch,
            torchFrames,
            TORCH_DURATION
        );
    }

    @Test
    public void campfireStopsAnimatingWhenExtinguished() {
        PlacedObject lit = PlacedObject.create(
            1,
            CAMPFIRE,
            CELL
        );

        PlacedObject out = new PlacedObject(
            1,
            CAMPFIRE,
            CELL,
            EXTINGUISHED
        );

        assertLoops(lit, campfireFrames, FIRE_DURATION);

        assertSame(
            extinguished,
            registry.region(out, 2f)
        );

        assertSame(
            extinguished,
            registry.region(out, 10f)
        );
    }
}
