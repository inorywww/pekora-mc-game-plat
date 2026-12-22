@echo off
setlocal
cd /d "%~dp0" || exit /b 1
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
java -version 2>&1 | findstr /R /C:"version .*17\." >nul
if errorlevel 1 (
    echo Select JDK 17 using JAVA_HOME first.
    pause
    exit /b 1
)
echo 1. Single client    2. Local server and two clients
choice /c 12 /n /m "Select 1 or 2: "
if errorlevel 3 exit /b 1
if errorlevel 2 goto pair
call gradlew.bat runClient
pause
exit /b
:pair
if not exist "run\pair\server\eula.txt" (
    echo Read https://www.minecraft.net/eula
    choice /c YN /n /m "Do you personally accept the Minecraft EULA for this local test server? [Y/N] "
    if errorlevel 2 exit /b 1
    if not errorlevel 1 exit /b 1
    >"run\pair\server\eula.txt" echo eula=true
)
call gradlew.bat build
if errorlevel 1 (
    pause
    exit /b 1
)
start "Pekora server - type stop to save and exit" cmd /k gradlew.bat -Ppair=server runServer
echo Wait for Done in the server console, then press a key to start TableA.
pause
start "TableA" cmd /k gradlew.bat -Ppair=a runClient
echo Wait for TableA to enter the world, then press a key to start TableB.
pause
start "TableB" cmd /k gradlew.bat -Ppair=b runClient
