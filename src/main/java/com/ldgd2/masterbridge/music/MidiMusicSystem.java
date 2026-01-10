package com.ldgd2.masterbridge.music;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;

import javax.sound.midi.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

public class MidiMusicSystem {

    private static MidiMusicSystem instance;
    private final MinecraftServer server;
    private Sequencer sequencer;
    private Receiver customReceiver;
    
    // Playlist State
    private final List<File> currentPlaylist = new ArrayList<>();
    private int playlistIndex = 0;
    private boolean isLoopingPlaylist = false;
    private boolean isShuffled = false;
    
    // Playback State
    private File currentFile;
    private float currentTempo = 1.0f;
    private boolean isPaused = false;
    
    // Volume / Fade
    private float masterVolume = 1.0f;
    private boolean fadingOut = false;

    // Fallback System
    private SoundEvent currentFallbackSound;
    private final List<SoundEvent> fallbackDiscs = new ArrayList<>();
    
    // Listener Scope
    private final Set<UUID> listeners = Collections.synchronizedSet(new HashSet<>());

    public static MidiMusicSystem getInstance(MinecraftServer server) {
        if (instance == null) {
            instance = new MidiMusicSystem(server);
        }
        return instance;
    }
    
    public static MidiMusicSystem getInstance() {
        return instance;
    }

    private MidiMusicSystem(MinecraftServer server) {
        this.server = server;
        initMidi();
        initFallbackDiscs();
    }

