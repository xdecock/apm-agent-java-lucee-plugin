#!/usr/bin/env bash
# Stages the module in target/commandbox-lucee-apm: the module and the versions.properties of the launcher (one source for both).
set -euo pipefail
cd "$(dirname "$0")"
rm -rf target && mkdir -p target/commandbox-lucee-apm
cp -r box.json README.md ModuleConfig.cfc interceptors target/commandbox-lucee-apm/
cp ../versions.properties target/commandbox-lucee-apm/versions.properties
echo "target/commandbox-lucee-apm"
