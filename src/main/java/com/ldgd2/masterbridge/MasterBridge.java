package com.ldgd2.masterbridge;

import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.NotNull;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.ldgd2.masterbridge.controllers.ChaosController;
import com.ldgd2.masterbridge.systems.MarketManager;

import io.javalin.Javalin;
import io.javalin.json.JsonMapper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public class MasterBridge implements ModInitializer {
    
    public static MinecraftServer serverInstance;
    public static final List<Map<String, String>> chatLog = Collections.synchronizedList(new ArrayList<>());
    public static final Map<String, ServerPlayerEntity> onlinePlayers = new ConcurrentHashMap<>();
    
    private static final Gson gson = new GsonBuilder().create();
    
    public static void broadcastMessage(String message) {
        if (serverInstance != null) {
            serverInstance.getPlayerManager().broadcast(Text.literal(message), false);
        }
    }
    
    // Controlador de Caos (Asegúrate de tener la clase ChaosController creada)
    private ChaosController chaosController;

    @Override
    public void onInitialize() {
        // Cargar configuración
        // BridgeConfig.load();

        // ESPERAR A QUE EL SERVIDOR ESTÉ LISTO ANTES DE INICIAR NADA
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            serverInstance = server;
            
            // Inicializar Sistemas
            commandSystem = new com.ldgd2.masterbridge.commands.CommandSystem(server);
            chaosController = new ChaosController(server);
            
            // Inicializar Resource Pack (Puerto 8081)
            com.ldgd2.masterbridge.utils.ResourcePackManager.init(8081);

            // Registrar Networking
            com.ldgd2.masterbridge.network.NetworkRegistry.register();
            
            // Inicializar Director de Cinematícas (Tick System)
            com.ldgd2.masterbridge.controllers.CinematicDirector.init(server);
            
            // Inicializar Sistema de Teletransporte de Eventos
            com.ldgd2.masterbridge.events.EventTeleportManager.init(server);
            
            // Inicializar Sistema de Sala de Recompensas
            com.ldgd2.masterbridge.events.LootRoomManager.init();
            
            // Inicializar NEW Cinematic Controller (Camera System)
            com.ldgd2.masterbridge.cinematic.CinematicController.init(server);
            
            // Inicializar Sistema de Mercado
            MarketManager.init(server);
            
            // Inicializar Sistema de Instancias de Eventos (Multi-Instance Support)
            // EventInstanceManager no necesita init(), es estático
            System.out.println("[MasterBridge] EventInstanceManager initialized (multi-instance support)");
            
            // Initialize Game Modes
            com.ldgd2.masterbridge.events.SpleefManager.init();
            com.ldgd2.masterbridge.events.OneInTheChamberManager.init();
            com.ldgd2.masterbridge.events.TNTRunManager.init();
            com.ldgd2.masterbridge.events.BlockPartyManager.init();
            com.ldgd2.masterbridge.events.SumoManager.init();
            com.ldgd2.masterbridge.events.RisingLavaManager.init();
            com.ldgd2.masterbridge.events.GlassBridgeManager.init();
            
            com.ldgd2.masterbridge.events.TNTTagManager.init();
            com.ldgd2.masterbridge.events.KOTHManager.init();
            com.ldgd2.masterbridge.events.SpleggManager.init();
            com.ldgd2.masterbridge.events.AvalancheManager.init();
            com.ldgd2.masterbridge.events.MusicalMinecartsManager.init();

            // Iniciar Servidor Web
            Thread webThread = new Thread(() -> {
                Javalin app = Javalin.create(config -> {
                    config.bundledPlugins.enableCors(cors -> cors.addRule(it -> it.anyHost()));
                    config.jsonMapper(new JsonMapper() {
                        @NotNull
                        @Override
                        public String toJsonString(@NotNull Object obj, @NotNull Type type) {
                            return gson.toJson(obj, type);
                        }
                        @NotNull
                        @Override
                        public <T> T fromJsonString(@NotNull String json, @NotNull Type targetType) {
                            return gson.fromJson(json, targetType);
                        }
                    });
                }).start(8081);

                // Endpoint para el Resource Pack
                app.get("/pack.zip", ctx -> {
                     java.io.File pack = com.ldgd2.masterbridge.utils.ResourcePackManager.getPackFile();
                     System.out.println("[MasterBridge-Web] Solicitud de pack.zip recibida. Buscando en: " + pack.getAbsolutePath());
                     
                     if (pack.exists()) {
                         System.out.println("[MasterBridge-Web] Archivo encontrado, enviando...");
                         ctx.result(new java.io.FileInputStream(pack));
                         ctx.contentType("application/zip");
                     } else {
                         System.out.println("[MasterBridge-Web] ERROR: Archivo no encontrado.");
                         ctx.status(404);
                     }
                });

                setupRoutes(app);
            });
            webThread.setName("MasterBridge-Web");
            webThread.start();
        });
        
        // Limpiamos al detener
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (commandSystem != null) commandSystem.shutdown();
            if (com.ldgd2.masterbridge.cinematic.CinematicController.getInstance() != null) {
                com.ldgd2.masterbridge.cinematic.CinematicController.getInstance().shutdown();
            }
            // Shutdown EventInstanceManager (cleanup all instances and thread pools)
            com.ldgd2.masterbridge.events.EventInstanceManager.shutdown();
        });

        registerEvents();
        
        // Register server tick event for cinematic updates and event instance cleanup
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (com.ldgd2.masterbridge.cinematic.CinematicController.getInstance() != null) {
                com.ldgd2.masterbridge.cinematic.CinematicController.getInstance().tick();
            }
            // Auto-cleanup de instancias abandonadas
            com.ldgd2.masterbridge.events.EventInstanceManager.tick(server);
            
            // OGG Music System - handle playlist auto-advance
            if (com.ldgd2.masterbridge.music.OggMusicSystem.getInstance() != null) {
                com.ldgd2.masterbridge.music.OggMusicSystem.getInstance().tick();
            }
        });
    }

    private com.ldgd2.masterbridge.commands.CommandSystem commandSystem;

    private void registerEvents() {
        // 1. CHAT - Unificado
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            String content = message.getContent().getString();
            
            // Delegate to CommandSystem
            if (content.startsWith("$")) {
                if (commandSystem != null && commandSystem.handleCommand(sender, content)) {
                    return; 
                }
            }

            Map<String, Object> data = new HashMap<>();
            data.put("uuid", sender.getUuidAsString());
            data.put("name", sender.getName().getString());
            data.put("content", content);

            Map<String, String> logEntry = new HashMap<>();
            logEntry.put("user", sender.getName().getString());
            logEntry.put("text", content);
            logEntry.put("time", String.valueOf(System.currentTimeMillis()));

            chatLog.add(logEntry);
            if (chatLog.size() > 100) chatLog.remove(0);
        });

        // 2. JOIN
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (serverInstance == null) serverInstance = server;
            
            ServerPlayerEntity player = handler.getPlayer();
            onlinePlayers.put(player.getUuidAsString(), player);
            
            // Manejar eventos de teletransporte (restauración o reingreso)
            com.ldgd2.masterbridge.events.EventTeleportManager.getInstance().handlePlayerJoin(player);
            
            // Enviar Resource Pack automáticamente
            // com.ldgd2.masterbridge.utils.ResourcePackManager.sendPack(player);

            Map<String, Object> data = new HashMap<>();
            data.put("uuid", player.getUuidAsString());
            data.put("name", player.getName().getString());
        });

        // 3. LEAVE
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            if (player != null) {
                onlinePlayers.remove(player.getUuidAsString());
            }
        });

        // 4. DEATH
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) {
                Map<String, Object> data = new HashMap<>();
                data.put("uuid", player.getUuidAsString());
                data.put("name", player.getName().getString());
                data.put("reason", source.getDeathMessage(player).getString());
                
                // WebhookClient.sendEvent("player_death", data);
            }
        });
    }

    private void setupRoutes(Javalin app) {
        // Setup main routes (chat, moderation, events)
        new com.ldgd2.masterbridge.http.RoutesHandler(serverInstance).setupRoutes(app);
        
        // Setup additional routes (server status, player info, chat log)
        new com.ldgd2.masterbridge.http.Routes(serverInstance).setupEndpoints(app);
    }

    // ==========================================================
    // MÉTODOS AUXILIARES (Movidos fuera de setupRoutes)
    // ==========================================================



    public static int obtenerPing(ServerPlayerEntity player) {
        try {
            // Access latency via field reflection since getter might be missing/protected
            Field latencyField = net.minecraft.server.network.ServerCommonNetworkHandler.class.getDeclaredField("latency");
            latencyField.setAccessible(true);
            return latencyField.getInt(player.networkHandler);
        } catch (Exception e) {
            return -1;
        }
    }
}