package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.network.AdminSkinS2CPacket;
import com.ldgd2.masterbridge.network.NetworkRegistry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Random;
import java.util.UUID;

public class AdminSkinManager {
    
    private static final Random random = new Random();
    private static final List<String> SKINS = List.of(
        "masterbridge:textures/skin/admin_default.png",
        "masterbridge:textures/skin/admin_suit.png",
        "masterbridge:textures/skin/admin_armor.png",
        "masterbridge:textures/skin/admin_glitch.png"
    );

    public static String getRandomSkin() {
        return SKINS.get(random.nextInt(SKINS.size()));
    }

    public static void applyRandomSkin(ServerPlayerEntity targetPlayer, UUID entityUUID) {
        String skin = getRandomSkin();
        NetworkRegistry.sendToPlayer(targetPlayer, new AdminSkinS2CPacket(entityUUID, skin));
    }
    
    public static void applyRandomSkin(List<ServerPlayerEntity> targets, UUID entityUUID) {
        String skin = getRandomSkin();
        for (ServerPlayerEntity p : targets) {
             NetworkRegistry.sendToPlayer(p, new AdminSkinS2CPacket(entityUUID, skin));
        }
    }
}
