# builds the framework + our generator from the terminal, no ide needed
#   .\run.ps1                          -> GenerateLevel, random seed, watch the bt agent play it
#   .\run.ps1 GenerateLevel 42         -> same but seed 42
#   .\run.ps1 GenerateLevels           -> the 25 levels we hand in (levels/chunk)
#   .\run.ps1 Evaluate chunks          -> play every chunk alone
#   .\run.ps1 Evaluate compare 100     -> experiments from the readme
#   .\run.ps1 DrawLevels               -> pictures for the readme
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

# the agent reads its tree xml at runtime, copy them next to the classes too
Copy-Item src\agents\behaviorTree\*.xml bin\agents\behaviorTree\ -Force

java -cp bin $Main @Rest
