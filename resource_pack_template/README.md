# 🎮 MasterBridge Resource Pack

Este resource pack contiene **shaders personalizados**, **música OGG** y **efectos visuales** para todos los eventos y minijuegos de MasterBridge.

---

## 📦 Estructura del Pack

```
resource_pack_template/
├── pack.mcmeta                          # Metadata del resource pack
├── pack.png                             # Icono del pack (256x256)
├── README.md                            # Este archivo
├── SHADER_GUIDE.md                      # Guía de uso de shaders
│
├── assets/
│   ├── minecraft/
│   │   ├── shaders/
│   │   │   └── post/                    # Shaders de post-procesamiento
│   │   │       ├── blur.json            # Motion blur para intros cinemáticas
│   │   │       ├── desaturate.json      # Blanco y negro para drama/horror
│   │   │       ├── sobel.json           # Detección de bordes (cyberpunk)
│   │   │       ├── invert.json          # Invertir colores (glitch)
│   │   │       ├── red_tint.json        # Tinte rojo (peligro/apocalipsis)
│   │   │       ├── blue_tint.json       # Tinte azul (hielo/frost)
│   │   │       ├── green_tint.json      # Tinte verde (tóxico/matrix)
│   │   │       ├── purple_tint.json     # Tinte púrpura (magia/misterio)
│   │   │       ├── bits.json            # Pixelación (retro)
│   │   │       └── blobs.json           # Distorsión (underwater)
│   │   │
│   │   └── models/
│   │       └── item/                    # Modelos personalizados
│   │
│   └── masterbridge/
│       ├── sounds.json                  # Definiciones de sonidos personalizados
│       └── sounds/                      # Carpeta para archivos .ogg
│           ├── minigames/               # Música de minijuegos
│           │   ├── dragonescape/
│           │   │   ├── intro/
│           │   │   └── gameplay/
│           │   ├── tntrun/
│           │   ├── splegg/
│           │   ├── bridgewars/
│           │   ├── tnttag/
│           │   ├── simonsays/
│           │   ├── glassbridge/
│           │   ├── koth/
│           │   ├── oneinthechamber/
│           │   └── minefield/
│           │
│           ├── waves/                   # Música de oleadas
│           │   └── apocalypse/
│           │       ├── intro/
│           │       └── gameplay/
│           │
│           └── events/                  # Música de eventos especiales
│               └── admin_abuse/
│                   ├── intro/
│                   ├── gameplay/
│                   └── loot/
```

---

## 🎨 Shaders Disponibles

### **Efectos Cinemáticos**
- **`blur.json`** - Motion blur para intros y slow-motion

### **Efectos de Color**
- **`desaturate.json`** - Blanco y negro (drama, horror)
- **`red_tint.json`** - Tinte rojo (apocalipsis, peligro)
- **`blue_tint.json`** - Tinte azul (hielo, frost)
- **`green_tint.json`** - Tinte verde (tóxico, matrix)
- **`purple_tint.json`** - Tinte púrpura (magia, misterio)

### **Efectos Especiales**
- **`invert.json`** - Invertir colores (glitch, trippy)
- **`sobel.json`** - Detección de bordes (cyberpunk, neon)
- **`bits.json`** - Pixelación (retro, low-bit)
- **`blobs.json`** - Distorsión (underwater, portal)

---

## 🎵 Sistema de Música OGG

### Categorías de Música

Cada evento/minijuego tiene hasta 3 tipos de música:

1. **`intro/`** - Música corta para cinemáticas de introducción
2. **`gameplay/`** - Música que se reproduce durante el juego (loop)
3. **`loot/`** - Música de victoria/recompensas (solo algunos eventos)

### Añadir Tu Propia Música

1. Consigue archivos de música en formato **`.ogg`** (puedes convertir MP3 a OGG con herramientas online)
2. Coloca los archivos en la carpeta correspondiente:
   ```
   assets/masterbridge/sounds/[categoria]/[evento]/[tipo]/tu_musica.ogg
   ```
3. Ejemplo:
   ```
   assets/masterbridge/sounds/minigames/dragonescape/intro/epic_dragon.ogg
   assets/masterbridge/sounds/minigames/dragonescape/gameplay/chase_theme.ogg
   ```
