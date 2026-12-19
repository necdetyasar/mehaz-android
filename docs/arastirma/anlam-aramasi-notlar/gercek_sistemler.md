# Real-world cross-lingual / semantic search systems (Islamic texts + general products + Android SDKs)

Method note: 17 tool calls (web search; direct page fetches of arxiv.org and docs.khoj.dev were blocked by this session's network allowlist, so most details below come from search-result snippets of primary pages, not full-text reads). Date: 2026-12-15. Snippet-derived numbers should be re-checked against the full paper before being quoted as final.

## 1. Islamic text systems (Usul.ai, Ansari, Shamela/Turath, OpenITI, Quran.com, Turkish projects)

### Takeaway
No major Islamic search product publishes a detailed retrieval design. The ones with public facts either use a third-party search API plus an LLM over tool calls (Ansari: Kalemat API for Quran/hadith), or a lexical engine with per-language translation indexes (Quran.com: Elasticsearch, language detection over translation indexes). Usul.ai shows that full Shamela + OpenITI indexing with English queries is doable, but it does not document its embedding or chunking design. No Turkish-language Islamic semantic search project was found.

### Cited Findings
- Usul.ai: open-source texts are taken from OpenITI and Turath.io (which includes Shamela data), per the `seemorg/usul-data` repo — [GitHub seemorg/usul-data](https://github.com/seemorg/usul-data)
- Usul.ai, April 2024: the founder described it as "free and open-source", and said it brings AI to "query and search entire book collections or eras" — [X post, Abdellatif, 2024](https://x.com/Abdella6if/status/1783209624356991369). A 2024 snippet said the live version then searched only titles and authors, with embeddings search still to come (snippet only, not verified).
- Usul AI relaunch, Aug 2025: billed as "the world's first AI search-engine grounded in 15,000 Islamic texts", with answers "based on inspectable citations with close to no hallucinations". This is a marketing claim with no published evaluation — [X post, Abdellatif, 2025](https://x.com/Abdella6if/status/1958257775261163608)
- An independent review (ZMO blog) says Usul retrieves from large open-source libraries such as Shamela and OpenITI before it generates an answer — [ZMO blog #18](https://www.zmo.de/en/knowledgetransfer/zmo-blog/18)
- A third-party (low-authority) overview says English natural-language questions work, but that "nuances in translation… rely on user review of originals" — [aimode.in](https://aimode.in/usul-ai/)
- Ansari (open-source Islamic assistant):
  - The README lists `KALEMAT_API_KEY` as required "for Qur'an and Hadith search". It also requires OpenAI for language processing and MongoDB.
  - The CLI `use_tools.py` exposes the tools `quran`, `hadith` and `mawsuah` (fiqh encyclopedia, data in `data/mawsuah/`).
  - The repo says it is no longer maintained; development moved to `iaser-ai/ansari`.
  - Source: [GitHub ansari-project/ansari-backend](https://github.com/ansari-project/ansari-backend)
- Ansari talk slides: the architecture is "GPT-4 + Tool: Qur'an Search + Tool: Hadith Search", with Kalemat API credited. Vectara's founder is credited only for advice. A later talk adds Tafsir bil-ma'thur and says "65% of answers now include citations" — [SlideShare 2023](https://www.slideshare.net/slideshow/ansari-practical-experiences-with-an-llmbased-islamic-assistant/264284588); [SlideShare later talk](https://www.slideshare.net/slideshow/advances-in-ai-assistants-for-enhancing-qur-anic-understanding-the-ansari-chat-journey/283120585)
- Quran.com:
  - The older API used Elasticsearch 5.0.1 (v3 is frozen) — [GitHub quran/quran.com-api](https://www.github.com/quran/quran.com-api)
  - The current v4 search API: "when omitted, we detect probable languages from the query string and search those translation indexes plus English". Matches are highlighted with `<em>`. This is a lexical search over per-language translation indexes; nothing shows it uses embeddings.
  - Source: [Quran.com API docs – search](https://api-docs.quran.com/docs/content_apis_versioned/search)
- Community Quran search projects that combine lexical and semantic search exist (e.g. `ahr9n/quranic-search-v2`). A Tarteel PR for Elasticsearch-based advanced search is unmerged — [GitHub ahr9n/quranic-search-v2](https://github.com/ahr9n/quranic-search-v2)
- An academic Quran semantic search tool trained an embedding model on 30+ Arabic tafsirs to map questions to verses. It notes that embedding-based models have limited interpretability — [arXiv 2311.05120](https://arxiv.org/abs/2311.05120)
- Turkish: no Turkish Quran-translation or hadith semantic search project was found. Turkish embedding models do exist:
  - TurkEmbed4Retrieval — [arXiv 2511.07595](https://arxiv.org/pdf/2511.07595)
  - A Turkish fine-tune of bge-m3 — [HF nezahatkorkmaz/turkce-embedding-bge-m3](https://huggingface.co/nezahatkorkmaz/turkce-embedding-bge-m3)

### Inferences
- The proven Islamic-product pattern keeps the citation fetched from a database by ID and lets the LLM only orchestrate and summarize. Ansari's tool calls return the actual texts. This matches the Me'haz rule that sources come from code and the DB, not the model.
- Quran.com's "detect language → search that translation index + a default" pattern is a cheap, offline-friendly baseline. For Me'haz it would mean searching a Turkish translation index and the Arabic index lexically, then fusing the results.
- Usul shows that a corpus of Shamela/OpenITI scale can serve English questions. Since the design is unpublished, it cannot be copied directly.

### Gaps
- Usul.ai's embedding model, chunking, hybrid design and query translation are undocumented. The `seemorg/usul` repo code was not inspected (fetch blocked).
- Shamela and Turath.io search internals were not found. They are believed to be lexical with root and diacritic normalization, but no source confirmed this.
- Sunnah.com, IslamQA, Thaqalayn, DİB and the TDV İslam Ansiklopedisi search: no implementation documentation was found.
- Kalemat API internals (lexical vs. semantic) are unknown.

## 2. Academic work (Quran QA, IslamicEval, Arabic embeddings, cross-lingual Islamic IR)

### Takeaway
Quran passage retrieval is still hard: the best reported MAP@10 is about 0.31 even with ensembles and cross-encoders. Fine-tuned bi-encoders often beat cross-encoder re-rankers on this data, and dev-set gains often do not carry over to the test set. The one published system built for multilingual Islamic IR (rttl.ai) uses a small XLM-R model trained on Islamic text (tafsir and hadith, 50M words) with cross-lingual alignment, and was built for CPU deployment.

### Cited Findings
- Qur'an QA 2023 Task A (passage retrieval):
  - Overview paper: Malhas, Mansour and Elsayed, ArabicNLP 2023 — [ACL 2023.arabicnlp-1.76](https://aclanthology.org/2023.arabicnlp-1.76)
  - LKAU23 table, bi-encoder vs. cross-encoder re-ranking, MAP: ArabicBERT 0.511 vs. 0.292; AraBERT 0.461 vs. 0.351. The cross-encoders were worse. Whether these are dev or test numbers is unclear — [LKAU23 paper](https://eprints.whiterose.ac.uk/206753/7/LKAU23%20at%20Qur%E2%80%99an%20QA%202023%20Using%20Transformer%20Models%20for%20Retrieving%20Passages%20and%20Finding%20Answers%20to%20Questions%20from%20the%20Qur%E2%80%99an.pdf)
  - Another team reports that "results of the test set did not reflect the results of the development set". Its best model, CL-AraBERT, reached a test MAP of 0.124 — [ACL 2023.arabicnlp-1.82](https://aclanthology.org/2023.arabicnlp-1.82.pdf)
  - One team used a bi-encoder fine-tuned on Mr. TyDi plus its own question–passage pairs — [ACL 2023.arabicnlp-1.79](https://preview.aclanthology.org/fix_video/2023.arabicnlp-1.79.pdf)
- Later state of the art (2025–2026): ensemble retrieval, then cross-encoder scoring, then ensemble ranking. It reports MAP@10 0.3128 and MRR@10 0.5763 on Quran QA 2023 — [arXiv 2508.06971](https://arxiv.org/html/2508.06971v1). A 2026 paper adds generative query refinement to hybrid neural retrieval — [arXiv 2606.13837](https://arxiv.org/pdf/2606.13837) (not read in full).
- IslamicEval 2025 (ArabicNLP 2025): subtask 1 is hallucination detection and correction for quoted ayahs and hadiths. Subtask 2 is Qur'an and Hadith QA, answered from grounded sources. 13 teams took part — [ACL 2025.arabicnlp-sharedtasks.67](https://aclanthology.org/2025.arabicnlp-sharedtasks.67)
  - ThinkDrill (Quran + Sahih Bukhari retrieval): MAP@10 0.32 on dev, 0.2296 on test — [ACL sharedtasks.69](https://preview.aclanthology.org/ingest-emnlp/2025.arabicnlp-sharedtasks.69.pdf) (attribution per search snippet)
  - NUR fine-tuned a sentence transformer. Its best model, AraModernBert2, reached Recall@30 0.445 on the Quran dev set — [ACL sharedtasks.68](https://aclanthology.org/2025.arabicnlp-sharedtasks.68)
  - Burhan used semantic search plus LLM re-ranking, and added LLM-extracted information to the Quran and hadith collections. Scores were not found.
  - TCE used retrieval-augmented LLMs to identify and verify Quran and hadith content — [ACL sharedtasks.71](https://aclanthology.org/2025.arabicnlp-sharedtasks.71)
- Multilingual Islamic IR (Pavlova, rttl.ai):
  - Covers monolingual, cross-lingual and multilingual retrieval over Quranic text in English, Arabic, Urdu and Russian, evaluated on Arabic–Urdu and Arabic–English pairs.
  - The backbone is XLM-R, with a 50M-word Islamic corpus (tafsir and hadith). The title stresses "efficient… deployment in real-world scenarios".
  - Source: [arXiv 2509.15380](https://arxiv.org/abs/2509.15380v2). An earlier English/Arabic companion paper: [arXiv 2312.02803](https://arxiv.org/html/2312.02803v1)
  - Exact numbers were not obtained (fetch blocked).
- A cross-lingual alignment paper evaluates multilingual-e5-base and bge-M3 on English + Arabic retrieval. Per the snippet, bge-M3 generally scored higher — [arXiv 2604.05684](https://arxiv.org/pdf/2604.05684). The corpus was not confirmed.
- Swan / ArabicMTEB (NAACL Findings 2025):
  - Swan-Small (ARBERTv2-based) and Swan-Large (ArMistral-7B-based), with 94 datasets across 8 tasks.
  - Swan-Large averages 62.45 vs. 61.65 for multilingual-e5-large, and leads cross-lingual bitext mining by more than 5 points.
  - Swan-Small "consistently surpasses" multilingual-e5-base.
  - Classical Arabic is not separately evaluated.
  - Source: [arXiv 2411.01192](https://arxiv.org/abs/2411.01192v3); [ACL 2025.findings-naacl.263](https://aclanthology.org/2025.findings-naacl.263)
- In an Arabic retrieval study, E5 sentence embeddings did best, with Top-5 Recall 0.88 (per search summary) — [arXiv 2408.07425](https://arxiv.org/pdf/2408.07425)

### Inferences
- For Turkish→Arabic classical text, no off-the-shelf benchmark exists. Me'haz would need its own small, hand-labelled evaluation set (e.g. 50–100 Turkish questions with the known Arabic and Turkish passages).
- Results across the shared tasks suggest that fine-tuning or domain adaptation on Islamic text matters more than adding a cross-encoder. A generic cross-encoder can hurt.
- A dev-to-test collapse is common, so thresholds tuned on a few examples will overfit.

### Gaps
- Searched for Turkish→Arabic religious-text cross-lingual retrieval; no papers found.
- CAMeLBERT-CA used as a retrieval embedder: no retrieval results found.
- The QIAS shared task and the retrieval details of FanarGuard/Fanar were not covered (out of tool budget).
- No exact numbers from the rttl.ai paper (fetch blocked).

## 3. General language-agnostic search products and open-source tools

### Takeaway
The industry default is hybrid retrieval: multilingual dense embeddings for cross-language recall, plus per-language BM25 for exact terms, fused by Reciprocal Rank Fusion (RRF: rank lists are merged by summing 1/(k+rank)) and optionally re-ranked. Query translation is treated as a fallback. BM25 alone across languages scores near zero. Consumer desktop RAG tools ship English-only embedders by default and tell users to switch to a multilingual model.

### Cited Findings
- Elastic: on Mr. TyDi, BM25 averages 33.3 MRR@10 against 70.5 for multilingual-e5-large. Multilingual E5 lets "query and passage be in different languages" — [Elastic Search Labs: multilingual vector search with E5](https://www.elastic.co/search-labs/blog/multilingual-vector-search-e5-embedding-model)
- A 2025 study (What Drives Cross-lingual Ranking?) found:
  - BM25 without translation drops "to near zero" for most cross-language pairs.
  - Dense multilingual encoders are largely invariant to whether documents are translated.
  - Multilingual embeddings "should generally be preferred over translation pipelines, especially for cross-script" pairs.
  - Source: [arXiv 2511.19324](https://arxiv.org/pdf/2511.19324)
- A practitioner overview lists hybrid BM25 + multilingual dense retrieval, fused by RRF or learned weights, as the common pattern — [awesome-search: Multilingual Search](https://frutik.github.io/awesome-search/Topics/Multilingual-Search)
- Per-language analyzers need correct language detection; precision and recall drop when detection fails — [USPTO patent 12254032](https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/12254032)
- Khoj's multilingual guide recommends switching the bi-encoder to `paraphrase-multilingual-MiniLM-L12-v2` (50+ languages), which requires re-indexing — [Khoj docs](https://docs.khoj.dev/advanced/support-multilingual-docs) (snippet; page fetch blocked)
- AnythingLLM's built-in default embedder is `all-MiniLM-L6-v2` (about 25 MB, CPU), "primarily trained on English" — [AnythingLLM docs](https://docs.anythingllm.com/setup/embedder-configuration/local/built-in)
- multilingual-e5-small specs: 117.7M parameters, 384-dimensional vectors, mean pooling. The `query: ` and `passage: ` prefixes are mandatory — [HF multilingual-embedders-onnx-coreml](https://huggingface.co/usama99athar/multilingual-embedders-onnx-coreml); [HF Xenova/multilingual-e5-small](https://huggingface.co/Xenova/multilingual-e5-small)

### Inferences
- For a Turkish query over Turkish + Arabic books, the copyable design is:
  1. Lexical search: Turkish BM25/FTS over Turkish text, and Arabic FTS over normalized Arabic (no diacritics, unified alef and ya).
  2. Dense search: a multilingual embedding over both corpora.
  3. RRF fusion, with a per-language quota so the results do not come back all Turkish.
- Use query translation (Turkish→Arabic through the on-device LLM or a dictionary) only as an extra lexical query. Its output must never be treated as a source.

### Gaps
- Perplexity, Exa, Elicit, Consensus, Kagi, Vespa, Weaviate and Vertex AI Search: I found no primary engineering sources on their multilingual internals within budget. Any claims about them would be unverified.

## 4. Offline Android libraries and SDKs and their multilingual capability

### Takeaway
The Android-ready pieces exist: ONNX Runtime with multilingual-e5-small, EmbeddingGemma through LiteRT or ML Kit, and ObjectBox HNSW or flat search in SQLite. Google's AI Edge RAG SDK sample defaults to an English-only Gecko model, so it is not multilingual out of the box. EmbeddingGemma is the strongest small multilingual on-device candidate. Raw E5 scores are anisotropic (their cosine values bunch together), so fixed similarity thresholds are unreliable.

### Cited Findings
- Google AI Edge RAG SDK (`com.google.ai.edge.localagents:localagents-rag`, 0.1.0 in the guide): local Gecko embedder plus `SqliteVectorStore`, 768-dimensional vectors — [AI Edge RAG Android guide](https://ai.google.dev/edge/mediapipe/solutions/genai/rag/android?hl=en)
- A developer write-up says the demo's `Gecko-110m-en` was trained mainly on English, so testing had to be in English — [juejin.cn write-up](https://juejin.cn/post/7520993539703275535) (secondary source). A Flutter wrapper notes that its SQLite store has no advanced index — [pub.dev ai_edge_rag](https://pub.dev/packages/ai_edge_rag)
- EmbeddingGemma:
  - Trained on 100+ languages, runs in under 200 MB RAM when quantized.
  - Google calls it the highest-ranking open multilingual embedder under 500M parameters on MTEB (vendor claim). The paper ranks it 8th overall on MTEB(Multilingual v2), and its lead holds under quantization and Matryoshka truncation (shorter vectors keep most quality).
  - Sources: [Google Developers Blog](https://developers.googleblog.com/en/introducing-embeddinggemma/?linkId=16610513); [arXiv 2509.20354](https://arxiv.org/html/2509.20354v3)
- EmbeddingGemma 2: 740M parameters, Gemma 4 architecture, Apache 2.0. Google recommends MediaPipe or LiteRT for on-device use — [Google blog](https://blog.google/innovation-and-ai/technology/developers-tools/embeddinggemma-2?authuser=2)
- ML Kit GenAI Embedding API: EmbeddingGemma through Android AICore. It is a developer preview and needs supported devices — [ML Kit semantic search](https://developers.google.com/ml-kit/genai/embedding/android)
- NeonLib, a community project, does on-device Android document retrieval with EmbeddingGemma and LiteRT — [Google AI forum](https://discuss.ai.google.dev/t/neonlib-on-device-android-document-retrieval-with-embeddinggemma-and-litert/197847)
- An Android fp16 export of an E5-small model:
  - It uses a pure-Kotlin tokenizer, partly to stay 16 KB page-size compatible.
  - The maintainers found raw E5 vectors "strongly anisotropic", so a fixed display threshold did not separate relevant from irrelevant results and a geometry transform was needed.
  - Source: [HF memo-team/e5-small-koenhanja-fp16](https://huggingface.co/memo-team/e5-small-koenhanja-fp16)
- `shubham0204/sentence-embeddings-android` is an ONNX Runtime wrapper for MiniLM, bge-small-en and snowflake-arctic. Using it for multilingual-e5 needs tokenizer and pooling adaptation — [awesome.ecosyste.ms entry](https://awesome.ecosyste.ms/projects/github.com%2Fshubham0204%2Fsentence-embeddings-android)
- ObjectBox: on-device HNSW vector search from Java and Kotlin via `@HnswIndex`. Its HNSW gives approximate distances, and for very small sets flat search can be better — [ObjectBox docs](https://docs.objectbox.io/on-device-vector-search); [objectbox.io blog](https://objectbox.io/the-on-device-vector-database-for-android-and-java/). ObjectBox's performance claims come from the vendor.
- sqlite-vec offers exhaustive (brute-force) search, not HNSW. EdgeVDB (Dec 2026 preprint) reports recall@10 of 0.994 in 0.48–0.72 ms on four Android devices, 1.7–2.3x faster than hnswlib at equal recall. These are the authors' own claims — [arXiv 2612.07423](https://arxiv.org/pdf/2612.07423)

### Inferences
- A library-sized corpus (tens to hundreds of thousands of passages) at 256–384 dimensions in int8 can be brute-forced in SQLite on a modern phone. HNSW (ObjectBox) is worth adding only at millions of chunks.
- Do not use Google's RAG SDK sample Gecko for Turkish or Arabic. Plug in a multilingual embedder instead (EmbeddingGemma, multilingual-e5-small, or bge-m3 if size allows).
- Because E5 and similar models are anisotropic, rank-based fusion such as RRF with per-language quotas is safer than absolute cosine thresholds.

### Gaps
- No measured Turkish→classical-Arabic retrieval scores were found for EmbeddingGemma, multilingual-e5 or bge-m3. Per-language MTEB breakdowns were not retrieved.
- Couchbase Lite vector search on Android and the MediaPipe Text Embedder's multilingual models were not researched (budget).
