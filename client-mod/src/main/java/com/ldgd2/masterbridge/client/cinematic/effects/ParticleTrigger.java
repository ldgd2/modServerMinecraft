package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

public record ParticleTrigger(
    String particleId,
    Vec3d offset,
    float spreadX,
    float spreadY,
    float spreadZ,
    float speed,
    int count
) implements EffectTrigger {
    @Override
    public void execute(MinecraftClient client, ClientPlayerEntity player) {
        // TODO: Implement client-side particle spawning
    }
}
