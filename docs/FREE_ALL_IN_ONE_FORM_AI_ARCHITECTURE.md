# BHARAT AI — Free-first all-in-one form automation architecture

This file is an implementation contract, not a claim that the features below are already complete.

## User journey

1. User says the service/recruitment name or selects a category.
2. Agent searches for the exact current notification and accepts rules only from the official department portal or official notification PDF.
3. Agent extracts post-wise eligibility, age cutoff, category relaxations, education, marks, state/domicile, dates, fees and document list. Every extracted rule stores the source URL, notice title, page/section and retrieval date.
4. Agent asks only for facts that are missing from the candidate profile. Candidate can attach multiple images/PDFs.
5. On-device document pipeline performs file-type/size/page checks, image cleanup, OCR, page grouping and field extraction. Each field stores document name, page, confidence and verification state. Conflicts are shown to the candidate; low-confidence OCR is never silently accepted.
6. Deterministic EligibilityEngine evaluates only the structured rules supplied from that verified notice. A missing rule or candidate fact means UNKNOWN, not an invented pass.
7. Agent produces a tailored checklist and fills only mapped fields on the verified portal. It batches safe, high-confidence fields and rereads the page to verify values. Unknown fields are left blank and surfaced.
8. Candidate completes OTP, CAPTCHA, payment, declarations, biometric checks and final submit. The app then displays the portal's actual acknowledgement/status; it must not invent a successful submission.

## Modules required

- Notice discovery: official-domain allowlist, search result provenance, PDF download and parser, effective-date/version tracking.
- Document intelligence: multi-file intake, OCR for Hindi/English/regional scripts, PDF text + scanned-page OCR, quality/duplicate/expiry checks, document-to-field extraction.
- Temporary Form Session only: keep extracted document facts only for the active task; no persistent Master Profile. On completion or Cancel & Delete, clear selected documents, extracted fields, OCR text, temporary files and caches. Any server-side deletion and backup expiry must be implemented and verified before claiming full deletion.
- Eligibility: versioned rules model and deterministic evaluator; unit tests for age cutoff, leap-day birthdays, category relaxation, education, percentage, domicile and missing data.
- Portal automation: per-portal adapters with explicit domain allowlists, page snapshots, semantic label mapping, safe batch fill, reread/verification, retry and pause states. No arbitrary URL proxy.
- Overlay/chat: movable/minimizable browser panel, persistent chat, progress events, stop/pause/resume, sent/received/error states.
- Human approval: OTP, CAPTCHA, payment, declarations, biometric and final submit always require the applicant.
- Audit: local event log of source, extracted facts, field mappings, edits and final portal acknowledgement.

## Free-first implementation choices

- Keep Android/Kotlin, Android WebView, ML Kit OCR and existing open-source Mika core.
- Evaluate PaddleOCR for multilingual OCR only after confirming Android packaging, model size, runtime and license notices; its upstream Python toolkit is not a drop-in Android dependency.
- Evaluate Open Jarvis as a source of Android Accessibility patterns, but do not merge its full app or grant broad device control without a permission and security review.
- Prefer public official notices and free/open-source libraries. No paid API is required for the deterministic profile, OCR experiments or rule evaluation.
- Cloud inference/search may have free tiers or quotas and can change. Do not describe Gemini/Groq/Tavily or hosting as unlimited/free forever. The app must expose provider configuration and local fallback; never ship API keys in the APK.

## Security and privacy requirements

- Process selected document bytes locally by default. Do not upload Aadhaar/PAN scans, full IDs, signatures or biometrics to an AI provider.
- Never store raw documents in logs or analytics. Encrypt profile data at rest and require explicit opt-in before cloud sync.
- Validate MIME type, actual file signature, size, page count and decompression limits. Handle malformed PDFs/images safely.
- Use official HTTPS domains and per-portal adapters. Never allow an LLM to execute arbitrary JavaScript, shell commands or unrestricted Accessibility actions.
- Accessibility automation must be opt-in, visible, scoped to the current form task and stoppable at any time.
- OTP, CAPTCHA, payment, declarations, biometrics and final submission remain applicant-controlled.

## Current implementation status (2026-11-30)

Implemented in repository: Mika core integration, basic local Latin OCR prototype, image/PDF intake prototype, initial Form AI workflow and a read-only HTTPS WebView page reader.

Added in this change: deterministic eligibility evaluator that accepts externally verified rules and reports ELIGIBLE / NOT_ELIGIBLE / UNKNOWN. It does not contain current recruitment limits and is not yet wired into the UI or official notice parser.

Still missing: production multilingual OCR integration, official notice parser/source registry, tested per-portal adapters, safe autofill and reread verification, draggable overlay, full Android Accessibility workflow, Firebase auth/sync, verified temporary-data deletion, and end-to-end testing against real portals.

A successful APK compile is not proof that a real application can be completed. Each supported portal needs repeatable test cases and explicit acceptance results.


## Live form reading and assisted actions (implementation status)

- The Android AccessibilityService is user-enabled and restricted to the Chrome package. It captures visible accessibility-tree text only while the user has explicitly enabled browser assistance.
- A movable, collapsible `TYPE_ACCESSIBILITY_OVERLAY` panel is shown during the assisted session. It can display the latest short Mika explanation/status and can stop the session.
- Chrome snapshots are held in memory and shared with Mika only when the user presses the one-time page-sharing control. The UI clears the local snapshot after sending or when assistance is stopped.
- The form review panel lets the user edit proposed text values and toggle ordinary checkbox proposals before queuing them.
- The Android form engine matches visible labels conservatively. It can set uniquely matched editable text fields and click uniquely matched ordinary checkboxes to the reviewed checked/unchecked state. It refuses ambiguous matches and blocks password, OTP, CAPTCHA, PIN, payment, bank credentials, consent, terms, declaration, eligibility certification, confirmation and submit gates.
- Dropdowns, date pickers, radio groups, file uploads, signatures, CAPTCHA, OTP, payment, legal declarations and final submission remain user-controlled and are explained as manual steps.
- Local browser OCR uses PDF.js text extraction first and Tesseract.js `eng+hin` for scanned pages; the current UI permits up to 10 files, 20 MB each and 50 pages per PDF. The user must review extracted text. A maximum of 30,000 characters is inserted into a chat request at a time.
- The overlay and Chrome integration are a general page-reading foundation, not a guarantee that every government portal exposes accessible labels or permits automation. Canvas-rendered controls, inaccessible custom widgets, login walls, site changes and anti-bot protections require manual handling or a separately tested adapter.
- No real government portal end-to-end test or physical-device verification is claimed by this implementation. The APK build workflow must pass before distributing a build.


## Android CI

The Android APK workflow no longer cancels an in-progress build merely because another commit is pushed. This keeps the final branch build from being cancelled by rapid sequential commits.
