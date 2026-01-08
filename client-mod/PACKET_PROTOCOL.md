# MasterBridge Cinematic Packet Protocol

## Overview
Communication between server and client uses Fabric's Custom Payload system with `PacketByteBuf` for serialization.

## Packet IDs

All packets use the namespace `masterbridge`:

```java
public static final Identifier HANDSHAKE_C2S = Identifier.of("masterbridge", "cinematic_handshake");
public static final Identifier START_CINEMATIC_S2C = Identifier.of("masterbridge", "start_cinematic");
public static final Identifier CAMERA_UPDATE_S2C = Identifier.of("masterbridge", "camera_update");
public static final Identifier STOP_CINEMATIC_S2C = Identifier.of("masterbridge", "stop_cinematic");
```

---

## 1. Handshake Packet (Client → Server)

**When**: Sent immediately when player joins server
**Purpose**: Tell server "I have the client mod installed"

### Packet Structure
```
Identifier: masterbridge:cinematic_handshake
Direction: Client → Server
```

### Data Format
```java
PacketByteBuf buf;
buf.writeString(MOD_VERSION);  // e.g., "1.0.0"
buf.writeInt(PROTOCOL_VERSION); // e.g., 1
```

### Fields
| Field | Type | Description |
|-------|------|-------------|
| `modVersion` | String | Client mod version (e.g., "1.0.0") |
| `protocolVersion` | int | Packet protocol version (currently 1) |

### Server Response
Server calls: `CinematicController.getInstance().registerClientModPlayer(playerUuid, version)`

### Example Implementation

**Client Side** (`HandshakeC2SPacket.java`):
```java
public record HandshakeC2SPacket(String modVersion, int protocolVersion) implements CustomPayload {
    public static final CustomPayload.Id<HandshakeC2SPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "cinematic_handshake"));
    
    public static final PacketCodec<PacketByteBuf, HandshakeC2SPacket> CODEC = 
        PacketCodec.of(HandshakeC2SPacket::write, HandshakeC2SPacket::new);
    
    public HandshakeC2SPacket(PacketByteBuf buf) {
        this(buf.readString(), buf.readInt());
    }
    
    public void write(PacketByteBuf buf) {
        buf.writeString(modVersion);
        buf.writeInt(protocolVersion);
    }
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
```

**Server Side** (Handler in `MasterBridge.java`):
```java
ServerPlayNetworking.registerGlobalReceiver(
    Identifier.of("masterbridge", "cinematic_handshake"),
    (server, player, handler, buf, responseSender) -> {
        String version = buf.readString();
        int protocol = buf.readInt();
        
        server.execute(() -> {
            CinematicController.getInstance()
                .registerClientModPlayer(player.getUuid(), version);
        });
    }
);
```

---

## 2. Start Cinematic Packet (Server → Client)

**When**: Server calls `CinematicController.startCinematic()` for a player with client mod
**Purpose**: Send complete cinematic path to client for local interpolation

### Packet Structure
```
Identifier: masterbridge:start_cinematic
Direction: Server → Client
```

### Data Format
```java
PacketByteBuf buf;

// Path metadata
buf.writeString(path.name());
buf.writeInt(path.keyframes().size());
buf.writeBoolean(path.loop());

// For each keyframe
for (Keyframe kf : path.keyframes()) {
    // Position
    buf.writeDouble(kf.x());
    buf.writeDouble(kf.y());
    buf.writeDouble(kf.z());
    
    // Rotation
    buf.writeFloat(kf.yaw());
    buf.writeFloat(kf.pitch());
    buf.writeFloat(kf.roll());
    
    // Camera properties
    buf.writeFloat(kf.fov());
    
    // Timing
    buf.writeLong(kf.durationTicks());
    buf.writeEnumConstant(kf.easing());  // EasingFunction enum
    
    // Shader (nullable)
    buf.writeBoolean(kf.shader() != null);
    if (kf.shader() != null) {
        buf.writeString(kf.shader().shaderName());
        buf.writeFloat(kf.shader().intensity());
        
        // Write shader uniforms
        Map<String, Float> uniforms = kf.shader().uniforms();
        buf.writeInt(uniforms.size());
        for (var entry : uniforms.entrySet()) {
            buf.writeString(entry.getKey());
            buf.writeFloat(entry.getValue());
        }
    }
    
    // Effects (we'll skip for now - client doesn't need them)
    // Effects are executed server-side
}
```

