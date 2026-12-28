let token = "";
let workspaceRoots = [];
const expandedDirs = new Set();
const openTabs = []; // { path, name, content, savedContent }
let activeTabPath = "";
let chatHistory = [];
let previewOpen = false;
let toastTimer = null;

function toast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove("show"), 2600);
}

async function api(url, options = {}) {
  const headers = {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers || {})
  };
  const res = await fetch(url, { ...options, headers });
  const data = await res.json();
  if (!res.ok || data.ok === false) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data;
}

function detectLanguage(filePath) {
  const ext = (filePath.split(".").pop() || "").toLowerCase();
  const map = {
    js: "JavaScript", mjs: "JavaScript", cjs: "JavaScript", ts: "TypeScript",
    py: "Python", kt: "Kotlin", java: "Java", html: "HTML", css: "CSS",
    json: "JSON", md: "Markdown", sh: "Shell", bat: "Batch", xml: "XML", yml: "YAML", yaml: "YAML"
  };
  return map[ext] || "Plain";
}

function baseName(p) {
  return String(p || "").split(/[\\/]/).pop() || p;
}

function updateLineNumbers() {
  const ta = document.getElementById("editorContent");
  const gutter = document.getElementById("lineNumbers");
  const count = Math.max(1, ta.value.split("\n").length);
  const lines = [];
  for (let i = 1; i <= count; i++) lines.push(i);
  gutter.textContent = lines.join("\n");
  gutter.scrollTop = ta.scrollTop;
}

function updateCursorInfo() {
  const ta = document.getElementById("editorContent");
  const pos = ta.selectionStart || 0;
  const before = ta.value.slice(0, pos).split("\n");
  document.getElementById("sbCursor").textContent = `Ln ${before.length}, Col ${before[before.length - 1].length + 1}`;
}

function updateHtmlPreview() {
  const iframe = document.getElementById("htmlPreview");
  const tab = openTabs.find((t) => t.path === activeTabPath);
  if (previewOpen && tab && /\.html?$/i.test(tab.name)) {
    iframe.classList.remove("hidden");
    iframe.srcdoc = document.getElementById("editorContent").value;
  } else {
    iframe.classList.add("hidden");
  }
}

function renderTabs() {
  const list = document.getElementById("editorTabs");
  list.innerHTML = "";
  const welcome = document.getElementById("editorWelcome");
  const container = document.getElementById("editorContainer");
  const previewBtn = document.getElementById("previewToggleBtn");
  const activeTab = openTabs.find((t) => t.path === activeTabPath);

  if (!activeTab) {
    welcome.classList.remove("hidden");
    container.classList.add("hidden");
    previewBtn.classList.add("hidden");
    document.getElementById("sbFile").textContent = "No file open";
    document.getElementById("sbLang").textContent = "Plain";
    document.getElementById("activeFileCtxLabel").textContent = "แนบไฟล์ที่เปิดอยู่ (ไม่มี)";
    return;
  }

  welcome.classList.add("hidden");
  container.classList.remove("hidden");
  previewBtn.classList.toggle("hidden", !/\.html?$/i.test(activeTab.name));
  document.getElementById("sbFile").textContent = activeTab.path;
  document.getElementById("sbLang").textContent = detectLanguage(activeTab.name);
  document.getElementById("activeFileCtxLabel").textContent = `แนบไฟล์: ${activeTab.name}`;

  openTabs.forEach((tab) => {
    const el = document.createElement("button");
    el.type = "button";
    el.className = `tab${tab.path === activeTabPath ? " active" : ""}`;
    const label = document.createElement("span");
    label.textContent = tab.name;
    el.appendChild(label);
    if (tab.content !== tab.savedContent) {
      const dot = document.createElement("span");
      dot.className = "dirty-dot";
      el.appendChild(dot);
    }
    const close = document.createElement("span");
    close.className = "tab-close";
    close.textContent = "×";
    close.onclick = (e) => {
      e.stopPropagation();
      closeTab(tab.path);
    };
    el.appendChild(close);
    el.onclick = () => selectTab(tab.path);
    list.appendChild(el);
  });
}

function selectTab(filePath) {
  activeTabPath = filePath;
  const tab = openTabs.find((t) => t.path === filePath);
  if (tab) {
    document.getElementById("editorContent").value = tab.content;
    updateLineNumbers();
    updateCursorInfo();
    updateHtmlPreview();
  }
  renderTabs();
  highlightActiveTreeRow();
}

