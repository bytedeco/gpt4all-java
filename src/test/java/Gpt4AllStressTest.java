import static org.bytedeco.gpt4all.c.global.gpt4all_c.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.bytedeco.gpt4all.c.llmodel_model;
import org.bytedeco.gpt4all.c.llmodel_prompt_callback;
import org.bytedeco.gpt4all.c.llmodel_prompt_context;
import org.bytedeco.gpt4all.c.llmodel_response_callback;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.IntPointer;
import org.bytedeco.javacpp.Loader;
import org.bytedeco.javacpp.PointerPointer;

/**
 * Real inference stress test for the GPT4All JavaCPP binding.
 *
 * <p>100 distinct Chinese prompts are each sent to a freshly created model instance so
 * that no conversation context leaks between runs. The generated tokens, latency, and
 * throughput are summarized and written to a Markdown report.</p>
 */
public final class Gpt4AllStressTest {
    private static final String[] QUESTIONS = {
        "你好，请介绍一下你自己。", "请解释一下什么是人工智能。", "机器学习有哪些主要类型？", "神经网络是如何工作的？",
        "请写一个关于春天的短故事。", "如何学习一门新的编程语言？", "为什么天空是蓝色的？", "请给出三种提高睡眠质量的方法。",
        "请比较一下猫和狗的性格差异。", "如何做一道简单的番茄炒蛋？", "请解释一下云计算的基本概念。", "什么是区块链？有哪些应用？",
        "请推荐几本适合程序员阅读的书。", "如何保持长期专注？", "请写一首关于月亮的诗。", "太阳系有哪些行星？",
        "请解释一下量子计算的原理。", "如何有效管理时间？", "请给出五个健康饮食习惯。", "为什么要保护环境？",
        "请写一个关于友谊的故事。", "如何准备一次技术面试？", "请解释一下数据库中的索引。", "什么是正则表达式？请举例。",
        "请描述一次愉快的旅行经历。", "如何培养批判性思维？", "请解释一下气候变化的原因。", "如何写一个好的简历？",
        "请给出学习英语口语的建议。", "什么是开源软件？", "请解释一下HTTP和HTTPS的区别。", "如何调试一段有问题的程序？",
        "请写一个关于勇气的小故事。", "如何做好团队协作？", "请解释一下操作系统的作用。", "什么是容器技术？",
        "请推荐一些放松身心的方法。", "如何制定一个可执行的学习计划？", "请解释一下太阳发电的基本原理。", "什么是计算机视觉？",
        "请写出一段鼓励自己的话。", "如何培养良好的阅读习惯？", "请解释一下音乐中的节拍和节奏。", "如何制作一份简洁的PPT？",
        "请给出一个健康早餐的搭配。", "什么是生物多样性？为什么重要？", "请解释一下梯度下降算法。", "如何保护个人信息安全和隐私？",
        "请写一个关于成长的故事。", "如何克服拖延？", "请解释一下翻译软件的工作原理。", "什么是边缘计算？",
        "请推荐几种缓解压力的运动。", "如何做一个好的项目复盘？", "请解释一下搜索引擎如何工作。", "什么是自然语言处理？",
        "请写一个关于冬天的短诗。", "如何提高写作能力？", "请解释一下火箭发射的基本原理。", "如何规划一次预算有限的旅行？",
        "请给出保持房间整洁的技巧。", "什么是可持续能源？", "请解释一下人脸识别技术。", "如何建立健康的社交关系？",
        "请写一个关于坚持的故事。", "如何学习数据结构与算法？", "请解释一下内存和硬盘的区别。", "什么是API？为什么重要？",
        "请推荐一些提高创造力的方法。", "如何写好技术文档？", "请解释一下经济学中的供需关系。", "什么是心理健康？如何维护？",
        "请写一个关于家庭温暖的故事。", "如何减少日常浪费？", "请解释一下无人驾驶汽车的关键技术。", "什么是5G网络？",
        "请给出一些科学育儿的建议。", "如何准备健康的午餐？", "请解释一下摄影中的曝光三要素。", "什么是元宇宙？",
        "请写一个关于希望的故事。", "如何培养孩子的独立性？", "请解释一下太阳能热水器的工作原理。", "如何选择合适的运动方式？",
        "请给出一些节约用水的方法。", "什么是数字孪生？", "请解释一下推荐系统的工作原理。", "如何写一封得体的邮件？",
        "请写一个关于秋天的散文片段。", "如何保持积极的心态？", "请解释一下脑机接口的应用前景。", "如何评估一个AI模型的回答质量？",
        "请给出学习历史的方法。", "什么是哲学？它有什么意义？", "请解释一下疫苗的工作原理。", "如何建立个人知识库？",
        "请写一个关于城市夜晚的描写。", "如何提高会议效率？", "请解释一下国际象棋的基本规则。", "如何培养孩子的阅读兴趣？",
        "请给出一个周末自我提升计划。", "什么是碳中和？如何实现？", "请解释一下蓝牙技术的工作原理。", "如何用一句话总结今天的学习？"
    };

