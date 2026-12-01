# BHARAT AI — Native Offline AI & Voice Integration Map

Status: architecture decision record; **not yet an implementation or APK**.

## Repository boundary
This document applies only to `gyarasigujjar57-ops/BHARAT-AI`. Do not import, copy, link, or depend on the separate BHARAT AI VIDEO project.

## Verified current baseline
- The current app is a Hindi-first web/PWA (`index.html`, `app.js`, `styles.css`, `sw.js`).
- Backend: Cloudflare Worker (`worker/index.js`).
- Browser OCR already uses Tesseract.js and PDF.js. Do not add a second browser OCR stack without measured accuracy gains.
- No Gradle project, Android manifest, Kotlin source, or native APK build workflow was found in the audited repository paths.
- Current OCR output stays in the browser page and is not securely connected to the AI; there is no native voice engine, offline LLM runtime, secure document vault, verified Firebase auth, or portal autofill.

## Selected open-source building blocks

| Capability | Candidate | Intended role | Integration status |
|---|---|---|---|
| Offline speech recognition + speech synthesis | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | Android STT/TTS/VAD behind one VoiceEngine interface | Evaluated; not integrated |
| Offline text model runtime | [llama.cpp](https://github.com/ggml-org/llama.cpp) | Run a locally downloaded GGUF model on Android | Evaluated; not integrated |
| Existing browser OCR | Tesseract.js (already loaded) | Keep as web/PWA fallback for image OCR | Present; device validation pending |
| Existing PDF reader | PDF.js (already loaded) | Extract text and render scanned pages for OCR | Present; device validation pending |
| Existing online agent | Cloudflare Worker | Online search and provider-backed chat when configured | Present in source; live deployment/E2E not verified |

Use upstream Android examples and supported Android packages rather than copying an entire unrelated app. Keep third-party licenses and notices with the build. No proprietary API key is required for local STT/TTS or local GGUF inference; model downloads consume storage and inference consumes device RAM, CPU/battery. Online model providers may still require credentials and may have quotas/costs.

## Required single-app architecture

1. **One Android shell**: add a native Android host around the existing UI, with a stable JavaScript-to-Kotlin bridge. This is a prerequisite because the current repository is a PWA, not a native Android app.
2. **VoiceEngine interface**: one microphone control in the composer; native sherpa-onnx STT returns text to the same chat pipeline; TTS speaks the assistant's final answer. Add language/model selection and a clear listening/speaking stop control. Voice must not create a separate chat or APK.
3. **OfflineEngine interface**: llama.cpp loads a user-selected compatible GGUF model stored on-device. If offline mode is enabled or network is unavailable, route text to this engine. Show the selected model and offline status; do not imply cloud-level reasoning on a small local model.
4. **Online Mika route**: when connected, keep the existing Worker route. Do not ship API keys in the APK or frontend. Provider credentials remain server-side; if no provider is configured, report that clearly.
5. **Document pipeline**: retain existing Tesseract.js/PDF.js for web fallback. Add native OCR only after benchmark tests show a real improvement for Hindi/English scans. OCR results require user review before they become profile data.
6. **Form assistant**: official-source verification, eligibility rules, and page-by-page guidance are separate services. Portal access must be explicit and limited to supported official sites. OTP, CAPTCHA, biometrics, payment, declaration, and final submission remain user-controlled.
7. **Security**: authentication, per-user data isolation, encrypted local storage, consent, deletion/export, restrictive CORS, server-side rate limits, and safe logs are launch blockers.

## Integration order
- A. Create Android Gradle/Kotlin shell and verify a debug APK on a real Android device.
- B. Add sherpa-onnx STT/TTS through a native bridge; test Hindi and English separately, airplane-mode operation, microphone permission denial, interruption, and low-memory behavior.
- C. Add llama.cpp behind OfflineEngine; test model download integrity, storage checks, memory limits, cancellation, and offline response.
- D. Connect both engines to the existing single chat composer and response renderer.
- E. Validate OCR and PDF flow on-device; preserve privacy boundary.
- F. Harden Worker and add authenticated profile/history only after the data model and access controls are tested.
- G. Add official portal adapters incrementally; never claim universal auto-fill.

## Acceptance criteria
A component is not complete merely because its repository is referenced or its dependency builds. Completion requires a reproducible APK, a real-device test, offline/online behavior checks, Hindi/English voice tests, error/permission tests, privacy review, and evidence recorded in the build status.

## Explicit non-goals
- No separate voice APK, OCR APK, or offline-chat APK.
- No BHARAT AI VIDEO code or dependencies.
- No user-owned API keys embedded in the app.
- No claim that every Android device can run a large model quickly or that every government portal can be automated.