function closeTab(filePath) {
  const idx = openTabs.findIndex((t) => t.path === filePath);
  if (idx === -1) return;
  openTabs.splice(idx, 1);
  if (activeTabPath === filePath) {
    activeTabPath = openTabs[Math.min(idx, openTabs.length - 1)]?.path || "";
    if (activeTabPath) {
      selectTab(activeTabPath);
      return;
    }
  }
  renderTabs();
}

async function openFile(filePath) {
  const existing = openTabs.find((t) => t.path === filePath);
  if (existing) {
    selectTab(filePath);
    return;
  }
  try {
    const data = await api(`/api/files/read?path=${encodeURIComponent(filePath)}`);
    openTabs.push({ path: data.path, name: baseName(data.path), content: data.content, savedContent: data.content });
    selectTab(data.path);
  } catch (e) {
    toast(e.message);
  }
}

async function saveActiveFile() {
  const tab = openTabs.find((t) => t.path === activeTabPath);
  if (!tab) return toast("ยังไม่ได้เปิดไฟล์");
  try {
    const content = document.getElementById("editorContent").value;
    await api("/api/files/write", { method: "POST", body: JSON.stringify({ path: tab.path, content }) });
    tab.content = content;
    tab.savedContent = content;
    renderTabs();
    toast(`บันทึก ${tab.name} แล้ว`);
  } catch (e) {
    toast(e.message);
  }
}

function highlightActiveTreeRow() {
  document.querySelectorAll(".tree-row").forEach((r) => {
    r.classList.toggle("active", r.dataset.path === activeTabPath);
  });
}

async function renderTreeLevel(container, dirPath, depth) {
  const data = await api(`/api/files/tree?path=${encodeURIComponent(dirPath)}`);
  for (const ent of data.entries) {
    const row = document.createElement("button");
    row.type = "button";
    row.className = `tree-row${ent.isDir ? " dir" : ""}${ent.path === activeTabPath ? " active" : ""}`;
    row.style.paddingLeft = `${8 + depth * 12}px`;
    row.dataset.path = ent.path;

    const icon = document.createElement("span");
    icon.className = "tree-icon";
    icon.textContent = ent.isDir ? (expandedDirs.has(ent.path) ? "▾" : "▸") : "·";
    const name = document.createElement("span");
    name.className = "tree-name";
    name.textContent = ent.name;
    row.append(icon, name);

    row.onclick = async () => {
      if (ent.isDir) {
        if (expandedDirs.has(ent.path)) expandedDirs.delete(ent.path);
        else expandedDirs.add(ent.path);
        await refreshFileTree();
      } else {
        await openFile(ent.path);
      }
    };
    container.appendChild(row);
    if (ent.isDir && expandedDirs.has(ent.path)) {
      await renderTreeLevel(container, ent.path, depth + 1);
    }
  }
}

async function refreshFileTree() {
  const tree = document.getElementById("fileTree");
  tree.innerHTML = "";
  try {
    await renderTreeLevel(tree, "", 0);
  } catch (e) {
    tree.textContent = e.message;
  }
}

function renderStatus(data) {
  if (data.pairingToken) token = data.pairingToken;
  if (Array.isArray(data.workspaceRoots)) {
    workspaceRoots = data.workspaceRoots;
    document.getElementById("workspaceRoots").value = workspaceRoots.join("\n");
    document.getElementById("activeWorkspaceLabel").textContent = baseName(workspaceRoots[0] || "Workspace");
    if (workspaceRoots[0] && expandedDirs.size === 0) expandedDirs.add(workspaceRoots[0]);
  }
  document.getElementById("pairingToken").textContent = token || "-";
  document.getElementById("accountEmail").value = data.accountEmail || "";

  const ext = document.getElementById("extStatus");
  if (data.extensionConnected) {
    ext.textContent = `Ext: Live`;
    ext.className = "status-pill status-pill--on";
  } else {
    ext.textContent = "Ext: Offline";
    ext.className = "status-pill status-pill--off";
  }

  const lan = document.getElementById("lanUrls");
  lan.innerHTML = "";
  (data.lanUrls || []).forEach((u) => {
    const c = document.createElement("code");
    c.textContent = u;
    lan.appendChild(c);
  });

  const apps = document.getElementById("appButtons");
  apps.innerHTML = "";
  (data.allowedApps || []).forEach((app) => {
    const btn = document.createElement("button");
    btn.className = "btn btn--ghost btn--xs";
    btn.type = "button";
    btn.textContent = app;
    btn.onclick = async () => {
      try {
        await api("/api/open-app", { method: "POST", body: JSON.stringify({ app }) });
        toast(`เปิด ${app} แล้ว`);
      } catch (e) { toast(e.message); }
    };
    apps.appendChild(btn);
  });

  const logs = document.getElementById("auditLogs");
  logs.innerHTML = "";
  (data.auditLogs || []).slice(0, 40).forEach((l) => {
    const div = document.createElement("div");
    div.className = `log-item${l.ok ? "" : " err"}`;
    div.textContent = `[${l.at.slice(11, 19)}] ${l.action}: ${l.detail}`;
    logs.appendChild(div);
  });
}

