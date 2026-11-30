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