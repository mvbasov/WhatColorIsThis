# Shared by test_colors.sh and test_history.sh from the project root.
fail() {
  echo "$0: $*" >&2
  exit 1
}

prepare_tests() {
  if [ "$#" -eq 0 ]; then
    command -v docker >/dev/null || fail "Install Docker or run $0 --local."
    docker info >/dev/null || fail "Check that Docker is running and you have access to it."
    docker image inspect alpine-android-builder >/dev/null 2>&1 ||
      fail "Missing alpine-android-builder. Run ./make_builder.sh."
    exec docker run --rm --network=none --pull=never \
      -u "$(id -u):$(id -g)" -v "$PWD:/workspace:ro" \
      alpine-android-builder sh "./${0##*/}" --local
  fi
  [ "$#" -eq 1 ] && [ "$1" = --local ] || fail "Usage: $0 [--local]"

  command -v java >/dev/null || fail "Install JDK 17 or newer (openjdk-17-jdk on Debian/Ubuntu) and add its bin directory to PATH."
  compiler=jdk.compiler/com.sun.tools.javac.Main
  version=$(java -m "$compiler" -version) ||
    fail "The selected java cannot run the compiler. Select a full JDK 17 or newer in PATH."
  major=${version#javac }
  major=${major%%[!0-9]*}
  [ "${major:-0}" -ge 17 ] ||
    fail "Found $version. Select JDK 17 or newer in PATH (check java -version)."

  out=$(mktemp -d) || fail "Cannot create a test directory. Check TMPDIR (${TMPDIR:-/tmp}) and its permissions."
  trap 'rm -rf "$out"' EXIT
}

check_dirs() {
  for dir in app/src/main/java/net/basov/whatcoloristhis tests/stubs/android/graphics "$@"; do
    [ -d "$dir" ] && [ -r "$dir" ] && [ -x "$dir" ] ||
      fail "Missing or inaccessible directory: $dir"
  done
}
