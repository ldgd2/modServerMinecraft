package com.ldgd2.masterbridge.controllers;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.GameMode;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.*;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.ldgd2.masterbridge.events.WaveManager;
import java.util.Set;

import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class CinematicDirector {

    private static final AtomicBoolean isCinematicRunning = new AtomicBoolean(false);
    private static volatile String currentCinematicName = "";

    public static void init(MinecraftServer server) {
        // Register Tick Event for smooth camera movement
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> CameraEngine.onTick());
    }

    public static String getCurrentCinematicName() {
        return currentCinematicName;
    }

    public static java.util.Map<String, Boolean> getActiveCinematics() {
        java.util.Map<String, Boolean> cinematics = new java.util.HashMap<>();
        if (isCinematicRunning.get()) {
            cinematics.put(currentCinematicName, true);
        }
        return cinematics;
    }

    public static void stopCurrentEvent(ServerPlayerEntity player) {
        boolean wasRunning = isCinematicRunning.getAndSet(false);
        currentCinematicName = "";
        CameraEngine.clearTasks();
        
        if (wasRunning) {
            player.sendMessage(Text.literal("⏹ Deteniendo escena cinemática...").formatted(Formatting.YELLOW), false);
        }
        
        // Detener eventos de oleadas (WaveManager) y PvP
        WaveManager.stopEvents(player.getServer());
        com.ldgd2.masterbridge.events.SpecialEventManager.stopEvent((ServerWorld)player.getWorld());
        
        player.sendMessage(Text.literal("✔ Eventos detenidos.").formatted(Formatting.GREEN, Formatting.BOLD), true);
        player.getServer().execute(() -> {
            player.changeGameMode(GameMode.SURVIVAL);
            if (player.getCameraEntity() != player) {
                player.setCameraEntity(player);
            }
        });
    }

    // --- ENRUTADOR DE CINEMÁTICAS ---
    public static void playEventCinematic(String type, ServerPlayerEntity player, int difficulty) {
        playEventCinematic(type, java.util.Collections.singletonList(player), difficulty, 5, false, java.util.Collections.emptyList());
    }
    
    public static void playEventCinematic(String type, ServerPlayerEntity player, int difficulty, int waves) {
        playEventCinematic(type, java.util.Collections.singletonList(player), difficulty, waves, false, java.util.Collections.emptyList());
    }

    public static void playEventCinematic(String type, ServerPlayerEntity host, int difficulty, int waves, boolean trollMode, java.util.List<String> participantsNames) {
        // Resolve names to entities
        List<ServerPlayerEntity> participants = new java.util.ArrayList<>();
        if (participantsNames == null || participantsNames.isEmpty()) {
            participants.add(host);
        } else {
             for(String name : participantsNames) {
                 ServerPlayerEntity p = host.getServer().getPlayerManager().getPlayer(name);
                 if (p != null) participants.add(p);
             }
             // Ensure host is in if list was provided but didn't include host explicitly? 
             // Usually better to trust the list. If list empty effectively, add host.
             if (participants.isEmpty()) participants.add(host);
        }
        playEventCinematic(type, participants, difficulty, waves, trollMode, java.util.Collections.emptyList());
    }

    public static void playEventCinematic(String type, List<ServerPlayerEntity> participants, int difficulty, int waves, boolean trollMode, java.util.List<String> schizoTargets) {
        if (isCinematicRunning.get()) {
            // Notify just the host or first player
            if (!participants.isEmpty()) participants.get(0).sendMessage(Text.literal("Ya hay una escena en curso.").formatted(Formatting.RED), false);
            return;
        }
        
        if (participants == null || participants.isEmpty()) return;
        
        isCinematicRunning.set(true);
        currentCinematicName = type;
        
        ServerPlayerEntity host = participants.get(0);

        new Thread(() -> {
            try {
                if (!isCinematicRunning.get()) return; 
                host.getServer().execute(() -> {
                    Text loadingDetails = Text.literal("🎬 Cargando escena para " + participants.size() + " jugadores...").formatted(Formatting.GRAY);
                    for(ServerPlayerEntity p : participants) {
                        p.sendMessage(loadingDetails, true);
                        p.playSound(SoundEvents.UI_TOAST_IN, 1f, 1f);
                    }
                });
                
                // DELEGATE TO CHOREOGRAPHY CLASS
                // DELEGATE TO CHOREOGRAPHY CLASS VIA REFLECTION TO AVOID CIRCULAR DEPENDENCY
                try {
                    Class<?> scenesClass = Class.forName("com.ldgd2.masterbridge.cinematic.CinematicScenes");
                    // Update reflection signature: String, List, int, int, boolean, List
                    java.lang.reflect.Method playMethod = scenesClass.getMethod("playScene", String.class, List.class, int.class, int.class, boolean.class, java.util.List.class);
                    playMethod.invoke(null, type, participants, difficulty, waves, trollMode, schizoTargets);
                } catch (Exception e) {
                    host.sendMessage(Text.literal("Error launching scene: " + e.getMessage()).formatted(Formatting.RED), false);
                    e.printStackTrace();
                    stopCurrentEvent(host);
                }
                
            } catch (Exception e) {
                e.printStackTrace();
                stopCurrentEvent(host);
            }
        }).start();
    }
    
    public static void finishCinematic() {
        isCinematicRunning.set(false);
    }

    // =================================================================================
    // 🎥 ADVANCED CAMERA ENGINE (TICK BASED)
    // =================================================================================
    public static class CameraEngine {
        public enum Effect { NONE, HANDHELD, VIBRATION, STEADICAM, BODYCAM, SUSPENSE, IMPACT, HEARTBEAT, DRONE }
        
        // Task to be executed per tick
        private static class CameraTask {
            final Entity camera;
            final List<ServerPlayerEntity> viewers;
            final Vec3d startPos, endPos, startLook, endLook;
            final long totalTicks;
            final Effect effect;
            long currentTick = 0;
            final CountDownLatch completionLatch;

            public CameraTask(Entity camera, List<ServerPlayerEntity> viewers, Vec3d startPos, Vec3d endPos, Vec3d startLook, Vec3d endLook, long durationMs, Effect effect, CountDownLatch latch) {
                this.camera = camera;
                this.viewers = viewers;
                this.startPos = startPos;
                this.endPos = endPos;
                this.startLook = startLook;
                this.endLook = endLook;
                this.totalTicks = durationMs / 50; // 50ms per tick
                this.effect = effect;
                this.completionLatch = latch;
            }
        }

        private static final Queue<CameraTask> activeTasks = new ConcurrentLinkedQueue<>();

        public static void clearTasks() {
            while(!activeTasks.isEmpty()) {
                CameraTask task = activeTasks.poll();
                if(task != null && task.completionLatch != null) task.completionLatch.countDown();
            }
        }

        public static void onTick() {
            Iterator<CameraTask> it = activeTasks.iterator();
            while (it.hasNext()) {
                CameraTask task = it.next();
                
                if (!task.camera.isAlive() || task.currentTick >= task.totalTicks || !isCinematicRunning.get()) {
                    task.completionLatch.countDown();
                    it.remove();
                    continue;
                }

                // Logic
                double t = (double) task.currentTick / task.totalTicks;
                double smoothT = easeInOutCubic(t);

                Vec3d curPos = task.startPos.lerp(task.endPos, smoothT);
                Vec3d curLook = task.startLook.lerp(task.endLook, smoothT);

                // Effects
                double time = System.currentTimeMillis() / 1000.0;
                double noiseOffset = task.camera.getId(); 

                if (task.effect == Effect.HANDHELD || task.effect == Effect.BODYCAM) {
                    double swayX = Math.sin(time * 1.5 + noiseOffset) * 0.15; 
                    double swayY = Math.cos(time * 3.0 + noiseOffset) * 0.1;
                    curPos = curPos.add(swayX, swayY, 0);
                    
                    if (task.effect == Effect.BODYCAM) {
                        // Jerky rotation noise
                         curLook = curLook.add((Math.random()-0.5)*0.3, (Math.random()-0.5)*0.3, (Math.random()-0.5)*0.3);
                    }
                } else if (task.effect == Effect.VIBRATION || task.effect == Effect.IMPACT) {
                    double intensity = (task.effect == Effect.IMPACT) ? 1.2 : 0.3;
                    curPos = curPos.add((Math.random()-0.5)*intensity, (Math.random()-0.5)*intensity, (Math.random()-0.5)*intensity);
                } else if (task.effect == Effect.HEARTBEAT) {
                    // Zoom bounce? Not easily possible without FOV. Simple subtle shake.
                    double beat = Math.abs(Math.sin(time * Math.PI * 2)); // 1 beat per sec
                    if (beat > 0.8) {
                        curPos = curPos.add(0, (Math.random() - 0.5) * 0.2, 0);
                    }
                }

                // Calculate Rotation
                double dx = curLook.x - curPos.x;
                double dy = curLook.y - curPos.y;
                double dz = curLook.z - curPos.z;
                double dist = Math.sqrt(dx*dx + dz*dz);
                float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
                float pitch = (float) Math.toDegrees(-Math.atan2(dy, dist));

                // Apply
                task.camera.teleport((ServerWorld)task.camera.getWorld(), curPos.x, curPos.y, curPos.z, Set.of(), yaw, pitch);
                
                // Force viewers
                for(ServerPlayerEntity v : task.viewers) {
                    if (v.getCameraEntity() != task.camera) v.setCameraEntity(task.camera);
                }

                task.currentTick++;
            }
        }
        
        // Blocking Move (Called from Orchestrator Thread)
        public static void moveCameraEntity(Entity camera, List<ServerPlayerEntity> viewers, Vec3d startPos, Vec3d endPos, Vec3d lookAtStart, Vec3d lookAtEnd, long durationMs, Effect effect) throws InterruptedException {
            if (durationMs < 50) return;
            CountDownLatch latch = new CountDownLatch(1);
            activeTasks.add(new CameraTask(camera, viewers, startPos, endPos, lookAtStart, lookAtEnd, durationMs, effect, latch));
            latch.await(); // Blocks until tick loop finishes this task
        }

        public static void moveCamera(ServerPlayerEntity player, Vec3d startPos, Vec3d endPos, Vec3d lookAtStart, Vec3d lookAtEnd, long durationMs, Effect effect) throws InterruptedException {
             Entity cam = player.getCameraEntity();
             // If player is not viewing an armorstand, we might need a temp one, but usually this is called with scene context.
             // Fallback: If player is their own camera, we can't 'move' them smoothly without teleporting which is jerky for player.
             // We assume scene logic spawns camera first.
             moveCameraEntity(cam, List.of(player), startPos, endPos, lookAtStart, lookAtEnd, durationMs, effect);
        }

        // Spawn invisible camera entity
        public static Entity spawnCamera(ServerWorld world, Vec3d pos, float yaw, float pitch) {
            ArmorStandEntity camera = EntityType.ARMOR_STAND.create(world);
            camera.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, pitch);
            camera.setInvisible(true);
            camera.setNoGravity(true);
            camera.setInvulnerable(true);
            world.spawnEntity(camera);
            return camera;
        }

        private static double easeInOutCubic(double x) {
            return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
        }
    }

    // --- MOVED TO CinematicScenes.java ---
}