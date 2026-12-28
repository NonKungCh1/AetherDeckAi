import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import crypto from "node:crypto";
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";

export const VERSION = "1.0.0-bata";
const PORT = Number(process.env.PORT || 4789);
const HOST = process.env.HOST || "0.0.0.0";

const CONFIG_DIR = path.join(os.homedir(), ".aetherdeck");
const CONFIG_PATH = path.join(CONFIG_DIR, "config.json");
const LOG_PATH = path.join(CONFIG_DIR, "desktop.log");

export function writeLog(message) {
  const line = `[${new Date().toISOString()}] ${message}`;
  try {
    console.log(line);
  } catch {
    // ignore when no console is attached
  }
  try {
    fs.mkdirSync(CONFIG_DIR, { recursive: true });
    if (fs.existsSync(LOG_PATH) && fs.statSync(LOG_PATH).size > 256 * 1024) {
      fs.writeFileSync(LOG_PATH, "", "utf8");
    }
    fs.appendFileSync(LOG_PATH, line + "\n", "utf8");
  } catch {
    // ignore log write errors
  }
}

function ensureConfig() {
  fs.mkdirSync(CONFIG_DIR, { recursive: true });
  if (fs.existsSync(CONFIG_PATH)) {
    try {
      const parsed = JSON.parse(fs.readFileSync(CONFIG_PATH, "utf8"));
      if (parsed.pairingToken && Array.isArray(parsed.workspaceRoots)) {
        return parsed;
      }
    } catch {
      // regenerate cleanly
    }
  }
  const defaultRoots = [path.join(os.homedir(), "Documents"), path.join(os.homedir(), "Desktop")]
    .filter((p) => fs.existsSync(p));
  const fresh = {
    version: VERSION,
    accountEmail: "",
    pairingToken: "ad_" + crypto.randomBytes(18).toString("hex"),
    workspaceRoots: defaultRoots.length > 0 ? defaultRoots : [os.homedir()],
    customApps: {},
    ai: {
      provider: "ollama",
      baseUrl: "http://127.0.0.1:11434",
      model: "qwen2.5-coder:7b",
      apiKey: ""
    }
  };
  fs.writeFileSync(CONFIG_PATH, JSON.stringify(fresh, null, 2), "utf8");
  return fresh;
}

let config = ensureConfig();
function saveConfig() {
  fs.writeFileSync(CONFIG_PATH, JSON.stringify(config, null, 2), "utf8");
}

const auditLogs = [];
function logAction(action, detail, ok = true) {
  auditLogs.unshift({
    at: new Date().toISOString(),
    action,
    detail: String(detail || "").slice(0, 240),
    ok
  });
  if (auditLogs.length > 80) auditLogs.length = 80;
}

// Browser Extension short-poll queue (used only when paired with external Chrome/Edge extension)
let extensionLastSeenAt = 0;
let extensionInfo = { version: "", browser: "" };
const pendingBrowserCommands = [];
const commandResolvers = new Map();

function isExtensionConnected() {
  return Date.now() - extensionLastSeenAt < 12_000;
}

function getLanUrls() {
  const urls = [`http://127.0.0.1:${PORT}`];
  const nets = os.networkInterfaces();
  for (const name of Object.keys(nets)) {
    for (const iface of nets[name] || []) {
      if (iface.family === "IPv4" && !iface.internal) {
        urls.push(`http://${iface.address}:${PORT}`);
      }
    }
  }
  return [...new Set(urls)];
}

function isSafeHttpUrl(raw) {
  try {
    const parsed = new URL(String(raw || "").trim());
    return parsed.protocol === "http:" || parsed.protocol === "https:";
  } catch {
    return false;
  }
}

function resolveInsideWorkspace(targetPath) {
  const resolved = path.resolve(String(targetPath || ""));
  const allowed = config.workspaceRoots.some((root) => {
    const r = path.resolve(root);
    return resolved === r || resolved.startsWith(r + path.sep);
  });
  if (!allowed) {
    throw new Error("Path is outside allowed workspace folders");
  }
  return resolved;
}

const SKIP_DIRS = new Set(["node_modules", ".git", ".gradle", "build", "dist", ".cache", "__pycache__"]);

