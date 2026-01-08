package com.ldgd2.masterbridge.network;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Tracks which players have the MasterBridge mod installed.
 */
public class ClientTracker {
    private static final Set<UUID> installedClients = new HashSet<>();
    private static final Set<UUID> pendingClients = new HashSet<>();

    public static void onHandshakeReceived(ServerPlayerEntity player, String version) {
        installedClients.add(player.getUuid());
        pendingClients.remove(player.getUuid());
        System.out.println("MasterBridge Client registered for: " + player.getName().getString() + " (v" + version + ")");
    }

    public static void onPlayerDisconnect(ServerPlayerEntity player) {
        installedClients.remove(player.getUuid());
        pendingClients.remove(player.getUuid());
    }

    public static boolean hasMod(ServerPlayerEntity player) {
        return installedClients.contains(player.getUuid());
    }
}
