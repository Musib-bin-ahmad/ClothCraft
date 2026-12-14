@echo off
rem ------------------------------------------------------------------
rem  Makes Windows open .ccd files with ClothCraft when you double-click
rem  them (for the current user only, no administrator rights needed).
rem  1. Build the program once:   mvn clean package
rem  2. Double-click this file.
rem ------------------------------------------------------------------
set "JAR=%~dp0target\clothcraft-1.0-SNAPSHOT.jar"
if not exist "%JAR%" (
    echo Cannot find %JAR%
    echo Build it first with:  mvn clean package
    pause
    exit /b 1
)
reg add "HKCU\Software\Classes\.ccd" /ve /d "ClothCraft.Design" /f >nul
reg add "HKCU\Software\Classes\ClothCraft.Design" /ve /d "ClothCraft design" /f >nul
reg add "HKCU\Software\Classes\ClothCraft.Design\shell\open\command" /ve /d "\"javaw.exe\" -jar \"%JAR%\" \"%%1\"" /f >nul
echo Done. Double-click any .ccd file to open it in ClothCraft.
pause
