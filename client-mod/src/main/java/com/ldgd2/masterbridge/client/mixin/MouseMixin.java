package com.ldgd2.masterbridge.client.mixin;

import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to disable mouse input during cinematics.
 * Prevents the player from moving the camera with the mouse.
 */
@Mixin(Mouse.class)
public class MouseMixin {
    
    /**
     * Cancel mouse movement during cinematics
     */
    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    private void disableMouseDuringCinematic(CallbackInfo ci) {
        ClientCinematicController controller = ClientCinematicController.getInstance();
        
        if (controller.hasActiveCinematic()) {
            ci.cancel(); // Block all mouse input
        }
    }
}
