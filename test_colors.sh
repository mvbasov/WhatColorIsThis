#!/bin/sh
set -eu
cd "$(dirname "$0")"

if [ "${1:-}" != "--local" ]; then
  exec docker run --rm --network=none --pull=never \
    -u "$(id -u):$(id -g)" -v "$(pwd):/workspace:ro" \
    alpine-android-builder sh ./test_colors.sh --local
fi

out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out" \
  app/src/main/java/net/basov/whatcoloristhis/ColorUtils.java \
  app/src/main/java/net/basov/whatcoloristhis/ColorSampler.java \
  tests/stubs/android/graphics/Matrix.java tests/stubs/android/graphics/Color.java tests/stubs/android/media/Image.java \
  app/src/main/java/net/basov/whatcoloristhis/CameraSizes.java tests/stubs/android/util/Size.java \
  tests/ColorUtilsTest.java tests/ColorSamplerTest.java tests/CameraSizesTest.java
java -cp "$out" net.basov.whatcoloristhis.ColorUtilsTest
java -cp "$out" net.basov.whatcoloristhis.ColorSamplerTest
java -cp "$out" net.basov.whatcoloristhis.CameraSizesTest
