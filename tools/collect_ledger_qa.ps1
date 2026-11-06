param(
    [string]$GameDir = "$env:APPDATA\.minecraft",
    [string]$OutputZip = "BannerClaims-Ledger-QA-Captures.zip"
)
$folder = Join-Path $GameDir "screenshots"
if (-not (Test-Path $folder)) { throw "Screenshots folder not found: $folder" }
$captures = @(Get-ChildItem -Path $folder -File | Where-Object { $_.Name -like "bannerclaim-qa_*.png" -or $_.Name -like "bannerclaim-qa_*.json" })
if ($captures.Count -eq 0) { throw "No Ledger captures found. Open a Ledger page in Minecraft and press Ctrl+F8 first." }
Compress-Archive -LiteralPath @($captures | ForEach-Object FullName) -DestinationPath $OutputZip -Force
Write-Host "Collected $($captures.Count) files into $OutputZip"
