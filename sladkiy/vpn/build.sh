#!/usr/bin/env bash
# Собирает libsgvpn.so (VPN SladkiyGram) из исходников. Версии и контрольные суммы закреплены в go.mod и go.sum.
#   ANDROID_HOME=... bash sladkiy/vpn/build.sh
set -euo pipefail
cd "$(dirname "$0")"
NDK="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/27.2.12479018}"
[ -d "$ANDROID_HOME/ndk/27.2.12479018" ] && NDK="$ANDROID_HOME/ndk/27.2.12479018"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
OUT="../../TMessagesProj_AppStandalone/src/main/jniLibs/arm64-v8a"
mkdir -p "$OUT"
export GOOS=android GOARCH=arm64 CGO_ENABLED=1 GOFLAGS=-mod=readonly GOTOOLCHAIN=auto CC="$BIN/aarch64-linux-android24-clang"
go build -trimpath -buildvcs=false -buildmode=c-shared \
  -ldflags="-s -w -buildid= -extldflags=-Wl,-soname,libsgvpn.so,-z,max-page-size=16384" -o "$OUT/libsgvpn.so" .
rm -f "$OUT/libsgvpn.h"
ls -l "$OUT/libsgvpn.so"
