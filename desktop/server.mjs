import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import crypto from "node:crypto";
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PUBLIC_DIR = path.join(__dirname, "public");
const VERSION = "1.0.0-bata";
const PORT = Number(process.env.PORT || 4789);
const HOST = process.env.HOST || "0.0.0.0";

const CONFIG_DIR = path.join(os.homedir(), ".aetherdeck");
const CONFIG_PATH = path.join(CONFIG_DIR, "config.json");
const LOG_PATH = path.join(CONFIG_DIR, "desktop.log");
const WINDOW_PROFILE_DIR = path.join(CONFIG_DIR, "window-profile");

function writeLog(message) {
  const line = `[${new Date().toISOString()}] ${message}`;
  try {
    console.log(line);
  } catch {
    // ignore when running under Windows GUI subsystem with no console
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
      // fall through and regenerate cleanly
    }
  }
  const defaultRoots = [path.join(os.homedir(), "Documents"), path.join(os.homedir(), "Desktop")]
    .filter((p) => fs.existsSync(p));
  const fresh = {
    version: VERSION,
    accountEmail: "",
    pairingToken: "ad_" + crypto.randomBytes(18).toString("hex"),
    workspaceRoots: defaultRoots.length > 0 ? defaultRoots : [os.homedir()],
    customApps: {}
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

// Browser Extension short-poll queue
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
            results.push({
              name: ent.name,
              path: full,
              sizeBytes: st.size,
              updatedAt: st.mtime.toISOString()
            });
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
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error("Invalid JSON body"));
      }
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

function isAuthorized(req, urlObj) {
  const auth = String(req.headers.authorization || "");
  const bearer = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  const isLocalDashboard =
    req.socket.remoteAddress === "127.0.0.1" ||
    req.socket.remoteAddress === "::1" ||
    req.socket.remoteAddress === "::ffff:127.0.0.1";

  // Local dashboard UI calling without token still needs token for security except initial local bootstrap endpoint
  if (!bearer) return { ok: false, reason: "Missing Authorization Bearer token" };
  const a = Buffer.from(bearer);
  const b = Buffer.from(config.pairingToken);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
    return { ok: false, reason: "Invalid pairing token" };
  }
  const accountHdr = String(req.headers["x-aetherdeck-account"] || "").trim().toLowerCase();
  if (
    !isLocalDashboard &&
    config.accountEmail &&
    accountHdr &&
    accountHdr !== config.accountEmail.toLowerCase()
  ) {
    return { ok: false, reason: "Account email does not match paired PC account" };
  }
  return { ok: true, isLocalDashboard, urlObj };
}

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".svg": "image/svg+xml"
};

function serveStatic(res, reqPath) {
  const clean = reqPath === "/" ? "/index.html" : reqPath;
  const embedded = globalThis.__EMBEDDED_ASSETS__;
  if (embedded && Object.prototype.hasOwnProperty.call(embedded, clean)) {
    const ext = path.extname(clean).toLowerCase();
    const mime = MIME_TYPES[ext] || "application/octet-stream";
    const buf = Buffer.from(embedded[clean], "base64");
    res.writeHead(200, { "Content-Type": mime, "Content-Length": buf.length });
    res.end(buf);
    return;
  }
  const target = path.resolve(PUBLIC_DIR, "." + clean);
  if (!target.startsWith(PUBLIC_DIR + path.sep) && target !== path.join(PUBLIC_DIR, "index.html")) {
    res.writeHead(403);
    res.end("Forbidden");
    return;
  }
  if (!fs.existsSync(target) || fs.statSync(target).isDirectory()) {
    res.writeHead(404);
    res.end("Not found");
    return;
  }
  const ext = path.extname(target).toLowerCase();
  const mime = MIME_TYPES[ext] || "application/octet-stream";
  res.writeHead(200, { "Content-Type": mime });
  fs.createReadStream(target).pipe(res);
}

