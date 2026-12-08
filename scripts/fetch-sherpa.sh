#!/usr/bin/env bash
# Lädt die sherpa-onnx-Bibliothek (Sprachausgabe/-eingabe, ADR-032) und prüft die Prüfsumme.
set -euo pipefail
VERSION=1.13.8
SHA256=633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96
DEST="$(dirname "$0")/../app/libs/sherpa-onnx-$VERSION.aar"
mkdir -p "$(dirname "$DEST")"
if [ ! -f "$DEST" ] || ! echo "$SHA256  $DEST" | sha256sum -c --quiet; then
  curl -fsSL --retry 4 -o "$DEST" "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$VERSION/sherpa-onnx-$VERSION.aar"
  echo "$SHA256  $DEST" | sha256sum -c
fi
