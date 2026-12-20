@echo off
rem Portable Windows build entry for the Aozhe Fabric mod.
rem Usage: set JAVA_HOME to a JDK 25 installation, then run build.cmd build
rem        build.cmd runServer | build.cmd runClient | build.cmd clean | build.cmd --stop
setlocal
if not defined JAVA_HOME (
    echo [aozhe] JAVA_HOME is not set. Install JDK 25 and set JAVA_HOME first.
    exit /b 1
)
set "GRADLE_USER_HOME=%~dp0.gradle-home"
set "TMP=%~dp0.tmp"
set "TEMP=%~dp0.tmp"
set "TMPDIR=%~dp0.tmp"
if not exist "%TMP%" mkdir "%TMP%"
call "%~dp0gradlew.bat" %*
exit /b %ERRORLEVEL%
