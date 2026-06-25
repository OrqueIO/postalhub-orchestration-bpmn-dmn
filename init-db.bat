@echo off
REM Initialize PostgreSQL databases for postalhub Pricing Example
REM This script creates all required databases and the postalhub user

REM Find PostgreSQL installation path
for /D %%D in ("C:\Program Files\PostgreSQL\*") do (
    set "PG_HOME=%%D"
    goto :found
)

:found
if not exist "%PG_HOME%\bin\psql.exe" (
    echo PostgreSQL installation not found in C:\Program Files\PostgreSQL\
    echo Please ensure PostgreSQL is installed and in the default location.
    pause
    exit /b 1
)

echo Using PostgreSQL from: %PG_HOME%
echo.
echo Creating databases and roles...
echo.

"%PG_HOME%\bin\psql.exe" -U postgres -f init-databases.sql

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo ERROR: Database initialization failed!
    pause
    exit /b 1
)

echo.
echo Databases initialized successfully!
echo You can now start the services.
pause
