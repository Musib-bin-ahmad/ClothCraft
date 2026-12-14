@echo off
rem Starts ClothCraft (build it first with: mvn clean package).
rem You can also drag a .ccd file onto this file to open it.
start "" javaw -jar "%~dp0target\clothcraft-1.0-SNAPSHOT.jar" %*
