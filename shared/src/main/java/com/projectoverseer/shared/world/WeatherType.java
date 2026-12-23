package com.projectoverseer.shared.world;

public enum WeatherType {
    CLEAR,
    RAIN,
    SNOW;

    public boolean extinguishesCampfires() {
        return this == RAIN || this == SNOW;
    }
}
