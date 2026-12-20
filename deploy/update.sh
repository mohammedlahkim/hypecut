#!/bin/sh
# Takes the latest version from GitHub and restarts HYPECLUTCH with it. The data stays.
set -eu
cd "$(dirname "$0")"
./backup.sh
git pull --ff-only
docker compose up -d --build
docker image prune -f