    private static final class CallbackState {
        int promptTokens;
        int responseTokens;
        long firstTokenNanos;
        final StringBuilder response = new StringBuilder();
    }

    public static void main(String[] args) throws Exception {
        String model = args.length > 0 ? args[0]
                : "../build/models/qwen2.5-0.5b-instruct-q8_0.gguf";
        String report = args.length > 1 ? args[1]
                : "target/gpt4all-stress-report.md";
        int nCtx = args.length > 2 ? Integer.parseInt(args[2]) : 64;
        int nPredict = args.length > 3 ? Integer.parseInt(args[3]) : 32;
        Path singleResultPath = Paths.get(System.getProperty("user.dir"), "target", "gpt4all-single-result.md");

        if (args.length > 1 && "__single__".equals(args[1])) {
            int workerIndex = Integer.parseInt(args[2]);
            int singleNCtx = args.length > 3 ? Integer.parseInt(args[3]) : nCtx;
            int singleNPredict = args.length > 4 ? Integer.parseInt(args[4]) : nPredict;
            RunResult single = runOne(model, QUESTIONS[workerIndex], workerIndex + 1, singleNCtx, singleNPredict);
            StringBuilder md = new StringBuilder();
            md.append(single.index).append('\t').append(single.promptTokens).append('\t').append(single.outputTokens).append('\t')
              .append(single.firstTokenSeconds).append('\t').append(single.totalSeconds).append('\t')
              .append(single.tokensPerSecond).append('\t').append(single.question).append('\t')
              .append(single.response.replace('\n', ' ').replace("\r", "")).append('\n');
            Files.createDirectories(singleResultPath.getParent());
            Files.write(singleResultPath, md.toString().getBytes(StandardCharsets.UTF_8));
            return;
        }

        Path modelPath = Paths.get(model).toAbsolutePath().normalize();
        if (!Files.isRegularFile(modelPath)) {
            throw new IOException("Model not found: " + modelPath);
        }

        // Force native library extraction/loading before timing inference.
        Loader.load(org.bytedeco.gpt4all.c.global.gpt4all_c.class);
        String searchPath = System.getProperty("gpt4all.backends");
        if (searchPath != null && !searchPath.isEmpty()) {
            llmodel_set_implementation_search_path(new BytePointer(searchPath));
        }
        System.out.printf("model=%s size=%.1f MiB%n", modelPath, Files.size(modelPath) / 1048576.0);
        BytePointer configured = llmodel_get_implementation_search_path();
        System.out.println("backendSearchPath=" + (configured == null ? "null" : configured.getString()));

        List<RunResult> results = new ArrayList<>();
        for (int i = 0; i < QUESTIONS.length; i++) {
            String [] cmd = {
                System.getProperty("java.home") + "/bin/java",
                "--enable-native-access=ALL-UNNAMED",
                "-Djava.library.path=" + System.getProperty("java.library.path", ""),
                "-Dgpt4all.backends=" + System.getProperty("gpt4all.backends", ""),
                "-cp", System.getProperty("java.class.path"),
                Gpt4AllStressTest.class.getName(),
                modelPath.toString(), "__single__", String.valueOf(i), String.valueOf(nCtx), String.valueOf(nPredict)
            };
            Process p = new ProcessBuilder(cmd).inheritIO().start();
            int code = p.waitFor();
            if (code != 0) {
                throw new IllegalStateException("worker failed with code " + code + " at turn " + (i + 1));
            }
            results.add(readSingleResult(singleResultPath.toString(), i + 1));
        }

        writeReport(report, modelPath, results, nCtx, nPredict);
        printSummary(results);
    }

