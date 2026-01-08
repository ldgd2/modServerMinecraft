package com.ldgd2.masterbridge.client.rendering;

import net.minecraft.util.Identifier;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages custom skins for specific entities (like the Admin NPC).
 */
public class ClientSkinManager {
    private static final ClientSkinManager INSTANCE = new ClientSkinManager();
    private final Map<UUID, Identifier> skinOverrides = new ConcurrentHashMap<>();

    private ClientSkinManager() {}

    public static ClientSkinManager getInstance() {
        return INSTANCE;
    }

    public void setSkinOverride(UUID uuid, String texturePath) {
        if (texturePath == null || texturePath.isEmpty()) {
            skinOverrides.remove(uuid);
        } else {
            skinOverrides.put(uuid, Identifier.of(texturePath));
        }
    }

    public Identifier getSkinOverride(UUID uuid) {
        return skinOverrides.get(uuid);
    }
}
