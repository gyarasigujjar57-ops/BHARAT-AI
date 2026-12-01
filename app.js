const API_BASE_URL = "https://bharat-ai-api.gyarasigujjar57.workers.dev";
const chat = document.querySelector("#chat");
const form = document.querySelector("#form");
const input = document.querySelector("#message");
const send = document.querySelector("#send");
const connection = document.querySelector("#connection");
let activeMode = "assistant";
const mikaPendingReplies = new Map();
let includeChromePageNext = false;
let mikaRequestSequence = 0;
window.onMikaReply = (requestId, ok, answer) => {
  const pending = mikaPendingReplies.get(String(requestId));
  if (!pending) return;
  mikaPendingReplies.delete(String(requestId));
  clearTimeout(pending.timer);
  const overlayText = String(answer || "").replace(/\[\[BHARAT_FORM_FILL\]\][\s\S]*?\[\[\/BHARAT_FORM_FILL\]\]/gi, "").replace(/\s+/g, " ").trim().slice(0, 240);
  try { window.BharatAgent?.updateFormOverlayStatus?.(ok ? "BHARAT AI: " + overlayText : "BHARAT AI: " + overlayText); } catch (_) {}
  if (ok) pending.resolve(String(answer || ""));
  else pending.reject(new Error(String(answer || "Mika Agent अनुरोध पूरा नहीं कर पाया।")));
};
function askMikaNative(question, history, pageText = "") {
  return new Promise((resolve, reject) => {
    if (!window.BharatAgent?.runMikaChat) { reject(new Error("Mika native bridge उपलब्ध नहीं है।")); return; }
    const requestId = "mika-" + (++mikaRequestSequence) + "-" + Date.now();
    const timer = setTimeout(() => {
      mikaPendingReplies.delete(requestId);
      reject(new Error("Mika Agent का जवाब समय पर नहीं आया।"));
    }, 90000);
    mikaPendingReplies.set(requestId, { resolve, reject, timer });
    try {
      const state = window.BharatAgent.runMikaChat(requestId, String(question || ""), JSON.stringify(history || []), String(pageText || ""));
      if (state !== "started") {
        clearTimeout(timer);
        mikaPendingReplies.delete(requestId);
        reject(new Error("Mika Agent शुरू नहीं हो पाया।"));
      }
    } catch (error) {
      clearTimeout(timer);
      mikaPendingReplies.delete(requestId);
      reject(error);
    }
  });
}
// One unified BHARAT AI interface. Form intent is detected automatically or
// set internally by document/portal helper actions; no visible mode switch.
function setMode(mode) { activeMode = mode === "form" ? "form" : "assistant"; }
function detectServiceCategory(question) {
  const q = String(question || "").toLowerCase();
  if (/\bpan\b|पैन कार्ड/.test(q)) return "pan";
  if (/e.?mitra|ई.?मित्र/.test(q)) return "emitra";
  if (/certificate|प्रमाणपत्र|जाति प्रमाण|मूल निवास|आय प्रमाण/.test(q)) return "certificate";
  if (/recruitment|bharti|भर्ती|नौकरी|आवेदन/.test(q)) return "recruitment";
  if (/scholarship|छात्रवृत्ति|स्कॉलरशिप/.test(q)) return "scholarship";
  if (/pension|पेंशन/.test(q)) return "pension";
  if (/farmer|किसान|कृषि/.test(q)) return "farmer";
  if (/vehicle|driving licence|ड्राइविंग लाइसेंस|वाहन/.test(q)) return "vehicle";
  return "other";
}
function startNativeServiceTask(question) {
  if (!window.BharatAgent?.startServiceTask) return null;
  try {
    return JSON.parse(window.BharatAgent.startServiceTask(
      detectServiceCategory(question), String(question || "").slice(0, 240)
    ));
  } catch (_) { return null; }
}
function detectRequestMode(question) {
  const q = String(question || "").toLowerCase();
  const formTerms = [
    "form", "pan", "pan card", "पैन", "e-mitra", "emitra", "ई-मित्र", "आवेदन", "भरना है", "भरने में", "भर्ती", "नौकरी का आवेदन",
    "प्रमाणपत्र", "जाति प्रमाणपत्र", "आय प्रमाणपत्र", "मूल निवास",
    "छात्रवृत्ति", "स्कॉलरशिप", "पेंशन", "लाइसेंस", "रजिस्ट्रेशन",
    "admit card", "सरकारी योजना", "सरकारी पोर्टल", "आवेदन करना"
  ];
  return activeMode === "form" || formTerms.some(term => q.includes(term)) ? "form" : "assistant";
}

function addMessage(text, role) {
  const wrap = document.createElement("div");
  wrap.className = "message " + role;
  const bubble = document.createElement("div");
  bubble.className = "bubble";
  bubble.textContent = text;
  wrap.append(bubble);
  chat.append(wrap);
  chat.scrollTop = chat.scrollHeight;
  return bubble;
}

function hideWelcome() {
  const welcome = document.querySelector("#welcome");
  const formStart = document.querySelector("#formStart");
  if (welcome) welcome.hidden = true;
  if (formStart) formStart.hidden = true;
}

// Privacy-first MVP: conversation history exists only in the current page session.

function getHistory() {
  return [...chat.querySelectorAll(".message")]
    .map(el => {
      const bubble = el.querySelector(".bubble");
      const text = bubble?.textContent?.trim() || "";
      if (!text || bubble?.dataset.failed === "true" || bubble?.dataset.pending === "true") return null;
      if (el.classList.contains("user")) return { role: "user", parts: [{ text }] };
      if (el.classList.contains("bot")) return { role: "model", parts: [{ text }] };
      return null;
    }).filter(Boolean).slice(-12);
}

// Render common Markdown safely: no raw HTML is ever inserted into the page.
function bindExternalLink(link, url) {
  link.href = url;
  link.target = "_blank";
  link.rel = "noopener noreferrer";
  link.addEventListener("click", event => {
    if (!window.BharatAgent?.openChromeUrl) return;
    event.preventDefault();
    try {
      const result = window.BharatAgent.openChromeUrl(url);
      if (result !== "opening") link.title = "केवल HTTPS वेबसाइट खोली जा सकती है।";
    } catch (_) { link.title = "वेबसाइट नहीं खुल सकी।"; }
  });
}

