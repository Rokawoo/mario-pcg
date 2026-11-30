# build + run
#   .\run.ps1                    the game
#   .\run.ps1 TextToMario auto bt 42
#   .\run.ps1 GenerateLevel 42
#   .\run.ps1 GenerateLevels
#   .\run.ps1 Evaluate compare 100
#   .\run.ps1 DrawLevels
param(
    [string]$Main = "TextToMario",
    [Parameter(ValueFromRemainingArguments = $true)] $Rest
)

Set-Location $PSScriptRoot
$sources = "bin\sources.txt"
New-Item -ItemType Directory -Force bin | Out-Null
Get-ChildItem -Recurse src -Filter *.java | Resolve-Path -Relative |
    ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content $sources

javac -nowarn -encoding UTF-8 -d bin "@$sources"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

# tree xmls next to the classes
Copy-Item src\agents\behaviorTree\*.xml bin\agents\behaviorTree\ -Force

java -cp bin $Main @Rest
