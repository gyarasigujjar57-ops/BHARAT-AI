# BHARAT AI — implementation backlog and release acceptance contract

Date: 2026-12-01
Branch: `integration/mika-single-app`
Purpose: a concrete definition of what remains before BHARAT AI can be called a usable all-India form/service agent. This document is a plan and acceptance contract, not a claim that these features already work.

## Product definition

One Android app, one chat, with two internal workspaces:
- **Mika / Online Agent:** online research, source-grounded planning, multi-step work and approved web tools.
- **Offline Agent:** on-device speech, local commands and explicitly user-enabled Android accessibility functions.
- **Form & Services:** a task-specific flow available from chat; it is not a second app and it does not maintain a permanent Master Profile.

The agent can prepare forms and enter verified fields, but it must stop for the applicant's OTP, CAPTCHA, payment, declarations, biometric checks and final submission. It may report success only after reading the portal's actual acknowledgement/status.

## Existing code found on the branch

- Mika core is imported under `third_party/mika-core/`.
- `MikaAgentRuntime.kt` invokes the imported Mika `AgentLoop`; its model calls use the Cloudflare Worker and its WebView tool adapter is read-only.
- `BharatAgentJsBridge.kt` connects in-app chat to Mika and exposes the user-started Chrome accessibility snapshot path.
- `MikaReadOnlyWebPort.kt` can navigate/read HTTPS pages but deliberately rejects page actions and uploads.
- `LocalDocumentOcr.kt` is local Latin-script OCR for selected images and PDFs; limits are 8 MB and 10 PDF pages.
- `BharatServiceCatalog.kt` and `BharatAgentRuntime.kt` provide initial service intent routing.
- `EligibilityEngine.kt` evaluates externally supplied verified rules; it does not discover or parse current notices itself.
- `BharatAccessibilityService.kt` is registered and can read visible Chrome accessibility text only during an explicitly started task; the user can attach a one-shot snapshot to a Mika question. The current fill engine is limited to uniquely label-matched Chrome text fields and ordinary checkboxes.
- The Android app uses a WebView shell and web assets copied during Gradle preBuild. A movable/resizable in-app WebView popup with minimize/close, URL entry and file-picker handoff has now been added in `MainActivity.kt`; it is not yet build-verified or device-tested.
- The popup's WebView tool remains read-only. The existing reviewed form-fill queue still targets Chrome's Accessibility tree, not the new embedded popup WebView. This is a P0/P1 integration gap; do not claim form filling inside the popup yet.
- `.github/workflows/android-apk.yml` now checks JavaScript syntax, compiles Mika core, assembles a debug APK and uploads it as an artifact. It does not yet run the app's unit/instrumentation tests, lint, or produce a signed release APK.

## Latest implementation update (2026-12-01)

- Commit `7ef3717908cd9abfe1c3f143a335628878a6deb7` fixes missing `Handler` and `Looper` imports discovered by CI in `BharatAccessibilityService.kt`.
- Commit `082de914240f60acc32effc0480301e70f621992` adds the in-app floating browser popup. Commit `43df1707b82fcc0e2594eb0255db62d190cb8798` adds its drag/resize controls, navigation buttons, and file chooser handoff.
- The prior Android build at `b460e213bcf5dd37c2ea79d649cabbbf328ab649` failed at app Kotlin compilation due to the missing imports; Mika core compilation and JavaScript syntax checking passed. A new build for the popup changes is pending and must pass before this code is called buildable.
- The in-app popup is an Activity child window, not a separate Chrome app or system-wide overlay. Chat remains visible behind it. Its page reader can read HTTPS content through Mika's WebView port; page actions and uploads are still disabled in that port. The file picker is present, but end-to-end portal upload/fill is not complete.
- The external Chrome accessibility path is retained as an optional compatibility path; the normal HTTPS open-link callback now targets the in-app popup.

## Remaining implementation work

### P0 — make the current app buildable and testable
1. Add an Android CI workflow: JDK 17, Gradle wrapper validation, `assembleDebug`, unit tests, lint, artifact upload; fail on compile/test errors.
2. Verify all current Kotlin sources compile together, including Mika bridge, OCR, service catalog, eligibility and Accessibility service.
3. Add deterministic unit tests for service routing, eligibility boundaries, file validation, temporary session deletion and agent state transitions.
4. Add a debug-only guest entry that cannot access another user's cloud data; keep production Google/phone sign-in separate.

### P1 — task-scoped document intelligence
1. Implement a `FormSession` with explicit lifecycle: created → collecting → extracting → reviewing → filling → awaiting_user → completed/cancelled.
2. Store selected URIs and extracted text only for the active session; no persistent Master Profile.
3. Validate file signature/MIME, file size, PDF page count, decompression limits and image dimensions before parsing.
4. Add OCR engines by language only after Android runtime/model/license validation. Latin ML Kit is not Hindi OCR. Evaluate a maintained multilingual on-device OCR runtime; package models separately and disclose download/storage size.
5. Extract candidate fields with document/page/confidence provenance; require review for low confidence, duplicates, expired docs and conflicting values.
6. Add a deletion controller for app cache/temp files, in-memory OCR, task DB rows and any server-side temporary uploads. Test deletion after success, cancel, crash recovery and logout. Publish server backup expiry separately.

