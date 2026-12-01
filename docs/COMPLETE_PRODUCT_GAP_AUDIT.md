# BHARAT AI — complete product gap audit

Audit date: 2026-12-01
Audited branch: integration/mika-single-app
Audited base commit: 87317ea372486f9ff304b61edab292b62f261999
Scope: repository tree, Android app sources, web UI, Cloudflare Worker source, manifest, Gradle dependencies and current workflow configuration.

This is a source-code audit, not a device penetration test, live government-portal test, or proof that Cloudflare secrets are configured correctly.

## Executive result

BHARAT AI is not yet a complete all-in-one product. Mika's agent framework is imported and invoked by Android code, a read-only embedded WebView is present, a Chrome accessibility reader and limited text/checkbox fill prototype exist, and an initial service catalogue and eligibility evaluator exist. The offline agent, multilingual document intelligence, secure account system, broad portal automation and production security controls are not complete.

The Android build for base commit 7518eac4cba2ffc6f7c8b9e59af76a9a7e7d3517 failed because MainActivity.kt used an unresolved EditText singleLine property. Commit 87317ea372486f9ff304b61edab292b62f261999 changes this to setSingleLine(true). Its APK workflow was still running when this audit was written; do not treat the fix as build-verified until CI passes.

## Feature-by-feature status

### Online agent / Mika
- Present: imported Mika core, Android MikaAgentRuntime, AgentLoop invocation, Cloudflare-backed ChatModel, task bridge and bounded agent steps.
- Partial: online chat/search/model fallback path exists in Worker source, but end-to-end AI replies from the installed app and current Worker deployment were not verified in this audit.
- Partial: embedded movable/resizable in-app WebView popup is in MainActivity. MikaReadOnlyWebPort can navigate and read HTTPS page text.
- Missing: browser actions are intentionally read-only. The popup's WebView is not connected to the existing Chrome accessibility fill queue. No verified end-to-end live website field filling in the popup.
- Missing: robust task progress, pause/resume/cancel state recovery and verified completion receipt for real portal tasks.

### Offline agent / phone control
- Added after this audit's base snapshot: a separate upper-corner Offline Agent workspace inside the same BHARAT AI app, with a native local-only starter runtime for time/date, basic arithmetic and process-memory temporary notes. This is not a local LLM.
- Missing: packaged local LLM or validated on-device inference engine and model.
- Missing: Hindi/Marathi/multilingual offline speech recognition, wake/listening controls, offline TTS and voice command routing.
- Partial: user-enabled Android AccessibilityService can read visible Chrome accessibility text and has a basic status overlay. It is not yet integrated as a general offline phone-control agent and does not control arbitrary apps.
- Candidate libraries sherpa-onnx/Vosk are documented as candidates only; no offline speech runtime/model is integrated.

### Languages, spelling and intent understanding
- Partial: prompt asks the online model to answer in the user's language; UI language selector currently exposes Hindi, English and Hinglish only.
- Missing: Marathi and broad Indian-language UI/localization, tested language detection and language-specific response settings.
- Missing: reliable typo correction, phonetic/transliteration normalization (e.g. Hindi typed in Latin script), mixed-language intent parsing and ambiguity confirmation.
- Required safety rule: never silently autocorrect names, parents' names, dates, addresses, category values or identity-document fields. Show original and proposed correction and ask the user to confirm uncertain personal data.

### Forms and government services
- Present: initial service-intent catalogue and deterministic EligibilityEngine.
- Partial: eligibility engine only evaluates rules supplied to it; it does not itself discover current notices or extract authoritative eligibility rules.
- Missing: verified all-India official-source registry for 28 states and 8 UTs, department-specific notice parsers, update timestamps and source provenance.
- Missing: individual tested adapters for PAN, Aadhaar permitted services, voter, passport, recruitment, scholarships, certificates, pension, farmer schemes, labour, transport, tax/business and state e-Mitra-like services.
- Missing: per-portal field maps, supported-language declarations, upload constraints, recovery flows and test fixtures.
- Partial: current fill engine can set uniquely matched ordinary text fields and ordinary checkboxes in Chrome's accessibility tree.
- Missing: reliable select/dropdown, date picker, radio-group, file upload, image/signature upload and post-fill reread/verification for the embedded popup.
- User-only gates must remain: OTP, CAPTCHA, biometric, payment, legal declaration/undertaking and final submission. No bypass.

