# BHARAT AI — GitHub OSS and API Backup Matrix

Last checked: 2026-11-30
Status labels: INTEGRATED = code exists in this repo; CANDIDATE = researched, not integrated; BLOCKED = needs hosting/account/device test.

## Existing integrations (from repository inspection)

| Capability | Current component | State | Primary/backup plan |
|---|---|---|---|
| LLM chat | Gemini API | Existing Worker code; live account test pending | Primary Gemini; Groq then Cloudflare Workers AI fallback, only if configured and quota permits |
| OCR | Tesseract.js 5, English + Hindi | Existing browser code; Android flow on branch needs device test | Tesseract local; evaluate PaddleOCR/native OCR later |
| PDF reading | PDF.js 3.11.174 | Existing browser code | PDF.js; evaluate pdf-lib for editing |
| Web search | Optional Tavily; DuckDuckGo/Bing HTML parsing | Existing but reliability not verified | Tavily if key/quota; replace brittle HTML scraping with a documented provider or official datasets |
| Android file selection | WebView file chooser bridge | Code on integration branch; device test pending | Android system picker; fallback to manual text entry |
| CI APK build | GitHub Actions | Build previously passed | GitHub Actions; local build only if environment available |

## Reusable OSS candidates

| Capability | Project | License/runtime notes | Decision |
|---|---|---|---|
| PDF edit/merge/split | https://github.com/Hopding/pdf-lib | MIT; browser JavaScript; test bundle size and memory on Android | Candidate for in-chat PDF tools |
| OCR/layout | https://github.com/PaddlePaddle/PaddleOCR | Apache-2.0 code; Python/Paddle runtime; model/data licenses separate; not a Worker drop-in | Candidate only if separate host/native runtime is available |
| Office/document to Markdown | https://github.com/microsoft/markitdown | MIT code; Python service and optional dependency licenses/runtime must be reviewed | Candidate for later document service |
| Speech-to-text | https://github.com/ggml-org/whisper.cpp | MIT code; model weights have separate terms; Android NDK/model size/performance test required | Candidate for on-device voice |
| Translation | https://github.com/LibreTranslate/LibreTranslate | AGPL-3.0; self-hosted service needs compute; hosted public instances are not guaranteed free or private | Candidate only after AGPL and hosting review |
| Agent runtime | https://github.com/cloudflare/agents | Cloudflare Workers-oriented; inspect current license/version and Durable Object requirements before adoption | Preferred agent-runtime candidate; not yet integrated |
| Workflow orchestration | https://github.com/langchain-ai/langgraphjs | MIT; dependency and runtime compatibility review required | Alternative; do not add alongside another orchestration framework without need |
| Browser automation | https://github.com/microsoft/playwright | Apache-2.0; requires browser/runtime not available inside a normal Worker invocation | Use only in controlled test/hosted browser environment; not a universal portal automation shortcut |
| Speech generation | https://github.com/rhasspy/piper | MIT code; voice model licenses vary; Hindi voice availability/quality must be verified | Candidate for local TTS |
| Indian language translation | https://github.com/AI4Bharat/IndicTrans2 | Code/model/dataset terms must be checked separately; model hosting requires compute | Candidate; do not claim zero-cost hosted API |
| Indian language NLP | https://github.com/AI4Bharat/Indic-NLP-Library | Check current license and dependency/runtime fit | Candidate |
| API catalogue | https://github.com/public-apis/public-apis | Directory only; each API has its own license, quota, auth and availability | Discovery source, not an API service |
| Self-hosted search | https://github.com/searxng/searxng | AGPL-3.0; needs a maintained server and upstream engines may rate-limit/block | Candidate only with hosting/legal review |

## Public API selection rules

A public API is accepted only after recording:
1. Official documentation and provider identity.
2. Whether authentication/key is required.
3. Free quota and its unit (requests, tokens, credits, neurons, storage, etc.).
4. What happens at quota exhaustion (429, hard stop, paid overage, suspension).
5. Rate limits, concurrency and request-size limits.
6. Data retention, training use, privacy and regional processing.
7. Commercial-use terms, attribution and source/license requirements.
8. Whether it is stable and documented; scraping HTML is not treated as a supported API.
9. Fallback provider and behavior when all providers fail.
10. Last-checked date; dynamic limits must be reconfirmed in the provider dashboard.

## Do not integrate blindly

- Do not add every item from public-apis lists.
- Do not use unknown public proxy APIs for identity, government or private data.
- Do not expose API keys in Android/web code.
- Do not depend on unofficial hosted instances for core features.
- Do not call a project "integrated" until code, tests and device behavior prove it.
- Avoid two overlapping agent frameworks or multiple large models in the APK.
