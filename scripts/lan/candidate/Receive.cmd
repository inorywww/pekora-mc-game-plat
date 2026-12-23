@echo off
setlocal
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
java -Dfile.encoding=UTF-8 --source 17 "%~dp0Candidate.java" receive "%~dp0."
if errorlevel 1 (
    echo Receive failed. Check JDK 17, PowerShell and the share. No game files were installed.
    if /i not "%~1"=="/quiet" pause
    exit /b 1
)
echo Ready. This command does not install the mod or launch Minecraft.
if /i not "%~1"=="/quiet" pause
exit /b 0
