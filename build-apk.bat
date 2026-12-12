@echo off
setlocal enabledelayedexpansion
rem ============================================================
rem  Build APK untuk project Galeri (redsgalery)
rem  Pakai:
rem    build-apk.bat            -> APK release  (app-release.apk)
rem    build-apk.bat debug      -> APK debug    (app-debug.apk)
rem    build-apk.bat bundle     -> AAB Play     (app-release.aab)
rem    build-apk.bat clean      -> build bersih dari nol
rem ============================================================

cd /d "%~dp0"

if "%JAVA_HOME%"=="" (
    if exist "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" (
        set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
    ) else (
        echo [X] JAVA_HOME kosong dan Android Studio tidak ditemukan.
        echo     Set dulu, contoh: set "JAVA_HOME=C:\Program Files\Java\jdk-17"
        exit /b 1
    )
)
echo [i] JAVA_HOME = %JAVA_HOME%

rem Folder user di laptop ini mengandung spasi, yang membuat Gradle gagal dengan
rem "Unable to establish loopback connection". tmpdir dipindah ke path tanpa spasi.
set "TMPDIR=%~dp0.gradle\tmp"
if not exist "%TMPDIR%" mkdir "%TMPDIR%"
set "TMPDIR=%TMPDIR:\=/%"
set "GRADLE_OPTS=-Djdk.net.unixdomain.tmpdir=%TMPDIR% -Djava.io.tmpdir=%TMPDIR%"
set "TEMP=%TMPDIR%"
set "TMP=%TMPDIR%"

set "TASK=assembleRelease"
if /i "%~1"=="debug"  set "TASK=assembleDebug"
if /i "%~1"=="bundle" set "TASK=bundleRelease"
if /i "%~1"=="clean"  set "TASK=clean assembleRelease"
if /i "%~1"=="aab"    set "TASK=bundleRelease"

echo [i] Tugas Gradle: %TASK%
echo.
call "%~dp0gradlew.bat" %TASK% --console=plain
if errorlevel 1 (
    echo.
    echo [X] Build GAGAL. Baca pesan error di atas, atau lihat docs\CARA-BUILD-APK.md bagian 7.
    exit /b 1
)

echo.
echo [OK] Build selesai. Hasil:
if exist "app\build\outputs\apk\release\app-release.apk" echo      app\build\outputs\apk\release\app-release.apk
if exist "app\build\outputs\apk\debug\app-debug.apk"     echo      app\build\outputs\apk\debug\app-debug.apk
if exist "app\build\outputs\bundle\release\app-release.aab" echo      app\build\outputs\bundle\release\app-release.aab
echo.
endlocal
