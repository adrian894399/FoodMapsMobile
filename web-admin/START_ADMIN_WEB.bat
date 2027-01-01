@echo off
title KantinKita FoodMapGIS — Web Admin & Real-Time Server
cd /d "%~dp0"

set "NODE_BIN="
if exist "D:\ANDROID STUDIO\node.exe" set "NODE_BIN=D:\ANDROID STUDIO\node.exe"
if "%NODE_BIN%"=="" if exist "C:\laragon\bin\nodejs\node-v22\node.exe" set "NODE_BIN=C:\laragon\bin\nodejs\node-v22\node.exe"
if "%NODE_BIN%"=="" set "NODE_BIN=node"

echo [1/2] Mengecek kabel USB HP (adb reverse tcp:8080 tcp:8080)...
if exist "C:\Users\LENOVO\AppData\Local\Android\Sdk\platform-tools\adb.exe" (
    "C:\Users\LENOVO\AppData\Local\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080 >nul 2>&1
    if %errorlevel%==0 (
        echo       OK! HP via USB dapat langsung terhubung ke http://127.0.0.1:8080
    ) else (
        echo       Info: Tidak ada HP tercolok via USB - gunakan Wi-Fi LAN IP yang tampil di bawah.
    )
)

echo [2/2] Menjalankan server Web Admin & API Real-Time di port 8080...
echo.
start "" "http://localhost:8080"
"%NODE_BIN%" server.js
pause
