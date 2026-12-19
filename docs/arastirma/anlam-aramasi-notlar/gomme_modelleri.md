# Gömme (embedding) modelleri: Türkçe sorgu → Türkçe + klasik Arapça (fıkıh) belgeler, cihazda çevrimdışı

Research date: 2026-12-15. Method note: in this session `huggingface.co` and `arxiv.org` could NOT be fetched directly (DNS blocked by the session network allowlist); all numbers below come from web-search result snippets of those pages (and others). Treat per-number column alignment as "likely" where flagged. Anything not confirmed by a source is in Gaps, even if commonly known.

## 1. Candidate specs (params, size, seq length, dim/Matryoshka, license, GGUF/ONNX)

### Takeaway
Within ~600M params the realistic, permissively licensed candidates are BGE-M3 (568M, MIT per common knowledge – unverified here), Qwen3-Embedding-0.6B (Apache-2.0, official GGUF), Arctic-embed-l-v2.0 (~303M non-embedding), granite-embedding-311m-multilingual-r2 (Apache-2.0, Matryoshka, 32K ctx) and EmbeddingGemma-300m (Gemma Terms). jina-embeddings-v3 is effectively excluded: CC-BY-NC-4.0 (paid licence for commercial on-prem). Small tier (<300M): granite-embedding-97m-multilingual-r2 (Apache-2.0) and multilingual-e5-small.