### Documents and image handling
- Partial: LocalDocumentOcr supports selected JPG/PNG/WebP and PDFs with a 10-page limit; the inspected source documents Latin-script recognition and an 8 MB limit.
- Missing: Hindi/Devanagari, Marathi and other regional-script OCR models validated on Android.
- Missing: document type classification, field extraction with page/source/confidence, duplicate and expiry detection, mismatch review and a tested temporary FormSession lifecycle.
- Missing: integrated photo crop/resize/background conversion, signature cleanup and portal-specific output validation.
- Partial: temporary-clear UI clears selected local draft/OCR state, but it is not proof that chat history, backend logs, crash reports, backups or any server copies are erased.
- Required: no permanent Master Profile. Keep data scoped to one task; test deletion on completion, cancel, logout, crash recovery and any server-side temporary storage.

### Accounts, storage and app services
- Missing in the inspected Android Gradle/manifest sources: Firebase Android SDK/plugin and Firebase Authentication integration.
- Missing: Google sign-in, phone OTP login, secure guest isolation, account lifecycle and consent-based cloud history.
- Missing: verified Firebase/Cloudflare D1 history implementation and data export/deletion workflow.
- No verified production login or multi-user data isolation test was found.

### Security and privacy
- Positive controls found: Android allowBackup=false, cleartext traffic disabled, app Internet permission only, accessibility service requires explicit Android binding permission, browser URL handling checks HTTPS, WebView file/content access disabled and mixed content blocked, OCR reads user-selected URIs locally, and secrets are referenced as Worker environment bindings rather than embedded in the checked Android source.
- Critical gaps found in Worker source: CORS allows every origin; no Firebase/JWT user authentication or ownership check was found; no per-user/IP rate limiter or quota enforcement was found; no application-level abuse prevention sufficient for a public model-proxy endpoint was found.
- Missing: strict origin allowlist, authenticated requests, per-account quotas, rate limiting, bot/abuse controls, request auditing, alerting, security headers, dependency/SBOM scanning, secret rotation procedure and incident response.
- Missing: verified encryption/key management and retention/deletion policy for any server-side data. The current inspected app does not establish a complete server-side document vault.
- A claim that “no hacker can ever do anything” is not technically honest. The target must be layered protection, least privilege, tested isolation, monitoring and fast revocation—not a guarantee of invulnerability.
- Do not expose Gemini/Groq/Tavily secrets in Android APK, web JavaScript, public GitHub or logs. Rotate any secret that was ever committed or shared.

### Build, testing and release
- Existing workflow checks web JavaScript syntax, compiles Mika core, assembles a debug APK and uploads an artifact on success.
- Missing: app unit tests, Android instrumentation tests, lint/static analysis, dependency vulnerability scanning, accessibility/form-fill tests, multilingual OCR test corpus and portal sandbox tests.
- Missing: repeatable release signing, Play release preparation, crash monitoring and device compatibility matrix.
- A successful GitHub build alone does not prove the APK works on the user's phone or that a government portal can be completed.

## Priority order before claiming “all-in-one works”

P0 — make CI green; add tests and verify the APK on a real Android device; lock down the Worker with authentication, origin restrictions and rate limits before public use.

P1 — connect the in-app popup page reader to a safe reviewed form adapter; support and verify common text fields; add reread/compare after each fill; keep OTP/CAPTCHA/payment/declaration/final submit user-controlled.

P2 — implement task-scoped FormSession and tested Cancel & Delete; multilingual OCR evaluation; name/date/parent-name extraction with provenance and user confirmation.

