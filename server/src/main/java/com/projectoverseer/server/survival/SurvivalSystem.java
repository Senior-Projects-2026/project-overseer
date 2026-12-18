package com.projectoverseer.server.survival;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.projectoverseer.server.combat.CombatPlayer;
import com.projectoverseer.shared.world.WeatherType;

public class SurvivalSystem {
    public List<Integer> update(
        float deltaTime,
        Map<Integer, SurvivalPlayer> survivalPlayers,
        Map<Integer, CombatPlayer> combatPlayers,
        WeatherType weather
    ) {
        List<Integer> deadPlayers = new ArrayList<>();

        float hungerModifier = (weather == WeatherType.SNOW) ? SurvivalRules.SNOW_HUNGER_MULTIPLIER : 1.0f;
        float regenModifier = (weather == WeatherType.RAIN) ? SurvivalRules.RAIN_REGENERATION_MULTIPLIER : 1.0f;

        for (Map.Entry<Integer, SurvivalPlayer> entry : survivalPlayers.entrySet()) {
            int playerId = entry.getKey();
            SurvivalPlayer survivalPlayer = entry.getValue();
            CombatPlayer combatPlayer = combatPlayers.get(playerId);

            if (combatPlayer == null || !combatPlayer.isAlive()) {
                continue;
            }

            survivalPlayer.update(deltaTime * hungerModifier);

            if (survivalPlayer.hunger() > SurvivalRules.HEALTH_REGENERATION_HUNGER_THRESHOLD) {
                combatPlayer.restoreHealth(SurvivalRules.HEALTH_REGENERATION_RATE * deltaTime * regenModifier);
            }

            if (survivalPlayer.isStarving()) {
                combatPlayer.takeDamage(
                    SurvivalRules.STARVATION_DAMAGE_RATE * deltaTime
                );

                if (!combatPlayer.isAlive()) {
                    deadPlayers.add(playerId);
                }
            }
        }

        return deadPlayers;
    }
}