    private void initMidi() {
        try {
            // Attempt 1: Find a specific "Sequencer" device that is NOT the default connected one
            MidiDevice.Info[] infos = MidiSystem.getMidiDeviceInfo();
            for (MidiDevice.Info info : infos) {
                if (info.getName().toLowerCase().contains("sequencer") && !info.getName().toLowerCase().contains("synthesizer")) {
                   try {
                       MidiDevice device = MidiSystem.getMidiDevice(info);
                       if (device instanceof Sequencer) {
                           sequencer = (Sequencer) device;
                           sequencer.open();
                           System.out.println("MIDI System: Using device " + info.getName());
                           break;
                       }
                   } catch (Exception ignored) {}
                }
            }

            // Attempt 2: Fallback to default
            if (sequencer == null) {
                try {
                    sequencer = MidiSystem.getSequencer(false);
                    sequencer.open();
                } catch (MidiUnavailableException | IllegalArgumentException e) {
                    // Start soft synthesizer loop failure logic check
                    // If we can't open a sequencer, we are likely headless
                }
            }
            
            if (sequencer == null || !sequencer.isOpen()) {
                System.out.println("MIDI System: Audio unavailable (headless server?). MIDI features disabled.");
                sequencer = null;
                return;
            }
            
            // Cleanup existing connections
            for (Transmitter t : sequencer.getTransmitters()) {
                t.close();
            }
            
            Transmitter transmitter = sequencer.getTransmitter();
            customReceiver = new MinecraftMidiReceiver();
            transmitter.setReceiver(customReceiver);
            
            sequencer.addMetaEventListener(meta -> {
                if (meta.getType() == 47) { 
                    server.execute(this::onTrackEnd);
                }
            });
            
            System.out.println("MIDI System initialized successfully.");
            
        } catch (Exception e) {
            System.err.println("MIDI System init failed (harmless if no audio): " + e.getMessage());
            if (sequencer != null && sequencer.isOpen()) sequencer.close();
            sequencer = null;
        }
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
        this.fadingOut = false;
        
        File folder = resolveFolder(category, type);
        if (folder == null || !folder.exists() || !folder.isDirectory()) {
            playFallbackMusic(category, type);
            return;
        }
        
        // Critical: If MIDI system failed to init, play fallback immediately
        if (sequencer == null) {
            playFallbackMusic(category, type);
            return;
        }
        
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".mid") || name.endsWith(".midi"));
        if (files == null || files.length == 0) {
            playFallbackMusic(category, type);
            return;
        }
        
        currentPlaylist.addAll(Arrays.asList(files));
        if (isShuffled) Collections.shuffle(currentPlaylist);
        
        playlistIndex = 0;
        playNextInPlaylist();
        
        // Only notify listeners
        Text msg = Text.literal("🎵 Playing: " + category + " [" + type + "]").formatted(Formatting.GRAY);
        for(ServerPlayerEntity p : targets) {
             p.sendMessage(msg, false);
        }
    }
    
    // Helper used by existing code - deprecate or redirect to all players for now
    public void playPlaylist(String category, String type, boolean loopPlaylist) {
        playPlaylist(category, type, loopPlaylist, server.getPlayerManager().getPlayerList());
    }

    private void playFallbackMusic(String category, String type) {
        if (fallbackDiscs.isEmpty()) initFallbackDiscs();
        
        SoundEvent disc = fallbackDiscs.get(new Random().nextInt(fallbackDiscs.size()));
        currentFallbackSound = disc;
        
        Text msg = Text.literal("⚠ MIDI missing for " + category + "/" + type + ". Playing fallback: " + disc.getId().getPath()).formatted(Formatting.RED);
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> {
                p.sendMessage(msg, false);
                p.playSound(disc, 3.0f, 1.0f);
            });
    }

    public void stopWithFade(int ticks) {
        if (currentFallbackSound != null) {
            stop(); // Fallback sounds cannot fade easily, just stop.
            return;
        }

        if (sequencer == null || !sequencer.isRunning()) return;
        fadingOut = true;
        
        // Simple thread to lower volume
        new Thread(() -> {
            try {
                float step = 1.0f / (ticks / 2.0f); // Fast fade
                while (masterVolume > 0 && fadingOut) {
                    masterVolume -= step;
                    if (masterVolume < 0) masterVolume = 0;
                    Thread.sleep(50);
                }
                stop();
            } catch (InterruptedException e) {}
        }).start();
    }

    public void stop() {
        if (sequencer != null && sequencer.isOpen()) sequencer.stop();
        currentPlaylist.clear();
        currentFile = null;
        fadingOut = false;
        masterVolume = 1.0f;

        // Stop all records/music for current listeners
        StopSoundS2CPacket stopMusic = new StopSoundS2CPacket(null, SoundCategory.MUSIC);
        StopSoundS2CPacket stopRecords = new StopSoundS2CPacket(null, SoundCategory.RECORDS);
        
        server.getPlayerManager().getPlayerList().stream()
            .filter(p -> listeners.contains(p.getUuid()))
            .forEach(p -> {
                p.networkHandler.sendPacket(stopMusic);
                p.networkHandler.sendPacket(stopRecords);
            });

        if (currentFallbackSound != null) {
            currentFallbackSound = null;
        }
    }
    
    // --- Playlist Logic ---

    private void playNextInPlaylist() {
        if (currentPlaylist.isEmpty()) return;
        
        if (playlistIndex >= currentPlaylist.size()) {
            if (isLoopingPlaylist) {
                playlistIndex = 0;
                if (isShuffled) Collections.shuffle(currentPlaylist); // Reshuffle on repeat
            } else {
                stop();
                return;
            }
        }
        
        File nextFile = currentPlaylist.get(playlistIndex++);
        loadAndPlay(nextFile);
    }
    
    private void onTrackEnd() {
        playNextInPlaylist();
    }

    private void loadAndPlay(File file) {
        if (sequencer == null) return;
        try {
            Sequence sequence = MidiSystem.getSequence(file);
            sequencer.stop();
            sequencer.setSequence(sequence);
            sequencer.setTickPosition(0);
            sequencer.setTempoFactor(currentTempo);
            sequencer.start();
            currentFile = file;
        } catch (Exception e) {
            e.printStackTrace();
            // Skip broken file
            playNextInPlaylist();
        }
    }

    private File resolveFolder(String category, String type) {
        // Try standard config first
        Path p = FabricLoader.getInstance().getConfigDir().resolve("masterbridge/midi/" + category + "/" + type);
        File f = p.toFile();
        
        // If not found, try server_config (user specific setup)
        if (!f.exists()) {
             f = new File("server_config/masterbridge/midi/" + category + "/" + type);
        }
        return f;
    }
    
    public void setTempo(float factor) {
        this.currentTempo = factor;
        if (sequencer != null && sequencer.isOpen()) sequencer.setTempoFactor(factor);
    }

    // --- MIDI Receiver ---
    
    private class MinecraftMidiReceiver implements Receiver {
        @Override
        public void send(MidiMessage message, long timeStamp) {
            if (masterVolume <= 0.01f) return; // Mute optimization
            
            if (message instanceof ShortMessage) {
                ShortMessage sm = (ShortMessage) message;
                if (sm.getCommand() == ShortMessage.NOTE_ON && sm.getData2() > 0) {
                    playNoteInGame(sm.getChannel(), sm.getData1(), sm.getData2());
                }
            }
        }
        @Override public void close() {}
    }

    private void playNoteInGame(int channel, int note, int velocity) {
        server.execute(() -> {
            // 1. Pitch Correction (54-78)
            int mappedNote = note;
            while (mappedNote < 54) mappedNote += 12;
            while (mappedNote > 78) mappedNote -= 12;
            float pitch = (float) Math.pow(2.0, (mappedNote - 66.0) / 12.0);

            // 2. Instrument
            SoundEvent instrument = SoundEvents.BLOCK_NOTE_BLOCK_HARP.value();
            float vol = (velocity / 127.0f) * 1.5f * masterVolume; // Apply Master Volume

            if (channel == 9) {
                if (note == 35 || note == 36) instrument = SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value();
                else if (note == 38 || note == 40) instrument = SoundEvents.BLOCK_NOTE_BLOCK_SNARE.value();
                else if (note >= 42 && note <= 46) instrument = SoundEvents.BLOCK_NOTE_BLOCK_HAT.value();
                else instrument = SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value();
                pitch = 1.0f;
            } else {
                if (note < 45) instrument = SoundEvents.BLOCK_NOTE_BLOCK_BASS.value();
            }

            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                 if (listeners.contains(p.getUuid())) {
                     // Send packet directly to avoid signature ambiguity
                     net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket packet = new net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket(
                         net.minecraft.registry.Registries.SOUND_EVENT.getEntry(instrument),
                         SoundCategory.RECORDS,
                         p.getX(), p.getY(), p.getZ(),
                         vol, pitch, server.getOverworld().getRandom().nextLong()
                     );
                     p.networkHandler.sendPacket(packet);
                 }
            }
        });
    }

    // Legacy/Command methods support
    public void pause() { if (sequencer != null) { if (sequencer.isRunning()) sequencer.stop(); else sequencer.start(); } }
    public void next() { playNextInPlaylist(); }
    // --- Smart Search & Legacy Support ---

    public void play(String name, ServerPlayerEntity p) { 
        listeners.clear();
        listeners.add(p.getUuid());

        // Check if MIDI is available
        if (sequencer == null) {
            p.sendMessage(Text.literal("⚠ MIDI System is unavailable (no audio device).").formatted(Formatting.RED), false);
            return;
        }

        File found = findSmartMidi(name);
        if (found != null) {
            stop();
            currentPlaylist.add(found);
            playNextInPlaylist();
            p.sendMessage(Text.literal("▶ Playing: " + found.getName()).formatted(Formatting.GREEN), false);
            p.sendMessage(Text.literal("Path: " + found.getParentFile().getName() + "/" + found.getName()).formatted(Formatting.GRAY), false);
        } else {
             p.sendMessage(Text.literal("✗ No se encontró ninguna canción llamada: '" + name + "'").formatted(Formatting.RED), false);
             p.sendMessage(Text.literal("Usa $midi list para ver las disponibles.").formatted(Formatting.YELLOW), false);
        }
    }

    public List<String> listFiles() { 
        return discoverAllFiles().stream()
                .map(File::getName)
                .distinct()
                .sorted()
                .collect(java.util.stream.Collectors.toList());
    }

    private File findSmartMidi(String query) {
        String cleanQuery = query.toLowerCase().replace(".mid", "").replace(".midi", "").trim();
        List<File> all = discoverAllFiles();
        
        // 1. Exact Match (ignoring case/extension)
        for (File f : all) {
            String fName = f.getName().toLowerCase().replace(".mid", "").replace(".midi", "");
            if (fName.equals(cleanQuery)) return f;
        }
        
        // 2. Partial Match
        for (File f : all) {
            String fName = f.getName().toLowerCase();
            if (fName.contains(cleanQuery)) return f;
        }
        return null;
    }

    private List<File> discoverAllFiles() {
        List<File> results = new ArrayList<>();
        // Roots
        List<File> roots = new ArrayList<>();
        roots.add(FabricLoader.getInstance().getConfigDir().resolve("masterbridge/midi").toFile());
        roots.add(new File("server_config/masterbridge/midi"));
        
        for (File root : roots) {
            if (root.exists() && root.isDirectory()) {
                try (java.util.stream.Stream<Path> stream = Files.walk(root.toPath())) {
                     stream.filter(Files::isRegularFile)
                           .filter(p -> p.toString().endsWith(".mid") || p.toString().endsWith(".midi"))
                           .forEach(p -> results.add(p.toFile()));
                } catch (IOException e) { e.printStackTrace(); }
            }
        }
        return results;
    }

    public void queue(String name, ServerPlayerEntity p) { /*...*/ }
    public void setLoop(boolean b) { this.isLoopingPlaylist = b; }
}
