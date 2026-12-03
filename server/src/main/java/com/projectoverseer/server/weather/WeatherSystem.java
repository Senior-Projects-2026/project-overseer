package com.projectoverseer.server.weather;

import com.projectoverseer.server.config.ServerConfig;
import com.projectoverseer.shared.Network.CampfireUpdated;
import com.projectoverseer.shared.Network.WeatherSync;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.WeatherType;
import com.projectoverseer.shared.world.WorldResource;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public class WeatherSystem {
    private final float weatherDuration;
    private float timer = 0f;
    private WeatherType currentUniversalWeather = WeatherType.CLEAR;
    private final Random random;

    public WeatherSystem() {
        this(
            ServerConfig.getFloat("gameplay.weather.duration.seconds", 40f),
            new Random()
        );
    }

    WeatherSystem(float weatherDuration, Random random) {
        this.weatherDuration = weatherDuration;
        this.random = random;
    }

    public WeatherType current() {
        return currentUniversalWeather;
    }

    public void setWeather(
        WeatherType type,
        List<Chunk> loadedChunks,
        Consumer<Object> broadcaster,
        List<CampfireUpdated> extinguishedTracking
    ) {
        if (currentUniversalWeather == type) return;
        currentUniversalWeather = type;

        System.out.println("SERVER: Weather changed to " + type);
        broadcaster.accept(new WeatherSync(type));

        if (type == WeatherType.RAIN || type == WeatherType.SNOW) {
            extinguishAllCampfires(loadedChunks, broadcaster, extinguishedTracking);
        }
    }

    public void update(
        float delta,
        List<Chunk> loadedChunks,
        Consumer<Object> broadcaster,
        List<CampfireUpdated> extinguishedTracking
    ) {
        timer += delta;
        if (timer >= weatherDuration) {
            timer = 0f;
            WeatherType next;
            int roll = random.nextInt(100);
            if (roll < 50) {
                next = WeatherType.CLEAR;
            } else if (roll < 80) {
                next = WeatherType.RAIN;
            } else {
                next = WeatherType.SNOW;
            }
            setWeather(next, loadedChunks, broadcaster, extinguishedTracking);
        }
    }

    private void extinguishAllCampfires(
        List<Chunk> loadedChunks,
        Consumer<Object> broadcaster,
        List<CampfireUpdated> extinguishedTracking
    ) {
        for (Chunk chunk : loadedChunks) {
            for (WorldResource resource : List.copyOf(chunk.getResources())) {
                if (resource.type() == ResourceType.CAMPFIRE && resource.count() > 0) {
                    int localX = Chunk.localCoordinate(resource.tileX());
                    int localY = Chunk.localCoordinate(resource.tileY());

                    chunk.setResource(localX, localY, ResourceType.CAMPFIRE, 0);

                    CampfireUpdated packet = new CampfireUpdated(resource.tileX(), resource.tileY(), 0);
                    extinguishedTracking.add(packet);
                    broadcaster.accept(packet);
                    System.out.println("SERVER: Campfire at (" + resource.tileX() + ", " + resource.tileY() + ") was extinguished by " + currentUniversalWeather);
                }
            }
        }
    }
}
