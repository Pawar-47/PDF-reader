#!/usr/bin/env bash
set -u

status=0
gradle :app:connectedDebugAndroidTest --stacktrace > instrumented.log 2>&1 || status=$?
grep -E "FAILED|tests completed|There were failing tests" instrumented.log | head -40 || true
grep -E "^e: " instrumented.log | head -40 || true

mkdir -p docs/screenshots
adb pull /sdcard/Download/lucid-docs-screenshots/. docs/screenshots/ || true
ls -la docs/screenshots || true

if [ "$status" -eq 0 ] && grep -q "There were failing tests\\|There were failing tests.\\|BUILD FAILED" instrumented.log; then
  status=1
fi
exit "$status"
