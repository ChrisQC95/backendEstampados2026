param([switch]$RefreshMap)

$ErrorActionPreference = 'Stop'

$backendDirectory = Split-Path -Parent $PSScriptRoot
$dataDirectory = Join-Path $backendDirectory 'osrm-data'
$pbfPath = Join-Path $dataDirectory 'peru-latest.osm.pbf'
$image = 'ghcr.io/project-osrm/osrm-backend:v26.10.0-debian'
$composeFile = Join-Path $backendDirectory 'docker-compose.osrm.yml'

$dockerCommand = Get-Command docker -ErrorAction SilentlyContinue
if (-not $dockerCommand) {
    # Docker Desktop per-user installs place the CLI here, which may not be on
    # PATH in an already-open PowerShell session.
    $perUserDocker = Join-Path $env:LOCALAPPDATA 'Programs\DockerDesktop\resources\bin'
    if (Test-Path (Join-Path $perUserDocker 'docker.exe')) {
        $env:PATH = "$perUserDocker;$env:PATH"
        $dockerCommand = Get-Command docker -ErrorAction SilentlyContinue
    }
}

if (-not $dockerCommand) {
    throw 'Docker CLI no está instalado. Instala e inicia Docker Desktop y vuelve a ejecutar este script.'
}

New-Item -ItemType Directory -Force -Path $dataDirectory | Out-Null
$dockerDataPath = (Resolve-Path $dataDirectory).Path.Replace('\', '/')

$dockerInfoOutput = & docker info 2>&1
if ($LASTEXITCODE -ne 0) {
    Write-Host 'No se pudo conectar con el motor de Docker.' -ForegroundColor Yellow
    if ($dockerInfoOutput) {
        Write-Host ($dockerInfoOutput | Out-String).Trim()
    }
    throw 'Inicia Docker Desktop, espera a que indique que el motor está ejecutándose y vuelve a ejecutar este script.'
}

if ($RefreshMap -or -not (Test-Path $pbfPath)) {
    Write-Host 'Descargando el extracto OpenStreetMap de Perú (~245 MB)...'
    Invoke-WebRequest -Uri 'https://download.geofabrik.de/south-america/peru-latest.osm.pbf' -OutFile $pbfPath
}

Write-Host 'Descargando la imagen oficial de OSRM...'
docker pull $image
if ($LASTEXITCODE -ne 0) { throw 'No se pudo descargar la imagen oficial de OSRM.' }

if ($RefreshMap -or -not (Test-Path (Join-Path $dataDirectory 'peru-latest.osrm.partition'))) {
    Write-Host 'Construyendo la red de carreteras de Perú. Este paso puede tardar varios minutos...'
    docker run --rm --mount "type=bind,source=$dockerDataPath,target=/data" $image osrm-extract -p /opt/car.lua /data/peru-latest.osm.pbf
    if ($LASTEXITCODE -ne 0) { throw 'Falló osrm-extract; revisa espacio en disco y memoria asignada a Docker.' }

    docker run --rm --mount "type=bind,source=$dockerDataPath,target=/data" $image osrm-partition /data/peru-latest.osrm
    if ($LASTEXITCODE -ne 0) { throw 'Falló osrm-partition.' }

    docker run --rm --mount "type=bind,source=$dockerDataPath,target=/data" $image osrm-customize /data/peru-latest.osrm
    if ($LASTEXITCODE -ne 0) { throw 'Falló osrm-customize.' }
} else {
    Write-Host 'La red de carreteras ya está procesada; se reutilizará.'
}

Write-Host 'Iniciando OSRM en localhost:5000...'
docker compose -f $composeFile up -d
if ($LASTEXITCODE -ne 0) { throw 'No se pudo iniciar el servicio OSRM con Docker Compose.' }

Write-Host 'OSRM quedó iniciado. Prueba local con:'
Write-Host "Invoke-RestMethod -Uri 'http://localhost:5000/route/v1/driving/-77.03,-12.05;-77.02,-12.06?overview=false'"