function searchFilesInRoots(query, requestedRoot, maxResults = 60) {
  const q = String(query || "").trim().toLowerCase();
  const roots = requestedRoot
    ? [resolveInsideWorkspace(requestedRoot)]
    : config.workspaceRoots.map((r) => path.resolve(r)).filter((r) => fs.existsSync(r));
  const results = [];
  const queue = roots.map((r) => ({ dir: r, depth: 0 }));
  while (queue.length > 0 && results.length < maxResults) {
    const { dir, depth } = queue.shift();
    if (depth > 5) continue;
    let entries;
    try {
      entries = fs.readdirSync(dir, { withFileTypes: true });
    } catch {
      continue;
    }
    for (const ent of entries) {
      if (results.length >= maxResults) break;
      if (ent.name.startsWith(".") && ent.name !== ".env.example") continue;
      const full = path.join(dir, ent.name);
      if (ent.isDirectory()) {
        if (!SKIP_DIRS.has(ent.name) && depth < 5) {
          queue.push({ dir: full, depth: depth + 1 });
        }
      } else if (ent.isFile()) {
        if (!q || ent.name.toLowerCase().includes(q) || full.toLowerCase().includes(q)) {
          try {
            const st = fs.statSync(full);
            results.push({ name: ent.name, path: full, sizeBytes: st.size, updatedAt: st.mtime.toISOString() });
          } catch {
            // ignore unreadable file
          }
        }
      }
    }
  }
  return results;
}

function openUrlNative(url) {
  if (!isSafeHttpUrl(url)) throw new Error("Only http:// and https:// URLs are allowed");
  const plat = process.platform;
  if (plat === "win32") {
    spawn("cmd", ["/c", "start", "", url], { detached: true, stdio: "ignore", windowsHide: true }).unref();
  } else if (plat === "darwin") {
    spawn("open", [url], { detached: true, stdio: "ignore" }).unref();
  } else {
    spawn("xdg-open", [url], { detached: true, stdio: "ignore" }).unref();
  }
}

const APP_COMMANDS = {
  vscode: { win32: ["code"], darwin: ["open", "-a", "Visual Studio Code"], linux: ["code"] },
  chrome: { win32: ["cmd", "/c", "start", "", "chrome"], darwin: ["open", "-a", "Google Chrome"], linux: ["google-chrome"] },
  edge: { win32: ["cmd", "/c", "start", "", "msedge"], darwin: ["open", "-a", "Microsoft Edge"], linux: ["microsoft-edge"] },
  notepad: { win32: ["notepad"], darwin: ["open", "-a", "TextEdit"], linux: ["gedit"] },
  explorer: { win32: ["explorer"], darwin: ["open", os.homedir()], linux: ["xdg-open", os.homedir()] },
  terminal: { win32: ["cmd", "/c", "start", "cmd"], darwin: ["open", "-a", "Terminal"], linux: ["x-terminal-emulator"] },
  calculator: { win32: ["calc"], darwin: ["open", "-a", "Calculator"], linux: ["gnome-calculator"] }
};

function openAppNative(appKey) {
  const key = String(appKey || "").trim().toLowerCase();
  if (!key) throw new Error("App name is required");
  const plat = process.platform === "win32" ? "win32" : process.platform === "darwin" ? "darwin" : "linux";
  const preset = APP_COMMANDS[key]?.[plat];
  if (preset) {
    const [cmd, ...args] = preset;
    spawn(cmd, args, { detached: true, stdio: "ignore", shell: false }).unref();
    return key;
  }
  const custom = config.customApps?.[key];
  if (custom && typeof custom === "string") {
    spawn(custom, [], { detached: true, stdio: "ignore", shell: false }).unref();
    return key;
  }
  throw new Error(`App "${key}" is not in allowed list (${Object.keys(APP_COMMANDS).join(", ")})`);
}

function queueBrowserCommand(payload, timeoutMs = 15_000) {
  if (!isExtensionConnected()) {
    return Promise.reject(new Error("Browser extension is not connected yet. Load browser-extension in Chrome/Edge and paste your Pairing Token."));
  }
  const id = "cmd_" + crypto.randomBytes(6).toString("hex");
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      commandResolvers.delete(id);
      reject(new Error("Browser extension timed out waiting for response"));
    }, timeoutMs);
    commandResolvers.set(id, { resolve, reject, timer });
    pendingBrowserCommands.push({ id, ...payload });
  });
}

