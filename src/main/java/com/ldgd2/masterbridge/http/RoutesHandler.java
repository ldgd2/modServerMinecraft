package com.ldgd2.masterbridge.http;

import com.ldgd2.masterbridge.MasterBridge;
import com.ldgd2.masterbridge.controllers.CinematicDirector;
import com.ldgd2.masterbridge.controllers.ParanoiaSystem;
import com.ldgd2.masterbridge.events.SpecialEventManager;
import io.javalin.Javalin;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.Collections;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;

public class RoutesHandler {

    private final MinecraftServer serverInstance;

    public RoutesHandler(MinecraftServer serverInstance) {
        this.serverInstance = serverInstance;
    }

    @SuppressWarnings("unchecked")
    public void setupRoutes(Javalin app) {
        // --- CHAT & MESSAGING ---
        app.post("/api/send", ctx -> {
            Map<String, String> body = (Map<String, String>) ctx.bodyAsClass(Map.class);
            String text = body.get("text");
            String senderName = body.getOrDefault("sender", "Admin");

            if (text != null && !text.isEmpty()) {
                serverInstance.execute(() -> {
                    Text formattedMessage;
                    if (senderName.equals("Admin")) {
                        formattedMessage = Text.literal("<Admin> " + text).formatted(Formatting.YELLOW);
                        serverInstance.getPlayerManager().broadcast(formattedMessage, false);
                    } else {
                        formattedMessage = Text.literal("<" + senderName + "> " + text);
                        serverInstance.getPlayerManager().broadcast(formattedMessage, true);
                    }
                    
                    // Log to MasterBridge main log
                    Map<String, String> logEntry = new HashMap<>();
                    logEntry.put("user", senderName);
                    logEntry.put("text", text);
                    logEntry.put("time", String.valueOf(System.currentTimeMillis()));
                    MasterBridge.chatLog.add(logEntry);
                });
                ctx.json(Collections.singletonMap("status", "ok"));
            } else {
                ctx.status(400).json(Collections.singletonMap("error", "Faltan datos o servidor no listo"));
            }
        });

        // --- MODERATION ---
        app.post("/api/kick", ctx -> {
            Map<String, String> body = (Map<String, String>) ctx.bodyAsClass(Map.class);
            String name = body.get("name");
            String reason = body.getOrDefault("reason", "Kicked by operator");
            
            if (name != null) {
                serverInstance.execute(() -> {
                    ServerPlayerEntity p = serverInstance.getPlayerManager().getPlayer(name);
                    if (p != null) p.networkHandler.disconnect(Text.literal(reason));
                });
                ctx.json(Collections.singletonMap("status", "ok"));
            }
        });

        app.post("/api/ban", ctx -> {
            Map<String, String> body = (Map<String, String>) ctx.bodyAsClass(Map.class);
            String playerName = body.get("name");
            String reason = body.getOrDefault("reason", "No especificado");

            if (playerName != null) {
                serverInstance.execute(() -> {
                    var profile = serverInstance.getUserCache().findByName(playerName).orElse(null);
                    if (profile != null) {
                        net.minecraft.server.BannedPlayerEntry entry = new net.minecraft.server.BannedPlayerEntry(profile, new java.util.Date(), "MasterBridge", null, reason);
                        serverInstance.getPlayerManager().getUserBanList().add(entry);
                        ServerPlayerEntity p = serverInstance.getPlayerManager().getPlayer(playerName);
                        if (p != null) p.networkHandler.disconnect(Text.literal("Banned: " + reason));
                    }
                });
                ctx.json(Collections.singletonMap("status", "ok"));
            } else {
                ctx.status(400).json(Collections.singletonMap("error", "Faltan campos"));
            }
        });

        app.post("/api/unban", ctx -> {
            Map<String, String> body = (Map<String, String>) ctx.bodyAsClass(Map.class);
            String playerName = body.get("name");

            if (playerName != null) {
                serverInstance.execute(() -> {
                    var profile = serverInstance.getUserCache().findByName(playerName).orElse(null);
                    if (profile != null) {
                        serverInstance.getPlayerManager().getUserBanList().remove(profile);
                    }
                });
                ctx.json(Collections.singletonMap("status", "ok"));
            } else {
                ctx.status(400).json(Collections.singletonMap("error", "Faltan campos"));
            }
        });

        // --- CHAOS & EVENTS (Unified) ---
        app.post("/api/events", ctx -> {
            new com.ldgd2.masterbridge.controllers.ChaosController(serverInstance).handleEvent(ctx);
        });

        app.post("/api/cinematics", ctx -> {
            Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);
            String type = (String) body.get("type");
            String target = (String) body.getOrDefault("target", "all");
            int difficulty = Integer.parseInt(String.valueOf(body.getOrDefault("difficulty", "1")));
            
            serverInstance.execute(() -> {
                ServerPlayerEntity p = serverInstance.getPlayerManager().getPlayer(target);
                if (p != null) {
                    CinematicDirector.playEventCinematic(type, p, difficulty);
                    ctx.json(Collections.singletonMap("status", "Cinemática activada"));
                }
             });
        });

