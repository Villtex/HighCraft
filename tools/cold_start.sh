#!/bin/bash
# Starts a packaged Fabric server n times with a new world each and says whether it came up (skill server-tests, "Before a release").
# Usage: tools/cold_start.sh <folder with server.jar, mods/, eula.txt, server.properties> <n> [java 25]      deletes <folder>/world, logs: <folder>/log<i>.txt
cd "$1" || exit 1
java=${3:-$(ls -d ~/.gradle/jdks/*25*/bin/java | head -1)}
for i in $(seq 1 "$2"); do
  rm -rf world in; mkfifo in; sleep 100 > in & hold=$!
  timeout 95 "$java" -Xmx2G -jar server.jar nogui < in > "log$i.txt" 2>&1 & server=$!
  for t in $(seq 1 80); do grep -q 'Done (' "log$i.txt" && break; kill -0 $server 2>/dev/null || break; sleep 1; done
  echo "$i: $(grep -o 'Done ([^)]*)' "log$i.txt" || echo 'NOT STARTED') errors: $(grep -cE 'Exception|/ERROR' "log$i.txt")"
  if grep -q 'Done (' "log$i.txt"; then echo stop > in; wait $server; fi
  kill $hold 2>/dev/null
done
