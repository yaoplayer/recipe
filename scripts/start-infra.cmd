@echo off
setlocal
rem Start project-local MySQL 8 (port 3307) and Redis (port 6379) for the default "local" profile.
rem Override paths/ports with environment variables if your installation differs.

if "%MYSQL_BASE%"=="" set "MYSQL_BASE=D:/Mysql"
if "%MYSQL_DATA%"=="" set "MYSQL_DATA=D:/java_program/mysql-local/data"
if "%MYSQL_PORT%"=="" set "MYSQL_PORT=3307"
if "%REDIS_HOME%"=="" set "REDIS_HOME=D:/Redis/Redis-8.12.2-Windows-x64-msys2"
if "%REDIS_PORT%"=="" set "REDIS_PORT=6379"

netstat -ano | findstr /r /c:":%MYSQL_PORT% .*LISTENING" >nul
if errorlevel 1 (
  echo [start] MySQL 8 on 127.0.0.1:%MYSQL_PORT% ...
  if not exist "%MYSQL_DATA%" (
    mkdir "%MYSQL_DATA%\..\log" >nul 2>nul
    "%MYSQL_BASE%\bin\mysqld.exe" --initialize-insecure --basedir="%MYSQL_BASE%" --datadir="%MYSQL_DATA%" --console
  )
  if not exist "%MYSQL_DATA%\..\log" mkdir "%MYSQL_DATA%\..\log" >nul 2>nul
  start "mysql-%MYSQL_PORT%" /min "%MYSQL_BASE%\bin\mysqld.exe" --basedir="%MYSQL_BASE%" --datadir="%MYSQL_DATA%" --port=%MYSQL_PORT% --bind-address=127.0.0.1 --mysqlx=0 --console --log-error="%MYSQL_DATA%\..\log\error.log"
) else (
  echo [skip] MySQL already listening on %MYSQL_PORT%
)

netstat -ano | findstr /r /c:":%REDIS_PORT% .*LISTENING" >nul
if errorlevel 1 (
  echo [start] Redis on 127.0.0.1:%REDIS_PORT% ...
  start "redis-%REDIS_PORT%" /min /d "%REDIS_HOME%" "%REDIS_HOME%\redis-server.exe" "%REDIS_HOME%\redis.conf"
) else (
  echo [skip] Redis already listening on %REDIS_PORT%
)

echo.
echo MySQL: 127.0.0.1:%MYSQL_PORT%  user=root  password=(empty)  database=recipe_ai
echo Redis: 127.0.0.1:%REDIS_PORT%
echo Now run RecipeAiApplication in IDEA or: java -jar target\recipe-ai.jar
endlocal
