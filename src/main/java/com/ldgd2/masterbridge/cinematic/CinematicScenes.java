package com.ldgd2.masterbridge.cinematic;

import com.ldgd2.masterbridge.controllers.CinematicDirector;
import com.ldgd2.masterbridge.events.WaveManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.passive.*;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Collections;

public class CinematicScenes {

    private static boolean currentTrollMode = false;
    private static List<String> currentSchizoTargets = Collections.emptyList();

    public static void playScene(String type, ServerPlayerEntity player, int difficulty, int waves, boolean trollMode, List<String> schizoTargets) {
        currentTrollMode = trollMode;
        currentSchizoTargets = schizoTargets != null ? schizoTargets : Collections.emptyList();
        try {
            switch (type.toLowerCase()) {
                case "invasion":
                    sceneInvasion(player, difficulty, waves);
                    break;
                case "apocalypse":
                    sceneApocalypse(player, difficulty, waves);
                    break;
                case "wildanimals":
                case "animalessalvajes":
                case "animal":
                    sceneWildAnimal(player, difficulty, waves);
                    break;
                case "meteor":
                    sceneMeteor(player, difficulty, waves);
                    break;
                case "darkness":
                    sceneDarkness(player, difficulty, waves);
                    break;
                case "chicken":
                    sceneChicken(player, difficulty, waves);
                    break;
                case "anvil":
                    sceneAnvil(player, difficulty, waves);
                    break;
                default:
                    player.sendMessage(Text.literal("Cinemática no encontrada: " + type).formatted(Formatting.RED), false);
                    CinematicDirector.finishCinematic();
            }
        } catch (Exception e) {
            e.printStackTrace();
            CinematicDirector.stopCurrentEvent(player);
        }
    }


    // --- PLAYER CLONE HELPER ---
    private static void spawnPlayerClone(ServerWorld world, ServerPlayerEntity player, List<LivingEntity> actors) {
        ZombieEntity clone = EntityType.ZOMBIE.create(world);
        if (clone != null) {
            clone.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), player.getYaw(), player.getPitch());
            clone.setAiDisabled(true);
            clone.setSilent(true);
            clone.setInvulnerable(true);
            clone.setPersistent();
            
