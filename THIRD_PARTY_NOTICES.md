# Third-party notices

BHARAT AI currently loads the following browser libraries from pinned jsDelivr package URLs in `index.html`:

- **Tesseract.js 5.x** — Apache License 2.0. Source: https://github.com/naptha/tesseract.js
- **PDF.js 3.11.174 (pdfjs-dist)** — Apache License 2.0. Source: https://github.com/mozilla/pdf.js

The Tesseract language data files and PDF.js worker are fetched separately at runtime. Their exact versions and any bundled/transitive notices must be retained when the libraries are vendored locally. This notice is an inventory, not a claim that the app is fully offline.

Other runtime services (Gemini, Groq, Cloudflare Workers AI and optional Tavily) are hosted APIs, not open-source libraries bundled into this repository. Their own account terms, quotas and privacy policies apply.
