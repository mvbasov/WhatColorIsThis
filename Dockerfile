FROM alpine:3.21

ENV ANDROID_HOME=/opt/android-sdk
ENV CMDLINE_TOOLS_REV=13114758
ENV GRADLE_VERSION=8.10.2
ENV HOME=/tmp
ENV ANDROID_USER_HOME=/tmp/.android
ENV GRADLE_USER_HOME=/tmp/.gradle
ENV PATH=${PATH}:${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/build-tools/35.0.0:/opt/gradle/gradle-${GRADLE_VERSION}/bin

# Default signing config (override via docker run -e ...)
ENV KEYSTORE_FILE=/workspace/release.keystore
ENV KEYSTORE_PASSWORD=changeit
ENV KEY_ALIAS=release_key
ENV KEY_PASSWORD=changeit

# Install JDK 17, glibc compatibility for aapt2, and utilities
RUN apk add --no-cache \
    openjdk17-jdk \
    gcompat \
    libstdc++ \
    bash \
    curl \
    unzip

# Install Android Command-Line Tools
RUN mkdir -p ${ANDROID_HOME}/cmdline-tools && \
    curl -fsSL "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_REV}_latest.zip" -o /tmp/cmdline-tools.zip && \
    unzip -q /tmp/cmdline-tools.zip -d ${ANDROID_HOME}/cmdline-tools && \
    mv ${ANDROID_HOME}/cmdline-tools/cmdline-tools ${ANDROID_HOME}/cmdline-tools/latest && \
    rm /tmp/cmdline-tools.zip

# Accept licenses and install SDK 35 + Build Tools 35.0.0
RUN yes | sdkmanager --licenses > /dev/null && \
    sdkmanager --install "platform-tools" "platforms;android-35" "build-tools;35.0.0" && \
    chmod -R a+rX ${ANDROID_HOME}

# Install Gradle
RUN mkdir -p /opt/gradle && \
    curl -fsSL "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip" -o /tmp/gradle.zip && \
    unzip -q /tmp/gradle.zip -d /opt/gradle && \
    rm /tmp/gradle.zip && \
    chmod -R a+rX /opt/gradle

# Android JSON for desktop history tests only.
RUN curl -fsSL "https://repo.maven.apache.org/maven2/com/vaadin/external/google/android-json/0.0.20131108.vaadin1/android-json-0.0.20131108.vaadin1.jar" -o /opt/android-json.jar && \
    echo "dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79  /opt/android-json.jar" | sha256sum -c -

WORKDIR /workspace

CMD ["/bin/bash", "-c", "\
  if [ ! -f \"$KEYSTORE_FILE\" ]; then \
    echo 'Generating new release keystore...'; \
    keytool -genkeypair -v \
      -keystore \"$KEYSTORE_FILE\" \
      -storepass \"$KEYSTORE_PASSWORD\" \
      -alias \"$KEY_ALIAS\" \
      -keypass \"$KEY_PASSWORD\" \
      -keyalg RSA -keysize 2048 -validity 18250 \
      -dname 'CN=WhatColorIsThis, OU=Dev, O=Local, L=City, S=State, C=UN'; \
  fi && \
  exec gradle assembleRelease --no-daemon -Pandroid.builder.sdkDownload=false \
    ${BUILD_OFFLINE:+--offline} ${BUILD_INFO:+--info}"]
