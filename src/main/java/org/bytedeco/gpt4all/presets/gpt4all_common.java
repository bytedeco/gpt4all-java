package org.bytedeco.gpt4all.presets;

import org.bytedeco.javacpp.tools.Info;
import org.bytedeco.javacpp.tools.InfoMap;

/** Mapping rules shared by the C and C++ GPT4All presets. */
final class gpt4all_common {
    private gpt4all_common() { }

    static void map(InfoMap infoMap) {
        infoMap
            .put(new Info("DEPRECATED").cppText("#define DEPRECATED\n"))
            .put(new Info("size_t").valueTypes("long").pointerTypes("SizeTPointer").define())
            .put(new Info("std::string").annotations("@StdString").valueTypes("String")
                        .pointerTypes("@Cast({\"char*\", \"std::string*\"}) BytePointer"))
            .put(new Info("std::string_view").valueTypes("String")
                        .pointerTypes("Pointer").cast())
            .put(new Info("std::vector<float>").pointerTypes("FloatVector").define())
            .put(new Info("std::vector<int32_t>", "std::vector<LLModel::Token>",
                          "std::vector<Token>").pointerTypes("IntVector").define())
            .put(new Info("std::vector<uint8_t>").pointerTypes("UByteVector").define())
            .put(new Info("std::vector<std::string>").pointerTypes("StringVector").define())
                        .put(new Info("std::span<const Token>", "std::span<const LLModel::Token>")
                        .pointerTypes("IntPointer").cast())
            .put(new Info("std::span<uint8_t>").pointerTypes("BytePointer").cast())
            .put(new Info("std::span<const uint8_t>").pointerTypes("BytePointer").cast())
            .put(new Info("std::optional<std::string>").pointerTypes("Pointer").cast());
    }
}