            clone.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, player.getMainHandStack().copy());
            clone.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, player.getOffHandStack().copy());
            clone.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD).copy());
            clone.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).copy());
            clone.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS).copy());
            clone.equipStack(net.minecraft.entity.EquipmentSlot.FEET, player.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET).copy());
            
            clone.setCustomName(player.getName());
            clone.setCustomNameVisible(true);
            
            world.spawnEntity(clone);
            actors.add(clone);
            
            String textureRef = "player:" + player.getName().getString(); 
            com.ldgd2.masterbridge.network.NetworkRegistry.sendToPlayer(player, new com.ldgd2.masterbridge.network.SkinUpdateS2CPacket(clone.getUuid(), textureRef));
        }
    }

    // --- INVASIÓN (Enhanced Choreography) ---
    private static void sceneInvasion(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        final Vec3d centerPos = player.getPos(); // Village Center

        // --- SCENE 1: False Calm (Establishing) ---
        server.execute(() -> {
            world.setTimeOfDay(13000); // Sunset/Golden Hour
            world.setWeather(6000, 0, false, false); // Clear
            
            spawnPlayerClone(world, player, actors);

            player.changeGameMode(GameMode.SPECTATOR);
            player.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, player.getYaw(), player.getPitch());
        });

        // Spawn "Villager Actor"
        final LivingEntity[] villagerRef = new LivingEntity[1];
        server.execute(() -> {
             VillagerEntity v = EntityType.VILLAGER.create(world);
             v.refreshPositionAndAngles(centerPos.x, centerPos.y, centerPos.z, 0, 0);
             v.setAiDisabled(true); 
             world.spawnEntity(v);
             actors.add(v);
             villagerRef[0] = v;
        });
        Thread.sleep(50);
        LivingEntity villagerActor = villagerRef[0];

        // Camera: Wide Pan (Lower)
        Vec3d camStart1 = centerPos.add(-20, 8, -20);
        Vec3d camEnd1 = centerPos.add(20, 8, -20);
        final Entity[] cameraRef = new Entity[1];
        
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camStart1, 0, 0);
            player.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camStart1, camEnd1, centerPos, centerPos, 6000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 2: The Catalyst (Drinking) ---
        Vec3d camStart2 = centerPos.add(3, 1.5, 0); 
        Vec3d camEnd2 = centerPos.add(0, 1.5, 3); // Quarter Orbit
        
        server.execute(() -> {
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_GENERIC_DRINK, SoundCategory.PLAYERS, 1f, 1f);
             // Purple particles (Dragon Breath acts as Ominous/Magic)
             world.spawnParticles(net.minecraft.particle.ParticleTypes.DRAGON_BREATH, centerPos.x, centerPos.y+1.5, centerPos.z, 10, 0.2, 0.2, 0.2, 0.02);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camStart2, camEnd2, centerPos.add(0, 1.5, 0), centerPos.add(0, 1.5, 0), 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);
        
        server.execute(() -> {
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 0.5f); // Bad Omen sound
             world.spawnParticles(net.minecraft.particle.ParticleTypes.DRAGON_BREATH, centerPos.x, centerPos.y+1.5, centerPos.z, 30, 0.3, 0.3, 0.3, 0.05);
        });


        // --- SCENE 3: Atmosphere Change ---
        Vec3d camPos3 = centerPos.add(0, 1.0, 2); 
        Vec3d lookAtSky = centerPos.add(0, 50, 0);

        server.execute(() -> {
             world.setWeather(0, 6000, true, true); // Thunder
             net.minecraft.entity.LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
             bolt.refreshPositionAfterTeleport(centerPos.x + 40, centerPos.y, centerPos.z + 40);
             bolt.setCosmetic(true);
             world.spawnEntity(bolt);
        });
        
        // Tilt Up
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camPos3, camPos3, centerPos, lookAtSky, 2000, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 4: The Signal (Captain) ---
        Vec3d hillPos = findSafeSpawnPos(world, centerPos.add(15, 0, 15), 5);
        final Vec3d capPos = hillPos.add(0, 1, 0); // Ensure he's visible
        
        server.execute(() -> {
             PillagerEntity captain = EntityType.PILLAGER.create(world);
             captain.refreshPositionAndAngles(capPos.x, capPos.y, capPos.z, (float)Math.toDegrees(Math.atan2(centerPos.z - capPos.z, centerPos.x - capPos.x)) + 90, 0);
             captain.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
             world.spawnEntity(captain);
             actors.add(captain);
             
             world.playSound(null, capPos.x, capPos.y, capPos.z, SoundEvents.EVENT_RAID_HORN, SoundCategory.HOSTILE, 30f, 1f);
        });
        
        Vec3d camLow4 = capPos.add(2, -1, 2); 
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camLow4, camLow4, capPos.add(0,2,0), capPos.add(0,2,0), 4000, CinematicDirector.CameraEngine.Effect.VIBRATION);


        // --- SCENE 5: The Summoning (Evoker) ---
        Vec3d evokerPos = findSafeSpawnPos(world, centerPos.add(-10, 0, 10), 3);
        
        server.execute(() -> {
             EvokerEntity evoker = EntityType.EVOKER.create(world);
             evoker.refreshPositionAndAngles(evokerPos.x, evokerPos.y, evokerPos.z, 0, 0);
             world.spawnEntity(evoker);
             actors.add(evoker);
             
              world.spawnParticles(net.minecraft.particle.ParticleTypes.WITCH, evokerPos.x, evokerPos.y+1, evokerPos.z, 40, 0.5, 0.8, 0.5, 0.1);
              // SpellcastingIllagerEntity.Spell is protected. Just use spellcasting state.
              // ((net.minecraft.entity.mob.IllagerEntity)evoker).setState(net.minecraft.entity.mob.IllagerEntity.State.SPELLCASTING);
         });
        Vec3d camStart5 = evokerPos.add(5, 5, 5);
        Vec3d camEnd5 = evokerPos.add(2, 2, 2);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camStart5, camEnd5, evokerPos.add(0,1.5,0), evokerPos.add(0,1.5,0), 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 6: The Impact (Vindicator Charge) ---
        Vec3d camPos6 = centerPos.add(0, 1.6, 0); // POV
        Vec3d vinStart = centerPos.add(0, 0, 8); 
        
        server.execute(() -> {
            VindicatorEntity vin = EntityType.VINDICATOR.create(world);
            vin.refreshPositionAndAngles(vinStart.x, vinStart.y, vinStart.z, 180, 0);
            vin.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            world.spawnEntity(vin);
            actors.add(vin);
            
            // Lure him to camera
            VillagerEntity dummy = EntityType.VILLAGER.create(world);
            dummy.refreshPositionAndAngles(centerPos.x, centerPos.y, centerPos.z, 0, 0);
            dummy.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.INVISIBILITY, 100, 0));
            dummy.setAiDisabled(true);
            world.spawnEntity(dummy);
            vin.setTarget(dummy);
        });

        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camPos6, camPos6, vinStart, vinStart, 1500, CinematicDirector.CameraEngine.Effect.HANDHELD);

        // Fade to Black
        server.execute(() -> {
             player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.HOSTILE, 1f, 0.5f);
        });
        Thread.sleep(800); 

        startGame(player, camera, actors, "¡LA INVASIÓN HA COMENZADO!", "invasion", difficulty, waves, centerPos);
    }

    // --- APOCALIPSIS (Enhanced Choreography) ---
    private static void sceneApocalypse(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        // Setup Safe Position
        Vec3d safePos = findSafeSpawnPos(world, player.getPos(), 0); // Player pos
        final Vec3d originalPos = player.getPos();

        // 0. SETUP: Rain & Fog by weather
        server.execute(() -> { 
            world.setWeather(0, 6000, true, true); // Rain
            
            spawnPlayerClone(world, player, actors);
            
            player.changeGameMode(GameMode.SPECTATOR);
            player.teleport(world, originalPos.x, originalPos.y + 0.5, originalPos.z, player.getYaw(), player.getPitch());
            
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
            applySelectiveSlowMotion(List.of(player), actors);
        });
        
        // Initialize Camera
        final Entity[] cameraRef = new Entity[1];
        server.execute(() -> {
             cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, originalPos.add(0, 20, 0), 0, 90);
             player.setCameraEntity(cameraRef[0]);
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
        
        playDisturbedSound(player, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f);
        // We use a custom effect or simple rotation? 'SUSPENSE' effect adds some float.
        // To do a real spiral we'd need more points, let's do a fast twisting drop.
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), highPos, eyePos, originalPos, originalPos.add(5,0,0), 5000, CinematicDirector.CameraEngine.Effect.SUSPENSE);

        // Turn head reaction (Player logic simulated by camera looking north suddenly)
        server.execute(() -> {
             player.setYaw(0); // Face North
             player.setPitch(0);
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
        playDisturbedSound(player, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.8f);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), shoulderPos, shoulderPos, originalPos.add(0,1.5,0), distantLookVec, 5000, CinematicDirector.CameraEngine.Effect.HANDHELD);

        // --- SHOT 3: Low Angle Handheld (10-15s) ---
        // Knee height looking up
        Vec3d lowPos = originalPos.add(1, 0.5, 1);
        Vec3d lookUp = originalPos.add(0, 1.8, 0); // Look at player face
        
        server.execute(() -> {
            // SFX: Crossbow load / Sword draw
            player.playSound(SoundEvents.ITEM_CROSSBOW_LOADING_START.value(), 1f, 0.8f);
        });
        
        // Heavy handheld shake
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), lowPos, lowPos, lookUp, lookUp, 4500, CinematicDirector.CameraEngine.Effect.HANDHELD);
        
        // Fade out black? (Next step starts game which snaps view back)
        
        startGame(player, camera, actors, "¡EL APOCALIPSIS!", "apocalypse", difficulty, waves, originalPos);
    }

    // --- ANIMALES SALVAJES (The Predator of the Prairie) ---
    private static void sceneWildAnimal(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        Vec3d safePos = findSafeSpawnPos(world, player.getPos(), 10);
        final Vec3d originalPos = player.getPos();

        // --- SCENE 1: The Grazing (Establish) ---
        // Sunrise (23000), Long Shot
        server.execute(() -> {
             world.setTimeOfDay(23000); 
             
             spawnPlayerClone(world, player, actors);

             player.changeGameMode(GameMode.SPECTATOR);
             player.teleport(world, originalPos.x, originalPos.y + 0.5, originalPos.z, player.getYaw(), player.getPitch());
             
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
            player.setCameraEntity(cameraRef[0]);
            // Simulate Zoom with Slowness? Or just physical distance. 
            // Let's rely on physical framing.
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        // Static spying shot
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camStart1, camStart1.add(0.5, 0, 0.5), cowPos, cowPos, 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 2: The Stare (Crash Zoom) ---
        // Fast move in
        Vec3d camFace = cowPos.add(0.8, 0.5, 0.8); // Very close to face
        
        server.execute(() -> {
             LivingEntity cow = actors.get(0);
             cow.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, camFace);
             // "Vine Boom" sound
             world.playSound(null, cowPos.x, cowPos.y, cowPos.z, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.NEUTRAL, 1f, 2f);
        });
        
        // Super fast move (Crash Zoom simulation)
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camStart1, camFace, cowPos, cowPos, 200, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 3: The Scream (Demonic) ---
        server.execute(() -> {
             world.playSound(null, cowPos.x, cowPos.y, cowPos.z, SoundEvents.ENTITY_COW_HURT, SoundCategory.HOSTILE, 10f, 0.5f); // Demonic Pitch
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
             
             // Custom AI/Move control is hard without mixins, but we can try PUSH or Pathfinding
             cow.getNavigation().startMovingTo(bait, 2.0);
             
             applySelectiveSlowMotion(List.of(player), actors);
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
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camFace, camEndRun, cowPos, cowPos, 3000, CinematicDirector.CameraEngine.Effect.VIBRATION);


        // --- SCENE 5: The Cut ---
        server.execute(() -> {
            player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
        });
        Thread.sleep(500);

        startGame(player, camera, actors, "¡CUIDADO CON LA VACA!", "wildanimals", difficulty, waves, originalPos);
    }

    // --- METEOR (The Judgement of Fire) ---
    private static void sceneMeteor(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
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

             spawnPlayerClone(world, player, actors);

             player.changeGameMode(GameMode.SPECTATOR);
             player.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, player.getYaw(), player.getPitch());
        });

        // --- SCENE 1: The Signal (Low Angle) ---
        Vec3d camLow1 = centerPos.add(0, 0.5, 0); 
        Vec3d lookSky = centerPos.add(0, 20, 0);
        
        final Entity[] cameraRef = new Entity[1];
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camLow1, 0, -90); // Looking UP
            player.setCameraEntity(cameraRef[0]);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        // Static shot looking up
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camLow1, camLow1, lookSky, lookSky, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);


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
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camWide2, camWide2, centerPos, centerPos, 4000, CinematicDirector.CameraEngine.Effect.IMPACT);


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
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camShake3, centerPos.add(-5,1.5,-5), centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 4: The Chaos (Tracking + SlowMo) ---
        server.execute(() -> {
             applySelectiveSlowMotion(List.of(player), actors);
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.HOSTILE, 10f, 0.5f); // Deep pitch
        });
        
        Vec3d trackStart = centerPos.add(10, 2, 0);
        Vec3d trackEnd = centerPos.add(-10, 2, 0);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), trackStart, trackEnd, centerPos, centerPos, 4000, CinematicDirector.CameraEngine.Effect.HANDHELD);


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
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), dollyStart, dollyEnd, centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.VIBRATION);


        // --- SCENE 6: Cut to Black ---
        server.execute(() -> {
           player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
           world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1f, 1f);
        });
        Thread.sleep(500);

        // --- CLEANUP ---
        server.execute(() -> {
             // Restore gamerules
             world.getGameRules().get(net.minecraft.world.GameRules.DO_FIRE_TICK).set(true, server);
              world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_GRIEFING).set(true, server);
             
             // Extinguish Fire (Radius 50)
             BlockPos.iterate(net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(-50, -10, -50)), net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(50, 10, 50))).forEach(pos -> {
                 if (world.getBlockState(pos).isOf(net.minecraft.block.Blocks.FIRE)) {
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
        startGame(player, camera, new ArrayList<>(), "¡EL JUICIO DE FUEGO!", "meteor", difficulty, waves, originalPos);
    }

    // --- DARKNESS (Echoes in the Gloom) ---
    private static void sceneDarkness(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>(); // Real enemies
        List<LivingEntity> cinematicActors = new ArrayList<>(); // Fake actors (Warden)
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        // 0. SETUP: Darkness & Real Enemies
        server.execute(() -> {
             world.setTimeOfDay(18000); 
             player.changeGameMode(GameMode.SPECTATOR);
             player.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, player.getYaw(), player.getPitch());
             // Darkness 9999s, hidden particles
             player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.DARKNESS, 9999, 0, false, false, false));
             
             spawnPlayerClone(world, player, actors);

             // Spawn Real Enemies (Zombies, Skeletons) - NOT Wardens
             EntityType[] types = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER};
             for(int i=0; i<10 + (difficulty*2); i++) {
                 Entity e = types[i % types.length].create(world);
                 if (e instanceof LivingEntity) {
                     Vec3d pos = findSafeSpawnPos(world, centerPos, 15);
                     e.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
                     // ((LivingEntity)e).setAiDisabled(true); // Don't freeze, let them wander in dark
                     world.spawnEntity(e);
                     actors.add((LivingEntity)e);
                 }
             }
        });

        // --- SCENE 1: Blind Search (POV) ---
        Vec3d camPOV = centerPos.add(0, 1.6, 0);
        final Entity[] cameraRef = new Entity[1];
        
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camPOV, 0, 0);
            player.setCameraEntity(cameraRef[0]);
            // Heartbeat
            player.playSound(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1f, 1f);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;

        // Nervous look around
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camPOV, camPOV, centerPos.add(5, 1.6, 0), centerPos.add(-5, 1.6, 5), 4000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 2: The Blind Shot (Over Shoulder) ---
        Vec3d camShoulder = centerPos.add(-0.5, 1.7, -0.5);
        Vec3d aimTarget = centerPos.add(0, 1.5, 10); // Aiming into dark
        
        server.execute(() -> {
             // Simulate bow pull sound
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ITEM_CROSSBOW_LOADING_END, SoundCategory.PLAYERS, 1f, 1f);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camShoulder, camShoulder, aimTarget, aimTarget, 2000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 3: The Impact (The Reveal) ---
        Vec3d impactPos = centerPos.add(0, 1.5, 15);
        
        server.execute(() -> {
             // Fire Spectral Arrow visuals
             net.minecraft.entity.projectile.PersistentProjectileEntity arrow = net.minecraft.entity.EntityType.SPECTRAL_ARROW.create(world);
             arrow.refreshPositionAndAngles(centerPos.x, centerPos.y+1.5, centerPos.z, 0, 0);
             arrow.setVelocity(0, 0, 1, 1f, 0); // Straight Z
             world.spawnEntity(arrow);
             
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1f, 1f);
             
             // Reveal one random actor
             if (!actors.isEmpty()) {
                 // Ensure glowing is visible even in darkness by adding LONG glowing
                 actors.get(0).addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, 200, 0, false, false, false));
             }
        });
        
        Vec3d camLong = centerPos.add(5, 2, 5); 
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camLong, camLong, impactPos, impactPos, 1500, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 4: The Radar Pulse (Top Down) ---
        Vec3d camTop = centerPos.add(0, 15, 0); // Lower top down
        
        // Radar Thread (Toggles glowing on/off)
        Thread radar = new Thread(() -> {
            try {
                for(int i=0; i<4; i++) { // 4 pulses
                     server.execute(() -> {
                         world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 0.5f, 2f);
                         for(LivingEntity e : actors) { // Real enemies glow
                             e.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, 30, 0, false, false, false)); 
                         }
                     });
                     Thread.sleep(2000); 
                }
            } catch(Exception ignored){}
        });
        radar.start();
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camTop, camTop.add(0, -5, 0), centerPos, centerPos, 6000, CinematicDirector.CameraEngine.Effect.SUSPENSE);


        // --- SCENE 5: The Warden Reveal (Low Angle) - CINEMATIC ONLY ---
        Vec3d wardenSpawn = findSafeSpawnPos(world, centerPos.add(0, 0, 5), 3);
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
             
             world.playSound(null, wardenSpawn.x, wardenSpawn.y, wardenSpawn.z, SoundEvents.ENTITY_WARDEN_EMERGE, SoundCategory.HOSTILE, 5f, 0.8f);
             world.emitGameEvent(net.minecraft.world.event.GameEvent.SHRIEK, wardenSpawn, net.minecraft.world.event.GameEvent.Emitter.of(w));
             w.setPose(net.minecraft.entity.EntityPose.ROARING); 
        });
        
        Vec3d camLow5 = wardenSpawn.add(1, 0.5, 1);
        Vec3d lookUp = wardenSpawn.add(0, 3, 0);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camLow5, camLow5, lookUp, lookUp, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 6: Sonic Attack (SlowMo) ---
        Vec3d camFace = centerPos.add(0, 1.6, 0);
        server.execute(() -> {
             if (wardenRef[0] != null) {
                 world.spawnParticles(net.minecraft.particle.ParticleTypes.SONIC_BOOM, wardenRef[0].getX(), wardenRef[0].getEyeY(), wardenRef[0].getZ(), 1, 0, 0, 0, 0);
                 player.damage(world.getDamageSources().sonicBoom(wardenRef[0]), 0.1f);
             }
             applySelectiveSlowMotion(List.of(player), actors);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camFace, camFace.add(0,0,2), wardenSpawn, wardenSpawn, 1500, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 7: Fin (Blackout & Cleanup) ---
        server.execute(() -> {
            player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.DARKNESS);
            player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
            for(LivingEntity e : actors) e.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.GLOWING);
            
            // CLEANUP: Despawn Warden so it doesn't kill player
            for(LivingEntity c : cinematicActors) {
                c.discard();
            }
        });
        Thread.sleep(1000);

        startGame(player, camera, actors, "¡OSCURIDAD ETERNA!", "darkness", difficulty, waves, originalPos);
    }

    // --- CHICKEN (The Feather Plague) ---
    private static void sceneChicken(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>();
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        // 0. SETUP: Farm Pen (Grouped spawn)
        server.execute(() -> {
             world.setTimeOfDay(1000); // Day
             world.setWeather(6000, 0, false, false); // Clear
             
             spawnPlayerClone(world, player, actors);

             player.changeGameMode(GameMode.SPECTATOR);
             player.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, player.getYaw(), player.getPitch());
             
             // Ground Army (Baby Zombies on Chickens)
             for(int i=0; i<20; i++) {
                 ChickenEntity c = EntityType.CHICKEN.create(world);
                 Vec3d pos = findSafeSpawnPos(world, centerPos, 5);
                 c.refreshPositionAndAngles(pos.x, pos.y, pos.z, (float)Math.random()*360, 0);
                 
                 ZombieEntity z = EntityType.ZOMBIE.create(world);
                 z.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
                 z.setBaby(true);
                 z.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SHOVEL));
                 
                 world.spawnEntity(c);
                 world.spawnEntity(z);
                 z.startRiding(c);
                 actors.add(c); // Add mounts to actors list
                 actors.add(z);
             }
        });

        // --- SCENE 1: Suspicious Farm (Eye Level) ---
        Vec3d camFarm = centerPos.add(8, 1, 8); 
        final Entity[] cameraRef = new Entity[1];
        
        server.execute(() -> {
            cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, camFarm, 0, 0);
            player.setCameraEntity(cameraRef[0]);
             // Only clucking
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_CHICKEN_AMBIENT, SoundCategory.NEUTRAL, 1f, 1f);
        });
        Thread.sleep(50);
        Entity camera = cameraRef[0];
        if (camera == null) return;
        
        // Static look
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camFarm, camFarm, centerPos, centerPos, 2000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 2: The Reveal (Pedestal Up) ---
        Vec3d camRevealStart = camFarm;
        Vec3d camRevealEnd = camFarm.add(0, 3, 0); // Up
        
        server.execute(() -> {
             // Zombies growl
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 1f, 1.5f); // Pitch 1.5
             // Face camera
             for(LivingEntity e : actors) {
                 if (e instanceof ZombieEntity) e.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, camRevealEnd);
             }
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camRevealStart, camRevealEnd, centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 3: The Stampede (Tracking Low Angle) ---
        Vec3d trackStart = centerPos.add(5, 0.5, 5);
        Vec3d trackEnd = centerPos.add(5, 0.5, -15);
        
        server.execute(() -> {
             for(LivingEntity e : actors) {
                 if (e instanceof ChickenEntity) {
                     e.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 100, 4, false, false));
                     // Scatter
                     e.setVelocity((Math.random()-0.5)*2, 0, (Math.random()-0.5)*2);
                 }
             }
             world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_CHICKEN_HURT, SoundCategory.NEUTRAL, 1f, 1f);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), trackStart, trackEnd, centerPos, centerPos, 3000, CinematicDirector.CameraEngine.Effect.HANDHELD);


        // --- SCENE 4: Air Force (Tilt Up) ---
        Vec3d camTilt = centerPos.add(10, 1, 10);
        Vec3d lookGround = centerPos;
        Vec3d lookSky = centerPos.add(0, 20, 0);
        
        final LivingEntity[] bomberRef = new LivingEntity[1];
        server.execute(() -> {
             // Spawn Bombers high up
             Vec3d airSpawn = centerPos.add(0, 25, 0);
             ChickenEntity c = EntityType.CHICKEN.create(world);
             c.refreshPositionAndAngles(airSpawn.x, airSpawn.y, airSpawn.z, 0, 0);
             
             CreeperEntity creeper = EntityType.CREEPER.create(world);
             creeper.refreshPositionAndAngles(airSpawn.x, airSpawn.y, airSpawn.z, 0, 0);
             creeper.setCustomName(net.minecraft.text.Text.of("Bombardero"));
             
             world.spawnEntity(c);
             world.spawnEntity(creeper);
             creeper.startRiding(c);
             actors.add(creeper); // Add to actors to cleanup later (chicken handles itself mostly but good to track)
             actors.add(c);
             bomberRef[0] = c;
        });

        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camTilt, camTilt, lookGround, lookSky, 2000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 5: Flight of Death (Follow) ---
        server.execute(() -> {
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_CREEPER_PRIMED, SoundCategory.HOSTILE, 1f, 1f);
        });
        
        // We need to guess where the chicken is falling. It falls slow.
        // Let's attach camera relative to it? Or just interp down.
        Vec3d airStart = centerPos.add(5, 20, 5);
        Vec3d airEnd = centerPos.add(2, 2, 2);
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), airStart, airEnd, centerPos.add(0,10,0), centerPos, 4000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 6: The Impact (Crash Zoom + SlowMo) ---
        Vec3d impactCam = centerPos.add(1, 0.5, 1);
        server.execute(() -> {
             applySelectiveSlowMotion(List.of(player), actors);
             // TNT visual
             net.minecraft.entity.TntEntity tnt = net.minecraft.entity.EntityType.TNT.create(world);
             tnt.refreshPositionAndAngles(centerPos.x, centerPos.y, centerPos.z, 0, 0);
             tnt.setFuse(0); // Explode instantly (next tick)
             world.spawnEntity(tnt);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), airEnd, impactCam, centerPos, centerPos, 500, CinematicDirector.CameraEngine.Effect.IMPACT);


        // --- SCENE 7: Feathers (Particles) ---
        server.execute(() -> {
             world.spawnParticles(new net.minecraft.particle.ItemStackParticleEffect(net.minecraft.particle.ParticleTypes.ITEM, new ItemStack(Items.FEATHER)), centerPos.x, centerPos.y+1, centerPos.z, 100, 2, 2, 2, 0.1);
             player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
        });
        Thread.sleep(1000);

        startGame(player, camera, actors, "¡LA PLAGA DE PLUMAS!", "chicken", difficulty, waves, originalPos);
    }

    // --- ANVIL RAIN (The Weight of the Sky) ---
    private static void sceneAnvil(ServerPlayerEntity player, int difficulty, int waves) throws InterruptedException {
        ServerWorld world = (ServerWorld) player.getWorld();
        MinecraftServer server = player.getServer();
        List<LivingEntity> actors = new ArrayList<>(); // No mobs, just for consistent API
        
        final Vec3d centerPos = player.getPos();
        final Vec3d originalPos = player.getPos();

        server.execute(() -> {
             // 0. SETUP
             world.setTimeOfDay(6000); // Noon
             world.setWeather(6000, 0, false, false);
             
             spawnPlayerClone(world, player, actors);

             player.changeGameMode(GameMode.SPECTATOR);
             player.teleport(world, centerPos.x, centerPos.y + 0.5, centerPos.z, player.getYaw(), player.getPitch());
        });

        // Cleanup Thread (Simulates the Command Block loop)
        Thread cleanupThread = new Thread(() -> {
            try {
                for(int i=0; i<150; i++) { // 15 seconds
                    if(!world.getPlayers().contains(player)) break;
                    server.execute(() -> {
                        // Scan for Damaged Anvils on ground
                        BlockPos.iterate(net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(-20, -5, -20)), net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(20, 5, 20))).forEach(pos -> {
                             net.minecraft.block.BlockState state = world.getBlockState(pos);
                             if (state.isOf(net.minecraft.block.Blocks.DAMAGED_ANVIL)) {
                                 // Particle Cloud
                                 world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, 10, 0.5, 0.5, 0.5, 0.1);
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
            net.minecraft.entity.FallingBlockEntity anvil = net.minecraft.entity.FallingBlockEntity.spawnFromBlock(world, net.minecraft.util.math.BlockPos.ofFloored(centerPos.add(1, 10, 0)), net.minecraft.block.Blocks.DAMAGED_ANVIL.getDefaultState());
            anvil.updatePosition(centerPos.x+1, centerPos.y+10, centerPos.z);
            anvil.setHurtEntities(2.0f, 40);
            world.spawnEntity(anvil);
        });
        // Time for fall roughly sqrt(2*10/9.8) = 1.4s. 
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
            world.spawnEntity(killer);
        });
        
        CinematicDirector.CameraEngine.moveCameraEntity(camera, List.of(player), camFace, camFace, centerPos.add(0, 1.6, 0), centerPos.add(0, 1.6, 0), 1000, CinematicDirector.CameraEngine.Effect.STEADICAM);


        // --- SCENE 6: The Crush (Blackout) ---
        server.execute(() -> {
            player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 60, 1, false, false, false));
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z, SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1f, 1f);
            // player.kill(); // Too harsh? Maybe just damage. The anvil should kill if it hits.
            player.damage(world.getDamageSources().fallingAnvil(null), 1000f);
        });
        Thread.sleep(1000);

        startGame(player, camera, actors, "¡LLUVIA DE YUNQUES!", "anvil", difficulty, waves, originalPos);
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
                     net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(arenaPos).expand(5);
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

                Vec3d feetPos = center.add(2, 0, 2);
                Vec3d facePos = center.add(1.5, 1.8, 1.5);
                Vec3d npcEyes = adminNPC.getEyePos();

                final Entity[] cameraRef = new Entity[1];
                server.execute(() -> {
                    cameraRef[0] = (Entity) CinematicDirector.CameraEngine.spawnCamera(world, feetPos, 0, 0); 
                    for(ServerPlayerEntity t : targets) {
                         t.changeGameMode(GameMode.SPECTATOR);
                         t.setCameraEntity(cameraRef[0]);
                         // Spawn Clones for targets too? Admin event handled differently as they are teleported together
                         // But admin might want to see himself too. 
                         // For now focusing on main cinematic flow.
                    }
                });
                Thread.sleep(50);

                Runnable sayIntro = () -> server.execute(() -> {
                     adminNPC.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                     targets.forEach(t -> t.sendMessage(Text.literal("<Administrator> Bienvenidos a mi Arena.").formatted(Formatting.RED, Formatting.BOLD), false));
                     world.playSound(null, arenaPos, SoundEvents.ENTITY_VILLAGER_TRADE, SoundCategory.HOSTILE, 1f, 0.5f);
                });
                
                Runnable sayRules = () -> server.execute(() -> {
                     adminNPC.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                     targets.forEach(t -> t.sendMessage(Text.literal("<Administrator> Solo uno podrá salir con vida. ¡Que comiencen los juegos!").formatted(Formatting.GOLD), false));
                });
                
                sayIntro.run();
                CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], targets, feetPos, facePos, npcEyes, npcEyes, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);
                
                Thread.sleep(1000);
                sayRules.run();
                
                Vec3d widePos = center.add(0, 15, -15);
                CinematicDirector.CameraEngine.moveCameraEntity(cameraRef[0], targets, facePos, widePos, npcEyes, center, 3000, CinematicDirector.CameraEngine.Effect.STEADICAM);
                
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

    private static void playDisturbedSound(ServerPlayerEntity player, net.minecraft.sound.SoundEvent sound, float vol, float pitch) {
        player.getServer().execute(() -> player.playSound(sound, vol, pitch));
    }

    private static void startGame(ServerPlayerEntity player, Entity camera, List<LivingEntity> actors, String titleMsg, String eventType, int difficulty, int waves, Vec3d restorePos) {
        player.getServer().execute(() -> {
            if (camera != null) {
                player.setCameraEntity(player);
                camera.discard();
            }
            
            player.teleport((ServerWorld)player.getWorld(), restorePos.x, restorePos.y, restorePos.z, player.getYaw(), player.getPitch());
            player.changeGameMode(GameMode.SURVIVAL);
            
            player.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("⚡ " + titleMsg + " ⚡").formatted(Formatting.RED, Formatting.BOLD)));
            player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Sobrevive a las " + waves + " oleadas").formatted(Formatting.GOLD)));
            
            for(LivingEntity actor : actors) {
                actor.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
                actor.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE);
            }
            player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
            
            player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
            
            WaveManager.startEvent(Collections.singletonList(player), eventType, 1, waves, difficulty, currentTrollMode, currentSchizoTargets);
            CinematicDirector.finishCinematic();
        });
    }
}