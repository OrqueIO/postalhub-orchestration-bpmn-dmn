# Initialize PostgreSQL databases for postalhub Pricing Example
# Run this script with: powershell -ExecutionPolicy Bypass -File init-db.ps1

$ErrorActionPreference = "Stop"

# Find PostgreSQL installation
$pgPath = Get-ChildItem "C:\Program Files\PostgreSQL" -Directory |
    Sort-Object Name -Descending |
    Select-Object -First 1

if (-not $pgPath) {
    Write-Error "PostgreSQL installation not found in C:\Program Files\PostgreSQL\"
    exit 1
}

$psqlExe = "$($pgPath.FullName)\bin\psql.exe"

if (-not (Test-Path $psqlExe)) {
    Write-Error "psql.exe not found at $psqlExe"
    exit 1
}

Write-Host "Using PostgreSQL from: $($pgPath.FullName)" -ForegroundColor Green
Write-Host "Initializing databases..." -ForegroundColor Cyan
Write-Host ""

# Execute the SQL initialization script
& $psqlExe -U postgres -f init-databases.sql

if ($LASTEXITCODE -ne 0) {
    Write-Error "Database initialization failed with exit code $LASTEXITCODE"
    exit 1
}

Write-Host ""
Write-Host "Databases initialized successfully!" -ForegroundColor Green
Write-Host "You can now start the services." -ForegroundColor Green
