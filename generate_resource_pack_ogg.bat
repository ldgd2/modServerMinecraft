@echo off
setlocal EnableDelayedExpansion

set "SOURCE_ASSETS=client-mod\src\main\resources\assets"
set "MUSIC_SOURCE=server_config\masterbridge\music"
set "OUTPUT_ZIP=MasterBridge_ResourcePack.zip"
set "TEMP_DIR=temp_pack_build"
set "PACK_FORMAT=34"
set "PACK_DESC=MasterBridge Official Server Resources + Music"

echo ==========================================
echo    MasterBridge Resource Pack Generator
echo    with OGG Music Support
echo ==========================================

rem 1. Clean previous build
if exist "%TEMP_DIR%" rmdir /s /q "%TEMP_DIR%"
if exist "%OUTPUT_ZIP%" del "%OUTPUT_ZIP%"

rem 2. Create Structure
echo [1/6] Creating folder structure...
mkdir "%TEMP_DIR%"
mkdir "%TEMP_DIR%\assets"
mkdir "%TEMP_DIR%\assets\masterbridge"
mkdir "%TEMP_DIR%\assets\masterbridge\sounds"

rem 3. Copy Client Assets (existing textures, models, etc.)
echo [2/6] Copying client assets...
if exist "%SOURCE_ASSETS%" (
    xcopy "%SOURCE_ASSETS%" "%TEMP_DIR%\assets" /E /I /Y
) else (
    echo [WARNING] Client assets not found at %SOURCE_ASSETS%, skipping...
)

rem 4. Copy OGG Music Files
echo [3/6] Copying OGG music files...
if exist "%MUSIC_SOURCE%" (
    echo Copying from %MUSIC_SOURCE% to %TEMP_DIR%\assets\masterbridge\sounds\
    xcopy "%MUSIC_SOURCE%\*.ogg" "%TEMP_DIR%\assets\masterbridge\sounds\" /E /I /Y
    echo OGG files copied successfully.
) else (
    echo [WARNING] Music folder not found at %MUSIC_SOURCE%
    echo [INFO] Create folder structure: server_config\masterbridge\music\{category}\{type}\*.ogg
)

rem 5. Generate sounds.json
echo [4/6] Generating sounds.json...
set "SOUNDS_JSON=%TEMP_DIR%\assets\masterbridge\sounds.json"

rem Start JSON file
echo { > "%SOUNDS_JSON%"

rem Scan for OGG files and generate entries
set FIRST_ENTRY=1
for /R "%TEMP_DIR%\assets\masterbridge\sounds" %%f in (*.ogg) do (
    rem Get relative path from sounds folder
    set "FILE_PATH=%%f"
    set "FILE_PATH=!FILE_PATH:%TEMP_DIR%\assets\masterbridge\sounds\=!"
    
    rem Replace backslashes with forward slashes
    set "FILE_PATH=!FILE_PATH:\=/!"
    
    rem Remove .ogg extension
    set "FILE_PATH_NO_EXT=!FILE_PATH:.ogg=!"
    
    rem Create sound event name (replace / with .)
    set "SOUND_NAME=!FILE_PATH_NO_EXT:/=.!"
    
    rem Add comma if not first entry
    if !FIRST_ENTRY! == 0 (
        echo , >> "%SOUNDS_JSON%"
    )
    set FIRST_ENTRY=0
    
    rem Write JSON entry
    echo   "!SOUND_NAME!": { >> "%SOUNDS_JSON%"
    echo     "sounds": [ >> "%SOUNDS_JSON%"
    echo       "masterbridge:!FILE_PATH_NO_EXT!" >> "%SOUNDS_JSON%"
    echo     ], >> "%SOUNDS_JSON%"
    echo     "subtitle": "Music: !SOUND_NAME!" >> "%SOUNDS_JSON%"
    echo   } >> "%SOUNDS_JSON%"
)

rem Close JSON file
echo } >> "%SOUNDS_JSON%"

echo sounds.json generated with OGG file entries.

rem 6. Create pack.mcmeta
echo [5/6] Generating pack.mcmeta...
(
echo {
echo   "pack": {
echo     "pack_format": %PACK_FORMAT%,
echo     "description": "%PACK_DESC%"
echo   }
echo }
) > "%TEMP_DIR%\pack.mcmeta"

rem 7. Start Zipping (using PowerShell)
echo [6/6] Compressing to %OUTPUT_ZIP%...
powershell -command "Compress-Archive -Path '%TEMP_DIR%\*' -DestinationPath '%OUTPUT_ZIP%' -Force"

rem 8. Cleanup
rmdir /s /q "%TEMP_DIR%"

echo ==========================================
echo    SUCCESS! Resource Pack created:
echo    %CD%\%OUTPUT_ZIP%
echo.
echo    Next steps:
echo    1. Upload this ZIP to cloud storage (Dropbox, Google Drive, etc.)
echo    2. Get a DIRECT download link
echo    3. Add to server.properties:
echo       resource-pack=YOUR_DIRECT_LINK_HERE
echo ==========================================
pause
exit /b 0
