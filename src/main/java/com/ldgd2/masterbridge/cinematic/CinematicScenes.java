package com.ldgd2.masterbridge.cinematic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.ldgd2.masterbridge.controllers.CinematicDirector;
import com.ldgd2.masterbridge.events.WaveManager;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.BlazeEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

public class CinematicScenes {

    private static boolean currentTrollMode = false;
    private static List<String> currentSchizoTargets = Collections.emptyList();

    public static void playScene(String type, List<ServerPlayerEntity> participants, int difficulty, int waves, boolean trollMode, List<String> schizoTargets) {
        currentTrollMode = trollMode;
        currentSchizoTargets = schizoTargets != null ? schizoTargets : Collections.emptyList();
        
        if (participants == null || participants.isEmpty()) return;
        ServerPlayerEntity host = participants.get(0); // For error reporting

        try {
            switch (type.toLowerCase()) {
                case "invasion":
                    sceneInvasion(participants, difficulty, waves);
                    break;
                case "apocalypse":
                    sceneApocalypse(participants, difficulty, waves);
                    break;
                case "wildanimals":
                case "animalessalvajes":
                case "animal":
                    sceneWildAnimal(participants, difficulty, waves);
                    break;
                case "meteor":
                    sceneMeteor(participants, difficulty, waves);
                    break;
                case "darkness":
                    sceneDarkness(participants, difficulty, waves);
                    break;
                case "chicken":
                    sceneChicken(participants, difficulty, waves);
                    break;
                case "anvil":
                    sceneAnvil(participants, difficulty, waves);
                    break;
                default:
                    host.sendMessage(Text.literal("Cinemática no encontrada: " + type).formatted(Formatting.RED), false);
                    CinematicDirector.finishCinematic();
            }
        } catch (Exception e) {
            e.printStackTrace();
            CinematicDirector.stopCurrentEvent(host);
        }
    }

    private static void playDisturbedSound(List<ServerPlayerEntity> players, SoundEvent sound, float volume, float pitch) {
        for(ServerPlayerEntity p : players) p.playSound(sound, volume, pitch);
    }
    
    private static void playSound(List<ServerPlayerEntity> players, SoundEvent sound, float volume, float pitch) {
        for(ServerPlayerEntity p : players) p.playSound(sound, volume, pitch);
    }

    private static void playSound(List<ServerPlayerEntity> players, RegistryEntry<SoundEvent> soundEntry, float volume, float pitch) {
        for(ServerPlayerEntity p : players) p.playSound(soundEntry.value(), volume, pitch);
    }


    // --- HELPER: Spawn Player Clone that Animates ---
    private static void spawnPlayerClones(ServerWorld world, List<ServerPlayerEntity> players, List<LivingEntity> actors) {
        for(ServerPlayerEntity player : players) {
            spawnSingleClone(world, player, actors);
        }
    }