function appendInline(parent, text) {
  const pattern = /(\[[^\]]+\]\(https?:\/\/[^)\s]+\)|https?:\/\/[^\s<]+|\*\*[^*]+\*\*|`[^`]+`|\*[^*]+\*)/g;
  let last = 0, match;
  while ((match = pattern.exec(text)) !== null) {
    if (match.index > last) parent.append(document.createTextNode(text.slice(last, match.index)));
    const token = match[0];
    if (token.startsWith("[")) {
      const parsed = token.match(/^\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)$/);
      if (parsed) {
        const link = document.createElement("a");
        bindExternalLink(link, parsed[2]);
        link.textContent = parsed[1];
        parent.append(link);
      }
    } else if (/^https?:\/\//i.test(token)) {
      const link = document.createElement("a");
      bindExternalLink(link, token);
      link.textContent = token;
      parent.append(link);
    } else {
      const node = token.startsWith("**") ? document.createElement("strong")
        : token.startsWith("`") ? document.createElement("code") : document.createElement("em");
      node.textContent = token.startsWith("**") ? token.slice(2, -2) : token.slice(1, -1);
      parent.append(node);
    }
    last = pattern.lastIndex;
  }
  if (last < text.length) parent.append(document.createTextNode(text.slice(last)));
}

function renderMarkdown(element, markdown) {
  element.replaceChildren();
  const lines = markdown.replace(/\r/g, "").split("\n");
  let list = null, listKind = "";
  const closeList = () => { list = null; listKind = ""; };
  for (const raw of lines) {
    const line = raw.trimEnd();
    if (!line.trim()) { closeList(); continue; }
    const heading = line.match(/^\s{0,3}(#{1,3})\s+(.+)$/);
    const bullet = line.match(/^\s*[-*+]\s+(.+)$/);
    const numbered = line.match(/^\s*\d+[.)]\s+(.+)$/);
    if (heading) {
      closeList();
      const h = document.createElement("h" + heading[1].length);
      appendInline(h, heading[2]); element.append(h);
    } else if (bullet || numbered) {
      const kind = bullet ? "ul" : "ol";
      if (!list || listKind !== kind) {
        closeList(); list = document.createElement(kind); listKind = kind; element.append(list);
      }
      const li = document.createElement("li");
      appendInline(li, (bullet || numbered)[1]); list.append(li);
    } else {
      closeList();
      const p = document.createElement("p"); appendInline(p, line); element.append(p);
    }
  }
  chat.scrollTop = chat.scrollHeight;
}

// Read the real token stream from the backend; no simulated typing.
function renderAnswerWithFill(element, answer) {
  const match = String(answer || "").match(/\[\[BHARAT_FORM_FILL\]\]([\s\S]*?)\[\[\/BHARAT_FORM_FILL\]\]/i);
  const cleanAnswer = match ? String(answer).replace(match[0], "").trim() : String(answer || "");
  renderMarkdown(element, cleanAnswer);
  if (!match) return;
  let payload;
  try { payload = JSON.parse(match[1].trim()); } catch (_) { return; }
  const fields = Array.isArray(payload.fields) ? payload.fields.filter(item =>
    item && typeof item.label === "string" && typeof item.value === "string" &&
    item.label.trim() && item.value.trim()
  ).slice(0, 40) : [];
  const checkboxItems = Array.isArray(payload.checkboxes) ? payload.checkboxes.filter(item =>
    item && typeof item.label === "string" && item.label.trim() &&
    typeof item.checked === "boolean"
  ).slice(0, 20) : [];
  const manualSteps = Array.isArray(payload.manual_steps)
    ? payload.manual_steps.filter(step => typeof step === "string" && step.trim()).slice(0, 20)
    : [];
  if (!fields.length && !checkboxItems.length && !manualSteps.length) return;
  const panel = document.createElement("section");
  panel.className = "form-fill-review";
  const heading = document.createElement("strong");
  heading.textContent = "फॉर्म में भरने के लिए प्रस्तावित जानकारी";
  panel.append(heading);
  const note = document.createElement("p");
  note.textContent = "हर नाम और मान जाँचें। बटन दबाने पर केवल मिलान वाले टेक्स्ट बॉक्स भरेंगे; कोई Submit, भुगतान या घोषणा नहीं होगी।";
  panel.append(note);
  const list = document.createElement("div");
  const fieldInputs = [];
  fields.forEach(field => {
    const item = document.createElement("label");
    item.style.display = "grid";
    item.style.gap = "4px";
    item.style.margin = "8px 0";
    const name = document.createElement("span");
    name.textContent = field.label;
    const value = document.createElement("input");
    value.type = "text";
    value.autocomplete = "off";
    value.maxLength = 500;
    value.value = field.value;
    value.setAttribute("aria-label", field.label + " की जाँच की गई जानकारी");
    item.append(name, value);
    list.append(item);
    fieldInputs.push({ label: field.label, input: value });
  });
  panel.append(list);
  const checkboxInputs = [];
  if (checkboxItems.length) {
    const checkboxHeading = document.createElement("strong");
    checkboxHeading.textContent = "सामान्य टिक बॉक्स — भरने से पहले जाँचें";
    checkboxHeading.style.display = "block";
    checkboxHeading.style.marginTop = "10px";
    panel.append(checkboxHeading);
    checkboxItems.forEach(item => {
      const label = document.createElement("label");
      label.style.display = "flex";
      label.style.alignItems = "center";
      label.style.gap = "8px";
      label.style.margin = "8px 0";
      const control = document.createElement("input");
      control.type = "checkbox";
      control.checked = item.checked;
      const text = document.createElement("span");
      text.textContent = item.label;
      label.append(control, text);
      panel.append(label);
      checkboxInputs.push({ label: item.label, input: control });
    });
  }
  if (manualSteps.length) {
    const manualHeading = document.createElement("strong");
    manualHeading.textContent = "ये काम आपको स्वयं पूरे करने होंगे";
    manualHeading.style.display = "block";
    manualHeading.style.marginTop = "10px";
    const manualList = document.createElement("ul");
    manualSteps.forEach(step => {
      const item = document.createElement("li");
      item.textContent = step.slice(0, 240);
      manualList.append(item);
    });
    panel.append(manualHeading, manualList);
  }
  const button = document.createElement("button");
  button.type = "button";
  button.textContent = "जाँची हुई जानकारी और सामान्य टिक बॉक्स भरें";
  const status = document.createElement("p");
  status.setAttribute("role", "status");
  button.addEventListener("click", () => {
    if (!window.BharatAgent?.fillChromeFields) {
      status.textContent = "Android फॉर्म-फिल सुविधा उपलब्ध नहीं है।";
      return;
    }
    button.disabled = true;
    status.textContent = "मिलान वाले फ़ील्ड भरे जा रहे हैं…";
    try {
      const reviewedFields = [
        ...fieldInputs.map(item => ({ label: item.label, value: item.input.value.trim() })).filter(item => item.value),
        ...checkboxInputs.map(item => ({ label: item.label, value: item.input.checked ? "__CHECKED__" : "__UNCHECKED__" }))
      ];
      const result = JSON.parse(window.BharatAgent.fillChromeFields(JSON.stringify(reviewedFields)));
      if (result.queued) {
        status.textContent = "जाँची हुई जानकारी कतार में है। Chrome में लौटें; ऐप मिलान वाले टेक्स्ट फ़ील्ड और सामान्य टिक बॉक्स पर काम करेगा। सहमति/घोषणा/Submit नहीं छुएगा। फिर परिणाम जाँचें।";
      } else {
        status.textContent = "फॉर्म भरना शुरू नहीं हुआ: " + String(result.error || "अनुमति या Chrome पेज जाँचें।");
      }
    } catch (_) {
      status.textContent = "फॉर्म भरने का परिणाम नहीं मिला। वेबसाइट और अनुमति जाँचें।";
    } finally { button.disabled = false; }
  });
  const checkButton = document.createElement("button");
  checkButton.type = "button";
  checkButton.textContent = "Chrome में भरने का परिणाम जाँचें";
  checkButton.addEventListener("click", () => {
    try {
      const raw = window.BharatAgent?.getChromeFillResult?.() || "";
      if (!raw) { status.textContent = "अभी परिणाम नहीं मिला। Chrome में फॉर्म खुला रखें और फिर जाँचें।"; return; }
      const result = JSON.parse(raw);
      const filled = Number(result.filled || 0);
      const total = Number(result.requested || fields.length);
      const details = Array.isArray(result.results)
        ? result.results.filter(item => item.status !== "filled")
            .map(item => item.label + ": " + item.status).join(" · ").slice(0, 500)
        : "";
      const verified = Number(result.verified || 0);
      status.textContent = result.ok
        ? (result.complete ? "सभी " : "केवल ") + verified + "/" + total +
          " फ़ील्ड ताज़ा पढ़कर सत्यापित हुए। " +
          (details ? "बाकी: " + details + "। " : "") +
          "Dropdown, तारीख और दस्तावेज़ अपलोड स्वयं जाँचें। कोई Submit नहीं किया गया।"
        : "सुरक्षा के लिए प्रक्रिया रोकी गई: " +
          String(result.error || "पेज बदल गया या परिणाम सत्यापित नहीं हुआ।") +
          " पेज दोबारा पढ़ें और फिर प्रयास करें।";
    } catch (_) { status.textContent = "परिणाम पढ़ा नहीं जा सका।"; }
  });
  panel.append(button, checkButton, status);
  element.append(panel);
  chat.scrollTop = chat.scrollHeight;
}

async function readLiveReply(response, element) {
  let activity = element.querySelector(".live-activity");
  const streamText = document.createElement("span");
  streamText.className = "stream-text";
  if (!activity) {
    activity = document.createElement("div");
    activity.className = "live-activity";
    activity.textContent = "AI जवाब लिख रहा है…";
    element.replaceChildren(activity);
  } else {
    activity.textContent = "AI जवाब लिख रहा है…";
  }
  element.append(streamText);

  if (!response.body?.getReader) {
    const data = await response.json();
    const answer = data.reply || "";
    renderMarkdown(element, answer);
    return answer;
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "", fullText = "";
  const consumeEvent = event => {
    const data = event.split("\n")
      .filter(line => line.startsWith("data:"))
      .map(line => line.slice(5).trim())
      .join("\n");
    if (!data || data === "[DONE]") return;
    let packet;
    try { packet = JSON.parse(data); } catch (_) { return; }
    if (packet.error) throw new Error(packet.error);
    if (packet.status && activity) activity.textContent = packet.status;
    if (packet.text) {
      if (activity) activity.textContent = "जवाब लिख रहा है…";
      fullText += packet.text;
      streamText.textContent = fullText;
      chat.scrollTop = chat.scrollHeight;
    }
  };

  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const events = buffer.replace(/\r\n/g, "\n").split("\n\n");
      buffer = events.pop() || "";
      for (const event of events) consumeEvent(event);
    }
    buffer += decoder.decode();
    if (buffer.trim()) consumeEvent(buffer);
  } finally {
    reader.releaseLock();
  }

  if (fullText.trim()) renderMarkdown(element, fullText);
  return fullText;
}
async function checkAIConnection(testAI = false) {
  if (!connection) return;
  connection.textContent = testAI ? "असली AI टेस्ट चल रहा है…" : "सर्वर जाँच रहा है…";
  connection.classList.remove("ready", "failed");
  connection.disabled = true;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), testAI ? 60000 : 15000);
  try {
    // Opening the app performs only a cheap health check. A real model test
    // runs only after the user taps the connection control.
    const endpoint = API_BASE_URL + "/health" + (testAI ? "?test=1" : "");
    const response = await fetch(endpoint, {
      method: "GET", cache: "no-store", signal: controller.signal
    });
    const data = await response.json();
    if (!response.ok || data.ok !== true || data.aiKeyConfigured !== true) {
      throw new Error(data.error || "सर्वर कनेक्शन नहीं बना।");
    }
    if (testAI) {
      if (data.aiReady !== true) throw new Error("AI टेस्ट पूरा नहीं हुआ।");
      if (String(data.model || "").includes("Cloudflare Workers AI")) {
        connection.textContent = "Backup AI टेस्ट सफल · Gemini की पुष्टि नहीं";
        connection.title = "Backup AI ने जवाब दिया। Gemini का असली जवाब अभी सफलतापूर्वक सत्यापित नहीं हुआ।";
      } else {
        connection.textContent = "Gemini AI टेस्ट सफल";
        connection.title = "Gemini से वास्तविक टेस्ट जवाब मिला: " + String(data.testReply || "").slice(0, 160);
      }
    } else {
      connection.textContent = "सर्वर जुड़ा है · AI सवाल पर चलेगा";
      connection.title = "सर्वर उपलब्ध है। असली AI टेस्ट के लिए यहाँ टैप करें।";
    }
    connection.classList.add("ready");
  } catch (error) {
    connection.textContent = testAI ? "AI टेस्ट असफल · फिर कोशिश करें" : "AI कनेक्शन में समस्या · फिर जाँचें";
    connection.classList.add("failed");
    connection.title = error.name === "AbortError" ? "AI जाँच में समय लग गया।" : error.message;
  } finally {
    clearTimeout(timer);
    connection.disabled = false;
  }
}
function likelyNeedsLiveSearch(message) {
  const q = String(message || "").toLowerCase();
  const terms = [
    "latest","today","current","right now","live","google","search online","internet pe","google pe","web pe",
    "news","weather","forecast","price","cost","rate","recruitment","vacancy","vacancies","job","jobs",
    "bharti","naukri","sarkari","result","notification","deadline","last date","admission open",
    "भर्ती","नौकरी","सरकारी नौकरी","सरकारी भर्ती","नई भर्ती","नोटिफिकेशन","अंतिम तिथि","आखिरी तारीख",
    "रिजल्ट","आज","अभी","ताज़ा खबर","ताजा खबर","मौसम","कीमत","दाम","भाव","कब तक"
  ];
  return terms.some(term => q.includes(term));
}

