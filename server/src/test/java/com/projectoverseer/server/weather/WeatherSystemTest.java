package com.projectoverseer.server.weather;

import com.projectoverseer.shared.Network.CampfireUpdated;
import com.projectoverseer.shared.Network.WeatherSync;
import com.projectoverseer.shared.world.Chunk;
import com.projectoverseer.shared.world.ResourceType;
import com.projectoverseer.shared.world.TileType;
import com.projectoverseer.shared.world.WeatherType;
import com.projectoverseer.shared.world.WorldResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WeatherSystemTest {

    private WeatherSystem weatherSystem;
    private Chunk chunk;
    private List<Chunk> chunks;
    private List<Object> sentPackets;
    private List<CampfireUpdated> extinguishedTracking;

    @BeforeEach
    void setUp() {
        weatherSystem = new WeatherSystem(10f, new Random(42));
        chunk = new Chunk(0, 0, TileType.GRASS);
        chunk.setResource(7, 6, ResourceType.CAMPFIRE, 1);
        chunks = List.of(chunk);
        sentPackets = new ArrayList<>();
        extinguishedTracking = new ArrayList<>();
    }

    @Test
    void shouldStartWithClearWeather() {
        assertEquals(WeatherType.CLEAR, weatherSystem.current());
    }

    @Test
    void shouldBroadcastWeatherAndExtinguishLitCampfiresOnRain() {
        weatherSystem.setWeather(WeatherType.RAIN, chunks, sentPackets::add, extinguishedTracking);

        assertEquals(WeatherType.RAIN, weatherSystem.current());
        assertEquals(0, chunk.getResource(7, 6).count());
        assertEquals(1, extinguishedTracking.size());
        assertEquals(7, extinguishedTracking.get(0).tileX);
        assertEquals(6, extinguishedTracking.get(0).tileY);
        assertEquals(0, extinguishedTracking.get(0).count);

        assertEquals(2, sentPackets.size());
        assertInstanceOf(WeatherSync.class, sentPackets.get(0));
        assertEquals(WeatherType.RAIN, ((WeatherSync) sentPackets.get(0)).weatherType);
        assertInstanceOf(CampfireUpdated.class, sentPackets.get(1));
    }

    @Test
    void shouldExtinguishLitCampfiresOnSnow() {
        weatherSystem.setWeather(WeatherType.SNOW, chunks, sentPackets::add, extinguishedTracking);

        assertEquals(WeatherType.SNOW, weatherSystem.current());
        assertEquals(0, chunk.getResource(7, 6).count());
        assertEquals(1, extinguishedTracking.size());
    }

    @Test
    void shouldNotBroadcastWhenWeatherDoesNotChange() {
        weatherSystem.setWeather(WeatherType.RAIN, chunks, sentPackets::add, extinguishedTracking);
        sentPackets.clear();

        weatherSystem.setWeather(WeatherType.RAIN, chunks, sentPackets::add, extinguishedTracking);

        assertTrue(sentPackets.isEmpty());
    }

    @Test
    void shouldNotReExtinguishAlreadyExtinguishedCampfire() {
        weatherSystem.setWeather(WeatherType.RAIN, chunks, sentPackets::add, extinguishedTracking);
        sentPackets.clear();

        weatherSystem.setWeather(WeatherType.CLEAR, chunks, sentPackets::add, extinguishedTracking);
        sentPackets.clear();

        weatherSystem.setWeather(WeatherType.SNOW, chunks, sentPackets::add, extinguishedTracking);

        assertEquals(1, sentPackets.size());
        assertInstanceOf(WeatherSync.class, sentPackets.get(0));
        assertEquals(1, extinguishedTracking.size());
    }

    @Test
    void shouldAllowZeroCountForCampfireWorldResource() {
        WorldResource unlit = new WorldResource(ResourceType.CAMPFIRE, 7, 6, 0);
        assertEquals(0, unlit.count());
        assertEquals(ResourceType.CAMPFIRE, unlit.type());
    }

    @Test
    void shouldTransitionWeatherOnlyAfterDurationElapses() {
        Random fixedRainRandom = new Random() {
            @Override
            public int nextInt(int bound) {
                return 60; // 50..79 -> WeatherType.RAIN
            }
        };
        WeatherSystem timedSystem = new WeatherSystem(10f, fixedRainRandom);

        timedSystem.update(5f, chunks, sentPackets::add, extinguishedTracking);
        assertEquals(WeatherType.CLEAR, timedSystem.current());
        assertTrue(sentPackets.isEmpty());

        timedSystem.update(5f, chunks, sentPackets::add, extinguishedTracking);
        assertEquals(WeatherType.RAIN, timedSystem.current());
        assertEquals(0, chunk.getResource(7, 6).count());
    }
}
