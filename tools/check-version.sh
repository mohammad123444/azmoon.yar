#!/bin/bash
# وارسی می‌کند شمارهٔ نسخه در build.gradle.kts، README.md و آخرین CHANGES-vN.md یکی باشد.
cd "$(dirname "$0")/.." || exit 1
gradle_v=$(grep -oP 'versionName = "\K[0-9]+' app/build.gradle.kts)
changes_v=$(ls CHANGES-v*.md | grep -oP '[0-9]+' | sort -n | tail -1)
readme_v=$(grep -oP 'CHANGES-v\K[0-9]+' README.md | head -1)
echo "build.gradle.kts=$gradle_v  CHANGES=$changes_v  README=$readme_v"
if [ "$gradle_v" = "$changes_v" ] && [ "$changes_v" = "$readme_v" ]; then echo OK; else echo "MISMATCH"; exit 1; fi
