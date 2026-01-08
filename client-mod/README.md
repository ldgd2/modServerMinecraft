# MasterBridge Client Mod

Este es un **proyecto de Gradle separado** del servidor. NO debe compilarse junto con el servidor.

## ⚠️ IMPORTANTE: Configuración del IDE

Los errores que estás viendo (`"not on the classpath of project masterbridge-apiweb"`) son NORMALES porque este es un proyecto independiente.

### Solución para VSCode/IntelliJ:

1. **Cierra** el proyecto principal si está abierto
2. **Abre** `client-mod` como un proyecto separado
3. O configura tu IDE para reconocer workspaces múltiples

### Estructura:
```
apiweb/                    ← Proyecto del SERVIDOR (Fabric mod server-side)
client-mod/                ← Proyecto del CLIENTE (Fabric mod client-side)
  ├── gradle/
  ├── src/
  ├── build.gradle
  └── settings.gradle
```

## Compilación

Desde el directorio `client-mod`:

```bash
# Windows
gradlew.bat build

# Linux/Mac
./gradlew build
```

El archivo `.jar` resultante estará en `build/libs/`

## Instalación

1. Compila el mod siguiendo las instrucciones anteriores
2. Copia el `.jar` a la carpeta `mods/` de tu cliente Minecraft
3. Asegúrate de tener Fabric Loader instalado
4. Inicia Minecraft

## Dependencias

- Minecraft 1.21.1
- Fabric Loader 0.16.0+
- Fabric API 0.100.0+
- Java 21

## Documentación

- [PACKET_PROTOCOL.md](PACKET_PROTOCOL.md) - Protocolo de red
- [SERVER_INTEGRATION.md](SERVER_INTEGRATION.md) - Integración con el servidor
