#!/bin/sh
set -eu

if [ "$#" -ne 1 ]; then
  echo "usage: review-lite.sh <path>" >&2
  exit 2
fi

target="$1"
if [ ! -e "$target" ]; then
  echo "error: path does not exist: $target" >&2
  exit 2
fi

script_dir=$(dirname "$0")
awk_file="$script_dir/review-lite.awk"
status=0

if [ -f "$target" ]; then
  awk -f "$awk_file" "$target" || status=$?
  exit "$status"
fi

files=$(find "$target" -type f \( -name "pom.xml" -o -name "build.gradle" -o -name "build.gradle.kts" \) | sort)
if [ -z "$files" ]; then
  exit 0
fi

for file in $files; do
  if ! awk -f "$awk_file" "$file"; then
    status=1
  fi
done

exit "$status"
