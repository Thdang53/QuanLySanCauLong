@echo off
chcp 65001 >nul
title Davies Arena - SQL Server Backend & Ket noi Dien thoai

echo ============================================================
echo   DAVIES ARENA - KHOI DONG BACKEND SQL SERVER ^& DIEN THOAI
echo ============================================================
echo.

REM 1. Tim adb.exe tu dong (D:\Android\Sdk hoac LocalAppData hoac PATH)
set "ADB_EXE=adb"
if exist "D:\Android\Sdk\platform-tools\adb.exe" set "ADB_EXE=D:\Android\Sdk\platform-tools\adb.exe"
if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB_EXE=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"

REM 2. Tim java.exe tu dong (JDK 17 hoac PATH)
set "JAVA_EXE=java"
set "JAVAC_EXE=javac"
if exist "C:\Program Files\Microsoft\jdk-17.0.21.21-hotspot\bin\java.exe" (
    set "JAVA_EXE=C:\Program Files\Microsoft\jdk-17.0.21.21-hotspot\bin\java.exe"
    set "JAVAC_EXE=C:\Program Files\Microsoft\jdk-17.0.21.21-hotspot\bin\javac.exe"
)

REM 3. Kiem tra va noi cong 8080 qua USB toi dien thoai
echo [1/3] Dang ket noi dien thoai qua cap USB (adb reverse 8080)...
"%ADB_EXE%" devices
"%ADB_EXE%" reverse tcp:8080 tcp:8080 >nul 2>&1
if %errorlevel%==0 (
    echo   -^> DA NOI CONG 8080 THANH CONG QUA CAP USB!
    "%ADB_EXE%" shell am start -n com.example.androidapp/.LoginActivity >nul 2>&1
    echo   -^> Da tu dong mo App Davies Arena tren dien thoai!
) else (
    echo   [!] Chua thay dien thoai USB (hoac dang dung may ao). Van tiep tuc bat Server...
)
echo.

REM 4. Dong server cu dang chiem cong 8080 (neu co) de tranh loi trung cong
echo [2/3] Dang kiem tra cong 8080...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr ":8080" ^| findstr "LISTENING"') do (
    taskkill /F /PID %%a >nul 2>&1
)

REM 5. Bien dich (neu chua co .class) va chay SqlServerBackend
echo [3/3] Dang khoi dong SQL Server Backend (BadmintonDB)...
echo       (GIU CUA SO NAY MO TRONG SUOT BUOI BAO CAO!)
echo.
cd /d "%~dp0BackendServer"
if not exist "SqlServerBackend.class" (
    "%JAVAC_EXE%" -encoding UTF-8 SqlServerBackend.java
)
"%JAVA_EXE%" "-Dfile.encoding=UTF-8" SqlServerBackend

echo.
echo Server da dung. Bam phim bat ky de dong cua so...
pause >nul
