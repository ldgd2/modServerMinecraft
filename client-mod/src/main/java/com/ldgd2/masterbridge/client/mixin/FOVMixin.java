package com.ldgd2.masterbridge.client.mixin;

import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to override FOV during cinematics.
 * This allows for smooth FOV transitions and dolly zoom effects.
 */
@Mixin(GameRenderer.class)
public abstract class FOVMixin {
    
    /**
     * Inject at the beginning of getFov to potentially override it
     * during cinematics.
     */
    @Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
    private void overrideFOV(Camera camera, float tickDelta, boolean changingFov, 
                            CallbackInfoReturnable<Double> cir) {
        
        ClientCinematicController controller = ClientCinematicController.getInstance();
        
        if (!controller.hasActiveCinematic()) {
            return; // Let vanilla handle FOV
        }
        
        var cinematic = controller.getActiveCinematic();
        if (cinematic == null) {
            return;
        }
        
        var cameraState = cinematic.getCurrentCameraState();
        float customFov = cameraState.fov();
        
        // Only override if FOV is different from default (70)
        if (Math.abs(customFov - 70f) > 0.1f) {
            cir.setReturnValue((double) customFov);
        }
    }
}