### Cited Findings
- **EmbeddingGemma-300m**: encoder-only model derived from a 300M Gemma 3 decoder, distilled from Gemini Embedding; arXiv 2509.20354 (Sept 24 2025, v3 Nov 1 2025) — [arXiv 2509.20354](https://arxiv.org/abs/2509.20354)
- EmbeddingGemma ranks 8th overall on MTEB(Multilingual, v2), "17 places above the second-best sub-500M model" (per paper v1 text) — [arXiv 2509.20354v3](https://arxiv.org/html/2509.20354v3)
- EmbeddingGemma prompts: query `task: search result | query: {content}`; document `title: {title | "none"} | text: {content}`; other task phrases e.g. "question answering", "fact checking" — [Google EmbeddingGemma model card](https://ai.google.dev/gemma/docs/embeddinggemma/model_card?hl=en)
- EmbeddingGemma license = Gemma Terms of Use; distributions (other than hosted service) must be accompanied by a "Notice" file pointing to the terms; page last modified 2026-04-01 — [Gemma Terms of Use](https://ai.google.dev/gemma/terms?hl=tr)
- An "EmbeddingGemma 2" exists by late 2026; Google's Sentence Transformers guide says its activations are incompatible with float16 (use bf16/fp32) — [Google guide](https://ai.google.dev/gemma/docs/embeddinggemma/inference-embeddinggemma-with-sentence-transformers?hl=en). A Turkish-tokenizer model built on EmbeddingGemma-2 (~744M total params) exists (figures unverified) — [alibayram/embeddingmagibu2-retrieval](https://huggingface.co/alibayram/embeddingmagibu2-retrieval)
- **Qwen3-Embedding-0.6B**: official GGUF repo, Apache-2.0; run llama.cpp `llama-server --embedding --pooling last` — [Qwen3-Embedding-0.6B-GGUF README](https://huggingface.co/Qwen/Qwen3-Embedding-0.6B-GGUF/raw/main/README.md). Queries use `Instruct: {task}\nQuery: {q}`; documents need no instruction — [HF discussion #42](https://huggingface.co/Qwen/Qwen3-Embedding-0.6B/discussions/42). Family top: 8B scored 70.58 on MTEB multilingual (June 5 2025) — [GGUF README](https://huggingface.co/Qwen/Qwen3-Embedding-0.6B-GGUF/raw/main/README.md). Some community repacks carry different licenses (e.g. CC BY 4.0) — [alst10 repack](https://huggingface.co/alst10/Qwen3-Embedding-0.6B)
- **Arctic-embed 2.0** (COLM 2025): m-v2.0 ≈113M non-embedding params (305M total), 768-d; l-v2.0 ≈303M, 1024-d — [arXiv 2412.04506](https://arxiv.org/pdf/2412.04506); [HF m-v2.0 card](https://huggingface.co/Snowflake/snowflake-arctic-embed-m-v2.0)
- **granite-embedding-311m-multilingual-r2**: ModernBERT, 768-d, Matryoshka, 200+ languages, 32,768-token context, Apache-2.0; **granite-embedding-97m-multilingual-r2**: pruned from 311M (22→12 layers, vocab 262K→180K), 384-d, Apache-2.0 — [IBM HF blog](https://huggingface.co/blog/ibm-granite/granite-embedding-multilingual-r2); [arXiv 2605.13521](https://arxiv.org/html/2605.13521v2)
- **jina-embeddings-v3**: ~570–572M params, 1024-d truncatable to 768/512/256/128/64/32, license CC-BY-NC-4.0; on-prem commercial license fee $1,000 per 3 months (Oct 2024 terms) — [Jina model page](https://jina.ai/en-US/models/jina-embeddings-v3/); [Jina commercial terms](https://jina.ai/COMMERCIAL-LICENSE-TERMS.pdf)
- jina-embeddings-v5-text-small (Feb 18 2026) is 677M params — [HF card](https://huggingface.co/jinaai/jina-embeddings-v5-text-small)
- Params per WebFAQ paper: gte-multilingual-base 305M, multilingual-e5-large-instruct 560M, jina-v3 572M — [arXiv 2502.20936](https://arxiv.org/pdf/2502.20936)
- BGE-M3: 568M params, 8K context (as listed in TR-TEB) — [TR-TEB, LREC 2026](https://aclanthology.org/2026.lrec-1.862.pdf)
- **Bekko Embedding** (July 2026): bekko-embedding-v1-a8m, <8M active params, 56.2 nDCG@10 on MMTEB Multilingual v2 Retrieval, claimed above mE5 family and BGE-M3; fastest on CPU and Raspberry Pi 5 in their comparison (single, very new, vendor-authored source) — [arXiv 2607.25180](https://arxiv.org/abs/2607.25180v1)

### Inferences
- License ranking for an app where user side-loads files: Apache-2.0 (Qwen3, Granite) / MIT (BGE-M3, mE5 – verify) are cleanest; Gemma Terms is redistributable with Notice + use-policy pass-through; jina-v3 is not acceptable without a paid licence.
- Since the user side-loads model files, file-size and RAM matter more than redistribution: at Q8, a ~300M model is ~300–350 MB, a ~600M model ~600–650 MB (rule of thumb ~1 byte/param; not from a source).

### Gaps
- Exact file sizes (fp16/int8/Q4 GGUF/ONNX) could not be verified — HF not fetchable.
- multilingual-e5-small/base/large specs (commonly: 118M/278M/560M, 384/768/1024-d, 512 tokens, MIT), LaBSE (471M, Apache-2.0), paraphrase-multilingual-MiniLM-L12-v2 (118M, 384-d, Apache-2.0), BGE-M3 MIT license, EmbeddingGemma 2048-token context and Matryoshka 768/512/256/128 — all from memory, NOT verified this session.
- llama.cpp support status: Qwen3 (official GGUF, confirmed above) and Gemma-embedding (EmbeddingGemma GGUF is what the app already uses) are known to work; XLM-R-based models (BGE-M3, mE5, Arctic-v2, gte-multilingual) GGUF support and ModernBERT (Granite R2) support in llama.cpp were not verified this session. BGE-M3 sparse/ColBERT heads are not exposed by llama.cpp (unverified; inferred from it only providing pooled embeddings).

## 2. Published cross-lingual / Arabic / Turkish retrieval scores

### Takeaway
No source found reports Turkish→Arabic retrieval specifically. The best available proxies: MKQA (queries in 25 languages → English passages; BGE-M3 dense 75.1 R@100), XOR-Retrieve (EmbeddingGemma 84.14 R@5kt), MIRACL monolingual Arabic, and CLEF (Arctic-v2 out-of-domain). On Turkish retrieval, BGE-M3 and mE5 are the strongest multilingual baselines.

### Cited Findings
- BGE-M3 on MKQA (cross-lingual, avg Recall@100): Dense 75.1; "All" (dense+sparse+multi-vector) 75.5; vs E5-mistral-7b 70.1 — [BGE-M3 paper (FlagEmbedding copy)](https://raw.githubusercontent.com/upstash/FlagEmbedding/master/research/BGE_M3/BGE_M3.pdf); Dense+Sparse 75.3 avg over 25 languages — [Milco, arXiv 2510.00671](https://arxiv.org/pdf/2510.00671)
- EmbeddingGemma: XOR-Retrieve 84.14 Recall@5kt, XTREME-UP 47.72 MRR@10 (column alignment "likely"); Gemini Embedding: 90.42 / 64.33 — [arXiv 2509.20354v3](https://arxiv.org/html/2509.20354v3); [Gemini Embedding arXiv 2503.07891](https://arxiv.org/pdf/2503.07891). XOR-Retrieve = queries in 7 languages vs English passages (Arabic is one of the XOR-TyDi languages; Turkish is not).
- Arctic-embed 2.0: m-v2.0 MIRACL 0.592 / CLEF 0.534; l-v2.0 MIRACL 0.649 / CLEF 0.541; the authors note mE5, mGTE and BGE-M3 do well on MIRACL but noticeably weaker on CLEF (possible MIRACL/Wikipedia overfitting) — [arXiv 2412.04506](https://arxiv.org/pdf/2412.04506). HF card m-v2.0: MIRACL(4) 55.2, CLEF(Focused) 51.7 — [HF card](https://huggingface.co/Snowflake/snowflake-arctic-embed-m-v2.0)
- jina-embeddings-v3: MIRACL 58.90, MKQA 65.63 (as reported in jina-reranker-v3 paper) — [arXiv 2509.25085](https://arxiv.org/html/2509.25085v1). Third-party WebFAQ: jina-v3 best on WebFAQ but outperformed on MIRACL and Mr.TyDi — [arXiv 2502.20936](https://arxiv.org/pdf/2502.20936)
- granite-311m-multilingual-r2: 65.2 MTEB-v2 Retrieval avg (top-3 open <500M); granite-97m: 60.3 MTEB Multilingual Retrieval (another card says 59.6) — [IBM HF blog](https://huggingface.co/blog/ibm-granite/granite-embedding-multilingual-r2)
- Turkish: TR-TEB (LREC 2026) overall BGE-M3 63.76 vs multilingual-e5-large 62.61 (column = overall; retrieval sub-score not isolated) — [TR-TEB](https://aclanthology.org/2026.lrec-1.862.pdf). TR-MTEB (EMNLP 2025 Findings, 26 datasets): multilingual-e5-base most consistent/strongest among tested — [TR-MTEB](https://aclanthology.org/2025.findings-emnlp.471.pdf). MTEB(Turkish) retrieval: mE5 and BGE-M3 lead the category average vs MoganBert-TR — [arXiv 2608.25768](https://arxiv.org/pdf/2608.25768)

### Inferences
- MKQA/XOR measure X→English; the Mehaz case is Turkish→Arabic (non-English pivot) plus Classical Arabic domain shift (fıkıh, harakat). Expect real scores to be well below these benchmarks; CLEF-type out-of-domain gaps (Arctic paper) suggest MIRACL rankings overstate in-domain performance.
- BGE-M3's dense-only MKQA (75.1) vs All (75.5) shows the extra modes add only ~0.4 points cross-lingually.

### Gaps
- No Turkish↔Arabic cross-lingual benchmark found. MKQA per-language Arabic/Turkish rows (BGE-M3 Table, mGTE per-language table) not extractable.
- Qwen3-Embedding-0.6B MMTEB multilingual mean / retrieval score not confirmed (commonly cited ≈64.3 mean — unverified).
- ArabicMTEB / Swan, AraSTEM, Belebele retrieval scores for candidates: not found within the call budget.
- EmbeddingGemma per-language XOR (ar) breakdown not obtained.

## 3. Instruction prefixes, effect of wrong usage, and typical cosine ranges

### Takeaway
Prefixes matter and are model-specific: EmbeddingGemma uses `task: search result | query:` / `title: none | text:`; Qwen3 uses `Instruct:…\nQuery:` on query only; e5 uses `query:`/`passage:` (unverified here). Absolute cosine scales differ per model and per language pair, so fixed global thresholds are unsafe; use rank-based / per-language thresholds.

### Cited Findings
- EmbeddingGemma query/document prompt strings — [Google model card](https://ai.google.dev/gemma/docs/embeddinggemma/model_card?hl=en)
- Qwen3: queries with `Instruct:`/`Query:` (how the model was trained), documents without — [HF discussion #42](https://huggingface.co/Qwen/Qwen3-Embedding-0.6B/discussions/42); llama.cpp must use `--pooling last` — [GGUF README](https://huggingface.co/Qwen/Qwen3-Embedding-0.6B-GGUF/raw/main/README.md)
- Same sentence with and without harakat gives measurably different vectors in most multilingual models; normalize identically at index and query time (non-peer-reviewed blog, no numbers) — [Noqta blog 2026](https://noqta.tn/en/blog/arabic-text-normalization-search-rag-llm-guide-2026)

### Inferences
- Observed 0.18–0.40 (tr→ar) vs 0.5–0.75 (tr→tr) is consistent with a language-gap offset in the embedding space; the right fix is relative ranking (e.g., top-k per language, or a quota as the app already does in 1.23.1) or per-language calibrated thresholds, not a single cosine cut.
- Verify the app sends EmbeddingGemma the exact document prefix `title: none | text: ` for Arabic passages and the query prefix for questions; mismatched/missing prefixes are a plausible contributor to low tr→ar scores (no source quantifies the cross-lingual penalty).

### Gaps
- No quantitative source found on how much wrong/missing prefixes hurt cross-lingual retrieval (Qwen3 card is commonly said to cite ~1–5% drop without instruction — unverified this session).
- No published "typical cosine range" tables per model.

## 4. Classical Arabic with diacritics (harakat): strip or not?

### Takeaway
No controlled study found comparing retrieval with vs without harakat for embedding models. Practice in recent Arabic RAG work is to strip diacritics for the retrieval index while keeping the original vocalized text for display/generation.

### Cited Findings
- Doha Historical Dictionary RAG (Quran/hadith): diacritics stripped from the retrieval corpus (198,346 docs) to reduce mismatch with undiacritized queries; original diacritized text kept for generation — [arXiv 2603.23972](https://arxiv.org/pdf/2603.23972)
- AraToken: dropping diacritics improves tokenization compression with negligible OOV (Qwen3 tokenizer) — [arXiv 2512.18399](https://arxiv.org/html/2512.18399v1)
- Normalize consistently (harakat, tatweel, alef variants) at both index and query time — [Noqta blog](https://noqta.tn/en/blog/arabic-text-normalization-search-rag-llm-guide-2026)

### Inferences
- Vocalized text fragments into many more subword tokens in most multilingual tokenizers (AraToken's compression result supports this), pushing it away from the mostly-undiacritized pretraining distribution; stripping harakat (plus tatweel, alef normalization) before embedding is low-risk and likely helps. The app already builds a harakat-free index for lexical search (task B), so the same normalized text can be fed to the embedder.
- CA vs MSA: no evidence found; fıkıh vocabulary is closer to MSA than poetry, but domain shift remains.

### Gaps
- No CA-vs-MSA embedding retrieval benchmark found; no numbers on harakat effect. A small in-house test (e.g., 30–50 Turkish questions with known Mughni passages, both with/without harakat) is the only way to measure it.

## 5. Do BGE-M3 sparse / ColBERT modes help cross-lingual or Arabic retrieval?

### Takeaway
Marginally at best for cross-lingual: sparse alone is weak cross-lingually (few shared terms); the hybrid "All" adds only ~0.4 Recall@100 on MKQA over dense.

### Cited Findings
- MKQA avg R@100: Dense 75.1 → All 75.5; paper notes sparse "performs less effectively on its own in cross-lingual scenarios due to limited co-existing terms between different languages" — [BGE-M3 paper](https://raw.githubusercontent.com/upstash/FlagEmbedding/master/research/BGE_M3/BGE_M3.pdf); [Liner review](https://liner.com/review/bge-m3embedding-multilingual-multifunctionality-multigranularity-text-embeddings-through-selfknowledge-distillation)
- Dense+Sparse 75.3 — [Milco arXiv 2510.00671](https://arxiv.org/pdf/2510.00671)

### Inferences
- For Turkish→Arabic, sparse lexical matching is near-useless (different scripts); ColBERT multi-vector costs large storage per token on-device. Not worth it on phone; Arabic→Arabic (Arabic query) lexical search is already handled by the app's own lexical index.

### Gaps
- Monolingual Arabic MIRACL gains of sparse/multi-vector modes for BGE-M3 not extracted.

## 6. Recommendations

### Takeaway
(a) ≤~600M quality: **BGE-M3 (dense only)** or **Qwen3-Embedding-0.6B** — both have the strongest documented multilingual/cross-lingual evidence and permissive licences; Qwen3 has an official GGUF with confirmed llama.cpp usage, making it the lower-integration-risk swap. (b) <300M: keep **EmbeddingGemma-300m** (best documented sub-500M MMTEB rank, already integrated) but fix prompts/normalization/thresholds first; evaluate **granite-embedding-97m-multilingual-r2** (Apache-2.0, 60.3 retrieval) as a low-RAM option for weak phones.

### Cited Findings
- EmbeddingGemma: 8th on MTEB(Multilingual v2), far ahead of other sub-500M models — [arXiv 2509.20354v3](https://arxiv.org/html/2509.20354v3)
- BGE-M3 MKQA dense 75.1 > E5-mistral-7b 70.1 — [BGE-M3 paper](https://raw.githubusercontent.com/upstash/FlagEmbedding/master/research/BGE_M3/BGE_M3.pdf); strongest with mE5 on Turkish retrieval — [arXiv 2608.25768](https://arxiv.org/pdf/2608.25768), [TR-TEB](https://aclanthology.org/2026.lrec-1.862.pdf)
- Qwen3-Embedding-0.6B official GGUF, Apache-2.0 — [GGUF README](https://huggingface.co/Qwen/Qwen3-Embedding-0.6B-GGUF/raw/main/README.md)
- Granite R2 97M/311M, Apache-2.0 — [IBM blog](https://huggingface.co/blog/ibm-granite/granite-embedding-multilingual-r2)
- Arctic-l-v2.0 best CLEF (out-of-domain) in its paper's table — [arXiv 2412.04506](https://arxiv.org/pdf/2412.04506)

### Inferences
- Before switching, do cheap fixes: (1) strip harakat/normalize Arabic before embedding; (2) verify exact EmbeddingGemma prefixes on both sides; (3) replace absolute thresholds with per-language rank/quota or per-language calibrated thresholds. Then run a ~50-question tr→ar gold set on 2–3 models (EmbeddingGemma, Qwen3-0.6B, BGE-M3 or Arctic-l-v2.0) on desktop before shipping.
- Switching the embedder requires re-embedding the whole library (index rebuild) — a migration cost to plan per CLAUDE.md rules.
- jina-v3/v5 excluded for license/size; LaBSE/paraphrase-MiniLM are older sentence-similarity models, generally weaker at QA retrieval (no source checked this session).

### Gaps
- Bekko (<8M active params) claims look very strong but rest on one July-2026 paper; no Arabic/Turkish breakdown or GGUF/ONNX availability verified.
- Actual phone RAM/latency numbers per model not found.
- Re-run with `huggingface.co` and `arxiv.org` allowed in the network settings to fill exact file sizes, Matryoshka dims, and per-language MKQA/MIRACL-ar tables.
