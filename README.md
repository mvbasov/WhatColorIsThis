# What color is this? (`net.basov.whatcoloristhis`)

A modern, zero-dependency Android inspired by the project [tvbarthel/CameraColorPicker](https://github.com/tvbarthel/CameraColorPicker).

## Why This Fork Exists

The original **CameraColorPicker** is a genuinely useful, lightweight utility for sampling real-world colors with a phone camera. However, the upstream repository has not been updated in roughly 10 years—relying on the deprecated Camera1 API, legacy support libraries, and obsolete build tooling. Because of this lack of maintenance and incompatibility with modern Android SDK requirements, it was removed from F-Droid.

This prpject rewrites the app from the ground up for modern Android (**API 24–35**, Camera2 API, zero third-party/AndroidX dependencies) so it continues to work cleanly on current devices.

> **Note on distribution:** This fork is not intended to be published on F-Droid at this time. Signed release APKs are built automatically via GitHub Actions and attached to tagged [GitHub Releases](../../releases).

## Features

- **Zero external dependencies:** Pure Android Framework (`Activity`, `Camera2`, `TextureView`, `org.json`, XML VectorDrawables).
- **One-handed thumb-arc UI:** Capture, History, and Flash controls arranged in a customizable arc, with a Config button in the opposite corner.
- **Configurable sampling:** Choose between single-pixel point sampling or an adjustable center rectangle average (`5x5` to `41x41` px).
- **Color history & editor:**
  - Tap any saved color to copy HEX/RGB to the clipboard.
  - Long-press to **Edit (HSL / RGB)** with synchronized sliders, **Rename** (defaults to capture timestamp), or **Delete**.
  - **Save** changes in place or **Save as New** with a different name.
  - **Export / Import JSON** directly via the clipboard.
- **Configurable ergonomics:** Left-handed / right-handed mirroring and adjustable arc radius.

## Building Locally (Docker / Alpine)

The project includes an Alpine-based headless Android SDK `Dockerfile` :

```bash
# 1. Build the Alpine Android SDK builder image
docker build -t alpine-android-builder .

# 2. Build the signed release APK using your current UID/GID
docker run --rm \
  -u "$(id -u):$(id -g)" \
  -v "$(pwd):/workspace" \
  alpine-android-builder
```

The signed APK is output to:
`app/build/outputs/apk/release/WhatColorIsThis-v<version>-release.apk`

## Automated GitHub Releases

Pushing any tag matching `v*` (for example `git tag v2.8.0 && git push origin v2.8.0`) triggers `.github/workflows/release.yml`, which builds the signed release APK inside the Alpine Docker image and publishes it as a GitHub Release asset.

Configure the following **Repository Secrets** (matching the signing setup used in `mvbasov/Retrace`):

| Secret | Description |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded contents of `release.keystore` (`base64 -w 0 release.keystore`) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |
