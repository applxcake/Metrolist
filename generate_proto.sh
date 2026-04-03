#!/bin/bash

set -euo pipefail

PROTO_DIR="metroproto"
OUT_DIR="desktopApp/build/generated/source/proto/main/java"

if [ ! -f "$PROTO_DIR/listentogether.proto" ]; then
    echo "Missing proto file at $PROTO_DIR/listentogether.proto"
    echo "Did you initialize submodules? Try: git submodule update --init --recursive"
    exit 1
fi

if ! command -v protoc >/dev/null 2>&1; then
    echo "Missing protoc. Install protobuf-compiler (Linux) or protobuf (macOS) first."
    exit 1
fi

mkdir -p "$OUT_DIR"

protoc --java_out="$OUT_DIR" \
    -I="$PROTO_DIR" \
    "$PROTO_DIR/listentogether.proto"

echo "Protobuf Java sources generated successfully in $OUT_DIR"
