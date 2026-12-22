#!/bin/sh
# Fetch the prebuilt llama.cpp 1.2 CUDA runtime (libggml-cuda.so) that is too large
# to commit to GitHub (>100 MB). Place it in native/linux-x86_64/ before mvn install.
set -eu
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
DEST="$SCRIPT_DIR/../native/linux-x86_64/libggml-cuda.so"
URL="${GGML_CUDA_URL:-}"
if [ -f "$DEST" ]; then
  echo "fetch_cuda_runtime: already present: $DEST"
  exit 0
fi
if [ -z "$URL" ]; then
  cat >&2 <<'MSG'
fetch_cuda_runtime: libggml-cuda.so is not committed (GitHub 100 MB file limit).
Set GGML_CUDA_URL to a direct download URL for the llama.cpp 1.2 / ggml 0.3
libggml-cuda.so matching your CUDA toolkit, or copy it from an existing
llama.cpp CUDA build into native/linux-x86_64/libggml-cuda.so.
MSG
  exit 1
fi
mkdir -p "$(dirname "$DEST")"
curl -fL --retry 3 -o "$DEST.tmp" "$URL"
mv "$DEST.tmp" "$DEST"
echo "fetch_cuda_runtime: downloaded $DEST"