        app.post("/api/paranoia", ctx -> {
             Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);
             String target = (String) body.get("target");
             int duration = Integer.parseInt(String.valueOf(body.getOrDefault("duration", "60")));
             
             serverInstance.execute(() -> {
                ServerPlayerEntity p = serverInstance.getPlayerManager().getPlayer(target);
                if (p != null) {
                    ParanoiaSystem.start(p, duration);
                    ctx.json(Collections.singletonMap("status", "Paranoia activada"));
                }
             });
        });
        
        app.post("/api/special-events", ctx -> {
            Map<String, String> body = (Map<String, String>) ctx.bodyAsClass(Map.class);
            String eventType = body.get("type");
            String targetName = body.get("target");

            if (eventType == null || targetName == null) {
                ctx.status(400).json(Collections.singletonMap("error", "Error: Faltan campos"));
                return;
            }

            serverInstance.execute(() -> {
                ServerPlayerEntity target = MasterBridge.onlinePlayers.values().stream()
                    .filter(player -> player.getName().getString().equalsIgnoreCase(targetName))
                    .findFirst()
                    .orElse(null);

                if (target != null) {
                    if ("admin_coliseum".equalsIgnoreCase(eventType)) {
                        SpecialEventManager.scareAdminColiseum(target);
                        ctx.json(Collections.singletonMap("status", "Evento activado"));
                    } else {
                         ctx.status(400).json(Collections.singletonMap("error", "Evento desconocido"));
                    }
                }
            });
        });

        // --- MINIGAME CONTROL ---
        app.post("/api/minigame/start", ctx -> {
            new com.ldgd2.masterbridge.controllers.ChaosController(serverInstance).handleMinigame(ctx);
        });

        // --- SERVER STATE ---
        app.get("/api/active-events", ctx -> {
            Map<String, Object> response = new java.util.HashMap<>();
            
            // Wave events
            Map<String, Object> waveEvents = new java.util.HashMap<>();
            com.ldgd2.masterbridge.events.WaveManager.getActiveEvents().forEach((playerUuid, eventData) -> {
                waveEvents.put(playerUuid, Map.of(
                    "type", eventData.getOrDefault("type", "unknown"),
                    "wave", eventData.getOrDefault("wave", 0),
                    "difficulty", eventData.getOrDefault("difficulty", 1),
                    "max_waves", eventData.getOrDefault("max_waves", 5)
                ));
            });
            response.put("wave_events", waveEvents);
            
            // Cinematic states
            Map<String, Object> cinematics = new java.util.HashMap<>();
            com.ldgd2.masterbridge.controllers.CinematicDirector.getActiveCinematics().forEach((playerUuid, isActive) -> {
                cinematics.put(playerUuid, isActive);
            });
            response.put("cinematics", cinematics);
            
            // Special events (admin abuse, etc)
            response.put("special_event_active", com.ldgd2.masterbridge.events.SpecialEventManager.isEventActive());
            
            ctx.json(response);
        });

        app.get("/api/full-state", ctx -> {
            Map<String, Object> response = new java.util.HashMap<>();
            response.put("online_count", serverInstance.getCurrentPlayerCount());
            response.put("max_players", serverInstance.getMaxPlayerCount());
            // response.put("tps", serverInstance.getTickManager().getTickRate()); // Commented out to ensure compatibility if method missing
            
            java.util.List<String> names = new java.util.ArrayList<>();
            serverInstance.getPlayerManager().getPlayerList().forEach(p -> names.add(p.getName().getString()));
            response.put("players", names);
            
            ctx.json(response);
        });
        
        // --- NEW CINEMATIC CAMERA SYSTEM ---
        app.post("/api/cinematic/start", ctx -> {
            Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);
            String pathName = (String) body.get("pathName");
            List<String> targetNames = (List<String>) body.getOrDefault("targets", List.of());
            
            if (pathName == null || targetNames.isEmpty()) {
                ctx.status(400).json(Map.of("error", "Missing pathName or targets"));
                return;
            }
            
            Map<String, String> results = new HashMap<>();
            
            serverInstance.execute(() -> {
                for (String playerName : targetNames) {
                    ServerPlayerEntity player = serverInstance.getPlayerManager().getPlayer(playerName);
                    if (player != null) {
                        // Get or create path based on player position
                        com.ldgd2.masterbridge.cinematic.CinematicPath path = 
                            com.ldgd2.masterbridge.cinematic.CinematicPresets.getPath(pathName, player.getPos());
                        
                        if (path != null) {
                            com.ldgd2.masterbridge.cinematic.CinematicController.getInstance()
                                .startCinematic(player, path);
                            results.put(playerName, "started");
                        } else {
                            results.put(playerName, "path_not_found");
                        }
                    } else {
                        results.put(playerName, "player_not_found");
                    }
                }
            });
            
            ctx.json(Map.of("status", "success", "results", results));
        });
        
        app.post("/api/cinematic/stop", ctx -> {
            Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);
            String targetName = (String) body.get("target");
            
            if (targetName == null) {
                ctx.status(400).json(Map.of("error", "Missing target"));
                return;
            }
            
            serverInstance.execute(() -> {
                ServerPlayerEntity player = serverInstance.getPlayerManager().getPlayer(targetName);
                if (player != null) {
                    com.ldgd2.masterbridge.cinematic.CinematicController.getInstance()
                        .stopCinematic(player);
                }
            });
            
            ctx.json(Map.of("status", "stopped", "target", targetName));
        });
        
        app.get("/api/cinematic/paths", ctx -> {
            List<String> paths = com.ldgd2.masterbridge.cinematic.CinematicPresets.getAllPathNames();
            ctx.json(Map.of("paths", paths));
        });
        
        app.get("/api/cinematic/active", ctx -> {
            Map<String, Object> active = new HashMap<>();
            
            var cinematics = com.ldgd2.masterbridge.cinematic.CinematicController.getInstance()
                .getActiveCinematics();
            
            cinematics.forEach((uuid, cinematic) -> {
                ServerPlayerEntity player = serverInstance.getPlayerManager().getPlayer(uuid);
                if (player != null) {
                    active.put(player.getName().getString(), Map.of(
                        "path", cinematic.getPath().name(),
                        "hasClientMod", cinematic.hasClientMod(),
                        "duration", cinematic.getPath().getTotalDurationSeconds()
                    ));
                }
            });
            
            ctx.json(Map.of("active_cinematics", active, "count", active.size()));
        });
        
        app.post("/api/cinematic/trigger-drama", ctx -> {
            Map<String, Object> body = (Map<String, Object>) ctx.bodyAsClass(Map.class);
            String effect = (String) body.get("effect");
            String targetName = (String) body.get("target");
            float intensity = Float.parseFloat(String.valueOf(body.getOrDefault("intensity", "1.0")));
            
            if (effect == null || targetName == null) {
                ctx.status(400).json(Map.of("error", "Missing effect or target"));
                return;
            }
            
            serverInstance.execute(() -> {
                ServerPlayerEntity player = serverInstance.getPlayerManager().getPlayer(targetName);
                if (player != null) {
                    boolean hasClientMod = com.ldgd2.masterbridge.cinematic.CinematicController
                        .getInstance().hasClientMod(player.getUuid());
                    
                    switch (effect.toLowerCase()) {
                        case "lightning" -> {
                            new com.ldgd2.masterbridge.cinematic.effects.LightningTrigger(
                                new net.minecraft.util.math.Vec3d(0, 0, 3)
                            ).execute(serverInstance, player, hasClientMod);
                        }
                        case "slowmo" -> {
                            com.ldgd2.masterbridge.cinematic.effects.SlowMotionTrigger
                                .halfSpeed((int)(intensity * 3))
                                .execute(serverInstance, player, hasClientMod);
                        }
                        case "bodycam" -> {
                            new com.ldgd2.masterbridge.cinematic.effects.BodycamShakeTrigger(
                                intensity, 60
                            ).execute(serverInstance, player, hasClientMod);
                        }
                        default -> {
                            ctx.status(400).json(Map.of("error", "Unknown effect: " + effect));
                            return;
                        }
                    }
                }
            });
            
            ctx.json(Map.of("status", "triggered", "effect", effect, "target", targetName));
        });
    }
}