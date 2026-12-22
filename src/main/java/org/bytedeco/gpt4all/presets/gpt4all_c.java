package org.bytedeco.gpt4all.presets;

import org.bytedeco.javacpp.ClassProperties;
import org.bytedeco.javacpp.annotation.Platform;
import org.bytedeco.javacpp.annotation.Properties;
import org.bytedeco.javacpp.tools.Info;
import org.bytedeco.javacpp.tools.InfoMap;
import org.bytedeco.javacpp.tools.InfoMapper;

import java.util.List;

/**
 * JavaCPP preset for GPT4All's C ABI from {@code gpt4all-backend/llmodel_c.h}.
 *
 * <p>Generated classes are placed in {@code org.bytedeco.gpt4all.c}, while the
 * JNI binding is emitted into {@code libjnigpt4all} separately from the
 * upstream {@code libgpt4all} runtime library.</p>
 */
@Properties(
    value = {
        @Platform(value = {"macosx", "linux"}, compiler = "cpp23",
                  include = {"llmodel_c.h"}, link = {"gpt4all"}, library = "jnigpt4all"),
        @Platform(value = "linux-x86_64", preload = {"llama", "ggml", "ggml-cuda"}),
        @Platform(value = "macosx-arm64", preload = {"llama", "ggml", "ggml-metal"})
    },
    target = "org.bytedeco.gpt4all.c",
    global = "org.bytedeco.gpt4all.c.global.gpt4all_c"
)
public class gpt4all_c implements InfoMapper {
    @Override
    public void map(InfoMap infoMap) {
        gpt4all_common.map(infoMap);
        infoMap.put(new Info("llmodel_prompt_callback::call")
                            .javaText("public native @Cast(\"bool\") boolean call(@Cast(\"const token_t*\") IntPointer token_ids, @Cast(\"size_t\") long n_token_ids, @Cast(\"bool\") boolean cached);"));
    }
}
