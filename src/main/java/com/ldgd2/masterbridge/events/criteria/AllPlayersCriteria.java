package com.ldgd2.masterbridge.events.criteria;

import com.ldgd2.masterbridge.events.SelectionCriteria;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Criterio que selecciona a todos los jugadores conectados.
 */
public class AllPlayersCriteria implements SelectionCriteria {
    
    @Override
    public boolean matches(ServerPlayerEntity player) {
        return true;
    }
    
    @Override
    public String getDescription() {
        return "Todos los jugadores";
    }
}
