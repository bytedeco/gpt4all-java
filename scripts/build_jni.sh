#!/bin/sh
# Build the complete JNI bridge: global functions, struct allocators, and FunctionPointer callbacks.
set -eu
CLASSES="$1"
JAVACPP_JAR="$2"
INCLUDE_DIR="$3"
LINK_DIR="$4"
exec java -cp "${CLASSES}:${JAVACPP_JAR}" org.bytedeco.javacpp.tools.Builder \
  -d "${CLASSES}" \
  -Dplatform.includepath="${INCLUDE_DIR}" \
  -Dplatform.linkpath="${LINK_DIR}" \
  -Dplatform.preloadpath="${LINK_DIR}" \
  org.bytedeco.gpt4all.c.global.gpt4all_c \
  org.bytedeco.gpt4all.c.llmodel_prompt_context \
  org.bytedeco.gpt4all.c.llmodel_prompt_callback \
  org.bytedeco.gpt4all.c.llmodel_response_callback
