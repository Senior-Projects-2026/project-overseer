package com.projectoverseer.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import com.projectoverseer.entities.Player;
import com.projectoverseer.entities.Fauna;
import com.projectoverseer.shared.Network.MobSnapshot;
import com.projectoverseer.world.MobRenderer;

import java.util.Map;

public final class EntityNameRenderer {

    private final BitmapFont font = new BitmapFont();
    private final GlyphLayout layout = new GlyphLayout();

    public EntityNameRenderer() {
        font.getData().setScale(0.7f);
    }

    public void render(
        SpriteBatch batch,
        OrthographicCamera camera,
        String localPlayerName,
        Player player,
        Map<Integer, Player> otherPlayers,
        Map<Integer, String> playerNames,
        Map<String, MobSnapshot> mobs,
        Map<String, Fauna> faunaEntities
    ) {
        // Local player.
        if (player != null) {
            drawName(
                batch,
                localPlayerName,
                player.getX() + 16f,
                player.getY() + 32f
            );
        }

        // Other players.
        for (Map.Entry<Integer, Player> entry : otherPlayers.entrySet()) {
            Player other = entry.getValue();

            drawName(
                batch,
                playerNames.getOrDefault(entry.getKey(), "Player #" + entry.getKey()),
                other.getX() + 16f,
                other.getY() + 32f
            );
        }

        // Hostile mobs.
        for (MobSnapshot mob : mobs.values()) {
            if (mob == null || mob.type == null) {
                continue;
            }

            String name = switch (mob.type) {
                case "WOLF" -> "Wolf";
                case "BEAR" -> "Bear";
                default -> mob.type;
            };

            drawName(
                batch,
                name,
                mob.x,
                mob.y + MobRenderer.SIZE / 2f
            );
        }

        // Passive fauna.
        for (Fauna fauna : faunaEntities.values()) {
            String name = switch (fauna.getType()) {
                case "squirrel" -> "Squirrel";
                case "rabbit" -> "Rabbit";
                default -> fauna.getType();
            };

            drawName(
                batch,
                name,
                fauna.getX() + 12f,
                fauna.getY() + 24f
            );
        }
    }

    private void drawName(
        SpriteBatch batch,
        String name,
        float centerX,
        float topY
    ) {
        if (name == null || name.isBlank()) {
            return;
        }

        layout.setText(font, name);

        float x = centerX - layout.width / 2f;
        float y = topY + 9f;

        font.setColor(Color.BLACK);
        font.draw(batch, name, x + 1f, y - 1f);

        font.setColor(Color.WHITE);
        font.draw(batch, name, x, y);
    }

    public void dispose() {
        font.dispose();
    }
}