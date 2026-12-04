#!/usr/bin/env bash
# Starts all services in the background on Linux/macOS. Logs go to logs/<service>.log,
# PIDs to logs/<service>.pid. Stop everything with ./stop-all.sh
# MySQL credentials default to root/root. Override them like this:
#   DB_USERNAME=myuser DB_PASSWORD=mypass ./run-all.sh
set -euo pipefail
cd "$(dirname "$0")"

SERVICES="eureka-server api-gateway auth-service card-validation-service fraud-service authorization-service notification-service"

missing=0
for s in $SERVICES; do
    [ -f "$s/target/$s.jar" ] || missing=1
done

if [ "$missing" = "1" ]; then
    echo "[run-all] One or more jars are missing - building the project..."
    if command -v mvn >/dev/null 2>&1; then
        mvn -B -DskipTests clean package
    else
        ./mvnw -B -DskipTests clean package
    fi || { echo "[run-all] Build failed. Fix the errors above and run again."; exit 1; }
fi

mkdir -p logs

start() {  # start <service> <port>
    local s=$1 port=$2
    if [ -f "logs/$s.pid" ] && kill -0 "$(cat "logs/$s.pid")" 2>/dev/null; then
        echo "[run-all] $s is already running (pid $(cat "logs/$s.pid")), skipping."
        return
    fi
    if (exec 3<>"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then
        echo "[run-all] WARNING: port $port is already in use - $s will probably fail to start."
    fi
    nohup java -jar "$s/target/$s.jar" > "logs/$s.log" 2>&1 &
    echo $! > "logs/$s.pid"
    echo "[run-all] Started $s on port $port (pid $!, log logs/$s.log)"
}

start eureka-server 8761

echo "[run-all] Waiting 20 seconds for Eureka to come up..."
sleep 20

start auth-service 8081
start card-validation-service 8082
start fraud-service 8083
start authorization-service 8084
start notification-service 8085
start api-gateway 8080

echo
echo "[run-all] All services are starting in the background."
echo "[run-all] Eureka dashboard : http://localhost:8761"
echo "[run-all] API gateway      : http://localhost:8080"
echo "[run-all] Logs             : tail -f logs/<service>.log"
echo "[run-all] Give them about 30-40 seconds to register with Eureka before sending requests."
