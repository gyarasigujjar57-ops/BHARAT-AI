# BHARAT AI — Open-source and API integration audit

Last checked: 2026-11-30  
Repository: `gyarasigujjar57-ops/BHARAT-AI`

This document separates what is already in the app from projects that are only candidates. A GitHub repository being public does not automatically mean its hosted API is free, unlimited, or suitable for Cloudflare Workers.

## Already present in the app

| Component | Current use | License / cost note | Status |
|---|---|---|---|
| [Tesseract.js](https://github.com/naptha/tesseract.js) 5.x | Browser OCR for JPEG, PNG and WebP; configured for English + Hindi. | Apache-2.0 for Tesseract.js. Language data is downloaded when needed; first use needs internet unless assets are bundled locally. | Existing code; this branch connects it to the chat attachment flow. |
| [PDF.js](https://github.com/mozilla/pdf.js) 3.11.174 | Reads text layers from PDFs and renders scanned pages for OCR. | Apache-2.0. | Existing code; this branch connects it to the chat attachment flow. |
| Gemini API | Primary and alternate text-generation routes in the Worker. | Hosted API; free-tier access has model, region and rate limits that can change. | Existing Worker integration. |
| Groq API | Backup model route. | Hosted API; account limits apply. | Existing Worker integration. |
| Cloudflare Workers AI | Additional model fallback. | Hosted service; plan and model limits apply. | Existing Worker integration. |
| Tavily (optional) | Search provider if `TAVILY_API_KEY` is configured. | Hosted API; key and quota required. | Optional existing integration. |
| DuckDuckGo HTML / Bing HTML | No-key search fallback by parsing public HTML. | Not a stable documented API; markup, blocking and terms may change. | Existing but fragile fallback; must not be described as guaranteed live search. |

## Changes made on this branch

- Added a hidden-by-default BHARAT FORM AI workspace that opens for form-related questions or when the user taps the chat attachment control.
- Added an in-chat multi-file picker for PDF and common image formats.
- Connected the existing local OCR functions to the selected files. OCR output remains in the page and is not automatically sent to the Worker.
- Added the Android WebView `onShowFileChooser` bridge so the system document picker can return selected content URIs.
- Registered the service worker and removed a cache entry for an asset that was not present in the repository.
- These changes still require a successful Android build and a real-device test. Do not mark the feature production-ready until both pass.

## Good candidates for later phases

| Project | What it can add | License / runtime fit | Decision |
|---|---|---|---|
| [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) | More advanced multilingual OCR, document layout and structured extraction. | Repository code is Apache-2.0. Main runtime is Python/Paddle; it is not a drop-in Cloudflare Worker library. Model/data terms must be checked separately. | Test as a separate optional OCR service or native/on-device model; do not add to Worker blindly. |
| [pdf-lib](https://github.com/Hopding/pdf-lib) | Browser-side PDF merge, split, reorder, fill and annotation primitives. | MIT; JavaScript/browser fit is good. | Add only with a real in-chat PDF workflow and tests. |
| [MarkItDown](https://github.com/microsoft/markitdown) | Convert Office/PDF and other files to Markdown for AI context. | MIT code; Python runtime and individual optional dependencies still matter. | Candidate for a separate document-processing service, not a direct browser or Worker drop-in. |
| [whisper.cpp](https://github.com/ggml-org/whisper.cpp) | Local speech-to-text. | MIT code; model files have separate size and license considerations; Android NDK/native integration required. | Later Android voice phase after performance and model-size testing. |
| [IndicTrans2](https://github.com/AI4Bharat/IndicTrans2) | Indian-language translation. | Model checkpoints have MIT terms, but datasets and related artifacts have varying licenses; model hosting/inference needs resources. | Evaluate exact model and dataset licenses before selecting a model. |
| [SearXNG](https://github.com/searxng/searxng) | Self-hosted metasearch. | AGPL-3.0 and requires operating a server; upstream availability does not provide a free hosted API. | Not selected for this app at present. |

## Integration rules

1. Search GitHub before writing a new feature. Prefer a maintained project with a clear license, compatible runtime, documented API and tests.
2. Check the license of source code, model weights, language packs, datasets, fonts and bundled dependencies separately.
3. Do not treat an open-source client as an unlimited hosted API. Hosted inference, search, SMS, storage and network services still have quotas and costs.
4. Prefer local processing for private documents. Never upload Aadhaar/PAN, signatures, bank data or other sensitive document contents to an AI provider by default.
5. Do not add a project only because it has many stars. Confirm that it works in this app's Android WebView / browser / Cloudflare Worker architecture.
6. Keep a fallback and report the actual provider used; never claim a backup ran unless logs or a test confirm it.


## Repository dependency and runtime audit (2026-11-30)

### What is actually declared in this branch

| Area | Exact item found | License / cost | Audit result |
|---|---|---|---|
| Browser OCR | Tesseract.js 5.x loaded from jsDelivr using the floating URL `tesseract.js@5` | Apache-2.0 project code; browser language data is fetched separately | Suitable for the current local OCR prototype. Pin an exact patch version and retain the matching license/NOTICE. Do not claim first-use offline operation. |
| PDF reading | PDF.js 3.11.174 from jsDelivr | Apache-2.0 | Appropriate for browser PDF text extraction and page rendering. Keep library and worker versions identical. |
| Android WebView | `androidx.webkit:webkit:1.12.1` | Apache-2.0 | Existing direct Android dependency. Review the Android system-picker URI permission lifecycle on real devices. |
| Android build | Android Gradle Plugin 8.7.3; Gradle 8.9; Java 17; compile SDK 35 | Tooling terms are separate from app libraries | Build workflow passed on this branch; this is not a device-functionality test. |
| Cloudflare Worker | Plain Worker JavaScript and platform APIs; no npm package manifest or lockfile found | Cloudflare hosted service; free limits apply | Good lightweight fit. Add a lockfile only if npm dependencies are introduced. |
| AI providers | Gemini, Groq, Workers AI | Hosted APIs, not bundled OSS libraries | Each provider has its own quotas, model availability, data terms and outage behavior. |
| Search | Optional Tavily, plus DuckDuckGo/Bing HTML parsing | Tavily free Researcher plan currently advertises 1,000 credits/month; HTML scraping is not a stable documented API | Treat Tavily as a capped optional provider. Treat HTML parsing as best-effort only, never guaranteed live search. |

### License and commercial-use checks for candidates

| Candidate | Upstream license evidence | Runtime / free-use reality | Decision for BHARAT AI |
|---|---|---|---|
| [pdf-lib](https://github.com/Hopding/pdf-lib) | MIT ([LICENSE](https://github.com/Hopding/pdf-lib/blob/master/LICENSE.md)) | JavaScript library; no hosted API required for local PDF operations | Good next candidate for local PDF merge/split/rotate/reorder, but add only alongside a tested user workflow. |
| [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) | Apache-2.0 ([LICENSE](https://github.com/PaddlePaddle/PaddleOCR/blob/main/LICENSE)) | Python/Paddle runtime and model downloads; not a drop-in Cloudflare Worker dependency. Check each model and dataset artifact separately. | Strong future OCR evaluation candidate; do not add to the Worker. Benchmark Hindi/English documents on target phones or a separately budgeted service. |
| [EasyOCR](https://github.com/JaidedAI/EasyOCR) | Apache-2.0 (upstream repository) | Python/PyTorch runtime and model downloads | Alternative OCR benchmark, not a second engine to bundle immediately. |
| [whisper.cpp](https://github.com/ggml-org/whisper.cpp) | MIT ([LICENSE](https://github.com/ggml-org/whisper.cpp/blob/master/LICENSE)) | Local inference avoids per-request hosted API fees, but model weights consume storage/RAM/CPU; Android NDK integration and model licensing must be checked | Future offline speech-to-text candidate after device performance tests. |
| [IndicTrans2](https://github.com/AI4Bharat/IndicTrans2) | Code and model checkpoints MIT; some datasets CC0 and some CC-BY-4.0 ([license details](https://github.com/AI4Bharat/IndicTrans2#license)) | Translation model inference needs compute and sizable model files; not a free hosted API | Good Indian-language candidate, but select a specific model artifact and validate its exact license and hosting cost first. |
| [LangGraph](https://github.com/langchain-ai/langgraph) | MIT ([LICENSE](https://github.com/langchain-ai/langgraph/blob/main/LICENSE)) | Framework code is free; models, tools, database and hosting are separate. Python/JS runtime must be deployed somewhere compatible. | Consider for multi-step agents after core Worker routes and tool permissions are stable. |
| [LiteLLM](https://github.com/BerriAI/litellm) | Core OSS portions MIT; enterprise directory/features have separate commercial terms ([LICENSE](https://github.com/BerriAI/litellm/blob/main/LICENSE)) | Python/Rust gateway service; needs a server/container. Does not run as a direct Cloudflare Worker add-on and does not make model APIs free. | Do not add now. The current Worker can route its small provider set directly; revisit only if provider count grows substantially. |
| [SearXNG](https://github.com/searxng/searxng) | AGPL-3.0 ([LICENSE](https://github.com/searxng/searxng/blob/master/LICENSE)) | Self-hosted search service needs ongoing server operations; public source does not mean free hosted search | Not selected for the current stack. AGPL obligations need legal review before commercial deployment. |
| [MarkItDown](https://github.com/microsoft/markitdown) | MIT ([LICENSE](https://github.com/microsoft/markitdown/blob/main/LICENSE)) | Python package; optional format converters have their own dependencies and licenses | Useful only if Office document conversion becomes a requirement; not a Worker-native dependency. |
| [Tesseract OCR engine](https://github.com/tesseract-ocr/tesseract) | Apache-2.0 | Native engine and traineddata files need packaging/runtime work | The current Tesseract.js browser path is simpler; do not add a duplicate engine without measured accuracy benefit. |

### Free-tier limits are not unlimited capacity

These are provider-side limits, not software-license permissions. They can change and must be checked again before launch.

- Cloudflare Workers Free currently lists 100,000 requests/day and 10 ms CPU time per request. A Worker should orchestrate network calls, not run heavyweight OCR or large local models. Official limits: https://developers.cloudflare.com/workers/platform/limits/
- Cloudflare Workers AI currently lists 10,000 Neurons/day in the free allocation. This is a shared daily allowance; model choice and token usage determine how quickly it is consumed. Official pricing: https://developers.cloudflare.com/workers-ai/platform/pricing/
- Gemini API free access is limited to eligible models and rate limits. The current Gemini 3.8 Flash pricing page lists free standard input/output, but Google Search grounding is not included in that free tier. Free-tier submitted content may be used to improve Google products; review the current terms before sending user content. Official pricing: https://ai.google.dev/gemini-api/docs/pricing
- Tavily currently advertises 1,000 credits/month on its no-card Researcher free plan. Credits depend on request type; usage stops at the free limit unless the account opts into a paid plan. https://www.tavily.com/pricing
- Groq exposes per-model and organization rate limits (RPM, RPD, TPM and related limits); actual limits depend on the account/model and can change. Do not hard-code a universal free quota. https://console.groq.com/docs/rate-limits
- GitHub public REST API unauthenticated requests have a rate limit; authenticated limits and Search API limits are different. GitHub API is for repository metadata/code workflows, not an AI inference endpoint. https://docs.github.com/en/rest/using-the-rest-api/rate-limits-for-the-rest-api

### Findings that should be fixed before adding more libraries

1. Pin Tesseract.js to an exact version instead of `@5`; pin or locally vendor the worker and language data assets if predictable offline behavior is required.
2. The Android WebView file-picker bridge is new on this branch. Test cancel, multi-select, large files, rotation, process recreation, URI permission expiry and cleanup on a physical Android phone.
3. OCR runs locally, but its language assets are downloaded from a CDN. The selected document bytes are not automatically sent to the Worker by the OCR flow; users must still review/redact text before manually copying it into chat.
4. The repository has no npm package manifest/lockfile, so browser CDN dependencies are not covered by an npm dependency lock. Keep a dated third-party notice and consider vendoring pinned static assets for reproducible builds.
5. No root repository `LICENSE` was found on `main` during this audit. Do not assume the BHARAT AI source itself is open-source or grant downstream reuse rights until the owner chooses and adds a repository license.
6. The branch's `THIRD_PARTY_NOTICES.md` is a useful start, but the full transitive notices and exact Tesseract.js version must be recorded before public commercial distribution.
7. No extra provider router, agent framework, Python OCR stack or search server should be installed until a specific feature needs it and the deployment/runtime budget is decided.

### Recommended minimal stack

- Keep: current Cloudflare Worker, Gemini, Workers AI backup, current browser Tesseract.js + PDF.js prototype, AndroidX WebKit.
- Add only after feature tests: pdf-lib for local PDF editing.
- Evaluate separately: PaddleOCR for OCR accuracy; whisper.cpp for offline voice; IndicTrans2 for translation.
- Defer: LiteLLM, LangGraph, SearXNG and MarkItDown until the architecture needs their server/runtime overhead.
- Do not promise unlimited free AI/search. Use hard quotas, usage counters, provider health checks and clear "limit reached" messages.
