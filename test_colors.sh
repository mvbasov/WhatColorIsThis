#!/bin/sh
set -eu
CDPATH='' cd "$(dirname "$0")"
. ./tests/common.sh
prepare_tests "$@"
check_dirs tests/stubs/android/media tests/stubs/android/util

java -m "$compiler" -d "$out" \
  app/src/main/java/net/basov/whatcoloristhis/ColorUtils.java \
  app/src/main/java/net/basov/whatcoloristhis/ColorSampler.java \
  app/src/main/java/net/basov/whatcoloristhis/WhiteBalance.java tests/WhiteBalanceTest.java \
  tests/stubs/android/graphics/Matrix.java tests/stubs/android/graphics/Color.java tests/stubs/android/media/Image.java \
  app/src/main/java/net/basov/whatcoloristhis/CameraSizes.java tests/stubs/android/util/Size.java \
  tests/ColorUtilsTest.java tests/ColorSamplerTest.java tests/CameraSizesTest.java
java -cp "$out" net.basov.whatcoloristhis.ColorUtilsTest
java -cp "$out" net.basov.whatcoloristhis.ColorSamplerTest
java -cp "$out" net.basov.whatcoloristhis.CameraSizesTest
java -cp "$out" net.basov.whatcoloristhis.WhiteBalanceTest
