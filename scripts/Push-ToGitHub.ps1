# One-shot: git init (if needed), first commit, tag baseline, add origin, push main + tags to GitHub.
# Requires: Git for Windows (winget install Git.Git), GitHub repo URL (HTTPS or SSH), and auth (HTTPS: credential manager / PAT; SSH: key).
param(
    [Parameter(Mandatory = $true, HelpMessage = "Your empty GitHub repo, e.g. https://github.com/you/voicet.git")]
    [string]$RepoUrl,
    [string]$Branch = "main",
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path,
    [string]$TagName = "v1.0.0-cimo-baseline",
    [string]$CommitMessage = "Initial import: voicet (cimo / Baidu ASR baseline)"
)

$ErrorActionPreference = "Stop"

function Get-GitExecutable {
    foreach ($p in @(
            "${env:ProgramFiles}\Git\bin\git.exe",
            "${env:ProgramFiles(x86)}\Git\bin\git.exe",
            "${env:LOCALAPPDATA}\Programs\Git\bin\git.exe"
        )) {
        if (Test-Path -LiteralPath $p) { return $p }
    }
    try {
        $cmd = Get-Command git -ErrorAction Stop
        if ($cmd.Source) { return $cmd.Source }
    } catch {}
    return $null
}

$git = Get-GitExecutable
if (-not $git) {
    Write-Host @"
Git was not found. Install it, then re-run this script:

  winget install Git.Git --accept-package-agreements --accept-source-agreements

Close and reopen the terminal (or log off/on) so PATH includes Git.
"@
    exit 1
}

Push-Location $ProjectRoot
try {
    if (-not (Test-Path ".git")) {
        & $git init -b $Branch
    }

    # Local identity only for this repo (so commit works without global git config)
    $prevEa = $ErrorActionPreference
    $ErrorActionPreference = 'SilentlyContinue'
    $locEmail = & $git config --local user.email 2>$null
    $locName = & $git config --local user.name 2>$null
    $ErrorActionPreference = $prevEa
    if ([string]::IsNullOrWhiteSpace($locEmail)) {
        & $git config --local user.email "voicet@users.noreply.github.com"
    }
    if ([string]::IsNullOrWhiteSpace($locName)) {
        & $git config --local user.name "voicet"
    }

    & $git add -A
    $status = & $git status --porcelain
    if ($status) {
        & $git commit -m $CommitMessage
    } else {
        Write-Host "Nothing to commit (clean tree)."
    }

    $tags = & $git tag -l $TagName
    if (-not $tags) {
        & $git tag -a $TagName -m "Rollback baseline"
    }

    $remotes = & $git remote
    if ($remotes -match 'origin') {
        & $git remote set-url origin $RepoUrl
    } else {
        & $git remote add origin $RepoUrl
    }

    Write-Host "Pushing $Branch and tags to origin ..."
    & $git push -u origin $Branch
    & $git push origin --tags

    Write-Host "Done. Open: $($RepoUrl -replace '\.git$','')"
} catch {
    Write-Error $_
    exit 1
} finally {
    Pop-Location
}
