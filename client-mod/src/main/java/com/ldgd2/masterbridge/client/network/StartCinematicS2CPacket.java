package com.ldgd2.masterbridge.client.network;

import com.ldgd2.masterbridge.client.cinematic.data.*;
import com.ldgd2.masterbridge.client.cinematic.math.EasingFunction;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server to client packet containing full cinematic path data.
 * Sent when server starts a cinematic for a player with the client mod.
 */
public record StartCinematicS2CPacket(CinematicPath path) implements CustomPayload {
    
    public static final CustomPayload.Id<StartCinematicS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "start_cinematic"));
    
    public static final PacketCodec<PacketByteBuf, StartCinematicS2CPacket> CODEC = 
        PacketCodec.of(StartCinematicS2CPacket::write, StartCinematicS2CPacket::read);
    
    /**
     * Read packet from buffer
     */
    public static StartCinematicS2CPacket read(PacketByteBuf buf) {
        // Read path metadata
        String name = buf.readString();
        // Server writes: name, loop, size (see CinematicDataS2CPacket.writePath)
        boolean loop = buf.readBoolean();
        int keyframeCount = buf.readInt();
        
        // Read keyframes
        List<Keyframe> keyframes = new ArrayList<>();
        for (int i = 0; i < keyframeCount; i++) {
            // Read position
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            
            // Read rotation
            float yaw = buf.readFloat();
            float pitch = buf.readFloat();
            float roll = buf.readFloat();
            
            // Read camera properties
            float fov = buf.readFloat();
            
            // Read timing
            long durationTicks = buf.readLong();
            EasingFunction easing = buf.readEnumConstant(EasingFunction.class);
            
            // Read shader (nullable)
            ShaderConfig shader = null;
            if (buf.readBoolean()) {
                String shaderName = buf.readString();
                float intensity = buf.readFloat();
                
                // Read shader uniforms
                Map<String, Float> uniforms = new HashMap<>();
                int uniformCount = buf.readInt();
                for (int j = 0; j < uniformCount; j++) {
                    String uniformName = buf.readString();
                    float uniformValue = buf.readFloat();
                    uniforms.put(uniformName, uniformValue);
                }
                
                shader = new ShaderConfig(shaderName, intensity, uniforms);
            }

            // Consume effect count (Server writes int 0)
            int effectCount = buf.readInt();
            
            // Create keyframe (no effects on client side yet)
            Keyframe kf = new Keyframe(
                x, y, z,
                yaw, pitch, roll,
                fov,
                durationTicks,
                easing,
                shader
            );
            keyframes.add(kf);
        }
        
        CinematicPath cinematicPath = new CinematicPath(name, keyframes, loop);
        return new StartCinematicS2CPacket(cinematicPath);
    }
    
    /**
     * Write packet to buffer
     */
    public void write(PacketByteBuf buf) {
        // Write path metadata
        buf.writeString(path.name());
        buf.writeInt(path.keyframes().size());
        buf.writeBoolean(path.loop());
        
        // Write each keyframe
        for (Keyframe kf : path.keyframes()) {
            // Write position
            buf.writeDouble(kf.x());
            buf.writeDouble(kf.y());
            buf.writeDouble(kf.z());
            
            // Write rotation
            buf.writeFloat(kf.yaw());
            buf.writeFloat(kf.pitch());
            buf.writeFloat(kf.roll());
            
            // Write camera properties
            buf.writeFloat(kf.fov());
            
            // Write timing
            buf.writeLong(kf.durationTicks());
            buf.writeEnumConstant(kf.easing());
            
            // Write shader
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
        }
    }
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
