package com.ldgd2.masterbridge.http;

import com.ldgd2.masterbridge.MasterBridge;
import io.javalin.Javalin;
import net.minecraft.server.MinecraftServer;
import java.util.Collections;
import java.util.Map;

public class Routes {

    private final MinecraftServer serverInstance;

    public Routes(MinecraftServer serverInstance) {
        this.serverInstance = serverInstance;
    }

    public void setupEndpoints(Javalin app) {
        app.get("/api/server-status", ctx -> {
            if (serverInstance != null) {
                Map<String, Object> status = Map.of(
                    "online_players", serverInstance.getCurrentPlayerCount(),
                    "max_players", serverInstance.getMaxPlayerCount(),
                    "motd", serverInstance.getServerMotd(),
                    "version", serverInstance.getVersion(),
                    "mspt", serverInstance.getAverageTickTime()
                );
                ctx.json(status);
            } else {
                ctx.status(500).json(Collections.singletonMap("error", "El servidor no está disponible"));
            }
        });

        app.get("/api/online-players", ctx -> {
            if (serverInstance != null) {
                ctx.json(MasterBridge.onlinePlayers.values().stream().map(player -> Map.of(
                    "name", player.getName().getString(),
                    "uuid", player.getUuidAsString(),
                    "ping", MasterBridge.obtenerPing(player),
                    "health", player.getHealth(),
                    "food", player.getHungerManager().getFoodLevel(),
                    "level", player.experienceLevel,
                    "dimension", player.getWorld().getRegistryKey().getValue().toString(),
                    "pos", player.getBlockPos().toShortString()
                )).toList());
            } else {
                ctx.status(500).json(Collections.singletonMap("error", "El servidor no está disponible"));
            }
        });

        app.get("/api/chat-log", ctx -> {
            ctx.json(MasterBridge.chatLog);
        });

        app.post("/api/send-message", ctx -> {
            Map<String, String> body = ctx.bodyAsClass(Map.class);
            String message = body.get("text");

            if (message != null && !message.isEmpty() && serverInstance != null) {
                serverInstance.execute(() -> {
                    MasterBridge.broadcastMessage("<Admin> " + message);
                });
                ctx.json(Collections.singletonMap("status", "Mensaje enviado"));
            } else {
                ctx.status(400).json(Collections.singletonMap("error", "Falta el campo 'text' o el servidor no está disponible"));
            }
        });
    }
}