    private static RunResult runOne(String modelPath, String question, int index, int nCtx, int nPredict) {
        Loader.load(org.bytedeco.gpt4all.c.global.gpt4all_c.class);
        String backendSearchPath = System.getProperty("gpt4all.backends");
        if (backendSearchPath != null && !backendSearchPath.isEmpty()) {
            llmodel_set_implementation_search_path(new BytePointer(backendSearchPath));
        }
        llmodel_model modelHandle = null;
        try {
            PointerPointer<BytePointer> error = new PointerPointer<>(1);
            modelHandle = llmodel_model_create2(new BytePointer(modelPath), new BytePointer("auto"), error);
            if (modelHandle == null) {
                String msg = error.getString(0);
                throw new IllegalStateException("create failed: " + (msg == null ? "unknown error" : msg));
            }
            if (!llmodel_gpu_init_gpu_device_by_int(modelHandle, 0)) {
                throw new IllegalStateException("CUDA device init failed");
            }
            if (!llmodel_loadModel(modelHandle, modelPath, nCtx, 100)) {
                throw new IllegalStateException("load failed: " + modelPath);
            }
            BytePointer backendName = llmodel_model_backend_name(modelHandle);
            System.out.println("backend=" + (backendName == null ? "null" : backendName.getString()));

            CallbackState state = new CallbackState();
            llmodel_prompt_callback promptCb = new llmodel_prompt_callback() {
                @Override public boolean call(IntPointer tokenIds, int nTokens, boolean cached) {
                    state.promptTokens += (int) nTokens;
                    return true;
                }
            };
            llmodel_response_callback responseCb = new llmodel_response_callback() {
                @Override public boolean call(int token, BytePointer piece) {
                    if (state.firstTokenNanos == 0) {
                        state.firstTokenNanos = System.nanoTime();
                    }
                    state.responseTokens++;
                    state.response.append(piece.getString());
                    return true;
                }
            };

            llmodel_prompt_context ctx = new llmodel_prompt_context();
            ctx.n_predict(nPredict).top_k(40).top_p(0.9f).min_p(0.0f).temp(0.7f)
               .n_batch(32).repeat_penalty(1.05f).repeat_last_n(64).context_erase(0.5f);

            long start = System.nanoTime();
            String prompt = "<|im_start|>user\n" + question + "<|im_end|>\n<|im_start|>assistant\n";
            boolean ok = llmodel_prompt(modelHandle, new BytePointer(prompt), promptCb, responseCb, ctx, error);
            long totalNanos = System.nanoTime() - start;
            if (!ok) {
                String msg = error.getString(0);
                throw new IllegalStateException("prompt failed: " + (msg == null ? "unknown error" : msg));
            }

            double seconds = totalNanos / 1e9;
            double firstTokenSeconds = state.firstTokenNanos > 0
                    ? (state.firstTokenNanos - start) / 1e9 : Double.NaN;
            double decodeSeconds = seconds - firstTokenSeconds;
            double tps = Double.isFinite(decodeSeconds) && decodeSeconds > 0
                    ? state.responseTokens / decodeSeconds : 0.0;
            RunResult r = new RunResult(index, question, state.response.toString().trim(),
                    state.promptTokens, state.responseTokens, firstTokenSeconds, seconds, tps);
            System.out.printf("[%3d/%d] %d tokens in %.2fs (%.1f tok/s) %s%n",
                    index, QUESTIONS.length, state.responseTokens, seconds, tps, question);
            return r;
        } finally {
            if (modelHandle != null) {
                llmodel_model_destroy(modelHandle);
            }
        }
    }