async function ask(question) {
  hideWelcome();
  const requestMode = detectRequestMode(question);
  if (requestMode === "form") {
    startNativeServiceTask(question);
    const panel = document.querySelector("#documentPanel");
    if (panel) panel.hidden = false;
  }
  const history = getHistory();
  addMessage(question, "user");
  const reply = addMessage("", "bot");
  reply.classList.add("thinking");
  reply.setAttribute("aria-label", "BHARAT AI जवाब तैयार कर रहा है");
  const activity = document.createElement("div");
  activity.className = "live-activity";
  activity.textContent = likelyNeedsLiveSearch(question) ? "वेब पर खोज रहा है…" : "AI जवाब तैयार कर रहा है…";
  const replyText = document.createElement("div");
  replyText.className = "live-answer";
  reply.replaceChildren(activity, replyText);
  reply.dataset.pending = "true";
  send.disabled = true;
  input.disabled = true;

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 90000);
  try {
    let liveText = "";
    const agentQuestion = detectRequestMode(question) === "form"
      ? "BHARAT FORM AI MODE: " + question : question;
    if (window.BharatAgent?.runMikaChat) {
      activity.textContent = "Mika Agent और AI जवाब तैयार कर रहे हैं…";
      const chromePageText = includeChromePageNext
        ? (window.BharatAgent.readChromePage?.() || "") : "";
      includeChromePageNext = false;
      try {
        liveText = String(await askMikaNative(agentQuestion, history, chromePageText)).trim();
      } finally {
        if (chromePageText) {
          try { window.BharatAgent.stopChromePageRead?.(); } catch (_) {}
          if (chromeReadStatus) chromeReadStatus.textContent = "पेज का टेक्स्ट एक सवाल के लिए भेजा गया और फोन की अस्थायी कॉपी साफ कर दी गई।";
        }
      }
    } else {
      const response = await fetch(API_BASE_URL + "/api/chat/stream", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          message: agentQuestion,
          mode: detectRequestMode(question) === "form" ? "form" : "assistant",
          history, language: "hi"
        }),
        signal: controller.signal
      });
      if (!response.ok) {
        let err = {};
        try { err = await response.json(); } catch (_) {}
        throw new Error(err.error || err.message || ("सर्वर त्रुटि " + response.status));
      }
      liveText = String(await readLiveReply(response, reply)).trim();
    }
    if (!liveText) throw new Error("AI से खाली जवाब मिला।");
    delete reply.dataset.pending;
    reply.classList.remove("thinking");
    reply.removeAttribute("aria-label");
    renderAnswerWithFill(reply, liveText);
  } catch (error) {
    reply.dataset.failed = "true";
    reply.classList.remove("thinking");
    reply.removeAttribute("aria-label");
    delete reply.dataset.pending;
    reply.textContent = error.name === "AbortError"
      ? "जवाब आने में बहुत समय लगा। इंटरनेट जाँचकर दोबारा भेजें।"
      : (error.message === "Failed to fetch" || error instanceof TypeError)
        ? "सर्वर से कनेक्शन नहीं हुआ। ऊपर AI कनेक्शन पर टैप करके जाँचें।"
        : "AI जवाब नहीं दे पाया: " + error.message;
    checkAIConnection();
  } finally {
    clearTimeout(timeout);
    send.disabled = false;
    input.disabled = false;
    input.focus();
    chat.scrollTop = chat.scrollHeight;

  }
}

