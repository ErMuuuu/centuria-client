@echo off
setlocal
cd /d "%~dp0"
if exist "launcher\build\install\launcher\bin\launcher.bat" (
    call "launcher\build\install\launcher\bin\launcher.bat" %*
    if errorlevel 1 exit /b 1
    exit /b 0
)
echo Development build missing. Run gradlew.bat :launcher:installDist with JDK 21 first.
exit /b 1
