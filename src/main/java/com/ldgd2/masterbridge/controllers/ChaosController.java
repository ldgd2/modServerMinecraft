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

    @SuppressWarnings("unchecked")
    public void handleMinigame(Context ctx) {
        Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);
        
        String game = (String) body.get("game");
        Object playersObj = body.get("players");
        List<String> playerNames = new ArrayList<>();
        
        if (playersObj instanceof List) {
            playerNames = (List<String>) playersObj;
        } else if (playersObj instanceof String) {
            // Support comma separated
            Collections.addAll(playerNames, ((String) playersObj).split(","));
        } else {
             // Default to all? Or error? Let's error for safety in minigames
             ctx.status(400).json(Collections.singletonMap("error", "Se requiere lista de jugadores"));
             return;
        }
        
        // Create effective final copy for lambda
        final List<String> finalPlayerNames = new ArrayList<>(playerNames);
        
        serverInstance.execute(() -> {
            List<ServerPlayerEntity> participants = new ArrayList<>();
            for(String identifier : finalPlayerNames) {
                ServerPlayerEntity p = null;
                // 1. Try UUID
                try {
                    java.util.UUID id = java.util.UUID.fromString(identifier.trim());
                    p = serverInstance.getPlayerManager().getPlayer(id);
                } catch (IllegalArgumentException ignored) {
                    // Not a UUID, try name
                }
                
                // 2. Try Name if not found by UUID
                if (p == null) {
                    p = serverInstance.getPlayerManager().getPlayer(identifier.trim());
                }
                
                if (p != null) participants.add(p);
            }
            
            if (participants.isEmpty()) {
                 // ctx is separate thread, can't reply here easily without async waiter, 
                 // but we can just log or ignore.
                 return; 
            }
            
            ServerPlayerEntity host = participants.get(0); // First player is host/anchor
            
            switch(game.toLowerCase()) {
                case "rising_lava":
                case "lava":
                    com.ldgd2.masterbridge.events.RisingLavaManager.startEvent(host, participants);
                    break;
                case "musical_minecarts":
                case "minecarts":
                     com.ldgd2.masterbridge.events.MusicalMinecartsManager.startEvent(host, participants);
                     break;
                case "block_party":
                case "blockparty":
                     com.ldgd2.masterbridge.events.BlockPartyManager.startEvent(host, participants);
                     break;
                case "tnt_run":
                case "tntrun":
                     com.ldgd2.masterbridge.events.TNTRunManager.startEvent(host, participants);
                     break;
                case "bridge_wars":
                case "bridgewars":
                     com.ldgd2.masterbridge.events.BridgeWarsManager.startEvent(host, participants);
                     break;
                case "red_light":
                case "redlight":
                     com.ldgd2.masterbridge.events.RedLightGreenLightManager.startEvent(host, participants);
                     break;
                case "dragon_escape":
                case "dragonescape":
                     com.ldgd2.masterbridge.events.DragonEscapeManager.startEvent(host, participants);
                     break;
                case "simon_says":
                case "simon":
                     com.ldgd2.masterbridge.events.SimonSaysManager.startEvent(host, participants);
                     break;
                case "minefield":
                     com.ldgd2.masterbridge.events.MinefieldManager.startEvent(host, participants);
                     break;
                default:
                    // Maybe it's a cinematic event being passed as game?
                    // Allow cinematic events too via this endpoint for group targeting
                    // Dispatch to Cinematic Director if simple event
                    com.ldgd2.masterbridge.controllers.CinematicDirector.playEventCinematic(game, host, 5, 5, false, finalPlayerNames);
                    break;
            }
        });
        
        ctx.json(Collections.singletonMap("status", "Minijuego iniciado (si jugadores válidos found)"));
    }
}