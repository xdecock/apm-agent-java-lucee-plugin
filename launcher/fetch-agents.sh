#!/usr/bin/env bash
# Downloads the upstream agent (Maven Central) and the plugin/extension of this project (GitHub release) of the
# versions pinned in versions.properties, checks their SHA-256 and lays them out for docker-compose.yml:
#
#   agents/elastic/elastic-apm-agent.jar        agents/elastic/plugins/lucee-apm-elastic-plugin.jar
#   agents/otel/opentelemetry-javaagent.jar     agents/otel/extensions/lucee-apm-otel-extension.jar
#
# Usage: ./fetch-agents.sh [elastic|otel|all]   (default: all)
# A file whose hash does not match is deleted and the script fails.
set -euo pipefail
cd "$(dirname "$0")"

prop() { grep -E "^$1=" versions.properties | head -1 | cut -d= -f2-; }

fetch() { # url sha256 destination
  local url=$1 sha=$2 dest=$3
  if [ -f "$dest" ] && echo "$sha  $dest" | sha256sum -c --status -; then echo "ok (cached) $dest"; return; fi
  mkdir -p "$(dirname "$dest")"
  curl -fsSL --retry 3 -o "$dest.part" "$url"
  if ! echo "$sha  $dest.part" | sha256sum -c --status -; then
    echo "SHA-256 mismatch for $url" >&2; rm -f "$dest.part"; exit 1
  fi
  mv "$dest.part" "$dest"; echo "ok $dest"
}

pv=$(prop plugin.version); repo=$(prop plugin.repo)
rel="https://github.com/$repo/releases/download/v$pv"
maven=https://repo1.maven.org/maven2

elastic() {
  local v; v=$(prop elastic.agent.version)
  fetch "$maven/co/elastic/apm/elastic-apm-agent/$v/elastic-apm-agent-$v.jar" "$(prop elastic.agent.sha256)" agents/elastic/elastic-apm-agent.jar
  fetch "$rel/lucee-apm-elastic-$pv-plugin.jar" "$(prop elastic.plugin.sha256)" agents/elastic/plugins/lucee-apm-elastic-plugin.jar
}
otel() {
  local v; v=$(prop otel.agent.version)
  fetch "$maven/io/opentelemetry/javaagent/opentelemetry-javaagent/$v/opentelemetry-javaagent-$v.jar" "$(prop otel.agent.sha256)" agents/otel/opentelemetry-javaagent.jar
  fetch "$rel/lucee-apm-otel-$pv-extension.jar" "$(prop otel.extension.sha256)" agents/otel/extensions/lucee-apm-otel-extension.jar
}

case "${1:-all}" in
  elastic) elastic ;;
  otel) otel ;;
  all) elastic; otel ;;
  *) echo "usage: $0 [elastic|otel|all]" >&2; exit 2 ;;
esac
