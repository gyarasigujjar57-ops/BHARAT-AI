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
