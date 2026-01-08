package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.events.criteria.AllPlayersCriteria;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestor principal del sistema de teletransporte de eventos.
 * Maneja el guardado de posiciones, selección de jugadores, y restauración.
 * 
 * Basado en el pseudocódigo mejorado con soporte para:
 * - Selección de jugadores por criterios
 * - Manejo de desconexiones durante eventos
 * - Persistencia de posiciones para jugadores offline
 */
public class EventTeleportManager {
    
    private static EventTeleportManager instance;
    
    // Mapa thread-safe: UUID -> Posición Original
    private final Map<UUID, PlayerPosition> savedPositions = new ConcurrentHashMap<>();
    
    // Estado del evento
    private volatile boolean eventActive = false;
    
    // Ubicación del evento actual
    private Vec3d eventLocation;
    private RegistryKey<World> eventWorld;
    
    // Jugadores seleccionados para el evento actual
    private final Set<UUID> selectedPlayers = ConcurrentHashMap.newKeySet();
    
    // Referencia al servidor
    private MinecraftServer server;
    
    private EventTeleportManager() {}
    
    /**
     * Inicializa el sistema de eventos.
     * Debe llamarse en SERVER_STARTING.
     */
    public static void init(MinecraftServer server) {
        if (instance == null) {
            instance = new EventTeleportManager();
        }
        instance.server = server;
        System.out.println("[EventTeleportManager] Sistema inicializado.");
    }
    
    /**
     * Obtiene la instancia singleton.
     */
    public static EventTeleportManager getInstance() {
        if (instance == null) {
            throw new IllegalStateException("EventTeleportManager no ha sido inicializado. Llama a init() primero.");
        }
        return instance;
    }
    
    /**
     * Inicia un evento con criterio de selección y ubicación específicos.
     * 
     * @param criteria Criterio de selección de jugadores
     * @param location Ubicación del evento (Vec3d)
     * @param world Dimensión del evento
     * @return Número de jugadores teletransportados
     */
    public int startEvent(SelectionCriteria criteria, Vec3d location, RegistryKey<World> world) {
        if (eventActive) {
            System.out.println("[EventTeleportManager] Ya hay un evento activo. Finalizalo primero.");
            return -1;
        }
        
        // Marcar evento como activo
        eventActive = true;
        eventLocation = location;
        eventWorld = world;
        selectedPlayers.clear();
        
        int teleportCount = 0;
        List<ServerPlayerEntity> allPlayers = server.getPlayerManager().getPlayerList();
        
        System.out.println("[EventTeleportManager] Iniciando evento: " + criteria.getDescription());
        
        for (ServerPlayerEntity player : allPlayers) {
            // Filtrar por criterio
            if (!criteria.matches(player)) {
                player.sendMessage(
                    Text.literal("No has sido seleccionado para este evento.")
                        .formatted(Formatting.YELLOW),
                    false
                );
                continue;
            }
            
            // Guardar posición actual
            UUID uuid = player.getUuid();
            PlayerPosition currentPos = new PlayerPosition(
                player.getPos(),
                player.getWorld().getRegistryKey(),
                player.getYaw(),
                player.getPitch()
            );
            
            savedPositions.put(uuid, currentPos);
            selectedPlayers.add(uuid);
            
            // Teletransportar al evento
            teleportToEvent(player);
            
            player.sendMessage(
                Text.literal("¡Has sido teletransportado al evento! Tu posición ha sido guardada.")
                    .formatted(Formatting.GREEN),
                false
            );
            
            teleportCount++;
        }
        
        System.out.println("[EventTeleportManager] Evento iniciado. Jugadores teletransportados: " + teleportCount);
        return teleportCount;
    }
    
    /**
     * Sobrecarga para iniciar evento con todos los jugadores.
     */
    public int startEvent(Vec3d location, RegistryKey<World> world) {
        return startEvent(new AllPlayersCriteria(), location, world);
    }
    
    /**
     * Finaliza el evento actual y devuelve a los jugadores a sus posiciones originales.
     * 
     * @return Número de jugadores restaurados
     */
    public int endEvent() {
        if (!eventActive) {
            System.out.println("[EventTeleportManager] No hay un evento activo.");
            return -1;
        }
        
        // Marcar evento como inactivo
        eventActive = false;
        
        int restoredCount = 0;
        List<ServerPlayerEntity> onlinePlayers = server.getPlayerManager().getPlayerList();
        
        for (ServerPlayerEntity player : onlinePlayers) {
            UUID uuid = player.getUuid();
            
            // Solo restaurar si tiene posición guardada
            if (savedPositions.containsKey(uuid)) {
                restorePlayerPosition(player);
                
                player.sendMessage(
                    Text.literal("Evento finalizado. Regresando a tu posición anterior.")
                        .formatted(Formatting.AQUA),
                    false
                );
                
                // Eliminar del mapa (ya fue restaurado exitosamente)
                savedPositions.remove(uuid);
                restoredCount++;
            }
        }
        
        // Limpiar lista de seleccionados
        selectedPlayers.clear();
        
        // Informar sobre jugadores pendientes (offline durante el evento)
        int pendingCount = savedPositions.size();
        if (pendingCount > 0) {
            System.out.println("[EventTeleportManager] Jugadores offline pendientes de restauración: " + pendingCount);
        }
        
        System.out.println("[EventTeleportManager] Evento finalizado. Jugadores restaurados: " + restoredCount);
        return restoredCount;
    }
    
