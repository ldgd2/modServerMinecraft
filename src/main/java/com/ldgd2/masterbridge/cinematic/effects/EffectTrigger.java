package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Base interface for all cinematic effects that can be triggered during keyframes.
 * Effects can work in both vanilla mode (commands/particles/sounds) and client mod mode (advanced rendering).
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
     * Executes this effect
     * 
     * @param server Minecraft server instance
     * @param player Target player
     * @param hasClientMod Whether the player has the client companion mod installed
     */
    void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod);
}
