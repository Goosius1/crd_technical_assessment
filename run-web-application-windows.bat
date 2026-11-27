@echo off
REM Account Rebalancer web application - double-click to run, then open the address it prints.
cd /d "%~dp0"

echo Building the application...
call "%CD%\mvnw.cmd" -q -B package -DskipTests
if errorlevel 1 (
    echo Build failed.
    pause
    exit /b 1
)

java -cp target\rebalancer.jar com.assessment.rebalancer.web.WebServer 8080
pause
