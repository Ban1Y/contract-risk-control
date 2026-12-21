@echo off
echo ============================================
echo   Contract Risk Control - Stop All Services
echo ============================================
echo.

set "PROJECT_ROOT=%~dp0.."
cd /d "%PROJECT_ROOT%"

echo [1/2] Stopping Docker services...
cd /d "%PROJECT_ROOT%\scripts"
docker compose down 2>nul || docker-compose down 2>nul
echo.

echo [2/2] Releasing ports (8080, 8000, 5173)...
powershell -NoProfile -Command "$ports = @(8080, 8000, 5173); $killed = 0; foreach ($p in $ports) { $conns = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue; if ($conns) { foreach ($c in $conns) { try { Stop-Process -Id $c.OwningProcess -Force -ErrorAction Stop; Write-Host ('[SUCCESS] Killed PID {1} on port {0}' -f $p, $c.OwningProcess); $killed++ } catch { Write-Host ('[ERROR] Failed to kill PID {1} on port {0}. Run as Admin!' -f $p, $c.OwningProcess) } } } }; if ($killed -eq 0) { Write-Host 'No processes found on target ports.' }"
echo.

echo ============================================
echo   All services stopped successfully!
echo ============================================
echo.
pause