    private static void spawnSingleClone(ServerWorld world, ServerPlayerEntity player, List<LivingEntity> actors) {
        // Create a "fake" player using a Zombie/Skeleton with player head + armor
        // Why? Creating an actual ServerPlayerEntity copy is complex (Network checks).
        // Using a Humanoid mob is easier for cinematics.
        
        net.minecraft.entity.mob.ZombieEntity clone = new net.minecraft.entity.mob.ZombieEntity(EntityType.ZOMBIE, world);
        clone.setCustomName(player.getName());
        clone.setCustomNameVisible(true);
        clone.setBaby(false);
        clone.setAiDisabled(true); // We will animate manually
        clone.setSilent(true);
        
        // Equipment
        clone.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD));
        clone.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST));
        clone.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS));
        clone.equipStack(net.minecraft.entity.EquipmentSlot.FEET, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET));
        clone.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.MAINHAND));
        clone.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.OFFHAND));
        
        clone.setPosition(player.getX(), player.getY(), player.getZ());
        clone.setYaw(player.getYaw());
        clone.setPitch(player.getPitch());
        clone.setHeadYaw(player.getYaw());
        
        world.spawnEntity(clone);
        actors.add(clone);
        
        // Animation Thread for this clone
        new Thread(() -> {
            try {
                java.util.Random rand = new java.util.Random();
                while(clone.isAlive() && !clone.isRemoved()) {
                    if (world.getServer() == null) break;
                    
                    world.getServer().execute(() -> {
                         // Random Look
                         if (rand.nextFloat() < 0.1f) {
                             float newYaw = player.getYaw() + (rand.nextFloat() * 60 - 30);
                             clone.setYaw(newYaw);
                             clone.setHeadYaw(newYaw);
                         }
                         // Random Swing
                         if (rand.nextFloat() < 0.05f) {
                             clone.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                         }
                         // Random Sneak
                         // Zombie sneak is hard to force without data tracker, usually NMS. 
                         // Ignoring sneak for now to avoid complexity.
                    });
                    Thread.sleep(100);
                }
            } catch (Exception e) {}
        }).start();
    }

    // --- INVASIÓN (Enhanced Choreography) ---
    // --- INVASIÓN (Enhanced Choreography) ---
    private static void sceneInvasion(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0); // Host
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        server.execute(() -> {
             // Music & Atmosphere
             playSound(participants, SoundEvents.MUSIC_DISC_PRECIPICE.value(), 1f, 1f);
             world.setTimeOfDay(18000); // Midnight
             
             spawnPlayerClones(world, participants, actors);

             for(ServerPlayerEntity p : participants) {
                 p.changeGameMode(GameMode.SPECTATOR);
                 p.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, p.getYaw(), p.getPitch());
                 
                 // Titles
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("🧟 THE INVASION 🧟").formatted(Formatting.DARK_GREEN, Formatting.BOLD)));
                 p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("They are coming...").formatted(Formatting.GRAY)));
             }
        });

        // 1. Establish: Quiet Village (Orbit)
        Vec3d cam1Start = centerPos.add(10, 5, 10);
        Vec3d cam1End = centerPos.add(-10, 3, 10);
        
        final Entity[] cameraRef = new Entity[1];
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, cam1Start, 0, 0);
            for(ServerPlayerEntity p : participants) p.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(50);
        
        CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, cam1Start, cam1End, centerPos, centerPos, 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);

        // 2. Build Up: Noise & Shake
        server.execute(() -> {
             playSound(participants, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1f, 0.5f);
             // Campfire smoke for "burning"
             world.spawnParticles(net.minecraft.particle.ParticleTypes.CAMPFIRE_COSY_SMOKE, centerPos.x+5, centerPos.y, centerPos.z+5, 20, 2, 2, 2, 0.1);
        });
        Thread.sleep(1000);

        // 3. The Breach: Explosion + SlowMo + Shake
        server.execute(() -> {
             playSound(participants, SoundEvents.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
             world.spawnParticles(net.minecraft.particle.ParticleTypes.EXPLOSION, centerPos.x-5, centerPos.y+1, centerPos.z-5, 3, 1, 1, 1, 0.1);
             applySelectiveSlowMotion(participants, actors);
        });
        
        Vec3d cam2Start = centerPos.add(-5, 1, -5);
        Vec3d cam2End = centerPos.add(-4, 1, -2); // Shake movement
        CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, cam2Start, cam2End, centerPos, centerPos, 2000, CinematicDirector.CameraEngine.Effect.IMPACT);

        // 4. Reveal: Horde Spawn in distance (Visual only)
        server.execute(() -> {
            for(int i=0; i<10; i++) {
                ZombieEntity z = EntityType.ZOMBIE.create(world);
                Vec3d pos = findSafeSpawnPos(world, centerPos, 15);
                z.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
                world.spawnEntity(z);
                
                // Add to actors to clean up
                actors.add(z);
            }
             for(ServerPlayerEntity p : participants) {
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("").formatted(Formatting.RESET)));
                 p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("DEFEND YOURSELF").formatted(Formatting.RED, Formatting.BOLD)));
             }
             playSound(participants, SoundEvents.ENTITY_ZOMBIE_AMBIENT, 1f, 0.5f);
        });
        
        startGame(participants, cameraRef[0], actors, "¡LA HORDA!", "invasion", difficulty, waves, originalPos);
    }



    // --- APOCALIPSIS (Enhanced Choreography) ---
    // --- APOCALIPSIS (Enhanced Choreography) ---
    private static void sceneApocalypse(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0);
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        // Setup Safe Position
        Vec3d safePos = findSafeSpawnPos(world, player.getPos(), 0); // Player pos
        final Vec3d originalPos = player.getPos();

        // 0. SETUP: Rain & Fog by weather
        server.execute(() -> { 
            world.setWeather(0, 6000, true, true); // Rain
            
            spawnPlayerClones(world, participants, actors);
            
            for(ServerPlayerEntity p : participants) {
                p.changeGameMode(GameMode.SPECTATOR);
                p.teleport(world, originalPos.x, originalPos.y + 0.5, originalPos.z, p.getYaw(), p.getPitch());
            }
            
            // Spawn Enemies at distance (30-40 blocks)
            double angle = Math.toRadians(player.getYaw() + 180); // Behind/Front direction logic? Let's spawn in front of where player was looking.
            double spawnX = originalPos.x + 35 * -Math.sin(angle);
            double spawnZ = originalPos.z + 35 * Math.cos(angle);
            Vec3d enemySpawn = findSafeSpawnPos(world, new Vec3d(spawnX, originalPos.y, spawnZ), 5);
            
            EntityType[] types = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.WITHER_SKELETON};
            for(int i=0; i<15; i++) {
                Entity e = types[i % types.length].create(world);
                if (e instanceof LivingEntity) {
                    e.refreshPositionAndAngles(enemySpawn.x + (Math.random()*10-5), enemySpawn.y, enemySpawn.z + (Math.random()*10-5), (float)Math.toDegrees(angle)+180, 0);
                    world.spawnEntity(e);
                    actors.add((LivingEntity)e);
                }
            }
            applySelectiveSlowMotion(participants, actors);
        });
        
        // Initialize Camera
        final Entity[] cameraRef = new Entity[1];
        server.execute(() -> {
             cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, originalPos.add(0, 20, 0), 0, 90);
             for(ServerPlayerEntity p : participants) p.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(100);
        Entity camera = cameraRef[0];
        if (camera == null) return;

        // --- SHOT 1: Top-Down Spiral (0-5s) ---
        // Spiraling down to eye level
        // Spiraling down to eye level
        // Hard to do perfect spiral with linear lerp, but we can approximate "Dizzying Drop"
        Vec3d highPos = originalPos.add(0, 10, 0); // Lower initial height
        Vec3d eyePos = originalPos.add(0, 1.6, 0);
        
        playDisturbedSound(participants, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f);
        // We use a custom effect or simple rotation? 'SUSPENSE' effect adds some float.
        // To do a real spiral we'd need more points, let's do a fast twisting drop.
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, highPos, eyePos, originalPos, originalPos.add(5,0,0), 5000, CinematicDirector.CameraEngine.Effect.SUSPENSE);

        // Turn head reaction (Player logic simulated by camera looking north suddenly)
        server.execute(() -> {
             for(ServerPlayerEntity p : participants) {
                 p.setYaw(0); // Face North
                 p.setPitch(0);
             }
        });

        // --- SHOT 2: Over-The-Shoulder Reveal (5-10s) ---
        // Camera behind right shoulder
        // Camera behind right shoulder (Lower)
        Vec3d shoulderPos = originalPos.add(-0.5, 1.4, -0.5); // Roughly behind/side
        Vec3d distantLookVec = safePos.add(35 * -Math.sin(Math.toRadians(180)), 1, 35 * Math.cos(Math.toRadians(180))); // Look at enemies

        
        // Lightning Effect
        server.execute(() -> {
             net.minecraft.entity.LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(world);
             lightning.refreshPositionAfterTeleport(distantLookVec.x, distantLookVec.y, distantLookVec.z);
             lightning.setCosmetic(true); // Don't burn valid loot/entities if possible
             world.spawnEntity(lightning);
        });
        
        // Move focus from Player Back -> Enemies (Rack Focus simulated by move)
        // We stay static on position, move look target
        playDisturbedSound(participants, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.8f);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, shoulderPos, shoulderPos, originalPos.add(0,1.5,0), distantLookVec, 5000, CinematicDirector.CameraEngine.Effect.HANDHELD);

        // --- SHOT 3: Low Angle Handheld (10-15s) ---
        // Knee height looking up
        Vec3d lowPos = originalPos.add(1, 0.5, 1);
        Vec3d lookUp = originalPos.add(0, 1.8, 0); // Look at player face
        
        server.execute(() -> {
            // SFX: Crossbow load / Sword draw
            playSound(participants, SoundEvents.ITEM_CROSSBOW_LOADING_START.value(), 1f, 0.8f);
        });
        
        // Heavy handheld shake
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, lowPos, lowPos, lookUp, lookUp, 4500, CinematicDirector.CameraEngine.Effect.HANDHELD);
        
        // Fade out black? (Next step starts game which snaps view back)
        
        startGame(participants, camera, actors, "¡EL APOCALIPSIS!", "apocalypse", difficulty, waves, originalPos);
    }

    // --- ANIMALES SALVAJES (The Predator of the Prairie) ---
    private static void sceneWildAnimal(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0);
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        Vec3d safePos = findSafeSpawnPos(world, player.getPos(), 10);
        final Vec3d originalPos = player.getPos();

        // --- SCENE 1: The Grazing (Establish) ---
        // Sunrise (23000), Long Shot
        server.execute(() -> {
             world.setTimeOfDay(23000); 
             
             spawnPlayerClones(world, participants, actors);

             for(ServerPlayerEntity p : participants) {
                 p.changeGameMode(GameMode.SPECTATOR);
                 p.teleport(world, originalPos.x, originalPos.y + 0.5, originalPos.z, p.getYaw(), p.getPitch());
             }
             
             CowEntity cow = EntityType.COW.create(world); 
             cow.refreshPositionAndAngles(safePos.x, safePos.y, safePos.z, 0, 0);
             world.spawnEntity(cow);
             actors.add(cow);
        });
        
        // Hiding in grass (Low camera)
        Vec3d cowPos = safePos;
        Vec3d camStart1 = safePos.add(8, 0.5, 8); // Far away
        final Entity[] cameraRef = new Entity[1];
        
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart1, 0, 0);
            for(ServerPlayerEntity p : participants) p.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        // Static spying shot
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camStart1, camStart1.add(0.5, 0, 0.5), cowPos, cowPos, 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 2: The Stare (Crash Zoom) ---
        // Fast move in
        Vec3d camFace = cowPos.add(0.8, 0.5, 0.8); // Very close to face
        
        server.execute(() -> {
             LivingEntity cow = actors.get(0);
             cow.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, camFace);
             // "Vine Boom" sound
             playSound(participants, SoundEvents.BLOCK_ANVIL_LAND, 1f, 2f);
        });
        
        // Super fast move (Crash Zoom simulation)
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camStart1, camFace, cowPos, cowPos, 200, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 3: The Scream (Demonic) ---
        server.execute(() -> {
             playSound(participants, SoundEvents.ENTITY_COW_HURT, 10f, 0.5f); // Demonic Pitch
        });
        Thread.sleep(1000); // Static stare


        // --- SCENE 4: The Charge (SlowMo) ---
        Vec3d camEndRun = camFace.add(5, 1, 5); // Dolly Out backwards
        
        server.execute(() -> {
             CowEntity cow = (CowEntity) actors.get(0);
             cow.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 100, 4, false, false));
             
             // Lure it to camera end pos
             VillagerEntity bait = EntityType.VILLAGER.create(world);
             bait.refreshPositionAndAngles(camEndRun.x, camEndRun.y, camEndRun.z, 0, 0);
             bait.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.INVISIBILITY, 100, 0, false, false));
             bait.setAiDisabled(true);
             world.spawnEntity(bait);
             
             cow.getNavigation().startMovingTo(bait, 2.0);
             
             applySelectiveSlowMotion(participants, actors);
        });

        // Dust Particles Loop
        Thread particleThread = new Thread(() -> {
            try {
                for(int i=0; i<30; i++) { // 3 seconds approx
                    if(!world.getPlayers().contains(player)) break;
                    server.execute(() -> {
                         if (!actors.isEmpty()) {
                             Entity c = actors.get(0);
                             world.spawnParticles(net.minecraft.particle.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, c.getX(), c.getY(), c.getZ(), 5, 0.5, 0.1, 0.5, 0.05);
                         }
                    });
                    Thread.sleep(100);
                }
            } catch(Exception ignored){}
        });
        particleThread.start();

        // Dolly Out
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camFace, camEndRun, cowPos, cowPos, 3000, CinematicDirector.CameraEngine.Effect.VIBRATION);


        // --- SCENE 5: The Cut ---
        server.execute(() -> {
            for(ServerPlayerEntity p : participants) {
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
            }
        });
        Thread.sleep(500);

        startGame(participants, camera, actors, "¡CUIDADO CON LA VACA!", "wildanimals", difficulty, waves, originalPos);
    }

    // --- METEOR (The Judgement of Fire) ---
    private static void sceneMeteor(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0);
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        // 0. SETUP: Gamerules & Time
        server.execute(() -> {
             world.getGameRules().get(net.minecraft.world.GameRules.DO_FIRE_TICK).set(false, server);
             world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_GRIEFING).set(false, server);
             world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_GRIEFING).set(false, server);
             // Random Time
             world.setTimeOfDay((long)(Math.random() * 24000));
             world.setWeather(6000, 0, false, false); // Clear Weather

             spawnPlayerClones(world, participants, actors);

             for(ServerPlayerEntity p : participants) {
                 p.changeGameMode(GameMode.SPECTATOR);
                 p.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, p.getYaw(), p.getPitch());
             }
        });

        // --- SCENE 1: The Signal (Low Angle) ---
        Vec3d camLow1 = centerPos.add(0, 0.5, 0); 
        Vec3d lookSky = centerPos.add(0, 20, 0);
        
        final Entity[] cameraRef = new Entity[1];
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camLow1, 0, -90); // Looking UP
            for(ServerPlayerEntity p : participants) p.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        // Static shot looking up
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camLow1, camLow1, lookSky, lookSky, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 2: The Bombardment (Wide Shot) ---
        Vec3d camWide2 = centerPos.add(15, 6, 15); // Lower Orbit
        
        // Bombardment Loop (Async)
        Thread bombardment = new Thread(() -> {
             try {
                 for(int i=0; i<15; i++) { // 15 fireballs
                     server.execute(() -> {
                         net.minecraft.entity.projectile.SmallFireballEntity fireball = new net.minecraft.entity.projectile.SmallFireballEntity(world, null, new Vec3d(centerPos.x + (Math.random()*10-5), centerPos.y, centerPos.z + (Math.random()*10-5)));
                         fireball.refreshPositionAndAngles(centerPos.x + (Math.random()*20-10), centerPos.y + 20, centerPos.z + (Math.random()*20-10), 0, 90);
                         // Manual motion vector to hit ground
                         fireball.setVelocity(0, -2.0, 0);
                         world.spawnEntity(fireball);
                     });
                     Thread.sleep(200);
                 }
             } catch(Exception ignored){}
        });
        bombardment.start();
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camWide2, camWide2, centerPos, centerPos, 4000, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 3: The Invasion (Handheld Shake) ---
        // Spawn Blazes on impact points (Simulated)
        server.execute(() -> {
             for(int i=0; i<5; i++) {
                 BlazeEntity blaze = EntityType.BLAZE.create(world);
                 Vec3d spawn = findSafeSpawnPos(world, centerPos, 10);
                 blaze.refreshPositionAndAngles(spawn.x, spawn.y, spawn.z, 0, 0);
                 world.spawnEntity(blaze);
                 actors.add(blaze);
                 
                 // Add fire at their feet manually since doFireTick is false but we want visual fire
                 BlockPos bp = new BlockPos((int)spawn.x, (int)spawn.y, (int)spawn.z);
                 if (world.getBlockState(bp).isAir()) world.setBlockState(bp, net.minecraft.block.Blocks.FIRE.getDefaultState());
             }
        });

        Vec3d camShake3 = centerPos.add(5, 1.5, 5);
        // Chaotic move
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camShake3, centerPos.add(-5,1.5,-5), centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 4: The Chaos (Tracking + SlowMo) ---
        server.execute(() -> {
             applySelectiveSlowMotion(participants, actors);
             playSound(participants, SoundEvents.ENTITY_BLAZE_SHOOT, 10f, 0.5f); // Deep pitch
        });
        
        Vec3d trackStart = centerPos.add(10, 2, 0);
        Vec3d trackEnd = centerPos.add(-10, 2, 0);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, trackStart, trackEnd, centerPos, centerPos, 4000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 5: The Climax (Dolly Zoom / Vertigo) ---
        // Center on a "Player Actor" or just center.
        // Vertigo: Camera Moves AWAY, FOV Zooms IN (or vice versa). 
        // We simulate this by moving camera away while keeping target close? 
        // Slowness effect on player creates Zoom IN. Camera Move OUT creates Vertigo.
        
        Vec3d dollyStart = centerPos.add(2, 1.5, 2); 
        Vec3d dollyEnd = centerPos.add(10, 5, 10); 
        
        server.execute(() -> {
             // 3 Blazes hovering
             for(int i=0; i<3; i++) {
                 if (i < actors.size()) {
                     actors.get(i).teleport(world, centerPos.x + Math.cos(i*2)*3, centerPos.y + 2, centerPos.z + Math.sin(i*2)*3, Set.of(), 0, 0);
                 }
             }
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, dollyStart, dollyEnd, centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.VIBRATION);


        // --- SCENE 6: Cut to Black ---
        server.execute(() -> {
            for(ServerPlayerEntity p : participants) {
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
            }
            playSound(participants, SoundEvents.ENTITY_GENERIC_EXPLODE, 1f, 1f);
        });
        Thread.sleep(500);

        // --- CLEANUP ---
        server.execute(() -> {
             // Restore gamerules
             world.getGameRules().get(net.minecraft.world.GameRules.DO_FIRE_TICK).set(true, server);
              world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_GRIEFING).set(true, server);
             
             // Extinguish Fire (Radius 50)
             BlockPos.iterate(net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(-50, -10, -50)), net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(50, 10, 50))).forEach(pos -> {
                 if(world.getBlockState(pos).isOf(net.minecraft.block.Blocks.FIRE)) {
                     world.setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState());
                 }
             });
             
             // Kill Cinematic Blazes
             for(LivingEntity e : actors) {
                 if (!e.isRemoved()) e.discard();
             }
             actors.clear(); // Clear list so startGame receives empty (or we pass empty)
        });

        // Pass empty actors list because we killed them. WaveManager should spawn fresh if configured.
        startGame(participants, camera, new ArrayList<>(), "¡LLUVIA DE FUEGO!", "meteor", difficulty, waves, originalPos);
    }

    // --- DARKNESS (Echoes in the Gloom) ---
    private static void sceneDarkness(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0);
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>(); // Real enemies
        List<LivingEntity> cinematicActors = new ArrayList<>(); // Fake actors (Warden)
        
        final Vec3d sceneCenter = player.getPos();
        final Vec3d sceneOrigin = player.getPos();

        // 0. SETUP: Darkness & Real Enemies
        server.execute(() -> {
             world.setTimeOfDay(18000); 
             // Darkness 9999s, hidden particles
            for(ServerPlayerEntity p : participants) {
                p.changeGameMode(GameMode.SPECTATOR);
                p.teleport(world, sceneCenter.x, sceneCenter.y + 0.5, sceneCenter.z, p.getYaw(), p.getPitch());
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.DARKNESS, 9999, 0, false, false, false));
            }
             
             spawnPlayerClones(world, participants, actors);

             // Spawn Real Enemies (Zombies, Skeletons) - NOT Wardens
             EntityType[] types = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER};
             for(int i=0; i<10 + (difficulty*2); i++) {
                 Entity e = types[i % types.length].create(world);
                 if (e instanceof LivingEntity) {
                     Vec3d pos = findSafeSpawnPos(world, sceneCenter, 15);
                     e.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
                     // ((LivingEntity)e).setAiDisabled(true); // Don't freeze, let them wander in dark
                     world.spawnEntity(e);
                     actors.add((LivingEntity)e);
                 }
             }
        });

        // --- SCENE 1: Blind Search (POV) ---
        Vec3d camPOV = sceneCenter.add(0, 1.6, 0);
        final Entity[] sceneCamera = new Entity[1];
        
        server.execute(() -> {
            sceneCamera[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camPOV, 0, 0);
            for(ServerPlayerEntity p : participants) p.setCameraEntity(sceneCamera[0]);
            // Heartbeat
            playSound(participants, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1f, 1f);
        });
        Thread.sleep(50);
        Entity camera = sceneCamera[0];
        if (camera == null) return;

        // Nervous look around
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camPOV, camPOV, sceneCenter.add(5, 1.6, 0), sceneCenter.add(-5, 1.6, 5), 4000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 2: The Blind Shot (Over Shoulder) ---
        Vec3d camShoulder = sceneCenter.add(-0.5, 1.7, -0.5);
        Vec3d aimTarget = sceneCenter.add(0, 1.5, 10); // Aiming into dark
        
        server.execute(() -> {
             // Simulate bow pull sound
             playSound(participants, SoundEvents.ITEM_CROSSBOW_LOADING_END, 1f, 1f);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camShoulder, camShoulder, aimTarget, aimTarget, 2000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 3: The Impact (The Reveal) ---
        Vec3d impactPos = sceneCenter.add(0, 1.5, 15);
        
        server.execute(() -> {
             // Fire Spectral Arrow visuals
             net.minecraft.entity.projectile.PersistentProjectileEntity arrow = net.minecraft.entity.EntityType.SPECTRAL_ARROW.create(world);
             arrow.refreshPositionAndAngles(sceneCenter.x, sceneCenter.y+1.5, sceneCenter.z, 0, 0);
             arrow.setVelocity(0, 0, 1, 1f, 0); // Straight Z
             world.spawnEntity(arrow);
             
             playSound(participants, SoundEvents.ENTITY_ARROW_SHOOT, 1f, 1f);
             
             // Reveal one random actor
             if (!actors.isEmpty()) {
                 // Ensure glowing is visible even in darkness by adding LONG glowing
                 actors.get(0).addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, 200, 0, false, false, false));
             }
        });
        
        Vec3d camLong = sceneCenter.add(5, 2, 5); 
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camLong, camLong, impactPos, impactPos, 1500, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 4: The Radar Pulse (Top Down) ---
        Vec3d camTop = sceneCenter.add(0, 15, 0); // Lower top down
        
        // Radar Thread (Toggles glowing on/off)
        Thread radar = new Thread(() -> {
            try {
                for(int i=0; i<4; i++) { // 4 pulses
                     server.execute(() -> {
                         playSound(participants, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.5f, 2f);
                         for(LivingEntity e : actors) { // Real enemies glow
                             e.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, 30, 0, false, false, false)); 
                         }
                     });
                     Thread.sleep(2000); 
                }
            } catch(Exception ignored){}
        });
        radar.start();
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camTop, camTop.add(0, -5, 0), sceneCenter, sceneCenter, 6000, CinematicDirector.CameraEngine.Effect.SUSPENSE);


        // --- SCENE 5: The Warden Reveal (Low Angle) - CINEMATIC ONLY ---
        Vec3d wardenSpawn = findSafeSpawnPos(world, sceneCenter.add(0, 0, 5), 3);
        final LivingEntity[] wardenRef = new LivingEntity[1];
        
        server.execute(() -> {
             WardenEntity w = EntityType.WARDEN.create(world);
             w.refreshPositionAndAngles(wardenSpawn.x, wardenSpawn.y, wardenSpawn.z, 180, 0); 
             w.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, 200, 0, false, false, false));
             // Don't kill players yet
             w.setAiDisabled(true); 
             world.spawnEntity(w);
             cinematicActors.add(w); // Track separately to delete later
             wardenRef[0] = w;
             
             world.emitGameEvent(net.minecraft.world.event.GameEvent.SHRIEK, wardenSpawn, net.minecraft.world.event.GameEvent.Emitter.of(w));
             playSound(participants, SoundEvents.ENTITY_WARDEN_EMERGE, 5f, 0.8f);
        });
        
        // End of Invasion/Previous Scene
        startGame(participants, sceneCamera[0], actors, "¡OSCURIDAD!", "darkness", difficulty, waves, sceneOrigin);
    }


    // --- CHICKEN (The Feather Plague) ---
    private static void sceneChicken(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0);
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        server.execute(() -> {
             playSound(participants, SoundEvents.MUSIC_DISC_CHIRP, 1f, 1f);
             // 0. SETUP
             world.setTimeOfDay(6000);
             spawnPlayerClones(world, participants, actors);

             for(ServerPlayerEntity p : participants) {
                 p.changeGameMode(GameMode.SPECTATOR);
                 p.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, p.getYaw(), p.getPitch());
                 
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("🐔 THE FLOCK 🐔").formatted(Formatting.WHITE, Formatting.BOLD)));
             }
        });

        // 1. The Swarm (Vertigo)
        Vec3d camStart = centerPos.add(2, 1, 2);
        Vec3d camEnd = centerPos.add(10, 10, 10);
        
        final Entity[] cameraRef = new Entity[1];
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, 0, 0);
            for(ServerPlayerEntity p : participants) {
                p.setCameraEntity(cameraRef[0]);
            }
             // Clucking hell
             playSound(participants, SoundEvents.ENTITY_CHICKEN_AMBIENT, 1f, 0.5f);
             playSound(participants, SoundEvents.ENTITY_CHICKEN_AMBIENT, 1f, 1.5f);
        });
        Thread.sleep(50);
        
        // Move OUT fast
        CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, camStart, camEnd, centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);

        // 2. Feather Explosion
        server.execute(() -> {
             world.spawnParticles(net.minecraft.particle.ParticleTypes.POOF, centerPos.x, centerPos.y+1, centerPos.z, 100, 5, 5, 5, 0.1);
             // Fake falling feathers (Item particles)
             world.spawnParticles(new net.minecraft.particle.ItemStackParticleEffect(net.minecraft.particle.ParticleTypes.ITEM, new ItemStack(Items.FEATHER)), centerPos.x, centerPos.y+10, centerPos.z, 200, 10, 5, 10, 0.1);
        });

        startGame(participants, cameraRef[0], actors, "¡LA PLAGA DE PLUMAS!", "chicken", difficulty, waves, originalPos);
    }


    public static void playMinefieldIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, BlockPos center, Runnable onComplete) {
        ServerWorld world = (ServerWorld) host.getWorld();
        
        // 1. Establish Shot (Top Down)
        Vec3d camStart = new Vec3d(center.getX(), center.getY() + 30, center.getZ());
        Vec3d camEnd = new Vec3d(center.getX(), center.getY() + 10, center.getZ() + 20); // Tilt down
        
        final Entity[] cameraRef = new Entity[1];
        
        world.getServer().execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, 0, 90);
            participants.forEach(p -> p.setCameraEntity(cameraRef[0]));
            
            participants.forEach(p -> {
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("💣 MINEFIELD 💣").formatted(Formatting.DARK_RED, Formatting.BOLD)));
                 p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Memoriza el camino...").formatted(Formatting.YELLOW)));
                 p.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1f, 0.5f);
            });
        });
        
        try {
            // Move Camera
            CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, camStart, camEnd, center.toCenterPos(), center.toCenterPos(), 5000, CinematicDirector.CameraEngine.Effect.STEADICAM);
            
            Thread.sleep(5000);
            
            // Cleanup & Callback
            world.getServer().execute(() -> {
                 if (cameraRef[0] != null) cameraRef[0].discard();
                 participants.forEach(p -> p.setCameraEntity(p));
                 onComplete.run();
            });
            
        } catch (InterruptedException e) {}
    }

    private static void sceneAnvil(List<ServerPlayerEntity> participants, int difficulty, int waves) throws InterruptedException {
        ServerPlayerEntity player = participants.get(0);
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>(); 
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        server.execute(() -> {
             playSound(participants, SoundEvents.MUSIC_DISC_RELIC, 1f, 1f);
             
             // 0. SETUP
             world.setTimeOfDay(6000); // Noon
             world.setWeather(6000, 0, false, false);
             
             spawnPlayerClones(world, participants, actors);

             for(ServerPlayerEntity p : participants) {
                 p.changeGameMode(GameMode.SPECTATOR);
                 p.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, p.getYaw(), p.getPitch());
             }
        });

        // Cleanup Thread (More Aggressive)
        Thread cleanupThread = new Thread(() -> {
            try {
                for(int i=0; i<150; i++) { // 15 seconds
                    if(!world.getPlayers().contains(player)) break;
                    server.execute(() -> {
                        // Scan for Anvils on ground (ANY STATE)
                        BlockPos.iterate(net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(-25, -10, -25)), net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(25, 10, 25))).forEach(pos -> {
                             net.minecraft.block.BlockState state = world.getBlockState(pos);
                             if (state.isOf(net.minecraft.block.Blocks.ANVIL) || 
                                 state.isOf(net.minecraft.block.Blocks.CHIPPED_ANVIL) || 
                                 state.isOf(net.minecraft.block.Blocks.DAMAGED_ANVIL)) {
                                 
                                 // Particle Cloud
                                 world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, 5, 0.5, 0.5, 0.5, 0.1);
                                 // Remove
                                 world.setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState());
                             }
                        });
                    });
                    Thread.sleep(100);
                }
            } catch(Exception ignored){}
        });
        cleanupThread.start();


        // --- SCENE 1: The Growing Shadow (Top Down Low) ---
        Vec3d camShadow = centerPos.add(0, 0.5, 0); 
        final Entity[] cameraRef = new Entity[1];
        
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camShadow, 90, 0); // Looking DOWN at floor
            player.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camShadow, camShadow, centerPos, centerPos, 2000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 2: First Impact (Shake) ---
        server.execute(() -> {
            // Spawn DAMAGED ANVIL for higher break chance / visuals
            net.minecraft.entity.FallingBlockEntity anvil = net.minecraft.entity.FallingBlockEntity.spawnFromBlock(world, net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(1, 15, 0)), net.minecraft.block.Blocks.DAMAGED_ANVIL.getDefaultState());
            anvil.updatePosition(centerPos.x+1, centerPos.y+15, centerPos.z);
            anvil.setHurtEntities(2.0f, 40);

            world.spawnEntity(anvil);
        });
        // Time for fall roughly sqrt(2*15/9.8) = 1.7s. 
        Thread.sleep(1000); 
        
        server.execute(() -> {
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 10f, 0.5f);
        });
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camShadow, camShadow.add(0,0.5,0), centerPos, centerPos, 500, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 3: Sky View (POV Up) ---
        Vec3d camSky = centerPos.add(0, 1.6, 0);
        Vec3d lookUp = centerPos.add(0, 20, 0);
        
        // Rain Thread
        Thread rain = new Thread(() -> {
            try {
                for(int i=0; i<30; i++) { // 30 anvils
                     server.execute(() -> {
                         double x = centerPos.x + (Math.random()*20-10);
                         double z = centerPos.z + (Math.random()*20-10);
                         net.minecraft.entity.FallingBlockEntity anvil = net.minecraft.entity.FallingBlockEntity.spawnFromBlock(world, new BlockPos((int)x, (int)centerPos.y+25, (int)z), net.minecraft.block.Blocks.DAMAGED_ANVIL.getDefaultState());
                         anvil.updatePosition(x, centerPos.y+25, z); // Force pos
                         anvil.setHurtEntities(2.0f, 40);

                         world.spawnEntity(anvil);
                     });
                     Thread.sleep(300);
                }
            } catch(Exception ignored){}
        });
        rain.start();

        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camSky, camSky, lookUp, lookUp, 3000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 4: The Dance (Tracking SlowMo) ---
        Vec3d trackStart = centerPos.add(10, 2, 0);
        Vec3d trackEnd = centerPos.add(-10, 2, 0);
        
        server.execute(() -> {
            // Player Actor running (simulated by invisible target moving?) Or just tracking empty space where player was.
            // Slow motion
            applySelectiveSlowMotion(List.of(player), actors);
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ITEM_GOAT_HORN_PLAY, SoundCategory.RECORDS, 1f, 0.5f); // Falling whistle sound substitute?
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), trackStart, trackEnd, centerPos, centerPos, 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 5: Sudden Death (Face Cam) ---
        Vec3d camFace = centerPos.add(0, 1.5, 1);
        server.execute(() -> {
            // Shadow over face logic? Just spawn one directly above
            net.minecraft.entity.FallingBlockEntity killer = net.minecraft.entity.FallingBlockEntity.spawnFromBlock(world, net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(0, 5, 0)), net.minecraft.block.Blocks.DAMAGED_ANVIL.getDefaultState());
            killer.updatePosition(centerPos.x, centerPos.y+5, centerPos.z);
            killer.setHurtEntities(2.0f, 40); 
            // killer.setDropItem(false); // Can't find symbol. Default dropping is true, we might not care for cinematic.
            // If needed: ((FallingBlockEntityAccessor)killer).setDropItem(false); or use Mixin access.
            // For now, ignoring setDropItem errors by removing lines. 

            world.spawnEntity(killer);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, participants, camFace, camFace, centerPos.add(0, 1.6, 0), centerPos.add(0, 1.6, 0), 1000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 6: The Crush (Blackout) ---
        server.execute(() -> {
            for(ServerPlayerEntity p : participants) {
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
                p.damage(world.getDamageSources().fallingAnvil(null), 1000f);
            }
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1f, 1f);
        });
        Thread.sleep(1000);

        startGame(participants, camera, actors, "¡LLUVIA DE YUNQUES!", "anvil", difficulty, waves, originalPos);
    }

    // --- SPECIAL SCENES ---
    public static void playAdminAbuseIntro(ServerPlayerEntity admin, List<ServerPlayerEntity> targets, BlockPos arenaPos, Runnable onComplete) {
        MinecraftServer server = admin.getServer();
        ServerWorld world = (ServerWorld) admin.getWorld();

        new Thread(() -> {
            try {
                Vec3d center = new Vec3d(arenaPos.getX(), arenaPos.getY(), arenaPos.getZ());
                 final LivingEntity[] adminRef = new LivingEntity[1];
                 
                 server.execute(() -> {
                     net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(arenaPos).expand(10);
                     List<LivingEntity> nearby = world.getEntitiesByClass(LivingEntity.class, box, e -> e.getCustomName() != null && e.getCustomName().getString().equals("Administrator"));
                     if (!nearby.isEmpty()) adminRef[0] = nearby.get(0);
                 });
                 Thread.sleep(100);
                 
                 LivingEntity adminNPC = adminRef[0];
                 if (adminNPC == null) {
                     System.err.println("Administrator NPC not found for cinematic!");
                     CinematicDirector.finishCinematic();
                     server.execute(onComplete);
                     return;
                 }

                // 1. SETUP: Lightning & Titles
                server.execute(() -> {
                     net.minecraft.entity.LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(world);
                     lightning.refreshPositionAfterTeleport(center.x + 5, center.y, center.z + 5);
                     lightning.setCosmetic(true);
                     world.spawnEntity(lightning);
                     
                     // Flame Particles ring
                     for(int i=0; i<360; i+=10) {
                          double rad = Math.toRadians(i);
                          world.spawnParticles(net.minecraft.particle.ParticleTypes.FLAME, center.x + Math.cos(rad)*3, center.y, center.z + Math.sin(rad)*3, 1, 0, 0, 0, 0);
                     }
                });

                // 2. CAMERA: Orbit Spiral
                Vec3d orbitStart = center.add(5, 1, 5);
                Vec3d orbitEnd = center.add(-3, 3, -3);
                Vec3d npcEyes = adminNPC.getEyePos();

                final Entity[] cameraRef = new Entity[1];
                server.execute(() -> {
                    cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, orbitStart, 0, 0); 
                    for(ServerPlayerEntity t : targets) {
                         t.changeGameMode(GameMode.SPECTATOR);
                         t.setCameraEntity(cameraRef[0]);
                         
                         t.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("⚡ ADMINISTRATOR ⚡").formatted(Formatting.RED, Formatting.BOLD, Formatting.OBFUSCATED)));
                         t.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Bienvenidos a mi Arena").formatted(Formatting.GOLD)));
                    }
                });
                Thread.sleep(50);
                
                CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], targets, orbitStart, orbitEnd, npcEyes, npcEyes, 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);
                
                // 3. DIALOGUE & CLOSE UP
                Runnable sayRules = () -> server.execute(() -> {
                     adminNPC.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                     world.playSound(null, arenaPos, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, SoundCategory.HOSTILE, 1f, 0.5f);
                     targets.forEach(t -> {
                         t.sendMessage(Text.literal("<Administrator> Solo uno podrá salir con vida. ¡Que comiencen los juegos!").formatted(Formatting.DARK_RED, Formatting.ITALIC), false);
                         t.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("").formatted(Formatting.RESET))); // Clear Title obfuscated
                         t.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("¡LUCHEN!").formatted(Formatting.RED, Formatting.BOLD)));
                     });
                     // Explosion effect (harmless)
                     world.spawnParticles(net.minecraft.particle.ParticleTypes.EXPLOSION, center.x, center.y+1, center.z, 5, 1, 1, 1, 0.1);
                });
                
                sayRules.run();
                Thread.sleep(2000);
                
                // 4. CLEANUP
                server.execute(() -> {
                     if (cameraRef[0] != null) cameraRef[0].discard();
                     CinematicDirector.finishCinematic();
                     for(ServerPlayerEntity t : targets) {
                         t.setCameraEntity(t);
                     }
                     onComplete.run();
                });

            } catch (Exception e) {
                e.printStackTrace();
                CinematicDirector.finishCinematic();
                server.execute(onComplete); 
            }
        }).start();
    }


    // --- UTILS ---
    private static Vec3d findSafeSpawnPos(ServerWorld world, Vec3d center, int radius) {
        for(int i=0; i<3; i++) {
             double angle = Math.random() * 2 * Math.PI;
             double r = radius * (0.5 + Math.random() * 0.5);
             int x = (int) (center.x + r * Math.cos(angle));
             int z = (int) (center.z + r * Math.sin(angle));
             
             BlockPos top = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
             if (top.getY() > -60 && top.getY() < 320) {
                 return new Vec3d(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
             }
        }
        BlockPos top = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, new BlockPos((int)center.x, 0, (int)center.z));
        return new Vec3d(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
    }

    private static void applySelectiveSlowMotion(List<ServerPlayerEntity> viewers, List<LivingEntity> actors) {
        net.minecraft.entity.effect.StatusEffectInstance slow = new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS, 100, 4, false, false, false);
        net.minecraft.entity.effect.StatusEffectInstance fatigue = new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE, 100, 4, false, false, false);
        
        for (LivingEntity actor : actors) {
            actor.addStatusEffect(slow);
            actor.addStatusEffect(fatigue);
        }
        for (ServerPlayerEntity p : viewers) {
             p.addStatusEffect(slow); 
        }
    }



    private static void startGame(List<ServerPlayerEntity> participants, Entity camera, List<LivingEntity> actors, String titleMsg, String eventType, int difficulty, int waves, Vec3d restorePos) {
        if(participants.isEmpty()) return;
        ServerPlayerEntity host = participants.get(0);
        host.getServer().execute(() -> {
            if (camera != null) {
                for(ServerPlayerEntity p : participants) p.setCameraEntity(p);
                camera.discard();
            }
            
            for(ServerPlayerEntity p : participants) {
                p.teleport((ServerWorld)p.getWorld(), restorePos.x, restorePos.y, restorePos.z, p.getYaw(), p.getPitch());
                p.changeGameMode(GameMode.SURVIVAL);
                
                p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("⚡ " + titleMsg + " ⚡").formatted(Formatting.RED, Formatting.BOLD)));
                p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Sobrevive a las " + waves + " oleadas").formatted(Formatting.GOLD)));
                
                p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
                p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE);
            }
            
            for(LivingEntity actor : actors) {
                actor.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
                actor.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE);
                actor.discard(); // REMOVE CLONES and ACTORS
            }
            actors.clear();
            
            WaveManager.startEvent(participants, eventType, 1, waves, difficulty, currentTrollMode, currentSchizoTargets);
            CinematicDirector.finishCinematic();
        });
    }


    // --- GENERIC INTRO HELPERS ---
    
    public static void playAvalancheIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
        SimpleIntro(host, participants, "❄ AVALANCHE ❄", "Avoid the snow!", onComplete);
    }
    
    public static void playGlassBridgeIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "💎 GLASS BRIDGE 💎", "Choose wisely...", onComplete);
    }
    
    public static void playKOTHIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "👑 KING OF THE HILL 👑", "Hold the crown!", onComplete);
    }

    public static void playMusicalIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "🎵 MUSICAL MINECARTS 🎵", "Don't lose your seat!", onComplete);
    }
    
    public static void playChamberIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "🔫 ONE IN THE CHAMBER 🔫", "One shot, one kill.", onComplete);
    }
    
    public static void playRisingLavaIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "🔥 RISING LAVA 🔥", "Climb faster!", onComplete);
    }
    
    public static void playSpleefIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "❄ SPLEEF ❄", "Dig the floor!", onComplete);
    }
    
    public static void playSpleggIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "🥚 SPLEGG 🥚", "Egg them all!", onComplete);
    }
    
    public static void playSumoIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "👊 SUMO 👊", "Push them off!", onComplete);
    }
    
    public static void playTNTTagIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
         SimpleIntro(host, participants, "🧨 TNT TAG 🧨", "Pass it on!", onComplete);
    }

    // Custom Intros (with specific args)


    public static void playSimonSaysIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, BlockPos center, Runnable onComplete) {
         SimpleIntro(host, participants, "💬 SIMON SAYS 💬", "Do what Simon says!", onComplete);
    }

    private static void SimpleIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, String title, String subtitle, Runnable onComplete) {
        ServerWorld world = (ServerWorld) host.getWorld();
        Vec3d center = host.getPos();
        Vec3d camStart = center.add(0, 20, 0);
        
        final Entity[] cameraRef = new Entity[1];
        world.getServer().execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, 0, 90);
            participants.forEach(p -> {
                p.setCameraEntity(cameraRef[0]);
                p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal(title).formatted(Formatting.GOLD, Formatting.BOLD)));
                p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(subtitle).formatted(Formatting.YELLOW)));
            });
            playSound(participants, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        });
        
        try {
            Thread.sleep(3000);
            world.getServer().execute(() -> {
                 if (cameraRef[0] != null) cameraRef[0].discard();
                 participants.forEach(p -> p.setCameraEntity(p));
                 onComplete.run();
            });
        } catch (InterruptedException e) {}
    }
    
    // --- DRAGON ESCAPE INTRO ---
    public static void playDragonEscapeIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, BlockPos start, Runnable onComplete) {
        ServerWorld world = (ServerWorld) host.getWorld();
        
        // 1. Establish Shot (Start Logic)
        Vec3d camStart = new Vec3d(start.getX() + 5, start.getY() + 10, start.getZ() - 10);
        Vec3d camEnd = new Vec3d(start.getX(), start.getY() + 5, start.getZ() + 20); 
        
        final Entity[] cameraRef = new Entity[1];
        
        world.getServer().execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, 0, 90);
            participants.forEach(p -> p.setCameraEntity(cameraRef[0]));
            
            participants.forEach(p -> {
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("🐉 DRAGON ESCAPE 🐉").formatted(Formatting.DARK_PURPLE, Formatting.BOLD)));
                 p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Corre por tu vida...").formatted(Formatting.GRAY)));
            });
            playSound(participants, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.5f);
        });
        
        try {
            // Move: Pan over the start of parkour
            CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, camStart, camEnd, start.toCenterPos(), start.toCenterPos().add(0, 0, 20), 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);
            
            // 2. Show the "Destroyer" (Particles)
            world.getServer().execute(() -> {
                 world.spawnParticles(net.minecraft.particle.ParticleTypes.DRAGON_BREATH, start.getX(), start.getY()+1, start.getZ()-5, 100, 5, 2, 0.5, 0.1);
                 participants.forEach(p -> p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("¡NO MIRES ATRÁS!").formatted(Formatting.RED))));
            });
            Vec3d camDest = new Vec3d(start.getX(), start.getY() + 20, start.getZ() + 50); // High forward view
            CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, camEnd, camDest, start.toCenterPos().add(0, 0, 20), start.toCenterPos().add(0, 0, 60), 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);

            Thread.sleep(1000);
            
            // Cleanup
            world.getServer().execute(() -> {
                 if (cameraRef[0] != null) cameraRef[0].discard();
                 participants.forEach(p -> p.setCameraEntity(p));
                 onComplete.run();
            });
            
        } catch (InterruptedException e) {}
    }
    // --- BLOCK PARTY INTRO ---
    public static void playBlockPartyIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
        ServerWorld world = (ServerWorld) host.getWorld();
        BlockPos center = host.getBlockPos().add(0, 50, 0);
        
        // 1. Disco Spin
        Vec3d camStart = new Vec3d(center.getX(), center.getY() + 10, center.getZ());
        final Entity[] cameraRef = new Entity[1];
        
        world.getServer().execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, 0, 90);
            participants.forEach(p -> p.setCameraEntity(cameraRef[0]));
            participants.forEach(p -> {
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("💃 BLOCK PARTY 🕺").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD)));
                 p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("¡Baila o muere!").formatted(Formatting.AQUA)));
            });
            playSound(participants, SoundEvents.BLOCK_NOTE_BLOCK_BASS, 1f, 1f);
        });
        
        try {
            // Spin effect? Just stationary top down for now
            Thread.sleep(3000);
            
            world.getServer().execute(() -> {
                 if (cameraRef[0] != null) cameraRef[0].discard();
                 participants.forEach(p -> p.setCameraEntity(p));
                 onComplete.run();
            });
        } catch (InterruptedException e) {}
    }

    // --- TNT RUN INTRO ---
    public static void playTNTRunIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, Runnable onComplete) {
        ServerWorld world = (ServerWorld) host.getWorld();
        BlockPos center = host.getBlockPos().add(0, 50, 0);
        
        Vec3d camStart = new Vec3d(center.getX() + 20, center.getY() + 10, center.getZ());
        Vec3d camEnd = new Vec3d(center.getX() - 20, center.getY() + 5, center.getZ());
        
        final Entity[] cameraRef = new Entity[1];
        
        world.getServer().execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, -90, 20);
            participants.forEach(p -> p.setCameraEntity(cameraRef[0]));
            participants.forEach(p -> {
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("🧨 TNT RUN 🧨").formatted(Formatting.RED, Formatting.BOLD)));
                 p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("El suelo es lava... casi.").formatted(Formatting.GOLD)));
            });
            playSound(participants, SoundEvents.ENTITY_TNT_PRIMED, 1f, 1f);
        });
        
        try {
            CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, camStart, camEnd, center.toCenterPos(), center.toCenterPos(), 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);
            Thread.sleep(1000);
            
            world.getServer().execute(() -> {
                 if (cameraRef[0] != null) cameraRef[0].discard();
                 participants.forEach(p -> p.setCameraEntity(p));
                 onComplete.run();
            });
        } catch (InterruptedException e) {}
    }

    // --- RED LIGHT GREEN LIGHT INTRO ---
    public static void playRedLightIntro(ServerPlayerEntity host, List<ServerPlayerEntity> participants, BlockPos start, BlockPos end, Runnable onComplete) {
        ServerWorld world = (ServerWorld) host.getWorld();
        
        // Start at END (looking at players)
        Vec3d camStart = new Vec3d(end.getX(), end.getY() + 2, end.getZ());
        
        final Entity[] cameraRef = new Entity[1];
        
        world.getServer().execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, 180, 0); // Face players
            participants.forEach(p -> p.setCameraEntity(cameraRef[0]));
            participants.forEach(p -> {
                 p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("🛑 ROJA / VERDE 🟢").formatted(Formatting.RED, Formatting.BOLD)));
            });
            playSound(participants, SoundEvents.BLOCK_BELL_USE, 1f, 1f);
        });
        
        try {
            // Zoom to players
            // Vec3d camEnd = new Vec3d(start.getX(), start.getY() + 5, start.getZ());
            // CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], participants, camStart, camEnd, start.toCenterPos(), start.toCenterPos(), 4000, CinematicDirector.CameraEngine.Effect.ACCEL);
            
            Thread.sleep(4000);
            
            world.getServer().execute(() -> {
                 if (cameraRef[0] != null) cameraRef[0].discard();
                 participants.forEach(p -> p.setCameraEntity(p));
                 onComplete.run();
            });
        } catch (InterruptedException e) {}
    }

    // --- BRIDGE WARS INTRO ---
    public static void playBridgeWarsIntro(ServerPlayerEntity host, List<ServerPlayerEntity> players, BlockPos arenaCenter, Runnable onComplete) {
         ServerWorld world = (ServerWorld) host.getWorld();
         
         Vec3d camStart = new Vec3d(arenaCenter.getX() + 40, arenaCenter.getY() + 20, arenaCenter.getZ());
         Vec3d camEnd = new Vec3d(arenaCenter.getX() - 40, arenaCenter.getY() + 10, arenaCenter.getZ());
         
         final Entity[] cameraRef = new Entity[1];
         
         world.getServer().execute(() -> {
             cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart, -90, 30);
             players.forEach(p -> p.setCameraEntity(cameraRef[0]));
             
             players.forEach(p -> {
                  p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("⚔️ BRIDGE WARS ⚔️").formatted(Formatting.BLUE, Formatting.BOLD)));
                  p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Captura los puentes").formatted(Formatting.WHITE)));
             });
             playSound(players, SoundEvents.ITEM_TRIDENT_THUNDER, 1f, 1f);
         });
         
         try {
             CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], players, camStart, camEnd, arenaCenter.toCenterPos(), arenaCenter.toCenterPos(), 5000, CinematicDirector.CameraEngine.Effect.STEADICAM);
             Thread.sleep(1000);
             
             world.getServer().execute(() -> {
                  if (cameraRef[0] != null) cameraRef[0].discard();
                  players.forEach(p -> p.setCameraEntity(p));
                  onComplete.run();
             });
         } catch (InterruptedException e) {}

    }
}