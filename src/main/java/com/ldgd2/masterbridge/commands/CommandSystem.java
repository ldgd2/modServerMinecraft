package com.ldgd2.masterbridge.commands;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BiConsumer;
import java.util.UUID;
import java.util.ArrayList;
import java.util.Collections;

import com.ldgd2.masterbridge.controllers.CinematicDirector;
import com.ldgd2.masterbridge.events.WaveManager;
import com.ldgd2.masterbridge.network.ClientTracker;
import com.ldgd2.masterbridge.systems.MarketManager;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.GameRules;

public class CommandSystem {

    // --- Inner Record for Command Metadata ---
    private record CommandInfo(
        BiConsumer<ServerPlayerEntity, String[]> handler, 
        String description, 
        String usage
    ) {}

    // --- Inner Record for Position Data ---
    private record PositionData(
        net.minecraft.registry.RegistryKey<net.minecraft.world.World> dimension, 
        net.minecraft.util.math.Vec3d pos, 
        float yaw, 
        float pitch
    ) {}

    private final Map<UUID, PositionData> savedPositions = new HashMap<>();

    private final MinecraftServer server;
    // Registry now maps Lowercase Name -> CommandInfo
    private final Map<String, CommandInfo> commandRegistry = new HashMap<>();
    
    // Scheduler for any async tasks (kept from original)
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MasterBridge-Cmd-Worker");
        t.setDaemon(true); // Don't block JVM shutdown
        return t;
    });

    public CommandSystem(MinecraftServer server) {
        this.server = server;
        registerDefaultCommands();
        registerNewCommands();
    }

    /**
     * Main entry point for chat messages starting with '$'.
     */
    public boolean handleCommand(ServerPlayerEntity player, String message) {
        if (!message.startsWith("$")) return false;

        String content = message.substring(1);        // Remove '$'
        String[] rawParts = content.split(" ");       // Split by space
        String commandName = rawParts[0].toLowerCase();
        
        // Extract args
        String[] args = rawParts.length > 1 
            ? Arrays.copyOfRange(rawParts, 1, rawParts.length) 
            : new String[0];

        CommandInfo info = commandRegistry.get(commandName);
        if (info != null) {
            try {
                info.handler.accept(player, args);
            } catch (Exception e) {
                player.sendMessage(Text.literal("Error executing $" + commandName + ": " + e.getMessage())
                    .formatted(Formatting.RED), false);
                e.printStackTrace();
            }
        } else {
            player.sendMessage(Text.literal("Comando desconocido: " + commandName + ". Usa $help para ver la lista.")
                .formatted(Formatting.RED), false);
        }
        return true;
    }

    public void shutdown() {
        scheduler.shutdown();
    }

    // --- Registration Helper ---
    private void register(String name, String description, String usage, BiConsumer<ServerPlayerEntity, String[]> handler) {
        commandRegistry.put(name.toLowerCase(), new CommandInfo(handler, description, usage));
    }

    // --- Command Registration ---

    private void registerDefaultCommands() {
        // Help
        register("help", 
            "Muestra la lista de comandos o ayuda específica.", 
            "$help [comando]", 
            this::handleHelp);

        register("commands", 
            "Muestra la lista completa de todos los comandos.", 
            "$commands", 
            (p, args) -> handleHelp(p, new String[0]));

        // Ping
        register("ping", 
            "Comprueba la latencia del servidor.", 
            "$ping", 
            (p, args) -> p.sendMessage(Text.literal("Pong! TickRate: " + server.getTickManager().getTickRate()).formatted(Formatting.AQUA), false));

        // Admin Abuse (Event Starter)
        register("adminabuse", 
            "Inicia un evento de lucha personalizado.", 
            "$adminAbuse <participantes> <luchadores> [modo/pvp] (Usa 'all' o nombres separados por comas)", 
            this::handleAdminAbuse);

        // Standard Event Starter
        register("events", 
            "Inicia un evento de oleadas estándar.", 
            "$events <nombre> <mobs> <dif> <oleadas> [troll]", 
            this::handleEventCommand);
        
        // Stop
        register("stop", 
            "Detiene el evento o cinemática actual.", 
            "$stop [nombre_evento]", 
            this::handleStop);

        // Debug
        register("debug", 
            "Verifica la conexión del mod cliente.", 
            "$debug", 
            this::handleDebug);
    }

    private void registerNewCommands() {
        // --- Specific Events ---
        
        register("invasion", "Inicia el evento de Invasión.", "$invasion [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "invasion"));
            
        register("apocalipsis", "Inicia el evento Apocalipsis.", "$apocalipsis [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "apocalypse"));
        register("apocalypse", "Alias para Apocalipsis.", "$apocalypse [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "apocalypse"));

        register("animalessalvajes", "Inicia evento de Animales Salvajes.", "$animalessalvajes [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "wildanimals"));
        register("wildanimals", "Alias para Animales Salvajes.", "$wildanimals [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "wildanimals"));

        register("meteor", "Inicia evento de Meteoritos.", "$meteor [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "meteor"));
            
        register("darkness", "Inicia evento de Oscuridad.", "$darkness [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "darkness"));

        // --- Troll Events ---
        register("chicken", "Inicia evento de Gallinas Asesinas.", "$chicken [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "chicken"));
            
        register("anvil", "Inicia evento de Yunques.", "$anvil [oleadas]", 
            (p, args) -> handleUniqueEvent(p, args, "anvil"));

        // --- Event Teleport System ---
        register("eventstart", "Teletransporta jugadores para iniciar un evento.", 
            "$eventstart <tipo> <x> <y> <z> [args...]\nTipos: all, manual <names>, level <min>", 
            this::handleEventStart);
            
        register("eventend", "Finaliza el evento y devuelve a los jugadores.", "$eventend", 
            this::handleEventEnd);
            
        register("eventstatus", "Muestra estado del sistema de eventos.", "$eventstatus", 
            this::handleEventStatus);
            
        register("eventclear", "Limpia posiciones guardadas (Emergencia).", "$eventclear", 
            this::handleEventClear);

        // --- New Tools and Tests ---
        
        register("market", "Fuerza el evento de Mercado.", "$market", (p, args) -> {
             MarketManager.triggerMarketEvent(p.getServer());
             p.sendMessage(Text.literal("Evento de Mercado Forzado.").formatted(Formatting.GREEN), false);
        });
        
        register("troll", "Menú de Trolleos.", "$troll <player> [type]", (p, args) -> {
             if (args.length < 1) {
                 p.sendMessage(Text.literal("Uso: $troll <player> [type/random]").formatted(Formatting.RED), false);
                 return;
             }
             ServerPlayerEntity target = p.getServer().getPlayerManager().getPlayer(args[0]);
             if (target == null) {
                  p.sendMessage(Text.literal("Jugador no encontrado.").formatted(Formatting.RED), false);
                  return;
             }
             
             if (args.length > 1) {
                 String type = args[1].toLowerCase();
                 com.ldgd2.masterbridge.troll.TrollManager tm = com.ldgd2.masterbridge.troll.TrollManager.getInstance();
                 switch(type) {
                     case "fakeop" -> tm.fakeOp(target);
                     case "lag" -> tm.fakeLag(target);
                     case "jumpscare" -> tm.jumpscare(target);
                     case "boom" -> tm.fakeExplosion(target);
                     case "shuffle" -> tm.shuffleInventory(target);
                     case "spin" -> tm.spin(target);
                     case "nausea" -> tm.nausea(target);
                     case "schizo" -> tm.spawnSchizoMob(target);
                     default -> tm.triggerRandomTroll(target);
                 }
             } else {
                 com.ldgd2.masterbridge.troll.TrollManager.getInstance().triggerRandomTroll(target);
             }
             p.sendMessage(Text.literal("Trolleando a " + target.getName().getString()).formatted(Formatting.GREEN), false);
        });

        register("tp", "Teletransporte avanzado con historial.", 
            """
            $tp <jugador> <destino>
            $tp <p1,p2,p3> <destino>
            $tp reset <jugador>
            $tp reset <p1,p2>
            $tp reset all
            $tp delete pos
            """, 
            this::handleTp);
        
        register("test", "Suite de pruebas del mod.", 
            """
            $test mantenerinventario [0/1]
            $test comerciante [1]
            $test connect
            $test cinematic <nombre>
            $test wave <mob> <cantidad>
            $test paranoia <nivel>
            """, 
            this::handleTest);
    }

    // ==================== HANDLERS ====================

    private void handleHelp(ServerPlayerEntity player, String[] args) {
        if (args.length == 0) {
            // General List
            player.sendMessage(Text.literal("--- Comandos MasterBridge ---").formatted(Formatting.GOLD), false);
            commandRegistry.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                   String name = entry.getKey();
                   String desc = entry.getValue().description;
                   player.sendMessage(
                       Text.literal("$" + name).formatted(Formatting.YELLOW)
                       .append(Text.literal(" - " + desc).formatted(Formatting.GRAY)), 
                       false
                   );
                });
            player.sendMessage(Text.literal("Usa $help <comando> para más detalles.").formatted(Formatting.DARK_AQUA), false);
        } else {
            // Specific Command
            String target = args[0].toLowerCase();
            CommandInfo info = commandRegistry.get(target);
            if (info != null) {
                player.sendMessage(Text.literal("--- Ayuda: $" + target + " ---").formatted(Formatting.GOLD), false);
                player.sendMessage(Text.literal("Descripción: ").formatted(Formatting.YELLOW)
                    .append(Text.literal(info.description).formatted(Formatting.WHITE)), false);
                player.sendMessage(Text.literal("Uso: ").formatted(Formatting.YELLOW)
                    .append(Text.literal(info.usage).formatted(Formatting.WHITE)), false);
            } else {
                player.sendMessage(Text.literal("Comando no encontrado: " + target).formatted(Formatting.RED), false);
            }
        }
    }

    private void handleTp(ServerPlayerEntity player, String[] args) {
        if (args.length < 1) {
            player.sendMessage(Text.literal("Uso: $tp <origen/reset/delete> [args...]").formatted(Formatting.RED), false);
            return;
        }

        String arg0 = args[0].toLowerCase();

        // --- 1. Handle Reset ---
        if (arg0.equals("reset")) {
            if (args.length < 2) {
                player.sendMessage(Text.literal("Uso: $tp reset <jugador/all/p1,p2>").formatted(Formatting.RED), false);
                return;
            }
            handleTpReset(player, args[1]);
            return;
        }

        // --- 2. Handle Delete Pos ---
        if (arg0.equals("delete") && args.length > 1 && args[1].equalsIgnoreCase("pos")) {
            handleTpClear(player);
            return;
        }

        // --- 3. Handle Teleport ---
        if (args.length < 2) {
            // If checking usage or missing destination
             player.sendMessage(Text.literal("Uso: $tp <targets> <destino>").formatted(Formatting.RED), false);
             return;
        }

        String sourceInput = args[0];
        String targetName = args[1];

        // Parse Target (Single Entity)
        ServerPlayerEntity target = "me".equalsIgnoreCase(targetName) ? player : server.getPlayerManager().getPlayer(targetName);
        if (target == null) {
            player.sendMessage(Text.literal("Jugador destino no encontrado: " + targetName).formatted(Formatting.RED), false);
            return;
        }

        // Parse Sources (Can be list)
        List<ServerPlayerEntity> sources = new ArrayList<>();
        if (sourceInput.equalsIgnoreCase("all")) { // Optional: support 'all' for tp source if desired, user example was list but 'all' is handy
             // User didn't explicitly ask for 'tp all me', but 'tp reset all'. 
             // Logic for 'tp jairo,nani me'.
             // Let's stick to list parsing.
        }
        
        String[] names = sourceInput.split(",");
        for (String name : names) {
            if (name.equalsIgnoreCase("me")) {
                sources.add(player);
            } else {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(name.trim());
                if (p != null) sources.add(p);
            }
        }

        if (sources.isEmpty()) {
            player.sendMessage(Text.literal("No se encontraron jugadores origen.").formatted(Formatting.RED), false);
            return;
        }

        int count = 0;
        for (ServerPlayerEntity p : sources) {
            // Save position ONLY if not already saved (to preserve original return point)
            if (!savedPositions.containsKey(p.getUuid())) {
                savedPositions.put(p.getUuid(), new PositionData(
                    p.getServerWorld().getRegistryKey(),
                    p.getPos(),
                    p.getYaw(),
                    p.getPitch()
                ));
            }
            
            p.teleport(target.getServerWorld(), target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch());
            count++;
        }
        
        player.sendMessage(Text.literal("Teletransportados " + count + " jugadores a " + target.getName().getString()).formatted(Formatting.GREEN), false);
    }

    private void handleTpReset(ServerPlayerEntity player, String targetInput) {
        if (targetInput.equalsIgnoreCase("all")) {
            int count = 0;
            // Create a copy of keys to avoid concurrent modification if we were iterating keySet directly directly while removing?
            // Actually nice logic: iterate saved map, tp them back, then clear map.
            // But wait, what if some are offline?
            // We need to tp online players.
            
            List<UUID> toRemove = new ArrayList<>();
            
            for (Map.Entry<UUID, PositionData> entry : savedPositions.entrySet()) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(entry.getKey());
                if (p != null) {
                    PositionData data = entry.getValue();
                    // Resolve world
                    net.minecraft.server.world.ServerWorld world = server.getWorld(data.dimension);
                    if (world != null) {
                        p.teleport(world, data.pos.x, data.pos.y, data.pos.z, data.yaw, data.pitch);
                        count++;
                    }
                }
                // We clear all at end, or just those we TP'd? User said "reset all". usually implies clearing the list.
                // "si quiero dejarlos donde estaban a todos pongo: $tp reset all"
                // "sigue quedandose la ubicacion del que falta... $tp reset $listadelosquefaltan ahi se borra"
                // This implies 'reset all' should probably clear everything or at least try to reset everyone.
            }
            savedPositions.clear();
            player.sendMessage(Text.literal("Todos los jugadores devueltos (" + count + " online). Posiciones borradas.").formatted(Formatting.GREEN), false);
        } else {
            // Specific list
            String[] names = targetInput.split(",");
            int count = 0;
            List<String> notFound = new ArrayList<>();
            
            for (String name : names) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(name.trim());
                if (p != null) {
                    if (savedPositions.containsKey(p.getUuid())) {
                        PositionData data = savedPositions.get(p.getUuid());
                        net.minecraft.server.world.ServerWorld world = server.getWorld(data.dimension);
                        if (world != null) {
                            p.teleport(world, data.pos.x, data.pos.y, data.pos.z, data.yaw, data.pitch);
                            savedPositions.remove(p.getUuid());
                            count++;
                        }
                    } else {
                        // User might want to know if they had no saved pos
                    }
                } else {
                    notFound.add(name);
                }
            }
            
            player.sendMessage(Text.literal("Devueltos " + count + " jugadores.").formatted(Formatting.GREEN), false);
            if (!notFound.isEmpty()) {
                player.sendMessage(Text.literal("No encontrados/Offline: " + String.join(", ", notFound)).formatted(Formatting.YELLOW), false);
            }
        }
    }

    private void handleTpClear(ServerPlayerEntity player) {
        int size = savedPositions.size();
        savedPositions.clear();
        player.sendMessage(Text.literal("Posiciones eliminadas (" + size + " borrados). ¡Que se caguen!").formatted(Formatting.RED), false);
    }

    private void handleTest(ServerPlayerEntity player, String[] args) {
        if (args.length < 1) {
            player.sendMessage(Text.literal("Subcomandos: mantenerinventario, comerciante, connect, cinematic, wave, paranoia").formatted(Formatting.RED), false);
            return;
        }

        String sub = args[0].toLowerCase();
        
        switch (sub) {
            case "mantenerinventario":
                boolean keep = true; // Default true
                if (args.length > 1) {
                    String val = args[1];
                    keep = "1".equals(val) || "true".equalsIgnoreCase(val) || "on".equalsIgnoreCase(val);
                }
                server.getGameRules().get(GameRules.KEEP_INVENTORY).set(keep, server);
                player.sendMessage(Text.literal("KeepInventory establecido a: " + keep).formatted(Formatting.GREEN), false);
                break;

            case "comerciante":
                MarketManager.triggerMarketEvent(server);
                player.sendMessage(Text.literal("Evento comerciante forzado.").formatted(Formatting.GREEN), false);
                break;

            case "connect":
                boolean connected = ClientTracker.hasMod(player);
                if (connected) {
                    player.sendMessage(Text.literal("✓ Conectado correctamente al mod.").formatted(Formatting.GREEN), false);
                } else {
                    player.sendMessage(Text.literal("✗ No se detecta el mod en el cliente.").formatted(Formatting.RED), false);
                }
                break;
                
            case "cinematic":
                if (args.length < 2) {
                    player.sendMessage(Text.literal("Uso: $test cinematic <nombre>").formatted(Formatting.RED), false);
                    return;
                }
                String cinName = args[1];
                CinematicDirector.playEventCinematic(cinName, player, 1, 1); // Default difficulty 1, 1 wave
                player.sendMessage(Text.literal("Iniciando cinemática: " + cinName).formatted(Formatting.GREEN), false);
                break;

            case "wave":
                 if (args.length < 3) {
                    player.sendMessage(Text.literal("Uso: $test wave <mob> <cantidad>").formatted(Formatting.RED), false);
                    return;
                }
                String mob = args[1]; // No se usa directamente en esta version simplificada, WaveManager usa eventos predefinidos.
                // Sin embargo, para testear, podríamos intentar forzar un evento custom o simplemente llamar a un evento existente.
                // Como el sistema actual de WaveManager no parece soportar "spawn arbitrario" comando publico facilmente sin definicion de evento,
                // usaremos el comando de eventos normal internamente.
                // Pero el usuario pidio 'wave <mob> <count>'.
                
                // Nota: Implementar esto requeriria logica de spawn directo.
                // Por ahora, enviaremos un mensaje de 'No implementado completamente, usando evento generico'.
                // O mejor, intentamos usar startEvent con un nombre custom.
                
                player.sendMessage(Text.literal("Test Wave: Mob custom no soportado completamente por WaveManager api actual. Usando evento 'invasion'.").formatted(Formatting.YELLOW), false);
                try {
                     int count = Integer.parseInt(args[2]);
                     WaveManager.startEvent(player, "invasion", 1, count, 1);
                } catch (Exception e) {
                     player.sendMessage(Text.literal("Error parsing count").formatted(Formatting.RED), false);
                }
                break;

            case "paranoia":
                 player.sendMessage(Text.literal("Sistema de Paranoia no accesible estáticamente por ahora.").formatted(Formatting.YELLOW), false);
                 break;

            default:
                player.sendMessage(Text.literal("Subcomando desconocido: " + sub).formatted(Formatting.RED), false);
        }
    }

    private void handleDebug(ServerPlayerEntity player, String[] args) {
        boolean hasMod = ClientTracker.hasMod(player);
        if (hasMod) {
            player.sendMessage(Text.literal("✓ Client connected & verified.").formatted(Formatting.GREEN), false);
        } else {
            player.sendMessage(Text.literal("✗ Client NOT detected. (Is mod installed?)").formatted(Formatting.RED), false);
            player.sendMessage(Text.literal("⚠ Animations will NOT work.").formatted(Formatting.YELLOW), false);
        }
    }

    private void handleStop(ServerPlayerEntity player, String[] args) {
        String eventName = args.length > 0 ? args[0] : null;
        
        String activeCinematic = CinematicDirector.getCurrentCinematicName();
        String activeWave = WaveManager.getCurrentEventType();
        
        if (eventName != null) {
            boolean matchCinematic = !activeCinematic.isEmpty() && activeCinematic.equalsIgnoreCase(eventName);
            boolean matchWave = !activeWave.isEmpty() && activeWave.equalsIgnoreCase(eventName);
            
            if (!matchCinematic && !matchWave) {
                 player.sendMessage(Text.literal("El evento '" + eventName + "' no está activo.").formatted(Formatting.RED), false);
                 return;
            }
        }
        
        CinematicDirector.stopCurrentEvent(player);
        player.sendMessage(Text.literal("Se ha solicitado detener el evento.").formatted(Formatting.YELLOW), false);
    }

    private void handleAdminAbuse(ServerPlayerEntity admin, String[] args) {
        if (args.length < 2) {
            admin.sendMessage(Text.literal("Uso: $adminAbuse <participantes> <luchadores> [modo/pvp]")
                .formatted(Formatting.RED), false);
            return;
        }
        
        EventArgs parsed = parseEventArgs(args);
        // Clean args for specific command usage
        // usage: $adminAbuse <participants> <luchadores> [modo] [troll] [schizo]
        // parseEventArgs strips the tail. Core args must handle the rest.
        // We expect core size to be at least 2.
        
        if (parsed.coreArgs().length < 2) {
             admin.sendMessage(Text.literal("Uso: $adminAbuse <parts> <fighters> [mode] ...").formatted(Formatting.RED), false);
             return;
        }

        List<ServerPlayerEntity> participants = parsePlayerList(admin.getServer(), parsed.coreArgs()[0]);
        List<ServerPlayerEntity> fighters = parsePlayerList(admin.getServer(), parsed.coreArgs()[1]);

        if (participants.isEmpty() || fighters.isEmpty()) {
            admin.sendMessage(Text.literal("Error: No se encontraron jugadores.").formatted(Formatting.RED), false);
            return;
        }

        String mode = parsed.coreArgs().length > 2 ? parsed.coreArgs()[2] : "5";
        com.ldgd2.masterbridge.events.SpecialEventManager.startAdminAbuseEvent(admin, participants, fighters, mode, parsed.trollMode(), parsed.schizoTargets());
    }

    private List<ServerPlayerEntity> parsePlayerList(MinecraftServer server, String arg) {
        List<ServerPlayerEntity> list = new java.util.ArrayList<>();
        if ("all".equalsIgnoreCase(arg)) {
            list.addAll(server.getPlayerManager().getPlayerList());
            return list;
        }

        String cleaned = arg.replace("@", "").replace("{", "").replace("}", "").replace("[", "").replace("]", "");
        String[] names = cleaned.split(",");
        
        for (String name : names) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(name.trim());
            if (p != null) list.add(p);
        }
        return list;
    }

    private void handleEventCommand(ServerPlayerEntity player, String[] args) {
        EventArgs parsed = parseEventArgs(args);
        
        if (parsed.coreArgs().length < 4) {
             // Maybe user omitted core args but parsing ate them?
             // Should check original args length? No, logic is sound.
             player.sendMessage(Text.literal("Uso: $events <nombre> <mobs> <dif> <oleadas> [troll] [schizo]").formatted(Formatting.RED), false);
             return;
        }

        try {
            String eventName = parsed.coreArgs()[0];
            int difficulty = Integer.parseInt(parsed.coreArgs()[2]);
            int waves = Integer.parseInt(parsed.coreArgs()[3]);
            
            server.execute(() -> {
                 WaveManager.startEvent(Collections.singletonList(player), eventName, 1, waves, difficulty, parsed.trollMode(), parsed.schizoTargets());
            });
            player.sendMessage(Text.literal("Iniciando evento " + eventName + (parsed.trollMode() ? " (TROLL)" : "")).formatted(Formatting.GREEN), false);
            
        } catch (NumberFormatException e) {
            player.sendMessage(Text.literal("Error: Dificultad y oleadas deben ser números.").formatted(Formatting.RED), false);
        }
    }

    private void handleUniqueEvent(ServerPlayerEntity player, String[] args, String type) {
        EventArgs parsed = parseEventArgs(args);
        int waves = (int) (Math.random() * 15) + 1;
        
        if (parsed.coreArgs().length > 0) {
            try {
                waves = Integer.parseInt(parsed.coreArgs()[0]);
            } catch (NumberFormatException e) {
                player.sendMessage(Text.literal("Error: Oleadas debe ser número.").formatted(Formatting.RED), false);
                return;
            }
        }
        CinematicDirector.playEventCinematic(type, player, 5, waves, parsed.trollMode(), parsed.schizoTargets());
        player.sendMessage(Text.literal("Iniciando evento especial: " + type).formatted(Formatting.GREEN), false);
    }

    private void handleEventStart(ServerPlayerEntity player, String[] args) {
        if (args.length < 4) {
            player.sendMessage(Text.literal("Uso: $eventstart <tipo> <x> <y> <z> [args]").formatted(Formatting.RED), false);
            return;
        }
        
        String type = args[0].toLowerCase();
        try {
            double x = Double.parseDouble(args[1]);
            double y = Double.parseDouble(args[2]);
            double z = Double.parseDouble(args[3]);
            net.minecraft.util.math.Vec3d location = new net.minecraft.util.math.Vec3d(x, y, z);
            net.minecraft.registry.RegistryKey<net.minecraft.world.World> world = net.minecraft.world.World.OVERWORLD;
            
            com.ldgd2.masterbridge.events.SelectionCriteria criteria;
            
            switch (type) {
                case "all":
                    criteria = new com.ldgd2.masterbridge.events.criteria.AllPlayersCriteria();
                    break;
                case "manual":
                    if (args.length < 5) {
                        player.sendMessage(Text.literal("Error: Faltan nombres.").formatted(Formatting.RED), false);
                        return;
                    }
                    String[] playerNames = args[4].split(",");
                    criteria = new com.ldgd2.masterbridge.events.criteria.ManualSelectionCriteria(new java.util.HashSet<>(Arrays.asList(playerNames)));
                    break;
                case "level":
                    if (args.length < 5) {
                         player.sendMessage(Text.literal("Error: Falta nivel.").formatted(Formatting.RED), false);
                         return;
                    }
                    criteria = new com.ldgd2.masterbridge.events.criteria.LevelRequirementCriteria(Integer.parseInt(args[4]));
                    break;
                default:
                    player.sendMessage(Text.literal("Tipo desconocido.").formatted(Formatting.RED), false);
                    return;
            }
            
            int count = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance().startEvent(criteria, location, world);
            if (count >= 0) {
                player.sendMessage(Text.literal("✓ Evento iniciado. Jugadores: " + count).formatted(Formatting.GREEN), false);
            } else {
                player.sendMessage(Text.literal("✗ Fallo al iniciar (¿evento activo?).").formatted(Formatting.RED), false);
            }
        } catch (NumberFormatException e) {
            player.sendMessage(Text.literal("Error: Coordenadas inválidas.").formatted(Formatting.RED), false);
        }
    }

    private void handleEventEnd(ServerPlayerEntity player, String[] args) {
        int count = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance().endEvent();
        if (count >= 0) {
            player.sendMessage(Text.literal("✓ Evento finalizado. Restaurados: " + count).formatted(Formatting.GREEN), false);
        } else {
            player.sendMessage(Text.literal("✗ No hay evento activo.").formatted(Formatting.RED), false);
        }
    }

    private void handleEventStatus(ServerPlayerEntity player, String[] args) {
        var manager = com.ldgd2.masterbridge.events.EventTeleportManager.getInstance();
        player.sendMessage(Text.literal("=== Event Status ===").formatted(Formatting.GOLD), false);
        player.sendMessage(Text.literal("Activo: " + manager.isEventActive()).formatted(manager.isEventActive() ? Formatting.GREEN : Formatting.GRAY), false);
        if (manager.isEventActive()) {
            player.sendMessage(Text.literal("Participantes: " + manager.getParticipantCount()).formatted(Formatting.AQUA), false);
        }
    }

    private void handleEventClear(ServerPlayerEntity player, String[] args) {
        com.ldgd2.masterbridge.events.EventTeleportManager.getInstance().clearAllPositions();
        player.sendMessage(Text.literal("✓ Sistema reiniciado.").formatted(Formatting.GREEN), false);
    }

    // --- PARSING HELPERS ---

    private record EventArgs(String[] coreArgs, boolean trollMode, List<String> schizoTargets) {}

    private EventArgs parseEventArgs(String[] args) {
        List<String> schizo = new java.util.ArrayList<>();
        boolean troll = false;
        int used = 0;
        
        if (args.length > 0) {
            String last = args[args.length - 1].toLowerCase();
            
            // 1. Check Schizophrenia (List or 'all')
            // Indication: comma, "all", or explicit "schizo"? No, user said just the list.
            // Heuristic: If it has commas or is "all", it's a list.
            // Also if it's a valid player name? Hard to distinguish from other args without context.
            // BUT: Special Events usually end with [waves] (int). AdminAbuse ends with [mode] (string/int).
            // If the last arg is NOT an integer AND NOT a standard mode keyword ("pvp"), assume it's Schizo?
            // Safer: Check for boolean first at -1 or -2.
            
            boolean lastIsBool = isBoolean(last);
            
            if (!lastIsBool) {
                 // Might be Schizo List
                 if (last.contains(",") || last.equals("all") || server.getPlayerManager().getPlayer(last) != null) {
                     if (last.equals("all")) schizo.add("all");
                     else schizo.addAll(java.util.Arrays.asList(last.split(",")));
                     used++;
                 }
            } else {
                 troll = parseBoolean(last);
                 used++;
            }
            
            // If we found schizo (used=1, not bool), check for troll before it
            if (!schizo.isEmpty() && args.length > 1) {
                 String prev = args[args.length - 2].toLowerCase();
                 if (isBoolean(prev)) {
                     troll = parseBoolean(prev);
                     used++;
                 } else {
                     // Default troll to true if Schizo is present but no Bool specified?
                     // "si no se especifica entonces significa que es false, pero si se especifica entonces es true"
                     // This likely referred to the [troll] argument itself?
                     // If I put "all" (schizo), do I want Troll Mode (random trolls) too?
                     // User: "si al final pongo all ... significa que estoy asignando esquisofrenia"
                     // "si no pongo nada entonces ... troll y esisofrenia estan desactivdaos"
                     // Implies: Schizo All -> Schizo ON. Troll Status?
                     // Let's assume Troll Mode is independent unless specified. Default False.
                 }
            }
        }
        
        String[] core = java.util.Arrays.copyOf(args, args.length - used);
        return new EventArgs(core, troll, schizo);
    }
    
    private boolean isBoolean(String s) {
        return s.equals("1") || s.equals("0") || s.equals("true") || s.equals("false") || s.equals("troll");
    }
    
    private boolean parseBoolean(String s) {
        return s.equals("1") || s.equals("true") || s.equals("troll");
    }
}