# On-device semantic retrieval stack (Android, offline): feasibility and evaluation methodology

Research note, 2026-12-15. Scope: multilingual embedder (~300–600M) + optional cross-encoder reranker + optional ~4B LLM for query expansion, over a personal library of tens of thousands to a few million passages, on 6–16 GB arm64 Android phones. Plus how to measure quality with a 30–100 question gold set.

**Method caveat (read first):** In this session, direct page fetches were blocked (huggingface.co, developers.google.com, arxiv.org and others were unreachable), so findings below come from web-search result excerpts of those pages. Each figure links to the page the excerpt came from. Numbers should be re-checked on the source page before being written into a decision document. **No published, reproducible phone measurement was found for per-passage embedding latency of BGE-M3 / multilingual-e5 / Qwen3-Embedding / EmbeddingGemma on a named Snapdragon/Tensor phone, nor for reranker per-pair latency on a phone.** Those must be measured in-app (method given below).

## Runtimes and measured latency/memory (embedder, reranker, quantization)

### Takeaway
All three runtime paths can in principle run a ~300M multilingual embedder offline (llama.cpp GGUF, ONNX Runtime Android, LiteRT/MediaPipe/AI Edge RAG SDK), and llama.cpp supports rerank pooling including Qwen3-Reranker, but published phone numbers are almost entirely vendor best-case figures (EmbeddingGemma "<15 ms / 256 tokens on EdgeTPU", "<200 MB RAM"). Quantization to Q8/int8 is near-lossless; Q4 is usable for embeddings but must be checked on the own gold set. Plan on measuring latency per device class rather than trusting published numbers.

