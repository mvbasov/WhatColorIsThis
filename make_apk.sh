#!/usr/bin/env bash
set -e

options=()
for arg in "$@"; do
  case "$arg" in
    --offline) options+=(--network=none --pull=never -e BUILD_OFFLINE=1) ;;
    --diagnostic) options+=(-e WCIT_DIAGNOSTIC=1) ;;
    --info) options+=(-e BUILD_INFO=1) ;;
    *) echo "Usage: $0 [--offline] [--info] [--diagnostic]" >&2; exit 2 ;;
  esac
done

source ./.env
: "${KEYSTORE_PASSWORD:?Set KEYSTORE_PASSWORD in .env}"
: "${KEY_PASSWORD:?Set KEY_PASSWORD in .env}"
export KEYSTORE_PASSWORD KEY_PASSWORD
export KEY_ALIAS="${KEY_ALIAS:-release_key}"

cache="${XDG_CACHE_HOME:-$HOME/.cache}/WhatColorIsThis"
mkdir -p "$cache/gradle" "$cache/android"

exec docker run --rm "${options[@]}" \
  -v "$(pwd):/workspace" \
  -v "$cache/gradle:/tmp/.gradle" \
  -v "$cache/android:/tmp/.android" \
  -u "$(id -u):$(id -g)" \
  -e KEYSTORE_PASSWORD -e KEY_PASSWORD -e KEY_ALIAS \
  alpine-android-builder
