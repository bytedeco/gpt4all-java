package org.bytedeco.gpt4all.presets;

import org.bytedeco.javacpp.ClassProperties;
import org.bytedeco.javacpp.LoadEnabled;
import org.bytedeco.javacpp.Loader;
import org.bytedeco.javacpp.annotation.Platform;
import org.bytedeco.javacpp.annotation.Properties;
import org.bytedeco.javacpp.tools.InfoMap;
import org.bytedeco.javacpp.tools.InfoMapper;

import java.util.List;

/**
 * JavaCPP preset for GPT4All's public backend ABI.
 *
 * <p>Transpiles both public headers from nomic-ai/gpt4all {@code b666d16d}:</p>
 * <ul>
 *   <li>{@code llmodel_c.h}: every exported C function, callback type and struct.</li>
 *   <li>{@code llmodel.h}: LLModel and all nested/public C++ classes, structs,
 *       methods and static helpers.</li>
 * </ul>
 *
 * <p>The macOS and Linux classifiers bundle the matching ggml/llama native
 * family. The Java side is pure JavaCPP, so the same generated API is used on
 * both platforms.</p>
 */
@Properties(
    value = {
        @Platform(value = {"macosx", "linux"}, compiler = "cpp23",
                  link = {"gpt4all"}, library = "jnigpt4all"),
        @Platform(value = "linux-x86_64", preload = {"llama", "ggml", "ggml-cuda"}),
        @Platform(value = "macosx-arm64", preload = {"llama", "ggml", "ggml-metal"})
    },
    target = "org.bytedeco.gpt4all",
    global = "org.bytedeco.gpt4all.global.gpt4all",
    inherit = {gpt4all_c.class, gpt4all_llmodel.class}
)
public class gpt4all implements LoadEnabled, InfoMapper {
    static { Loader.checkVersion("org.bytedeco", "gpt4all"); }

    @Override public void init(ClassProperties properties) {
        List<String> preload = properties.get("platform.preload");
        for (String lib : new String[] {"llama", "ggml", "ggml-cuda", "gpt4all"}) {
            if (!preload.contains(lib)) preload.add(lib);
        }
    }

    @Override public void map(InfoMap infoMap) {
        gpt4all_common.map(infoMap);
    }
}
