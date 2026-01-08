@echo off
title MasterBridge Auto-Setup
echo ===================================================
echo      MasterBridge Automated Configuration
echo ===================================================

echo.
echo ===================================================
echo [Phase 1] Building SERVER Mod (Root)
echo ===================================================

echo [1/8] Verifying Gradle permissions...
if not exist gradlew.bat (
    echo Error: gradlew.bat not found in root.
    pause
    exit /b
)

echo [2/8] Cleaning and Downloading Dependencies (Server)...
call gradlew clean --refresh-dependencies genSources
if %ERRORLEVEL% NEQ 0 (
    echo Error: Failed to download dependencies.
    pause
    exit /b
)

echo [3/8] Building Server Project...
call gradlew build
if %ERRORLEVEL% NEQ 0 (
    echo Error: Build failed.
    pause
    exit /b
)

echo.
echo ===================================================
echo [Phase 2] Building CLIENT Mod (client-mod)
echo ===================================================

cd client-mod
if %ERRORLEVEL% NEQ 0 (
    echo Error: client-mod directory not found!
    pause
    exit /b
)

echo [4/8] Verifying Client Gradle...
if not exist gradlew.bat (
    echo Error: gradlew.bat not found in client-mod.
    pause
    cd ..
    exit /b
)

echo [5/8] Cleaning and Downloading Dependencies (Client)...
call gradlew clean --refresh-dependencies genSources

echo [6/8] Building Client Project...
call gradlew build
if %ERRORLEVEL% NEQ 0 (
    echo Error: Client build failed.
    cd ..
    pause
    exit /b
)

cd ..

echo.
echo ===================================================
echo      Setup Complete! 
echo.
echo      [SERVER JAR] build\libs\
echo      [CLIENT JAR] client-mod\build\libs\
echo ===================================================
pause