form.addEventListener("submit", event => {
  event.preventDefault();
  const question = input.value.trim();
  if (!question || send.disabled) return;
  input.value = "";
  input.style.height = "46px";
  ask(question);
});


let localOcrWorker = null;
async function getLocalOcrWorker() {
  if (localOcrWorker) return localOcrWorker;
  if (!window.Tesseract) throw new Error("OCR लाइब्रेरी लोड नहीं हुई। इंटरनेट जाँचकर पेज refresh करें।");
  localOcrWorker = await window.Tesseract.createWorker("eng+hin", 1);
  return localOcrWorker;
}
function setOcrStatus(message) {
  const status = document.querySelector("#ocrStatus");
  if (status) status.textContent = message;
}
function redactForCopy(value) {
  return String(value || "")
    .replace(/\b\d{4}[ -]?\d{4}[ -]?\d{4}\b/g, "[12-अंकों की पहचान संख्या हटाई]")
    .replace(/\b[A-Z]{5}\d{4}[A-Z]\b/gi, "[PAN हटाया]")
    .replace(/\b(?:\+91[- ]?)?[6-9]\d{9}\b/g, "[मोबाइल नंबर हटाया]")
    .replace(/\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}\b/gi, "[ईमेल हटाया]");
}
async function readPdfLocally(file, worker) {
  if (!window.pdfjsLib) throw new Error("PDF reader लोड नहीं हुआ। इंटरनेट जाँचकर refresh करें।");
  window.pdfjsLib.GlobalWorkerOptions.workerSrc = "https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.worker.min.js";
  const pdf = await window.pdfjsLib.getDocument({ data: new Uint8Array(await file.arrayBuffer()) }).promise;
  const pageCount = Math.min(pdf.numPages, 50);
  let output = "";
  for (let pageNo = 1; pageNo <= pageCount; pageNo++) {
    setOcrStatus(file.name + " — पेज " + pageNo + "/" + pageCount + " पढ़ रहा है…");
    const page = await pdf.getPage(pageNo);
    const content = await page.getTextContent();
    const textLayer = content.items.map(item => item.str || "").join(" ").trim();
    if (textLayer.length > 25) {
      output += "\n[पेज " + pageNo + "]\n" + textLayer + "\n";
      continue;
    }
    const viewport = page.getViewport({ scale: 1.6 });
    const canvas = document.createElement("canvas");
    const context = canvas.getContext("2d");
    canvas.width = Math.ceil(viewport.width);
    canvas.height = Math.ceil(viewport.height);
    await page.render({ canvasContext: context, viewport }).promise;
    const result = await worker.recognize(canvas);
    output += "\n[पेज " + pageNo + " — OCR]\n" + (result.data.text || "") + "\n";
    canvas.width = 1; canvas.height = 1;
  }
  if (pdf.numPages > 10) output += "\n[बाकी " + (pdf.numPages - 10) + " पेज इस मोबाइल MVP में नहीं पढ़े गए]\n";
  return output;
}
document.querySelector("#runOcr")?.addEventListener("click", async () => {
  const picker = document.querySelector("#formDocs");
  const files = [...(picker?.files || [])];
  const output = document.querySelector("#ocrText");
  const copyButton = document.querySelector("#copyOcr");
  if (!files.length) { setOcrStatus("पहले फोटो या PDF चुनें।"); return; }
  if (files.length > 10) { setOcrStatus("एक बार में अधिकतम 10 फाइलें चुनें।"); return; }
  if (files.some(file => file.size > 20 * 1024 * 1024)) { setOcrStatus("कोई फाइल 20 MB से बड़ी है। छोटी फाइल चुनें।"); return; }
  const runButton = document.querySelector("#runOcr");
  runButton.disabled = true;
  if (copyButton) copyButton.disabled = true;
  if (output) output.value = "";
  try {
    setOcrStatus("फोन पर OCR तैयार हो रहा है। पहली बार भाषा फ़ाइलें डाउनलोड हो सकती हैं…");
    const worker = await getLocalOcrWorker();
    let combined = "";
    for (const file of files) {
      setOcrStatus(file.name + " पढ़ रहा है…");
      if (file.type === "application/pdf" || file.name.toLowerCase().endsWith(".pdf")) {
        combined += "\n===== " + file.name + " =====\n" + await readPdfLocally(file, worker);
      } else if (["image/jpeg","image/png","image/webp"].includes(file.type)) {
        const result = await worker.recognize(file);
        combined += "\n===== " + file.name + " =====\n" + (result.data.text || "") + "\n";
      } else {
        throw new Error("यह फाइल प्रकार समर्थित नहीं है: " + file.name);
      }
    }
    if (output) output.value = combined.trim();
    if (copyButton) copyButton.disabled = !combined.trim();
    const addToChatButton = document.querySelector("#ocrToChat");
    if (addToChatButton) addToChatButton.disabled = !combined.trim();
    setOcrStatus("पढ़ना पूरा हुआ। टेक्स्ट इसी डिवाइस पर है। मूल दस्तावेज़ से जाँचें; AI को भेजने से पहले निजी जानकारी हटाएँ।");
  } catch (error) {
    setOcrStatus("OCR पूरा नहीं हुआ: " + error.message);
  } finally {
    runButton.disabled = false;
  }
});
document.querySelector("#copyOcr")?.addEventListener("click", async () => {
  const value = document.querySelector("#ocrText")?.value || "";
  if (!value) return;
  const safe = redactForCopy(value);
  try {
    await navigator.clipboard.writeText(safe);
    setOcrStatus("नंबरों की सामान्य पहचान हटाकर टेक्स्ट कॉपी हुआ। नाम, जन्मतिथि, पता और बाकी निजी जानकारी भेजने से पहले खुद हटाएँ।");
  } catch (_) {
    setOcrStatus("कॉपी नहीं हुआ। टेक्स्ट बॉक्स से चुनकर खुद कॉपी करें और निजी जानकारी हटाएँ।");
  }
});


