package com.ldgd2.masterbridge.client.mixin;

import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to disable keyboard input during cinematics.
 * Prevents player movement and other keyboard actions.
 */
@Mixin(Keyboard.class)
public class KeyboardMixin {
    
    /**
     * Allow ESC key to skip cinematics, but block all other keys
     */
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void disableKeyboardDuringCinematic(long window, int key, int scancode, 
                                                int action, int modifiers, CallbackInfo ci) {
        ClientCinematicController controller = ClientCinematicController.getInstance();
        
        if (!controller.hasActiveCinematic()) {
            return;
        }
        
        // 256 is ESC key
        if (key == 256 && action == 1) { // Action 1 = key press
            // Allow ESC to skip cinematic
            controller.stopCinematic();
            ci.cancel();
        } else {
            // Block all other keyboard input during cinematic
            ci.cancel();
        }
    }
}
