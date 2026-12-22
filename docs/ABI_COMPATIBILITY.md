# ABI compatibility layer

`native/src/llama_compat.cpp` bridges GPT4All's pre-1.0 llama.cpp C API to the llama.cpp 1.2 /
ggml 0.3 libraries staged in `native/linux-x86_64`.

- `llama_load_model_from_file_legacy` and `llama_new_context_with_model_legacy` translate
  legacy `llama_model_params` / `llama_context_params` field-by-field into
  `llama_model_default_params()` / `llama_context_default_params()` to prevent struct layout
  mismatches on CUDA offload and KV-cache configuration.
- Vocab accessors (`llama_n_vocab`, `llama_token_eos`, `llama_token_bos`, `llama_token_nl`,
  `llama_add_bos_token_compat`, `llama_token_to_piece_compat`, `llama_vocab_type_compat`)
  resolve through `llama_model_get_vocab`.
- `llama_tokenize_model_compat`, `llama_tokenize_gpt4all`, `llama_kv_cache_seq_rm`,
  `llama_kv_cache_seq_add`, and the sampler helpers translate the remaining renamed signatures.
- `libjnigpt4all.so` is built by `scripts/build_jni.sh` from
  `org.bytedeco.gpt4all.c.global.gpt4all_c`, `llmodel_prompt_context`,
  `llmodel_prompt_callback`, and `llmodel_response_callback`, so global functions, struct
  allocators, and JavaCPP `FunctionPointer` trampolines coexist in one JNI library.