document.querySelector("#ocrToChat")?.addEventListener("click", () => {
  const value = document.querySelector("#ocrText")?.value || "";
  if (!value.trim() || send.disabled) return;
  const safeDraft = redactForCopy(value).slice(0, 30000);
  input.value = (input.value.trim() ? input.value.trim() + "\\n\\n" : "") +
    "दस्तावेज़ से OCR द्वारा पढ़ा गया टेक्स्ट (इसे अप्रमाणित मानें; मूल दस्तावेज़ से जाँचें):\\n" + safeDraft;
  input.dispatchEvent(new Event("input", { bubbles: true }));
  input.focus();
  setOcrStatus("टेक्स्ट चैट बॉक्स में जोड़ा गया है। भेजने से पहले नाम, जन्मतिथि, पता और अन्य निजी जानकारी खुद जाँचें/हटाएँ। अपने-आप नहीं भेजा गया।");
});
document.querySelector("#openDocs")?.addEventListener("click", () => {
  const panel = document.querySelector("#documentPanel");
  if (panel) panel.hidden = !panel.hidden;
});
document.querySelector("#closeDocs")?.addEventListener("click", () => {
  const panel = document.querySelector("#documentPanel");
  if (panel) panel.hidden = true;
});

document.querySelector("#clearTemporaryFormData")?.addEventListener("click", () => {
  const ocrText = document.querySelector("#ocrText");
  const filePicker = document.querySelector("#formDocs");
  if (ocrText) ocrText.value = "";
  if (filePicker) filePicker.value = "";
  const ocrToChat = document.querySelector("#ocrToChat");
  const copyOcr = document.querySelector("#copyOcr");
  if (ocrToChat) ocrToChat.disabled = true;
  if (copyOcr) copyOcr.disabled = true;
  if (input.value.includes("दस्तावेज़ से OCR द्वारा पढ़ा गया टेक्स्ट")) {
    input.value = input.value.split("दस्तावेज़ से OCR द्वारा पढ़ा गया टेक्स्ट")[0].trim();
    input.dispatchEvent(new Event("input", { bubbles: true }));
  }
  includeChromePageNext = false;
  try { window.BharatAgent?.stopChromePageRead?.(); } catch (_) {}
  setOcrStatus("इस डिवाइस के OCR बॉक्स, चुनी गई फाइलों और अस्थायी Chrome पेज टेक्स्ट को साफ किया गया। पहले भेजे गए चैट संदेश या सर्वर लॉग इससे नहीं मिटते।");
});

