# Downloads the speech model used for the captions of the vertical clips (once, 488 MB, into HYPECUT\models).
# Usage, from the HYPECUT folder:   .\scripts\get-caption-model.ps1

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue' # the progress bar makes downloads many times slower
$folder = Join-Path (Split-Path -Parent $PSScriptRoot) 'models'
$file = Join-Path $folder 'ggml-small.bin'
$sha256 = '1BE3A9B2063867B937E64E2EC7483364A79917E157FA98C5D94B5C1FFFEA987B'

function Test-Model($path) { (Test-Path $path) -and ((Get-FileHash $path -Algorithm SHA256).Hash -eq $sha256) }

if (Test-Model $file) {
    Write-Host "The speech model is already there: $file" -ForegroundColor Green
    exit 0
}
New-Item -ItemType Directory -Force $folder | Out-Null
Write-Host "Downloading the speech model (488 MB, a few minutes)..." -ForegroundColor Cyan
Invoke-WebRequest -UseBasicParsing -OutFile "$file.part" -Uri 'https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin'
if (-not (Test-Model "$file.part")) {
    Remove-Item "$file.part"
    Write-Host "The download is damaged: run this script again." -ForegroundColor Red
    exit 1
}
Move-Item -Force "$file.part" $file
Write-Host "Done. The next vertical clips will have captions." -ForegroundColor Green
