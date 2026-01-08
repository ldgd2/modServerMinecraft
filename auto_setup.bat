@echo off
title MasterBridge Auto-Setup
echo ===================================================
echo      MasterBridge Automated Configuration
echo ===================================================

echo.
echo [1/5] Verifying Gradle permissions...
if not exist gradlew.bat (
    echo Error: gradlew.bat not found in current directory.
    pause
    exit /b
)

echo.
echo [2/5] Setting up Gradle Wrapper...
call gradlew wrapper
if %ERRORLEVEL% NEQ 0 (
    echo Error: Failed to setup wrapper.
    pause
    exit /b
)

echo.
echo [3/5] Cleaning and Downloading Dependencies...
echo This may take a while as it downloads Minecraft sources and mappings.
call gradlew clean --refresh-dependencies genSources
if %ERRORLEVEL% NEQ 0 (
    echo Error: Failed to download dependencies.
    pause
    exit /b
)

echo.
echo [4/5] Building Project...
call gradlew build
if %ERRORLEVEL% NEQ 0 (
    echo Error: Build failed.
    pause
    exit /b
)

echo.
echo [5/5] Listing Build Artifacts...
dir build\libs\*.jar

echo.
echo ===================================================
echo      Setup Complete! 
echo      Jars are located in build\libs\
echo ===================================================
pause
