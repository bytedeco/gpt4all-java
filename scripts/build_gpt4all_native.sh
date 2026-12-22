#!/bin/sh
# Build GPT4All native libraries only. JavaCPP JNI compilation never includes
# these C++ sources; it links against the resulting shared library C ABI.
set -eu
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
. "$SCRIPT_DIR/native_tools.sh"
LLAMA_HOME="${LLAMA_HOME:-${1:-}}"
LINKDIR="${2:?usage: build_gpt4all_native.sh <llama-home> <linkdir> <platform>}"
mkdir -p "$LINKDIR"

BACKEND_HOME="${BACKEND_HOME:-$(cd "$SCRIPT_DIR/../native" && pwd)}"
CXX="${CXX:-c++}"
case "$(native_platform_kind)" in
  mac)
    LIBEXT=".dylib"
    LIBFLAGS="-dynamiclib -undefined dynamic_lookup"
    IMPL_OUT="$LINKDIR/llamamodel-mainline-metal.dylib"
    ;;
  *)
    LIBEXT=".so"
    LIBFLAGS="-shared"
    IMPL_OUT="$LINKDIR/llamamodel-mainline-cuda.so"
    ;;
esac
COMMON_FLAGS="${CXXFLAGS:--O2 -fPIC -std=c++23}"

$CXX $COMMON_FLAGS $LIBFLAGS \
  -I"$BACKEND_HOME/include/gpt4all-backend" \
  -I"$BACKEND_HOME/src" \
  -DLLMODEL_VERSION='"0.5.0"' -DLIB_FILE_EXT="\"$LIBEXT\"" \
  "$BACKEND_HOME/src/dlhandle.cpp" \
  "$BACKEND_HOME/src/llmodel.cpp" \
  "$BACKEND_HOME/src/llmodel_c.cpp" \
  "$BACKEND_HOME/src/llmodel_shared.cpp" \
  -o "$LINKDIR/libgpt4all$LIBEXT" -ldl -lpthread
case "$(native_platform_kind)" in
  mac)
    native_set_id "$LINKDIR/libgpt4all.dylib" "@loader_path/libgpt4all.dylib" || true
    ;;
  *)
    native_add_rpath "$LINKDIR/libgpt4all.so" '$ORIGIN' || true
    ;;
esac

COMPAT_INCLUDE="$BACKEND_HOME/include/gpt4all-compat"

# Build the C ABI compatibility shim against modern llama.cpp 1.2 / ggml 0.3
# headers first, then link it into the CUDA backend implementation.
$CXX $COMMON_FLAGS -fPIC -c \
  -I"$COMPAT_INCLUDE" -include ggml-cuda.h \
  "$BACKEND_HOME/src/llama_compat.cpp" -o "$LINKDIR/llama_compat.o"

$CXX $COMMON_FLAGS $LIBFLAGS \
  "$LINKDIR/llama_compat.o" \
  "$BACKEND_HOME/src/llamamodel.cpp" \
  "$BACKEND_HOME/src/llmodel_shared.cpp" \
  -I"$BACKEND_HOME/include/gpt4all-backend" \
  -I"$BACKEND_HOME/src" \
  -I"$BACKEND_HOME/include/gpt4all-llama" \
  -DGGML_BUILD_VARIANT='"cuda"' -DGGML_USE_CUDA \
  -DLLAMA_VERSIONS='">=3"' -DLLAMA_DATE=999999 \
  -D__cpu_indicator_init=__cpu_indicator_init_disabled \
  -include ggml-cuda.h \
  -L"$LINKDIR" -Wl,--no-as-needed -lgpt4all -lllama -lggml -lggml-cuda \
  -Wl,-rpath,'$ORIGIN' -o "$IMPL_OUT"
rm -f "$LINKDIR/llama_compat.o"
echo "build_gpt4all_native: built libgpt4all$LIBEXT and $(basename "$IMPL_OUT")"
