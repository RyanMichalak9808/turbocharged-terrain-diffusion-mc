@echo off
setlocal
rem Downloads (if needed) the parts of the 3.16.11 -cuda jar, joins them and checks the result.
rem Double-click this file. The finished jar appears next to it.
cd /d "%~dp0"
set "JAR=terrain-diffusion-mc-3.16.11-cuda+26.3.jar"
set "URL=https://raw.githubusercontent.com/RyanMichalak9808/terrain-diffusion-mc/master/releases/archived%%20releases/3.16.11/cuda/terrain-diffusion-mc-3.16.11-cuda%%2B26.3.jar"
set "SHA=6d6cb31dc3ea124de9a7c4b0aba9bec71334d097e82478da87ce3c7c1f44e168"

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