function getStatusSnapshot(includeToken = false) {
  return {
    ok: true,
    version: VERSION,
    accountEmail: config.accountEmail,
    workspaceRoots: config.workspaceRoots,
    lanUrls: getLanUrls(),
    extensionConnected: isExtensionConnected(),
    extensionInfo,
    allowedApps: Object.keys(APP_COMMANDS),
    auditLogs,
    ...(includeToken ? { pairingToken: config.pairingToken } : {})
  };
}

export function addWorkspaceRoot(folderPath) {
  const resolved = path.resolve(String(folderPath || "").trim());
  if (!resolved || !fs.existsSync(resolved)) {
    throw new Error("Folder does not exist");
  }
  if (!config.workspaceRoots.includes(resolved)) {
    config.workspaceRoots.unshift(resolved);
    saveConfig();
  }
  logAction("workspace_add", resolved);
  return { ok: true, path: resolved, workspaceRoots: config.workspaceRoots };
}

async function runAiChat(body) {
  const ai = config.ai || {};
  const provider = String(ai.provider || "ollama").toLowerCase();
  const baseUrl = String(ai.baseUrl || (provider === "ollama" ? "http://127.0.0.1:11434" : "")).replace(/\/+$/, "");
  const model = String(ai.model || "").trim();
  const apiKey = String(ai.apiKey || "").trim();

  if (!model) throw new Error("กรุณาตั้งค่าชื่อโมเดลในเมนู AI Settings ก่อนใช้งาน");
  if (provider !== "ollama" && !apiKey) {
    throw new Error(`กรุณาใส่ API Key สำหรับ ${provider} ในเมนู AI Settings (หรือสลับเป็น Ollama ในเครื่อง)`);
  }

  const activeFile = body.activeFile && body.activeFile.path
    ? `\nActive open file: ${body.activeFile.path}\n\`\`\`\n${String(body.activeFile.content || "").slice(0, 14_000)}\n\`\`\``
    : "";
  const systemPrompt = [
    "You are AetherDeckAi Desktop Agent — a fast, accurate coding & PC automation assistant running inside the native AetherDeckAi Desktop app.",
    `Approved workspace folders: ${config.workspaceRoots.join(", ")}`,
    `Allowed apps to open: ${Object.keys(APP_COMMANDS).join(", ")}`,
    `Browser extension connected: ${isExtensionConnected() ? "YES" : "NO"}`,
    "When you need to perform a real PC or workspace action, output ONLY one JSON block inside <tool_call>...</tool_call> tags:",
    '- Search files: {"tool":"search_files","query":"index"}',
    '- Read file: {"tool":"read_file","path":"FULL_PATH"}',
    '- Write/create file: {"tool":"write_file","path":"FULL_PATH","content":"..."}',
    '- Open app: {"tool":"open_app","app":"vscode"}',
    '- Open website: {"tool":"open_url","url":"https://..."}',
    '- Browser control (requires extension): {"tool":"browser_command","action":"read_page|list_tabs|open_tab|click|type|scroll","url":"","selector":"","text":"","direction":"down"}',
    "After receiving a tool result, continue reasoning or give a clear concise Thai final answer.",
    activeFile
  ].join("\n");

  const messages = [
    { role: "system", content: systemPrompt },
    ...((Array.isArray(body.messages) ? body.messages : []).slice(-16).map((m) => ({
      role: m.role === "assistant" ? "assistant" : "user",
      content: String(m.content || "").slice(0, 20_000)
    })))
  ];

  async function callProvider(msgs) {
    if (provider === "ollama") {
      const r = await fetch(`${baseUrl || "http://127.0.0.1:11434"}/api/chat`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ model, messages: msgs, stream: false })
      });
      if (!r.ok) {
        const t = await r.text().catch(() => "");
        throw new Error(`Ollama error HTTP ${r.status}: ${t.slice(0, 220) || "ตรวจสอบว่าเปิด Ollama และมีโมเดลนี้แล้ว"}`);
      }
      const d = await r.json();
      return String(d?.message?.content || "");
    }
    if (provider === "gemini") {
      const geminiUrl = `${baseUrl || "https://generativelanguage.googleapis.com"}/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(apiKey)}`;
      const sys = msgs.find((m) => m.role === "system")?.content || "";
      const contents = msgs
        .filter((m) => m.role !== "system")
        .map((m) => ({ role: m.role === "assistant" ? "model" : "user", parts: [{ text: m.content }] }));
      const r = await fetch(geminiUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ systemInstruction: { parts: [{ text: sys }] }, contents })
      });
      if (!r.ok) {
        const t = await r.text().catch(() => "");
        throw new Error(`Gemini error HTTP ${r.status}: ${t.slice(0, 220)}`);
      }
      const d = await r.json();
      return String(d?.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("") || "");
    }
    const defaultBase =
      provider === "deepseek" ? "https://api.deepseek.com" :
      provider === "openrouter" ? "https://openrouter.ai/api" :
      "https://api.openai.com";
    const rootUrl = baseUrl || defaultBase;
    const endpoint = rootUrl.endsWith("/v1") ? `${rootUrl}/chat/completions` : `${rootUrl}/v1/chat/completions`;
    const r = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
      body: JSON.stringify({ model, messages: msgs, temperature: 0.3 })
    });
    if (!r.ok) {
      const t = await r.text().catch(() => "");
      throw new Error(`${provider} error HTTP ${r.status}: ${t.slice(0, 220)}`);
    }
    const d = await r.json();
    return String(d?.choices?.[0]?.message?.content || "");
  }

  async function executeAgentTool(call) {
    const tool = String(call.tool || "");
    if (tool === "search_files") {
      const files = searchFilesInRoots(call.query || "", call.root || null, 30);
      return { ok: true, count: files.length, files };
    }
    if (tool === "read_file") {
      const target = resolveInsideWorkspace(call.path || "");
      return { ok: true, path: target, content: fs.readFileSync(target, "utf8").slice(0, 20_000) };
    }
    if (tool === "write_file") {
      const target = resolveInsideWorkspace(call.path || "");
      fs.mkdirSync(path.dirname(target), { recursive: true });
      fs.writeFileSync(target, String(call.content ?? ""), "utf8");
      return { ok: true, path: target, bytesWritten: Buffer.byteLength(String(call.content ?? ""), "utf8") };
    }
    if (tool === "open_app") {
      return { ok: true, app: openAppNative(call.app) };
    }
    if (tool === "open_url") {
      const url = String(call.url || "").trim();
      if (!isSafeHttpUrl(url)) throw new Error("Invalid URL");
      if (isExtensionConnected()) {
        return { ok: true, via: "extension", result: await queueBrowserCommand({ action: "open_tab", url }) };
      }
      openUrlNative(url);
      return { ok: true, via: "native", url };
    }
    if (tool === "browser_command") {
      const resExt = await queueBrowserCommand({
        action: String(call.action || "read_page"),
        url: call.url || "",
        selector: call.selector || "",
        text: call.text || "",
        direction: call.direction || "down"
      });
      return { ok: true, result: resExt };
    }
    throw new Error(`Unknown tool: ${tool}`);
  }

  const toolSteps = [];
  let reply = "";
  const workingMsgs = [...messages];
  for (let step = 0; step < 4; step++) {
    reply = await callProvider(workingMsgs);
    const match = reply.match(/<tool_call>\s*([\s\S]*?)\s*<\/tool_call>/i);
    if (!match) break;
    let parsed;
    try {
      parsed = JSON.parse(match[1]);
    } catch {
      break;
    }
    let toolRes;
    try {
      toolRes = await executeAgentTool(parsed);
      logAction("ai_tool", `${parsed.tool}: ok`);
    } catch (err) {
      toolRes = { ok: false, error: err.message };
      logAction("ai_tool", `${parsed.tool}: ${err.message}`, false);
    }
    toolSteps.push({ tool: parsed.tool, args: parsed, result: toolRes });
    workingMsgs.push({ role: "assistant", content: reply });
    workingMsgs.push({ role: "user", content: `Tool result (${parsed.tool}): ${JSON.stringify(toolRes).slice(0, 12_000)}` });
  }
  const cleanReply = reply.replace(/<tool_call>[\s\S]*?<\/tool_call>/gi, "").trim();
  return { ok: true, reply: cleanReply || reply, toolSteps, provider, model };
}

