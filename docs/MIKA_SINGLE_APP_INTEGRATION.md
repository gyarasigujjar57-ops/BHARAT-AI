# BHARAT AI — Single-App Mika Integration Plan

## Product rule
BHARAT AI remains ONE Android app. Mika is an internal codebase/engine source only. Do not ship a separate Mika-branded app, launcher icon, package ID, or user-facing installation.

## Repository baseline verified
- Existing Android shell: Java + AndroidX WebView, applicationId `in.bharatai.app`, minSdk 23.
- Existing web/PWA UI: `index.html`, `styles.css`, `app.js`.
- Existing backend: Cloudflare Worker at the configured BHARAT AI API endpoint, with Gemini integration intended.
- Firebase sign-in/history are not currently verified as implemented.
- Existing APK workflow builds the current WebView shell.
- Mika is a separate Kotlin/Jetpack Compose Android project, applicationId `com.wangzan101.mika`, minSdk 29, with modules `:app` and `:core`.

## Integration decision
Do NOT copy Mika's entire Android application module over the existing app. That would create a second app identity/UI and would discard or conflict with BHARAT AI's current WebView product. Instead, evaluate and port/adapt only the reusable agent/runtime capabilities from Mika's `:core` and the minimum required Android components into BHARAT AI's existing single application.

## Required single-app architecture
1. Keep BHARAT AI applicationId, branding, one launcher activity, and one APK.
2. Keep the existing BHARAT AI web UI and Cloudflare/Gemini API path.
3. Add a native Android Agent Bridge inside the same app for approved screen/accessibility actions, task state, pause/resume/stop, and user-visible progress.
4. Port Mika capabilities only after tracing their dependencies, permissions, Shizuku/ADB requirements, native binaries, supported ABIs, and license notices.
5. Add BHARAT FORM AI as BHARAT AI-owned modules: local document processing/OCR, eligibility checks, field matching, official portal allowlist/adapters, and explicit user confirmation.
6. Keep private documents and extracted sensitive values on-device by default. Never send Aadhaar/PAN, OTP, passwords, bank credentials, signatures, or private profile fields to Gemini/Worker.
7. User must control OTP, CAPTCHA, biometrics, payments, declarations, and final submission.
8. Preserve the existing APK workflow and add build/test coverage before merging.

## Mika compatibility findings
- Mika uses Kotlin, Compose, Java 17, compileSdk 36, minSdk 29, applicationId `com.wangzan101.mika`.
- BHARAT AI currently uses a Java Android WebView shell, compileSdk 35, minSdk 23, applicationId `in.bharatai.app`.
- A direct whole-project replacement is incompatible with the one-app requirement and changes the app identity/minimum Android version.
- Mika's own beta status and device-dependent capabilities mean no feature should be claimed available until ported and tested on target devices.

## License and attribution gate
Before copying any Mika source file, verify the exact upstream LICENSE, NOTICE, file-level headers, and licenses of every copied/transitive dependency and bundled binary. Preserve required notices and mark modified files. Do not assume all bundled assets or third-party components share Mika's top-level license.

## Implementation phases
- Phase A: inventory Mika modules, source packages, manifests, runtime assets, permissions, and dependency/license graph.
- Phase B: create an isolated native agent module within BHARAT AI; keep current WebView shell as the only app entry point.
- Phase C: bridge web UI to native agent with strict allowlisted commands and confirmation gates.
- Phase D: add one safe demo website/form adapter; test navigation, field mapping, pause/resume/stop, and failure handling.
- Phase E: run Android builds and device tests; preserve current app ID and verify one installable APK.
- Phase F: only then expand portal coverage and release.

## Acceptance criteria
- Exactly one BHARAT AI app icon and one installable APK.
- Package/application ID remains `in.bharatai.app`.
- No separate Mika app is installed or exposed.
- Existing BHARAT AI chat and Worker integration continue to work.
- Agent actions are visible, permission-gated, interruptible, and tested.
- No private document/profile values are sent to the AI backend.
- APK build and regression tests pass before changes are merged.