    /**
     * Maneja la entrada de un jugador al servidor.
     * Si el jugador tiene una posición guardada:
     * - Si el evento terminó: lo restaura a su posición original
     * - Si el evento sigue activo: lo teletransporta al evento
     * 
     * @param player Jugador que se conectó
     */
    public void handlePlayerJoin(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        
        // Verificar si tiene posición guardada
        if (!savedPositions.containsKey(uuid)) {
            return; // No participó en ningún evento
        }
        
        // CASO A: El evento ya terminó mientras el jugador estaba offline
        if (!eventActive) {
            // Restaurar a su posición original
            restorePlayerPosition(player);
            
            player.sendMessage(
                Text.literal("El evento terminó mientras no estabas. Te hemos devuelto a tu lugar.")
                    .formatted(Formatting.GOLD),
                false
            );
            
            // Limpiar su registro
            savedPositions.remove(uuid);
            
            System.out.println("[EventTeleportManager] Jugador " + player.getName().getString() + 
                " restaurado tras desconexión.");
        }
        // CASO B: El evento sigue activo
        else {
            // Verificar si era participante del evento
            if (selectedPlayers.contains(uuid)) {
                // Teletransportar de vuelta al evento
                teleportToEvent(player);
                
                player.sendMessage(
                    Text.literal("¡Bienvenido de vuelta al evento!")
                        .formatted(Formatting.GREEN),
                    false
                );
                
                System.out.println("[EventTeleportManager] Jugador " + player.getName().getString() + 
                    " reingresó al evento activo.");
            }
        }
    }
    
    /**
     * Teletransporta un jugador a la ubicación del evento.
     */
    private void teleportToEvent(ServerPlayerEntity player) {
        ServerWorld targetWorld = server.getWorld(eventWorld);
        
        if (targetWorld == null) {
            System.err.println("[EventTeleportManager] Error: Mundo del evento no encontrado.");
            return;
        }
        
        // Crear target de teletransporte
        TeleportTarget target = new TeleportTarget(
            targetWorld,
            eventLocation,
            Vec3d.ZERO, // velocidad
            0, // yaw (mirando al norte)
            0, // pitch (horizontal)
            TeleportTarget.NO_OP // sin efectos especiales
        );
        
        // Teletransportar
        player.teleportTo(target);
    }
    
    /**
     * Restaura un jugador a su posición original guardada.
     */
    private void restorePlayerPosition(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        PlayerPosition savedPos = savedPositions.get(uuid);
        
        if (savedPos == null) {
            System.err.println("[EventTeleportManager] Error: No hay posición guardada para " + 
                player.getName().getString());
            return;
        }
        
        ServerWorld targetWorld = server.getWorld(savedPos.getWorld());
        
        if (targetWorld == null) {
            System.err.println("[EventTeleportManager] Error: Mundo original no encontrado.");
            return;
        }
        
        // Crear target con posición y orientación originales
        TeleportTarget target = new TeleportTarget(
            targetWorld,
            savedPos.getPosition(),
            Vec3d.ZERO,
            savedPos.getYaw(),
            savedPos.getPitch(),
            TeleportTarget.NO_OP
        );
        
        // Teletransportar
        player.teleportTo(target);
        
        System.out.println("[EventTeleportManager] Jugador " + player.getName().getString() + 
            " restaurado a " + savedPos);
    }
    
    // ========== MÉTODOS DE CONSULTA ==========
    
    /**
     * Verifica si hay un evento activo.
     */
    public boolean isEventActive() {
        return eventActive;
    }
    
    /**
     * Verifica si un jugador tiene una posición guardada.
     */
    public boolean hasStoredPosition(UUID uuid) {
        return savedPositions.containsKey(uuid);
    }
    
    /**
     * Obtiene el número de participantes actuales.
     */
    public int getParticipantCount() {
        return selectedPlayers.size();
    }
    
    /**
     * Obtiene el número de posiciones guardadas (incluye offline).
     */
    public int getStoredPositionsCount() {
        return savedPositions.size();
    }
    
    /**
     * Obtiene la ubicación actual del evento.
     */
    public Vec3d getEventLocation() {
        return eventLocation;
    }
    
    /**
     * Obtiene el mundo del evento.
     */
    public RegistryKey<World> getEventWorld() {
        return eventWorld;
    }
    
    /**
     * Limpia todas las posiciones guardadas (comando de emergencia).
     * PRECAUCIÓN: Esto puede dejar jugadores sin posición de retorno.
     */
    public void clearAllPositions() {
        savedPositions.clear();
        selectedPlayers.clear();
        eventActive = false;
        System.out.println("[EventTeleportManager] Todas las posiciones han sido limpiadas.");
    }
    
    /**
     * Obtiene información de estado del sistema.
     */
    public Map<String, Object> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("eventActive", eventActive);
        status.put("participants", selectedPlayers.size());
        status.put("storedPositions", savedPositions.size());
        status.put("eventLocation", eventLocation != null ? eventLocation.toString() : "N/A");
        status.put("eventWorld", eventWorld != null ? eventWorld.getValue().toString() : "N/A");
        return status;
    }
}
