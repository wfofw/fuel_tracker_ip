$ErrorActionPreference = 'Stop'

function Write-Step([string]$Message) {
    Write-Host "`n=== $Message ===" -ForegroundColor Cyan
}

function Invoke-Checked([string]$File, [string[]]$Arguments) {
    & $File @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Command failed ($LASTEXITCODE): $File $($Arguments -join ' ')"
    }
}

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ProjectRoot

$Backend = Join-Path $ProjectRoot 'backend'
$Requirements = Join-Path $Backend 'requirements.txt'
$Compose = Join-Path $ProjectRoot 'docker-compose.yml'
$Gradle = Join-Path $ProjectRoot 'gradlew.bat'

foreach ($Required in @($Requirements, $Compose, $Gradle, (Join-Path $Backend 'app\main.py'))) {
    if (-not (Test-Path $Required)) {
        throw "Required project file not found: $Required`nPlace this script in the project root (next to docker-compose.yml and gradlew.bat)."
    }
}

Write-Step 'Check Docker Engine'
Invoke-Checked 'docker' @('info')

Write-Step 'Download the base images while VPN/internet is available'
$Images = @('python:3.12-slim', 'postgres:16-alpine')
foreach ($ImageName in $Images) {
    & docker image inspect $ImageName *> $null
    if ($LASTEXITCODE -ne 0) {
        Invoke-Checked 'docker' @('pull', $ImageName)
    } else {
        Write-Host "Image already present: $ImageName"
    }
}

Write-Step 'Build Linux Python wheels into backend\wheelhouse'
$Wheelhouse = Join-Path $Backend 'wheelhouse'
New-Item -ItemType Directory -Force -Path $Wheelhouse | Out-Null
Get-ChildItem -Path $Wheelhouse -Force -ErrorAction SilentlyContinue | Remove-Item -Recurse -Force
$BackendMount = ($Backend -replace '\\', '/')
$WheelCommand = 'python -m pip wheel --only-binary=:all: --wheel-dir wheelhouse -r requirements.txt'
try {
    Invoke-Checked 'docker' @(
        'run', '--rm',
        '--mount', "type=bind,source=$BackendMount,target=/backend",
        '--workdir', '/backend',
        'python:3.12-slim',
        'sh', '-lc', $WheelCommand
    )
} catch {
    Write-Warning 'Docker container could not reach PyPI. Trying Windows pip with Linux x86_64 wheel targets.'
    Get-ChildItem -Path $Wheelhouse -Force -ErrorAction SilentlyContinue | Remove-Item -Recurse -Force
    if (-not (Get-Command py -ErrorAction SilentlyContinue)) {
        throw 'Could not download wheels through Docker, and Python Launcher (py) is not installed for the Windows fallback.'
    }
    Invoke-Checked 'py' @(
        '-m', 'pip', 'download',
        '--only-binary=:all:',
        '--platform', 'manylinux_2_28_x86_64',
        '--platform', 'manylinux2014_x86_64',
        '--implementation', 'cp',
        '--python-version', '3.12',
        '--abi', 'cp312', '--abi', 'abi3', '--abi', 'none',
        '--dest', $Wheelhouse,
        '-r', $Requirements
    )
}

Write-Step 'Write an offline-only backend Dockerfile'
$Dockerfile = @'
FROM python:3.12-slim
WORKDIR /app
COPY wheelhouse/ /wheelhouse/
COPY requirements.txt .
RUN pip install --no-cache-dir --no-index --find-links=/wheelhouse -r requirements.txt && rm -rf /wheelhouse
COPY app ./app
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
'@
Set-Content -Path (Join-Path $Backend 'Dockerfile') -Value $Dockerfile -Encoding ASCII

$DockerIgnore = @'
.venv/
__pycache__/
*.py[cod]
.pytest_cache/
.env
'@
Set-Content -Path (Join-Path $Backend '.dockerignore') -Value $DockerIgnore -Encoding ASCII

Write-Step 'Give the API image a stable local tag'
$ComposeText = Get-Content -Raw -Path $Compose
if ($ComposeText -notmatch '(?m)^\s*image:\s*fueltracker-api:offline\s*$') {
    $BuildPattern = '(?m)^(\s+build:\s*\./backend)\s*$'
    if (-not [regex]::IsMatch($ComposeText, $BuildPattern)) {
        throw 'Could not find "build: ./backend" under the api service in docker-compose.yml. No Compose changes were made.'
    }
    Copy-Item $Compose (Join-Path $ProjectRoot 'docker-compose.yml.before-offline.bak') -Force
    $ComposeRegex = [regex]::new($BuildPattern)
    $ComposeText = $ComposeRegex.Replace($ComposeText, ('$1' + "`r`n    image: fueltracker-api:offline"), 1)
    Set-Content -Path $Compose -Value $ComposeText -Encoding UTF8
}

