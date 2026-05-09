# Adds origin (or sets URL) and pushes main + tags to your remote (GitHub / Gitee / Azure DevOps).
param(
    [Parameter(Mandatory = $true)]
    [string]$RemoteUrl,
    [string]$RemoteName = "origin",
    [string]$Branch = "main",
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot\Find-Git.ps1"
$git = Get-GitExecutable
if (-not $git) { throw "Git executable not found. Install Git for Windows first." }

Push-Location $ProjectRoot
try {
    if (-not (Test-Path ".git")) {
        throw "No .git directory. Run scripts/Setup-GitVersionControl.ps1 first."
    }
    $hasRemote = & $git remote 2>$null
    if ($hasRemote -match [regex]::Escape($RemoteName)) {
        & $git remote set-url $RemoteName $RemoteUrl
    } else {
        & $git remote add $RemoteName $RemoteUrl
    }
    & $git push -u $RemoteName $Branch
    & $git push $RemoteName --tags
    Write-Host "Pushed branch $Branch and all tags to $RemoteName"
} finally {
    Pop-Location
}
