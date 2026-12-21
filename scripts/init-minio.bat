@echo off
title MinIO Initialization Tool

echo ============================================
echo   MinIO Bucket Setup
echo ============================================
echo.

where mc >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] mc command not found!
    echo Please install MinIO Client ^(mc^) and add it to PATH.
    echo.
    goto :end
)

echo [1/5] Checking MinIO service...
curl -s http://localhost:9000/minio/health/live >nul 2>&1
if %errorlevel% neq 0 (
    echo [WARNING] MinIO service might be down.
) else (
    echo MinIO service is running.
)
echo.

echo [2/5] Setting up MinIO alias...
mc alias set local http://localhost:9000 minioadmin minioadmin >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Failed to connect to MinIO!
    goto :end
)
echo Alias created.
echo.

echo [3/5] Creating contracts bucket...
mc mb local/contracts --ignore-existing >nul 2>&1
if %errorlevel% neq 0 (
    echo [WARNING] Bucket creation failed or already exists.
) else (
    echo Bucket created.
)
echo.

echo [4/5] Setting bucket to private...
mc anonymous set none local/contracts >nul 2>&1
echo Policy set to private.
echo.

echo [5/5] Configuring CORS...
mc cors set local/contracts cors-config.json >nul 2>&1
if %errorlevel% neq 0 (
    echo [WARNING] CORS setup might have failed.
) else (
    echo CORS configured successfully.
)
echo.

echo ============================================
echo   Verification
echo ============================================
echo.
mc anonymous get local/contracts
echo.
mc cors get local/contracts
echo.
echo Setup Complete!
echo ============================================

:end
echo.
pause