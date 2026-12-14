#!/bin/bash
# ./mvnw, run again when the downloads were refused: Maven Central answers 429 to the runners of GitHub
# now and then, and the retry of the resolver is not always enough. A failure of the build or of a test is not retried.
set -u
log=$(mktemp)
for attempt in 1 2 3 4; do
  ./mvnw "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  if [ "$status" -eq 0 ]; then
    exit 0
  fi
  if ! grep -qE "status code: (429|50[0-9])|Could not transfer artifact|Connection (reset|timed out)" "$log"; then
    exit "$status"
  fi
  echo "::warning::the downloads failed (attempt $attempt), trying again"
  sleep $((attempt * 30))
done
exit "$status"