/**
 * Direct in-process handler for Electron IPC (no HTTP WebApp, no CORS, no token leak to renderer).
 */
export async function handleLocalCall(action, payload = {}) {
  switch (action) {
    case "status":
      return getStatusSnapshot(true);
    case "account:save": {
      if (typeof payload.accountEmail === "string") {
        config.accountEmail = payload.accountEmail.trim().toLowerCase();
      }
      if (Array.isArray(payload.workspaceRoots)) {
        const cleaned = payload.workspaceRoots
          .map((p) => path.resolve(String(p || "").trim()))
          .filter((p) => p && fs.existsSync(p));
        if (cleaned.length > 0) config.workspaceRoots = [...new Set(cleaned)];
      }
      saveConfig();
      logAction("settings", `Updated account=${config.accountEmail || "(any)"}, roots=${config.workspaceRoots.length}`);
      return { ok: true, accountEmail: config.accountEmail, workspaceRoots: config.workspaceRoots };
    }
    case "token:rotate": {
      config.pairingToken = "ad_" + crypto.randomBytes(18).toString("hex");
      saveConfig();
      logAction("token_rotate", "Generated new pairing token");
      return { ok: true, pairingToken: config.pairingToken };
    }
    case "files:tree": {
      const requested = String(payload.path || "");
      if (!requested) {
        const roots = config.workspaceRoots
          .map((r) => path.resolve(r))
          .filter((r) => fs.existsSync(r))
          .map((r) => ({ name: path.basename(r) || r, path: r, isDir: true, isRoot: true }));
        return { ok: true, path: "", entries: roots };
      }
      const dir = resolveInsideWorkspace(requested);
      const st = fs.statSync(dir);
      if (!st.isDirectory()) throw new Error("Path is not a directory");
      const entries = fs.readdirSync(dir, { withFileTypes: true })
        .filter((e) => !SKIP_DIRS.has(e.name) && e.name !== ".DS_Store")
        .map((e) => {
          const full = path.join(dir, e.name);
          let sizeBytes = 0;
          if (e.isFile()) {
            try { sizeBytes = fs.statSync(full).size; } catch { /* ignore */ }
          }
          return { name: e.name, path: full, isDir: e.isDirectory(), sizeBytes };
        })
        .sort((a, b) => (a.isDir === b.isDir ? a.name.localeCompare(b.name) : a.isDir ? -1 : 1));
      return { ok: true, path: dir, entries };
    }
    case "files:search": {
      const files = searchFilesInRoots(payload.q || "", payload.root || null, 60);
      logAction("files_search", `q="${payload.q || ""}" -> ${files.length} files`);
      return { ok: true, count: files.length, files };
    }
    case "files:read": {
      const target = resolveInsideWorkspace(payload.path || "");
      const st = fs.statSync(target);
      if (!st.isFile()) throw new Error("Target is not a file");
      const content = fs.readFileSync(target, "utf8").slice(0, 60_000);
      logAction("files_read", target);
      return { ok: true, path: target, sizeBytes: st.size, content };
    }
    case "files:write": {
      const targetPath = resolveInsideWorkspace(payload.path || "");
      fs.mkdirSync(path.dirname(targetPath), { recursive: true });
      fs.writeFileSync(targetPath, String(payload.content ?? ""), "utf8");
      logAction("files_write", targetPath);
      return { ok: true, path: targetPath, bytesWritten: Buffer.byteLength(String(payload.content ?? ""), "utf8") };
    }
    case "files:create": {
      const targetPath = resolveInsideWorkspace(payload.path || "");
      const isDir = Boolean(payload.isDir);
      if (fs.existsSync(targetPath)) throw new Error("File or folder already exists");
      if (isDir) fs.mkdirSync(targetPath, { recursive: true });
      else {
        fs.mkdirSync(path.dirname(targetPath), { recursive: true });
        fs.writeFileSync(targetPath, String(payload.content ?? ""), "utf8");
      }
      logAction("files_create", `${isDir ? "dir" : "file"}: ${targetPath}`);
      return { ok: true, path: targetPath, isDir };
    }
    case "open:url": {
      const url = String(payload.url || "").trim();
      if (!isSafeHttpUrl(url)) throw new Error("Invalid URL (must start with http:// or https://)");
      if (isExtensionConnected() && payload.preferExtension !== false) {
        const result = await queueBrowserCommand({ action: "open_tab", url });
        logAction("open_url", `${url} (via extension)`);
        return { ok: true, via: "extension", result };
      }
      openUrlNative(url);
      logAction("open_url", `${url} (native browser)`);
      return { ok: true, via: "native", url };
    }
    case "open:app": {
      const launched = openAppNative(payload.app);
      logAction("open_app", launched);
      return { ok: true, app: launched };
    }
    case "browser:command": {
      const cmdAction = String(payload.action || "").trim();
      if (!cmdAction) throw new Error("action is required");
      if (cmdAction === "open_tab" && !isSafeHttpUrl(payload.url)) throw new Error("Invalid URL for open_tab");
      const result = await queueBrowserCommand({
        action: cmdAction,
        url: payload.url || "",
        selector: payload.selector || "",
        text: payload.text || "",
        direction: payload.direction || "down",
        tabId: payload.tabId ?? null
      });
      logAction("browser_cmd", `${cmdAction} ${payload.url || payload.selector || ""}`.trim());
      return { ok: true, result };
    }
    case "ai:getConfig": {
      const ai = config.ai || {};
      const key = String(ai.apiKey || "");
      return {
        ok: true,
        provider: ai.provider || "ollama",
        baseUrl: ai.baseUrl || "http://127.0.0.1:11434",
        model: ai.model || "qwen2.5-coder:7b",
        hasApiKey: key.length > 0,
        apiKeyPreview: key.length > 6 ? `${key.slice(0, 3)}...${key.slice(-4)}` : (key ? "***" : "")
      };
    }
    case "ai:saveConfig": {
      const prev = config.ai || {};
      const provider = String(payload.provider || prev.provider || "ollama").trim().toLowerCase();
      const baseUrl = String(payload.baseUrl || prev.baseUrl || "").trim().replace(/\/+$/, "");
      const model = String(payload.model || prev.model || "").trim();
      const apiKey = payload.clearApiKey
        ? ""
        : (typeof payload.apiKey === "string" && payload.apiKey.trim() ? payload.apiKey.trim() : (prev.apiKey || ""));
      config.ai = { provider, baseUrl, model, apiKey };
      saveConfig();
      logAction("ai_config", `Updated provider=${provider}, model=${model}`);
      return { ok: true, provider, baseUrl, model, hasApiKey: Boolean(apiKey) };
    }
    case "ai:chat":
      return runAiChat(payload);
    default:
      throw new Error(`Unknown IPC action: ${action}`);
  }
}

