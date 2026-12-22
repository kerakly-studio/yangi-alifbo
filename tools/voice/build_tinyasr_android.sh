#!/usr/bin/env bash
# Builds libyangivoice.so (JNI bridge + statically linked tinyasr) for the voice typing feature.
#
#   tools/voice/build_tinyasr_android.sh /path/to/tinyasr [abi ...]
#
# Default ABIs: arm64-v8a (phones), armeabi-v7a (older 32-bit phones) and x86_64 (x86 emulators). Needs: rustup with
# the aarch64-linux-android / armv7-linux-androideabi / x86_64-linux-android targets, cargo-ndk, the Android NDK
# and CMake. tinyasr is GPL-3.0-or-later (the app is open source for that reason); the output is git-ignored.
#
# Steps per ABI:
#   1. cargo ndk ... build --release --features c-api   -> libtinyasr.a (staticlib)
#   2. cmake (NDK toolchain) links android/app/src/main/cpp/yangivoice.cpp + libtinyasr.a
#      into libyangivoice.so (16 KB page aligned, stripped)
#   3. the .so is copied to android/app/src/main/jniLibs/<abi>/ (every build type packs it).
set -euo pipefail

if [ $# -lt 1 ]; then echo "usage: $0 /path/to/tinyasr [abi ...]" >&2; exit 2; fi
TINYASR="$(cd "$1" && pwd)"; shift
ABIS=("$@"); [ ${#ABIS[@]} -eq 0 ] && ABIS=(arm64-v8a armeabi-v7a x86_64)

# The library and the model must come from this exact tinyasr commit (GPL source: the fork
# https://github.com/kerakly-studio/tinyasr, tag yangi-alifbo-voice-v1). Keep it in step with
# VoiceModelConfig.TINYASR_COMMIT.
TINYASR_COMMIT=27a9038d667b49350b529dfcadb45c210f98be75
if [ "$(git -C "$TINYASR" rev-parse HEAD)" != "$TINYASR_COMMIT" ]; then
  if [ -n "$(git -C "$TINYASR" status --porcelain --untracked-files=no)" ]; then
    echo "tinyasr has local changes and is not at $TINYASR_COMMIT: commit or stash them first" >&2; exit 1
  fi
  git -C "$TINYASR" cat-file -e "$TINYASR_COMMIT^{commit}" 2>/dev/null || git -C "$TINYASR" fetch origin "$TINYASR_COMMIT"
  git -C "$TINYASR" checkout --detach "$TINYASR_COMMIT"
fi
echo "tinyasr at $(git -C "$TINYASR" rev-parse HEAD)"

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/android/app/src/main/cpp"
OUT="$ROOT/android/app/src/main/jniLibs"
BUILD="$ROOT/android/app/build/voice-native"

export PATH="/opt/homebrew/opt/rustup/bin:$HOME/.cargo/bin:$PATH"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
if [ -z "${ANDROID_NDK_HOME:-}" ]; then
  ANDROID_NDK_HOME="$(ls -d "$SDK"/ndk/*/ | sort -V | tail -1)"; ANDROID_NDK_HOME="${ANDROID_NDK_HOME%/}"
fi
export ANDROID_NDK_HOME
CMAKE="$(ls -d "$SDK"/cmake/*/bin/cmake | sort -V | tail -1)"
NINJA="$(dirname "$CMAKE")/ninja"
PLATFORM=24   # = app minSdk
echo "NDK: $ANDROID_NDK_HOME"; echo "cmake: $CMAKE"

triple() { case "$1" in arm64-v8a) echo aarch64-linux-android;; armeabi-v7a) echo armv7-linux-androideabi;; x86_64) echo x86_64-linux-android;; *) echo "bad abi $1" >&2; exit 2;; esac; }

# tinyasr's kernels use NEON assembly, which the plain armv7 target does not enable (every armeabi-v7a phone
# of Android 5+ has NEON).
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_RUSTFLAGS="-C target-feature=+neon"

# 1. the Rust static library, both ABIs in one cargo-ndk call
TARGETS=(); for a in "${ABIS[@]}"; do TARGETS+=(-t "$a"); done
(cd "$TINYASR" && cargo ndk "${TARGETS[@]}" --platform "$PLATFORM" build --release --features c-api)

STRIP="$(ls "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin/llvm-strip)"
mkdir -p "$OUT"
for a in "${ABIS[@]}"; do
  T="$(triple "$a")"
  LIB="$TINYASR/target/$T/release/libtinyasr.a"
  ls -l "$LIB"
  "$CMAKE" -S "$SRC" -B "$BUILD/$a" -G Ninja -DCMAKE_MAKE_PROGRAM="$NINJA" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$a" -DANDROID_PLATFORM="android-$PLATFORM" -DCMAKE_BUILD_TYPE=Release \
    -DTINYASR_LIB="$LIB" -DTINYASR_INCLUDE="$TINYASR/include"
  "$CMAKE" --build "$BUILD/$a"
  mkdir -p "$OUT/$a"
  cp "$BUILD/$a/libyangivoice.so" "$OUT/$a/libyangivoice.so"
  "$STRIP" --strip-unneeded "$OUT/$a/libyangivoice.so"
done

echo "--- sizes (stripped .so) ---"
for a in "${ABIS[@]}"; do ls -l "$OUT/$a/libyangivoice.so" | awk -v a="$a" '{printf "%-12s %d bytes (%.2f MiB)\n", a, $5, $5/1048576}'; done
