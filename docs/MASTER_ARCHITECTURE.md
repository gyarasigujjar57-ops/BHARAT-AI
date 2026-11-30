# BHARAT AI — Master Architecture & Integration Plan

Last reviewed: 2026-11-30
Target branch: integrate-existing-oss-tools
Product: Hindi-first, India-focused autonomous AI work platform.

## 1. Product contract

BHARAT AI accepts a user's goal, plans the steps, selects the required tools, executes permitted steps, checks the result, recovers from recoverable failures, and reports what was completed and what still needs the user. It is not just a chat UI.

Do not claim a task is complete unless the tool or official website returned evidence of completion. If a provider is unavailable, explain the failure and use an approved fallback. Never fabricate search results, government rules, application status, or file outputs.

## 2. Runtime layout

- Android app: existing Java WebView shell. Native bridge is limited to explicit user actions (file picker, later camera/share/notifications). Do not expose arbitrary filesystem access to page JavaScript.
- Web/PWA client: existing index.html, styles.css and app.js. Owns UI, streaming display, local document processing, user confirmations and local drafts.
- Cloudflare Worker: existing worker/index.js. Owns request routing, provider selection, bounded agent orchestration, public-source search adapters, safe server-side integrations and non-sensitive telemetry.
- AI providers: Gemini primary; Groq and Cloudflare Workers AI as fallbacks, subject to current account/model availability and quota.
- Local tools: existing PDF.js and Tesseract.js. Prefer local processing for personal documents.
- Persistence: no production user database/auth is currently verified. Add authentication and history only after threat model, access-control tests and explicit data-retention design. Sensitive document vault remains device-local by default.

## 3. Autonomous task lifecycle

1. Classify intent: chat, search/research, document, voice, translation, study, recruitment/scheme, government form, or unsupported.
2. Build a bounded plan: list steps, required tools, expected outputs, risk level and whether user approval is needed.
3. Select tool: local tool first for local files; official API/source first for public facts; AI provider only for language/reasoning.
4. Execute: one step at a time; parallelize only independent, safe steps. Enforce timeout, request budget, file-size and retry limits.
5. Verify: validate tool output, source domain/date, file existence, schema and completion evidence.
6. Recover: retry transient errors with backoff; switch provider only for eligible errors; do not retry invalid requests or permission failures indefinitely.
7. Ask the user only at a genuine decision boundary: ambiguous data, sensitive permission, OTP/CAPTCHA, payment, legal declaration, biometric action or final submission.
8. Report: completed steps, evidence/source, remaining user action, provider/feature limitations and any partial failure.

## 4. Tool and agent boundaries

- Agent planner: decomposes goals; it does not itself have unrestricted system access.
- Tool registry: allowlisted tools with typed input/output schemas, permissions, timeout and cost/quota metadata.
- Executor: runs only registered tools and enforces per-task step/time budgets.
- Memory: short-term conversation context first. Persistent memory must be opt-in and deletable; never store OTPs, passwords, Aadhaar/PAN numbers or raw identity documents.
- Browser/form adapter: allowlisted official domains only, one portal adapter at a time. No CAPTCHA/OTP bypass, no stealth/evasion, no silent payment/declaration/final submit.
- Search: return source URL, title, retrieval time and snippet; official claims require official source verification.
- Provider router: choose the cheapest/fastest suitable available provider; fail over on timeout, 429 or eligible 5xx/model availability errors. Do not fan out every request to every provider.

## 5. Security and privacy requirements

- Never commit API keys. Store provider keys as Cloudflare Worker secrets.
- Production CORS must allow only known app origins; wildcard CORS is not acceptable for authenticated endpoints.
- Add server-side validation, rate limits, payload limits, timeouts, abuse controls and structured error responses.
- Never log prompt bodies, document text, tokens, identity values or request headers containing credentials.
- Local OCR results must not be uploaded automatically. User must explicitly choose any cloud action and see what data will be sent.
- Do not route Aadhaar/PAN, bank credentials, OTP, passwords, signatures or full identity documents to general AI APIs.
- Use official portal directly for submission. User retains control of OTP, CAPTCHA, biometric, payment, declaration and final submit.
- Keep secrets and production bindings out of client code and repository.

## 6. Performance plan

- Stream model output as soon as safe to do so.
- Route deterministic tasks (math, date conversion, PDF metadata, local OCR) away from LLM calls.
- Cache only public, non-personal data with source timestamp and bounded TTL.
- Reuse connections/provider clients where runtime supports it; set strict provider timeouts.
- Parallelize independent search/source checks, not sequential dependent steps.
- Keep mobile payloads small; process PDFs page-by-page and cap pages/file size.
- Track p50/p95 first-token latency, full-response latency, tool latency, error rate, fallback rate and task completion rate.
- "10x faster" is a target to benchmark, not a current claim. Compare the same tasks, device, network and provider conditions.

## 7. Integration sequence

P0 — Stabilize existing foundation:
- Audit and test Worker routes, Gemini/Groq/Workers AI fallback and search adapter.
- Correct model configuration; add deterministic mock tests and privacy-boundary tests.
- Review CORS, logging, request limits, rate limits and retry behavior.
- Complete PDF/OCR Android picker tests and PWA offline behavior.

P1 — Reuse proven OSS components:
- PDF editing: pdf-lib after bundle-size and mobile tests.
- Document conversion: MarkItDown only as a separate service if hosting is available and license/dependency review passes.
- Translation: evaluate LibreTranslate self-hosting; do not rely on a random public instance.
- Voice: evaluate whisper.cpp for on-device STT and Piper for local TTS; model size, Hindi quality and Android integration must pass tests.
- Indic language tools: evaluate AI4Bharat/IndicTrans2 and Indic NLP resources; check each model/dataset license separately.

P2 — Bounded agent execution:
- Prefer Cloudflare Agents SDK / Durable Objects only after Workers compatibility, persistence and quota tests.
- Start with a small typed tool registry and deterministic workflows; do not add a large agent framework just for branding.
- Add task progress, pause, resume, stop, timeout and recovery.

P3 — Government Form AI:
- Official-source registry and recruitment/scheme notice parser.
- Local document OCR and field review.
- One demo/test portal adapter, then one real portal with permission and regression tests.
- Local field mapping; no sensitive field values sent to LLM.
- User-controlled final actions.

P4 — Accounts and release:
- Firebase Auth or another identity provider only after exact free limits, privacy and account configuration are checked.
- Non-sensitive chat metadata/history with per-user authorization.
- Optional encrypted sync only after a separate security review.
- Real-device, slow-network, accessibility, security and release tests.

## 8. Definition of done

A component is integrated only when its code is in this repository, its license and runtime fit are recorded, UI is connected, success/error/offline states work, automated tests pass, and Android/Web behavior is checked. A public repository link or a successful compile alone does not count as integration.