function readJsonBody(req, maxBytes = 2 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > maxBytes) {
        reject(new Error("Payload too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      const raw = Buffer.concat(chunks).toString("utf8").trim();
      if (!raw) return resolve({});
      try { resolve(JSON.parse(raw)); } catch { reject(new Error("Invalid JSON body")); }
    });
    req.on("error", reject);
  });
}

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-AetherDeck-Account, X-Extension-Version",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS"
  });
  res.end(body);
}

function isAuthorized(req) {
  const auth = String(req.headers.authorization || "");
  const bearer = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  const isLocal =
    req.socket.remoteAddress === "127.0.0.1" ||
    req.socket.remoteAddress === "::1" ||
    req.socket.remoteAddress === "::ffff:127.0.0.1";
  if (!bearer) return { ok: false, reason: "Missing Authorization Bearer token" };
  const a = Buffer.from(bearer);
  const b = Buffer.from(config.pairingToken);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
    return { ok: false, reason: "Invalid pairing token" };
  }
  const accountHdr = String(req.headers["x-aetherdeck-account"] || "").trim().toLowerCase();
  if (!isLocal && config.accountEmail && accountHdr && accountHdr !== config.accountEmail.toLowerCase()) {
    return { ok: false, reason: "Account email does not match paired PC account" };
  }
  return { ok: true, isLocal };
}

