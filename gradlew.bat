@rem Gradle startup script for Windows
@echo off
setlocal
set APP_HOME=%~dp0
set CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
if not exist "%CLASSPATH%" (
    echo gradle-wrapper.jar is missing. Run "gradle wrapper --gradle-version 9.7.1" or use BUILD_MOD.bat / GitHub Actions.
    exit /b 1
)
java.exe -Xmx64m -Xms64m -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
