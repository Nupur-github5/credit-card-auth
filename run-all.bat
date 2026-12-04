@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

set SERVICES=eureka-server api-gateway auth-service card-validation-service fraud-service authorization-service notification-service

set MISSING=0
for %%S in (%SERVICES%) do (
    if not exist "%%S\target\%%S.jar" set MISSING=1
)

if "!MISSING!"=="1" (
    echo [run-all] One or more jars are missing - building the project...
    where mvn >nul 2>nul
    if !errorlevel! equ 0 (
        call mvn -B -DskipTests clean package
    ) else (
        call mvnw.cmd -B -DskipTests clean package
    )
    if !errorlevel! neq 0 (
        echo [run-all] Build failed. Fix the errors above and run again.
        pause
        exit /b 1
    )
)

echo [run-all] Starting eureka-server on port 8761...
start "eureka-server :8761" cmd /k java -jar eureka-server\target\eureka-server.jar

echo [run-all] Waiting 20 seconds for Eureka to come up...
timeout /t 20 /nobreak >nul

start "auth-service :8081" cmd /k java -jar auth-service\target\auth-service.jar
start "card-validation-service :8082" cmd /k java -jar card-validation-service\target\card-validation-service.jar
start "fraud-service :8083" cmd /k java -jar fraud-service\target\fraud-service.jar
start "authorization-service :8084" cmd /k java -jar authorization-service\target\authorization-service.jar
start "notification-service :8085" cmd /k java -jar notification-service\target\notification-service.jar
start "api-gateway :8080" cmd /k java -jar api-gateway\target\api-gateway.jar

echo.
echo [run-all] All services are starting in their own windows.
echo [run-all] Eureka dashboard : http://localhost:8761
echo [run-all] API gateway      : http://localhost:8080
echo [run-all] Give them about 30-40 seconds to register with Eureka before sending requests.
endlocal
