@echo off
setlocal
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
if not defined LOCALAPPDATA exit /b 1
java -Dfile.encoding=UTF-8 --source 17 "%~dp0Sync.java" "%~dp0." "%LOCALAPPDATA%\PekoraPlay"
if errorlevel 1 (
    echo Sync failed. Check JDK 17, the share and local changes.
    pause
    exit /b 1
)
echo To play, open Play.cmd in the local project folder.
start "" explorer.exe "%LOCALAPPDATA%\PekoraPlay\game_plat"
pause