### Fields
| Field | Type | Description |
|-------|------|-------------|
| `pathName` | String | Unique cinematic identifier |
| `keyframeCount` | int | Number of keyframes |
| `loop` | boolean | Whether path loops |
| **Per Keyframe:** | | |
| `x`, `y`, `z` | double | World position |
| `yaw`, `pitch`, `roll` | float | Rotation (degrees) |
| `fov` | float | Field of view (degrees) |
| `durationTicks` | long | Ticks to reach this from previous |
| `easing` | enum | Easing function (0-11) |
| `hasShader` | boolean | Whether shader is present |
| `shaderName` | String | Shader identifier (if has) |
| `shaderIntensity` | float | 0.0 to 1.0 |
| `uniformCount` | int | Number of shader uniforms |
| `uniformName` | String | Uniform variable name |
| `uniformValue` | float | Uniform value |

### Example Implementation

**Server Side** (`CinematicController.java` - replace TODO at line 102):
```java
if (hasClientMod) {
    // Send cinematic data packet to client
    ServerPlayNetworking.send(player, createStartCinematicPacket(path));
    System.out.println("[MasterBridge] Starting cinematic '" + path.name() + "' for " + 
                     player.getName().getString() + " (Client Mod)");
}

private static CustomPayload createStartCinematicPacket(CinematicPath path) {
    return new StartCinematicS2CPacket(path);
}
```

**Client Side** (`StartCinematicS2CPacket.java`):
```java
public record StartCinematicS2CPacket(CinematicPath path) implements CustomPayload {
    public static final CustomPayload.Id<StartCinematicS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "start_cinematic"));
    
    public static final PacketCodec<PacketByteBuf, StartCinematicS2CPacket> CODEC = 
        PacketCodec.of(StartCinematicS2CPacket::write, StartCinematicS2CPacket::read);
    
    public static StartCinematicS2CPacket read(PacketByteBuf buf) {
        String name = buf.readString();
        int count = buf.readInt();
        boolean loop = buf.readBoolean();
        
        List<Keyframe> keyframes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // Read position
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            
            // Read rotation
            float yaw = buf.readFloat();
            float pitch = buf.readFloat();
            float roll = buf.readFloat();
            
            // Read camera
            float fov = buf.readFloat();
            
            // Read timing
            long duration = buf.readLong();
            EasingFunction easing = buf.readEnumConstant(EasingFunction.class);
            
            // Read shader
            ShaderConfig shader = null;
            if (buf.readBoolean()) {
                String shaderName = buf.readString();
                float intensity = buf.readFloat();
                
                Map<String, Float> uniforms = new HashMap<>();
                int uniformCount = buf.readInt();
                for (int j = 0; j < uniformCount; j++) {
                    uniforms.put(buf.readString(), buf.readFloat());
                }
                
                shader = new ShaderConfig(shaderName, intensity, uniforms);
            }
            
            Keyframe kf = new Keyframe(x, y, z, yaw, pitch, roll, fov, 
                                       duration, easing, List.of(), shader);
            keyframes.add(kf);
        }
        
        return new StartCinematicS2CPacket(new CinematicPath(name, keyframes, loop));
    }
    
    public void write(PacketByteBuf buf) {
        // Write path metadata
        buf.writeString(path.name());
        buf.writeInt(path.keyframes().size());
        buf.writeBoolean(path.loop());
        
        // Write each keyframe (same as read, but reversed)
        for (Keyframe kf : path.keyframes()) {
            buf.writeDouble(kf.x());
            buf.writeDouble(kf.y());
            buf.writeDouble(kf.z());
            buf.writeFloat(kf.yaw());
            buf.writeFloat(kf.pitch());
            buf.writeFloat(kf.roll());
            buf.writeFloat(kf.fov());
            buf.writeLong(kf.durationTicks());
            buf.writeEnumConstant(kf.easing());
            
            buf.writeBoolean(kf.shader() != null);
            if (kf.shader() != null) {
                buf.writeString(kf.shader().shaderName());
                buf.writeFloat(kf.shader().intensity());
                
                Map<String, Float> uniforms = kf.shader().uniforms();
                buf.writeInt(uniforms.size());
                for (var entry : uniforms.entrySet()) {
                    buf.writeString(entry.getKey());
                    buf.writeFloat(entry.getValue());
                }
            }
        }
    }
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
```

