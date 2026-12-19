package com.projectoverseer.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.projectoverseer.Assets;
import com.projectoverseer.config.ClientConfig;
import com.projectoverseer.shared.world.WeatherType;

public final class WeatherAudio implements Disposable {
    private static final float FADE_SECONDS = 1.5f;
    private final Music rain, wind, birds, crickets;
    private final float master = MathUtils.clamp(ClientConfig.getFloat("audio.sfx.volume", 1f), 0f, 1f);
    private final float cricketsVolume = master * MathUtils.clamp(ClientConfig.getFloat("audio.weather.crickets.volume", 0.12f), 0f, 1f);
    private final float birdsVolume = master * MathUtils.clamp(ClientConfig.getFloat("audio.weather.birds.volume", 0.35f), 0f, 1f);
    private final float rainVolume = master * MathUtils.clamp(ClientConfig.getFloat("audio.weather.rain.volume", 0.4f), 0f, 1f);
    private final float windVolume = master * MathUtils.clamp(ClientConfig.getFloat("audio.weather.snow.volume", 0.24f), 0f, 1f);

    public WeatherAudio() {
        this(Gdx.audio.newMusic(Gdx.files.internal(Assets.SFX_RAIN)),
            Gdx.audio.newMusic(Gdx.files.internal(Assets.SFX_SNOW_WIND)),
            Gdx.audio.newMusic(Gdx.files.internal(Assets.SFX_BIRDS)),
            Gdx.audio.newMusic(Gdx.files.internal(Assets.SFX_CRICKETS)));
    }

    WeatherAudio(Music rain, Music wind, Music birds, Music crickets) {
        this.rain = rain;
        this.wind = wind;
        this.birds = birds;
        this.crickets = crickets;
        for (Music track : new Music[]{rain, wind, birds, crickets}) {
            track.setLooping(true);
            track.setVolume(0f);
        }
    }

    public void update(WeatherType weather, boolean night, boolean playing, float delta) {
        fade(rain, playing && weather == WeatherType.RAIN, rainVolume, delta);
        fade(wind, playing && weather == WeatherType.SNOW, windVolume, delta);
        fade(birds, playing && !night && weather == WeatherType.CLEAR, birdsVolume, delta);
        fade(crickets, playing && night && weather == WeatherType.CLEAR, cricketsVolume, delta);
    }

    private static void fade(Music track, boolean active, float max, float delta) {
        float current = track.getVolume();
        float step = max * delta / FADE_SECONDS;
        float next = active ? Math.min(max, current + step) : Math.max(0f, current - step);
        if (next == current) return;
        track.setVolume(next);
        if (next == 0f) track.stop();
        else if (!track.isPlaying()) track.play();
    }

    @Override public void dispose() {
        rain.dispose();
        wind.dispose();
        birds.dispose();
        crickets.dispose();
    }
}
