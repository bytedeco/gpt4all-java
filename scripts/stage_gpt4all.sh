#!/bin/sh
# Stage GPT4All-compatible native libraries next to the JavaCPP JNI shim.
# Usage: stage_gpt4all.sh <llama_home> <linkdir> <platform>
set -eu
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
. "$SCRIPT_DIR/native_tools.sh"
LLAMA_HOME="${1:?usage: stage_gpt4all.sh <llama-home> <linkdir> <platform>}"
LINKDIR="${2:?usage: stage_gpt4all.sh <llama-home> <linkdir> <platform>}"
PLATFORM="${3:-linux-x86_64}"
mkdir -p "$LINKDIR/llama-libs"
LIBLIST="$(mktemp)"
find "$LLAMA_HOME/build-linux" -type f \( -name 'libllama*.so' -o -name 'libggml*.so' \) > "$LIBLIST"
while IFS= read -r f; do
  [ -n "$f" ] || continue
  cp -f "$f" "$LINKDIR/llama-libs/$(basename "$f")"
done < "$LIBLIST"
rm -f "$LIBLIST"
SRC_LIBDIR="$LINKDIR/llama-libs"
[ -d "$SRC_LIBDIR" ] || SRC_LIBDIR="$LLAMA_HOME/build/bin"
[ -d "$SRC_LIBDIR" ] || SRC_LIBDIR="$LLAMA_HOME/build-linux/bin"
[ -d "$SRC_LIBDIR" ] || { echo "stage_gpt4all.sh: no native libraries in $SRC_LIBDIR" >&2; exit 1; }
mkdir -p "$LINKDIR"
case "$(native_platform_kind)" in
  mac) PATTERNS='libllama*.dylib libggml*.dylib' ;;
  *) PATTERNS='libllama*.so* libggml*.so*' ;;
esac
LIST="$(mktemp)"
trap 'rm -f "$LIST" "$LIST.deps"' EXIT
for pattern in $PATTERNS; do
  for f in "$SRC_LIBDIR"/$pattern; do [ -e "$f" ] && echo "$f" >> "$LIST"; done
done
while IFS= read -r lib; do
  [ -n "$lib" ] || continue
  base="$(basename "$lib")"
  if [ -L "$lib" ]; then
    real="$(python3 -c "import os,sys;print(os.path.realpath(os.path.abspath(sys.argv[1])))" "$lib")"
    cp -f "$real" "$LINKDIR/$base"
  else
    cp -f "$lib" "$LINKDIR/$base"
  fi
  chmod u+w "$LINKDIR/$base"
done < "$LIST"
case "$(native_platform_kind)" in
  mac)
    for lib in "$LINKDIR"/*.dylib; do
      [ -e "$lib" ] || continue; [ -L "$lib" ] && continue
      native_needed_paths "$lib" > "$LIST.deps" || true
      while IFS= read -r dep; do
        [ -n "$dep" ] || continue
        case "$(basename "$dep")" in
          libllama*|libggml*) plain="$(echo "$(basename "$dep")" | sed -e 's/\(\.[0-9][0-9]*\)*\.dylib$/.dylib/')"
            [ "$dep" = "@loader_path/$plain" ] || native_change_needed "$lib" "$dep" "@loader_path/$plain" || true ;;
        esac
      done < "$LIST.deps"
      native_set_id "$lib" "@loader_path/$(basename "$lib")" || true
    done
    for f in "$LINKDIR"/*.1.0.0.dylib; do
      [ -e "$f" ] || continue
      base="${f%.1.0.0.dylib}"
      [ -e "$base.1.dylib" ] || ln -sf "$(basename "$f")" "$base.1.dylib"
      [ -e "$base.dylib" ] || ln -sf "$(basename "$f")" "$base.dylib"
    done
    ;;
  *)
    native_rewrite_family "$LINKDIR" "*.so*" libllama libggml
    native_make_dev_symlinks "$LINKDIR" "libllama.so.*" libllama
    native_make_dev_symlinks "$LINKDIR" "libggml*.so.*" libggml
    for lib in "$LINKDIR"/libllama*.so* "$LINKDIR"/libggml*.so*; do
      [ -e "$lib" ] || continue; [ -L "$lib" ] && continue
      native_add_rpath "$lib" '$ORIGIN' || true
    done
    native_collapse_family "$LINKDIR" libllama libggml libggml-base libggml-cpu libggml-cuda || true
    for f in "$LINKDIR"/libllama.so.* "$LINKDIR"/libggml.so.* "$LINKDIR"/libggml-*.so.*; do
      [ -e "$f" ] || continue
      name="$(basename "$f")"; name="${name%%.so.*}"
      [ -e "$LINKDIR/$name.so" ] || ln -sf "$(basename "$f")" "$LINKDIR/$name.so"
    done
    ;;
esac

# Keep a single canonical soname for each library family.
case "$(native_platform_kind)" in
  mac) : ;;
  *) native_collapse_family "$LINKDIR" libllama libggml libggml-base libggml-cpu libggml-cuda || true ;;
esac

echo "stage_gpt4all: staged $(find "$LINKDIR" -maxdepth 1 -type f | wc -l) libraries in $LINKDIR"