document.querySelector("#startForm")?.addEventListener("click", () => {
  if (send.disabled) return;
  const name = document.querySelector("#formName")?.value.trim() || "";
  const state = document.querySelector("#formState")?.value || "";
  const task = document.querySelector("#formTask")?.value || "फॉर्म पहचानना और सही सरकारी वेबसाइट ढूँढना";
  if (!name && !state) {
    document.querySelector("#formName")?.focus();
    return;
  }
  const details = [
    "मुझे भारतीय सरकारी/सेवा फॉर्म में मदद चाहिए।",
    name ? "फॉर्म/योजना/भर्ती: " + name : "",
    state ? "राज्य: " + state : "",
    "मदद का उद्देश्य: " + task,
    "पहले आधिकारिक वेबसाइट/विभाग की पुष्टि करो। फिर एक-एक करके केवल जरूरी गैर-संवेदनशील सवाल पूछो। पात्रता, दस्तावेज और आवेदन के चरण अलग-अलग समझाओ। अभी किसी दस्तावेज़ को पढ़ने या वेबसाइट पर खुद फॉर्म भरने का दावा मत करना।"
  ].filter(Boolean).join("\n");
  ask(details);
});
document.querySelectorAll("[data-form-prompt]").forEach(button => button.addEventListener("click", () => {
  if (send.disabled) return;
  setMode("form");
  ask(button.dataset.formPrompt);
}));

// Official portal helper: allowlisted HTTPS link + local field-label mapping.
// It deliberately does not proxy/fetch arbitrary user URLs or automate form submission.
function isAllowedGovernmentPortal(raw) {
  try {
    const url = new URL(raw);
    const host = url.hostname.toLowerCase();
    const trustedDomain = host === "gov.in" || host.endsWith(".gov.in") ||
      host === "nic.in" || host.endsWith(".nic.in");
    if (url.protocol !== "https:" || !trustedDomain || url.username || url.password ||
        (url.port && url.port !== "443")) return null;
    return url;
  } catch (_) { return null; }
}
document.querySelector("#openPortal")?.addEventListener("click", () => {
  const field = document.querySelector("#portalUrl");
  const status = document.querySelector("#portalStatus");
  const url = isAllowedGovernmentPortal(field?.value.trim() || "");
  if (!url) {
    status.textContent = "यह लिंक स्वीकार नहीं हुआ। पूरा HTTPS लिंक दें और जाँचें कि डोमेन .gov.in या .nic.in पर खत्म होता है।";
    return;
  }
  if (window.BharatAgent?.openChromeUrl) {
    const result = window.BharatAgent.openChromeUrl(url.href);
    status.textContent = result === "opening"
      ? "HTTPS सरकारी पोर्टल Chrome में खोला जा रहा है।"
      : "Chrome लिंक नहीं खोल सका: " + result;
  } else {
    const opened = window.open(url.href, "_blank");
    if (opened) opened.opener = null;
    status.textContent = opened === null
      ? "ब्राउज़र ने नया टैब रोका हो सकता है। अपने ब्राउज़र की अनुमति जाँचें।"
      : "पोर्टल लिंक नए टैब में खोला गया।";
  }
});
const portalFieldTerms = [
  ["नाम", /\bname\b|applicant|नाम|आवेदक|प्रार्थी/i],
  ["पिता / माता का नाम", /father|mother|guardian|पिता|माता|अभिभावक/i],
  ["जन्मतिथि", /date of birth|\bdob\b|जन्म.?तिथि/i],
  ["लिंग", /gender|sex|लिंग/i],
  ["श्रेणी", /category|caste|वर्ग|श्रेणी|जाति/i],
  ["पता", /address|पता|मकान|गली/i],
  ["जिला / तहसील", /district|tehsil|तहसील|जिला|ब्लॉक/i],
  ["पिन कोड", /pin ?code|postal code|पिन.?कोड/i],
  ["मोबाइल / ईमेल", /mobile|phone|email|मोबाइल|दूरभाष|ई.?मेल/i],
  ["शैक्षणिक योग्यता", /qualification|education|शिक्षा|योग्यता|कक्षा|बोर्ड/i],
  ["रोल नंबर / अंक", /roll ?no|marks|percentage|रोल.?नंबर|अंक|प्रतिशत/i],
  ["फोटो / हस्ताक्षर", /photo|photograph|signature|फोटो|हस्ताक्षर/i],
  ["बैंक विवरण", /bank|ifsc|account|बैंक|खाता/i]
];
let latestPortalFieldLabels = [];
document.querySelector("#mapPortalFields")?.addEventListener("click", () => {
  const raw = document.querySelector("#portalPageText")?.value || "";
  const output = document.querySelector("#portalFieldMap");
  const sendMap = document.querySelector("#sendPortalMap");
  const lines = raw.split(/\r?\n/).map(line => line.trim()).filter(Boolean);
  const found = new Set();
  for (const line of lines) {
    // Only retain a possible label, never the text after a colon (which may be a value).
    const label = line.split(/[:：]/, 1)[0].replace(/[＊*•·]+$/g, "").trim();
    if (!label || label.length > 90) continue;
    for (const [safeCategory, pattern] of portalFieldTerms) {
      if (pattern.test(label)) found.add(safeCategory);
    }
  }
  latestPortalFieldLabels = [...found].slice(0, 40);
  output.replaceChildren();
  if (!latestPortalFieldLabels.length) {
    output.textContent = "कोई साफ field-label नहीं मिला। खाली फॉर्म से label को अलग-अलग लाइन में कॉपी करें; निजी values न डालें।";
    sendMap.disabled = true;
    return;
  }
  const heading = document.createElement("p");
  heading.textContent = "संभावित fields (" + latestPortalFieldLabels.length + ") — मूल वेबसाइट से मिलान करें:";
  output.append(heading);
  const list = document.createElement("ul");
  latestPortalFieldLabels.forEach(label => {
    const item = document.createElement("li");
    item.textContent = label;
    list.append(item);
  });
  output.append(list);
  sendMap.disabled = false;
});
document.querySelector("#sendPortalMap")?.addEventListener("click", () => {
  if (!latestPortalFieldLabels.length || send.disabled) return;
  setMode("form");
  const summary = "मैंने आधिकारिक फॉर्म के खाली पेज से ये संभावित field labels जाँचे हैं। हर field का अर्थ और कौन-सी जानकारी/दस्तावेज़ चाहिए, एक-एक करके समझाओ। कोई value मत मानना।\n" +
    latestPortalFieldLabels.map((label, index) => (index + 1) + ". " + label).join("\n");
  input.value = summary;
  input.dispatchEvent(new Event("input", { bubbles: true }));
  input.focus();
});
input.addEventListener("input", () => {
  input.style.height = "46px";
  input.style.height = Math.min(input.scrollHeight, 130) + "px";
});
function bindQuickPrompts() {
  document.querySelectorAll("[data-q]").forEach(button => button.addEventListener("click", () => {
    if (!send.disabled) ask(button.dataset.q);
  }));
}
bindQuickPrompts();
document.querySelector("#reset").addEventListener("click", () => {
  if (send.disabled) return;
  try { window.BharatAgent?.stopServiceTask?.(); } catch (_) {}
  chat.querySelectorAll(".message").forEach(message => message.remove());
  const welcome = document.querySelector("#welcome");
  if (welcome) welcome.hidden = false;
  setMode("assistant");
  input.focus();
});
input.addEventListener("keydown", event => {
  if (event.key === "Enter" && !event.shiftKey) { event.preventDefault(); form.requestSubmit(); }
});
connection?.addEventListener("click", () => checkAIConnection(true));
checkAIConnection();