/**
 * Headless JSON-only API bridge for Mobile Companion (2.3.0-bata) and Browser Extension (1.0.0-bata).
 * Serves ZERO HTML/CSS/JS WebApp UI.
 */
export function startApiBridge() {
  const server = http.createServer(async (req, res) => {
    if (req.method === "OPTIONS") {
      sendJson(res, 204, {});
      return;
    }
    const urlObj = new URL(req.url || "/", `http://${req.headers.host || "127.0.0.1"}`);
    const pathname = urlObj.pathname;

    try {
      if (pathname === "/" || pathname === "/api/health") {
        sendJson(res, 200, {
          ok: true,
          app: "AetherDeckAi Desktop API Bridge",
          mode: "api-only",
          version: VERSION,
          accountEmail: config.accountEmail || "",
          extensionConnected: isExtensionConnected(),
          platform: process.platform,
          allowedApps: Object.keys(APP_COMMANDS)
        });
        return;
      }

      const auth = isAuthorized(req);
      if (!auth.ok) {
        sendJson(res, 401, { ok: false, error: auth.reason });
        return;
      }

      if (pathname === "/api/status" && req.method === "GET") {
        sendJson(res, 200, getStatusSnapshot(false));
        return;
      }
      if (pathname === "/api/files/search" && req.method === "GET") {
        sendJson(res, 200, await handleLocalCall("files:search", { q: urlObj.searchParams.get("q") || "", root: urlObj.searchParams.get("root") || "" }));
        return;
      }
      if (pathname === "/api/files/read" && req.method === "GET") {
        sendJson(res, 200, await handleLocalCall("files:read", { path: urlObj.searchParams.get("path") || "" }));
        return;
      }
      if (pathname === "/api/files/write" && req.method === "POST") {
        sendJson(res, 200, await handleLocalCall("files:write", await readJsonBody(req)));
        return;
      }
      if (pathname === "/api/open-url" && req.method === "POST") {
        sendJson(res, 200, await handleLocalCall("open:url", await readJsonBody(req)));
        return;
      }
      if (pathname === "/api/open-app" && req.method === "POST") {
        sendJson(res, 200, await handleLocalCall("open:app", await readJsonBody(req)));
        return;
      }
      if (pathname === "/api/browser/command" && req.method === "POST") {
        sendJson(res, 200, await handleLocalCall("browser:command", await readJsonBody(req)));
        return;
      }
      if (pathname === "/api/extension/poll" && req.method === "GET") {
        extensionLastSeenAt = Date.now();
        extensionInfo = {
          version: String(req.headers["x-extension-version"] || VERSION),
          browser: String(urlObj.searchParams.get("browser") || "Chrome/Edge")
        };
        const cmd = pendingBrowserCommands.shift() || null;
        sendJson(res, 200, { ok: true, command: cmd });
        return;
      }
      if (pathname === "/api/extension/result" && req.method === "POST") {
        extensionLastSeenAt = Date.now();
        const body = await readJsonBody(req);
        const pending = commandResolvers.get(body.id);
        if (pending) {
          clearTimeout(pending.timer);
          commandResolvers.delete(body.id);
          if (body.ok) pending.resolve(body.result);
          else pending.reject(new Error(body.error || "Extension command failed"));
        }
        sendJson(res, 200, { ok: true });
        return;
      }

      sendJson(res, 404, { ok: false, error: "Not found" });
    } catch (err) {
      logAction("error", `${pathname}: ${err.message}`, false);
      sendJson(res, 400, { ok: false, error: err.message || "Request failed" });
    }
  });

  server.on("error", (err) => {
    if (err && err.code === "EADDRINUSE") {
      writeLog(`API bridge port ${PORT} already in use; continuing without duplicate listener.`);
      return;
    }
    writeLog(`API bridge error: ${err?.message || err}`);
  });

  server.listen(PORT, HOST, () => {
    writeLog(`AetherDeckAi API bridge (api-only, no WebApp) listening on ${HOST}:${PORT}`);
  });

  return server;
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isMain) {
  startApiBridge();
  writeLog(`Pairing Token: ${config.pairingToken}`);
}
