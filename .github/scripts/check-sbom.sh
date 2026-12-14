#!/usr/bin/env bash
# Checks the software bill of materials of each final jar given as an argument: the file next to it
# (<jar without .jar>.cdx.json) exists, is a CycloneDX document, and lists exactly the artifacts that the shade
# plugin put in the jar (the META-INF/maven/<group>/<artifact>/pom.properties it keeps for each) plus the module itself.
#
#   .github/scripts/check-sbom.sh elastic/target/*-plugin.jar otel/target/*-extension.jar
set -euo pipefail

[ "$#" -gt 0 ] || { echo "usage: $0 <jar>..." >&2; exit 2; }

status=0
for jar in "$@"; do
  sbom="${jar%.jar}.cdx.json"
  if [ ! -f "$jar" ]; then echo "::error::$jar does not exist"; status=1; continue; fi
  if [ ! -f "$sbom" ]; then echo "::error::no SBOM for $jar (expected $sbom)"; status=1; continue; fi
  # a document that is not JSON, or has no main component, is reported for this jar and the next one is still checked
  if ! jq -e '.bomFormat == "CycloneDX" and (.metadata.component.group | type == "string") and (.metadata.component.name | type == "string")' \
      "$sbom" > /dev/null 2>&1; then
    echo "::error::$sbom is not a CycloneDX document with a main component (group and name)"; status=1; continue
  fi

  # unzip fails on a jar that cannot be read and finds nothing in one without the shaded artifacts
  in_jar=$(unzip -Z1 "$jar" 'META-INF/maven/*/*/pom.properties' 2> /dev/null \
    | sed -E 's#META-INF/maven/([^/]+)/([^/]+)/pom.properties#\1:\2#' | sort -u) || true
  if [ -z "$in_jar" ]; then
    echo "::error::$jar cannot be read, or has no META-INF/maven/*/*/pom.properties"; status=1; continue
  fi
  in_sbom=$( { jq -r '.metadata.component | "\(.group):\(.name)"' "$sbom"; jq -r '.components[]? | "\(.group):\(.name)"' "$sbom"; } | sort -u) || true

  if [ "$in_jar" != "$in_sbom" ]; then
    echo "::error::the SBOM of $(basename "$jar") does not match what is in the jar"
    diff <(echo "$in_jar") <(echo "$in_sbom") | sed 's/^/    /' || true
    echo "    (< in the jar, > in the SBOM)"
    status=1
  else
    echo "ok: $(basename "$sbom") lists the $(echo "$in_jar" | wc -l) artifacts of $(basename "$jar")"
  fi
done
exit $status