async function loadStatus() {
  try {
    const first = !token;
    const data = token ? await api("/api/status") : await (await fetch("/api/local-bootstrap")).json();
    if (!data.ok) throw new Error(data.error || "Failed to load");
    renderStatus(data);
    if (first) {
      await refreshFileTree();
      await loadAiConfig();
    }
  } catch (e) {
    toast(e.message);
  }
}

async function loadAiConfig() {
  try {
    const cfg = await api("/api/ai/config");
    document.getElementById("aiProvider").value = cfg.provider || "ollama";
    document.getElementById("aiBaseUrl").value = cfg.baseUrl || "http://127.0.0.1:11434";
    document.getElementById("aiModel").value = cfg.model || "";
    document.getElementById("aiKeyState").textContent = cfg.hasApiKey ? `(บันทึกแล้ว ${cfg.apiKeyPreview})` : "(ยังไม่มี)";
    document.getElementById("agentModelBadge").textContent = cfg.model || cfg.provider || "ai";
  } catch { /* ignore */ }
}

function appendMessage(role, text, toolSteps = []) {
  const wrap = document.getElementById("agentMessages");
  const div = document.createElement("div");
  div.className = `msg msg--${role}`;
  div.textContent = text;
  if (toolSteps && toolSteps.length > 0) {
    const toolsRow = document.createElement("div");
    toolSteps.forEach((step) => {
      const b = document.createElement("span");
      b.className = `tool-badge${step.result?.ok === false ? " fail" : ""}`;
      b.textContent = `${step.result?.ok === false ? "✗" : "✓"} ${step.tool}`;
      toolsRow.appendChild(b);
    });
    div.appendChild(toolsRow);
  }
  wrap.appendChild(div);
  wrap.scrollTop = wrap.scrollHeight;
}

async function sendAgentMessage(presetText = null) {
  const input = document.getElementById("agentInput");
  const prompt = (presetText ?? input.value).trim();
  if (!prompt) return;
  if (!presetText) input.value = "";
  appendMessage("user", prompt);
  chatHistory.push({ role: "user", content: prompt });

  const sendBtn = document.getElementById("agentSendBtn");
  sendBtn.disabled = true;
  sendBtn.textContent = "กำลังคิด...";

  try {
    const tab = openTabs.find((t) => t.path === activeTabPath);
    const activeFile = document.getElementById("attachActiveFile").checked && tab
      ? { path: tab.path, content: document.getElementById("editorContent").value }
      : null;
    const res = await api("/api/ai/chat", {
      method: "POST",
      body: JSON.stringify({ messages: chatHistory, activeFile })
    });
    chatHistory.push({ role: "assistant", content: res.reply });
    appendMessage("ai", res.reply, res.toolSteps || []);
    if ((res.toolSteps || []).some((s) => s.tool === "write_file" && s.result?.ok)) {
      await refreshFileTree();
    }
  } catch (e) {
    appendMessage("err", e.message);
  } finally {
    sendBtn.disabled = false;
    sendBtn.textContent = "ส่งคำสั่ง";
  }
}

async function runSearch(query) {
  switchPanel("search");
  document.getElementById("fileQuery").value = query;
  try {
    const data = await api(`/api/files/search?q=${encodeURIComponent(query)}`);
    const list = document.getElementById("fileResults");
    list.innerHTML = "";
    data.files.forEach((f) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "search-row";
      const nm = document.createElement("span");
      nm.textContent = f.name;
      const pt = document.createElement("small");
      pt.textContent = f.path;
      btn.append(nm, pt);
      btn.onclick = () => openFile(f.path);
      list.appendChild(btn);
    });
    toast(`พบ ${data.count} ไฟล์`);
  } catch (e) { toast(e.message); }
}

function switchPanel(name) {
  document.querySelectorAll(".act-btn[data-panel]").forEach((b) => b.classList.toggle("active", b.dataset.panel === name));
  document.querySelectorAll(".side-panel").forEach((p) => p.classList.toggle("active", p.dataset.panel === name));
}

