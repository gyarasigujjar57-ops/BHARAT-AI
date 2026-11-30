# BHARAT AI — Free Tier, Limits and Cost Register

Last checked: 2026-11-30
Important: provider quotas change by model, account, region and date. This register is not a promise of unlimited service. Confirm actual limits in the connected account before production.

| Service | Free allowance / limit currently documented | Unit and exhaustion behavior | BHARAT AI use and safeguards |
|---|---|---|---|
| Cloudflare Workers Free | 100,000 requests/day; CPU time and other platform limits also apply (including 10 ms CPU per invocation on Free) | Requests/day; platform limits can reject/stop work | Worker API; cap task steps and subrequests; never assume long-running agent jobs fit |
| Cloudflare Workers AI Free | 10,000 Neurons/day | Neurons, not requests; operations can fail after allowance unless plan changes | Last-resort model fallback; show quota exhaustion and stop rather than silently bill |
| Gemini API Free tier | Selected models have free-tier access; RPM/TPM/RPD vary by model/project/region | Model-specific rate limits; 429 or unavailable model | Primary model only when free-tier access is enabled; avoid sending sensitive data; reconfirm exact model quota |
| Groq Free/Developer access | Limits are model/account-specific: RPM, RPD, TPM, TPD and related limits | 429/rate-limit response when exceeded | Backup provider; honor Retry-After and dashboard limits |
| Tavily | 1,000 API credits/month on free plan (request types may consume different credits) | Credits/month; requests may stop when exhausted until reset/upgrade | Optional search adapter; monthly budget guard; do not promise unlimited search |
| GitHub Actions | Standard GitHub-hosted runners for public repositories are free under GitHub's current policy | Usage policy and concurrency limits still apply | CI builds/tests; do not use it as an app backend |
| Tesseract.js | Open-source library; no vendor API quota | Local CPU/RAM/battery and trained-data download size are practical limits | On-device/browser OCR; cap file count, file size and pages |
| PDF.js | Open-source library; no vendor API quota | Local memory/CPU and PDF complexity are practical limits | Local PDF text/rendering; process pages incrementally |
| pdf-lib (candidate) | MIT library; no hosted API quota | Client CPU/memory and document size | Add only when tested in Android WebView |
| LibreTranslate (candidate) | Self-hosted software; no free hosted quota guaranteed | Hosting CPU/RAM/model availability; public instances can impose their own limits | Do not rely on random public instance; AGPL-3.0 obligations need review |
| SearXNG (candidate) | Self-hosted software; no free hosted quota guaranteed | Server resources and upstream search-engine throttling | Search candidate only; AGPL-3.0 and maintenance/hosting required |
| whisper.cpp / Piper (candidate) | Open-source code; no vendor API quota for local execution | Model download/storage, CPU/RAM/battery; voice/model licenses separate | Local voice candidates; benchmark Hindi quality and Android footprint |

## Billing safety policy

- No paid API, paid hosting, R2, paid Workers plan, or paid external browser service is enabled without explicit user approval.
- Never put provider keys in app JavaScript, Android resources or Git.
- On 429/quota exhaustion, use an approved fallback if available; otherwise return a clear unavailable/quota message.
- No infinite retry loops. Use bounded retries with exponential backoff and respect Retry-After.
- Never upgrade a plan automatically or silently.
- Keep a per-provider daily/monthly usage counter where the provider permits it.
- A free-tier account may still have data-use/privacy terms that are unsuitable for sensitive content. Do not send identity documents or sensitive form values to general model APIs.
- OSS software being free to download does not mean hosting, model weights, datasets, bandwidth or compute are free.

## Official pricing / policy references

- Gemini API pricing: https://ai.google.dev/gemini-api/docs/pricing
- Gemini rate limits: https://ai.google.dev/gemini-api/docs/rate-limits
- Groq rate limits: https://console.groq.com/docs/rate-limits
- Cloudflare Workers pricing: https://developers.cloudflare.com/workers/platform/pricing/
- Cloudflare Workers AI pricing: https://developers.cloudflare.com/workers-ai/platform/pricing/
- Tavily pricing: https://tavily.com/#pricing
- GitHub Actions billing: https://docs.github.com/en/billing/managing-billing-for-your-products/managing-billing-for-github-actions/about-billing-for-github-actions
- Tesseract.js: https://github.com/naptha/tesseract.js
- PDF.js: https://github.com/mozilla/pdf.js

Recheck these official pages before release; quotas and terms can change.
