package com.ldgd2.masterbridge.client.cinematic.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Base interface for all cinematic effects that can be triggered during keyframes.
 * Client-side version.
 */
public sealed interface EffectTrigger permits
    SoundTrigger,
    ParticleTrigger,
    TitleTrigger,
    LightningTrigger,
    CommandTrigger,
    BodycamShakeTrigger,
    SlowMotionTrigger {
    
    /**
     * Executes this effect on the client
     */
    void execute(MinecraftClient client, ClientPlayerEntity player);
}
