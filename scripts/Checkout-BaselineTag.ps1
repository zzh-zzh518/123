# Detached checkout or new branch from a saved baseline tag (rollback helper).
param(
    [Parameter(Mandatory = $true)]
    [string]$TagName,
    [string]$NewBranchName,
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot\Find-Git.ps1"
$git = Get-GitExecutable
if (-not $git) { throw "Git executable not found." }

Push-Location $ProjectRoot
try {
    & $git fetch --tags --all 2>$null
    & $git checkout $TagName
    if ($NewBranchName) {
        & $git checkout -b $NewBranchName
        Write-Host "Created branch $NewBranchName from $TagName"
    } else {
        Write-Host "Detached at tag $TagName (read-only state). Create branch: git switch -c fix/from-baseline"
    }
} finally {
    Pop-Location
}
