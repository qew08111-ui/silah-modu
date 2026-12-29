@echo off
setlocal enabledelayedexpansion
title Build Precision Sidearms (Minecraft 26.3 Fabric)

echo ========================================================
echo  Precision Sidearms - Minecraft 26.3 Fabric Mod Builder
echo ========================================================
echo.

where java >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Java 25 was not found in PATH.
    echo Install Eclipse Temurin JDK 25 from https://adoptium.net/
    pause
    exit /b 1
)

for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VER=%%v"
echo Detected Java version: !JAVA_VER!
echo.

if exist "gradle\wrapper\gradle-wrapper.jar" (
    echo Running Gradle Wrapper build...
    call gradlew.bat build --no-daemon
) else (
    where gradle >nul 2>nul
    if errorlevel 1 (
        echo [INFO] gradle-wrapper.jar is not bundled and global Gradle is not installed.
        echo Install Gradle 9.7.1+ OR push this folder to GitHub to build automatically
        echo using .github\workflows\build.yml (zero local setup).
        pause
        exit /b 1
    )
    echo Generating Gradle wrapper and building...
    call gradle wrapper --gradle-version 9.7.1
    call gradlew.bat build --no-daemon
)

if errorlevel 1 (
    echo.
    echo [ERROR] Build failed. Check the compiler output above.
    pause
    exit /b 1
)

for %%f in ("build\libs\precision-sidearms-*.jar") do (
    echo %%~nf | findstr /i "sources" >nul
    if errorlevel 1 (
        copy /Y "%%f" "%~dp0precision-sidearms-1.0.0.jar" >nul
        echo.
        echo [SUCCESS] Playable mod JAR copied to:
        echo   %~dp0precision-sidearms-1.0.0.jar
        echo Drop it straight into your .minecraft\mods folder!
    )
)

echo.
pause
