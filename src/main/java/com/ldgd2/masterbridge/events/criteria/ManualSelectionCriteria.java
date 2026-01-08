package com.ldgd2.masterbridge.events.criteria;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.ldgd2.masterbridge.events.SelectionCriteria;

import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Criterio que selecciona jugadores de una lista manual.
 */
public class ManualSelectionCriteria implements SelectionCriteria {
    
    private final Set<UUID> selectedUUIDs = new HashSet<>();
    private final Set<String> selectedNames = new HashSet<>();
    
    public ManualSelectionCriteria(Set<String> playerNames) {
        this.selectedNames.addAll(playerNames);
    }
    
    public void addPlayer(UUID uuid) {
        selectedUUIDs.add(uuid);
    }
    
    public void addPlayer(String name) {
        selectedNames.add(name.toLowerCase());
    }
    
    @Override
    public boolean matches(ServerPlayerEntity player) {
        return selectedUUIDs.contains(player.getUuid()) ||
               selectedNames.contains(player.getName().getString().toLowerCase());
    }
    
    @Override
    public String getDescription() {
        return "Selección manual: " + selectedNames;
    }
}
