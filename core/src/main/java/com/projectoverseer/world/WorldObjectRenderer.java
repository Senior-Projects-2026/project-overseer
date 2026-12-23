package com.projectoverseer.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.LongMap;
import com.badlogic.gdx.utils.TimeUtils;
import com.projectoverseer.Assets;
import com.projectoverseer.entities.Player;
import com.projectoverseer.shared.Network.MobSnapshot;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.WorldResource;
import com.badlogic.gdx.Gdx;
import com.projectoverseer.ItemIconRegistry;
import com.projectoverseer.shared.items.ItemType;
import com.projectoverseer.shared.placement.PlacedObject;
import com.projectoverseer.gameplay.PlacementPreviewController.Preview;
import com.projectoverseer.shared.placement.PlacementKey;
import com.projectoverseer.shared.world.WeatherType;
import com.projectoverseer.shared.placement.PlacementMap;


/** Draws resources, players, and mobs in a common back-to-front ground-Y order. */
public final class WorldObjectRenderer implements Disposable {

    private static final Comparator<DrawEntry> DRAW_ORDER =
        Comparator.comparingDouble(DrawEntry::groundY)
            .reversed()
            .thenComparingInt(entry -> entry.mob() != null ? 0 : 1)
            .thenComparingDouble(DrawEntry::x);

    private final List<Texture> textures = new ArrayList<>();
    private final List<DrawEntry> entries = new ArrayList<>();

    private final TextureRegion tree;
    private final TextureRegion[] rocks;
    private final TextureRegion berryBush;
    private final TextureRegion depletedBush;
    private final PlacementTextureRegistry placementTextures;
    private float animationTime;

    private static final float TREE_SHAKE_DURATION = 0.18f;
    private static final float TREE_SHAKE_OFFSET = 2f;
    private final LongMap<Long> shakingTrees = new LongMap<>();
    private final List<ImpactParticle> impactParticles = new ArrayList<>();
    private final Texture particleTexture;

    public WorldObjectRenderer(ItemIconRegistry itemIcons) {
        try {
            Pixmap pixel = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
            pixel.setColor(1f, 1f, 1f, 1f);
            pixel.fill();
            particleTexture = new Texture(pixel);
            pixel.dispose();
            particleTexture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);

            // Regions remove empty padding in the original generated PNGs without
            // rewriting them. Anchors and world dimensions are in ResourceAppearance.
            tree = load(Assets.WORLD_TREE, 22, 73, 1057, 1308);

            rocks = new TextureRegion[]{
                load(Assets.WORLD_ROCK_1, 346, 278, 759, 609),
                load(Assets.WORLD_ROCK_2, 48, 228, 1440, 684),
                load(Assets.WORLD_ROCK_3, 234, 173, 1080, 708)
            };

            berryBush = load(Assets.WORLD_BERRY_BUSH, 0, 0, 500, 500);
            depletedBush = load(Assets.WORLD_BUSH, 0, 0, 500, 500);

            placementTextures = new PlacementTextureRegistry(
                (type, path) -> loadPlacement(itemIcons, type, path),

                loadAnimation(
                    itemIcons,
                    ItemType.CAMPFIRE,
                    Assets.WORLD_CAMPFIRE,
                    0.12f
                ),

                loadCampfireExtinguished(
                    Assets.WORLD_CAMPFIRE_EXTINGUISHED,
                    3
                ),

                loadAnimation(
                    itemIcons,
                    ItemType.FURNACE,
                    Assets.WORLD_FURNACE_LIT,
                    0.12f
                ),

                loadAnimation(
                    itemIcons,
                    ItemType.TORCH,
                    Assets.WORLD_TORCH,
                    0.10f
                )
            );
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
    }

    /** Emits a brief burst on a server-confirmed tree or rock hit. */
    public void triggerImpact(
        int tileX,
        int tileY,
        boolean wood
    ) {
        emitImpact(
            (tileX + 0.5f) * TileRenderer.TILE_SIZE,
            (tileY + 0.5f) * TileRenderer.TILE_SIZE,
            wood
        );
    }