    private static RunResult readSingleResult(String path, int expectedIndex) throws IOException {
        String line = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8).get(0);
        String[] f = line.split("\t", -1);
        if (f.length < 8) {
            throw new IOException("invalid single result: " + line);
        }
        return new RunResult(expectedIndex, f[6], f[7], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                Double.parseDouble(f[3]), Double.parseDouble(f[4]), Double.parseDouble(f[5]));
    }

    private static void writeReport(String path, Path modelPath, List<RunResult> results,
                                    int nCtx, int nPredict) throws IOException {
        double totalSeconds = results.stream().mapToDouble(r -> r.totalSeconds).sum();
        int totalTokens = results.stream().mapToInt(r -> r.outputTokens).sum();
        double avgTps = results.stream().mapToDouble(r -> r.tokensPerSecond).average().orElse(0);
        double minTps = results.stream().mapToDouble(r -> r.tokensPerSecond).min().orElse(0);
        double maxTps = results.stream().mapToDouble(r -> r.tokensPerSecond).max().orElse(0);
        double p95 = percentile(results.stream().mapToDouble(r -> r.tokensPerSecond).sorted().toArray(), 0.95);
        long failures = results.stream().filter(r -> r.outputTokens == 0 || r.response.isEmpty()).count();

        StringBuilder md = new StringBuilder();
        md.append("# GPT4All JavaCPP 真实推理压测报告\n\n");
        md.append("- 日期: ").append(java.time.LocalDateTime.now()).append('\n');
        md.append("- 绑定: org.bytedeco:gpt4all:0.5.0-1.5.14 (JavaCPP 1.5.14)\n");
        md.append("- 模型: `").append(modelPath).append("`\n");
        md.append("- 对话数: ").append(results.size()).append(" 条不同中文问题\n");
        md.append("- 参数: n_ctx=").append(nCtx).append(", n_predict=").append(nPredict)
          .append(", temp=0.7, top_k=40, top_p=0.9\n");
        md.append("- 总耗时: ").append(String.format(Locale.ROOT, "%.2f s", totalSeconds)).append('\n');
        md.append("- 总输出 token: ").append(totalTokens).append('\n');
        md.append("- 平均/最低/最高 decode 吞吐: ")
          .append(String.format(Locale.ROOT, "%.2f / %.2f / %.2f tok/s", avgTps, minTps, maxTps)).append('\n');
        md.append("- P95 decode 吞吐: ").append(String.format(Locale.ROOT, "%.2f tok/s", p95)).append('\n');
        md.append("- 空输出失败数: ").append(failures).append("\n\n");
        md.append("| # | 问题 | 输出 token | 首 token (s) | 总耗时 (s) | decode (tok/s) | 回答摘要 |\n");
        md.append("|---:|---|---:|---:|---:|---:|---|\n");
        for (RunResult r : results) {
            String q = r.question.replace("|", "\\|");
            String a = r.response.replace('\n', ' ').replace("\r", "").replace("|", "\\|");
            if (a.length() > 60) a = a.substring(0, 60) + "…";
            md.append(String.format(Locale.ROOT, "| %d | %s | %d | %.3f | %.2f | %.2f | %s |%n",
                    r.index, q, r.outputTokens, r.firstTokenSeconds, r.totalSeconds, r.tokensPerSecond, a));
        }
        Path out = Paths.get(path).toAbsolutePath();
        Files.createDirectories(out.getParent());
        Files.write(out, md.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("report=" + out);
    }

    private static double percentile(double[] sorted, double q) {
        if (sorted.length == 0) return 0;
        int idx = (int) Math.ceil(q * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }

    private static void printSummary(List<RunResult> results) {
        double total = results.stream().mapToDouble(r -> r.totalSeconds).sum();
        int tokens = results.stream().mapToInt(r -> r.outputTokens).sum();
        double avg = results.stream().mapToDouble(r -> r.tokensPerSecond).average().orElse(0);
        System.out.printf("SUMMARY conversations=%d tokens=%d totalSeconds=%.2f avgDecodeTps=%.2f%n",
                results.size(), tokens, total, avg);
    }

    private static final class RunResult {
        final int index;
        final String question;
        final String response;
        final int promptTokens;
        final int outputTokens;
        final double firstTokenSeconds;
        final double totalSeconds;
        final double tokensPerSecond;

        RunResult(int index, String question, String response, int promptTokens, int outputTokens,
                  double firstTokenSeconds, double totalSeconds, double tokensPerSecond) {
            this.index = index;
            this.question = question;
            this.response = response;
            this.promptTokens = promptTokens;
            this.outputTokens = outputTokens;
            this.firstTokenSeconds = firstTokenSeconds;
            this.totalSeconds = totalSeconds;
            this.tokensPerSecond = tokensPerSecond;
        }
    }
}
