package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Displays a title, subtitle, or actionbar message to the player
 */
public record TitleTrigger(
    String text,
    TitleType type,
    int fadeIn,    // Ticks to fade in
    int stay,      // Ticks to stay on screen
    int fadeOut    // Ticks to fade out
) implements EffectTrigger {
    
    public enum TitleType {
        TITLE,      // Large centered text
        SUBTITLE,   // Smaller text below title
        ACTIONBAR   // Text above hotbar
    }
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        Text message = Text.literal(text);
        
        switch (type) {
            case TITLE -> {
                player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.s2c.play.TitleS2CPacket(message)
                );
                player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(fadeIn, stay, fadeOut)
                );
            }
            case SUBTITLE -> {
                player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(message)
                );
                player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(fadeIn, stay, fadeOut)
                );
            }
            case ACTIONBAR -> {
                player.sendMessage(message, true);  // true = actionbar
            }
        }
    }
    
    /**
     * Creates a simple title with default timing
     */
    public static TitleTrigger title(String text) {
        return new TitleTrigger(text, TitleType.TITLE, 10, 70, 20);
    }
    
    /**
     * Creates a subtitle with default timing
     */
    public static TitleTrigger subtitle(String text) {
        return new TitleTrigger(text, TitleType.SUBTITLE, 10, 70, 20);
    }
    
    /**
     * Creates an actionbar message
     */
    public static TitleTrigger actionbar(String text) {
        return new TitleTrigger(text, TitleType.ACTIONBAR, 0, 20, 0);
    }
    
    /**
     * Preset dramatic titles
     */
    public static class Presets {
        public static final TitleTrigger LIGHTNING_STRIKE = new TitleTrigger(
            "⚡",
            TitleType.TITLE,
            0,    // Instant
            10,   // 0.5 seconds
            10
        );
        
        public static final TitleTrigger EVENT_STARTING = new TitleTrigger(
            "EVENTO INICIADO",
            TitleType.TITLE,
            10,
            40,
            10
        );
        
        public static final TitleTrigger BOSS_APPEAR = new TitleTrigger(
            "☠ BOSS APARECIÓ ☠",
            TitleType.TITLE,
            5,
            60,
            15
        );
    }
}
