package com.ldgd2.masterbridge.commands;

import com.ldgd2.masterbridge.controllers.CinematicDirector;
import com.ldgd2.masterbridge.controllers.ParanoiaSystem;
import com.ldgd2.masterbridge.utils.Spawner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

public class CommandSystem {

    private final MinecraftServer server;
    private final Map<String, BiConsumer<ServerPlayerEntity, String[]>> commandRegistry = new HashMap<>();
    private volatile boolean stopRequested = false;
    
    // Pool de un solo hilo para gestionar los tiempos (delays) sin congelar el servidor
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MasterBridge-Cmd-Worker");
        t.setDaemon(true);
        return t;
    });

    public CommandSystem(MinecraftServer server) {
        this.server = server;
        registerDefaultCommands();
        registerNewCommands();
    }

    public boolean handleCommand(ServerPlayerEntity player, String message) {
        if (!message.startsWith("$")) return false;

        String content = message.substring(1);
        String[] rawParts = content.split(" ");
        String commandName = rawParts[0].toLowerCase();
        
        String[] args = rawParts.length > 1 
            ? Arrays.copyOfRange(rawParts, 1, rawParts.length) 
            : new String[0];

        BiConsumer<ServerPlayerEntity, String[]> handler = commandRegistry.get(commandName);
        if (handler != null) {
            try {
                handler.accept(player, args);
            } catch (Exception e) {
                player.sendMessage(Text.literal("Error: " + e.getMessage()).formatted(Formatting.RED), false);
                e.printStackTrace();
            }
        } else {
            player.sendMessage(Text.literal("Comando desconocido: " + commandName).formatted(Formatting.RED), false);
        }
        return true;
    }

    public void shutdown() {
        scheduler.shutdown();
    }

    private void registerDefaultCommands() {
        commandRegistry.put("help", (p, args) -> {
            p.sendMessage(Text.literal("--- Comandos MasterBridge ---").formatted(Formatting.GOLD), false);
            commandRegistry.keySet().forEach(cmd -> 
                p.sendMessage(Text.literal("$" + cmd).formatted(Formatting.YELLOW), false)
            );
        });

        commandRegistry.put("ping", (p, args) -> 
            p.sendMessage(Text.literal("Pong! TCS: " + server.getTickManager().getTickRate()).formatted(Formatting.AQUA), false)
        );
        
        commandRegistry.put("adminabuse", this::handleAdminAbuse);
        commandRegistry.put("events", this::handleEventCommand);
        commandRegistry.put("stop", this::handleStop);
        commandRegistry.put("debug", this::handleDebug);
    }

    private void handleDebug(ServerPlayerEntity player, String[] args) {
        boolean hasMod = com.ldgd2.masterbridge.network.ClientTracker.hasMod(player);
        if (hasMod) {
            player.sendMessage(Text.literal("✓ Client connected & verified.").formatted(Formatting.GREEN), false);
        } else {
            player.sendMessage(Text.literal("✗ Client NOT detected. (Is mod installed?)").formatted(Formatting.RED), false);
            player.sendMessage(Text.literal("⚠ Animations will NOT work.").formatted(Formatting.YELLOW), false);
        }
    }

    private void handleStop(ServerPlayerEntity player, String[] args) {
        // stopRequested = true; // Legacy, no longer needed if we remove the scheduler
        
        String eventName = args.length > 0 ? args[0] : null;
        
        String activeCinematic = CinematicDirector.getCurrentCinematicName();
        String activeWave = com.ldgd2.masterbridge.events.WaveManager.getCurrentEventType();
        
        if (eventName != null) {
            // Check if matches currently running
            boolean matchCinematic = !activeCinematic.isEmpty() && activeCinematic.equalsIgnoreCase(eventName);
            boolean matchWave = !activeWave.isEmpty() && activeWave.equalsIgnoreCase(eventName);
            
            if (!matchCinematic && !matchWave) {
                 player.sendMessage(Text.literal("El evento '" + eventName + "' no está activo.").formatted(Formatting.RED), false);
                 return;
            }
        }
        
        CinematicDirector.stopCurrentEvent(player);
    }

    private void handleAdminAbuse(ServerPlayerEntity admin, String[] args) {
        if (args.length < 2) {
            admin.sendMessage(Text.literal("Uso: $adminAbuse <participantes> <luchadores> [modo/pvp] (Usa comas para listas)").formatted(Formatting.RED), false);
            return;
        }
        
        // 1. Parsear Listas
        String participantsStr = args[0];
        String fightersStr = args[1];
        String mode = args.length > 2 ? args[2] : "5"; // Default 5 waves

        java.util.List<ServerPlayerEntity> participants = parsePlayerList(admin.getServer(), participantsStr);
        java.util.List<ServerPlayerEntity> fighters = parsePlayerList(admin.getServer(), fightersStr);

        if (participants.isEmpty() || fighters.isEmpty()) {
            admin.sendMessage(Text.literal("Error: No se encontraron jugadores.").formatted(Formatting.RED), false);
            return;
        }

        // 2. Iniciar Evento
        com.ldgd2.masterbridge.events.SpecialEventManager.startAdminAbuseEvent(admin, participants, fighters, mode);
    }

    private java.util.List<ServerPlayerEntity> parsePlayerList(MinecraftServer server, String arg) {
        java.util.List<ServerPlayerEntity> list = new java.util.ArrayList<>();
        if ("all".equalsIgnoreCase(arg)) {
            list.addAll(server.getPlayerManager().getPlayerList());
            return list;
        }

        // Soportar formato "@jairo,@ldgd2" o "jairo,ldgd2"
        String cleaned = arg.replace("@", "").replace("{", "").replace("}", "").replace("[", "").replace("]", "");
        String[] names = cleaned.split(",");
        
        for (String name : names) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(name.trim());
            if (p != null) list.add(p);
        }
        return list;
    }

    private void handleEventCommand(ServerPlayerEntity player, String[] args) {
        if (args.length < 4) {
            player.sendMessage(Text.literal("Uso: $events <nombre> <mobs> <dif> <oleadas> [troll]").formatted(Formatting.RED), false);
            return;
        }

        try {
            String eventName = args[0];
            String mobType = args[1];
            int difficulty = Integer.parseInt(args[2]);
            int waves = Integer.parseInt(args[3]);
            boolean troll = args.length > 4 && "troll".equalsIgnoreCase(args[4]);
            
            // stopRequested = false;
            // startEventSequence(player, eventName, mobType, difficulty, waves, troll);
            
            // Use WaveManager Logic via CinematicDirector (or direct if no cinematic)
            // If the user wants a cinematic, they use specific commands like $invasion. 
            // $events is likely a generic wave starter without cinematic? 
            // The user says "las oleadas parecen que se controlan por tiempo... te dije que los enemigos que se spawnean tienen que matarse".
            // So we MUST use WaveManager.
            
            server.execute(() -> {
                 com.ldgd2.masterbridge.events.WaveManager.startEvent(player, eventName, 1, waves, difficulty);
            });
            
        } catch (NumberFormatException e) {
            player.sendMessage(Text.literal("Error: Dificultad y oleadas deben ser números.").formatted(Formatting.RED), false);
        }
    }

    private void registerNewCommands() {
        commandRegistry.put("invasion", (p, args) -> handleUniqueEvent(p, args, "invasion"));
        // Alias support if needed, but map keys are unique
        commandRegistry.put("apocalipsis", (p, args) -> handleUniqueEvent(p, args, "apocalypse"));
        commandRegistry.put("apocalypse", (p, args) -> handleUniqueEvent(p, args, "apocalypse"));
        
        commandRegistry.put("animalessalvajes", (p, args) -> handleUniqueEvent(p, args, "wildanimals"));
        commandRegistry.put("wildanimals", (p, args) -> handleUniqueEvent(p, args, "wildanimals"));
        
        // New Events
        commandRegistry.put("meteor", (p, args) -> handleUniqueEvent(p, args, "meteor"));
        commandRegistry.put("darkness", (p, args) -> handleUniqueEvent(p, args, "darkness"));
        
        // Troll Events
        commandRegistry.put("chicken", (p, args) -> handleUniqueEvent(p, args, "chicken"));
        commandRegistry.put("anvil", (p, args) -> handleUniqueEvent(p, args, "anvil"));
        
        // Event Teleport System Commands
        commandRegistry.put("eventstart", this::handleEventStart);
        commandRegistry.put("eventend", this::handleEventEnd);
        commandRegistry.put("eventstatus", this::handleEventStatus);
        commandRegistry.put("eventclear", this::handleEventClear);
    }

    private void handleUniqueEvent(ServerPlayerEntity player, String[] args, String type) {
        // Args: [waves] (optional, default random 1-15)
        int waves = (int) (Math.random() * 15) + 1;
        if (args.length > 0) {
            try {
                waves = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                player.sendMessage(Text.literal("Error: El número de oleadas debe ser un entero.").formatted(Formatting.RED), false);
                return;
            }
        }
        
        // Difficulty default 5 for now, maybe scale?
        int difficulty = 5; 

        // Start Cinematic which will trigger WaveManager
        CinematicDirector.playEventCinematic(type, player, difficulty, waves);
    }


    // Removed legacy recursion methods startEventSequence and scheduleRecursiveWave
    // All events now use WaveManager which handles kills correctly.

    // ==================== EVENT TELEPORT COMMAND HANDLERS ====================
    
    /**
     * Comando: $eventstart <tipo> <x> <y> <z> [args...]
     * 
     * Tipos:
     * - all: Todos los jugadores
     * - manual <player1,player2,...>: Lista manual
     * - level <min>: Nivel mínimo
     * 
     * Ejemplos:
     * $eventstart all 0 100 0
     * $eventstart manual player1,player2 0 100 0
     * $eventstart level 10 0 100 0
     */
    private void handleEventStart(ServerPlayerEntity player, String[] args) {
        if (args.length < 4) {
            player.sendMessage(
                Text.literal("Uso: $eventstart <tipo> <x> <y> <z> [args]")
                    .formatted(Formatting.RED), 
                false
            );
            player.sendMessage(
                Text.literal("Tipos: all, manual <players>, level <min>")
                    .formatted(Formatting.YELLOW), 
                false
            );
            return;
        }
        
        String type = args[0].toLowerCase();
        
        try {
            // Parsear coordenadas
            double x = Double.parseDouble(args[1]);
            double y = Double.parseDouble(args[2]);
            double z = Double.parseDouble(args[3]);
            
            net.minecraft.util.math.Vec3d location = new net.minecraft.util.math.Vec3d(x, y, z);
            net.minecraft.registry.RegistryKey<net.minecraft.world.World> world = 
                net.minecraft.world.World.OVERWORLD; // Por defecto Overworld
            
            // Determinar criterio de selección
            com.ldgd2.masterbridge.events.SelectionCriteria criteria;
            
            switch (type) {
                case "all":
                    criteria = new com.ldgd2.masterbridge.events.criteria.AllPlayersCriteria();
                    break;
                    
                case "manual":
                    if (args.length < 5) {
                        player.sendMessage(
                            Text.literal("Error: Especifica nombres de jugadores separados por comas.")
                                .formatted(Formatting.RED), 
                            false
                        );
                        return;
                    }
                    
                    String playersStr = args[4];
                    String[] playerNames = playersStr.split(",");
                    Set<String> nameSet = new HashSet<>(Arrays.asList(playerNames));
                    
                    criteria = new com.ldgd2.masterbridge.events.criteria.ManualSelectionCriteria(nameSet);
                    break;
                    
                case "level":
                    if (args.length < 5) {
                        player.sendMessage(
                            Text.literal("Error: Especifica el nivel mínimo.")
                                .formatted(Formatting.RED), 
                            false
                        );
                        return;
                    }
                    
                    int minLevel = Integer.parseInt(args[4]);
                    criteria = new com.ldgd2.masterbridge.events.criteria.LevelRequirementCriteria(minLevel);
                    break;
                    
                default:
                    player.sendMessage(
                        Text.literal("Tipo de filtro desconocido: " + type)
                            .formatted(Formatting.RED), 
                        false
                    );
                    return;
            }
            
            // Iniciar evento
            int count = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance()
                .startEvent(criteria, location, world);
            
            if (count >= 0) {
                player.sendMessage(
                    Text.literal("✓ Evento iniciado. Jugadores teletransportados: " + count)
                        .formatted(Formatting.GREEN), 
                    false
                );
            } else {
                player.sendMessage(
                    Text.literal("✗ No se pudo iniciar el evento (¿ya hay uno activo?).")
                        .formatted(Formatting.RED), 
                    false
                );
            }
            
        } catch (NumberFormatException e) {
            player.sendMessage(
                Text.literal("Error: Coordenadas o nivel inválidos.")
                    .formatted(Formatting.RED), 
                false
            );
        }
    }
    
    /**
     * Comando: $eventend
     * Finaliza el evento actual y devuelve a los jugadores.
     */
    private void handleEventEnd(ServerPlayerEntity player, String[] args) {
        int count = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance().endEvent();
        
        if (count >= 0) {
            player.sendMessage(
                Text.literal("✓ Evento finalizado. Jugadores restaurados: " + count)
                    .formatted(Formatting.GREEN), 
                false
            );
            
            int pending = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance()
                .getStoredPositionsCount();
            if (pending > 0) {
                player.sendMessage(
                    Text.literal("⚠ Jugadores offline pendientes de restauración: " + pending)
                        .formatted(Formatting.YELLOW), 
                    false
                );
            }
        } else {
            player.sendMessage(
                Text.literal("✗ No hay un evento activo.")
                    .formatted(Formatting.RED), 
                false
            );
        }
    }
    
    /**
     * Comando: $eventstatus
     * Muestra el estado del sistema de eventos.
     */
    private void handleEventStatus(ServerPlayerEntity player, String[] args) {
        var manager = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance();
        
        player.sendMessage(
            Text.literal("===== Estado del Sistema de Eventos =====")
                .formatted(Formatting.GOLD), 
            false
        );
        
        boolean active = manager.isEventActive();
        player.sendMessage(
            Text.literal("Estado: " + (active ? "ACTIVO" : "INACTIVO"))
                .formatted(active ? Formatting.GREEN : Formatting.GRAY), 
            false
        );
        
        if (active) {
            player.sendMessage(
                Text.literal("Participantes: " + manager.getParticipantCount())
                    .formatted(Formatting.AQUA), 
                false
            );
            
            net.minecraft.util.math.Vec3d loc = manager.getEventLocation();
            if (loc != null) {
                player.sendMessage(
                    Text.literal(String.format("Ubicación: %.1f, %.1f, %.1f", 
                        loc.x, loc.y, loc.z))
                        .formatted(Formatting.AQUA), 
                    false
                );
            }
        }
        
        int stored = manager.getStoredPositionsCount();
        if (stored > 0) {
            player.sendMessage(
                Text.literal("Posiciones guardadas: " + stored)
                    .formatted(Formatting.YELLOW), 
                false
            );
        }
    }
    
    /**
     * Comando: $eventclear
     * Limpia todas las posiciones guardadas (PRECAUCIÓN).
     */
    private void handleEventClear(ServerPlayerEntity player, String[] args) {
        player.sendMessage(
            Text.literal("⚠ ADVERTENCIA: Esto eliminará todas las posiciones guardadas.")
                .formatted(Formatting.RED), 
            false
        );
        
        com.ldgd2.masterbridge.events.EventTeleportManager.getInstance().clearAllPositions();
        
        player.sendMessage(
            Text.literal("✓ Sistema de eventos reiniciado.")
                .formatted(Formatting.GREEN), 
            false
        );
    }

}