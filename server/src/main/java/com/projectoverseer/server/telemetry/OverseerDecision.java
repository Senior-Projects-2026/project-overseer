package com.projectoverseer.server.telemetry;

public class OverseerDecision {
    public float difficulty_score;
    public SpawnDecisionData spawn;

    public static class SpawnDecisionData {
        public boolean enabled;
        public int recommended_count;
        public float interval_seconds;
        public int max_alive;
    }

    public static SpawnDecisionData defaultFallback(boolean isNight) {
        SpawnDecisionData fallback = new SpawnDecisionData();
        fallback.enabled = true;
        fallback.recommended_count = isNight ? 2 : 1;
        fallback.interval_seconds = isNight ? 8.0f : 12.0f;
        fallback.max_alive = isNight ? 12 : 6;
        return fallback;
    }
}
