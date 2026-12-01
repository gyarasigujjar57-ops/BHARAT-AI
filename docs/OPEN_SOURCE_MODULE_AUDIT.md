# Open-source module audit for BHARAT AI

Date: 2026-11-30
Target: one Android app, applicationId `in.bharatai.app`. Mika remains the online agent brain; offline voice and device automation are capabilities inside BHARAT AI, not separate apps.

## Existing integration confirmed
- Mika core exists under `third_party/mika-core/` (Apache-2.0 notices retained).
- Current app has a basic ML Kit Latin OCR prototype.
- Current Mika WebView port is read-only. It cannot click, type or upload.
- AndroidManifest now registers `BharatAccessibilityService`; it reads visible active-window accessibility text only and does not tap/type/submit.
- Current OCR does not provide Hindi/regional script recognition.

## Candidate projects checked

| Project | License checked | Relevant capability | Decision |
|---|---|---|---|
| `tokenarc/open-jarvis` | MIT | Android AccessibilityService, screen OCR, voice, overlay, action verification, local model integration | Reuse selected Android patterns/classes only after source-level review. Do not import its whole app: it has a separate Compose UI, app ID, dependency stack, memory and broad device-action model that conflict with BHARAT AI's single-app architecture and privacy requirements. |
| `k2-fsa/sherpa-onnx` | Apache-2.0 | Android offline ASR/TTS/VAD and related audio processing; Kotlin/Java bindings listed upstream | Strong offline voice candidate. Add only after selecting a Hindi/multilingual model, checking model license/size, ABI support and APK size. Model weights are separate from library code. |
| `alphacep/vosk-api` | Apache-2.0 | Offline speech recognition; upstream README lists Hindi and Android support | Alternative offline STT. Do not add alongside sherpa until accuracy, model size, latency and memory are compared on target phones. |
| `PaddleOCR` | Not yet validated for Android integration in this audit | Multilingual OCR candidate | Not approved for copying yet. Python toolkit is not a drop-in Android SDK; validate Android runtime, model licensing/size and Hindi accuracy first. |

## Integration rules
1. Keep one BHARAT AI app and one chat experience. Do not add a second Jarvis/Mika app.
2. Mika handles online planning; a separate in-app Offline Agent workspace handles offline voice and explicitly permitted local device actions.
3. Accessibility must be user-enabled in Android Settings, visibly scoped to the active task, and stoppable. Do not silently control unrelated apps.
4. Never automate/bypass OTP, CAPTCHA, payment, declarations, biometric checks or final submission.
5. Form data is temporary per task. No persistent Master Profile. Clear temporary documents, OCR text and extracted fields on completion or Cancel & Delete; do not claim deletion until local/server/cache paths are tested.
6. Preserve each upstream LICENSE, NOTICE and required attribution. Review transitive dependencies and model-weight licenses separately.
7. A repository README feature table is not proof of working functionality. Verify source code, build compatibility and device behavior before marking a module integrated.

## Current result
This is an audit and integration decision record, not a claim that Open Jarvis, sherpa-onnx, Vosk or PaddleOCR has been copied into the APK. Mika is imported as an agent framework. A minimal user-enabled screen-text reader inspired by Open Jarvis patterns is registered, but it is not an automation agent and is not yet connected to Mika's tool loop.

## Additional free-project review (2026-12-01)

| Project | License / platform fit | Decision for BHARAT AI |
|---|---|---|
| `k2-fsa/sherpa-onnx` | Apache-2.0; Android/Kotlin APIs for offline speech recognition and speech synthesis | Preferred single offline speech engine candidate. Do not add the native runtime or model weights until a Hindi model, ABI, model license, download size, RAM and latency are verified on a real target phone. |
| `PaddlePaddle/PaddleOCR` | Apache-2.0; multilingual OCR toolkit, but upstream is not a drop-in Android SDK | Use as an OCR model/runtime evaluation source. Android packaging, ONNX/runtime compatibility, Hindi accuracy, model/data licenses and APK/download size must be tested before integration. |
| `shubhambansal500/librescan` | MIT; Flutter scanner app with crop/deskew, multi-page capture, Tesseract OCR and PDF export | Reuse only compatible algorithms/UX ideas after inspecting source and dependencies. Do not import its Flutter app into this native Kotlin/WebView app. |
| `mux032/quick-browser` | GPL-3.0; separate Android floating browser app | Not selected as a dependency. GPL obligations and separate app architecture make it a poor fit for a fast, small in-app integration. Build the required popup around Android WebView instead, with its own attribution/dependency audit. |
| Android System WebView | Platform component, not a separate browser app dependency | Preferred embedded browser engine. The popup should be hosted inside BHARAT AI; external Chrome is an explicit fallback only when a portal flow cannot work in WebView. |

## Corrected implementation status

- Mika is more than a task label: `MikaAgentRuntime.kt` invokes the imported Mika `AgentLoop`, with a Cloudflare-backed `ChatModel` and the current tool dispatcher. The WebView tool adapter is still read-only, so this does not yet make Mika a universal form-filling agent.
- `BharatAccessibilityService` reads the active Chrome accessibility tree only after the user enables and starts it. Its separate overlay is currently a status panel, not a live browser window.
- `MainActivity` currently launches Chrome through an external intent for portal URLs. The requested in-app floating website popup has not yet been implemented.
- The current branch's Android CI run for commit `b460e213bcf5dd37c2ea79d649cabbbf328ab649` failed at app Kotlin compilation because `Handler` and `Looper` imports were missing in `BharatAccessibilityService.kt`. The Mika core Kotlin compile and JavaScript syntax check passed. A follow-up import fix has been committed; the next Android CI result must be checked before calling the build green.
- No candidate project in this audit is represented as fully integrated unless its source, transitive licenses, Android build and device behavior have been verified.

## Reuse policy

Prefer small, native Android libraries or isolated modules with MIT/Apache-2.0 licenses when they genuinely reduce work. Do not add every available repository: duplicate OCR/speech/browser stacks increase APK size, attack surface, maintenance and build failures. Keep one implementation per capability, record upstream commit/version and notices, and add a candidate only after a clean build and a measurable test. Free source code does not make hosted API calls, model hosting, SMS, storage or high-volume operation unlimited or cost-free.


## Verified reuse applied on 2026-12-01

- Source reviewed: `judejulius/jarvis` (MIT), especially `ScreenReader.kt`, `VoiceInput.kt`, `ModelDownloader.kt`, `SensitiveActions.kt`, and the Android build configuration. The project uses a separate application ID, minSdk 26, foreground microphone service, its own settings/memory model and a large voice-model download flow; copying the full app would conflict with BHARAT AI.
- Source reviewed: `tokenarc/open-jarvis` (MIT), including its Android app Gradle setup and README. It is a separate Compose app with a different dependency/compiler stack; do not import its whole app.
- Applied a small, targeted reuse from Jarvis's screen-reader privacy approach in `BharatAccessibilityService.kt`: page text capture now skips password/PIN input nodes and Android 14+ accessibility nodes explicitly marked sensitive before forwarding visible Chrome text to the task agent.
- This change does not add microphone permission, always-on listening, wake-word detection, offline ASR or TTS. Those require a separately reviewed voice module, model-license review, storage budget and user opt-in.
- sherpa-onnx remains the preferred free Apache-2.0 offline speech engine candidate. Jarvis pins its Android AAR and verifies its SHA-256 during build; this is a useful reproducible-download pattern. No Sherpa runtime or model has yet been added to BHARAT AI.