P3 — add official-source registry and individual state/department portal adapters; connect EligibilityEngine to dated, source-backed rules and boundary tests.

P4 — implement the Offline Agent workspace, one selected Hindi/multilingual offline speech engine and local model only after real-device RAM/storage/latency tests.

P5 — complete account/auth/history only with consent and isolation; add broad language detection, transliteration and typo correction with confirmation for personal fields; add release monitoring and security review.

## Acceptance rule

A feature is “done” only when its Android UI is connected, backend/model permissions are configured, a test demonstrates the real behavior, failure states are handled, and privacy/security constraints are verified. A catalogue entry, imported repository, prompt instruction, placeholder button or README statement is not proof of a working feature.


## Follow-up implementation added after the audit snapshot

On 2026-12-01 the branch received:
- `OfflineAgentRuntime.kt`: network-free local commands for IST time/date, basic two-number arithmetic, temporary in-process notes and help.
- `BharatAgentJsBridge`: separate status/command methods for Offline Agent.
- `MainActivity`: instantiates the offline runtime inside the same Android app.
- `index.html`, `app.js`, `styles.css`: upper-corner Offline Agent button and a distinct workspace panel, explicitly separated from Mika Online.
- The panel warns that a local AI model, offline voice and broad phone control are not yet present.

This is a functional starter workspace, not completion of the Offline Agent requirements. The latest Android APK build must pass CI and be installed/tested on a real device before release claims.


## Latest verified source update — 2026-12-01

- `BharatAccessibilityService.kt` now filters password/PIN input nodes and Android 14+ nodes marked accessibility-sensitive before extracting Chrome page text. This is a targeted reuse of the privacy filtering pattern reviewed in the MIT-licensed Jarvis project.
- This reduces accidental exposure of sensitive fields to the online agent; it is not a complete security audit and does not replace portal-specific data minimization.
- CI was green for the preceding commit `d69277ac3620b222605163a13be0a185b1fd8245` (debug APK artifact uploaded). CI for the new privacy-filter change is running and is not yet marked green.
- Still not integrated: Sherpa-ONNX runtime/model, offline voice, local LLM, general Android action planner, multilingual OCR, production portal adapters, Firebase authentication/history, and Worker authentication/rate limiting.


## Form-filling reliability hardening — 2026-12-01

- `BharatFormFillEngine.kt` now requires normalized exact label matches. The previous substring matching could select a field with a merely similar label; that permissive fallback has been removed.
- A text field is reported as `filled` only if the accessibility action succeeds and a fresh read-back exactly matches the requested value.
- A checkbox is reported as `filled` only if a fresh read-back confirms the requested checked state.
- Failed read-back is reported as `verification_failed`; it is not counted as filled. No form submission is performed.
- This still targets the Chrome accessibility tree only. Embedded WebView form filling, dropdowns, date pickers, file uploads, portal-specific validation and full end-to-end official-site tests remain incomplete.
- CI for commit `afd328920402510f633da0816dce507edf57a8c6` is running; do not treat this commit as build-verified until the check finishes successfully.

## Reviewed form execution guard — 2026-12-01

- A queued Chrome form-fill request is now bound to a SHA-256 fingerprint of the visible Chrome accessibility text snapshot that was available when the user reviewed the proposed values.
- Before acting, the service compares the current visible page snapshot with that fingerprint. If it differs, the queued fill is discarded and the user is asked to reread the page. This is a conservative page-change guard, not a cryptographic identity for the remote website and not a substitute for a real portal URL/origin binding.
- Each reviewed queue is consumed before the first accessibility action so accessibility change events cannot replay the same request.
- The result now distinguishes a processed request from complete verification and reports the number of fields whose values were read back. Partial or failed fields are not described as a completed form.
- The app UI displays verified counts and a safety-stop reason. No submit action was added.
- This change has not yet passed a CI build or real-device/official-portal test. The latest build run must be checked against the exact current branch head before release claims.
