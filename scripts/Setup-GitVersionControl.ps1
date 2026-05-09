# Initializes Git, first commit, and annotated tag for rollback baseline.
# If Git is not installed, only runs New-SourceSnapshot.ps1.
param(
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path,
    [string]$TagName = "v1.0.0-cimo-baseline"
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot\Find-Git.ps1"
$git = Get-GitExecutable

if (-not $git) {
    Write-Warning "Git not found. Install Git for Windows (https://git-scm.com/download/win), reopen the terminal, then re-run this script."
    Write-Host "Optional offline backup: .\scripts\New-SourceSnapshot.ps1"
    exit 1
}

Push-Location $ProjectRoot
try {
    if (Test-Path ".git") {
        Write-Host "Repository already exists (.git present). Skipping init."
        & $git status -sb
        exit 0
    }

    & $git init -b main
    & $git add -A
    & $git status -sb
    & $git commit -m "Initial baseline: voicet cimo 1.0 (rollback-friendly)"
    & $git tag -a $TagName -m "Baseline for rollback; pair with remote backup"

    Write-Host ""
    Write-Host "Done. Tag: $TagName"
    Write-Host "Next: add remote and push (see scripts/Add-GitRemoteAndPush.ps1)"
} finally {
    Pop-Location
}