async function pickFolder() {
  try {
    const res = await api("/api/dialog/pick-folder", { method: "POST" });
    if (res.path) {
      workspaceRoots = res.workspaceRoots || workspaceRoots;
      expandedDirs.add(res.path);
      document.getElementById("activeWorkspaceLabel").textContent = baseName(res.path);
      await refreshFileTree();
      toast(`เปิดโฟลเดอร์ ${baseName(res.path)} แล้ว`);
    } else if (!res.supported) {
      openModal("pairingModal");
    }
  } catch (e) { toast(e.message); }
}

async function createItem(isDir) {
  const root = workspaceRoots[0];
  if (!root) return toast("กรุณาเพิ่มโฟลเดอร์ Workspace ก่อน");
  const name = prompt(isDir ? "ชื่อโฟลเดอร์ใหม่:" : "ชื่อไฟล์ใหม่ (เช่น hello.js, app.py):");
  if (!name || !name.trim()) return;
  const sep = root.includes("\\") ? "\\" : "/";
  const target = `${root.replace(/[\\/]+$/, "")}${sep}${name.trim()}`;
  try {
    await api("/api/files/create", { method: "POST", body: JSON.stringify({ path: target, isDir }) });
    await refreshFileTree();
    if (!isDir) await openFile(target);
    toast(`สร้าง ${name.trim()} แล้ว`);
  } catch (e) { toast(e.message); }
}

function openModal(id) { document.getElementById(id).classList.remove("hidden"); }
function closeModal(id) { document.getElementById(id).classList.add("hidden"); }

// Wire Events
document.querySelectorAll(".act-btn[data-panel]").forEach((b) => { b.onclick = () => switchPanel(b.dataset.panel); });
document.querySelectorAll(".modal-close").forEach((b) => { b.onclick = () => closeModal(b.dataset.close); });
document.querySelectorAll(".modal").forEach((m) => { m.onclick = (e) => { if (e.target === m) m.classList.add("hidden"); }; });
document.getElementById("toggleAgentBtn").onclick = () => {
  const body = document.querySelector(".ide-body");
  const pane = document.getElementById("agentPane");
  pane.classList.toggle("hidden");
  body.classList.toggle("no-agent");
};
document.getElementById("openPairingBtn").onclick = () => openModal("pairingModal");
document.getElementById("openAiSettingsBtn").onclick = () => openModal("aiModal");
document.getElementById("agentSettingsBtn").onclick = () => openModal("aiModal");
document.getElementById("welcomeAiBtn").onclick = () => openModal("aiModal");
document.getElementById("welcomeOpenFolderBtn").onclick = pickFolder;
document.getElementById("pickFolderTopBtn").onclick = pickFolder;
document.getElementById("addWorkspaceBtn").onclick = pickFolder;
document.getElementById("newFileBtn").onclick = () => createItem(false);
document.getElementById("welcomeNewFileBtn").onclick = () => createItem(false);
document.getElementById("newFolderBtn").onclick = () => createItem(true);
document.getElementById("refreshTreeBtn").onclick = refreshFileTree;
document.getElementById("refreshLogsBtn").onclick = loadStatus;
document.getElementById("saveFileBtn").onclick = saveActiveFile;
document.getElementById("previewToggleBtn").onclick = () => { previewOpen = !previewOpen; updateHtmlPreview(); };
document.getElementById("searchFilesBtn").onclick = () => runSearch(document.getElementById("fileQuery").value.trim());
document.getElementById("globalSearchInput").onkeydown = (e) => { if (e.key === "Enter") runSearch(e.target.value.trim()); };
document.getElementById("copyTokenBtn").onclick = () => { navigator.clipboard?.writeText(token); toast("คัดลอก Pairing Token แล้ว"); };
document.getElementById("sbCopyTokenBtn").onclick = () => { navigator.clipboard?.writeText(token); toast("คัดลอก Pairing Token แล้ว"); };
document.getElementById("clearChatBtn").onclick = () => {
  chatHistory = [];
  document.getElementById("agentMessages").innerHTML = "";
  appendMessage("sys", "เริ่มบทสนทนาใหม่แล้ว");
};
document.querySelectorAll(".prompt-chip").forEach((c) => { c.onclick = () => sendAgentMessage(c.dataset.prompt); });
document.getElementById("agentSendBtn").onclick = () => sendAgentMessage();
document.getElementById("agentInput").onkeydown = (e) => { if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) sendAgentMessage(); };

