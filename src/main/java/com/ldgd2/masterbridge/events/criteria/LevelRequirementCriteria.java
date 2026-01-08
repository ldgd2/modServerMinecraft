package com.ldgd2.masterbridge.events.criteria;

import com.ldgd2.masterbridge.events.SelectionCriteria;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Criterio que selecciona jugadores con un nivel mínimo de experiencia.
 */
public class LevelRequirementCriteria implements SelectionCriteria {
    
    private final int minLevel;
    
    public LevelRequirementCriteria(int minLevel) {
        this.minLevel = minLevel;
    }
    
    @Override
    public boolean matches(ServerPlayerEntity player) {
        return player.experienceLevel >= minLevel;
    }
    
    @Override
    public String getDescription() {
        return "Nivel mínimo: " + minLevel;
    }
}
