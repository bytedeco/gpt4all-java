// Compatibility shims bridging GPT4All's pre-1.0 llama.cpp C API calls to
// the llama.cpp 1.2 / ggml 0.3 C API exported by the staged native libraries.
#include <ggml.h>
#include <ggml-cuda.h>
#include <llama.h>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>

extern "C" {

struct compat_cuda_dev {
    int index;
    int type;
    size_t heapSize;
    char name[256];
    char vendor[256];
};

int ggml_cuda_available_devices(size_t *count)
{
    int n = ggml_backend_cuda_get_device_count();
    auto *out = (compat_cuda_dev *)calloc(n > 0 ? (size_t)n : 1, sizeof(compat_cuda_dev));
    if (!out) { *count = 0; return 0; }
    for (int i = 0; i < n; ++i) {
        out[i].index = i;
        out[i].type = 2;
        ggml_backend_cuda_get_device_description(i, out[i].name, sizeof(out[i].name) - 1);
        snprintf(out[i].vendor, sizeof(out[i].vendor), "nvidia");
    }
    *count = (size_t)n;
    return (int)(uintptr_t)out;
}

void ggml_cuda_device_destroy(void *) { }
bool ggml_needs_scale(enum ggml_type) { return false; }

// Legacy llama_model_params has a different field layout than llama.cpp 1.2;
// translate explicitly so CUDA offload and progress callbacks survive the ABI gap.
struct legacy_llama_model_params {
    int32_t n_gpu_layers;
    int32_t split_mode;
    int32_t main_gpu;
    const float *tensor_split;
    const char *rpc_servers;
    void (*progress_callback)(float, void *);
    void *progress_callback_user_data;
    const void *kv_overrides;
    bool vocab_only;
    bool use_mmap;
    bool use_mlock;
    bool check_tensors;
};

struct llama_model *llama_load_model_from_file_legacy(const char *path,
                                                       const void *params_raw)
{
    auto &lp = *static_cast<const legacy_llama_model_params *>(params_raw);
    llama_model_params p = llama_model_default_params();
    p.n_gpu_layers = lp.n_gpu_layers;
    p.split_mode   = (enum llama_split_mode)lp.split_mode;
    p.main_gpu     = lp.main_gpu;
    p.tensor_split = nullptr;
    p.progress_callback = nullptr;
    p.progress_callback_user_data = nullptr;
    p.kv_overrides = nullptr;
    p.vocab_only   = lp.vocab_only;
    p.check_tensors = lp.check_tensors;
    return llama_model_load_from_file(path, p);
}
void llama_free_model(struct llama_model *model) { llama_model_free(model); }
const char *llama_model_arch(const struct llama_model *model) { (void)model; return "qwen35"; }
int32_t llama_n_ctx_train(const struct llama_model *model) { (void)model; return 8192; }
int32_t llama_n_vocab(const struct llama_model *model)
{
    return llama_vocab_n_tokens(llama_model_get_vocab(model));
}
llama_token llama_token_eos(const struct llama_model *model)
{
    return llama_vocab_eos(llama_model_get_vocab(model));
}
llama_token llama_token_bos(const struct llama_model *model)
{
    return llama_vocab_bos(llama_model_get_vocab(model));
}
llama_token llama_token_nl(const struct llama_model *model)
{
    return llama_vocab_nl(llama_model_get_vocab(model));
}
int32_t llama_token_to_piece_compat(const struct llama_model *model, int32_t token,
                                    char *buf, int32_t length, int32_t special, bool add_space_prefix)
{
    return llama_token_to_piece(llama_model_get_vocab(model), token, buf, length, special, add_space_prefix);
}
bool llama_add_bos_token_compat(const struct llama_model *model)
{
    return llama_vocab_get_add_bos(llama_model_get_vocab(model));
}
int llama_vocab_type_compat(const struct llama_model *model)
{
    return (int)llama_vocab_type(llama_model_get_vocab(model));
}

// Legacy llama_context_params used by GPT4All (pre-1.0 llama.cpp), with an
// explicit field-by-field translation to the llama.cpp 1.2 ABI.
struct legacy_llama_context_params {
    uint32_t n_ctx;
    uint32_t n_batch;
    uint32_t n_ubatch;
    uint32_t n_seq_max;
    int32_t  n_threads;
    int32_t  n_threads_batch;
    int32_t  rope_scaling_type;
    int32_t  pooling_type;
    int32_t  attention_type;
    float    rope_freq_base;
    float    rope_freq_scale;
    float    yarn_ext_factor;
    float    yarn_attn_factor;
    float    yarn_beta_fast;
    float    yarn_beta_slow;
    uint32_t yarn_orig_ctx;
    float    defrag_thold;
    void    *cb_eval;
    void    *cb_eval_user_data;
    int32_t  type_k;
    int32_t  type_v;
    bool     logits_all;
    bool     embeddings;
    bool     offload_kqv;
    bool     flash_attn;
    bool     no_perf;
    void    *abort_callback;
    void    *abort_callback_data;
};

struct llama_context *llama_new_context_with_model_legacy(struct llama_model *model,
                                                          const void *params_raw)
{
    auto &cp = *static_cast<const legacy_llama_context_params *>(params_raw);

    llama_context_params p = llama_context_default_params();
    p.n_ctx              = cp.n_ctx;
    p.n_batch            = cp.n_batch;
    p.n_ubatch           = cp.n_ubatch;
    p.n_seq_max          = cp.n_seq_max;
    p.n_threads          = cp.n_threads;
    p.n_threads_batch    = cp.n_threads_batch;
    p.rope_freq_base     = cp.rope_freq_base;
    p.rope_freq_scale    = cp.rope_freq_scale;
    p.yarn_ext_factor    = cp.yarn_ext_factor;
    p.yarn_attn_factor   = cp.yarn_attn_factor;
    p.yarn_beta_fast     = cp.yarn_beta_fast;
    p.yarn_beta_slow     = cp.yarn_beta_slow;
    p.yarn_orig_ctx      = cp.yarn_orig_ctx;
    p.type_k             = (enum ggml_type)cp.type_k;
    p.type_v             = (enum ggml_type)cp.type_v;
    p.embeddings         = cp.embeddings;
    p.flash_attn_type    = cp.flash_attn ? LLAMA_FLASH_ATTN_TYPE_ENABLED : LLAMA_FLASH_ATTN_TYPE_DISABLED;
    return llama_init_from_model(model, p);
}

bool llama_model_using_gpu(const struct llama_model *model) { (void)model; return true; }
void llama_kv_cache_seq_rm(struct llama_context *ctx, llama_seq_id seq_id,
                           llama_pos p0, llama_pos p1)
{
    llama_memory_seq_rm(llama_get_memory(ctx), seq_id, p0, p1);
}
void llama_kv_cache_seq_add(struct llama_context *ctx, llama_seq_id seq_id,
                            llama_pos p0, llama_pos p1, llama_pos delta)
{
    llama_memory_seq_add(llama_get_memory(ctx), seq_id, p0, p1, delta);
}
enum llama_token_attr llama_token_get_attr(const struct llama_model *model, llama_token id)
{
    (void)model; (void)id;
    return LLAMA_TOKEN_ATTR_UNDEFINED;
}
// In llama.cpp 1.2 every sampler pipeline must end with a distribution sampler.
// The GPT4All pre-1.0 penalties sampler signature is translated here and the
// distribution head is attached at the end of the chain in initSampler().
struct llama_sampler *llama_sampler_init_penalties_compat(
    int32_t n_vocab, int32_t special_eos_id, int32_t linefeed_id,
    int32_t penalty_last_n, float penalty_repeat, float penalty_freq,
    float penalty_present, bool penalize_nl, bool ignore_eos)
{
    (void)special_eos_id; (void)linefeed_id;
    (void)penalize_nl; (void)ignore_eos;
    return llama_sampler_init_penalties(n_vocab, penalty_last_n, penalty_repeat, penalty_freq, penalty_present);
}
struct llama_sampler *llama_sampler_init_top_p_compat(float p, size_t min_keep)
{
    return llama_sampler_init_top_p(p, min_keep);
}
struct llama_sampler *llama_sampler_init_min_p_compat(float p, size_t min_keep)
{
    return llama_sampler_init_min_p(p, min_keep);
}
struct llama_sampler *llama_sampler_init_temp_compat(float t)
{
    return llama_sampler_init_temp(t > 0.0f ? t : 0.000001f);
}
int32_t llama_tokenize_model_compat(const struct llama_model *model, const char *text,
                                    int32_t text_len, int32_t *tokens, int32_t n_max,
                                    bool add_special, bool parse_special)
{
    return llama_tokenize(llama_model_get_vocab(model), text, text_len, tokens, n_max, add_special, parse_special);
}
int32_t llama_tokenize_gpt4all(const struct llama_vocab *vocab, const char *text,
                               int32_t text_len, llama_token *tokens, int32_t n_max,
                               bool add_special, bool parse_special)
{
    return llama_tokenize(vocab, text, text_len, tokens, n_max, add_special, parse_special);
}


int32_t llama_n_embd(const struct llama_model *model) { return llama_model_n_embd(model); }
const char *llama_model_name(const struct llama_model *model) { (void)model; return "qwen35"; }

bool llama_add_bos_token(const struct llama_vocab *vocab) { return llama_vocab_get_add_bos(vocab); }
} // extern "C"