// More menu: drafts are stored locally on this device; chat history is not persisted.
const menuToggle = document.querySelector("#menuToggle");
const moreMenu = document.querySelector("#moreMenu");
const utilityPanel = document.querySelector("#utilityPanel");
const utilityTitle = document.querySelector("#utilityTitle");
const utilityContent = document.querySelector("#utilityContent");
const closeUtility = () => { utilityPanel.hidden = true; };
const closeMenu = () => { moreMenu.hidden = true; menuToggle?.setAttribute("aria-expanded","false"); };
menuToggle?.addEventListener("click", () => {
  const opening = moreMenu.hidden;
  moreMenu.hidden = !opening;
  menuToggle.setAttribute("aria-expanded", String(opening));
  if (opening) closeUtility();
});
document.querySelector("#utilityClose")?.addEventListener("click", closeUtility);
document.addEventListener("click", event => {
  if (!event.target.closest("#moreMenu") && !event.target.closest("#menuToggle")) closeMenu();
});
function showUtility(title, contentNode) {
  utilityTitle.textContent = title;
  utilityContent.replaceChildren(contentNode);
  utilityPanel.hidden = false;
  closeMenu();
}
function getDrafts() {
  try { const value = JSON.parse(localStorage.getItem("bharat_ai_drafts") || "[]"); return Array.isArray(value) ? value : []; }
  catch (_) { return []; }
}
function saveCurrentDraft() {
  const text = input.value.trim();
  if (!text) {
    const note=document.createElement("p"); note.textContent="पहले नीचे मैसेज बॉक्स में अपना अधूरा संदेश लिखें, फिर Draft सेव करें।";
    showUtility("Drafts",note); return;
  }
  const drafts=getDrafts();
  drafts.unshift({text, savedAt:new Date().toISOString()});
  try {
    localStorage.setItem("bharat_ai_drafts",JSON.stringify(drafts.slice(0,10)));
    input.value=""; input.style.height="46px";
    const note=document.createElement("p"); note.textContent="आपका Draft इसी फोन में सेव हो गया है। इसे Drafts से दोबारा खोल सकते हैं।";
    showUtility("Draft सेव हो गया",note);
  } catch (_) {
    const note=document.createElement("p"); note.textContent="फोन में जगह उपलब्ध नहीं है, Draft सेव नहीं हुआ।";
    showUtility("Draft सेव नहीं हुआ",note);
  }
}
function openDrafts() {
  const drafts=getDrafts();
  const box=document.createElement("div");
  if (!drafts.length) { const p=document.createElement("p"); p.textContent="अभी कोई Draft सेव नहीं है।"; box.append(p); }
  drafts.forEach((draft,index)=>{
    const button=document.createElement("button");
    const date=new Date(draft.savedAt);
    button.textContent=(draft.text.slice(0,85) || "खाली Draft") + (draft.text.length>85?"…":"") + " · " + date.toLocaleDateString("hi-IN");
    button.addEventListener("click",()=>{
      input.value=draft.text; input.dispatchEvent(new Event("input")); input.focus();
      showUtility("Draft खुल गया",Object.assign(document.createElement("p"),{textContent:"Draft मैसेज बॉक्स में वापस रख दिया गया है। भेजने से पहले जाँच लें।"}));
    });
    box.append(button);
    const remove=document.createElement("button"); remove.textContent="यह Draft हटाएँ";
    remove.addEventListener("click",()=>{ const all=getDrafts(); all.splice(index,1); localStorage.setItem("bharat_ai_drafts",JSON.stringify(all)); openDrafts(); });
    box.append(remove);
  });
  showUtility("आपके Drafts",box);
}
function openSettings() {
  const box=document.createElement("div");
  const p=document.createElement("p"); p.textContent="BHARAT AI अभी सफेद और साफ़ थीम में चलता है। इस शुरुआती संस्करण में चैट हिस्ट्री सर्वर पर सेव नहीं होती।";
  const label=document.createElement("label"); label.textContent="भाषा";
  const select=document.createElement("select");
  [["hi","हिन्दी"],["en","English"],["hinglish","Hinglish"]].forEach(([v,t])=>{const o=document.createElement("option");o.value=v;o.textContent=t;select.append(o);});
  select.value=localStorage.getItem("bharat_ai_language")||"hi";
  select.addEventListener("change",()=>localStorage.setItem("bharat_ai_language",select.value));
  label.append(select); box.append(p,label);
  const privacy=document.createElement("p"); privacy.className="muted"; privacy.textContent="सुरक्षा: Aadhaar/PAN नंबर, OTP, पासवर्ड, बैंक विवरण या UPI PIN चैट में न भेजें। OTP, CAPTCHA, भुगतान और अंतिम Submit आप खुद करें।";
  box.append(privacy); showUtility("Settings",box);
}
function openHelp() {
  const box=document.createElement("div");
  const p=document.createElement("p"); p.textContent="BHARAT AI सामान्य सवालों में मदद करता है। BHARAT FORM AI सरकारी/सेवा फॉर्म की जानकारी और चरण समझाने के लिए है। सरकारी भर्ती की तारीख, फीस और पात्रता के लिए आधिकारिक नोटिफिकेशन की पुष्टि जरूरी है।";
  const p2=document.createElement("p"); p2.textContent="यदि लाइव स्रोत उपलब्ध न हों, तो ऐप को साफ़ बताना चाहिए कि जानकारी सत्यापित नहीं हुई है—अनुमान को पक्का तथ्य न मानें।";
  box.append(p,p2); showUtility("Help और Privacy",box);
}
document.querySelectorAll("[data-menu-action]").forEach(button=>button.addEventListener("click",()=>{
  const action=button.dataset.menuAction;
  closeMenu();
  if(action==="new") document.querySelector("#reset")?.click();
  if(action==="save") saveCurrentDraft();
  if(action==="drafts") openDrafts();
  if(action==="settings") openSettings();
  if(action==="help") openHelp();
}));


