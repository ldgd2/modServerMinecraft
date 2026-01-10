@echo off
set "BASE_DIR=server_config\masterbridge\midi"

rem Minigames
mkdir "%BASE_DIR%\minigames\tntrun\intro"
mkdir "%BASE_DIR%\minigames\tntrun\gameplay"

mkdir "%BASE_DIR%\minigames\simon\intro"
mkdir "%BASE_DIR%\minigames\simon\gameplay"

mkdir "%BASE_DIR%\minigames\redlight\intro"
mkdir "%BASE_DIR%\minigames\redlight\gameplay"

mkdir "%BASE_DIR%\minigames\minefield\intro"
mkdir "%BASE_DIR%\minigames\minefield\gameplay"

mkdir "%BASE_DIR%\minigames\dragonescape\intro"
mkdir "%BASE_DIR%\minigames\dragonescape\gameplay"

mkdir "%BASE_DIR%\minigames\bridgewars\intro"
mkdir "%BASE_DIR%\minigames\bridgewars\gameplay"

mkdir "%BASE_DIR%\minigames\blockparty\intro"
mkdir "%BASE_DIR%\minigames\blockparty\gameplay"

rem Waves
mkdir "%BASE_DIR%\waves\invasion\intro"
mkdir "%BASE_DIR%\waves\admin_pve\intro"
mkdir "%BASE_DIR%\waves\apocalypse\intro"
mkdir "%BASE_DIR%\waves\wildanimals\intro"
mkdir "%BASE_DIR%\waves\meteor\intro"
mkdir "%BASE_DIR%\waves\darkness\intro"
mkdir "%BASE_DIR%\waves\chicken\intro"
mkdir "%BASE_DIR%\waves\anvil\intro"

echo Estructura de carpetas generada exitosamente en server_config\masterbridge\midi
