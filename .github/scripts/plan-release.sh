#!/usr/bin/env bash
# Works out what a release run builds and publishes.
#
# Tag pushes (v1.2.3) build every platform, include the RPM, publish a release, and
# mark it prerelease when the version has a suffix such as -beta1.
#
# Manual runs use the inputs passed in the environment. Publishing is off by default,
# so a manual run only produces artifacts.
#
# Writes outputs to $GITHUB_OUTPUT when set, otherwise prints them.
set -euo pipefail

EVENT="${EVENT_NAME:-}"
REF="${REF_NAME:-}"
IN_VERSION="${IN_VERSION:-}"
IN_PLATFORMS="${IN_PLATFORMS:-}"
IN_RPM="${IN_RPM:-}"
IN_PRERELEASE="${IN_PRERELEASE:-}"
IN_DRAFT="${IN_DRAFT:-}"
IN_PUBLISH="${IN_PUBLISH:-}"
DEFAULT_VERSION="${DEFAULT_VERSION:-}"

fail() { echo "plan-release: $*" >&2; exit 1; }

SEMVER='^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.]+)?$'

if [ "$EVENT" = "push" ]; then
  case "$REF" in
    v*) VERSION="${REF#v}" ;;
    *) fail "tag '$REF' does not start with v" ;;
  esac
  PLATFORMS="all"; BUILD_RPM="true"; PRERELEASE="auto"; DRAFT="false"; PUBLISH="true"
else
  VERSION="${IN_VERSION:-$DEFAULT_VERSION}"
  PLATFORMS="${IN_PLATFORMS:-all}"
  BUILD_RPM="${IN_RPM:-true}"
  PRERELEASE="${IN_PRERELEASE:-auto}"
  DRAFT="${IN_DRAFT:-false}"
  PUBLISH="${IN_PUBLISH:-false}"
fi

[[ "$VERSION" =~ $SEMVER ]] || fail "version '$VERSION' is not x.y.z or x.y.z-suffix"

case "$PRERELEASE" in
  auto) case "$VERSION" in *-*) PRERELEASE="true" ;; *) PRERELEASE="false" ;; esac ;;
  true|false) ;;
  *) fail "prerelease must be auto, true or false" ;;
esac
for flag in "BUILD_RPM:$BUILD_RPM" "DRAFT:$DRAFT" "PUBLISH:$PUBLISH"; do
  case "${flag#*:}" in true|false) ;; *) fail "${flag%%:*} must be true or false" ;; esac
done

# Numeric core for installers. RPM and jpackage reject suffixes, so the full version
# only appears in file names and the release tag.
CORE="${VERSION%%-*}"
MAC_CORE="$CORE"
# jpackage refuses a zero major version on macOS.
if [ "${CORE%%.*}" = "0" ]; then MAC_CORE="1.${CORE#0.}"; fi

# Platform selection. Each platform maps to a runner, a label and an icon.
declare -A RUNNER=( [linux]=ubuntu-latest [windows]=windows-latest [macos]=macos-latest )
declare -A ICON=( [linux]=packaging/icons/xmousebutton.png [windows]=packaging/icons/xmousebutton.ico [macos]=packaging/icons/xmousebutton.icns )
if [ "$PLATFORMS" = "all" ] || [ -z "$PLATFORMS" ]; then
  SELECTED="linux windows macos"
else
  SELECTED=""
  for p in $(echo "$PLATFORMS" | tr ',' ' '); do
    [[ -n "${RUNNER[$p]:-}" ]] || fail "unknown platform '$p' (use all, or linux, windows, macos)"
    SELECTED="$SELECTED $p"
  done
fi

MATRIX='{"include":[]}'
for p in $SELECTED; do
  pkg="$CORE"; [ "$p" = "macos" ] && pkg="$MAC_CORE"
  MATRIX=$(jq -c --arg os "${RUNNER[$p]}" --arg label "$p" --arg icon "${ICON[$p]}" --arg pkg "$pkg" \
    '.include += [{os:$os,label:$label,icon:$icon,pkg:$pkg}]' <<<"$MATRIX")
done

emit() { if [ -n "${GITHUB_OUTPUT:-}" ]; then echo "$1=$2" >> "$GITHUB_OUTPUT"; else echo "$1=$2"; fi; }
emit version "$VERSION"
emit core "$CORE"
emit prerelease "$PRERELEASE"
emit draft "$DRAFT"
emit publish "$PUBLISH"
emit build_rpm "$BUILD_RPM"
emit matrix "$MATRIX"
