# Server Integration Guide

This guide explains how to integrate the client mod capabilities into the server-side MasterBridge mod.

## 📡 Server-Side Changes Needed

### 1. **Track Client Capabilities**

Add to `MasterBridge.java` or create a new `ClientCapabilityTracker.java`:

```java
public class ClientCapabilityTracker {
    private static final Map<UUID, Set<String>> clientCapabilities = new HashMap<>();
    
    public static void registerClient(ServerPlayerEntity player, Set<String> capabilities) {
        clientCapabilities.put(player.getUuid(), capabilities);
        LOGGER.info("Player {} has capabilities: {}", player.getName().getString(), capabilities);
    }
    
    public static boolean hasCapability(ServerPlayerEntity player, String capability) {
        return clientCapabilities.getOrDefault(player.getUuid(), Set.of()).contains(capability);
    }
    
    public static void removeClient(UUID playerUuid) {
        clientCapabilities.remove(playerUuid);
    }
}
```

Register the handshake packet handler:

```java
ServerPlayNetworking.registerGlobalReceiver(
    Identifier.of("masterbridge", "handshake_c2s"),
    (server, player, handler, buf, responseSender) -> {
        String modVersion = buf.readString();
        int capabilityCount = buf.readVarInt();
        Set<String> capabilities = new HashSet<>();
        for (int i = 0; i < capabilityCount; i++) {
            capabilities.add(buf.readString());
        }
        
        server.execute(() -> {
            ClientCapabilityTracker.registerClient(player, capabilities);
        });
    }
);
```

### 2. **Modify CinematicDirector**

Update `startCinematic()` to check client capabilities:

```java
public void startCinematic(ServerPlayerEntity player, CinematicPath path, 
                          @Nullable ShaderConfig shader) {
    // Check if player has client mod
    boolean hasClientMod = ClientCapabilityTracker.hasCapability(player, "ROLL");
    
    // If no client mod, convert to vanilla-compatible path
    if (!hasClientMod) {
        path = convertToVanillaPath(path);
        shader = null; // No shaders in vanilla mode
    }
    
    // ... rest of existing code
    
    // Send start packet
    sendStartCinematicPacket(player, cinematicId, path, shader);
}

private CinematicPath convertToVanillaPath(CinematicPath path) {
    // Convert all keyframes to vanilla (no roll, default FOV, no shaders)
    List<Keyframe> vanillaKeyframes = path.keyframes().stream()
        .map(kf -> Keyframe.simple(
            kf.x(), kf.y(), kf.z(),
            kf.yaw(), kf.pitch(),
            kf.durationTicks()
        ))
        .toList();
    
    return new CinematicPath(path.name(), vanillaKeyframes, path.loop());
}
```

### 3. **Send Start Cinematic Packet**

```java
private void sendStartCinematicPacket(ServerPlayerEntity player, String cinematicId,
                                     CinematicPath path, @Nullable ShaderConfig shader) {
    PacketByteBuf buf = PacketByteBufs.create();
    
    // Write cinematic ID
    buf.writeString(cinematicId);
    
    // Write path
    buf.writeString(path.name());
    buf.writeBoolean(path.loop());
    buf.writeVarInt(path.keyframes().size());
    
    for (Keyframe kf : path.keyframes()) {
        buf.writeDouble(kf.x());
        buf.writeDouble(kf.y());
        buf.writeDouble(kf.z());
        buf.writeFloat(kf.yaw());
        buf.writeFloat(kf.pitch());
        buf.writeFloat(kf.roll());
        buf.writeFloat(kf.fov());
        buf.writeLong(kf.durationTicks());
        buf.writeString(kf.easing().name());
    }
    
    // Write shader config (optional)
    buf.writeBoolean(shader != null);
    if (shader != null) {
        buf.writeString(shader.shaderName());
        buf.writeFloat(shader.intensity());
        
        // Write uniforms
        buf.writeVarInt(shader.uniforms().size());
        for (Map.Entry<String, Float> entry : shader.uniforms().entrySet()) {
            buf.writeString(entry.getKey());
            buf.writeFloat(entry.getValue());
        }
    }
    
    ServerPlayNetworking.send(player, 
        Identifier.of("masterbridge", "start_cinematic_s2c"), buf);
}
```

### 4. **Send Stop Cinematic Packet**

```java
private void sendStopCinematicPacket(ServerPlayerEntity player, String cinematicId) {
    PacketByteBuf buf = PacketByteBufs.create();
    buf.writeString(cinematicId);
    
    ServerPlayNetworking.send(player, 
        Identifier.of("masterbridge", "stop_cinematic_s2c"), buf);
}
```

### 5. **Handle Player Disconnect**

```java
ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
    ClientCapabilityTracker.removeClient(handler.player.getUuid());
});
```

---

## 🔗 Integration Checklist

- [ ] Add `ClientCapabilityTracker` class
- [ ] Register handshake packet receiver
- [ ] Modify `CinematicDirector.startCinematic()` to check capabilities
- [ ] Implement `convertToVanillaPath()` method
- [ ] Implement `sendStartCinematicPacket()` method
- [ ] Implement `sendStopCinematicPacket()` method
- [ ] Register disconnect handler to clean up capabilities
- [ ] Test with client mod installed
- [ ] Test with vanilla client (fallback mode)

---

## 🧪 Testing

### With Client Mod
1. Install both server and client mods
2. Connect to server
3. Check server logs for: `"Player <name> has capabilities: [ROLL, FOV, SHADERS]"`
4. Trigger a cinematic with roll/FOV/shaders
5. Verify effects work correctly

### Without Client Mod (Vanilla)
1. Remove client mod
2. Connect to server
3. Trigger same cinematic
4. Verify camera moves but without roll/FOV/shaders
5. Should still work, just with vanilla camera control

---

## 📝 Notes

- The server automatically detects if client has the companion mod
- Vanilla clients get a degraded experience (no roll/FOV/shaders)
- All cinematics should still work in vanilla mode
- Client capabilities are cleared on disconnect
- Handshake is sent automatically when client joins server

---

## 🎬 Example Usage

```java
// This works for BOTH vanilla and modded clients
CinematicPath path = new CinematicPath(
    "epic_intro",
    List.of(
        Keyframe.cinematic(0, 100, 0, 0, 0, 30, 90, 60, 
            EasingFunction.EASE_IN_OUT_CUBIC, ShaderConfig.VHS),
        Keyframe.cinematic(10, 110, 10, 90, 0, 0, 70, 60,
            EasingFunction.EASE_IN_OUT_CUBIC, null)
    ),
    false
);

CinematicDirector.getInstance().startCinematic(player, path, ShaderConfig.VHS);

// Result:
// - Client with mod: Gets full experience (roll, FOV, VHS shader)
// - Vanilla client: Gets basic camera movement (no roll/FOV/shader)
```