const chromeReadStart = document.querySelector("#chromeReadStart");
const chromeReadStop = document.querySelector("#chromeReadStop");
const useChromePageNext = document.querySelector("#useChromePageNext");
const chromeReadStatus = document.querySelector("#chromeReadStatus");
useChromePageNext?.addEventListener("click", () => {
  if (!window.BharatAgent?.readChromePage) {
    if (chromeReadStatus) chromeReadStatus.textContent = "पहले Chrome पेज पढ़ना चालू करें और Accessibility अनुमति दें।";
    return;
  }
  const page = window.BharatAgent.readChromePage() || "";
  if (!page.trim()) {
    if (chromeReadStatus) chromeReadStatus.textContent = "Chrome में वेबसाइट खोलें, पेज पढ़ने दें, फिर वापस आकर दोबारा दबाएँ।";
    return;
  }
  includeChromePageNext = true;
  if (chromeReadStatus) chromeReadStatus.textContent = "अगले एक सवाल में वर्तमान Chrome पेज AI को भेजा जाएगा। अब अपना सवाल लिखकर भेजें।";
});
chromeReadStart?.addEventListener("click", () => {
  if (!window.BharatAgent?.startChromePageRead) {
    if (chromeReadStatus) chromeReadStatus.textContent = "यह सुविधा अभी Android ऐप में उपलब्ध नहीं है।";
    return;
  }
  const result = window.BharatAgent.startChromePageRead();
  if (chromeReadStatus) chromeReadStatus.textContent = result === "enabled"
    ? "Chrome पेज पढ़ना चालू है। अब Chrome में सरकारी वेबसाइट खोलें; फिर BHARAT AI में लौटकर सवाल भेजें।"
    : "Android Accessibility Settings खुल रही हैं। BHARAT AI Screen Reader चालू करके वापस आएँ और फिर यह बटन दबाएँ।";
  if (result === "permission_required") {
    try { window.BharatAgent.openAccessibilitySettings?.(); } catch (_) {}
  }
});
chromeReadStop?.addEventListener("click", () => {
  includeChromePageNext = false;
  window.BharatAgent?.stopChromePageRead?.();
  if (chromeReadStatus) chromeReadStatus.textContent = "Chrome पेज पढ़ना बंद है; अस्थायी पेज टेक्स्ट साफ कर दिया गया।";
});


// Separate Offline Agent workspace. All commands go only to the on-device runtime.
(() => {
  const toggle = document.querySelector("#offlineAgentToggle");
  const panel = document.querySelector("#offlineAgentPanel");
  const close = document.querySelector("#offlineAgentClose");
  const status = document.querySelector("#offlineAgentStatus");
  const messages = document.querySelector("#offlineAgentMessages");
  const commandForm = document.querySelector("#offlineAgentForm");
  const commandInput = document.querySelector("#offlineAgentInput");
  if (!toggle || !panel || !commandForm || !commandInput || !messages) return;

  function setOpen(open) {
    panel.hidden = !open;
    toggle.setAttribute("aria-expanded", String(open));
    if (open) {
      closeMenu();
      closeUtility();
      try {
        const raw = window.BharatAgent?.getOfflineAgentStatus?.();
        const state = raw ? JSON.parse(raw) : null;
        status.textContent = state?.notice || "Android ऐप का local offline bridge उपलब्ध नहीं है।";
      } catch (_) {
        status.textContent = "Offline runtime की स्थिति नहीं पढ़ी जा सकी।";
      }
      commandInput.focus();
    }
  }
  function addOfflineMessage(text, role) {
    const item = document.createElement("p");
    item.className = "offline-message " + role;
    item.textContent = String(text || "");
    messages.append(item);
    messages.scrollTop = messages.scrollHeight;
  }
  function runCommand(value) {
    const command = String(value || "").trim();
    if (!command) return;
    addOfflineMessage(command, "user");
    commandInput.value = "";
    try {
      const reply = window.BharatAgent?.runOfflineAgentCommand?.(command);
      addOfflineMessage(reply || "Offline Agent bridge उपलब्ध नहीं है।", "agent");
    } catch (_) {
      addOfflineMessage("स्थानीय command चलाने में त्रुटि हुई।", "agent");
    }
  }
  toggle.addEventListener("click", () => setOpen(panel.hidden));
  close?.addEventListener("click", () => setOpen(false));
  commandForm.addEventListener("submit", event => {
    event.preventDefault();
    runCommand(commandInput.value);
  });
  panel.querySelectorAll("[data-offline-command]").forEach(button => {
    button.addEventListener("click", () => runCommand(button.dataset.offlineCommand));
  });
})();
