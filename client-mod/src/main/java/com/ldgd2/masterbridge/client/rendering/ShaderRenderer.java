package com.ldgd2.masterbridge.client.rendering;

import com.ldgd2.masterbridge.client.cinematic.data.ShaderConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Handles the application of post-processing shaders during cinematics.
 * Manages shader loading, uniform parameters, and shader application/removal.
 */
public class ShaderRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("MasterBridge-Client/ShaderRenderer");
    private static final ShaderRenderer INSTANCE = new ShaderRenderer();
    
    private final MinecraftClient client = MinecraftClient.getInstance();
    private PostEffectProcessor activeShader = null;
    private ShaderConfig currentConfig = null;
    
    private ShaderRenderer() {}
    
    public static ShaderRenderer getInstance() {
        return INSTANCE;
    }
    
    /**
     * Apply a shader based on the configuration
     */
    public void applyShader(ShaderConfig config) {
        if (config == null) {
            removeShader();
            return;
        }
        
        // Don't reload if it's the same shader
        if (currentConfig != null && currentConfig.shaderName().equals(config.shaderName())) {
            updateUniforms(config);
            return;
        }
        
        try {
            // Remove old shader first
            removeShader();
            
            // Load new shader
            Identifier shaderId = Identifier.of(config.shaderName());
            
            // The shader JSON files are located in assets/masterbridge/shaders/post/
            PostEffectProcessor shader = new PostEffectProcessor(
                client.getTextureManager(),
                client.getResourceManager(),
                client.getFramebuffer(),
                shaderId
            );
            
            this.activeShader = shader;
            this.currentConfig = config;
            
            // Set initial uniforms
            updateUniforms(config);
            
            LOGGER.info("Applied shader: {}", config.shaderName());
            
        } catch (IOException e) {
            LOGGER.error("Failed to load shader: {}", config.shaderName(), e);
        }
    }
    
    /**
     * Update shader uniform parameters
     */
    private void updateUniforms(ShaderConfig config) {
        if (activeShader == null) return;
        
        // Set intensity uniform (common to all shaders)
        try {
            // FIXME: PostEffectProcessor does not have setUniform. Need to access passes/programs.
            // activeShader.setUniform("Intensity", config.intensity());
        } catch (Exception e) {
            // Shader might not have this uniform, that's ok
        }
        
        // Set custom uniforms
        for (Map.Entry<String, Float> entry : config.uniforms().entrySet()) {
            try {
                // FIXME: PostEffectProcessor does not have setUniform.
                // activeShader.setUniform(entry.getKey(), entry.getValue());
            } catch (Exception e) {
                LOGGER.warn("Failed to set uniform {} = {}", entry.getKey(), entry.getValue());
            }
        }
    }
    
    /**
     * Remove the current shader
     */
    public void removeShader() {
        if (activeShader != null) {
            activeShader.close();
            activeShader = null;
            currentConfig = null;
            LOGGER.info("Removed shader");
        }
    }
    
    /**
     * Render the active shader (called every frame)
     */
    public void render(float tickDelta) {
        if (activeShader != null) {
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            
            activeShader.render(tickDelta);
        }
    }
    
    /**
     * Check if a shader is currently active
     */
    public boolean hasActiveShader() {
        return activeShader != null;
    }
    
    /**
     * Get the current shader configuration
     */
    public ShaderConfig getCurrentConfig() {
        return currentConfig;
    }
}
