package com.ldgd2.masterbridge.music;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Advanced OGG Music System for playing custom audio through Minecraft's resource pack system.
 * Features: Volume control, Pitch adjustment, Speed control, Playlists, Pause/Resume, Next/Previous
 */
public class OggMusicSystem {

    private static OggMusicSystem instance;
    private final MinecraftServer server;
    
    // Playlist State
    private final List<SoundRegistration> currentPlaylist = new ArrayList<>();
    private int playlistIndex = 0;
    private boolean isLoopingPlaylist = false;
    private boolean isShuffled = false;
    
    // Playback State
    private SoundRegistration currentSound;
    private boolean isPaused = false;
    private long pauseTime = 0;
    
    // Audio Effects
    private float masterVolume = 1.0f;
    private float pitch = 1.0f;
    private float speed = 1.0f; // Simulated through pitch
    private boolean fadingOut = false;
    
    // Fallback System
    private SoundEvent currentFallbackSound;
    private final List<SoundEvent> fallbackDiscs = new ArrayList<>();
    
    // Listener Scope - tracks which players should hear the music
    private final Set<UUID> listeners = Collections.synchronizedSet(new HashSet<>());
    
    // Track currently playing sounds per player for proper stopping
    private final Map<UUID, Identifier> activePlayerSounds = new ConcurrentHashMap<>();
    
    // Sound Registry - maps category/type/file to SoundEvent
    private final Map<String, SoundRegistration> soundRegistry = new ConcurrentHashMap<>();
    
    // Auto-advance timer for playlist
    private int tickCounter = 0;
    private int currentTrackDuration = 0; // In ticks (20 ticks = 1 second)
    
    // Flag-based music control system
    private boolean isIntroMusic = false;
    private boolean isFinishIntro = false; // Set by event/minigame manager when intro ends
    private boolean isEventFinish = false; // Set by event manager when event ends
    private boolean isMiniGameFinish = false; // Set by minigame manager when minigame ends
    
    // Gameplay music info for auto-transition after intro
    private String queuedGameplayCategory = null;
    private String queuedGameplayType = null;
    private List<ServerPlayerEntity> queuedGameplayTargets = null;

    public static OggMusicSystem getInstance(MinecraftServer server) {
        if (instance == null) {
            instance = new OggMusicSystem(server);
        }
        return instance;
    }
    
    public static OggMusicSystem getInstance() {
        return instance;
    }

    private OggMusicSystem(MinecraftServer server) {
        this.server = server;
        initFallbackDiscs();
        discoverAndRegisterSounds();
    }