function queueBrowserCommand(payload, timeoutMs = 15_000) {
  if (!isExtensionConnected()) {
    return Promise.reject(new Error("Browser extension is not connected yet. Load /browser-extension in Chrome/Edge and paste your Pairing Token."));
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

const server = http.createServer(async (req, res) => {
  if (req.method === "OPTIONS") {
    sendJson(res, 204, {});
    return;
  }
  const urlObj = new URL(req.url || "/", `http://${req.headers.host || "127.0.0.1"}`);
  const pathname = urlObj.pathname;

  // Serve static dashboard UI
  if (!pathname.startsWith("/api/")) {
    serveStatic(res, pathname);
    return;
  }

  try {
    if (pathname === "/api/health" && req.method === "GET") {
      sendJson(res, 200, {
        ok: true,
        app: "AetherDeckAi Desktop Companion",
        version: VERSION,
        accountEmail: config.accountEmail || "",
        extensionConnected: isExtensionConnected(),
        platform: process.platform,
        allowedApps: Object.keys(APP_COMMANDS)
      });
      return;
    }

    // Localhost-only bootstrap so the PC dashboard UI opens ready without copy-pasting token manually
    if (pathname === "/api/local-bootstrap" && req.method === "GET") {
      const remote = req.socket.remoteAddress || "";
      const isLocal = remote === "127.0.0.1" || remote === "::1" || remote === "::ffff:127.0.0.1";
      if (!isLocal) {
        sendJson(res, 403, { ok: false, error: "Local dashboard access only" });
        return;
      }
      sendJson(res, 200, {
        ok: true,
        version: VERSION,
        pairingToken: config.pairingToken,
        accountEmail: config.accountEmail,
        workspaceRoots: config.workspaceRoots,
        lanUrls: getLanUrls(),
        extensionConnected: isExtensionConnected(),
        extensionInfo,
        allowedApps: Object.keys(APP_COMMANDS),
        auditLogs
      });
      return;
    }

    // All remaining endpoints require Bearer pairing token
    const auth = isAuthorized(req, urlObj);
    if (!auth.ok) {
      sendJson(res, 401, { ok: false, error: auth.reason });
      return;
    }

    if (pathname === "/api/status" && req.method === "GET") {
      sendJson(res, 200, {
        ok: true,
        version: VERSION,
        accountEmail: config.accountEmail,
        workspaceRoots: config.workspaceRoots,
        lanUrls: getLanUrls(),
        extensionConnected: isExtensionConnected(),
        extensionInfo,
        allowedApps: Object.keys(APP_COMMANDS),
        auditLogs
      });
      return;
    }

    if (pathname === "/api/account" && req.method === "POST") {
      const body = await readJsonBody(req);
      if (typeof body.accountEmail === "string") {
        config.accountEmail = body.accountEmail.trim().toLowerCase();
      }
      if (Array.isArray(body.workspaceRoots)) {
        const cleaned = body.workspaceRoots
          .map((p) => path.resolve(String(p || "").trim()))
          .filter((p) => p && fs.existsSync(p));
        if (cleaned.length > 0) config.workspaceRoots = [...new Set(cleaned)];
      }
      saveConfig();
      logAction("settings", `Updated account=${config.accountEmail || "(any)"}, roots=${config.workspaceRoots.length}`);
      sendJson(res, 200, { ok: true, accountEmail: config.accountEmail, workspaceRoots: config.workspaceRoots });
      return;
    }

    if (pathname === "/api/token/rotate" && req.method === "POST") {
      config.pairingToken = "ad_" + crypto.randomBytes(18).toString("hex");
      saveConfig();
      logAction("token_rotate", "Generated new pairing token");
      sendJson(res, 200, { ok: true, pairingToken: config.pairingToken });
      return;
    }

    if (pathname === "/api/files/search" && req.method === "GET") {
      const q = urlObj.searchParams.get("q") || "";
      const root = urlObj.searchParams.get("root") || "";
      const files = searchFilesInRoots(q, root || null, 60);
      logAction("files_search", `q="${q}" -> ${files.length} files`);
      sendJson(res, 200, { ok: true, count: files.length, files });
      return;
    }

    if (pathname === "/api/files/read" && req.method === "GET") {
      const target = resolveInsideWorkspace(urlObj.searchParams.get("path") || "");
      const st = fs.statSync(target);
      if (!st.isFile()) throw new Error("Target is not a file");
      const content = fs.readFileSync(target, "utf8").slice(0, 60_000);
      logAction("files_read", target);
      sendJson(res, 200, { ok: true, path: target, sizeBytes: st.size, content });
      return;
    }

    if (pathname === "/api/files/write" && req.method === "POST") {
      const body = await readJsonBody(req);
      const targetPath = resolveInsideWorkspace(body.path || "");
      fs.mkdirSync(path.dirname(targetPath), { recursive: true });
      fs.writeFileSync(targetPath, String(body.content ?? ""), "utf8");
      logAction("files_write", targetPath);
      sendJson(res, 200, { ok: true, path: targetPath, bytesWritten: Buffer.byteLength(String(body.content ?? ""), "utf8") });
      return;
    }

    if (pathname === "/api/files/tree" && req.method === "GET") {
      const requested = urlObj.searchParams.get("path") || "";
      if (!requested) {
        const roots = config.workspaceRoots
          .map((r) => path.resolve(r))
          .filter((r) => fs.existsSync(r))
          .map((r) => ({ name: path.basename(r) || r, path: r, isDir: true, isRoot: true }));
        sendJson(res, 200, { ok: true, path: "", entries: roots });
        return;
      }
      const dir = resolveInsideWorkspace(requested);
      const st = fs.statSync(dir);
      if (!st.isDirectory()) throw new Error("Path is not a directory");
      const rawEntries = fs.readdirSync(dir, { withFileTypes: true });
      const entries = rawEntries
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
      sendJson(res, 200, { ok: true, path: dir, entries });
      return;
    }

    if (pathname === "/api/files/create" && req.method === "POST") {
      const body = await readJsonBody(req);
      const targetPath = resolveInsideWorkspace(body.path || "");
      const isDir = Boolean(body.isDir);
      if (fs.existsSync(targetPath)) {
        throw new Error("File or folder already exists");
      }
      if (isDir) {
        fs.mkdirSync(targetPath, { recursive: true });
      } else {
        fs.mkdirSync(path.dirname(targetPath), { recursive: true });
        fs.writeFileSync(targetPath, String(body.content ?? ""), "utf8");
      }
      logAction("files_create", `${isDir ? "dir" : "file"}: ${targetPath}`);
      sendJson(res, 200, { ok: true, path: targetPath, isDir });
      return;
    }

    if (pathname === "/api/dialog/pick-folder" && req.method === "POST") {
      if (!auth.isLocalDashboard) {
        sendJson(res, 403, { ok: false, error: "Local app window only" });
        return;
      }
      if (process.platform !== "win32") {
        sendJson(res, 200, { ok: true, supported: false, path: "" });
        return;
      }
      const chosen = await new Promise((resolve) => {
        const psScript = [
          "Add-Type -AssemblyName System.Windows.Forms;",
          "$d = New-Object System.Windows.Forms.FolderBrowserDialog;",
          "$d.Description = 'Select Workspace Folder for AetherDeckAi Desktop';",
          "$d.ShowNewFolderButton = $true;",
          "if ($d.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) { Write-Output $d.SelectedPath }"
        ].join(" ");
        const p = spawn("powershell", ["-NoProfile", "-STA", "-Command", psScript], { windowsHide: true });
        let out = "";
        p.stdout.on("data", (d) => { out += d.toString("utf8"); });
        p.on("close", () => resolve(out.trim()));
        p.on("error", () => resolve(""));
      });
      if (chosen && fs.existsSync(chosen)) {
        const resolved = path.resolve(chosen);
        if (!config.workspaceRoots.includes(resolved)) {
          config.workspaceRoots.unshift(resolved);
          saveConfig();
        }
        logAction("workspace_add", resolved);
        sendJson(res, 200, { ok: true, supported: true, path: resolved, workspaceRoots: config.workspaceRoots });
      } else {
        sendJson(res, 200, { ok: true, supported: true, path: "" });
      }
      return;
    }

    if (pathname === "/api/ai/config" && req.method === "GET") {
      if (!auth.isLocalDashboard) {
        sendJson(res, 403, { ok: false, error: "Local app window only" });
        return;
      }
      const ai = config.ai || {};
      const key = String(ai.apiKey || "");
      sendJson(res, 200, {
        ok: true,
        provider: ai.provider || "ollama",
        baseUrl: ai.baseUrl || "http://127.0.0.1:11434",
        model: ai.model || "qwen2.5-coder:7b",
        hasApiKey: key.length > 0,
        apiKeyPreview: key.length > 6 ? `${key.slice(0, 3)}...${key.slice(-4)}` : (key ? "***" : "")
      });
      return;
    }

    if (pathname === "/api/ai/config" && req.method === "POST") {
      if (!auth.isLocalDashboard) {
        sendJson(res, 403, { ok: false, error: "Local app window only" });
        return;
      }
      const body = await readJsonBody(req);
      const prev = config.ai || {};
      const provider = String(body.provider || prev.provider || "ollama").trim().toLowerCase();
      const baseUrl = String(body.baseUrl || prev.baseUrl || "").trim().replace(/\/+$/, "");
      const model = String(body.model || prev.model || "").trim();
      const apiKey = body.clearApiKey
        ? ""
        : (typeof body.apiKey === "string" && body.apiKey.trim() ? body.apiKey.trim() : (prev.apiKey || ""));
      config.ai = { provider, baseUrl, model, apiKey };
      saveConfig();
      logAction("ai_config", `Updated provider=${provider}, model=${model}`);
      sendJson(res, 200, { ok: true, provider, baseUrl, model, hasApiKey: Boolean(apiKey) });
      return;
    }

    if (pathname === "/api/ai/chat" && req.method === "POST") {
      if (!auth.isLocalDashboard) {
        sendJson(res, 403, { ok: false, error: "Local app window only" });
        return;
      }
      const body = await readJsonBody(req, 4 * 1024 * 1024);
      const ai = config.ai || {};
      const provider = String(ai.provider || "ollama").toLowerCase();
      const baseUrl = String(ai.baseUrl || (provider === "ollama" ? "http://127.0.0.1:11434" : "")).replace(/\/+$/, "");
      const model = String(ai.model || "").trim();
      const apiKey = String(ai.apiKey || "").trim();

      if (!model) {
        throw new Error("กรุณาตั้งค่าชื่อโมเดลในเมนู AI Settings ก่อนใช้งาน");
      }
      if (provider !== "ollama" && !apiKey) {
        throw new Error(`กรุณาใส่ API Key สำหรับ ${provider} ในเมนู AI Settings (หรือสลับเป็น Ollama ในเครื่อง)`);
      }

      const activeFile = body.activeFile && body.activeFile.path
        ? `\nActive open file: ${body.activeFile.path}\n\`\`\`\n${String(body.activeFile.content || "").slice(0, 14_000)}\n\`\`\``
        : "";
      const systemPrompt = [
        "You are AetherDeckAi Desktop Agent — a fast, accurate coding & PC automation assistant running inside the user's standalone Windows IDE.",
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
          const endpoint = `${baseUrl || "http://127.0.0.1:11434"}/api/chat`;
          const r = await fetch(endpoint, {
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
        // OpenAI-compatible (openai, deepseek, openrouter, custom)
        const defaultBase =
          provider === "deepseek" ? "https://api.deepseek.com" :
          provider === "openrouter" ? "https://openrouter.ai/api" :
          "https://api.openai.com";
        const rootUrl = baseUrl || defaultBase;
        const endpoint = rootUrl.endsWith("/v1")
          ? `${rootUrl}/chat/completions`
          : `${rootUrl}/v1/chat/completions`;
        const r = await fetch(endpoint, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${apiKey}`
          },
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
          const content = fs.readFileSync(target, "utf8").slice(0, 20_000);
          return { ok: true, path: target, content };
        }
        if (tool === "write_file") {
          const target = resolveInsideWorkspace(call.path || "");
          fs.mkdirSync(path.dirname(target), { recursive: true });
          fs.writeFileSync(target, String(call.content ?? ""), "utf8");
          return { ok: true, path: target, bytesWritten: Buffer.byteLength(String(call.content ?? ""), "utf8") };
        }
        if (tool === "open_app") {
          const launched = openAppNative(call.app);
          return { ok: true, app: launched };
        }
        if (tool === "open_url") {
          const url = String(call.url || "").trim();
          if (!isSafeHttpUrl(url)) throw new Error("Invalid URL");
          if (isExtensionConnected()) {
            const resExt = await queueBrowserCommand({ action: "open_tab", url });
            return { ok: true, via: "extension", result: resExt };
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
      let workingMsgs = [...messages];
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
      sendJson(res, 200, { ok: true, reply: cleanReply || reply, toolSteps, provider, model });
      return;
    }

    if (pathname === "/api/open-url" && req.method === "POST") {
      const body = await readJsonBody(req);
      const url = String(body.url || "").trim();
      if (!isSafeHttpUrl(url)) throw new Error("Invalid URL (must start with http:// or https://)");
      if (isExtensionConnected() && body.preferExtension !== false) {
        const result = await queueBrowserCommand({ action: "open_tab", url });
        logAction("open_url", `${url} (via extension)`);
        sendJson(res, 200, { ok: true, via: "extension", result });
      } else {
        openUrlNative(url);
        logAction("open_url", `${url} (native browser)`);
        sendJson(res, 200, { ok: true, via: "native", url });
      }
      return;
    }

    if (pathname === "/api/open-app" && req.method === "POST") {
      const body = await readJsonBody(req);
      const launched = openAppNative(body.app);
      logAction("open_app", launched);
      sendJson(res, 200, { ok: true, app: launched });
      return;
    }

    if (pathname === "/api/browser/command" && req.method === "POST") {
      const body = await readJsonBody(req);
      const action = String(body.action || "").trim();
      if (!action) throw new Error("action is required");
      if (action === "open_tab" && !isSafeHttpUrl(body.url)) {
        throw new Error("Invalid URL for open_tab");
      }
      const result = await queueBrowserCommand({
        action,
        url: body.url || "",
        selector: body.selector || "",
        text: body.text || "",
        direction: body.direction || "down",
        tabId: body.tabId ?? null
      });
      logAction("browser_cmd", `${action} ${body.url || body.selector || ""}`.trim());
      sendJson(res, 200, { ok: true, result });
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

    if (pathname === "/api/quit" && req.method === "POST") {
      if (!auth.isLocalDashboard) {
        sendJson(res, 403, { ok: false, error: "Local app window only" });
        return;
      }
      sendJson(res, 200, { ok: true, quitting: true });
      writeLog("Quit requested from desktop window");
      setTimeout(() => process.exit(0), 150);
      return;
    }

    sendJson(res, 404, { ok: false, error: "Not found" });
  } catch (err) {
    logAction("error", `${pathname}: ${err.message}`, false);
    sendJson(res, 400, { ok: false, error: err.message || "Request failed" });
  }
});

const DASHBOARD_URL = `http://127.0.0.1:${PORT}`;

function findWindowsAppBrowser() {
  const pf = process.env.ProgramFiles || "C:\\Program Files";
  const pf86 = process.env["ProgramFiles(x86)"] || "C:\\Program Files (x86)";
  const localApp = process.env.LOCALAPPDATA || "";
  const candidates = [
    path.join(pf86, "Microsoft", "Edge", "Application", "msedge.exe"),
    path.join(pf, "Microsoft", "Edge", "Application", "msedge.exe"),
    localApp ? path.join(localApp, "Microsoft", "Edge", "Application", "msedge.exe") : "",
    path.join(pf, "Google", "Chrome", "Application", "chrome.exe"),
    path.join(pf86, "Google", "Chrome", "Application", "chrome.exe"),
    localApp ? path.join(localApp, "Google", "Chrome", "Application", "chrome.exe") : ""
  ].filter(Boolean);
  return candidates.find((p) => fs.existsSync(p)) || null;
}

function launchDesktopWindow(exitOnClose = true) {
  if (process.platform !== "win32" || process.env.NO_OPEN) return;
  const appBrowser = findWindowsAppBrowser();
  if (appBrowser) {
    try {
      fs.mkdirSync(WINDOW_PROFILE_DIR, { recursive: true });
      const launchedAt = Date.now();
      const args = [
        `--app=${DASHBOARD_URL}`,
        `--user-data-dir=${WINDOW_PROFILE_DIR}`,
        "--window-size=1200,820",
        "--new-window",
        "--no-first-run",
        "--no-default-browser-check",
        "--disable-extensions",
        "--disable-background-mode"
      ];
      const winProc = spawn(appBrowser, args, {
        stdio: "ignore",
        windowsHide: false
      });
      writeLog(`Launched standalone app window via ${path.basename(appBrowser)}`);
      if (exitOnClose) {
        winProc.on("exit", (code) => {
          const ranMs = Date.now() - launchedAt;
          if (ranMs >= 3000) {
            writeLog(`App window closed after ${Math.round(ranMs / 1000)}s (code=${code}), shutting down.`);
            process.exit(0);
          } else {
            writeLog(`App window launcher exited early (${ranMs}ms); keeping server running.`);
          }
        });
      }
      winProc.on("error", () => openUrlNative(DASHBOARD_URL));
      return;
    } catch {
      // fall through to default browser
    }
  }
  try {
    openUrlNative(DASHBOARD_URL);
  } catch {
    // ignore if no browser available
  }
}

process.on("uncaughtException", (err) => {
  writeLog(`Uncaught exception: ${err?.stack || err}`);
});

server.on("error", (err) => {
  if (err && err.code === "EADDRINUSE") {
    writeLog(`Already running on ${DASHBOARD_URL}; opening app window.`);
    launchDesktopWindow(false);
    setTimeout(() => process.exit(0), 600);
    return;
  }
  writeLog(`Failed to start server: ${err?.message || err}`);
  process.exit(1);
});

server.listen(PORT, HOST, () => {
  writeLog(`AetherDeckAi Desktop Companion v${VERSION} started at ${DASHBOARD_URL}`);
  writeLog(`Workspaces: ${config.workspaceRoots.join(", ")}`);
  launchDesktopWindow(true);
});
