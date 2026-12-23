#!/usr/bin/env bash
# 编译 JNI 转发层 libldqstatshim.so（仅为绕开 libfreerdp-android.so 的符号名拼写错误）
# 用法： bash tools/native/build_stats_shim.sh
set -euo pipefail

SDK="${ANDROID_HOME:-D:/android-build/sdk}"
NDK_VER="${LDQ_NDK:-27.0.12077973}"
API_LEVEL="${LDQ_API_LEVEL:-26}"          # 与 app/l minSdk 26 对齐
ABI_DIR="arm64-v8a"

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
BIN="$SDK/ndk/$NDK_VER/toolchains/llvm/prebuilt/windows-x86_64/bin"
CC="$BIN/aarch64-linux-android${API_LEVEL}-clang"

OUT="$ROOT/app/src/main/jniLibs/$ABI_DIR/libldqstatshim.so"

echo "NDK  : $BIN"
echo "CC   : $CC"
echo "OUT  : $OUT"

"$CC" -shared -fPIC -O2 -Wall -Wextra \
    -o "$OUT" \
    "$ROOT/tools/native/stats_shim.c" \
    -ldl -llog \
    -Wl,--build-id=none

echo "编译完成：$(ls -l "$OUT" | awk '{print $5" bytes"}')"
