# Shared helper: resolve git.exe on Windows / PATH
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
