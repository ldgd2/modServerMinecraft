package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public record CommandTrigger(
    String command
) implements EffectTrigger {
    @Override
    public void execute(MinecraftClient client, ClientPlayerEntity player) {
        // TODO: Implement client-side command execution (if allowed/safe)
    }
}
