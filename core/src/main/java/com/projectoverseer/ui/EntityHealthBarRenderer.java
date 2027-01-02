package com.projectoverseer.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.entities.Fauna;
import com.projectoverseer.entities.Player;
import com.projectoverseer.gameplay.PlayerStats;
import com.projectoverseer.shared.Network.MobSnapshot;

public final class EntityHealthBarRenderer implements Disposable {
    private static final float BAR_WIDTH = 28f;
    private static final float BAR_HEIGHT = 3f;
    private static final float PLAYER_WIDTH = 32f;
    private static final float PLAYER_HEIGHT = 32f;
    private static final float FAUNA_SIZE = 24f;
    private static final float MOB_SIZE = 32f;
    private static final float OFFSET = 18f;

    private static final Color BACKGROUND = new Color(0.35f, 0.08f, 0.08f, 0.9f);
    private static final Color HEALTH = new Color(0.15f, 0.85f, 0.2f, 1f);

    private final ShapeRenderer shapes = new ShapeRenderer();

    public void render(
        OrthographicCamera camera,
        Iterable<Player> players,
        Iterable<Fauna> faunaEntities,
        Iterable<MobSnapshot> mobs
    ) {
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        if (players != null) {
            for (Player player : players) {
                if (player == null) continue;

                drawBar(
                    camera,
                    player.getX() + PLAYER_WIDTH / 2f,
                    player.getY() + PLAYER_HEIGHT + OFFSET,
                    player.getStats().getHealth(),
                    PlayerStats.MAX_HEALTH
                );
            }
        }

        if (faunaEntities != null) {
            for (Fauna fauna : faunaEntities) {
                if (fauna == null) continue;

                drawBar(
                    camera,
                    fauna.getX() + FAUNA_SIZE / 2f,
                    fauna.getY() + FAUNA_SIZE + OFFSET,
                    fauna.getHealth(),
                    fauna.getMaxHealth()
                );
            }
        }

        if (mobs != null) {
            for (MobSnapshot mob : mobs) {
                if (mob == null) continue;

                drawBar(
                    camera,
                    mob.x,
                    mob.y + MOB_SIZE / 2f + OFFSET,
                    mob.health,
                    mob.maxHealth
                );
            }
        }

        shapes.end();
    }

    private void drawBar(
        OrthographicCamera camera,
        float centerX,
        float y,
        float health,
        float maxHealth
    ) {
        if (maxHealth <= 0f || health <= 0f) return;

        float left = centerX - BAR_WIDTH / 2f;

        if (!camera.frustum.boundsInFrustum(
            centerX,
            y + BAR_HEIGHT / 2f,
            0f,
            BAR_WIDTH / 2f,
            BAR_HEIGHT / 2f,
            0f
        )) {
            return;
        }

        float ratio = Math.max(0f, Math.min(1f, health / maxHealth));

        shapes.setColor(BACKGROUND);
        shapes.rect(left, y, BAR_WIDTH, BAR_HEIGHT);

        shapes.setColor(HEALTH);
        shapes.rect(left, y, BAR_WIDTH * ratio, BAR_HEIGHT);
    }

    @Override
    public void dispose() {
        shapes.dispose();
    }
}
