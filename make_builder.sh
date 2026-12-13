#!/usr/bin/env sh
exec docker build -t alpine-android-builder - < Dockerfile
