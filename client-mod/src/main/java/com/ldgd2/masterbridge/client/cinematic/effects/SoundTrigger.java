package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

public record SoundTrigger(
    String soundId,
    float volume,
    float pitch,
    boolean loop
) implements EffectTrigger {
    @Override
    public void execute(MinecraftClient client, ClientPlayerEntity player) {
        // TODO: Implement client-side sound playback
    }
}
