#!/bin/sh
# same as run.ps1 but for mac / linux
#   ./run.sh GenerateLevel 42
#   ./run.sh Evaluate compare 100
cd "$(dirname "$0")" || exit 1
mkdir -p bin
find src -name '*.java' > bin/sources.txt
javac -nowarn -encoding UTF-8 -d bin @bin/sources.txt || exit 1
cp src/agents/behaviorTree/*.xml bin/agents/behaviorTree/

main=${1:-GenerateLevel}
[ $# -gt 0 ] && shift
java -cp bin "$main" "$@"
