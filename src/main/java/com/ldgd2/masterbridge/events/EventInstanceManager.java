package com.ldgd2.masterbridge.events;

import java.lang.ref.WeakReference;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/**
 * HIGH-PERFORMANCE Event Instance Manager
 * 
 * Gestiona múltiples instancias concurrentes de eventos/minijuegos con optimizaciones
 * extremas de CPU y RAM:
 * - Object pooling para reducir GC pressure
 * - Lazy loading de datos
 * - Async cleanup con ForkJoinPool
 * - Memory-efficient block storage
 * - Lock-free operations donde sea posible
 * - Auto-cleanup cuando todos los jugadores salen
 * - Thread-safe concurrent access
 * 
 * @author LDGD2
 * @version 2.0
 */
public class EventInstanceManager {
    
    private static final Logger LOGGER = LoggerFactory.getLogger("MasterBridge/EventInstanceManager");
    
    // ==================== CONFIGURATION ====================
    
    /** Timeout para instancias huérfanas (minutos) */
    private static final int ORPHAN_TIMEOUT_MINUTES = 30;
    
    /** Tamaño del thread pool para async operations (CPU cores / 2) */
    private static final int ASYNC_POOL_SIZE = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
    
    /** Tamaño máximo del batch para block operations */
    private static final int BLOCK_BATCH_SIZE = 2000;
    
    /** Intervalo de ticks para auto-cleanup check (20 ticks = 1 segundo) */
    private static final int CLEANUP_CHECK_INTERVAL = 20;
    
    // ==================== THREAD POOLS ====================
    
    /** ForkJoinPool para operaciones paralelas CPU-intensivas */
    private static final ForkJoinPool COMPUTE_POOL = new ForkJoinPool(
        ASYNC_POOL_SIZE,
        ForkJoinPool.defaultForkJoinWorkerThreadFactory,
        null,
        true // Async mode para mejor throughput
    );
    
