package com.ldgd2.masterbridge.cinematic;

import com.ldgd2.masterbridge.cinematic.effects.*;
import com.ldgd2.masterbridge.cinematic.math.EasingFunction;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Predefined cinematic paths and helper methods for creating cinematics
 */
public class CinematicPresets {
    private static final Map<String, Function<Vec3d, CinematicPath>> PRESETS = new HashMap<>();
    
    static {
        PRESETS.put("lightning_strike", CinematicPresets::createLightningStrike);
        PRESETS.put("epic_intro", CinematicPresets::createEpicIntro);
        PRESETS.put("dolly_zoom", CinematicPresets::createDollyZoom);
        PRESETS.put("death_cam", CinematicPresets::createDeathCam);
        PRESETS.put("admin_arrival", CinematicPresets::createAdminArrival);
    }
    
    /**
     * Gets a preset cinematic path
     */
    public static CinematicPath getPath(String name, Vec3d centerPos) {
        Function<Vec3d, CinematicPath> creator = PRESETS.get(name);
        if (creator != null) {
            return creator.apply(centerPos);
        }
        return null;
    }
    
    /**
     * Lists all available preset names
     */
    public static List<String> getAllPathNames() {
        return new ArrayList<>(PRESETS.keySet());
    }
    
    /**
     * Lightning Strike Cinematic
     * Dramatic zoom-in with flash, tilt, and effects
     */
    public static CinematicPath createLightningStrike(Vec3d targetPos) {
        List<Keyframe> frames = new ArrayList<>();
        
        // Frame 1: Wide shot (8 blocks away, high)
        frames.add(Keyframe.cinematic(
            targetPos.x, targetPos.y + 10, targetPos.z + 8,
            0f, -30f, 0f,  // Looking down at target
            70f,  // Normal FOV
            40,   // 2 seconds
            EasingFunction.EASE_IN_QUAD,
            List.of(),
            null
        ));
        
        // Frame 2: IMPACT - Close-up with dramatic effects
        frames.add(Keyframe.cinematic(
            targetPos.x + 1, targetPos.y + 3, targetPos.z + 2,
            15f, -10f, 15f,  // ← Tilted 15° (Dutch angle)
            100f,  // Wide FOV (panic feeling)
            10,    // 0.5 seconds (fast cut)
            EasingFunction.EASE_OUT_CUBIC,
            List.of(
                LightningTrigger.nearby(),
                TitleTrigger.Presets.LIGHTNING_STRIKE,
                SoundTrigger.Presets.THUNDER
            ),
            ShaderConfig.SIN_CITY  // ← Black & white + red
        ));
        
        // Frame 3: Slow pullback with shake
        frames.add(Keyframe.cinematic(
            targetPos.x - 2, targetPos.y + 5, targetPos.z + 4,
            -5f, -15f, -10f,  // ← Slight opposite tilt
            80f,
            60,   // 3 seconds
            EasingFunction.EASE_IN_OUT_CUBIC,
            List.of(
                BodycamShakeTrigger.intense()  // Shake for 2 seconds
            ),
            ShaderConfig.SIN_CITY  // Shader fades out gradually
        ));
        
        return new CinematicPath("lightning_strike", frames, false);
    }
    
    /**
     * Epic Intro: 360° orbit around a point
     */
    public static CinematicPath createEpicIntro(Vec3d centerPos) {
        List<Keyframe> frames = new ArrayList<>();
        int orbitFrames = 12;
        double radius = 20;
        double height = 15;
        
        for (int i = 0; i <= orbitFrames; i++) {
            double angle = (i / (double) orbitFrames) * Math.PI * 2;
            double x = centerPos.x + Math.cos(angle) * radius;
            double z = centerPos.z + Math.sin(angle) * radius;
            float yaw = (float) Math.toDegrees(angle + Math.PI / 2);
            
            List<EffectTrigger> effects = new ArrayList<>();
            if (i == 0) {
                effects.add(new SoundTrigger("music.dragon", 1.0f, 1.0f));
            }
            if (i % 3 == 0) {
                effects.add(ParticleTrigger.Presets.PORTAL);
            }
            
            frames.add(Keyframe.cinematic(
                x, centerPos.y + height, z,
                yaw, -20f, 0f,
                60f,  // Cinematic FOV
                15,   // 0.75 seconds per frame
                EasingFunction.LINEAR,
                effects,
                null
            ));
        }
        
        return new CinematicPath("epic_intro", frames, false);
    }
    
