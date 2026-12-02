# Start the LifeLink local development stack and print helpful endpoints.
# Usage: .\project\scripts\dev.ps1
$ErrorActionPreference = 'Stop'

$dockerDir = Join-Path $PSScriptRoot '..\docker'
$envFile = Join-Path $dockerDir '.env'
$exampleFile = Join-Path $dockerDir '.env.example'

if (-not (Test-Path $envFile)) {
    Copy-Item $exampleFile $envFile
    Write-Host "Created $envFile from .env.example (DEV-ONLY defaults)."
}

$envValues = @{}
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^([^#][^=]*)=(.*)$') { $envValues[$matches[1]] = $matches[2] }
}
$missing = @('MONGO_ROOT_PASSWORD', 'MONGO_APP_PASSWORD', 'JWT_SECRET') |
    Where-Object { -not $envValues.ContainsKey($_) -or [string]::IsNullOrWhiteSpace($envValues[$_]) }
if ($missing.Count -gt 0 -or $envValues['JWT_SECRET'] -like 'replace-with-*') {
    throw "Set MONGO_ROOT_PASSWORD, MONGO_APP_PASSWORD, and a real JWT_SECRET in $envFile before starting."
}

$frontendPort = if ($envValues.ContainsKey('FRONTEND_PORT')) { $envValues['FRONTEND_PORT'] } else { '15173' }
$backendPort = if ($envValues.ContainsKey('BACKEND_PORT')) { $envValues['BACKEND_PORT'] } else { '18080' }
$mongoPort = if ($envValues.ContainsKey('MONGO_PORT')) { $envValues['MONGO_PORT'] } else { '27019' }

Push-Location $dockerDir
try {
    Write-Host '==> Starting LifeLink compose stack...'
    docker compose up -d --build
    if ($LASTEXITCODE -ne 0) { throw "docker compose up failed with exit code $LASTEXITCODE" }
    Write-Host ''
    Write-Host '==> Container status'
    docker compose ps
    Write-Host ''
    Write-Host '==> Useful URLs'
    Write-Host "  Frontend SPA      : http://localhost:$frontendPort"
    Write-Host "  Frontend health   : http://localhost:$frontendPort/healthz"
    Write-Host "  Backend API       : http://localhost:$backendPort"
    Write-Host "  Backend Actuator  : http://localhost:$backendPort/actuator/health"
    Write-Host "  MongoDB Compass   : mongodb://<root-user>:<root-password>@127.0.0.1:$mongoPort/lifelink?authSource=admin&directConnection=true"
    Write-Host '  (*) only if Spring Boot Actuator is enabled'
    Write-Host ''
    Write-Host "==> Health / log commands (run from $dockerDir)"
    Write-Host '  docker compose logs -f backend frontend'
    Write-Host '  docker compose exec -T mongo mongosh --quiet --eval "db.hello().isWritablePrimary"'
    Write-Host '  docker compose exec -T backend nc -z 127.0.0.1 8080'
    Write-Host '  docker compose down        # stop services, keep MongoDB and recovery volumes'
}
finally {
    Pop-Location
}