### Cited Findings
**Runtimes**
- llama.cpp added reranking in PR #9510 ("rank" pooling type + server rerank endpoint; initial Jina reranker support). — [llama.cpp commit mirror](https://cdn04132025.gitlink.org.cn/replica/llama.cpp/commit/f4d2b8846a6b34419ff9e9491aee6cd95e444bfc)
- Qwen3 rerankers in llama.cpp: tested via PR #14029 in 2025 (merge path not confirmed from source); a later release note says llama.cpp "now allows RANK pooling batch splitting for causal LLM rerankers (ie. Qwen3 and Qwen3-VL) (#28876)"; Qwen3-VL reranker fix in PR #20332 (merged). — [r/LocalLLaMA thread](https://redlib.ssps.io/r/LocalLLaMA/comments/1l8h95q/how_does_one_get_the_new_qwen3_reranking_models), [newreleases.io b11223](https://newreleases.io/project/github/ggml-org/llama.cpp/release/b11223), [semanticdiff PR #20332](https://app.semanticdiff.com/gh/ggml-org/llama.cpp/pull/20332/overview)
- Pitfall: older Qwen3-Reranker-0.6B GGUF conversions give all scores near zero (missing classification head / rank metadata); reconverting with a newer llama.cpp fixes it. Run with `--reranking --pooling rank --embedding`. — [cicaba/Qwen3-Reranker-0.6B-GGUF-llamacpp-fixed](https://huggingface.co/cicaba/Qwen3-Reranker-0.6B-GGUF-llamacpp-fixed), [Voodisss GGUF](https://huggingface.co/Voodisss/Qwen3-Reranker-0.6B-GGUF-llama_cpp)
- BGE-reranker-v2-m3 (XLM-R encoder with classification head) is reported to use the same classification-head path in llama.cpp (secondary source, not verified against repo). — [instagit guide](https://instagit.com/ggml-org/llama.cpp/how-to-implement-reranking-models-for-search-applications)
- Qwen3-Embedding-0.6B GGUFs (incl. Q4_K_M) are published with llama.cpp instructions; no speed numbers on the cards. — [Mungert/Qwen3-Embedding-0.6B-GGUF](https://huggingface.co/Mungert/Qwen3-Embedding-0.6B-GGUF), [smarttasks GGUF](https://huggingface.co/smarttasks/Qwen3-Embedding-0.6B-GGUF)
- llama.cpp embedding server usage example: `llama-server -m model.gguf --embedding --pooling cls -ub 8192`; `llama-bench` is the tool for measuring. — [llama.cpp in Android Studio sources](https://android.googlesource.com/platform/external/ggml-org/llama.cpp/+/refs/tags/studio-2026.1.1)
- Jina on decoder-only embedding GGUFs: ~4000 tokens/s for a 3B embedding model on an L4 GPU "is probably as fast as you'll get with llama.cpp" (desktop GPU, indicates decoder-embedder cost is high). — [Jina: optimizing GGUFs for decoder-only embedding models](https://jina.ai/news/optimizing-ggufs-for-decoder-only-embedding-models)
- Google AI Edge RAG SDK (Android, `com.google.ai.edge.localagents:localagents-rag`, 0.1.0 in snippet): sample defaults to on-device Gecko embedder (`Gecko_256_f32.tflite` + `sentencepiece.model`) and `SqliteVectorStore` (persistent); `DefaultVectorStore` is in-memory. — [AI Edge RAG guide for Android](https://developers.google.com/edge/mediapipe/solutions/genai/rag/android)
- MediaPipe Tasks is adding EmbeddingGemma 2 support to the Embedder and Semantic Retriever (interface to RAG SDK). — [Google Developers Blog: EmbeddingGemma 2 at the edge](https://developers.googleblog.com/en/google-ai-edge-with-embeddinggemma-2/)
- Qwen3-Reranker-0.6B has a LiteRT community port "re-authored to run entirely on the LiteRT CompiledModel GPU (ML Drift)"; no phone latency listed. — [litert-community/Qwen3-Reranker-0.6B-LiteRT](https://huggingface.co/litert-community/Qwen3-Reranker-0.6B-LiteRT)
- ONNX Runtime: a BGE-M3 int8 ONNX export exists ([gpahal/bge-m3-onnx-int8](https://huggingface.co/gpahal/bge-m3-onnx-int8)); a paper benchmarked ONNX Runtime Android 1.19, CPU EP, 4 threads, dynamic W8A8 int8 on a OnePlus with Snapdragon 8 Gen 3, but for non-embedding models. — [arXiv 2610.07466](https://arxiv.org/pdf/2610.07466)

**Latency / memory numbers found (none is a clean phone measurement of a multilingual 300–600M embedder)**
- EmbeddingGemma (308M): "<15 ms embedding inference time (256 input tokens) on EdgeTPU"; "sub-200MB" RAM with QAT. Vendor claim, EdgeTPU (Pixel accelerator), not phone CPU/GPU. — [Google Developers Blog: Introducing EmbeddingGemma](https://developers.googleblog.com/en/introducing-embeddinggemma/)
- EmbeddingGemma 2 reported at 8–42 ms per text embedding on Android and iPhone (secondary magazine article; page could not be opened to see devices). — [GenAI Magazine](https://thegenaimagazine.com/embeddinggemma-2-on-device-phone-latency-benchmarks)
- Desktop CPU, no batching: BGE-M3 / E5-large / mE5-L query latency ~31 ms (1024-dim, not int8, not a phone). — [arXiv 2605.23618](https://arxiv.org/pdf/2605.23618)
- e5-base-v2 on server CPU: 50 ms → 15 ms with int8 quantization + ONNX graph optimization (~3x). — [Nixiesearch on Medium](https://medium.com/nixiesearch/how-to-compute-llm-embeddings-3x-faster-with-model-quantization-25523d9b4ce5)
- Snapdragon X Elite (laptop NPU) on-device RAG: embedding dominates pipeline time (86% NPU, 98% CPU); ~15.2 chunks/s NPU vs ~1.7 chunks/s CPU (snippet garbled — treat cautiously). — [arXiv 2606.11257](https://arxiv.org/html/2606.11257v1)
- Rerankers, desktop CPU (i7-14700K, fp32, 8 threads), 50 candidates per query: bge-reranker-v2-m3 17.4 s/query, Qwen3-Reranker-0.6B 35.8 s/query (≈350 ms and ≈720 ms per pair; per-pair is arithmetic). — [Nostrano, arXiv 2612.08384](https://arxiv.org/pdf/2612.08384)
- A 4-bit 0.6B cross-encoder reranking 20 candidates: 5,754 ms and 1,184 MB peak on a Mac Mini. — [GRATING, arXiv 2510.15620](https://arxiv.org/html/2510.15620v1)

**Quantization effect on quality**
- EmbeddingGemma model card lists Q8_0 and Q4_0 variants at 768-d with MTEB scores "close to" full precision (exact numbers not in excerpt). — [EmbeddingGemma model card](https://ai.google.dev/gemma/docs/embeddinggemma/model_card)
- An MLX Q4–Q8 sweep on embedding models: retrieval stayed 24/24 while the embedding vectors themselves changed — retrieval rank is more robust than raw vectors. — [HF community blog (TiGa-RCE)](https://huggingface.co/blog/TiGa-RCE/embedding-quantization-retrieval-vs-representation)

### Inferences
- On mid-range phones (Snapdragon 7-class, 6–8 GB) the realistic default is a ~300M encoder (EmbeddingGemma-300M or multilingual-e5-base/BGE-M3-class quantized) at Q8/int8; ~600M decoder embedders (Qwen3-Embedding-0.6B) roughly double compute and use last-token pooling over a causal model — likely too slow for bulk indexing of millions of passages on mid-range devices.
- Reranking: using desktop numbers (~350–720 ms/pair on fast x86 CPU, fp32), a phone CPU rerank of 50 candidates would plausibly take tens of seconds; reranking only 10–20 candidates, quantized, and/or on GPU is required. Treat reranker as an opt-in "deep" mode on flagships until measured.
- Mixing runtimes costs APK size and memory; if LiteRT-LM is already the LLM engine (the app already has a LiteRT-LM GPU engine), LiteRT/MediaPipe Embedder with EmbeddingGemma keeps one runtime family.

### Gaps
- No primary-source phone measurement (named device, sequence length, threads) of per-passage embedding latency for BGE-M3, mE5, Qwen3-Embedding or EmbeddingGemma on Snapdragon 8 Gen 2/3, 7-series or Tensor.
- No phone measurement of reranker per-pair latency.
- Exact Q8 vs Q4 retrieval-score deltas from the EmbeddingGemma card were not visible in excerpts.
- How the app should measure it: run a fixed set (e.g. 200 passages of 256 tokens, 50 queries of ~20 tokens) through each candidate model, log p50/p95 per passage, peak PSS (`Debug.getPss`/`dumpsys meminfo`), thermal state, with batch 1 and batch 8–32; report device model + SoC + runtime version.

## Indexing cost, vector storage/quantization, and index structure (brute-force vs HNSW)

### Takeaway
Storage is manageable if vectors are compressed: 1M passages × 768-d is 3.07 GB float32, 768 MB int8, 96 MB binary; with Matryoshka 256-d it is 256 MB int8 / 32 MB binary. Binary/int8 + float rescoring keeps ~92–97% of quality; Matryoshka 768→256 costs ~1.5 MTEB points for EmbeddingGemma. Brute force is fine up to ~100k vectors; at 1–5M a binary first pass (or HNSW) is needed. The dominant cost is embedding time, not the index: 100k passages likely takes tens of minutes to hours per device class, so background, resumable indexing is mandatory.

### Cited Findings
- HF/mixedbread "Embedding Quantization": binary quantization with rescoring retains ~96% of retrieval performance while cutting memory/disk 32x and speeding retrieval up to 32x; without rescoring ~92.5%. Int8 can also be rescored; calibration dataset strongly influences int8 buckets. — [HF blog: Binary and Scalar Embedding Quantization](https://huggingface.co/blog/embedding-quantization), [sbert.net Embedding Quantization](https://sbert.net/examples/applications/embedding-quantization)
- Int8 (mxbai-embed-large-v1): 25% of size, MTEB Retrieval 52.79 = 97% of float. — [summary via HF blog / gwern mirror](https://gwern.net/doc/www/emschwartz.me/1b30ffe8489823187da01e9caed63dbdb81a491b.html)
- Tom Aarsen: 25–45x retrieval speedups keeping 96% performance (binary + rescore). — [HF post](https://huggingface.co/posts/tomaarsen/376887867127881)
- HAKARI-Bench (2026): int8 nearly equal to float; int8+rescore practically identical to float. — [arXiv 2606.22778](https://arxiv.org/pdf/2606.22778)
- EmbeddingGemma MRL: MTEB Multilingual v2 mean 61.15 (task) / 54.31 (task type) at 768-d vs 59.68 / 53.01 at 256-d (≈1.5 point drop); card says truncate then re-normalize; Google claims up to 6x vector storage reduction "with minimal quality degradation". — [EmbeddingGemma docs/model card](https://ai.google.dev/gemma/docs/embeddinggemma)
- sqlite-vec v0.1.6 (desktop, 384-d, k=10): 10k vectors — float32 3.55 ms, int8 3.93 ms, bit 0.27 ms; 100k vectors — float32 38.73 ms, int8 39.08 ms, bit 1.96 ms (int8 gave no speedup; bit ~20x faster). — [SimpleVecDB benchmarks](https://coderdayton.github.io/SimpleVecDB/benchmarks)
- sqlite-vec full scan, 100k × 384 float32 on Apple M1 Pro: 67.84 ms. — [Marco Bambini, "The State of Vector Search in SQLite"](https://marcobambini.substack.com/p/the-state-of-vector-search-in-sqlite)
- sqlite-vec supports float, int8 and binary (1 bit/dim) vectors in `vec0` tables; it is brute-force (no ANN graph). — [sqlite-vec README](https://cdn.jsdelivr.net/npm/@photostructure/sqlite-vec@1.2.0/README.md)
- USearch (HNSW) has mobile use: expo-vector-search wraps it via C++ JSI on Android and notes Android builds lacked arch-specific SIMD, widening the F32/Int8 speed gap; USearch supports `--i8quant`. — [expo-vector-search](https://awesome.ecosyste.ms/projects/github.com%2Fmensonones%2Fexpo-vector-search), [usearch benchmarks doc](https://docs.rs/crate/usearch/2.1.2/source/docs/benchmarks.md)
- EdgeVDB (324 KB vector DB) benchmarks inside an Android app, lists USearch as a compact graph index with mobile bindings; MobileRAG proposes memory/energy-efficient on-device index for RAG (results not visible in excerpts). — [EdgeVDB arXiv 2612.07423](https://arxiv.org/pdf/2612.07423), [MobileRAG arXiv 2507.01079](https://arxiv.org/pdf/2507.01079)
- kromus: pure-Kotlin HNSW with Int8 option (~4x memory saving). — [klibs.io kromus](https://klibs.io/project/kormium/kromus)
- Embedding dominates on-device RAG pipeline time (86–98%). — [arXiv 2606.11257](https://arxiv.org/html/2606.11257v1)

### Inferences (arithmetic, not measurements)
- Storage per 1M passages: 768-d float32 3.07 GB; int8 768 MB; binary 96 MB; 256-d int8 256 MB; 256-d binary 32 MB. At 5M passages, only binary or 256-d int8 fits comfortably on a phone; keep float/int8 only for rescoring top candidates (can be read from disk).
- Brute-force scan scales linearly: sqlite-vec desktop 100k float ≈ 40 ms → 1M ≈ 0.4 s desktop, likely 1–2 s on a mid-range phone; bit scan 100k ≈ 2 ms → 1M ≈ 20 ms desktop. Recommended two-stage: binary (Hamming) top ~200–400 over all vectors → int8/float rescore → optional rerank top 10–20. This avoids HNSW build cost and RAM (HNSW graph links add memory per vector and graph build is slow on phones) up to ~1–5M.
- Indexing time for 100k passages = 100k × per-passage latency: at 15 ms (EdgeTPU best case) ≈ 25 min; at 50 ms ≈ 83 min; at 200 ms (plausible mid-range CPU for 256-token passages with a 300M model) ≈ 5.5 h. 1M passages is therefore a multi-night job on mid-range devices: needs WorkManager with charging/idle constraints or a foreground service (dataSync type), checkpointing per book, and a visible progress counter.
- Matryoshka 256-d + binary is a reasonable default for the first-pass index; store 768-d int8 for rescoring if storage permits.

### Gaps
- No sqlite-vec / usearch / ObjectBox numbers at 1–5M vectors on an Android phone.
- No measured on-phone indexing throughput (passages/hour) for any multilingual embedder.
- Recall impact of binary quantization specifically for Arabic/Turkish cross-lingual retrieval is unknown; must be measured on own gold set.

## LLM query expansion latency (~4B, LiteRT-LM GPU)

### Takeaway
On a current flagship GPU, Gemma 4 E4B via LiteRT-LM does ~1,300 tok/s prefill and ~22 tok/s decode (up to ~49 with speculative/MTP decoding), so a ~300-token prompt + 30 output tokens is roughly 1.5–2.5 s. On Gemma 3n E4B (S25 Ultra GPU) ~3–4 s; on CPU-only or mid-range devices expect ~5–10+ s. Query expansion is affordable as an optional step on flagships, but must not block the first (embedding/lexical) results.

### Cited Findings
- Gemma 4 E4B LiteRT-LM, Samsung S26 Ultra GPU: 1,293 prefill tok/s, 22.1 decode tok/s, TTFT 0.8 s (1024 prefill, 256 decode, 2048 context). — [litert-community/gemma-4-E4B-it-litert-lm](https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm), [LiteRT-LM Gemma 4 page](https://developers.google.com/edge/litert-lm/models/gemma-4)
- Gemma 4 E4B CPU: 195 prefill / 18 decode tok/s, TTFT 5.3 s (device not given in excerpt). — [DEV Community guide](https://dev.to/rahul_patwa_f99f19cd1519b/gemma-4-on-android-complete-developer-guide-to-on-device-ai-f5b)
- Speculative decoding (MTP) raises E4B decode from ~22 to up to ~49 tok/s on S26 Ultra GPU; MTP paper: 21.6 → 47.1 tok/s (2.18x) on code-heavy prompts. — [AlphaSignal](https://alphasignal.ai/model/google-s-gemma-4-e4b-doubles-mobile-ai-speed-to-49-tokens-per-second), [arXiv 2611.25813](https://arxiv.org/pdf/2611.25813)
- Regression: LiteRT-LM 0.18.0-a made Adreno GPU prefill ~2.5x slower for Gemma 4 E4B (2,489-token prompt ~12 s vs ~4.5 s in 0.17.1-a) on Galaxy S26 Ultra; decode unchanged. — [flutter_edge_ai issue #991](https://github.com/DenisovAV/flutter_edge_ai/issues/991)
- Gemma 3n E4B preview, S25 Ultra GPU, dynamic int4: 446 prefill / 16.1 decode tok/s (4096 KV, 1024 prefill, 256 decode); S24 Ultra CPU: 73.5 prefill / 9.2 decode. — [google/gemma-3n-E4B-it-litert-preview](https://huggingface.co/google/gemma-3n-E4B-it-litert-preview), [gemma-3n-E4B-it-litert-lm](https://huggingface.co/google/gemma-3n-E4B-it-litert-lm)
- Snapdragon 8 Gen 1 (SM8450) NPU community build of Gemma 4 E4B: ~390 tok/s prompt, 9–11 tok/s decode. — [assassinshadow HF](https://huggingface.co/assassinshadow/Gemma-4-E4B-it-text-SM8450-LiteRT-LM-NPU)
- Mid-range: a developer reports Gemma 4 E2B at 5–7 tok/s on CPU on an unnamed mid-range phone; vendor-style (unsourced) table estimates 3B Q4 on Snapdragon 7 Gen 3 at 7–14 tok/s decode. — [DEV Community](https://dev.to/baiju_rajyaguru_a70384dfd/i-ran-gemma-4-on-a-mid-range-android-phone-heres-what-actually-happened-40ge), [Ertas blog](https://www.ertas.ai/blog/llm-android-benchmarks-snapdragon-tensor)

### Inferences (arithmetic)
- 300-token prompt + 30 output tokens: Gemma 4 E4B S26 Ultra GPU ≈ 0.23 s prefill + 1.4 s decode (≈0.6 s with MTP) ≈ 1–2 s plus warm-up; Gemma 3n E4B S25 Ultra GPU ≈ 0.7 + 1.9 ≈ 2.6 s; S24 Ultra CPU (3n) ≈ 4.1 + 3.3 ≈ 7.4 s; Gemma 4 CPU ≈ 1.5 + 1.7 ≈ 3+ s plus long TTFT. Mid-range CPU at 5–7 tok/s decode: 30 tokens ≈ 4–6 s decode alone.
- Model load (cold start) is excluded from those figures; the engine should stay warm while the search screen is open.
- 30 Arabic tokens may be fewer words than expected (Arabic tokenizes into more tokens/word on many tokenizers) — measure output token count on real prompts.
- Pin the LiteRT-LM version and re-benchmark on upgrade (regression above).

### Gaps
- No LiteRT-LM GPU numbers for Snapdragon 7-series or Tensor G3/G4 for E4B; no Pixel rows found.
- Memory footprint of E4B on GPU (the 3n preview card row shows ~4–5.5 GB-class numbers, column meaning not confirmed) and coexistence with an embedder on 6–8 GB phones is unverified.

## Evaluation: gold set, metrics, JVM and on-device runs

### Takeaway
Use BEIR/MIRACL-style practice scaled down: a frozen query set (30–100 Turkish questions) with passage-level qrels (graded 0/1/2), separate Turkish-answer and Arabic-answer subsets, and report Recall@10/@50 (does the candidate set contain the answer), MRR@10, nDCG@10, plus "answer-sentence hit@1" and per-language Recall@10. Run one deterministic JVM test over fixed fake data (regression gate) and a separate on-device instrumented run over real books (quality measurement), never mixing the two.

### Cited Findings
- BEIR standardizes on nDCG@10 and Recall@100 for all datasets and macro-averages across datasets; evaluates zero-shot (no in-domain training). — [BEIR, arXiv 2104.08663](https://arxiv.org/pdf/2104.08663)
- BEIR warns of strong lexical bias in some datasets because lexical models were used in annotation/creation; BM25 is a robust zero-shot baseline; reranking and late interaction score best but at high compute cost. — [BEIR, arXiv 2104.08663](https://arxiv.org/pdf/2104.08663)
- Reproducible reference models and official leaderboard for BEIR. — [Resources for Brewing BEIR, arXiv 2306.07471](https://arxiv.org/pdf/2306.07471)
- MIRACL: 18 languages incl. Arabic, passage-level human relevance judgments on Wikipedia; Arabic has 2,896 dev queries with 29,197 judgments (≈10 judged passages per query). — [MIRACL, TACL 2023](https://preview.aclanthology.org/fix_video/2023.tacl-1.63.pdf), [arXiv 2210.09984](https://arxiv.org/pdf/2210.09984)
- MIRACL evaluation: retrieve top 100, compute nDCG@10 (`ndcg_cut.10`) and Recall@100 (`recall.100`) with trec_eval against qrels. — [Anserini MIRACL regression docs](https://github.com/Andrwyl/anserini/blob/master/docs/regressions/regressions-miracl-v1.0-fr.md)
- MIRACL Arabic dev nDCG@10: BM25 0.481, mDPR+BM25 hybrid 0.673 — hybrid lexical+dense clearly beats lexical alone. — [Evaluating Embedding APIs for IR, arXiv 2305.06300](https://arxiv.org/pdf/2305.06300)
- MIRACL judgments were pooled from BM25, mDPR and ColBERT results, so systems unlike the pool can be under-credited (unjudged ≠ irrelevant). — [arXiv 2302.07010](https://arxiv.org/pdf/2302.07010)

### Inferences (recommended method for this app)
- **Gold set construction:** 30–100 Turkish questions written by the user/editor, each with qrels pointing to (book id, page, passage id, optional sentence offsets) in the app's own passage IDs; grade 2 = contains the answer sentence, 1 = relevant context. Tag each query with target language of answer (TR, AR, both) and type (term lookup, concept, paraphrase, ayah/hadith reference). Aim for ≥20 queries whose answer is only in Arabic books so Arabic Recall@10 is not dominated by noise. Freeze the set and version it; never tune thresholds on the same queries you report (split e.g. 60/40 dev/test or rotate).
- **Pooling to reduce MIRACL-style bias:** for each query, judge the union of top-10 from lexical (FTS), dense, and dense+rerank; record unjudged hits separately (report "judged@10" share) so a new model isn't penalized for finding unjudged-but-correct passages.
- **Metrics:** Recall@10 and Recall@50 (candidate-set coverage; decides whether reranking can help), MRR@10 (first correct answer position — matches a "first card" UI), nDCG@10 with grades, answer-sentence hit@1 (top card's highlighted sentence overlaps a grade-2 sentence), and per-language Recall@10 (TR→AR). With 30–100 queries one query ≈ 1–3 points, so report bootstrap or at least per-query win/loss counts, not only means.
- **JVM unit test:** small synthetic corpus (fake Turkish/Arabic passages, no real book text — per project rules), a deterministic fake embedder (e.g. hashed bag-of-roots vectors) or precomputed fixed vectors stored as test resources; asserts metric code correctness on hand-computed cases and acts as regression threshold for ranking logic (fusion, quotas, thresholds). It measures pipeline logic, not model quality.
- **On-device eval:** instrumented test or hidden debug screen that loads the gold file from user storage (not the repo), runs all queries against real installed books per configuration (lexical only / dense / hybrid / +rerank / +LLM expansion, Q8 vs Q4, 768 vs 256 vs binary), writes a CSV of per-query ranks + latency + device info. Compare configs on same device; repeat on at least one mid-range and one flagship.
- An offline LLM judge is optional and should only pre-sort candidates for a human; per project rules model output is never treated as ground truth.

### Gaps
- No published Turkish→Arabic cross-lingual retrieval benchmark found for classical Islamic texts; general multilingual (MIRACL/MTEB) scores may not transfer to classical Arabic.
- Statistical guidance for very small gold sets (30–100 queries) was not sourced here; bootstrap/paired tests are standard IR practice but no citation collected.
