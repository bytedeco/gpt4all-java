# GPT4All JavaCPP Bindings (`org.bytedeco:gpt4all`)

JavaCPP 1.5.14 bindings for GPT4All's `llmodel` C ABI with a CUDA backend built against the
llama.cpp 1.2 / ggml 0.3 native libraries. The project ships as a **pure Java glue JAR** plus a
**platform-classified native JAR**, matching the BYTEDECO/JavaCPP convention.

## Maven coordinates

```xml
<dependency>
  <groupId>org.bytedeco</groupId>
  <artifactId>gpt4all</artifactId>
  <version>0.5.0-1.5.14</version>
</dependency>
<dependency>
  <groupId>org.bytedeco</groupId>
  <artifactId>gpt4all</artifactId>
  <version>0.5.0-1.5.14</version>
  <classifier>linux-x86_64</classifier>
</dependency>
```

Release version `0.5.0-1.5.14` (no SNAPSHOT). Artifacts:

| JAR | Contents |
|---|---|
| `gpt4all-0.5.0-1.5.14.jar` | Generated Java glue (`org.bytedeco.gpt4all.c.*`, presets, headers) |
| `gpt4all-0.5.0-1.5.14-linux-x86_64.jar` | `libjnigpt4all.so`, `libgpt4all.so`, `llamamodel-mainline-cuda.so`, `libllama.so`, `libggml*.so` |

## Project layout

| Path | Purpose |
|---|---|
| `src/gen/java/` | JavaCPP-generated `llmodel` C ABI bindings (`org.bytedeco.gpt4all.c.*`, `org.bytedeco.gpt4all.llmodel.*`) |
| `src/main/java/` | JavaCPP preset definitions (`org.bytedeco.gpt4all.presets.*`) |
| `native/include/` | `llmodel_c.h`, `llmodel.h`, legacy and modern llama.cpp compatibility headers |
| `native/src/` | GPT4All `llmodel` C++ sources plus `llama_compat.cpp` ABI shim |
| `native/linux-x86_64/` | Staged Linux native libraries and CUDA backend |
| `scripts/` | Native staging, backend build, and complete JNI build scripts |
| `examples/Gpt4AllStressTest.java` | Real GPU inference stress test (104 distinct Chinese prompts) |
| `docs/` | Additional build and ABI notes |

## GPU inference example

```java
import static org.bytedeco.gpt4all.c.global.gpt4all_c.*;

import org.bytedeco.gpt4all.c.*;
import org.bytedeco.javacpp.*;

Loader.load(org.bytedeco.gpt4all.c.global.gpt4all_c.class);
llmodel_set_implementation_search_path(new BytePointer("/path/to/native/linux-x86_64"));

PointerPointer<BytePointer> error = new PointerPointer<>(1);
llmodel_model model = llmodel_model_create2(new BytePointer(modelPath), new BytePointer("auto"), error);
if (model == null) throw new IllegalStateException(error.getString(0));
if (!llmodel_gpu_init_gpu_device_by_int(model, 0)) throw new IllegalStateException("CUDA init failed");
if (!llmodel_loadModel(model, modelPath, 64, 100)) throw new IllegalStateException("load failed");

llmodel_prompt_callback promptCb = new llmodel_prompt_callback() {
    @Override public boolean call(IntPointer tokenIds, int nTokens, boolean cached) { return true; }
};
llmodel_response_callback responseCb = new llmodel_response_callback() {
    @Override public boolean call(int token, BytePointer piece) {
        System.out.print(piece.getString());
        return true;
    }
};
llmodel_prompt_context ctx = new llmodel_prompt_context()
    .n_predict(32).top_k(40).top_p(0.9f).min_p(0.0f).temp(0.0f)
    .n_batch(32).repeat_penalty(1.05f).repeat_last_n(64).context_erase(0.5f);

llmodel_prompt(model, new BytePointer(prompt), promptCb, responseCb, ctx, error);
llmodel_model_destroy(model);
```

Run the stress test with the local Qwen3.5 GGUF model on GPU 0:

```bash
mvn -DskipTests clean install
javac -cp "target/classes:<javacpp-1.5.14.jar>" -d examples/classes examples/Gpt4AllStressTest.java
java --enable-native-access=ALL-UNNAMED \
  -Djava.library.path="$(pwd)/native/linux-x86_64" \
  -Dgpt4all.backends="$(pwd)/native/linux-x86_64" \
  -cp "target/classes:examples/classes:<javacpp-1.5.14.jar>" \
  Gpt4AllStressTest /path/to/qwen3.5-0.8b-f16.gguf target/gpt4all-stress-report.md 64 32
```

## Build

```bash
mvn -DskipTests clean install
```

Set `-Dgpt4all.build.native=false` to rebuild the C++ `llmodel` core, `llama_compat.cpp` shim,
and `llamamodel-mainline-cuda.so` backend from `native/src/` (requires staged llama.cpp 1.2 /
ggml 0.3 libraries in `target/gpt4all-native`). The default build uses the committed staged
native libraries and regenerates the complete JNI bridge (`libjnigpt4all.so`) containing global
functions, struct allocators, and `FunctionPointer` callback trampolines.

## GPU stress test results

Measured on an NVIDIA RTX 4060 with `qwen3.5-0.8b-f16.gguf` (GGUF v3, `qwen35`), 104 distinct
Chinese prompts, `n_ctx=64`, `n_predict=32`, `temp=0.7`, CUDA device 0:

- 104/104 conversations succeeded, 3328 output tokens, zero crashes / empty outputs
- Total inference wall time: 38.97 s
- Decode throughput: average 113.02 tok/s, min 73.00 tok/s, max 127.18 tok/s, P95 126.61 tok/s
- Backend reported by `llmodel_model_backend_name`: `cuda`

Re-run the stress test to regenerate the full per-prompt report at `target/gpt4all-stress-report.md`.

## Compatibility notes

- GPT4All's pre-1.0 `llama.cpp` C API is translated to llama.cpp 1.2 via explicit shims in
  `native/src/llama_compat.cpp` (legacy model/context parameter structs, vocab accessors,
  tokenizer, KV cache and sampler functions).
- `qwen3` and `qwen35` architectures are enabled in `KNOWN_ARCHES` in `native/src/llamamodel.cpp`.
- Dynamic backend discovery expects `llamamodel-mainline-cuda.so` in the directory configured by
  `llmodel_set_implementation_search_path` (or `-Dgpt4all.backends=...`).

## License

GPT4All upstream license (MIT) and JavaCPP (GPLv2 with Classpath exception) apply to their
respective components.

## Large CUDA runtime library

`libggml-cuda.so` (~249 MB uncompressed, ~94 MB compressed) is deliberately **not committed** to
Git (GitHub's 100 MB file limit). `scripts/fetch_cuda_runtime.sh` downloads the prebuilt
`libggml-cuda.so` from the matching llama.cpp 1.2 CUDA build into `native/linux-x86_64/` before
building the platform-classified JAR:

```bash
scripts/fetch_cuda_runtime.sh
mvn -DskipTests clean install
```

Or copy an existing `libggml-cuda.so` from a local llama.cpp 1.2 CUDA build into
`native/linux-x86_64/` and run `mvn -DskipTests clean install`.
