package com.ldgd2.masterbridge.events;

import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Interface para criterios de selección de jugadores para eventos.
 */
public interface SelectionCriteria {
    
    /**
     * Verifica si el jugador cumple el criterio de selección.
     * @param player Jugador a evaluar
     * @return true si el jugador cumple el criterio
     */
    boolean matches(ServerPlayerEntity player);
    
    /**
     * Obtiene una descripción legible del criterio.
     * @return Descripción del criterio
     */
    String getDescription();
}
