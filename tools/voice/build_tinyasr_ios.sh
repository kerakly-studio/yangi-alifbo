#!/usr/bin/env bash
# Builds Tinyasr.xcframework (tinyasr's C API, static) for the iOS host app's voice typing.
#
#   tools/voice/build_tinyasr_ios.sh /path/to/tinyasr
#
# Slices: aarch64-apple-ios (devices) and aarch64-apple-ios-sim (Apple-silicon simulators).
# Needs rustup with those two targets and Xcode. tinyasr is GPL-3.0-or-later; the output goes to
# ios/Frameworks/ (git-ignored) and only the host app links it, never the keyboard extension.
set -euo pipefail

if [ $# -lt 1 ]; then echo "usage: $0 /path/to/tinyasr" >&2; exit 2; fi
TINYASR="$(cd "$1" && pwd)"

# The library and the model come from this exact tinyasr commit (our unchanged fork
# https://github.com/kerakly-studio/tinyasr, tag yangi-alifbo-voice-v1). Same as the Android script
# and VoiceModelConfig.TINYASR_COMMIT.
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
OUT="$ROOT/ios/Frameworks/Tinyasr.xcframework"
WORK="$ROOT/ios/build/tinyasr-xcframework"
export PATH="/opt/homebrew/opt/rustup/bin:$HOME/.cargo/bin:$PATH"

TARGETS=(aarch64-apple-ios aarch64-apple-ios-sim)
for t in "${TARGETS[@]}"; do
  rustup target list --installed | grep -qx "$t" || rustup target add "$t"
  # iOS 15 is the app's deployment target.
  (cd "$TINYASR" && IPHONEOS_DEPLOYMENT_TARGET=15.0 cargo build --release --features c-api --target "$t")
done

rm -rf "$WORK" "$OUT"; mkdir -p "$WORK/Headers" "$(dirname "$OUT")"
cp "$TINYASR/include/tinyasr.h" "$WORK/Headers/"
cat > "$WORK/Headers/module.modulemap" <<'M'
module Tinyasr {
    header "tinyasr.h"
    export *
}
M
xcodebuild -create-xcframework \
  -library "$TINYASR/target/aarch64-apple-ios/release/libtinyasr.a" -headers "$WORK/Headers" \
  -library "$TINYASR/target/aarch64-apple-ios-sim/release/libtinyasr.a" -headers "$WORK/Headers" \
  -output "$OUT"
echo "--- $OUT"; du -sh "$OUT"/*/libtinyasr.a
