package com.ldgd2.masterbridge.client.skins;

import net.minecraft.util.Identifier;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClientSkinManager {
    private static final ClientSkinManager INSTANCE = new ClientSkinManager();
    private final Map<UUID, Identifier> customSkins = new ConcurrentHashMap<>();

    public static ClientSkinManager getInstance() {
        return INSTANCE;
    }

    public void setSkin(UUID entityId, String skinPath) {
        if (skinPath.contains("admin")) {
            Identifier randomSkin = getRandomAdminSkin();
            if (randomSkin != null) {
                customSkins.put(entityId, randomSkin);
                System.out.println("[ClientSkinManager] Assigned RANDOM admin skin for " + entityId + ": " + randomSkin);
                return;
            }
        }
        
        customSkins.put(entityId, Identifier.of(skinPath));
        System.out.println("[ClientSkinManager] Set skin for " + entityId + " to " + skinPath);
    }

    public Identifier getSkin(UUID entityId) {
        return customSkins.get(entityId);
    }
    
    public boolean hasCustomSkin(UUID entityId) {
        return customSkins.containsKey(entityId);
    }

    private Identifier getRandomAdminSkin() {
        try {
            net.minecraft.resource.ResourceManager resourceManager = net.minecraft.client.MinecraftClient.getInstance().getResourceManager();
            java.util.List<Identifier> adminSkins = new java.util.ArrayList<>(resourceManager.findResources("skins", 
                path -> path.getPath().contains("admin") && path.getPath().endsWith(".png")).keySet());
            
            if (!adminSkins.isEmpty()) {
                return adminSkins.get(new java.util.Random().nextInt(adminSkins.size()));
            }
        } catch (Exception e) {
            System.err.println("[ClientSkinManager] Error finding random admin skins: " + e.getMessage());
        }
        return null; // Fallback to original behavior found in caller or just null
    }
}
