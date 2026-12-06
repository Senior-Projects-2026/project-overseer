package com.projectoverseer.server.ai;

/**
 * Server-authoritative tuning for hostile wildlife. Distances are expressed in
 * world units (pixels in the current server world), not tile coordinates.
 */
public enum AggressiveMobType {
    WOLF(new AiConfig(
        40f, 40f, 96f, 0f,
        192f, 256f, 512f,
        34f, 4f, 1.0f,
        0f, 0f
    )),
    BEAR(new AiConfig(
        100f, 28f, 70f, 0f,
        160f, 320f, 640f,
        44f, 8f, 1.5f,
        0f, 0f
    ));

    private final AiConfig config;

    AggressiveMobType(AiConfig config) {
        this.config = config;
    }

    public AiConfig config() {
        return config;
    }
}
