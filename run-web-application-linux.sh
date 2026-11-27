#!/usr/bin/env sh
# Account Rebalancer website: builds the app and serves it at http://localhost:8080
set -e
cd "$(dirname "$0")"
echo "Building the application..."
sh ./mvnw -q -B package -DskipTests
java -cp target/rebalancer.jar com.assessment.rebalancer.web.WebServer 8080
