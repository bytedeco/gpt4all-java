package org.bytedeco.gpt4all.presets;

import org.bytedeco.javacpp.annotation.Platform;
import org.bytedeco.javacpp.annotation.Properties;
import org.bytedeco.javacpp.tools.Info;
import org.bytedeco.javacpp.tools.InfoMap;
import org.bytedeco.javacpp.tools.InfoMapper;

/**
 * JavaCPP preset for GPT4All's C++ API from {@code gpt4all-backend/llmodel.h}.
 *
 * <p>Generated classes are placed in {@code org.bytedeco.gpt4all.llmodel}; the
 * native library is still {@code libjnigpt4all}.</p>
 */
@Properties(
    value = @Platform(value = {"macosx", "linux"}, compiler = "cpp23",
                      include = {"llmodel.h"}, link = {"gpt4all"}, library = "jnigpt4all"),
    target = "org.bytedeco.gpt4all.llmodel",
    global = "org.bytedeco.gpt4all.llmodel.global.gpt4all_llmodel"
)
public class gpt4all_llmodel implements InfoMapper {
    @Override
    public void map(InfoMap infoMap) {
        gpt4all_common.map(infoMap);
        infoMap
            .put(new Info("LLMODEL_MAX_PROMPT_BATCH").cppTypes().annotations())
            // std::function callbacks cannot be constructed across JNI; expose their
            // native types as opaque pointers and skip only the native-backed methods
            // that cannot be marshalled without a C++ shim.
            .put(new Info("LLModel::PromptCallback", "LLModel::ResponseCallback",
                          "LLModel::ProgressCallback").pointerTypes("Pointer").cast())
            .put(new Info("LLModel::setProgressCallback").skip())
            // Keep only private implementation details and the static callback
            // trampoline out of the generated API.
            .put(new Info("Dlhandle", "GPUDevice::s_backendNames", "LLModel::m_implementation",
                          "LLModel::m_progressCallback").skip())
            .put(new Info("std::runtime_error").javaNames("Pointer"))
            .put(new Info("LLModel::BadArchError", "LLModel::MissingImplementationError",
                          "LLModel::UnsupportedModelError").purify())
            .put(new Info("LLModel::staticProgressCallback").skip())
            .put(new Info("LLModel::Implementation::modelType", "LLModel::Implementation::buildVariant").skip())
            .put(new Info("std::expected<std::string,std::string>").javaNames("Pointer").cast())
            .put(new Info("LLModel::specialTokensImpl").skip())
            .put(new Info("std::unordered_map<std::string,std::string>").javaNames("Pointer").cast());
    }
}
