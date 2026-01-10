@echo off
echo ==========================================
echo    Generador de Estructura de Carpetas
echo    para Sistema de Música OGG
echo ==========================================
echo.

rem Crear estructura base
set "BASE=server_config\masterbridge\music"

echo Creando estructura de carpetas en: %BASE%
echo.

rem === MINIGAMES ===
mkdir "%BASE%\minigames\dragonescape\intro" 2>nul
mkdir "%BASE%\minigames\dragonescape\gameplay" 2>nul
mkdir "%BASE%\minigames\dragonescape\loot" 2>nul

mkdir "%BASE%\minigames\tntrun\intro" 2>nul
mkdir "%BASE%\minigames\tntrun\gameplay" 2>nul
mkdir "%BASE%\minigames\tntrun\loot" 2>nul

mkdir "%BASE%\minigames\simon\intro" 2>nul
mkdir "%BASE%\minigames\simon\gameplay" 2>nul
mkdir "%BASE%\minigames\simon\loot" 2>nul

mkdir "%BASE%\minigames\redlight\intro" 2>nul
mkdir "%BASE%\minigames\redlight\gameplay" 2>nul
mkdir "%BASE%\minigames\redlight\loot" 2>nul

mkdir "%BASE%\minigames\minefield\intro" 2>nul
mkdir "%BASE%\minigames\minefield\gameplay" 2>nul
mkdir "%BASE%\minigames\minefield\loot" 2>nul

mkdir "%BASE%\minigames\bridgewars\intro" 2>nul
mkdir "%BASE%\minigames\bridgewars\gameplay" 2>nul
mkdir "%BASE%\minigames\bridgewars\loot" 2>nul

mkdir "%BASE%\minigames\blockparty\intro" 2>nul
mkdir "%BASE%\minigames\blockparty\gameplay" 2>nul
mkdir "%BASE%\minigames\blockparty\loot" 2>nul

rem === WAVES ===
mkdir "%BASE%\waves\apocalypse\intro" 2>nul
mkdir "%BASE%\waves\apocalypse\gameplay" 2>nul
mkdir "%BASE%\waves\apocalypse\loot" 2>nul

mkdir "%BASE%\waves\invasion\intro" 2>nul
mkdir "%BASE%\waves\invasion\gameplay" 2>nul
mkdir "%BASE%\waves\invasion\loot" 2>nul

mkdir "%BASE%\waves\wildanimals\intro" 2>nul
mkdir "%BASE%\waves\wildanimals\gameplay" 2>nul
mkdir "%BASE%\waves\wildanimals\loot" 2>nul

mkdir "%BASE%\waves\meteor\intro" 2>nul
mkdir "%BASE%\waves\meteor\gameplay" 2>nul
mkdir "%BASE%\waves\meteor\loot" 2>nul

mkdir "%BASE%\waves\darkness\intro" 2>nul
mkdir "%BASE%\waves\darkness\gameplay" 2>nul
mkdir "%BASE%\waves\darkness\loot" 2>nul

rem === SPECIAL EVENTS ===
mkdir "%BASE%\admin_abuse\intro" 2>nul
mkdir "%BASE%\admin_abuse\gameplay" 2>nul
mkdir "%BASE%\admin_abuse\loot" 2>nul

rem === AMBIENT ===
mkdir "%BASE%\ambient\lobby" 2>nul
mkdir "%BASE%\ambient\market" 2>nul
mkdir "%BASE%\ambient\victory" 2>nul

echo.
echo ==========================================
echo    ✓ Estructura de carpetas creada
echo ==========================================
echo.
echo INSTRUCCIONES:
echo.
echo 1. Coloca tus archivos .ogg en las carpetas correspondientes
echo    Ejemplo: %BASE%\minigames\dragonescape\intro\epic_intro.ogg
echo.
echo 2. Los archivos se organizan por:
echo    - CATEGORIA: minigames, waves, admin_abuse, ambient
echo    - TIPO: intro, gameplay, loot, etc.
echo    - ARCHIVO: nombre_de_tu_cancion.ogg
echo.
echo 3. Ejecuta "generate_resource_pack_ogg.bat" para crear el pack
echo.
echo 4. El sistema registrará automáticamente todos los archivos OGG
echo.
echo 5. Usa "$ogg list" en el juego para ver todas las canciones
echo.
echo ==========================================
echo.

rem Crear archivo README de ejemplo
set "README=%BASE%\README.txt"
(
echo === SISTEMA DE MUSICA OGG - MasterBridge ===
echo.
echo ESTRUCTURA DE CARPETAS:
echo.
echo {categoria}/{tipo}/{archivo.ogg}
echo.
echo CATEGORIAS:
echo - minigames: Para eventos de minijuegos
echo - waves: Para eventos de oleadas
echo - admin_abuse: Para eventos especiales de admin
echo - ambient: Música ambiental
echo.
echo TIPOS:
echo - intro: Música de introducción del evento
echo - gameplay: Música durante el juego
echo - loot: Música de sala de recompensas
echo - lobby: Música de ambiente
echo.
echo EJEMPLO DE USO:
echo.
echo 1. Coloca "daft_punk_harder_better.ogg" en:
echo    minigames/dragonescape/gameplay/
echo.
echo 2. El sistema lo registrará como:
echo    masterbridge:minigames.dragonescape.gameplay.daft_punk_harder_better
echo.
echo 3. Usa en el juego:
echo    $ogg play daft_punk_harder_better
echo.
echo COMANDOS DISPONIBLES:
echo - $ogg play ^<nombre^>    - Reproduce una canción
echo - $ogg pause             - Pausa/Resume
echo - $ogg stop              - Detiene
echo - $ogg next              - Siguiente canción
echo - $ogg previous          - Canción anterior
echo - $ogg volume ^<0-2^>      - Ajusta volumen
echo - $ogg pitch ^<0.5-2^>     - Cambia tono
echo - $ogg speed ^<0.25-2^>    - Velocidad ^(slow motion/fast forward^)
echo - $ogg list              - Lista todas las canciones
echo - $ogg status            - Estado del reproductor
echo.
echo NOTAS IMPORTANTES:
echo - Los archivos deben ser .ogg ^(no .mp3^)
echo - Puedes usar https://convertio.co/ para convertir MP3 a OGG
echo - El resource pack debe ser regenerado después de agregar archivos
echo - Los jugadores deben descargar el pack al unirse al servidor
echo.
) > "%README%"

echo Archivo README creado en: %README%
echo.
pause
