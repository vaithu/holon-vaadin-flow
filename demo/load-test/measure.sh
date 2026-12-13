#!/bin/bash
# bash measure.sh <name> <path> [users]  — live heap per UI on app1 after N sessions are spread over the 4 instances
name=$1; path=$2; users=${3:-800}
J="docker exec docker-app1-1 /tmp/openjdk/bin/jcmd 1"
used() { $J GC.run >/dev/null 2>&1; $J GC.heap_info | grep -o "used [0-9]*K" | head -1 | grep -o "[0-9]*"; }
uis() { docker exec docker-app1-1 curl -s localhost:8080/actuator/prometheus | grep -E "^(vaadin_ui_active|tomcat_sessions_active_current_sessions)" | awk '{printf "%s=%s ", $1, $2}'; }
docker restart docker-app1-1 >/dev/null
until [ "$(docker inspect -f '{{.State.Health.Status}}' docker-app1-1)" = healthy ]; do sleep 5; done
SHELL_SKIP=$SKIP node hold.mjs $name "$path" 40 >/dev/null; sleep 3          # warm-up: class loading, caches
b=$(used); echo "baseline usedKB=$b $(uis)"
SHELL_SKIP=$SKIP node hold.mjs $name "$path" $users; sleep 5
a=$(used); echo "after    usedKB=$a $(uis)"
$J GC.class_histogram | cat > hist-full-$name.txt
echo "delta KB=$((a-b))"