**Client Handler** (`ClientNetworkHandler.java`):
```java
ClientPlayNetworking.registerGlobalReceiver(
    StartCinematicS2CPacket.ID.id(),
    (client, handler, buf, responseSender) -> {
        StartCinematicS2CPacket packet = StartCinematicS2CPacket.read(buf);
        
        client.execute(() -> {
            // Start cinematic on client
            ClientCinematicController.getInstance()
                .startCinematic(packet.path());
        });
    }
);
```

---

## 3. Camera Update Packet (Server → Client) [OPTIONAL]

**When**: Every server tick (20 TPS) during cinematic
**Purpose**: Real-time position corrections if needed

> **Note**: This packet is OPTIONAL. The client can interpolate everything locally from the Start Cinematic packet. Only send this if you need server-authoritative camera control.

### Packet Structure
```
Identifier: masterbridge:camera_update
Direction: Server → Client
```

### Data Format
```java
PacketByteBuf buf;
buf.writeDouble(state.x());
buf.writeDouble(state.y());
buf.writeDouble(state.z());
buf.writeFloat(state.yaw());
buf.writeFloat(state.pitch());
buf.writeFloat(state.roll());
buf.writeFloat(state.fov());
```

### Fields
| Field | Type | Description |
|-------|------|-------------|
| `x`, `y`, `z` | double | Current camera position |
| `yaw`, `pitch`, `roll` | float | Current camera rotation |
| `fov` | float | Current field of view |

### Example Implementation

**Server Side** (`CinematicController.java` - replace TODO at line 156):
```java
if (cinematic.hasClientMod()) {
    // Send optional camera update packet to client
    // (Only if you want server-authoritative updates)
    CameraState state = cinematic.interpolate(currentTick);
    ServerPlayNetworking.send(player, new CameraUpdateS2CPacket(state));
}
```

---

## 4. Stop Cinematic Packet (Server → Client)

**When**: Cinematic completes or is manually stopped
**Purpose**: Tell client to end cinematic and restore camera control

### Packet Structure
```
Identifier: masterbridge:stop_cinematic
Direction: Server → Client
```

### Data Format
```java
PacketByteBuf buf;
// No data - just a signal
```

### Fields
None - this is a simple signal packet.

### Example Implementation

**Server Side** (`CinematicController.java` - replace TODO at line 126):
```java
if (cinematic.hasClientMod()) {
    // Send stop packet to client
    ServerPlayNetworking.send(player, new StopCinematicS2CPacket());
}
```

**Client Side** (`StopCinematicS2CPacket.java`):
```java
public record StopCinematicS2CPacket() implements CustomPayload {
    public static final CustomPayload.Id<StopCinematicS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "stop_cinematic"));
    
    public static final PacketCodec<PacketByteBuf, StopCinematicS2CPacket> CODEC = 
        PacketCodec.of(
            (packet, buf) -> {}, // No data to write
            (buf) -> new StopCinematicS2CPacket() // No data to read
        );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
```

**Client Handler**:
```java
ClientPlayNetworking.registerGlobalReceiver(
    StopCinematicS2CPacket.ID.id(),
    (client, handler, payload, responseSender) -> {
        client.execute(() -> {
            ClientCinematicController.getInstance().stopCinematic();
        });
    }
);
```

---

## Network Registration

### Server Side (`MasterBridge.java` in `onInitialize()`):

