# 🎨 Guía de Uso de Shaders en MasterBridge

Esta guía te enseña cómo aplicar y controlar shaders desde el código Java del servidor.

---

## 📚 Índice

1. [Conceptos Básicos](#conceptos-básicos)
2. [Aplicar Shaders](#aplicar-shaders)
3. [Remover Shaders](#remover-shaders)
4. [Shaders por Evento](#shaders-por-evento)
5. [Ejemplos de Código](#ejemplos-de-código)
6. [Shaders Personalizados](#shaders-personalizados)

---

## Conceptos Básicos

Los shaders en Minecraft son efectos de post-procesamiento que modifican cómo se renderiza la pantalla. En Minecraft vanilla, se activan mediante comandos o paquetes de red.

### ⚠️ Importante
- Los shaders se aplican **del lado del cliente**
- El servidor envía paquetes para activarlos/desactivarlos
- Cada jugador puede tener un shader diferente
- Los shaders se guardan en: `assets/minecraft/shaders/post/`

---

## Aplicar Shaders

### Método 1: Usando Comandos (Fácil pero limitado)

Aunque técnicamente puedes aplicar shaders con comandos, es más confiable hacerlo programáticamente.

### Método 2: Sistema de Shader en Java (Recomendado)

Necesitas crear un sistema de shader. Aquí está el código básario:

```java
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;

public class ShaderSystem {
    
    /**
     * Aplica un shader a un jugador
     * @param player El jugador al que aplicar el shader
     * @param shaderName Nombre del shader (sin .json)
     */
    public static void applyShader(ServerPlayerEntity player, String shaderName) {
        // Creeper shader (ejemplo vanilla)
        if (shaderName.equals("creeper")) {
            player.networkHandler.sendPacket(
                new GameStateChangeS2CPacket(
                    GameStateChangeS2CPacket.DEMO_OPEN_SCREEN,
                    GameStateChangeS2CPacket.DEMO_OPEN_SCREEN.getDefaultValue()
                )
            );
        }
        
        // Para shaders personalizados, necesitas un enfoque diferente
        applyCustomShader(player, shaderName);
    }
    
    /**
     * Aplica un shader personalizado
     */
    private static void applyCustomShader(ServerPlayerEntity player, String shaderName) {
        // Nota: Minecraft vanilla no soporta activar shaders personalizados directamente
        // Necesitas usar mods del lado del cliente o implementar un sistema alternativo
        
        // Alternativa: Usar efectos de estado que simulen shaders
        switch(shaderName) {
            case "blur":
                applyBlurEffect(player);
                break;
            case "desaturate":
                applyDesaturateEffect(player);
                break;
            case "red_tint":
                applyRedTint(player);
                break;
            // ... más casos
        }
    }
    
    /**
     * Simulación de blur usando efectos de estado
     */
    private static void applyBlurEffect(ServerPlayerEntity player) {
        // Aplicar nausea para simular blur
        player.addStatusEffect(new StatusEffectInstance(
            StatusEffects.NAUSEA,
            100, // Duración en ticks (5 segundos)
            0,   // Amplificador
            false, // Ambiente
            false  // Partículas visibles
        ));
    }
    
    /**
     * Remueve todos los shaders y efectos
     */
    public static void clearShaders(ServerPlayerEntity player) {
        // Remover efectos de estado
        player.removeStatusEffect(StatusEffects.NAUSEA);
        player.removeStatusEffect(StatusEffects.BLINDNESS);
        player.removeStatusEffect(StatusEffects.DARKNESS);
        
        // Enviar paquete para limpiar shader
        player.networkHandler.sendPacket(
            new GameStateChangeS2CPacket(
                GameStateChangeS2CPacket.DEMO_OPEN_SCREEN,
                0.0f
            )
        );
    }
}
```

---

## Remover Shaders

```java
// Opción 1: Sistema de Shader
ShaderSystem.clearShaders(player);

// Opción 2: Directamente
player.networkHandler.sendPacket(
    new GameStateChangeS2CPacket(
        GameStateChangeS2CPacket.DEMO_OPEN_SCREEN,
        0.0f
    )
);
```

---

## Shaders por Evento

### 🐉 Dragon Escape
**Intro**: Blur para efecto cinemático
**Gameplay**: Red Tint para sensación de peligro

```java
public class DragonEscapeManager {
    
    private void startIntro(List<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            ShaderSystem.applyShader(player, "blur");
        }
        // Reproducir cinemática...
    }
    
    private void startGameplay(List<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            ShaderSystem.applyShader(player, "red_tint");
        }
    }
    
    private void endEvent(List<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            ShaderSystem.clearShaders(player);
        }
    }
}
```

### 🧊 Glass Bridge
**Shader**: Blue Tint o Desaturate para ambiente tenso

```java
public class GlassBridgeManager {
    
    private void applyEventShader(ServerPlayerEntity player) {
        ShaderSystem.applyShader(player, "blue_tint");
        // O para efecto más dramático:
        // ShaderSystem.applyShader(player, "desaturate");
    }
}
```

### 💀 Admin Abuse
**Shader**: Purple Tint o Invert para efecto de jefe

```java
public class AdminAbuseManager {
    
    private void startBossFight(List<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            ShaderSystem.applyShader(player, "purple_tint");
        }
    }
}
```

### 🌊 Apocalypse Waves
**Shader**: Red Tint + Desaturate gradual según oleadas

```java
public class ApocalypseManager {
    
    private int currentWave = 1;
    
    private void updateShaderForWave(List<ServerPlayerEntity> players) {
        String shader = currentWave < 5 ? "red_tint" : "desaturate";
        
        for (ServerPlayerEntity player : players) {
            ShaderSystem.applyShader(player, shader);
        }
    }
}
```

---

## Ejemplos de Código

### Ejemplo 1: Shader de Intro que se desvanece

```java
public void playIntroWithShader(ServerPlayerEntity player) {
    // Aplicar blur al inicio
    ShaderSystem.applyShader(player, "blur");
    
    // Esperar 5 segundos (cinematic)
    scheduleTask(() -> {
        // Quitar blur
        ShaderSystem.clearShaders(player);
        
        // Aplicar shader de gameplay
        ShaderSystem.applyShader(player, "red_tint");
    }, 100); // 100 ticks = 5 segundos
}
```

### Ejemplo 2: Cambiar shader según HP

```java
public void updatePlayerShader(ServerPlayerEntity player) {
    float healthPercent = player.getHealth() / player.getMaxHealth();
    
    if (healthPercent > 0.7f) {
        // Salud alta - normal
        ShaderSystem.clearShaders(player);
    } else if (healthPercent > 0.3f) {
        // Salud media - red tint
        ShaderSystem.applyShader(player, "red_tint");
    } else {
        // Salud baja - desaturate + red
        ShaderSystem.applyShader(player, "desaturate");
    }
}
```

### Ejemplo 3: Shader de glitch aleatorio

```java
private Random random = new Random();

public void applyRandomGlitchEffect(ServerPlayerEntity player) {
    String[] glitchShaders = {"invert", "bits", "sobel", "blobs"};
    String randomShader = glitchShaders[random.nextInt(glitchShaders.length)];
    
    ShaderSystem.applyShader(player, randomShader);
    
    // Quitar después de 1 segundo
    scheduleTask(() -> {
        ShaderSystem.clearShaders(player);
    }, 20); // 20 ticks = 1 segundo
}
```

---

## Shaders Personalizados

### Crear un Nuevo Shader

1. Crea un nuevo archivo JSON en: `assets/minecraft/shaders/post/mi_shader.json`

```json
{
  "targets": [
    "swap"
  ],
  "passes": [
    {
      "name": "color_convolve",
      "intarget": "minecraft:main",
      "outtarget": "swap",
      "uniforms": [
        {
          "name": "RedMatrix",
          "values": [ 1.0, 0.0, 0.0, 0.0, 0.0 ]
        },
        {
          "name": "GreenMatrix",
          "values": [ 0.0, 1.0, 0.0, 0.0, 0.0 ]
        },
        {
          "name": "BlueMatrix",
          "values": [ 0.0, 0.0, 1.0, 0.0, 0.0 ]
        }
      ]
    },
    {
      "name": "blit",
      "intarget": "swap",
      "outtarget": "minecraft:main"
    }
  ]
}
```

2. Los valores en las matrices controlan cómo se transforman los colores:
   - **RedMatrix**: [R, G, B, Alpha, Offset]
   - **GreenMatrix**: [R, G, B, Alpha, Offset]
   - **BlueMatrix**: [R, G, B, Alpha, Offset]

3. Ejemplo - Sepia Tone:
```json
"uniforms": [
  {
    "name": "RedMatrix",
    "values": [ 0.393, 0.349, 0.272, 0.0, 0.0 ]
  },
  {
    "name": "GreenMatrix",
    "values": [ 0.769, 0.686, 0.534, 0.0, 0.0 ]
  },
  {
    "name": "BlueMatrix",
    "values": [ 0.189, 0.168, 0.131, 0.0, 0.0 ]
  }
]
```

---

## 🎯 Mejores Prácticas

1. **Siempre limpiar shaders** cuando el jugador sale del evento
2. **Probar rendimiento** - algunos shaders pueden causar lag
3. **Dar opción de desactivar** shaders para jugadores con PC débiles
4. **No abusar** de los efectos - menos es más
5. **Combinar con música** para efecto completo
6. **Documentar** qué shader usas en cada evento

---

## ⚠️ Limitaciones

- Minecraft vanilla tiene soporte limitado para shaders custom
- No todos los clientes pueden soportar shaders avanzados
- Los shaders se aplican a toda la pantalla, no a objetos específicos
- Algunos efectos pueden causar mareos (usar con moderación)

---

## 🔗 Recursos Adicionales

- [Minecraft Wiki - Shaders](https://minecraft.fandom.com/wiki/Shaders)
- [Shader Pack Format](https://minecraft.fandom.com/wiki/Resource_pack#Pack_format)
- Carpeta de shaders vanilla: `.minecraft/versions/[version]/[version].jar/assets/minecraft/shaders/`

---

¡Experimenta y crea efectos visuales épicos! 🎨✨
