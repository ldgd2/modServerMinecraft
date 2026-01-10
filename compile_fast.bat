@echo off
title MasterBridge Fast Compiler
echo ===================================================
echo      MasterBridge Fast Compilation
echo ===================================================

echo.
echo [1/2] Building SERVER Mod (Root)...
call gradlew build
if %ERRORLEVEL% NEQ 0 (
    echo Error: Server build failed.
    pause
    exit /b
)

echo.
echo [2/2] Building CLIENT Mod (client-mod)...
cd client-mod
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
echo      Compilation Complete!
echo ===================================================
pause
