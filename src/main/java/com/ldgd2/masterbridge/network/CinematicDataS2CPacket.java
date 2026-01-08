package com.ldgd2.masterbridge.network;

import com.ldgd2.masterbridge.cinematic.CinematicPath;
import com.ldgd2.masterbridge.cinematic.Keyframe;
import com.ldgd2.masterbridge.cinematic.ShaderConfig;
import com.ldgd2.masterbridge.cinematic.math.EasingFunction;
import com.ldgd2.masterbridge.cinematic.effects.EffectTrigger;
// Note: We need to serialize effects too, but for simplicity we might only send basic data first
// or implementing a robust serializer for the whole path.
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record CinematicDataS2CPacket(CinematicPath path) implements CustomPayload {
    public static final CustomPayload.Id<CinematicDataS2CPacket> ID = new CustomPayload.Id<>(NetworkRegistry.CINEMATIC_DATA_PACKET_ID);

    // Custom codec to serialize CinematicPath
    public static final PacketCodec<RegistryByteBuf, CinematicDataS2CPacket> CODEC = PacketCodec.of(
        (value, buf) -> writePath(buf, value.path),
        buf -> new CinematicDataS2CPacket(readPath(buf))
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    private static void writePath(RegistryByteBuf buf, CinematicPath path) {
        buf.writeString(path.name());
        buf.writeBoolean(path.loop());
        buf.writeInt(path.keyframes().size());
        for (Keyframe kf : path.keyframes()) {
            writeKeyframe(buf, kf);
        }
    }

    private static CinematicPath readPath(RegistryByteBuf buf) {
        String name = buf.readString();
        boolean loop = buf.readBoolean();
        int size = buf.readInt();
        List<Keyframe> keyframes = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            keyframes.add(readKeyframe(buf));
        }
        return new CinematicPath(name, keyframes, loop);
    }

    private static void writeKeyframe(RegistryByteBuf buf, Keyframe kf) {
        buf.writeDouble(kf.x());
        buf.writeDouble(kf.y());
        buf.writeDouble(kf.z());
        buf.writeFloat(kf.yaw());
        buf.writeFloat(kf.pitch());
        buf.writeFloat(kf.roll());
        buf.writeFloat(kf.fov());
        buf.writeLong(kf.durationTicks());
        buf.writeEnumConstant(kf.easing());
        
        // Write ShaderConfig
        ShaderConfig shader = kf.shader();
        if (shader == null) {
            buf.writeBoolean(false);
        } else {
            buf.writeBoolean(true);
            buf.writeString(shader.shaderName());
            buf.writeFloat(shader.intensity());
            buf.writeInt(shader.uniforms().size());
            for (Map.Entry<String, Float> entry : shader.uniforms().entrySet()) {
                buf.writeString(entry.getKey());
                buf.writeFloat(entry.getValue());
            }
        }

        // Write Effects (Simplified: we skip complex effects serialization for now or implement Basic ID sending)
        // TODO: Implement full effect serialization
        buf.writeInt(0); // Currently sending 0 effects
    }

    private static Keyframe readKeyframe(RegistryByteBuf buf) {
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        float yaw = buf.readFloat();
        float pitch = buf.readFloat();
        float roll = buf.readFloat();
        float fov = buf.readFloat();
        long duration = buf.readLong();
        EasingFunction easing = buf.readEnumConstant(EasingFunction.class);
        
        ShaderConfig shader = null;
        if (buf.readBoolean()) {
            String shaderName = buf.readString();
            float intensity = buf.readFloat();
            int mapSize = buf.readInt();
            java.util.HashMap<String, Float> uniforms = new java.util.HashMap<>();
            for (int i = 0; i < mapSize; i++) {
                uniforms.put(buf.readString(), buf.readFloat());
            }
            shader = new ShaderConfig(shaderName, intensity, uniforms);
        }

        // Effects
        int effectCount = buf.readInt();
        // Skip reading effects for now as we wrote 0
        
        return new Keyframe(x, y, z, yaw, pitch, roll, fov, duration, easing, java.util.List.of(), shader);
    }
}