```java
// Register packet receiver (C2S)
ServerPlayNetworking.registerGlobalReceiver(
    Identifier.of("masterbridge", "cinematic_handshake"),
    (server, player, handler, buf, responseSender) -> {
        String version = buf.readString();
        int protocol = buf.readInt();
        
        server.execute(() -> {
            CinematicController.getInstance()
                .registerClientModPlayer(player.getUuid(), version);
        });
    }
);

// Register payload types (S2C)
PayloadTypeRegistry.playS2C().register(
    StartCinematicS2CPacket.ID, 
    StartCinematicS2CPacket.CODEC
);
PayloadTypeRegistry.playS2C().register(
    CameraUpdateS2CPacket.ID, 
    CameraUpdateS2CPacket.CODEC
);
PayloadTypeRegistry.playS2C().register(
    StopCinematicS2CPacket.ID, 
    StopCinematicS2CPacket.CODEC
);
```

### Client Side (`MasterBridgeClient.java` in `onInitializeClient()`):

```java
// Register payload types (C2S)
PayloadTypeRegistry.playC2S().register(
    HandshakeC2SPacket.ID, 
    HandshakeC2SPacket.CODEC
);

// Register packet receivers (S2C)
ClientPlayNetworking.registerGlobalReceiver(
    StartCinematicS2CPacket.ID, 
    (payload, context) -> {
        context.client().execute(() -> {
            ClientCinematicController.getInstance()
                .startCinematic(payload.path());
        });
    }
);

ClientPlayNetworking.registerGlobalReceiver(
    CameraUpdateS2CPacket.ID, 
    (payload, context) -> {
        context.client().execute(() -> {
            ClientCinematicController.getInstance()
                .updateCamera(payload.state());
        });
    }
);

ClientPlayNetworking.registerGlobalReceiver(
    StopCinematicS2CPacket.ID, 
    (payload, context) -> {
        context.client().execute(() -> {
            ClientCinematicController.getInstance()
                .stopCinematic();
        });
    }
);
```

---

## Packet Flow Diagram

```
CLIENT                                    SERVER
  |                                         |
  | --- Handshake (v1.0.0, protocol=1) --> |
  |                                         | Register client mod player
  |                                         |
  |                                         | Admin triggers cinematic
  |                                         | CinematicController.startCinematic()
  |                                         |
  | <-- StartCinematic (full path data) --- |
  |                                         |
  | Start local interpolation               |
  | Apply camera roll, FOV, shaders         |
  |                                         |
  | [OPTIONAL]                              |
  | <-- CameraUpdate (20 TPS) ------------- |
  | Sync corrections                        |
  |                                         |
  |                                         | Cinematic completes
  | <-- StopCinematic -------------------- |
  |                                         |
  | Restore camera control                  |
  | Remove shaders                          |
  |                                         |
```

---

## Data Classes to Copy from Server

The client needs these **exact same classes** as the server:

1. `CameraState.java` - Camera state record
2. `Keyframe.java` - Keyframe data
3. `CinematicPath.java` - Path with keyframes
4. `ShaderConfig.java` - Shader configuration
5. `EasingFunction.java` - Easing functions enum
6. `BezierCurve.java` - Interpolation math (for client-side interpolation)

Copy these from:
```
server/src/main/java/com/ldgd2/masterbridge/cinematic/
server/src/main/java/com/ldgd2/masterbridge/cinematic/math/
```

To:
```
client/src/main/java/com/ldgd2/masterbridge/client/cinematic/data/
client/src/main/java/com/ldgd2/masterbridge/client/cinematic/math/
```

---

## Testing Checklist

- [ ] Handshake sent on join
- [ ] Server logs "Player has CinematicClient v1.0.0"
- [ ] Start cinematic packet received
- [ ] All keyframes deserialized correctly
- [ ] Client starts interpolating smoothly
- [ ] Camera roll applied (visual tilt)
- [ ] FOV changes work (dolly zoom)
- [ ] Shaders load and apply
- [ ] Stop packet ends cinematic
- [ ] Camera control restored

---

## Bandwidth Estimation

**Handshake**: ~20 bytes
**Start Cinematic** (5 keyframes, 2 shaders): ~500 bytes
**Camera Update** (optional): ~32 bytes × 20/sec = 640 bytes/sec
**Stop Cinematic**: ~10 bytes

Total for 5-second cinematic (no realtime updates): **~530 bytes**
Total with realtime updates: **~3.7 KB** (very reasonable)