    public void triggerStructureImpact(PlacedObject object) {
        PlacementKey.Bounds bounds = object.key().bounds();

        boolean wood = object.type() != ItemType.STONE_WALL
            && object.type() != ItemType.FURNACE;

        emitImpact(
            (float) (bounds.x() + bounds.width() / 2),
            (float) (bounds.y() + bounds.height() / 2),
            wood
        );
    }

    private void emitImpact(float x, float y, boolean wood) {
        for (int i = 0; i < 7; i++) {
            double angle = Math.random() * Math.PI * 2;
            float speed = 18f + (float) Math.random() * 30f;

            impactParticles.add(new ImpactParticle(
                x,
                y,
                (float) Math.cos(angle) * speed,
                (float) Math.sin(angle) * speed,
                wood ? 0.42f : 0.62f,
                wood ? 0.25f : 0.64f,
                wood ? 0.12f : 0.70f,
                0.32f
            ));
        }
    }

    /** Draws and advances lightweight 2D debris particles in world coordinates. */
    public void renderImpacts(SpriteBatch batch, float delta) {
        for (int i = impactParticles.size() - 1; i >= 0; i--) {
            ImpactParticle particle = impactParticles.get(i);
            particle.life -= delta;
            if (particle.life <= 0f) {
                impactParticles.remove(i);
                continue;
            }
            particle.x += particle.vx * delta;
            particle.y += particle.vy * delta;
            particle.vy -= 48f * delta;
            batch.setColor(particle.r, particle.g, particle.b,
                Math.min(1f, particle.life / 0.12f));
            batch.draw(particleTexture, particle.x, particle.y, 3f, 3f);
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }

    public void renderPlacementPreview(
        SpriteBatch batch,
        Preview preview,
        WeatherType weather,
        PlacementMap structures
    ){
        if (preview == null) {
            return;
        }

        PlacementKey key = preview.key();

        PlacementKey.Bounds bounds = key.bounds();

        ResourceAppearance.Placement sprite =
            ResourceAppearance.placement(
                preview.type(),
                key
            ).withCorners(
                preview.type(),
                key,
                structures
            );

        TextureRegion region = placementTextures.previewRegion(
            preview,
            weather,
            animationTime
        );

        float red = preview.canPlace() ? 0.25f : 1f;
        float green = preview.canPlace() ? 1f : 0.22f;

        float previousColor = batch.getPackedColor();

        try {
            batch.setColor(
                red,
                green,
                0.25f,
                0.30f
            );

            batch.draw(
                particleTexture,
                (float) bounds.x(),
                (float) bounds.y(),
                (float) bounds.width(),
                (float) bounds.height()
            );

            batch.setColor(
                red,
                green,
                0.35f,
                0.72f
            );

            drawSprite(
                batch,
                region,
                sprite,
                sprite.x()
            );
        } finally {
            batch.setPackedColor(previousColor);
        }
    }

    private TextureRegion placementIcon(
        ItemIconRegistry icons,
        ItemType type,
        String path
    ) {
        Gdx.app.log(
            "Placement",
            "Missing " + path + ", using icon for " + type.itemId()
        );

        return new TextureRegion(icons.texture(type));
    }

    private static TextureRegion crop(
        Texture texture,
        ResourceAppearance.SpriteCrop area
    ) {
        return crop(
            texture,
            area.x(),
            area.y(),
            area.width(),
            area.height()
        );
    }

    private static TextureRegion crop(
        Texture texture,
        int x,
        int y,
        int width,
        int height
    ) {
        float scale = texture.getWidth() / 2048f;

        int left = Math.round(x * scale);
        int top = Math.round(y * scale);

        return new TextureRegion(
            texture,
            left,
            top,
            Math.round((x + width) * scale) - left,
            Math.round((y + height) * scale) - top
        );
    }

    private Animation<TextureRegion> loadAnimation(
        ItemIconRegistry icons,
        ItemType type,
        String path,
        float frameDuration
    ) {
        if (!Gdx.files.internal(path).exists()) {
            return new Animation<>(
                frameDuration,
                placementIcon(icons, type, path)
            );
        }

        Texture sheet = loadTexture(path);

        TextureRegion[] frames = switch (path) {
            case Assets.WORLD_CAMPFIRE ->
                TextureRegion.split(sheet, 256, 1024)[0];

            case Assets.WORLD_FURNACE_LIT ->
                framesAt(
                    sheet,
                    352,
                    300,
                    426,
                    36, 371, 706, 1042, 1377, 1712
                );

            case Assets.WORLD_TORCH ->
                framesAt(
                    sheet,
                    256,
                    192,
                    768,
                    84, 417, 757, 1098, 1438, 1774
                );

            default -> throw new IllegalArgumentException(
                "Unknown animation: " + path
            );
        };

        Animation<TextureRegion> animation =
            new Animation<>(frameDuration, frames);

        animation.setPlayMode(Animation.PlayMode.LOOP);

        return animation;
    }

    private static TextureRegion[] framesAt(
        Texture sheet,
        int y,
        int width,
        int height,
        int... offsetsX
    ) {
        TextureRegion[] frames = new TextureRegion[offsetsX.length];

        for (int i = 0; i < frames.length; i++) {
            frames[i] = crop(
                sheet,
                offsetsX[i],
                y,
                width,
                height
            );
        }

        return frames;
    }
    private TextureRegion loadPlacement(
        ItemIconRegistry icons,
        ItemType type,
        String path
    ) {
        if (!Gdx.files.internal(path).exists()) {
            return placementIcon(icons, type, path);
        }

        Texture texture = loadTexture(path);

        return switch (path) {
            case Assets.WORLD_FENCE_X ->
                crop(texture, 0, 656, 2048, 735);

            case Assets.WORLD_FENCE_Y ->
                crop(texture, 922, 72, 204, 1976);

            case Assets.WORLD_STONE_WALL_X ->
                crop(texture, ResourceAppearance.WALL_X);

            case Assets.WORLD_STONE_WALL_Y ->
                crop(texture, ResourceAppearance.WALL_Y);

            case Assets.WORLD_GATE_X_CLOSED, Assets.WORLD_GATE_X_OPEN ->
                crop(texture, 176, 420, 1696, 1260);

            case Assets.WORLD_GATE_Y_CLOSED ->
                crop(texture, 880, 120, 288, 1826);

            case Assets.WORLD_GATE_Y_OPEN ->
                crop(texture, 880, 120, 576, 1826);

            case Assets.WORLD_FURNACE_UNLIT ->
                crop(texture, 458, 134, 1132, 1608);

            default -> new TextureRegion(texture);
        };
    }

    private Texture loadTexture(String path) {
        Texture texture = new Texture(path);

        textures.add(texture);

        texture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        return texture;
    }

    private TextureRegion load(
        String path,
        int x,
        int y,
        int width,
        int height
    ) {
        return new TextureRegion(
            loadTexture(path),
            x,
            y,
            width,
            height
        );
    }

    private TextureRegion loadCampfireExtinguished(
        String path,
        int frameIndex
    ) {
        Texture texture = loadTexture(path);

        int frameWidth = texture.getWidth() / 6;
        int frameHeight = texture.getHeight();

        return new TextureRegion(
            texture,
            frameIndex * frameWidth,
            0,
            frameWidth,
            frameHeight
        );
    }

    private Animation<TextureRegion> loadAnimation(
        String path,
        int frameWidth,
        int frameHeight,
        float frameDuration
    ) {
        Texture texture = loadTexture(path);

        TextureRegion[][] frames = TextureRegion.split(
            texture,
            frameWidth,
            frameHeight
        );

        TextureRegion[] animationFrames = new TextureRegion[
            frames.length * frames[0].length
            ];

        int index = 0;

        for (TextureRegion[] row : frames) {
            for (TextureRegion frame : row) {
                animationFrames[index++] = frame;
            }
        }

        Animation<TextureRegion> animation =
            new Animation<>(frameDuration, animationFrames);

        animation.setPlayMode(Animation.PlayMode.LOOP);

        return animation;
    }

    private void addResources(
        Iterable<Chunk> chunks,
        VisibleTileBounds view
    ) {
        for (Chunk chunk : chunks) {
            for (WorldResource resource : chunk.getResources()) {
                ResourceAppearance.Placement p =
                    ResourceAppearance.placement(resource);

                if (!p.intersects(view)) {
                    continue;
                }

                TextureRegion region = switch (resource.type()) {
                    case TREE -> tree;

                    case ROCK -> rocks[ResourceAppearance.rockVariant(
                        resource.tileX(),
                        resource.tileY()
                    )];

                    case BERRY_BUSH ->
                        resource.count() > 0
                            ? berryBush
                            : depletedBush;

                    case CAMPFIRE ->
                        placementTextures.campfireFrame(
                            resource.count() > 0,
                            animationTime
                        );
                };

                float shake = getResourceShakeX(
                    resource.tileX(),
                    resource.tileY()
                );

                addSprite(p, region, shake);
            }
        }
    }

    private void addStructures(
        PlacementMap structures,
        VisibleTileBounds view
    ) {
        for (PlacedObject object : structures.values()) {
            ResourceAppearance.Placement p =
                ResourceAppearance.placement(object)
                    .withCorners(
                        object.type(),
                        object.key(),
                        structures
                    );

            if (!p.intersects(view)) {
                continue;
            }

            addSprite(
                p,
                placementTextures.region(object, animationTime),
                0f
            );
        }
    }

    private static void drawSprite(
        SpriteBatch batch,
        TextureRegion region,
        ResourceAppearance.Placement p,
        float x
    ) {
        float left = p.leftCap();
        float right = p.rightCap();

        float width = p.width() - left - right;

        batch.draw(
            region,
            x + left,
            p.y(),
            width,
            p.height()
        );

        if (left == 0f && right == 0f) {
            return;
        }

        float u = region.getU();
        float u2 = region.getU2();

        float scale = (u2 - u) / width;

        if (left > 0f) {
            batch.draw(
                region.getTexture(),
                x,
                p.y(),
                left,
                p.height(),
                u2 - left * scale,
                region.getV2(),
                u2,
                region.getV()
            );
        }

        if (right > 0f) {
            batch.draw(
                region.getTexture(),
                x + left + width,
                p.y(),
                right,
                p.height(),
                u,
                region.getV2(),
                u + right * scale,
                region.getV()
            );
        }
    }

    private void addSprite(
        ResourceAppearance.Placement p,
        TextureRegion region,
        float offsetX
    ) {
        entries.add(new DrawEntry(
            p.groundY(),
            p.x() + offsetX,
            region,
            p,
            null,
            null
        ));
    }

    /** Caller owns the begun batch, configured with the world camera projection. */
    public void render(
        SpriteBatch batch,
        Iterable<Chunk> chunks,
        PlacementMap structures,
        OrthographicCamera camera,
        Player localPlayer,
        Iterable<Player> otherPlayers,
        Iterable<MobSnapshot> mobs,
        MobRenderer mobRenderer
    ) {
        entries.clear();

        VisibleTileBounds view = VisibleTileBounds.fromView(
            camera.position.x,
            camera.position.y,
            camera.viewportWidth,
            camera.viewportHeight,
            camera.zoom
        );

        animationTime += Gdx.graphics.getDeltaTime();

        addResources(chunks, view);
        addStructures(structures, view);

        addPlayer(localPlayer);

        for (Player player : otherPlayers) {
            addPlayer(player);
        }

        if (mobs != null && mobRenderer != null) {
            for (MobSnapshot mob : mobs) {
                if (mob == null) {
                    continue;
                }

                entries.add(new DrawEntry(
                    mob.y,
                    mob.x,
                    null,
                    null,
                    null,
                    mob
                ));
            }
        }

        entries.sort(DRAW_ORDER);

        for (DrawEntry entry : entries) {
            if (entry.player() != null) {
                entry.player().render(batch);
            } else if (entry.mob() != null) {
                mobRenderer.renderOne(batch, entry.mob());
            } else {
                ResourceAppearance.Placement p = entry.placement();

                drawSprite(
                    batch,
                    entry.region(),
                    p,
                    entry.x()
                );
            }
        }
        entries.clear();
    }

    private void addPlayer(Player player) {
        entries.add(new DrawEntry(player.getY(), player.getX(), null, null, player, null));
    }

    public PlacedObject findStructureAt(
        PlacementMap structures,
        float worldX,
        float worldY,
        Predicate<PlacedObject> selectable
    ) {
        PlacedObject selected = null;
        ResourceAppearance.Placement best = null;

        for (PlacedObject object : structures.values()) {
            if (!selectable.test(object)) {
                continue;
            }

            ResourceAppearance.Placement p =
                ResourceAppearance.placement(object)
                    .withCorners(
                        object.type(),
                        object.key(),
                        structures
                    );

            if (worldX < p.x()
                || worldX > p.x() + p.width()
                || worldY < p.y()
                || worldY > p.y() + p.height()) {
                continue;
            }

            if (best == null
                || p.groundY() < best.groundY()
                || (p.groundY() == best.groundY()
                && p.x() > best.x())) {

                selected = object;
                best = p;
            }
        }

        return selected;
    }

    public WorldResource findResourceAt(
        Iterable<Chunk> chunks,
        float worldX,
        float worldY
    ) {
        WorldResource selected = null;
        float selectedGroundY = Float.POSITIVE_INFINITY;
        float selectedX = Float.NEGATIVE_INFINITY;

        for (Chunk chunk : chunks) {
            for (WorldResource resource : chunk.getResources()) {
                ResourceAppearance.Placement placement =
                    ResourceAppearance.placement(resource);

                boolean inside =
                    worldX >= placement.x()
                        && worldX <= placement.x() + placement.width()
                        && worldY >= placement.y()
                        && worldY <= placement.y() + placement.height();

                if (!inside) {
                    continue;
                }

                if (placement.groundY() < selectedGroundY
                    || (placement.groundY() == selectedGroundY
                    && placement.x() > selectedX)) {

                    selected = resource;
                    selectedGroundY = placement.groundY();
                    selectedX = placement.x();
                }
            }
        }

        return selected;
    }

    private static long treeKey(int tileX, int tileY) {
        return ((long) tileX << 32)
            | (tileY & 0xFFFFFFFFL);
    }

    private float getResourceShakeX(int tileX, int tileY) {
        long key = treeKey(tileX, tileY);
        Long endTime = shakingTrees.get(key);
        if (endTime == null) {
            return 0f;
        }
        long now = TimeUtils.nanoTime();
        if (now >= endTime) {
            shakingTrees.remove(key);
            return 0f;
        }
        long phase = (now / 30_000_000L) % 2L;
        return phase == 0L
            ? -TREE_SHAKE_OFFSET
            : TREE_SHAKE_OFFSET;
    }

    public void triggerResourceShake(int tileX, int tileY) {
        long key = treeKey(tileX, tileY);
        long endTime = TimeUtils.nanoTime()
            + (long) (TREE_SHAKE_DURATION * 1_000_000_000L);

        shakingTrees.put(key, endTime);
    }

    @Override
    public void dispose() {
        for (Texture texture : textures) texture.dispose();
        if (particleTexture != null) particleTexture.dispose();
        impactParticles.clear();
        textures.clear();
        entries.clear();
    }

    private record DrawEntry(float groundY, float x, TextureRegion region,
                             ResourceAppearance.Placement placement, Player player,
                             MobSnapshot mob) {}
    private static final class ImpactParticle {
        float x, y, vx, vy, r, g, b, life;
        ImpactParticle(float x, float y, float vx, float vy, float r, float g, float b, float life) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.r = r; this.g = g; this.b = b; this.life = life;
        }
    }
}
