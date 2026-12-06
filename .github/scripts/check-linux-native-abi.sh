#!/usr/bin/env bash
# Fails when a Linux native library needs a newer glibc or libstdc++ than the
# oldest supported distributions provide: Ubuntu 22.04 ships glibc 2.35 and
# GCC 12's libstdc++ (GLIBCXX_3.4.30); Debian 12 ships glibc 2.36 and the same
# libstdc++. readelf reads any ELF architecture, so one runner checks both.
#
# Usage: check-linux-native-abi.sh <libmmkvc.so>...
set -euo pipefail

readonly max_glibc=2.35
readonly max_glibcxx=3.4.30

if [[ $# -eq 0 ]]; then
  echo "usage: $0 <shared-library>..." >&2
  exit 2
fi

highest_version() {
  local name=$1 versions=$2
  grep -oE "\b${name}_[0-9]+(\.[0-9]+)*\b" <<<"$versions" |
    sed "s/^${name}_//" | sort -uV | tail -n 1 || true
}

newer_than() {
  local required=$1 limit=$2
  [[ -n $required && $required != "$limit" &&
    $(printf '%s\n%s\n' "$required" "$limit" | sort -V | tail -n 1) == "$required" ]]
}

status=0
for library in "$@"; do
  machine=$(readelf -h "$library" | sed -n 's/^ *Machine: *//p')
  versions=$(readelf -W -V "$library")
  glibc=$(highest_version GLIBC "$versions")
  glibcxx=$(highest_version GLIBCXX "$versions")
  echo "$library ($machine): GLIBC ${glibc:-none} (max $max_glibc), GLIBCXX ${glibcxx:-none} (max $max_glibcxx)"

  if newer_than "$glibc" "$max_glibc"; then
    echo "::error file=$library::requires GLIBC_$glibc, newer than GLIBC_$max_glibc" >&2
    status=1
  fi
  if newer_than "$glibcxx" "$max_glibcxx"; then
    echo "::error file=$library::requires GLIBCXX_$glibcxx, newer than GLIBCXX_$max_glibcxx" >&2
    status=1
  fi
done
exit "$status"
