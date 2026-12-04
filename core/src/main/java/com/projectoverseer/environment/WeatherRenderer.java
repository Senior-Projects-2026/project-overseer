package com.projectoverseer.environment;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import com.projectoverseer.shared.world.WeatherType;

public class WeatherRenderer implements Disposable {
    private final ShapeRenderer shapeRenderer;
    private Texture rainTexture;
    private Texture snowTexture;

    private Animation<TextureRegion> rainAnimation;
    private Animation<TextureRegion> snowAnimation;

    private WeatherType activeWeather = WeatherType.CLEAR;
    private float animationTime = 0f;
    private float overlayAlpha = 0f;

    private final float transitionSpeed = ClientConfig.getFloat("graphics.weather.transition.speed", 0.5f);
    private final float maxRainAlpha = ClientConfig.getFloat("graphics.weather.rain.alpha", 0.34f);
    private final float maxSnowAlpha = ClientConfig.getFloat("graphics.weather.snow.alpha", 0.26f);

    public WeatherRenderer() {
        this.shapeRenderer = new ShapeRenderer();
        loadAnimations();
    }

    private void loadAnimations() {
        rainTexture = new Texture(Gdx.files.internal(Assets.WORLD_RAIN_SHEET));
        rainTexture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        TextureRegion[][] rainFrames = TextureRegion.split(rainTexture, 128, 128);
        rainAnimation = new Animation<>(0.05f, flatten(rainFrames, 16));
        rainAnimation.setPlayMode(Animation.PlayMode.LOOP);

        snowTexture = new Texture(Gdx.files.internal(Assets.WORLD_SNOW_SHEET));
        snowTexture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        TextureRegion[][] snowFrames = TextureRegion.split(snowTexture, 128, 128);
        snowAnimation = new Animation<>(0.08f, flatten(snowFrames, 32));
        snowAnimation.setPlayMode(Animation.PlayMode.LOOP);
    }

    private TextureRegion[] flatten(TextureRegion[][] matrix, int maxFrames) {
        TextureRegion[] flat = new TextureRegion[maxFrames];
        int index = 0;
        for (TextureRegion[] row : matrix) {
            for (TextureRegion cell : row) {
                if (index >= maxFrames) break;
                flat[index++] = cell;
            }
        }
        return flat;
    }

    public void update(WeatherType target, float delta) {
        animationTime += delta;

        if (target != WeatherType.CLEAR) {
            activeWeather = target;
        }

        float targetAlpha = switch (target) {
            case RAIN -> maxRainAlpha;
            case SNOW -> maxSnowAlpha;
            case CLEAR -> 0f;
        };

        if (overlayAlpha < targetAlpha) {
            overlayAlpha = Math.min(targetAlpha, overlayAlpha + delta * transitionSpeed);
        } else if (overlayAlpha > targetAlpha) {
            overlayAlpha = Math.max(targetAlpha, overlayAlpha - delta * transitionSpeed);
        }

        if (overlayAlpha <= 0f && target == WeatherType.CLEAR) {
            activeWeather = WeatherType.CLEAR;
        }
    }

    public void render(OrthographicCamera camera, SpriteBatch batch, boolean isNight) {
        if (overlayAlpha <= 0f || activeWeather == WeatherType.CLEAR) return;

        float maxForCurrent = (activeWeather == WeatherType.RAIN) ? maxRainAlpha : maxSnowAlpha;
        float fadeRatio = Math.min(1f, overlayAlpha / Math.max(maxForCurrent, 0.001f));

        // 1. Color tinting (înnorat gri-albăstrui la ploaie, alb rece la ninsoare)
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);

        if (activeWeather == WeatherType.RAIN) {
            // Noaptea reducem opacitatea tint-ului de ploaie ca să nu se facă beznă totală
            float effectiveRainAlpha = isNight ? overlayAlpha * 0.45f : overlayAlpha;
            shapeRenderer.setColor(0.25f, 0.30f, 0.40f, effectiveRainAlpha);
        } else if (activeWeather == WeatherType.SNOW) {
            shapeRenderer.setColor(0.90f, 0.94f, 1.0f, overlayAlpha);
        }

        shapeRenderer.rect(
            camera.position.x - camera.viewportWidth / 2,
            camera.position.y - camera.viewportHeight / 2,
            camera.viewportWidth,
            camera.viewportHeight
        );
        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // 2. Particulele (fac fade-in / fade-out sincron cu overlay-ul)
        TextureRegion activeFrame = (activeWeather == WeatherType.RAIN)
            ? rainAnimation.getKeyFrame(animationTime)
            : snowAnimation.getKeyFrame(animationTime);

        if (activeFrame != null) {
            batch.begin();
            batch.setColor(1f, 1f, 1f, fadeRatio);

            float startX = camera.position.x - camera.viewportWidth / 2;
            float startY = camera.position.y - camera.viewportHeight / 2;
            float endX = startX + camera.viewportWidth;
            float endY = startY + camera.viewportHeight;

            for (float x = startX; x < endX; x += 128) {
                for (float y = startY; y < endY; y += 128) {
                    batch.draw(activeFrame, x, y, 128, 128);
                }
            }

            batch.setColor(Color.WHITE);
            batch.end();
        }
    }

    @Override
    public void dispose() {
        shapeRenderer.dispose();
        if (rainTexture != null) rainTexture.dispose();
        if (snowTexture != null) snowTexture.dispose();
    }
}
