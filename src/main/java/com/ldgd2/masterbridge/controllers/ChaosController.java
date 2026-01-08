package com.ldgd2.masterbridge.controllers;

import com.ldgd2.masterbridge.events.SpecialEventManager;
import io.javalin.http.Context;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

public class ChaosController {

    private final MinecraftServer serverInstance;

    public ChaosController(MinecraftServer serverInstance) {
        this.serverInstance = serverInstance;
    }

    @SuppressWarnings("unchecked")
    public void handleEvent(Context ctx) {
        Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);

        // 1. PARSEO DE PARÁMETROS
        String type = (String) body.getOrDefault("type", "random"); // invasion, apocalypse, animal, coliseum, meteor
        int difficulty = parseInt(body.get("difficulty"), 5);
        String targetName = (String) body.getOrDefault("target", "all");
        
        // --- EL FLAG TROLL (False por defecto) ---
        boolean trollMode = Boolean.parseBoolean(String.valueOf(body.getOrDefault("troll", "false")));

        // 2. SELECCIÓN DE OBJETIVOS
        List<ServerPlayerEntity> targets = new ArrayList<>();
        if (targetName.equalsIgnoreCase("all")) {
            targets.addAll(serverInstance.getPlayerManager().getPlayerList());
        } else {
            ServerPlayerEntity p = serverInstance.getPlayerManager().getPlayer(targetName);
            if (p != null) targets.add(p);
        }

        if (targets.isEmpty()) {
            ctx.status(404).json(Collections.singletonMap("error", "Jugador no encontrado"));
            return;
        }

        // 3. EJECUCIÓN (Hilo del Servidor)
        serverInstance.execute(() -> {
            for (ServerPlayerEntity player : targets) {
                
                // A. ACTIVAR SISTEMA DE PARANOIA (Si se solicitó)
                if (trollMode) {
                    // Duración del trolleo: 60 segundos base + 10s por nivel de dificultad
                    int trollDuration = 60 + (difficulty * 10);
                    ParanoiaSystem.start(player, trollDuration);
                    player.sendMessage(Text.literal("⚠ ALERTA DE INESTABILIDAD ⚠").formatted(Formatting.RED), false);
                }

                // B. DESPACHAR EL EVENTO PRINCIPAL
                dispatchEventType(type, player, difficulty);
            }
        });

        ctx.json(Map.of(
            "status", "Evento iniciado", 
            "type", type, 
            "troll_active", trollMode
        ));
    }

    private void dispatchEventType(String type, ServerPlayerEntity player, int diff) {
        switch (type.toLowerCase()) {
            // --- EVENTOS CINEMÁTICOS ---
            case "invasion":
                CinematicDirector.playEventCinematic("invasion", player, diff);
                break;
            case "apocalypse":
                CinematicDirector.playEventCinematic("apocalypse", player, diff);
                break;
            case "animal":
                CinematicDirector.playEventCinematic("animal", player, diff);
                break;

            // --- EVENTOS ESPECIALES / ADMIN ABUSE ---
            case "coliseum":
            case "aura_battle":
                SpecialEventManager.scareUltimateAuraColiseum(player);
                break;
            case "admin_abuse":
                SpecialEventManager.scareAdminColiseum(player); // Versión Arena + Muerte
                break;

            // --- EVENTOS DE ENTORNO (SIN CINEMÁTICA) ---
            case "meteor":
                // Lógica simple de meteoritos (puedes usar la de antes)
                player.sendMessage(Text.literal("¡LLUVIA DE METEORITOS!").formatted(Formatting.GOLD), true);
                break;
                
            default:
                player.sendMessage(Text.literal("Evento desconocido: " + type).formatted(Formatting.GRAY), false);
        }
    }

    private int parseInt(Object obj, int def) {
        if (obj instanceof Number) return ((Number) obj).intValue();
        if (obj instanceof String) {
            try { return Integer.parseInt((String) obj); } catch (Exception e) {}
        }
        return def;
    }
}