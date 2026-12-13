#!/bin/sh
set -eu
cd "$(dirname "$0")"

if [ "${1:-}" != "--local" ]; then
  exec docker run --rm --network=none --pull=never \
    -u "$(id -u):$(id -g)" -v "$(pwd):/workspace:ro" \
    alpine-android-builder sh ./test_history.sh --local
fi

jar=${ANDROID_JSON_JAR:-/opt/android-json.jar}
if [ ! -r "$jar" ]; then
  echo "Missing $jar. Rebuild with ./make_builder.sh or set ANDROID_JSON_JAR." >&2
  exit 1
fi
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp "$jar" -d "$out" \
  tests/stubs/android/content/SharedPreferences.java \
  tests/stubs/android/graphics/Color.java \
  app/src/main/java/net/basov/whatcoloristhis/ColorUtils.java \
  app/src/main/java/net/basov/whatcoloristhis/ColorHistory.java \
  app/src/main/java/net/basov/whatcoloristhis/AppSettings.java \
  tests/ColorHistoryTest.java tests/AppSettingsTest.java
java -cp "$out:$jar" net.basov.whatcoloristhis.ColorHistoryTest
java -cp "$out:$jar" net.basov.whatcoloristhis.AppSettingsTest
