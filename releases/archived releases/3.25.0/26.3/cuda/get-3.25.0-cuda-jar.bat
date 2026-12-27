@echo off
setlocal
rem Downloads (if needed) the parts of the 3.25.0 -cuda jar for Minecraft 26.3, joins them and checks the result.
rem Double-click this file. The finished jar appears next to it.
cd /d "%~dp0"
set "JAR=terrain-diffusion-mc-3.25.0-cuda+26.3.jar"
set "URL=https://raw.githubusercontent.com/RyanMichalak9808/terrain-diffusion-mc/master/releases/archived%%20releases/3.25.0/26.3/cuda/terrain-diffusion-mc-3.25.0-cuda%%2B26.3.jar"
set "SHA=e237dac842e6b162946a39d95d26e1c8645ca0610a42bc4403439afc416fd145"

for %%P in (part0 part1 part2 part3) do (
  if not exist "%JAR%.%%P" (
    echo Downloading %JAR%.%%P ...
    curl -L --fail -o "%JAR%.%%P" "%URL%.%%P" || goto :fail
  )
)

echo Joining parts...
copy /b /y "%JAR%.part0"+"%JAR%.part1"+"%JAR%.part2"+"%JAR%.part3" "%JAR%" >nul || goto :fail

echo Checking file...
certutil -hashfile "%JAR%" SHA256 | findstr /i "%SHA%" >nul || (
  echo ERROR: the joined jar is corrupted. Delete the .part files and run this again.
  goto :fail
)

echo.
echo Done! Copy "%JAR%" into your Minecraft mods folder.
echo (You can delete the .part files now.)
pause
exit /b 0

:fail
echo Something went wrong.
pause
exit /b 1
