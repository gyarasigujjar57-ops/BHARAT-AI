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


## Latest implementation update (2026-11-30)
- Enabled the Kotlin Android Gradle plugin in the existing `:app` module (Kotlin 2.1.20); this does not create another Android module or application.
- Migrated the existing `MainActivity` from Java to Kotlin while preserving its WebView asset loading, light system bars, back navigation, and single launcher activity.
- Preserved `namespace` and `applicationId` as `in.bharatai.app`, minSdk 23, compileSdk 35, and the existing BHARAT AI web UI/Worker path.
- Enabled the APK workflow on `integration/**` pushes so this integration branch can be built by GitHub Actions.
- This is Kotlin groundwork only. The Mika AgentLoop, web tools, and Android action adapters are NOT yet integrated, and no successful APK build has yet been verified.

## Agent-core feasibility result
- Mika's `AgentLoop.kt` is a substantial orchestration class (about 46 KB) with direct dependencies on the model interface, tool dispatcher, action executor, safety gates, screen observation, knowledge/memory stores, run events, and verification.
- Mika's web tool group requires a non-null `ToolContext.web` implementation plus Mika's screen-family/snapshot protocol. BHARAT AI currently has a WebView shell and a Cloudflare chat endpoint, not those interfaces.
- Therefore, copying only `AgentLoop.kt` or adding Mika's full `:app` is not a valid integration. The next implementation unit must be a narrow Kotlin runtime/adapter boundary inside BHARAT AI, then a controlled WebView page-observation and action adapter. Reuse Mika source only where the complete dependency and license chain is verified.
- The upstream Mika repository has an Apache-2.0 top-level license and a separate third-party notice inventory. Each selected source file, bundled asset, and transitive dependency still requires attribution/license review before distribution.

## India-wide service coverage target
BHARAT AI must expose these as service workflows inside the existing chat, not as separate apps:
- Nationwide services: PAN application/correction assistance, recruitment applications, and central-government services where official portals support them.
- State-specific services: e-Mitra (Rajasthan), state certificates, scholarships, pensions, and farmer services; other states require their own verified official service portals and adapters.
- Local/service workflows: vehicle and driving-licence services, where the official state/central portal and permitted process are verified.
- Each service adapter must record the official authority, supported state, canonical portal, required documents, eligibility rules, field mapping, and test status. Do not claim nationwide coverage for a state-only portal or an adapter that has not passed a real test.
- PAN issuance/approval is performed by the authorized government/agency process; BHARAT AI can assist with the application, not issue a PAN itself.

## Required next engineering gates
1. Add a Kotlin agent runtime interface connected to the existing chat without changing the chat identity or backend.
2. Add a safe demo portal adapter and prove read-only page observation first.
3. Add field mapping and user-approved filling with pause/stop and explicit confirmation for sensitive or irreversible steps.
4. Add local document/OCR processing and source tracking; keep sensitive values on-device by default.
5. Test state-specific and nationwide services separately, then expand only after portal-by-portal verification.
6. Run the Android APK workflow and regression tests; do not merge to `main` until all acceptance criteria pass.


## Native chat bridge update (2026-11-30)
- Added `BharatAgentRuntime.kt` in the existing `:app` source set; it is not a second Android app or Gradle application module.
- Added a restricted JavaScript bridge named `BharatAgent` to the existing WebView. The current chat's service-intent flow starts/stops a local task-state record for PAN, e-Mitra, certificates, recruitment, scholarship, pension, farmer, vehicle/licence, or other service requests.
- The bridge currently tracks intent/state only. It does NOT yet inspect live portal pages, read uploaded documents, fill fields, click controls, or submit applications. No user document values or credentials are passed through the bridge.
- This is an integration seam for adapting Mika capabilities; it is not the upstream Mika AgentLoop and must not be represented as the full Mika engine.
- The APK workflow was triggered for this branch after these changes. Build outcome and artifact must be checked before claiming a working APK.


## Build correction
- First CI compile exposed Kotlin's reserved-word rule for the existing Java package segment `in`. Both Kotlin source files now escape that package segment as `\`in\`.`.
- A fresh APK build is running on the updated branch. Do not treat the earlier failed run as a successful build; only the latest completed workflow can establish APK build status.


## Mika core source import (2026-11-30)

- Vendored upstream Mika `core/` source and resources into `third_party/mika-core/` (1,759 tracked paths under that module, including source and bundled resources).
- Preserved upstream Apache-2.0 `LICENSE`, `NOTICE`, and `licenses/THIRD_PARTY_NOTICES.md` under `third_party/mika-licenses/` and recorded the exact upstream commit in `third_party/MIKA_ORIGIN.md`.
- Added the module to the BHARAT AI Gradle build and linked it as an internal dependency of `:app`; BHARAT AI remains the only Android application with applicationId `in.bharatai.app`.
- This is source vendoring and build integration, not proof that every Mika runtime feature is connected to BHARAT AI's chat, WebView, backend, or Indian service portals. The APK build must pass before treating the module as integrated.