Write-Step 'Build API fully offline from the prepared wheelhouse'
Invoke-Checked 'docker' @('compose', 'build', '--no-cache', '--pull=false', 'api')

Write-Step 'Create offline launch and stop scripts'
$StartScript = @'
@echo off
cd /d "%~dp0"
echo Starting FuelTracker backend (no build, no image pull)...
docker compose up -d --no-build --pull never
if errorlevel 1 goto failed
for /L %%i in (1,1,30) do (
  curl.exe -fsS http://localhost:8000/health >nul 2>&1
  if not errorlevel 1 goto ready
  timeout /t 2 /nobreak >nul
)
echo Backend did not become ready. Recent API logs:
docker compose logs --tail=80 api
pause
exit /b 1
:ready
echo Backend is ready: http://localhost:8000/health
echo API documentation: http://localhost:8000/docs
exit /b 0
:failed
echo Docker could not start the local containers. Check that Docker Desktop is running.
pause
exit /b 1
'@
Set-Content -Path (Join-Path $ProjectRoot 'start_demo.bat') -Value $StartScript -Encoding ASCII

$StopScript = @'
@echo off
cd /d "%~dp0"
docker compose down
echo Containers stopped. PostgreSQL data volume was preserved.
pause
'@
Set-Content -Path (Join-Path $ProjectRoot 'stop_demo.bat') -Value $StopScript -Encoding ASCII

Write-Step 'Start backend and verify the health endpoint'
Invoke-Checked 'docker' @('compose', 'up', '-d', '--no-build', '--pull', 'never')
$Healthy = $false
for ($i = 0; $i -lt 30; $i++) {
    try {
        $Response = Invoke-RestMethod -Uri 'http://localhost:8000/health' -TimeoutSec 3
        if ($Response.status -eq 'ok') { $Healthy = $true; break }
    } catch { Start-Sleep -Seconds 2 }
}
if (-not $Healthy) {
    & docker compose logs --tail=100 api
    throw 'API did not answer at http://localhost:8000/health.'
}
Write-Host 'API health check passed.' -ForegroundColor Green

Write-Step 'Build Android APK using cached Gradle dependencies only'
Invoke-Checked $Gradle @('--offline', ':app:assembleDebug')
$Apk = Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path $Apk)) { throw "APK not found after Gradle build: $Apk" }

$OfflineDir = Join-Path $ProjectRoot 'offline-demo'
New-Item -ItemType Directory -Force -Path $OfflineDir | Out-Null
Copy-Item $Apk (Join-Path $OfflineDir 'FuelTracker-debug.apk') -Force

Write-Step 'Export Docker images as a portable backup'
Invoke-Checked 'docker' @('save', '-o', (Join-Path $OfflineDir 'fueltracker-docker-images.tar'), 'postgres:16-alpine', 'fueltracker-api:offline')

$Readme = @'
FUELTRACKER — OFFLINE DEMO

Preparation completed on the development computer.

To start the demo:
1. Start Docker Desktop and wait for the engine to become ready.
2. Double-click start_demo.bat in the project root.
3. Start the Android emulator from Android Studio.
4. Open/run the FuelTracker app. For the standard Android emulator, the host API address is http://10.0.2.2:8000.
5. The backend health endpoint is http://localhost:8000/health; Swagger is http://localhost:8000/docs.

To stop the backend, double-click stop_demo.bat. The PostgreSQL named volume is preserved.

The offline-demo folder contains the debug APK and a Docker image archive. The archive is only needed when moving the demo to another computer; load it there with:
  docker load -i offline-demo\fueltracker-docker-images.tar
Then start with start_demo.bat.

Use the Android emulator on the same laptop for the most reliable demonstration. A physical phone on school Wi-Fi may be blocked from reaching the laptop by Wi-Fi client isolation.
'@
Set-Content -Path (Join-Path $OfflineDir 'README.txt') -Value $Readme -Encoding UTF8

Write-Host "`nOFFLINE PREPARATION COMPLETED." -ForegroundColor Green
Write-Host "APK: $($OfflineDir)\FuelTracker-debug.apk"
Write-Host "Docker images: $($OfflineDir)\fueltracker-docker-images.tar"
Write-Host 'Test with internet disabled: run stop_demo.bat, disconnect internet, then run start_demo.bat and check /health.'
