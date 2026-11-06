# Realmforge initial one-time GitHub migration. No credentials are embedded.
$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$checkout = Join-Path (Split-Path $projectRoot -Parent) 'Realmforge-git'
$remote = 'https://github.com/bradleybogdan-rgb/Realmforge.git'

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw 'Git is not installed or not in PATH. Install Git for Windows, then rerun.'
}
if (Test-Path $checkout) {
    throw "Destination $checkout already exists. Rename or remove it first to avoid overwriting any existing edits."
}

Write-Host "Cloning $remote..."
& git clone --branch main $remote $checkout
if ($LASTEXITCODE -ne 0) { throw 'Git clone failed. Check your GitHub sign-in and repository access.' }

# Robocopy is deliberately not /MIR: it will not delete files already in GitHub.
Write-Host 'Copying source files and resource assets...'
& robocopy $projectRoot $checkout /E /XD .git .gradle build run run-data out .idea .vscode /XF *.log *.class
if ($LASTEXITCODE -ge 8) { throw 'File copy failed; nothing was committed.' }

Push-Location $checkout
try {
    & git add -A
    if ($LASTEXITCODE -ne 0) { throw 'git add failed.' }
    & git diff --cached --quiet
    if ($LASTEXITCODE -eq 0) {
        Write-Host 'No changes detected; the repository is already up to date.'
    } elseif ($LASTEXITCODE -eq 1) {
        & git commit -m 'Import Realmforge source from Banner Claims preview and rebrand display metadata'
        if ($LASTEXITCODE -ne 0) { throw 'git commit failed. Configure Git user.name and user.email if prompted.' }
        & git push origin main
        if ($LASTEXITCODE -ne 0) { throw 'git push failed. Files remain committed locally in the cloned working tree.' }
        Write-Host 'Realmforge source pushed successfully. Inspect GitHub to verify files.'
    } else {
        throw 'git diff failed.'
    }
} finally {
    Pop-Location
}
