#!/usr/bin/env bash
# Lädt die vorgebauten llama.cpp-Bibliotheken für Android (CPU, arm64) und die passenden Header (ADR-034).
# Beide Archive stammen aus demselben Release; Prüfsummen fest.
set -euo pipefail
TAG=b12939
CPU_SHA=d184c4340da71794fa2a0b3e0dd979ca67816fc1866172a5e5392ad286eaf19d
SD_SHA=14a9327adbdd006362545d7c5aa510e16a5702aa1762554c78477eb6e2d51ca4
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/ai/engine-llamacpp/third_party/llama"
JNI="$ROOT/ai/engine-llamacpp/src/main/jniLibs/arm64-v8a"
if [ -f "$DEST/.tag" ] && [ "$(cat "$DEST/.tag")" = "$TAG" ]; then echo "llama.cpp $TAG schon vorhanden"; exit 0; fi
TMP="$(mktemp -d)"
base="https://github.com/ggml-org/llama.cpp/releases/download/$TAG"
curl -fsSL --retry 4 -o "$TMP/cpu.tgz" "$base/llama-$TAG-bin-android-arm64.tar.gz"
curl -fsSL --retry 4 -o "$TMP/sd.tgz" "$base/llama-$TAG-bin-android-arm64-snapdragon.tar.gz"
echo "$CPU_SHA  $TMP/cpu.tgz" | sha256sum -c
echo "$SD_SHA  $TMP/sd.tgz" | sha256sum -c
tar xzf "$TMP/cpu.tgz" -C "$TMP"
mkdir -p "$TMP/sd" && tar xzf "$TMP/sd.tgz" -C "$TMP/sd" "llama-$TAG/include"
rm -rf "$DEST" "$JNI"
mkdir -p "$DEST" "$JNI"
cp -r "$TMP/sd/llama-$TAG/include" "$DEST/include"
# Nur die Laufzeit-Bibliotheken: llama, ggml, ggml-base und die CPU-Varianten (keine Werkzeuge, kein Server).
cp "$TMP/llama-$TAG"/libllama.so "$TMP/llama-$TAG"/libggml.so "$TMP/llama-$TAG"/libggml-base.so "$JNI/"
cp "$TMP/llama-$TAG"/libggml-cpu-android_*.so "$JNI/"
cp "$TMP/llama-$TAG/LICENSE" "$DEST/LICENSE"
echo "$TAG" > "$DEST/.tag"
rm -rf "$TMP"
ls -la "$JNI"
