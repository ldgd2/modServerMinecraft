package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public record BodycamShakeTrigger(
    float intensity,
    int durationTicks
) implements EffectTrigger {
    @Override
    public void execute(MinecraftClient client, ClientPlayerEntity player) {
        // TODO: Implement client-side camera shake
    }
}
