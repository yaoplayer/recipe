@echo off
setlocal
rem Stop the project-local MySQL(3307) and Redis(6379) processes started by start-infra.cmd.
if "%MYSQL_PORT%"=="" set "MYSQL_PORT=3307"
if "%REDIS_PORT%"=="" set "REDIS_PORT=6379"

for /f "tokens=5" %%a in ('netstat -ano ^| findstr /r /c:":%MYSQL_PORT% .*LISTENING"') do (
  echo [stop] MySQL pid %%a
  taskkill /PID %%a /F >nul 2>nul
)
for /f "tokens=5" %%a in ('netstat -ano ^| findstr /r /c:":%REDIS_PORT% .*LISTENING"') do (
  echo [stop] Redis pid %%a
  taskkill /PID %%a /F >nul 2>nul
)
echo Done.
endlocal
