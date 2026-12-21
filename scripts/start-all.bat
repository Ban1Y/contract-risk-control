@echo off
echo ============================================
echo   Contract Risk Control - Start All Services
echo ============================================
echo.

set "PROJECT_ROOT=%~dp0.."
cd /d "%PROJECT_ROOT%"

echo [1/4] Starting Docker Services...
cd /d "%PROJECT_ROOT%\scripts"
docker compose up -d 2>nul || docker-compose up -d 2>nul
echo.

echo [Database] Waiting 8 seconds for MySQL to be fully ready...
timeout /t 8 /nobreak > nul

echo [Database] Executing init-database.sql to sync tables...
docker exec -i contract-mysql mysql -uroot -proot123 contract_risk_control < init-database.sql

echo [Database] Verification - Current tables in contract_risk_control:
docker exec -i contract-mysql mysql -uroot -proot123 -e "USE contract_risk_control; SHOW TABLES;"
echo.

echo [2/4] Starting Java Backend...
start "Java Backend - Spring Boot" /D "%PROJECT_ROOT%\backend-java" cmd /k "mvn spring-boot:run"
echo        Java window opened.
echo.

echo [3/4] Starting Python AI Service...
start "Python Backend - FastAPI" /D "%PROJECT_ROOT%\backend-python" cmd /k "venv\Scripts\activate && uvicorn app.main:app --reload --port 8000"
echo        Python window opened.
echo.

echo [4/4] Starting Frontend Vue3...
start "Frontend - Vue3" /D "%PROJECT_ROOT%\frontend" cmd /k "npm install && npm run dev"
echo        Frontend window opened.
echo.

echo ============================================