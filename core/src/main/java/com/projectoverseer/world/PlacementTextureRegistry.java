package com.projectoverseer.world;

import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.projectoverseer.Assets;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.shared.placement.PlacementAnchor;

import java.util.function.BiFunction;

import static com.projectoverseer.shared.items.ItemType.*;
import static com.projectoverseer.shared.placement.PlacedObject.State.LIT;
import static com.projectoverseer.shared.placement.PlacedObject.State.OPEN;

final class PlacementTextureRegistry {

    private final EdgeTextures fence;
    private final EdgeTextures wall;
    private final EdgeTextures closedGate;
    private final EdgeTextures openGate;

    private final TextureRegion unlitFurnace;
    private final Animation<TextureRegion> litFurnace;
    private final Animation<TextureRegion> torch;

    private final Animation<TextureRegion> campfire;
    private final TextureRegion extinguished;

    PlacementTextureRegistry(
        BiFunction<ItemType, String, TextureRegion> load,
        Animation<TextureRegion> campfire,
        TextureRegion extinguished,
        Animation<TextureRegion> litFurnace,
        Animation<TextureRegion> torch
    ) {
        fence = new EdgeTextures(
            load.apply(WOODEN_FENCE, Assets.WORLD_FENCE_X),
            load.apply(WOODEN_FENCE, Assets.WORLD_FENCE_Y)
        );

        wall = new EdgeTextures(
            load.apply(STONE_WALL, Assets.WORLD_STONE_WALL_X),
            load.apply(STONE_WALL, Assets.WORLD_STONE_WALL_Y)
        );

        closedGate = new EdgeTextures(
            load.apply(FENCE_GATE, Assets.WORLD_GATE_X_CLOSED),
            load.apply(FENCE_GATE, Assets.WORLD_GATE_Y_CLOSED)
        );

        openGate = new EdgeTextures(
            load.apply(FENCE_GATE, Assets.WORLD_GATE_X_OPEN),
            load.apply(FENCE_GATE, Assets.WORLD_GATE_Y_OPEN)
        );

        unlitFurnace = load.apply(
            FURNACE,
            Assets.WORLD_FURNACE_UNLIT
        );

        this.litFurnace = litFurnace;
        this.torch = torch;
        this.campfire = campfire;
        this.extinguished = extinguished;
    }

    TextureRegion region(PlacedObject object, float animationTime) {
        PlacementAnchor anchor = object.key().anchor();

        return switch (object.type()) {
            case WOODEN_FENCE -> fence.at(anchor);

            case STONE_WALL -> wall.at(anchor);

            case FENCE_GATE ->
                (object.state() == OPEN ? openGate : closedGate).at(anchor);

            case FURNACE -> object.state() == LIT
                ? litFurnace.getKeyFrame(animationTime, true)
                : unlitFurnace;

            case TORCH -> torch.getKeyFrame(animationTime, true);

            case CAMPFIRE ->
                campfireFrame(object.state() == LIT, animationTime);

            default -> throw new IllegalArgumentException(
                "Unsupported structure: " + object.type()
            );
        };
    }

    TextureRegion campfireFrame(boolean lit, float animationTime) {
        return lit
            ? campfire.getKeyFrame(animationTime, true)
            : extinguished;
    }

    private record EdgeTextures(TextureRegion x, TextureRegion y) {

        TextureRegion at(PlacementAnchor anchor) {
            return switch (anchor) {
                case EDGE_X -> x;
                case EDGE_Y -> y;

                case TILE -> throw new IllegalArgumentException(
                    "Expected an edge"
                );
            };
        }
    }
}
