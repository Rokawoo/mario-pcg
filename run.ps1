# build + run
#   .\run.ps1                    random seed, watch it play
#   .\run.ps1 GenerateLevel 42
#   .\run.ps1 GenerateLevels
#   .\run.ps1 Evaluate compare 100
#   .\run.ps1 DrawLevels
#   .\run.ps1 TextToMario         bonus: click level 1, text -> real game
param(
    [string]$Main = "GenerateLevel",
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
