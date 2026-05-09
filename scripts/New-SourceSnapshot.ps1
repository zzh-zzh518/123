# Creates a portable ZIP of sources + Gradle files (excludes build/, .gradle/, large tooling).
# Output: local-backups/voicet-snapshot-YYYYMMDD-HHmmss.zip
param(
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
)

$ErrorActionPreference = "Stop"
$outDir = Join-Path $ProjectRoot "local-backups"
if (-not (Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir | Out-Null }

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$zipName = "voicet-snapshot-$stamp.zip"
$zipPath = Join-Path $outDir $zipName

$tempRoot = Join-Path $env:TEMP "voicet-snap-$stamp"
$tempCopy = Join-Path $tempRoot "voicet"
New-Item -ItemType Directory -Path $tempCopy -Force | Out-Null

$excludeXD = @(
    ".git", ".gradle", "build", "decompiled-apk", ".tools", ".idea", "captures",
    "local-backups", ".cxx", ".externalNativeBuild", ".kotlin"
) | ForEach-Object { "/XD", $_ }

$args = @($ProjectRoot, $tempCopy, "/E", "/NFL", "/NDL", "/NJH", "/NJS", "/nc", "/ns", "/np") + $excludeXD
$null = & robocopy @args
if ($LASTEXITCODE -ge 8) {
    throw "robocopy failed with exit code $LASTEXITCODE"
}

if (Test-Path $zipPath) { Remove-Item -Force $zipPath }
Compress-Archive -Path (Join-Path $tempRoot "*") -DestinationPath $zipPath -CompressionLevel Optimal
Remove-Item -Recurse -Force $tempRoot

Write-Host "Snapshot written: $zipPath"
return $zipPath