    private void initFallbackDiscs() {
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_13.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_CAT.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_BLOCKS.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_CHIRP.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_FAR.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_MALL.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_MELLOHI.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_STAL.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_STRAD.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_WAIT.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_WARD.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_PIGSTEP.value());
        fallbackDiscs.add(SoundEvents.MUSIC_DISC_OTHERSIDE.value());
    }

    /**
     * Scans the music folder and registers all OGG files as sound events.
     * Structure: server_config/masterbridge/music/{category}/{type}/song.ogg
     * Registered as: masterbridge:{category}.{type}.{filename}
     */
    private void discoverAndRegisterSounds() {
        soundRegistry.clear();
        
        List<File> roots = new ArrayList<>();
        roots.add(FabricLoader.getInstance().getConfigDir().resolve("masterbridge/music").toFile());
        roots.add(new File("server_config/masterbridge/music"));
        
        for (File root : roots) {
            if (!root.exists() || !root.isDirectory()) continue;
            
            try (Stream<Path> stream = Files.walk(root.toPath())) {
                stream.filter(Files::isRegularFile)
                      .filter(p -> p.toString().toLowerCase().endsWith(".ogg"))
                      .forEach(this::registerSound);
            } catch (IOException e) {
                System.err.println("Error scanning music folder: " + e.getMessage());
            }
        }
        
        System.out.println("OGG Music System: Registered " + soundRegistry.size() + " sound(s).");
    }

    private void registerSound(Path oggFile) {
        try {
            // Extract category/type/filename from path
            // Example: server_config/masterbridge/music/minigames/dragonescape/intro/song1.ogg
            String fullPath = oggFile.toString().replace("\\", "/");
            int musicIndex = fullPath.indexOf("/music/");
            if (musicIndex == -1) return;
            
            String relativePath = fullPath.substring(musicIndex + 7); // After "/music/"
            String[] parts = relativePath.split("/");
            
            if (parts.length < 3) return; // Need at least category/type/filename
            
            String category = parts[0];
            String type = parts[1];
            String filename = parts[parts.length - 1].replace(".ogg", "");
            
            // Build identifier: masterbridge:category.type.filename
            String soundPath = category + "." + type + "." + filename.toLowerCase().replace(" ", "_");
            Identifier soundId = Identifier.of("masterbridge", soundPath);
            
            // Register the sound event
            SoundEvent soundEvent = SoundEvent.of(soundId);
            Registry.register(Registries.SOUND_EVENT, soundId, soundEvent);
            
            // Store registration info
            String key = category + "/" + type + "/" + filename;
            SoundRegistration registration = new SoundRegistration(soundEvent, soundId, oggFile.toFile(), category, type, filename);
            soundRegistry.put(key, registration);
            
            System.out.println("Registered sound: " + soundId + " -> " + oggFile.getFileName());
            
        } catch (Exception e) {
            System.err.println("Failed to register sound: " + oggFile + " - " + e.getMessage());
        }
    }

    // --- Public API ---

    /**
     * Plays a specific folder content for a list of players.
     * @param category The event name (e.g., "minigames/dragonescape", "waves/apocalypse", "admin_abuse")
     * @param type The type (e.g., "intro", "gameplay", "loot")
     * @param loopPlaylist If true, reshuffles and repeats when done.
     * @param targets The list of players who should hear this music.
     */
    public void playPlaylist(String category, String type, boolean loopPlaylist, List<ServerPlayerEntity> targets) {
        stop(); // Clear previous session
        
        // Ensure new targets have their music stopped
        StopSoundS2CPacket stopMusic = new StopSoundS2CPacket(null, SoundCategory.MUSIC);
        StopSoundS2CPacket stopRecords = new StopSoundS2CPacket(null, SoundCategory.RECORDS);
        for(ServerPlayerEntity p : targets) {
             p.networkHandler.sendPacket(stopMusic);
             p.networkHandler.sendPacket(stopRecords);
        }
        
        // Update listeners
        listeners.clear();
        for(ServerPlayerEntity p : targets) listeners.add(p.getUuid());

        this.isLoopingPlaylist = loopPlaylist;
        this.isShuffled = true;
        this.masterVolume = 1.0f;
        this.pitch = 1.0f;
        this.speed = 1.0f;
        this.fadingOut = false;
        
        // Check if this is intro music
        this.isIntroMusic = type.toLowerCase().contains("intro");
        this.isFinishIntro = false; // Reset intro finish flag
        
        // Find all sounds matching category/type
        List<SoundRegistration> matchingSounds = new ArrayList<>();
        for (Map.Entry<String, SoundRegistration> entry : soundRegistry.entrySet()) {
            SoundRegistration reg = entry.getValue();
            if (reg.category.equals(category) && reg.type.equals(type)) {
                matchingSounds.add(reg);
            }
        }
        
        // FALLBACK: If no exact match, pick ANY random music from the library
        if (matchingSounds.isEmpty()) {
            playFallbackMusic(category, type, targets);
            return;
        }
        
        currentPlaylist.addAll(matchingSounds);
        if (isShuffled) Collections.shuffle(currentPlaylist);
        
        playlistIndex = 0;
        playNextInPlaylist();
        
        // Notify listeners
        Text msg = Text.literal("🎵 Playing: " + category + " [" + type + "] (OGG)").formatted(Formatting.AQUA);
        for(ServerPlayerEntity p : targets) {
             p.sendMessage(msg, false);
        }
    }
    
    // Helper used by existing code - redirect to all players
    public void playPlaylist(String category, String type, boolean loopPlaylist) {
        playPlaylist(category, type, loopPlaylist, server.getPlayerManager().getPlayerList());
    }

    private void playFallbackMusic(String category, String type, List<ServerPlayerEntity> targets) {
        System.out.println("⚠ No OGG music found for " + category + "/" + type + ". Searching for random fallback...");
        
        // First, try to find ANY OGG music from the library (intro or gameplay, doesn't matter)
        List<SoundRegistration> allAvailableMusic = new ArrayList<>(soundRegistry.values());
        
        if (!allAvailableMusic.isEmpty()) {
            // Pick a random song from ALL available music
            Collections.shuffle(allAvailableMusic);
            SoundRegistration randomMusic = allAvailableMusic.get(0);
            
            currentPlaylist.clear();
            currentPlaylist.add(randomMusic);
            playlistIndex = 0;
            
            // If this is for an intro, mark it so duration is limited
            this.isIntroMusic = type.toLowerCase().contains("intro");
            
            playNextInPlaylist();
            
            // Notify players
            Text msg = Text.literal("⚠ No música específica para " + category + "/" + type).formatted(Formatting.YELLOW);
            Text msg2 = Text.literal("🎲 Usando fallback aleatorio: " + randomMusic.filename + " (" + randomMusic.category + "/" + randomMusic.type + ")").formatted(Formatting.GOLD);
            
            for(ServerPlayerEntity p : targets) {
                p.sendMessage(msg, false);
                p.sendMessage(msg2, false);
            }
            
            System.out.println("✓ Fallback music selected: " + randomMusic.category + "/" + randomMusic.type + "/" + randomMusic.filename);
            return;
        }
        
        // If still no OGG files exist, use vanilla disc fallback
        System.out.println("⚠ No OGG files found in entire library. Using vanilla disc fallback.");
        if (fallbackDiscs.isEmpty()) initFallbackDiscs();
        
        SoundEvent disc = fallbackDiscs.get(new Random().nextInt(fallbackDiscs.size()));
        currentFallbackSound = disc;
        
        Text msg = Text.literal("⚠ No hay archivos OGG. Reproduciendo disco vanilla: " + disc.getId().getPath()).formatted(Formatting.RED);
        
        for(ServerPlayerEntity p : targets) {
            p.sendMessage(msg, false);
            p.playSound(disc, 3.0f, 1.0f);
        }
    }

    public void stopWithFade(int ticks) {
        if (currentFallbackSound != null) {
            stop();
            return;
        }

        if (currentSound == null) return;
        fadingOut = true;
        
        new Thread(() -> {
            try {
                float step = masterVolume / (ticks / 2.0f);
                float originalVolume = masterVolume;
                while (masterVolume > 0 && fadingOut) {
                    masterVolume -= step;
                    if (masterVolume < 0) masterVolume = 0;
                    Thread.sleep(50);
                }
                stop();
                masterVolume = originalVolume; // Reset for next playback
            } catch (InterruptedException e) {}
        }).start();
    }

    public void stop() {
        currentPlaylist.clear();
        currentSound = null;
        fadingOut = false;
        isPaused = false;
        tickCounter = 0;
        currentTrackDuration = 0;

        // Stop all sounds for current listeners
        StopSoundS2CPacket stopMusic = new StopSoundS2CPacket(null, SoundCategory.MUSIC);
        StopSoundS2CPacket stopRecords = new StopSoundS2CPacket(null, SoundCategory.RECORDS);
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> {
                p.networkHandler.sendPacket(stopMusic);
                p.networkHandler.sendPacket(stopRecords);
                
                // Stop specific sound if tracked
                Identifier soundId = activePlayerSounds.remove(p.getUuid());
                if (soundId != null) {
                    StopSoundS2CPacket stopSpecific = new StopSoundS2CPacket(soundId, SoundCategory.RECORDS);
                    p.networkHandler.sendPacket(stopSpecific);
                }
            });

        if (currentFallbackSound != null) {
            currentFallbackSound = null;
        }
    }
    
    // --- Playlist Controls ---

    private void playNextInPlaylist() {
        if (currentPlaylist.isEmpty()) return;
        
        if (playlistIndex >= currentPlaylist.size()) {
            if (isLoopingPlaylist) {
                playlistIndex = 0;
                if (isShuffled) Collections.shuffle(currentPlaylist);
            } else {
                stop();
                return;
            }
        }
        
        SoundRegistration nextSound = currentPlaylist.get(playlistIndex++);
        playSound(nextSound);
    }

    public void next() {
        if (currentPlaylist.isEmpty()) return;
        playNextInPlaylist();
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> p.sendMessage(Text.literal("⏭ Next Track").formatted(Formatting.GRAY), true));
    }

    public void previous() {
        if (currentPlaylist.isEmpty()) return;
        
        playlistIndex = Math.max(0, playlistIndex - 2); // Go back 2 (1 for current, 1 for previous)
        playNextInPlaylist();
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> p.sendMessage(Text.literal("⏮ Previous Track").formatted(Formatting.GRAY), true));
    }

    public void pause() {
        if (currentSound == null) return;
        
        isPaused = !isPaused;
        
        if (isPaused) {
            pauseTime = System.currentTimeMillis();
            // Stop current sound
            StopSoundS2CPacket stopPacket = new StopSoundS2CPacket(currentSound.identifier, SoundCategory.RECORDS);
            server.getPlayerManager().getPlayerList().stream()
                .filter(p -> listeners.contains(p.getUuid()))
                .forEach(p -> {
                    p.networkHandler.sendPacket(stopPacket);
                    p.sendMessage(Text.literal("⏸ Paused").formatted(Formatting.YELLOW), true);
                });
        } else {
            // Resume - replay the current sound
            playSound(currentSound);
            server.getPlayerManager().getPlayerList().stream()
                .filter(p -> listeners.contains(p.getUuid()))
                .forEach(p -> p.sendMessage(Text.literal("▶ Resumed").formatted(Formatting.GREEN), true));
        }
    }

    private void playSound(SoundRegistration sound) {
        if (sound == null) return;
        
        currentSound = sound;
        tickCounter = 0;
        currentTrackDuration = estimateTrackDuration(sound);
        
        // Calculate effective pitch (combines pitch and speed)
        float effectivePitch = pitch * speed;
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> {
                PlaySoundS2CPacket packet = new PlaySoundS2CPacket(
                    Registries.SOUND_EVENT.getEntry(sound.soundEvent),
                    SoundCategory.RECORDS,
                    p.getX(), p.getY(), p.getZ(),
                    masterVolume * 3.0f, // Increase base volume
                    effectivePitch,
                    server.getOverworld().getRandom().nextLong()
                );
                p.networkHandler.sendPacket(packet);
                activePlayerSounds.put(p.getUuid(), sound.identifier);
                
                // Send track info with intro indicator if applicable
                String trackInfo = "♪ Now Playing: " + sound.filename;
                if (isIntroMusic) {
                    trackInfo += " [INTRO - " + (currentTrackDuration/20) + "s]"; 
                }
                p.sendMessage(Text.literal(trackInfo).formatted(Formatting.AQUA), true);
            });
    }

    private int estimateTrackDuration(SoundRegistration sound) {
        // Estimate based on file size (rough approximation)
        // OGG files are typically ~1MB per minute at good quality
        // This is a fallback - ideally you'd parse the OGG header for exact duration
        try {
            long fileSize = sound.file.length();
            long estimatedSeconds = (fileSize / 1024 / 1024) * 60; // MB * 60 seconds
            return (int) (estimatedSeconds * 20); // Convert to ticks
        } catch (Exception e) {
            return 3600; // Default to 3 minutes if unknown
        }
    }

    /**
     * Called every server tick to handle flag-based music control
     */
    public void tick() {
        if (isPaused || currentSound == null) return;
        
        // Check if intro has finished - transition to gameplay music
        if (isIntroMusic && isFinishIntro) {
            System.out.println("[Music Control] Intro finished flag detected. Transitioning to gameplay music...");
            stop();
            
            // Start gameplay music if queued
            if (queuedGameplayCategory != null && queuedGameplayType != null && queuedGameplayTargets != null) {
                playPlaylist(queuedGameplayCategory, queuedGameplayType, true, queuedGameplayTargets);
            }
            
            // Reset flags and queue
            isFinishIntro = false;
            isIntroMusic = false;
            queuedGameplayCategory = null;
            queuedGameplayType = null;
            queuedGameplayTargets = null;
            return;
        }
        
        // Check if event/minigame has finished - fade out music
        if (isEventFinish || isMiniGameFinish) {
            String finishType = isEventFinish ? "Event" : "Minigame";
            System.out.println("[Music Control] " + finishType + " finished flag detected. Fading out music...");
            
            // Fade out over 3 seconds (60 ticks)
            stopWithFade(60);
            
            // Reset flags
            isEventFinish = false;
            isMiniGameFinish = false;
            return;
        }
        
        // Normal playlist advancement (only if not looping or if track duration exceeded)
        if (!currentPlaylist.isEmpty()) {
            tickCounter++;
            
            // Check if current track should be finished
            if (tickCounter >= currentTrackDuration) {
                playNextInPlaylist();
            }
        }
    }

    // --- Audio Effects ---

    public void setVolume(float volume) {
        this.masterVolume = Math.max(0.0f, Math.min(2.0f, volume));
        
        // If currently playing, update volume by replaying
        if (currentSound != null && !isPaused) {
            playSound(currentSound);
        }
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> p.sendMessage(Text.literal("🔊 Volume: " + String.format("%.0f%%", masterVolume * 100)).formatted(Formatting.GRAY), true));
    }

    public void setPitch(float pitch) {
        this.pitch = Math.max(0.5f, Math.min(2.0f, pitch));
        
        if (currentSound != null && !isPaused) {
            playSound(currentSound);
        }
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> p.sendMessage(Text.literal("🎵 Pitch: " + String.format("%.2f", pitch)).formatted(Formatting.GRAY), true));
    }

    public void setSpeed(float speed) {
        this.speed = Math.max(0.25f, Math.min(2.0f, speed));
        
        if (currentSound != null && !isPaused) {
            playSound(currentSound);
        }
        
        String speedText = speed < 1.0f ? "Slow Motion" : (speed > 1.0f ? "Fast Forward" : "Normal");
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> p.sendMessage(Text.literal("⏩ Speed: " + String.format("%.2fx", speed) + " (" + speedText + ")").formatted(Formatting.GRAY), true));
    }

    // --- Smart Search & Legacy Support ---

    public void play(String query, ServerPlayerEntity player) {
        listeners.clear();
        listeners.add(player.getUuid());

        SoundRegistration found = findSound(query);
        if (found != null) {
            stop();
            currentPlaylist.add(found);
            playlistIndex = 0;
            playNextInPlaylist();
            player.sendMessage(Text.literal("▶ Playing: " + found.filename).formatted(Formatting.GREEN), false);
            player.sendMessage(Text.literal("Path: " + found.category + "/" + found.type).formatted(Formatting.GRAY), false);
        } else {
             player.sendMessage(Text.literal("✗ No se encontró ninguna canción: '" + query + "'").formatted(Formatting.RED), false);
             player.sendMessage(Text.literal("Usa $ogg list para ver las disponibles.").formatted(Formatting.YELLOW), false);
        }
    }

    private SoundRegistration findSound(String query) {
        String cleanQuery = query.toLowerCase().trim();
        
        // 1. Exact filename match
        for (SoundRegistration reg : soundRegistry.values()) {
            if (reg.filename.toLowerCase().equals(cleanQuery)) return reg;
        }
        
        // 2. Partial filename match
        for (SoundRegistration reg : soundRegistry.values()) {
            if (reg.filename.toLowerCase().contains(cleanQuery)) return reg;
        }
        
        return null;
    }

    public List<String> listFiles() {
        return soundRegistry.values().stream()
                .map(reg -> reg.category + "/" + reg.type + "/" + reg.filename)
                .sorted()
                .collect(java.util.stream.Collectors.toList());
    }

    public void refreshSounds() {
        discoverAndRegisterSounds();
    }

    // --- Data Structures ---

    private static class SoundRegistration {
        final SoundEvent soundEvent;
        final Identifier identifier;
        final File file;
        final String category;
        final String type;
        final String filename;

        SoundRegistration(SoundEvent soundEvent, Identifier identifier, File file, String category, String type, String filename) {
            this.soundEvent = soundEvent;
            this.identifier = identifier;
            this.file = file;
            this.category = category;
            this.type = type;
            this.filename = filename;
        }
    }

    // --- Getters ---

    public float getVolume() { return masterVolume; }
    public float getPitch() { return pitch; }
    public float getSpeed() { return speed; }
    public boolean isPaused() { return isPaused; }
    public boolean isPlaying() { return currentSound != null && !isPaused; }
    public String getCurrentTrack() { 
        return currentSound != null ? currentSound.filename : "None"; 
    }
    public int getPlaylistSize() { return currentPlaylist.size(); }
    public int getCurrentTrackNumber() { return playlistIndex; }
    
    // --- Flag-Based Music Control API ---
    
    /**
     * Signals that the intro cinematic has finished.
     * The music system will stop intro music and transition to gameplay music.
     * Call this from your event/minigame manager when the intro ends.
     */
    public void finishIntro() {
        this.isFinishIntro = true;
        System.out.println("[Music Control] finishIntro() called - Will transition to gameplay music on next tick");
    }
    
    /**
     * Signals that the event has finished.
     * The music system will fade out the current music.
     * Call this from your event manager when the event ends.
     */
    public void finishEvent() {
        this.isEventFinish = true;
        System.out.println("[Music Control] finishEvent() called - Will fade out music on next tick");
    }
    
    /**
     * Signals that the minigame has finished.
     * The music system will fade out the current music.
     * Call this from your minigame manager when the minigame ends.
     */
    public void finishMiniGame() {
        this.isMiniGameFinish = true;
        System.out.println("[Music Control] finishMiniGame() called - Will fade out music on next tick");
    }
    
    /**
     * Queue gameplay music to start automatically after intro finishes.
     * Call this when starting an event/minigame with both intro and gameplay music.
     * 
     * @param category Event category (e.g., "minigames/dragonescape")
     * @param type Music type (should be "gameplay" or similar)
     * @param targets Players who should hear the music
     */
    public void queueGameplayMusic(String category, String type, List<ServerPlayerEntity> targets) {
        this.queuedGameplayCategory = category;
        this.queuedGameplayType = type;
        this.queuedGameplayTargets = targets;
        System.out.println("[Music Control] Queued gameplay music: " + category + "/" + type + " for " + targets.size() + " players");
    }
    
    /**
     * Starts an intro, then automatically transitions to gameplay music when intro finishes.
     * This is a convenience method that combines playPlaylist + queueGameplayMusic.
     * 
     * @param category Event category (e.g., "minigames/dragonescape")
     * @param targets Players who should hear the music
     */
    public void playIntroThenGameplay(String category, List<ServerPlayerEntity> targets) {
        // Queue gameplay music first
        queueGameplayMusic(category, "gameplay", targets);
        
        // Start intro music (don't loop)
        playPlaylist(category, "intro", false, targets);
        
        System.out.println("[Music Control] Started intro with auto-transition to gameplay for: " + category);
    }
}