    /**
     * Dolly Zoom (Hitchcock "Vertigo" effect)
     * Camera moves backward while FOV decreases, keeping subject same size
     */
    public static CinematicPath createDollyZoom(Vec3d targetPos) {
        List<Keyframe> frames = new ArrayList<>();
        
        double initialDistance = 3.0;
        double finalDistance = 15.0;
        float initialFOV = 70f;
        
        // Calculate final FOV based on dolly zoom formula
        // For a constant subject size: tan(fov1/2) * dist1 = tan(fov2/2) * dist2
        double targetWidth = Math.tan(Math.toRadians(initialFOV / 2.0)) * initialDistance;
        double finalFOV = Math.toDegrees(2 * Math.atan(targetWidth / finalDistance));
        
        frames.add(Keyframe.cinematic(
            targetPos.x, targetPos.y + 1.5, targetPos.z + initialDistance,
            0f, 0f, 0f,
            initialFOV,
            0,
            EasingFunction.LINEAR,
            List.of(
                SoundTrigger.Presets.CAVE_AMBIENCE
            ),
            null
        ));
        
        frames.add(Keyframe.cinematic(
            targetPos.x, targetPos.y + 1.5, targetPos.z + finalDistance,
            0f, 0f, 0f,
            (float) finalFOV,  // ← Client will smoothly change FOV
            60,  // 3 seconds
            EasingFunction.LINEAR,
            List.of(),
            ShaderConfig.GRAYSCALE
        ));
        
        return new CinematicPath("dolly_zoom", frames, false);
    }
    
    /**
     * Death Cam: Slow circular pan around death location
     */
    public static CinematicPath createDeathCam(Vec3d deathPos) {
        List<Keyframe> frames = new ArrayList<>();
        
        // Start above and behind
        frames.add(Keyframe.simple(
            deathPos.x, deathPos.y + 3, deathPos.z + 3,
            45f, -30f,
            20
        ));
        
        // Slow orbit
        for (int i = 1; i <= 8; i++) {
            double angle = (i / 8.0) * Math.PI;
            double radius = 4;
            double x = deathPos.x + Math.cos(angle) * radius;
            double z = deathPos.z + Math.sin(angle) * radius;
            float yaw = (float) Math.toDegrees(angle + Math.PI / 2);
            
            frames.add(Keyframe.cinematic(
                x, deathPos.y + 2, z,
                yaw, -20f, 0f,
                70f,
                20,  // 1 second per segment
                EasingFunction.EASE_IN_OUT_CUBIC,
                i == 1 ? List.of(
                    SlowMotionTrigger.halfSpeed(5),
                    new SoundTrigger("entity.wither.death", 0.5f, 0.5f)
                ) : List.of(),
                ShaderConfig.GRAYSCALE
            ));
        }
        
        return new CinematicPath("death_cam", frames, false);
    }
    
    /**
     * Admin Arrival: Dramatic descent from sky with effects
     */
    public static CinematicPath createAdminArrival(Vec3d landingPos) {
        List<Keyframe> frames = new ArrayList<>();
        
        // Start very high up
        frames.add(Keyframe.cinematic(
            landingPos.x, landingPos.y + 50, landingPos.z,
            0f, -90f, 0f, // Looking straight down
            50f,  // Narrow FOV (far away)
            0,
            EasingFunction.LINEAR,
            List.of(
                SoundTrigger.Presets.WARDEN_BOOM
            ),
            null
        ));
        
        // Rapid descent
        frames.add(Keyframe.cinematic(
            landingPos.x, landingPos.y + 2, landingPos.z,
            0f, -45f, 10f,  // Slight tilt
            90f,  // Wide FOV (speed feeling)
            40,   // 2 seconds
            EasingFunction.EASE_IN_CUBIC,
            List.of(
                ParticleTrigger.Presets.SOUL,
                new SoundTrigger("entity.warden.emerge", 1.5f, 0.8f)
            ),
            ShaderConfig.VHS
        ));
        
        // Ground impact
        frames.add(Keyframe.cinematic(
            landingPos.x + 3, landingPos.y + 1.5, landingPos.z + 3,
            135f, -10f, -15f,  // Tilted view
            100f,
            20,   // 1 second
            EasingFunction.EASE_OUT_BOUNCE,
            List.of(
                ParticleTrigger.Presets.EXPLOSION,
                BodycamShakeTrigger.intense(),
                new TitleTrigger("ADMIN ARRIVED", TitleTrigger.TitleType.TITLE, 5, 40, 10)
            ),
            null
        ));
        
        return new CinematicPath("admin_arrival", frames, false);
    }
    
    /**
     * Creates a simple A-to-B cinematic path
     */
    public static CinematicPath createSimplePath(String name, Vec3d start, Vec3d end, int durationSeconds) {
        Keyframe startFrame = Keyframe.simple(start.x, start.y, start.z, 0f, 0f, 0);
        Keyframe endFrame = Keyframe.simple(end.x, end.y, end.z, 0f, 0f, durationSeconds * 20);
        
        return CinematicPath.createLinear(name, startFrame, endFrame);
    }
}