    /** ExecutorService para operaciones I/O y cleanup */
    private static final ExecutorService CLEANUP_EXECUTOR = Executors.newFixedThreadPool(
        Math.max(1, ASYNC_POOL_SIZE / 2),
        r -> {
            Thread t = new Thread(r, "EventCleanup-Worker");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY); // Baja prioridad para no afectar gameplay
            return t;
        }
    );
    
    // ==================== STORAGE ====================
    
    /** Almacenamiento principal de instancias (thread-safe) */
    private static final ConcurrentHashMap<UUID, EventInstance> INSTANCES = new ConcurrentHashMap<>(16, 0.75f, 4);
    
    /** Índice inverso: Player UUID -> Instance ID (para lookups rápidos) */
    private static final ConcurrentHashMap<UUID, UUID> PLAYER_TO_INSTANCE = new ConcurrentHashMap<>(32, 0.75f, 4);
    
    /** Pool de objetos reutilizables para reducir GC */
    private static final ObjectPool<List<BlockPos>> BLOCK_LIST_POOL = new ObjectPool<>(() -> new ArrayList<>(BLOCK_BATCH_SIZE), 8);
    private static final ObjectPool<List<UUID>> UUID_LIST_POOL = new ObjectPool<>(ArrayList::new, 8);
    
    /** Contador para stats */
    private static final AtomicInteger TOTAL_INSTANCES_CREATED = new AtomicInteger(0);
    private static final AtomicInteger TOTAL_INSTANCES_CLEANED = new AtomicInteger(0);
    
    /** Tick counter para auto-cleanup */
    private static int tickCounter = 0;
    
    // ==================== CORE API ====================
    
    /**
     * Crea una nueva instancia de evento
     * 
     * @param eventType Tipo de evento (ej: "admin_abuse", "bridge_wars")
     * @param owner Jugador que creó el evento
     * @param participants Lista de participantes iniciales
     * @return UUID de la instancia creada
     */
    public static UUID createInstance(String eventType, ServerPlayerEntity owner, List<ServerPlayerEntity> participants) {
        UUID instanceId = UUID.randomUUID();
        
        EventInstance instance = new EventInstance(instanceId, eventType, owner, participants);
        INSTANCES.put(instanceId, instance);
        
        // Actualizar índice inverso
        for (ServerPlayerEntity player : participants) {
            PLAYER_TO_INSTANCE.put(player.getUuid(), instanceId);
        }
        
        TOTAL_INSTANCES_CREATED.incrementAndGet();
        
        LOGGER.info("Created event instance: {} (type: {}, owner: {}, {} participants)", 
                   instanceId, eventType, owner.getName().getString(), participants.size());
        
        return instanceId;
    }
    
    /**
     * Obtiene una instancia por su UUID
     */
    public static EventInstance getInstance(UUID instanceId) {
        return INSTANCES.get(instanceId);
    }
    
    /**
     * Obtiene la instancia donde está un jugador (lookup O(1))
     */
    public static EventInstance getPlayerInstance(ServerPlayerEntity player) {
        UUID instanceId = PLAYER_TO_INSTANCE.get(player.getUuid());
        return instanceId != null ? INSTANCES.get(instanceId) : null;
    }
    
    /**
     * Obtiene todas las instancias activas (copia para evitar concurrent modification)
     */
    public static List<EventInstance> getAllInstances() {
        return new ArrayList<>(INSTANCES.values());
    }
    
    /**
     * Saca a un jugador de su instancia actual sin cancelar el evento
     */
    public static void exitPlayer(ServerPlayerEntity player) {
        UUID instanceId = PLAYER_TO_INSTANCE.remove(player.getUuid());
        if (instanceId == null) {
            LOGGER.warn("Player {} tried to exit but is not in any instance", player.getName().getString());
            return;
        }
        
        EventInstance instance = INSTANCES.get(instanceId);
        if (instance == null) return;
        
        synchronized (instance) {
            instance.removePlayer(player);
            
            // Restaurar jugador
            instance.restorePlayer(player);
            
            LOGGER.info("Player {} exited instance {}", player.getName().getString(), instanceId);
            
            // Auto-cleanup si ya no quedan jugadores
            if (instance.getAllPlayers().isEmpty()) {
                LOGGER.info("Instance {} is now empty, auto-cleaning", instanceId);
                cleanupInstance(instanceId);
            }
        }
    }
    
    /**
     * Detiene y limpia una instancia completa
     */
    public static void stopInstance(UUID instanceId) {
        EventInstance instance = INSTANCES.remove(instanceId);
        if (instance == null) {
            LOGGER.warn("Attempted to stop non-existent instance: {}", instanceId);
            return;
        }
        
        synchronized (instance) {
            instance.active = false;
            
            // Remover jugadores del índice
            for (ServerPlayerEntity player : instance.getAllPlayers()) {
                PLAYER_TO_INSTANCE.remove(player.getUuid());
            }
            
            // Cleanup async
            cleanupInstanceAsync(instance);
        }
        
        LOGGER.info("Stopped instance: {} (type: {})", instanceId, instance.eventType);
    }
    
    /**
     * Limpia una instancia (elimina estructuras, despawnea entidades, restaura jugadores)
     */
    public static void cleanupInstance(UUID instanceId) {
        EventInstance instance = INSTANCES.get(instanceId);
        if (instance == null) return;
        
        stopInstance(instanceId);
    }
    
    /**
     * Cleanup asíncrono de una instancia (no bloquea el main thread)
     */
    private static void cleanupInstanceAsync(EventInstance instance) {
        CLEANUP_EXECUTOR.submit(() -> {
            try {
                long startTime = System.nanoTime();
                
                // 1. Restaurar jugadores (main thread)
                instance.owner.getServer().execute(() -> {
                    for (ServerPlayerEntity player : instance.getAllPlayers()) {
                        instance.restorePlayer(player);
                    }
                });
                
                // 2. Despawnear entidades (main thread)
                if (!instance.spawnedEntities.isEmpty()) {
                    instance.owner.getServer().execute(() -> {
                        ServerWorld world = instance.owner.getServerWorld();
                        for (UUID entityUuid : instance.spawnedEntities) {
                            Entity entity = world.getEntity(entityUuid);
                            if (entity != null) {
                                entity.discard();
                            }
                        }
                    });
                }
                
                // 3. Eliminar estructuras (paralelo + batched)
                if (!instance.structures.isEmpty()) {
                    cleanupStructuresParallel(instance);
                }
                
                // 4. Limpiar memoria
                instance.cleanup();
                
                long duration = (System.nanoTime() - startTime) / 1_000_000; // ms
                TOTAL_INSTANCES_CLEANED.incrementAndGet();
                
                LOGGER.info("Cleaned up instance {} in {}ms (structures: {}, entities: {})", 
                           instance.instanceId, duration, instance.structures.size(), instance.spawnedEntities.size());
                
            } catch (Exception e) {
                LOGGER.error("Error cleaning up instance " + instance.instanceId, e);
            }
        });
    }
    
    /**
     * Limpia estructuras en paralelo usando ForkJoinPool
     */
    private static void cleanupStructuresParallel(EventInstance instance) {
        List<CompletableFuture<Void>> cleanupTasks = new ArrayList<>();
        
        for (Map.Entry<String, StructureData> entry : instance.structures.entrySet()) {
            StructureData structure = entry.getValue();
            
            CompletableFuture<Void> task = CompletableFuture.runAsync(() -> {
                // Calcular bloques a eliminar (CPU-intensive, en thread pool)
                List<BlockPos> blocksToRemove = calculateBlocksInRadius(structure.center, structure.radius);
                
                // Dividir en batches
                List<List<BlockPos>> batches = partitionList(blocksToRemove, BLOCK_BATCH_SIZE);
                
                // Eliminar en main thread por batches
                ServerWorld world = structure.world.get(); // WeakReference
                if (world != null) {
                    for (List<BlockPos> batch : batches) {
                        instance.owner.getServer().execute(() -> {
                            for (BlockPos pos : batch) {
                                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2); // Flag 2 = no notify neighbors
                            }
                        });
                        
                        // Pequeño delay entre batches para evitar lag spike
                        try {
                            Thread.sleep(5);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
                
                // Devolver lista al pool
                BLOCK_LIST_POOL.returnObject((List<BlockPos>) blocksToRemove);
                
            }, COMPUTE_POOL);
            
            cleanupTasks.add(task);
        }
        
        // Esperar a que todas las tareas terminen
        CompletableFuture.allOf(cleanupTasks.toArray(new CompletableFuture[0])).join();
    }
    
    /**
     * Calcula todos los bloques dentro de un radio (optimizado)
     */
    private static List<BlockPos> calculateBlocksInRadius(BlockPos center, int radius) {
        List<BlockPos> blocks = BLOCK_LIST_POOL.borrowObject();
        blocks.clear();
        
        int radiusSquared = radius * radius;
        
        // Iterar solo en el cubo delimitador, luego filtrar por distancia
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    // Optimización: usar distancia Manhattan primero (más rápido)
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) > radius * 1.5) {
                        continue;
                    }
                    
                    // Luego verificar distancia euclidiana cuadrada (evita sqrt)
                    int distSq = x * x + y * y + z * z;
                    if (distSq <= radiusSquared) {
                        blocks.add(center.add(x, y, z));
                    }
                }
            }
        }
        
        return blocks;
    }
    
    /**
     * Divide una lista en batches
     */
    private static <T> List<List<T>> partitionList(List<T> list, int batchSize) {
        List<List<T>> batches = new ArrayList<>();
        for (int i = 0; i < list.size(); i += batchSize) {
            batches.add(list.subList(i, Math.min(i + batchSize, list.size())));
        }
        return batches;
    }
    
    // ==================== STRUCTURE REGISTRATION ====================
    
    /**
     * Registra una estructura para cleanup posterior
     */
    public static void registerStructure(UUID instanceId, String name, BlockPos center, int radius, ServerWorld world) {
        EventInstance instance = INSTANCES.get(instanceId);
        if (instance == null) {
            LOGGER.warn("Cannot register structure for non-existent instance: {}", instanceId);
            return;
        }
        
        synchronized (instance.structures) {
            instance.structures.put(name, new StructureData(center, radius, world));
        }
        
        LOGGER.debug("Registered structure '{}' for instance {} (center: {}, radius: {})", 
                    name, instanceId, center, radius);
    }
    
    /**
     * Registra una entidad spawneada
     */
    public static void registerEntity(UUID instanceId, UUID entityUuid) {
        EventInstance instance = INSTANCES.get(instanceId);
        if (instance == null) return;
        
        synchronized (instance.spawnedEntities) {
            instance.spawnedEntities.add(entityUuid);
        }
    }
    
    // ==================== PLAYER BACKUP ====================
    
    /**
     * Guarda el estado actual de un jugador para restaurarlo después
     */
    public static void savePlayerBackup(UUID instanceId, ServerPlayerEntity player) {
        EventInstance instance = INSTANCES.get(instanceId);
        if (instance == null) return;
        
        synchronized (instance.playerBackups) {
            instance.playerBackups.put(player.getUuid(), PlayerBackupData.from(player));
        }
    }
    
    /**
     * Obtiene el backup de un jugador
     */
    public static PlayerBackupData getPlayerBackup(UUID instanceId, ServerPlayerEntity player) {
        EventInstance instance = INSTANCES.get(instanceId);
        if (instance == null) return null;
        
        return instance.playerBackups.get(player.getUuid());
    }
    
    // ==================== AUTO-CLEANUP TICK ====================
    
    /**
     * Llamar cada tick del servidor para auto-cleanup
     */
    public static void tick(MinecraftServer server) {
        tickCounter++;
        
        // Solo revisar cada segundo (20 ticks)
        if (tickCounter % CLEANUP_CHECK_INTERVAL != 0) {
            return;
        }
        
        Instant now = Instant.now();
        Iterator<Map.Entry<UUID, EventInstance>> iterator = INSTANCES.entrySet().iterator();
        
        while (iterator.hasNext()) {
            Map.Entry<UUID, EventInstance> entry = iterator.next();
            EventInstance instance = entry.getValue();
            
            // 1. Auto-cleanup si no quedan jugadores
            if (instance.getAllPlayers().isEmpty()) {
                LOGGER.info("Auto-cancelling abandoned event: {} (type: {})", 
                           instance.instanceId, instance.eventType);
                
                iterator.remove();
                cleanupInstanceAsync(instance);
                continue;
            }
            
            // 2. Timeout para instancias huérfanas
            long minutesAlive = Duration.between(instance.startTime, now).toMinutes();
            if (minutesAlive > ORPHAN_TIMEOUT_MINUTES && !instance.active) {
                LOGGER.warn("Force-cleaning orphaned instance: {} ({}min old, type: {})", 
                           instance.instanceId, minutesAlive, instance.eventType);
                
                iterator.remove();
                cleanupInstanceAsync(instance);
            }
        }
    }
    
    // ==================== SHUTDOWN ====================
    
    /**
     * Limpia todos los recursos al apagar el servidor
     */
    public static void shutdown() {
        LOGGER.info("Shutting down EventInstanceManager ({} active instances)", INSTANCES.size());
        
        // Detener todas las instancias
        for (UUID instanceId : new ArrayList<>(INSTANCES.keySet())) {
            stopInstance(instanceId);
        }
        
        // Shutdown thread pools
        COMPUTE_POOL.shutdown();
        CLEANUP_EXECUTOR.shutdown();
        
        try {
            if (!COMPUTE_POOL.awaitTermination(5, TimeUnit.SECONDS)) {
                COMPUTE_POOL.shutdownNow();
            }
            if (!CLEANUP_EXECUTOR.awaitTermination(5, TimeUnit.SECONDS)) {
                CLEANUP_EXECUTOR.shutdownNow();
            }
        } catch (InterruptedException e) {
            COMPUTE_POOL.shutdownNow();
            CLEANUP_EXECUTOR.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        LOGGER.info("EventInstanceManager shutdown complete (created: {}, cleaned: {})", 
                   TOTAL_INSTANCES_CREATED.get(), TOTAL_INSTANCES_CLEANED.get());
    }
    
    // ==================== STATS & DEBUG ====================
    
    /**
     * Obtiene estadísticas de rendimiento
     */
    public static String getStats() {
        return String.format(
            "EventInstanceManager Stats:\n" +
            "  Active Instances: %d\n" +
            "  Total Created: %d\n" +
            "  Total Cleaned: %d\n" +
            "  Players in Events: %d\n" +
            "  Compute Pool Active: %d\n" +
            "  Cleanup Queue Size: %d",
            INSTANCES.size(),
            TOTAL_INSTANCES_CREATED.get(),
            TOTAL_INSTANCES_CLEANED.get(),
            PLAYER_TO_INSTANCE.size(),
            COMPUTE_POOL.getActiveThreadCount(),
            ((ThreadPoolExecutor) CLEANUP_EXECUTOR).getQueue().size()
        );
    }
    
    // ==================== INNER CLASSES ====================
    
    /**
     * Representa una instancia de evento
     */
    public static class EventInstance {
        public final UUID instanceId;
        public final String eventType;
        public final ServerPlayerEntity owner;
        
        // Lock-free concurrent collections para mejor performance
        private final CopyOnWriteArrayList<ServerPlayerEntity> participants;
        private final CopyOnWriteArrayList<ServerPlayerEntity> spectators;
        
        public final ConcurrentHashMap<String, StructureData> structures;
        public final CopyOnWriteArrayList<UUID> spawnedEntities;
        public final ConcurrentHashMap<UUID, PlayerBackupData> playerBackups;
        
        public volatile boolean active;
        public final Instant startTime;
        
        public EventInstance(UUID instanceId, String eventType, ServerPlayerEntity owner, List<ServerPlayerEntity> participants) {
            this.instanceId = instanceId;
            this.eventType = eventType;
            this.owner = owner;
            this.participants = new CopyOnWriteArrayList<>(participants);
            this.spectators = new CopyOnWriteArrayList<>();
            this.structures = new ConcurrentHashMap<>();
            this.spawnedEntities = new CopyOnWriteArrayList<>();
            this.playerBackups = new ConcurrentHashMap<>();
            this.active = true;
            this.startTime = Instant.now();
        }
        
        public List<ServerPlayerEntity> getParticipants() {
            return new ArrayList<>(participants);
        }
        
        public List<ServerPlayerEntity> getSpectators() {
            return new ArrayList<>(spectators);
        }
        
        public List<ServerPlayerEntity> getAllPlayers() {
            List<ServerPlayerEntity> all = new ArrayList<>(participants);
            all.addAll(spectators);
            return all;
        }
        
        public void addParticipant(ServerPlayerEntity player) {
            participants.add(player);
            PLAYER_TO_INSTANCE.put(player.getUuid(), instanceId);
        }
        
        public void addSpectator(ServerPlayerEntity player) {
            spectators.add(player);
            PLAYER_TO_INSTANCE.put(player.getUuid(), instanceId);
        }
        
        public void removePlayer(ServerPlayerEntity player) {
            participants.remove(player);
            spectators.remove(player);
        }
        
        public void broadcast(String message) {
            Text text = Text.literal(message).formatted(Formatting.YELLOW);
            for (ServerPlayerEntity player : getAllPlayers()) {
                player.sendMessage(text, false);
            }
        }
        
        public void broadcast(Text text) {
            for (ServerPlayerEntity player : getAllPlayers()) {
                player.sendMessage(text, false);
            }
        }
        
        /**
         * Restaura un jugador a su estado original
         */
        public void restorePlayer(ServerPlayerEntity player) {
            PlayerBackupData backup = playerBackups.get(player.getUuid());
            if (backup == null) {
                LOGGER.warn("No backup data for player {}", player.getName().getString());
                return;
            }
            
            try {
                // Teleport
                player.teleport(
                    backup.world,
                    backup.position.x,
                    backup.position.y,
                    backup.position.z,
                    backup.yaw,
                    backup.pitch
                );
                
                // Gamemode
                player.changeGameMode(backup.gameMode);
                
                // Health & Hunger
                player.setHealth(backup.health);
                player.getHungerManager().setFoodLevel((int) backup.hunger);
                
                // Clear effects
                player.clearStatusEffects();
                
                LOGGER.debug("Restored player {} to backup state", player.getName().getString());
                
            } catch (Exception e) {
                LOGGER.error("Error restoring player " + player.getName().getString(), e);
            }
        }
        
        /**
         * Limpia la memoria de esta instancia
         */
        public void cleanup() {
            participants.clear();
            spectators.clear();
            structures.clear();
            spawnedEntities.clear();
            playerBackups.clear();
        }
    }
    
    /**
     * Datos de una estructura registrada
     */
    public static class StructureData {
        public final BlockPos center;
        public final int radius;
        public final WeakReference<ServerWorld> world; // WeakReference para evitar memory leaks
        
        public StructureData(BlockPos center, int radius, ServerWorld world) {
            this.center = center;
            this.radius = radius;
            this.world = new WeakReference<>(world);
        }
    }
    
    /**
     * Backup del estado de un jugador
     */
    public static class PlayerBackupData {
        public final Vec3d position;
        public final float yaw;
        public final float pitch;
        public final GameMode gameMode;
        public final float health;
        public final float hunger;
        public final ServerWorld world;
        
        public PlayerBackupData(Vec3d position, float yaw, float pitch, GameMode gameMode, 
                               float health, float hunger, ServerWorld world) {
            this.position = position;
            this.yaw = yaw;
            this.pitch = pitch;
            this.gameMode = gameMode;
            this.health = health;
            this.hunger = hunger;
            this.world = world;
        }
        
        public static PlayerBackupData from(ServerPlayerEntity player) {
            return new PlayerBackupData(
                player.getPos(),
                player.getYaw(),
                player.getPitch(),
                player.interactionManager.getGameMode(),
                player.getHealth(),
                player.getHungerManager().getFoodLevel(),
                player.getServerWorld()
            );
        }
    }
    
    /**
     * Object pool para reutilizar objetos y reducir GC pressure
     */
    private static class ObjectPool<T> {
        private final ConcurrentLinkedQueue<T> pool;
        private final java.util.function.Supplier<T> factory;
        private final int maxSize;
        
        public ObjectPool(java.util.function.Supplier<T> factory, int maxSize) {
            this.pool = new ConcurrentLinkedQueue<>();
            this.factory = factory;
            this.maxSize = maxSize;
        }
        
        public T borrowObject() {
            T obj = pool.poll();
            return obj != null ? obj : factory.get();
        }
        
        public void returnObject(T obj) {
            if (pool.size() < maxSize) {
                if (obj instanceof List) {
                    ((List<?>) obj).clear();
                }
                pool.offer(obj);
            }
        }
    }
}