const editorEl = document.getElementById("editorContent");
editorEl.oninput = () => {
  const tab = openTabs.find((t) => t.path === activeTabPath);
  if (tab) tab.content = editorEl.value;
  updateLineNumbers();
  updateHtmlPreview();
  renderTabs();
};
editorEl.onscroll = () => { document.getElementById("lineNumbers").scrollTop = editorEl.scrollTop; };
editorEl.onclick = updateCursorInfo;
editorEl.onkeyup = updateCursorInfo;
editorEl.onkeydown = (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "s") {
    e.preventDefault();
    saveActiveFile();
  } else if (e.key === "Tab") {
    e.preventDefault();
    const s = editorEl.selectionStart;
    editorEl.value = editorEl.value.slice(0, s) + "  " + editorEl.value.slice(editorEl.selectionEnd);
    editorEl.selectionStart = editorEl.selectionEnd = s + 2;
    editorEl.oninput();
  }
};

document.getElementById("saveAccountBtn").onclick = async () => {
  try {
    const accountEmail = document.getElementById("accountEmail").value.trim();
    const roots = document.getElementById("workspaceRoots").value.split("\n").map((s) => s.trim()).filter(Boolean);
    await api("/api/account", { method: "POST", body: JSON.stringify({ accountEmail, workspaceRoots: roots }) });
    toast("บันทึกการตั้งค่าแล้ว");
    await loadStatus();
    await refreshFileTree();
  } catch (e) { toast(e.message); }
};
document.getElementById("rotateTokenBtn").onclick = async () => {
  try {
    const res = await api("/api/token/rotate", { method: "POST" });
    token = res.pairingToken;
    toast("สุ่ม Token ใหม่แล้ว — อัปเดตในมือถือและ Extension ด้วย");
    loadStatus();
  } catch (e) { toast(e.message); }
};

document.getElementById("aiProvider").onchange = (e) => {
  const defaults = {
    ollama: ["http://127.0.0.1:11434", "qwen2.5-coder:7b"],
    gemini: ["https://generativelanguage.googleapis.com", "gemini-2.5-flash"],
    openai: ["https://api.openai.com", "gpt-4o-mini"],
    deepseek: ["https://api.deepseek.com", "deepseek-chat"],
    openrouter: ["https://openrouter.ai/api", "openai/gpt-4o-mini"]
  };
  const d = defaults[e.target.value];
  if (d) {
    document.getElementById("aiBaseUrl").value = d[0];
    document.getElementById("aiModel").value = d[1];
  }
};
document.getElementById("saveAiBtn").onclick = async () => {
  try {
    await api("/api/ai/config", {
      method: "POST",
      body: JSON.stringify({
        provider: document.getElementById("aiProvider").value,
        baseUrl: document.getElementById("aiBaseUrl").value.trim(),
        model: document.getElementById("aiModel").value.trim(),
        apiKey: document.getElementById("aiApiKey").value.trim()
      })
    });
    document.getElementById("aiApiKey").value = "";
    await loadAiConfig();
    closeModal("aiModal");
    toast("บันทึก AI Settings แล้ว");
  } catch (e) { toast(e.message); }
};
document.getElementById("clearAiKeyBtn").onclick = async () => {
  try {
    await api("/api/ai/config", { method: "POST", body: JSON.stringify({ clearApiKey: true }) });
    await loadAiConfig();
    toast("ลบ API Key แล้ว");
  } catch (e) { toast(e.message); }
};

document.getElementById("openUrlBtn").onclick = async () => {
  try {
    const data = await api("/api/open-url", { method: "POST", body: JSON.stringify({ url: document.getElementById("urlInput").value.trim() }) });
    document.getElementById("browserResult").textContent = JSON.stringify(data, null, 2);
    toast(`เปิดเว็บผ่าน ${data.via}`);
  } catch (e) { toast(e.message); }
};
async function runBrowser(payload) {
  try {
    const data = await api("/api/browser/command", { method: "POST", body: JSON.stringify(payload) });
    document.getElementById("browserResult").textContent = JSON.stringify(data.result, null, 2);
  } catch (e) {
    document.getElementById("browserResult").textContent = "Error: " + e.message;
    toast(e.message);
  }
}
document.getElementById("readPageBtn").onclick = () => runBrowser({ action: "read_page" });
document.getElementById("listTabsBtn").onclick = () => runBrowser({ action: "list_tabs" });
document.getElementById("scrollDownBtn").onclick = () => runBrowser({ action: "scroll", direction: "down" });
document.getElementById("quitBtn").onclick = async () => {
  try {
    await api("/api/quit", { method: "POST" });
    toast("กำลังปิดโปรแกรม...");
    setTimeout(() => window.close(), 220);
  } catch (e) { toast(e.message); }
};

loadStatus();
setInterval(loadStatus, 5000);
