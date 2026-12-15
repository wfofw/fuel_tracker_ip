[CmdletBinding()]
param(
    [string]$ProjectRoot = (Get-Location).Path,
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $ProjectRoot).Path

$required = @(
    'settings.gradle.kts',
    'build.gradle.kts',
    'gradlew.bat',
    'app/build.gradle.kts',
    'app/src/main/AndroidManifest.xml',
    'app/src/main/java/com/example/individual_project/MainActivity.java'
)
foreach ($item in $required) {
    if (-not (Test-Path -LiteralPath (Join-Path $root $item))) {
        throw "Required file missing: $item. Set project root using -ProjectRoot."
    }
}

$mainBase = Join-Path $root 'app/src/main/java/com/example/individual_project'
$testBase = Join-Path $root 'app/src/test/java/com/example/individual_project'
$manifest = Join-Path $root 'app/src/main/AndroidManifest.xml'

# Script note.
$moves = @()
foreach ($base in @($mainBase, $testBase)) {
    if (Test-Path -LiteralPath $base) {
        $nested = Get-ChildItem -LiteralPath $base -Recurse -File -Filter '*.java' |
            Where-Object { $_.DirectoryName -ne $base }
        foreach ($file in $nested) {
            $destination = Join-Path $base $file.Name
            if (Test-Path -LiteralPath $destination) {
                throw "Name conflict: $destination already exists. No files moved."
            }
            $moves += [PSCustomObject]@{ Source = $file.FullName; Destination = $destination }
        }
    }
}

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backup = Join-Path (Split-Path -Parent $root) ((Split-Path -Leaf $root) + "_backup_before_flattening_$stamp")
New-Item -ItemType Directory -Path $backup | Out-Null

# Script note.
$backupApp = Join-Path $backup 'app'
New-Item -ItemType Directory -Path $backupApp | Out-Null
foreach ($relative in @('src/main/java', 'src/test/java', 'src/androidTest/java', 'src/main/AndroidManifest.xml')) {
    $source = Join-Path $root (Join-Path 'app' $relative)
    if (Test-Path -LiteralPath $source) {
        $destination = Join-Path $backupApp $relative
        $destinationParent = Split-Path -Parent $destination
        New-Item -ItemType Directory -Force -Path $destinationParent | Out-Null
        Copy-Item -LiteralPath $source -Destination $destination -Recurse -Force
    }
}

# Script note.
foreach ($move in $moves) {
    Move-Item -LiteralPath $move.Source -Destination $move.Destination
}

# Script note.
$sourceRoots = @(
    (Join-Path $root 'app/src/main/java'),
    (Join-Path $root 'app/src/test/java'),
    (Join-Path $root 'app/src/androidTest/java')
)
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)
foreach ($sourceRoot in $sourceRoots) {
    if (-not (Test-Path -LiteralPath $sourceRoot)) { continue }
    Get-ChildItem -LiteralPath $sourceRoot -Recurse -File -Filter '*.java' | ForEach-Object {
        $content = [System.IO.File]::ReadAllText($_.FullName)
        $content = [regex]::Replace(
            $content,
            '(?m)^package\s+com\.example\.individual_project(?:\.[A-Za-z0-9_]+)+\s*;',
            'package com.example.individual_project;'
        )
        $content = $content.Replace('com.example.individual_project.data.', 'com.example.individual_project.')
        $content = $content.Replace('com.example.individual_project.logic.', 'com.example.individual_project.')
        $content = $content.Replace('com.example.individual_project.notifications.', 'com.example.individual_project.')
        # Script note.
        $content = [regex]::Replace(
            $content,
            '(?m)^import\s+com\.example\.individual_project\.(?:ApiClient|DatabaseHelper|FuelReceipt|Trip|FuelCalculator|ReminderReceiver);\r?\n',
            ''
        )
        [System.IO.File]::WriteAllText($_.FullName, $content, $utf8NoBom)
    }
}

# Script note.
$manifestText = [System.IO.File]::ReadAllText($manifest)
$manifestText = $manifestText.Replace('.notifications.ReminderReceiver', '.ReminderReceiver')
[System.IO.File]::WriteAllText($manifest, $manifestText, $utf8NoBom)

# Script note.
foreach ($base in @($mainBase, $testBase)) {
    if (Test-Path -LiteralPath $base) {
        Get-ChildItem -LiteralPath $base -Directory -Recurse |
            Sort-Object FullName -Descending |
            ForEach-Object {
                if (-not (Get-ChildItem -LiteralPath $_.FullName -Force)) {
                    Remove-Item -LiteralPath $_.FullName
                }
            }
    }
}

# Script note.
# Script note.
$misplacedGradle = Join-Path $mainBase 'build.gradle'
if (Test-Path -LiteralPath $misplacedGradle) {
    Remove-Item -LiteralPath $misplacedGradle -Force
}

Write-Host ''
Write-Host 'Java classes moved into one package:' -ForegroundColor Green
Write-Host $mainBase
Write-Host "Backup: $backup"
Write-Host ''
Write-Host 'Current Java package structure:' -ForegroundColor Cyan
& tree.com $mainBase /A /F

if (-not $SkipBuild) {
    Write-Host ''
    Write-Host 'Running Gradle build and unit tests...' -ForegroundColor Cyan
    Push-Location $root
    try {
        & .\gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle failed with exit code $LASTEXITCODE. Files were moved; backup: $backup"
        }
    }
    finally {
        Pop-Location
    }
    Write-Host 'Build and unit tests succeeded.' -ForegroundColor Green
}

Write-Host ''
Write-Host 'Backend, Docker, docs, and other project files were not changed.' -ForegroundColor Green
