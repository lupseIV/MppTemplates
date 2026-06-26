# Usage:
#   .\new-project.ps1 JocMutariMPP
#   .\new-project.ps1 JocMutariMPP -Players 4 -Rounds 4
#
# Creates a copy of TemplatePractic at .\<ProjectName>\ and patches:
#   - settings.gradle  → rootProject.name
#   - application.properties → game.player-count, game.round-count

param(
    [Parameter(Mandatory=$true, Position=0)]
    [string]$ProjectName,

    [int]$Players = 3,
    [int]$Rounds  = 3
)

$template = Join-Path $PSScriptRoot "TemplatePractic"
$dest     = Join-Path $PSScriptRoot $ProjectName

if (Test-Path $dest) {
    Write-Error "Folder '$dest' already exists. Choose a different name or delete it first."
    exit 1
}

Write-Host "Copying template to $dest ..."
Copy-Item -Path $template -Destination $dest -Recurse

# Patch settings.gradle
$settingsFile = Join-Path $dest "settings.gradle"
(Get-Content $settingsFile) -replace "rootProject\.name\s*=\s*'TemplatePractic'", "rootProject.name = '$ProjectName'" |
    Set-Content $settingsFile

# Patch application.properties
$propsFile = Join-Path $dest "Server\src\main\resources\application.properties"
(Get-Content $propsFile) `
    -replace "^game\.player-count=\d+", "game.player-count=$Players" `
    -replace "^game\.round-count=\d+",  "game.round-count=$Rounds"  |
    Set-Content $propsFile

Write-Host ""
Write-Host "Done! Project created at: $dest"
Write-Host ""
Write-Host "Next steps:"
Write-Host "  1. Open $dest in IntelliJ (File > Open)"
Write-Host "  2. Uncomment @Service in the correct service file"
Write-Host "  3. Follow EXAM_GUIDE.md step by step"