4. El sistema automáticamente detectará y registrará la música

### Sistema de Fallback

Si falta música para un evento:
- El sistema buscará CUALQUIER otra música .ogg disponible y la usará aleatoriamente
- Si no hay ningún .ogg, usará discos de música vanilla de Minecraft

---

## 📥 Instalación

### Para Desarrollo (Server-Side)
El resource pack se genera automáticamente y se sube al servidor. Los jugadores lo descargan cuando se conectan.

### Para Testing Local (Client-Side)
1. Copia toda la carpeta `resource_pack_template` 
2. Renómbrala a `MasterBridge_ResourcePack`
3. Comprime en formato `.zip`
4. Coloca el `.zip` en tu carpeta de resource packs de Minecraft:
   ```
   %appdata%\.minecraft\resourcepacks\
   ```
5. Actívalo en Minecraft: Opciones → Resource Packs

---

## 🔧 Uso de Shaders en Código

```java
// Aplicar shader a un jugador
ServerPlayerEntity player = ...;
player.networkHandler.sendPacket(
    new GameStateChangeS2CPacket(
        GameStateChangeS2CPacket.DEMO_OPEN_SCREEN, 
        GameStateChangeS2CPacket.field_33334 // Código del shader
    )
);
```

Ver `SHADER_GUIDE.md` para ejemplos detallados.

---

## 🎯 Uso Recomendado por Evento

| Evento/Minijuego | Shader Recomendado | Música |
|------------------|-------------------|---------|
| Dragon Escape | `blur` (intro), `red_tint` (gameplay) | Epic Chase |
| TNT Run | `red_tint` | Adrenaline |
| Glass Bridge | `desaturate` o `blue_tint` | Tension |
| Admin Abuse | `purple_tint` o `invert` | Boss Battle |
| Apocalypse Waves | `red_tint` o `desaturate` | Survival |
| One in the Chamber | `bits` (retro style) | Western Showdown |
| KOTH | `red_tint` | Domination |
| Minefield | `green_tint` | Dangerous |

---

## 🎨 Crear Pack Icon

Puedes crear un ícono personalizado llamado `pack.png` (256x256 píxeles) en la raíz del pack.

---

## ⚡ Comandos Útiles

```
$ogg play [nombre]          - Reproducir una canción específica
$ogg list                   - Ver todas las canciones disponibles
$ogg volume [0-2]           - Ajustar volumen
$ogg pitch [0.5-2]          - Ajustar tono
$ogg speed [0.25-2]         - Ajustar velocidad
$ogg pause                  - Pausar/reanudar
$ogg next                   - Siguiente canción
$ogg previous               - Canción anterior
$ogg stop                   - Detener música
$ogg refresh                - Recargar archivos de música
```

---

## 📝 Notas

- **Formato de música**: Solo `.ogg` (Ogg Vorbis)
- **Formato de pack**: Pack Format 34 (Minecraft 1.21.1)
- **Shaders**: Compatible con cliente vanilla (sin OptiFine/Iris requerido)
- **Streaming**: Todos los sonidos usan `"stream": true` para optimizar memoria

---

## 🐛 Troubleshooting

### La música no se reproduce
1. Verifica que el archivo sea `.ogg` válido
2. Revisa que esté en la carpeta correcta
3. Ejecuta `$ogg refresh` para recargar
4. Revisa la consola del servidor para errores

### Los shaders no funcionan
1. Verifica que el resource pack esté activado en el cliente
2. Algunos shaders requieren soporte de GPU moderno
3. Revisa que el `pack_format` sea correcto (34 para 1.21.1)

### El pack no se descarga
1. Verifica que el servidor tenga el resource pack configurado
2. Revisa los logs del servidor
3. Aumenta el tamaño máximo de resource pack en `server.properties`:
   ```
   resource-pack-sha1=
   max-resource-pack-size=100000000
   ```

---

## 📜 Licencia

Resource pack creado para MasterBridge.
Música y shaders personalizados - Asegúrate de tener derechos sobre cualquier música que uses.

---

## 🎉 ¡Diviértete!

Para más información, contacta al administrador del servidor.