### P2 — verified notice and eligibility pipeline
1. Build an official-source registry by department/state/service, with HTTPS host allowlists and canonical notice URLs.
2. Fetch and parse official notice HTML/PDF; preserve notice version, publication date, source URL, page/section and retrieval timestamp.
3. Map age cutoff, category relaxation, education, marks, domicile, dates, fee and document rules to typed schemas.
4. Feed only reviewed rules into `EligibilityEngine`; if any essential rule is missing or unverified, return UNKNOWN.
5. Add boundary tests for birthdays/leap years, age cutoff, category aliases, education pathways, percentage rounding, domicile and deadline timezone.

### P3 — controlled website form automation
1. Replace read-only WebPort with a reviewed, capability-based adapter. No arbitrary LLM JavaScript or unrestricted URL access.
2. Build per-portal adapters, not a generic promise that every site can be automated. Each adapter must have a host allowlist, page/field map, supported language, upload rules, recovery steps and test fixtures.
3. Add accessibility tree snapshots and semantic label mapping; fill only allowlisted text/select/date fields; never guess unknown fields.
4. After each batch, reread the page and compare entered values. Show mismatches and pause.
5. Support user-selected document upload only after confirming field mapping and file choice.
6. Pause for OTP/CAPTCHA/payment/declaration/biometric/final submit. Capture portal receipt only after user submission and portal acknowledgement.

### P4 — live overlay and task controls
1. Add a foreground service/window overlay with clear Android permission onboarding, notification, drag/minimize/expand and explicit Stop.
2. Keep chat visible; show current official URL, page, field, docs read, completed/remaining, errors and next user action.
3. Add pause/resume, cancel, navigation-change detection and page reread. Do not run hidden background surveillance.
4. Make Accessibility text available only during the active user-started task and redact secrets from logs/UI traces.

### P5 — Offline Agent
1. Select ONE speech stack after device testing: sherpa-onnx or Vosk. Do not bundle both without evidence.
2. Pick Hindi and multilingual models, check model licenses, APK/asset size, ABI compatibility, RAM, latency and offline behavior.
3. Add speech-to-text, text-to-speech, wake/press-to-talk choice, language switching and offline fallback.
4. Add a narrow allowlisted local action router. Require user confirmation for sensitive actions; no OTP/CAPTCHA bypass or silent control of unrelated apps.

### P6 — account, backend and privacy
1. Firebase Auth Google/phone sign-in with secure session handling; guest mode isolated and temporary.
2. Explicit opt-in chat history sync; user-controlled deletion/export; no document OCR text in chat history unless explicitly sent.
3. Cloudflare Worker request validation, rate limits, origin controls, provider fallback, timeouts, abuse limits and structured redacted logs.
4. Keep provider keys server-side; never include them in APK, source, client config or logs.
5. Encrypt any cloud-stored personal data; define retention/backup expiry; test deletion end-to-end.
6. Handle offline, slow network, provider quota, API failure and portal downtime with clear recovery states.

### P7 — India-wide service coverage
Build a verified catalogue for Central Government + 28 states + 8 UTs, but activate each service only after a tested adapter exists. Initial families:
- Recruitment/exams: Army, Navy, Air Force, Agniveer, Railways, SSC, UPSC, Police, state recruitment.
- Identity: PAN, Aadhaar-authorized services, Voter ID, Passport.
- Certificates: caste, income, domicile, birth/death.
- Education: scholarships, admissions, exams.
- Welfare: pension, ration, public benefit schemes.
- Farmer/labour: PM-Kisan, crop insurance, e-Shram and state services.
- Transport: learner/driving licence, RC, challan.
- Business/tax: Udyam, GST, ITR.
- Utilities and state service centres: electricity/water/gas, e-Mitra and equivalent state portals.

For every catalogue entry store official portal, state scope, language, current status, eligibility source, fee, deadline, supported steps, last verified date and known manual-only steps. Search-only information must not be labelled as a form-filling integration.

## Open-source selection rules

- Mika: already imported; retain its upstream license/NOTICE and keep the integration behind BHARAT AI's own policy/capability boundary.
- Open Jarvis: use only audited Android accessibility/overlay patterns; do not copy its separate app, broad action engine or unrelated dependency tree.
- sherpa-onnx vs Vosk: choose one after model/device benchmark; model weights have separate licenses and are not automatically included with library code.
- Multilingual OCR: no unverified dependency is approved yet. A Python repository is not automatically an Android SDK.
- Every reused repository requires license review for code, dependencies, fonts, datasets and model weights; retain NOTICE/attribution and pin versions/commits.

## Release gates — when we may say "first tested version ready"

- [ ] Clean Android CI build succeeds from a fresh checkout.
- [ ] Unit tests and lint pass.
- [ ] Debug APK artifact installs on a real Android phone.
- [ ] Online Mika chat works through the configured Worker and displays source links when searching.
- [ ] Guest/auth flows behave as specified; no cross-account data exposure.
- [ ] OCR tests cover clear/blurry, multi-page PDF, Hindi and supported regional scripts; unsupported languages are identified.
- [ ] Cancel & Delete removes local task files and extracted text; cloud deletion is verified if cloud storage is used.
- [ ] At least one real portal adapter completes a full dry-run with field reread and mismatch handling.
- [ ] OTP/CAPTCHA/payment/declaration/final-submit pause gates work.
- [ ] Overlay permission, stop, pause/resume and app lifecycle are tested.
- [ ] Offline speech works in airplane mode on target hardware with measured model storage/RAM.
- [ ] Security review covers WebView, Accessibility, file parsing, API keys, logs and server endpoints.

Passing one portal does not mean all India-wide services are supported. Coverage is reported per portal and last-tested date. Cloud free tiers and third-party APIs have quotas and can change; no unlimited-free promise is made.
