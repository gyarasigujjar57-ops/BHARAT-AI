# BHARAT AI — Fast Integration Catalogue

Scope: `gyarasigujjar57-ops/BHARAT-AI` only. This is not the BHARAT AI VIDEO repository.

Status: repository candidates reviewed and integration choices recorded. These are **not yet runtime integrations**. The audited project currently has no Android Gradle/Kotlin app, so native dependencies cannot be safely wired into a working APK until that shell exists.

## Reuse first — do not duplicate

| Area | Existing implementation | Decision |
|---|---|---|
| Web UI and chat | `index.html`, `app.js`, `styles.css` | Keep and host inside one Android app shell. |
| Browser OCR | Tesseract.js | Keep as web fallback; benchmark before replacing. |
| PDF parsing/rendering | PDF.js | Keep; test text PDFs and scanned PDFs on device. |
| Online AI/search | Cloudflare Worker | Keep as online route; never put provider secrets in the APK. |

## Candidate integrations

### 1. Offline voice: sherpa-onnx
- Upstream: https://github.com/k2-fsa/sherpa-onnx
- License shown by upstream: Apache-2.0.
- Role: Android speech-to-text, text-to-speech and voice activity detection.
- Integration shape: Kotlin `VoiceEngine` adapter; microphone button stays in the existing chat composer.
- Checks before shipping: Hindi and English model availability/quality, model size, microphone permission, interruption, airplane mode, low-memory behavior.
- Status: selected candidate; not integrated.

### 2. Offline local LLM: llama.cpp
- Upstream: https://github.com/ggml-org/llama.cpp
- License shown by upstream: MIT.
- Android guidance: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- Role: run a downloaded GGUF model locally, without a provider API key.
- Integration shape: Kotlin `OfflineEngine` adapter; one shared chat pipeline chooses Online Mika or Offline mode.
- Checks before shipping: compatible model license, model download integrity, storage/RAM limits, cancellation, device performance and Hindi quality.
- Important: GGUF model weights are separate downloads; model licensing and size vary. A local model is not guaranteed to match a cloud model.
- Status: selected candidate; not integrated.

### 3. OCR options
- Existing Tesseract.js + PDF.js remain the default until device benchmarks exist.
- Optional Android OCR candidate: Google ML Kit Text Recognition v2, documentation https://developers.google.com/ml-kit/vision/text-recognition/v2
- ML Kit is a free on-device SDK, not an open-source repository. Its documented script list includes Hindi (Devanagari); verify the exact languages needed before enabling it.
- PaddleOCR upstream: https://github.com/PaddlePaddle/PaddleOCR (Apache-2.0). Do not add it immediately: assess Android packaging, model size, Hindi accuracy and runtime cost first.
- Status: evaluate against a fixed Hindi/English document test set; no duplicate OCR engine added yet.

### 4. Android host and portal reader
- First create one native Android Gradle/Kotlin shell around the existing web UI.
- Use Android WebView with a narrow, audited JavaScript bridge. Do not expose arbitrary native methods to untrusted pages.
- Portal support must be incremental and allow-listed. Read pages and guide users first; field filling only on tested supported portals and only after user review.
- OTP, CAPTCHA, biometric steps, payment, declarations and final submit remain user-controlled.
- Status: prerequisite; no Android shell currently present in the audited repository.

## Single-app routing

1. User types or speaks in the same composer.
2. VoiceEngine converts speech to text locally where a supported model is installed.
3. Router sends the request to Online Mika when connected and configured, or OfflineEngine when offline/local mode is selected.
4. Assistant response appears in the same chat; VoiceEngine can speak it.
5. OCR/PDF extracts text into a review screen; user confirms before values enter Master Profile.
6. Form workflow uses verified official sources and supported portal adapters; it pauses for uncertain or user-only steps.

## Fastest safe implementation sequence

1. Add Android Gradle/Kotlin shell and prove a debug APK builds.
2. Embed the existing web UI; test chat, file picker, network errors and Android back navigation.
3. Add sherpa-onnx STT/TTS behind VoiceEngine; test Hindi/English offline.
4. Add llama.cpp behind OfflineEngine; start with a small compatible GGUF model and explicit storage/RAM checks.
5. Connect both engines to the same chat composer and message history.
6. Benchmark OCR/PDF on real Hindi/English samples; add ML Kit only if it improves measured results.
7. Add secure profile/document storage and authenticated history.
8. Add official-source eligibility checks and portal adapters one-by-one.
9. Add the movable form overlay only after the native shell and supported portal reader work.
10. Run device, privacy, permission, failure and release-build tests.

## No false completion rule

A repository reference, dependency declaration, successful syntax check, Worker health response or CI configuration alone does not count as a feature being integrated. Mark a feature complete only after a reproducible APK build and real-device acceptance tests. Never bundle a multi-gigabyte model into the initial APK; download compatible models with clear size, storage and license information.
