
. .env
docker run --rm \
  -v "$(pwd):/workspace" \
  -u "$(id -u):$(id -g)" \
  -e KEYSTORE_PASSWORD="${KEYSTORE_PASSWORD}" \
  -e KEY_PASSWORD="${KEY_PASSWORD}" \
  alpine-android-builder
