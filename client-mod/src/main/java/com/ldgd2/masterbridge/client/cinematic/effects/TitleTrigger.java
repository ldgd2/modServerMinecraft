package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public record TitleTrigger(
    String text,
    TitleType type,
    int fadeIn,
    int stay,
    int fadeOut
) implements EffectTrigger {
    
    public enum TitleType {
        TITLE, SUBTITLE, ACTIONBAR
    }

    @Override
    public void execute(MinecraftClient client, ClientPlayerEntity player) {
        // TODO: Implement client-side title display
    }
}
