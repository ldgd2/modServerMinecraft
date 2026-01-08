package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public record LightningTrigger(
    boolean damage,
    boolean fire
) implements EffectTrigger {
    @Override
    public void execute(MinecraftClient client, ClientPlayerEntity player) {
        // TODO: Implement client-side lightning effect (visual only)
    }
}
