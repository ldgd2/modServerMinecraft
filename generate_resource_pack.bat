@echo off
setlocal EnableDelayedExpansion

set "SOURCE_ASSETS=client-mod\src\main\resources\assets"
set "OUTPUT_ZIP=MasterBridge_ResourcePack.zip"
set "TEMP_DIR=temp_pack_build"
set "PACK_FORMAT=34"
set "PACK_DESC=MasterBridge Official Server Resources"

echo ==========================================
echo    MasterBridge Resource Pack Generator
echo ==========================================

rem 1. Clean previous build
if exist "%TEMP_DIR%" rmdir /s /q "%TEMP_DIR%"
if exist "%OUTPUT_ZIP%" del "%OUTPUT_ZIP%"

rem 2. Create Structure
echo [1/4] Creating folder structure...
mkdir "%TEMP_DIR%"
mkdir "%TEMP_DIR%\assets"

rem 3. Copy Assets
echo [2/4] Copying assets...
if exist "%SOURCE_ASSETS%" (
    xcopy "%SOURCE_ASSETS%" "%TEMP_DIR%\assets" /E /I /Y
) else (
    echo [ERROR] Assets not found at %SOURCE_ASSETS%
    goto :Error
)

rem 4. Create pack.mcmeta
echo [3/4] Generating pack.mcmeta...
(
echo {
echo   "pack": {
echo     "pack_format": %PACK_FORMAT%,
echo     "description": "%PACK_DESC%"
echo   }
echo }
) > "%TEMP_DIR%\pack.mcmeta"

rem 5. Start Zipping (using PowerShell)
echo [4/4] Compressing to %OUTPUT_ZIP%...
powershell -command "Compress-Archive -Path '%TEMP_DIR%\*' -DestinationPath '%OUTPUT_ZIP%'"

rem 6. Cleanup
rmdir /s /q "%TEMP_DIR%"

echo ==========================================
echo    SUCCESS! Resource Pack created:
echo    %CD%\%OUTPUT_ZIP%
echo ==========================================
pause
exit /b 0

:Error
echo [ERROR] Build failed.
pause
exit /b 1
