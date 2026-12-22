#!/bin/sh
set -eu
CDPATH='' cd "$(dirname "$0")"
. ./tests/common.sh
prepare_tests "$@"
check_dirs tests/stubs/android/content

jar=${ANDROID_JSON_JAR:-}
if [ -z "$jar" ]; then
  jar=/opt/android-json.jar
  if [ -n "${HOME:-}" ] && [ -f "$HOME/.local/share/WhatColorIsThis/android-json.jar" ]; then
    jar=$HOME/.local/share/WhatColorIsThis/android-json.jar
  fi
fi
[ -f "$jar" ] && [ -r "$jar" ] && [ -s "$jar" ] ||
  fail "Cannot read Android JSON at $jar. Set ANDROID_JSON_JAR or put android-json.jar in ~/.local/share/WhatColorIsThis/."
java -m jdk.jartool/sun.tools.jar.Main tf "$jar" | grep -Fxq 'org/json/JSONObject.class' ||
  fail "Invalid Android JSON package: $jar. Set ANDROID_JSON_JAR to the JAR specified in Dockerfile."

for diagnostic in false true; do
echo "Testing DIAGNOSTIC=$diagnostic"
echo "package net.basov.whatcoloristhis; final class BuildConfig { static final boolean DIAGNOSTIC = $diagnostic; }" > "$out/BuildConfig.java"
java -m "$compiler" "$out/BuildConfig.java" -encoding UTF-8 -cp "$jar" -d "$out" \
  tests/stubs/android/content/SharedPreferences.java \
  tests/stubs/android/graphics/Color.java \
  app/src/main/java/net/basov/whatcoloristhis/ColorUtils.java \
  app/src/main/java/net/basov/whatcoloristhis/ColorHistory.java \
  app/src/main/java/net/basov/whatcoloristhis/Illuminant.java tests/IlluminantTest.java \
  app/src/main/java/net/basov/whatcoloristhis/CctProfile.java tests/CctProfileTest.java \
  app/src/main/java/net/basov/whatcoloristhis/AppSettings.java \
  tests/ColorHistoryTest.java tests/AppSettingsTest.java tests/MeasurementTest.java
java -cp "$out:$jar" net.basov.whatcoloristhis.ColorHistoryTest
java -cp "$out:$jar" net.basov.whatcoloristhis.AppSettingsTest
java -cp "$out:$jar" net.basov.whatcoloristhis.MeasurementTest
java -cp "$out:$jar" net.basov.whatcoloristhis.CctProfileTest
done
java -cp "$out:$jar" net.basov.whatcoloristhis.IlluminantTest
