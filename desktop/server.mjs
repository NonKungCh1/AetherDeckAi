import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import crypto from "node:crypto";
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";
import { MCP_PRESETS, MCP_CATEGORIES } from "./mcp-catalog.mjs";
import { OPENCODE_ALL_MODELS, OPENCODE_FREE_MODEL_IDS, PROVIDER_CATALOG_LIST } from "./opencode-catalog.mjs";
import { createZipArchive, extractZipArchive } from "./zip-utils.mjs";

export const VERSION = "1.0.3-bata";
const PORT = Number(process.env.PORT || 4789);
const HOST = process.env.HOST || "0.0.0.0";
const FIRESTORE_DB_ID = "ai-studio-android-omniai-3b92bcbd-7929-460d-ac30-83387d1b7c22";
const DEFAULT_UPDATE_MANIFEST_URL = "https://nonkungch.github.io/AetherDeckAi/updates.json";
const DEFAULT_GITHUB_REPO = "NonKungCh/AetherDeckAi";

const CONFIG_DIR = path.join(os.homedir(), ".aetherdeck");
const CONFIG_PATH = path.join(CONFIG_DIR, "config.json");
const CONV_PATH = path.join(CONFIG_DIR, "conversations.json");
const ACCOUNTS_PATH = path.join(CONFIG_DIR, "accounts.json");
const LOG_PATH = path.join(CONFIG_DIR, "desktop.log");

export function writeLog(message) {
  const line = `[${new Date().toISOString()}] ${message}`;
  try { console.log(line); } catch { /* ignore when no console */ }
  try {
    fs.mkdirSync(CONFIG_DIR, { recursive: true });
    if (fs.existsSync(LOG_PATH) && fs.statSync(LOG_PATH).size > 256 * 1024) {
      fs.writeFileSync(LOG_PATH, "", "utf8");
    }
    fs.appendFileSync(LOG_PATH, line + "\n", "utf8");
  } catch { /* ignore */ }
}

function ensureConfig() {
  fs.mkdirSync(CONFIG_DIR, { recursive: true });
  if (fs.existsSync(CONFIG_PATH)) {
    try {
      const parsed = JSON.parse(fs.readFileSync(CONFIG_PATH, "utf8"));
      if (parsed.pairingToken && Array.isArray(parsed.workspaceRoots)) {
        if (!Array.isArray(parsed.mcpServers)) parsed.mcpServers = [];
        if (!Array.isArray(parsed.skills)) parsed.skills = [];
        if (!Array.isArray(parsed.syncedProviders)) parsed.syncedProviders = [];
        if (typeof parsed.syncedActiveProviderId !== "string") parsed.syncedActiveProviderId = "";
        if (typeof parsed.syncedActiveModelId !== "string") parsed.syncedActiveModelId = "";
        if (typeof parsed.syncedAt !== "number") parsed.syncedAt = 0;
        if (typeof parsed.displayName !== "string") parsed.displayName = "";
        if (typeof parsed.updateSourceUrl !== "string") parsed.updateSourceUrl = "";
        if (typeof parsed.remoteUrl !== "string") parsed.remoteUrl = "";
        if (!parsed.googleOAuth || typeof parsed.googleOAuth !== "object") {
          parsed.googleOAuth = { clientId: "", clientSecret: "" };
        }
        if (!parsed.deviceId || typeof parsed.deviceId !== "string") {
          parsed.deviceId = "pc_" + crypto.randomBytes(8).toString("hex");
        }
        if (!parsed.deviceName || typeof parsed.deviceName !== "string") {
          parsed.deviceName = String(os.hostname() || "Windows PC").slice(0, 80);
        }
        if (!parsed.ai || typeof parsed.ai !== "object") {
          parsed.ai = { provider: "ollama", baseUrl: "http://127.0.0.1:11434", model: "qwen2.5-coder:7b", apiKey: "" };
        }
        return parsed;
      }
    } catch { /* regenerate */ }
  }
  const defaultRoots = [path.join(os.homedir(), "Documents"), path.join(os.homedir(), "Desktop")]
    .filter((p) => fs.existsSync(p));
  const fresh = {
    version: VERSION,
    deviceId: "pc_" + crypto.randomBytes(8).toString("hex"),
    deviceName: String(os.hostname() || "Windows PC").slice(0, 80),
    accountEmail: "",
    displayName: "",
    updateSourceUrl: "",
    remoteUrl: "",
    googleOAuth: { clientId: "", clientSecret: "" },
    pairingToken: "ad_" + crypto.randomBytes(18).toString("hex"),
    workspaceRoots: defaultRoots.length > 0 ? defaultRoots : [os.homedir()],
    customApps: {},
    mcpServers: [],
    skills: [],
    syncedProviders: [],
    syncedActiveProviderId: "",
    syncedActiveModelId: "",
    syncedAt: 0,
    ai: {
      provider: "ollama",
      baseUrl: "http://127.0.0.1:11434",
      model: "qwen2.5-coder:7b",
      apiKey: ""
    }
  };
  try {
    fs.writeFileSync(CONFIG_PATH, JSON.stringify(fresh, null, 2), "utf8");
  } catch (err) {
    writeLog(`Could not persist initial config: ${err?.message || err}`);
  }
  return fresh;
}

let config = ensureConfig();
function saveConfig() {
  fs.writeFileSync(CONFIG_PATH, JSON.stringify(config, null, 2), "utf8");
}

function loadAccountsStore() {
  try {
    if (fs.existsSync(ACCOUNTS_PATH)) {
      const parsed = JSON.parse(fs.readFileSync(ACCOUNTS_PATH, "utf8"));
      if (parsed && typeof parsed.accounts === "object") {
        return { accounts: parsed.accounts || {}, session: parsed.session || null };
      }
    }
  } catch { /* regenerate */ }
  return { accounts: {}, session: null };
}

let accountsStore = loadAccountsStore();
function saveAccountsStore() {
  fs.mkdirSync(CONFIG_DIR, { recursive: true });
  fs.writeFileSync(ACCOUNTS_PATH, JSON.stringify(accountsStore, null, 2), "utf8");
}

function hashPassword(password, saltHex) {
  return crypto.scryptSync(String(password), String(saltHex), 64).toString("hex");
}

function verifyPassword(password, saltHex, expectedHex) {
  const actual = Buffer.from(hashPassword(password, saltHex), "hex");
  const expected = Buffer.from(String(expectedHex || ""), "hex");
  if (actual.length !== expected.length) return false;
  return crypto.timingSafeEqual(actual, expected);
}

let pendingGoogleOAuth = { server: null, timer: null };
let googleAuthState = { status: "idle", error: "", startedAt: 0 };

function getGoogleOAuthConfig() {
  const saved = config.googleOAuth || {};
  const clientId = String(saved.clientId || process.env.GOOGLE_OAUTH_CLIENT_ID || "").trim();
  const clientSecret = String(saved.clientSecret || process.env.GOOGLE_OAUTH_CLIENT_SECRET || "").trim();
  return {
    clientId,
    clientSecret,
    hasClientSecret: clientSecret.length > 0,
    configured: clientId.length > 10 && clientId.endsWith(".apps.googleusercontent.com")
  };
}

function isSafeGoogleAvatar(raw) {
  try {
    const u = new URL(String(raw || ""));
    return u.protocol === "https:" && (u.hostname === "lh3.googleusercontent.com" || u.hostname.endsWith(".googleusercontent.com"));
  } catch {
    return false;
  }
}

function escapeHtml(raw) {
  return String(raw || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

const DEFAULT_FIREBASE_WEB_CONFIG = {
  apiKey: "AIzaSyAn7fHu-krOXLB3W-LpV_oIatwxEKGtG0c",
  authDomain: "gen-lang-client-0383610790.firebaseapp.com",
  projectId: "gen-lang-client-0383610790"
};

function getFirebaseWebConfig() {
  const custom = config.firebaseAuth || {};
  return {
    apiKey: String(process.env.FIREBASE_API_KEY || custom.apiKey || DEFAULT_FIREBASE_WEB_CONFIG.apiKey).trim(),
    authDomain: String(process.env.FIREBASE_AUTH_DOMAIN || custom.authDomain || DEFAULT_FIREBASE_WEB_CONFIG.authDomain).trim(),
    projectId: String(process.env.FIREBASE_PROJECT_ID || custom.projectId || DEFAULT_FIREBASE_WEB_CONFIG.projectId).trim()
  };
}

let pendingFirebaseAuth = { state: "", expiresAt: 0, timer: null };

function closePendingFirebaseAuth() {
  if (pendingFirebaseAuth.timer) {
    clearTimeout(pendingFirebaseAuth.timer);
    pendingFirebaseAuth.timer = null;
  }
  pendingFirebaseAuth.state = "";
  pendingFirebaseAuth.expiresAt = 0;
}

function verifyFirebaseState(incoming) {
  if (!pendingFirebaseAuth.state || Date.now() > pendingFirebaseAuth.expiresAt) return false;
  const a = Buffer.from(String(incoming || ""));
  const b = Buffer.from(pendingFirebaseAuth.state);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

function closePendingGoogleOAuth() {
  closePendingFirebaseAuth();
  if (pendingGoogleOAuth.timer) {
    clearTimeout(pendingGoogleOAuth.timer);
    pendingGoogleOAuth.timer = null;
  }
  if (pendingGoogleOAuth.server) {
    try { pendingGoogleOAuth.server.close(); } catch { /* ignore */ }
    pendingGoogleOAuth.server = null;
  }
}

function base64UrlEncode(buf) {
  return Buffer.from(buf).toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function getAuthSummary() {
  const sess = accountsStore.session;
  const record = sess && sess.email ? accountsStore.accounts[sess.email] : null;
  const gCfg = getGoogleOAuthConfig();
  const fbCfg = getFirebaseWebConfig();
  const hasFirebase = Boolean(fbCfg.apiKey && fbCfg.authDomain && fbCfg.projectId);
  return {
    loggedIn: Boolean(record),
    provider: record ? (record.provider || "email") : "",
    email: record ? sess.email : "",
    displayName: record ? (record.displayName || sess.displayName || "") : "",
    picture: record && isSafeGoogleAvatar(record.picture) ? record.picture : "",
    accountCount: Object.keys(accountsStore.accounts).length,
    googleConfigured: gCfg.configured || hasFirebase,
    googleMode: gCfg.configured ? "custom_oauth" : "firebase",
    firebaseProjectId: fbCfg.projectId,
    googleClientId: gCfg.clientId,
    googleHasSecret: gCfg.hasClientSecret,
    googleStatus: googleAuthState.status,
    googleError: googleAuthState.error
  };
}

function renderFirebaseGooglePageHtml(stateToken) {
  const fbCfg = getFirebaseWebConfig();
  const safeCfgJson = JSON.stringify(fbCfg).replace(/</g, "\\u003c");
  const safeStateJson = JSON.stringify(String(stateToken || "")).replace(/</g, "\\u003c");
  return `<!doctype html>
<html lang="th">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>เข้าสู่ระบบด้วย Google — AetherDeckAi</title>
  <style>
    body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#080b10;color:#f1f5f9;font-family:"Segoe UI",system-ui,sans-serif;padding:24px;box-sizing:border-box}
    .card{width:100%;max-width:420px;padding:30px 26px;border-radius:18px;background:#111521;border:1px solid rgba(255,255,255,.12);text-align:center;box-shadow:0 24px 60px rgba(0,0,0,.45)}
    h1{font-size:21px;margin:0 0 8px}
    p{font-size:13.5px;color:rgba(226,232,240,.78);line-height:1.55;margin:0 0 20px}
    .gbtn{width:100%;display:flex;align-items:center;justify-content:center;gap:10px;padding:12px 16px;border-radius:12px;border:none;background:#fff;color:#111827;font-size:15px;font-weight:600;cursor:pointer;transition:transform .08s,opacity .15s}
    .gbtn:hover{opacity:.94}
    .gbtn:active{transform:scale(.99)}
    .gbtn:disabled{opacity:.55;cursor:not-allowed}
    .status{margin-top:16px;font-size:13px;line-height:1.5;padding:10px 12px;border-radius:10px;display:none}
    .status.ok{display:block;background:rgba(16,185,129,.14);border:1px solid rgba(52,211,153,.35);color:#6ee7b7}
    .status.err{display:block;background:rgba(239,68,68,.14);border:1px solid rgba(248,113,113,.35);color:#fca5a5}
    .status.info{display:block;background:rgba(139,92,246,.14);border:1px solid rgba(167,139,250,.35);color:#ddd6fe}
    .help{margin-top:12px;display:none;text-align:left;padding:12px;border-radius:12px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.1);font-size:12.5px;line-height:1.55;color:rgba(226,232,240,.88)}
    .help.show{display:block}
    .help code{background:rgba(139,92,246,.25);padding:2px 6px;border-radius:6px;color:#e9d5ff;font-weight:600}
    .help a{display:inline-block;margin-top:10px;padding:8px 12px;border-radius:9px;background:#7c3aed;color:#fff;text-decoration:none;font-weight:600;font-size:12.5px}
    .foot{margin-top:18px;font-size:11.5px;color:rgba(148,163,184,.72)}
  </style>
  <script src="https://www.gstatic.com/firebasejs/10.14.1/firebase-app-compat.js"></script>
  <script src="https://www.gstatic.com/firebasejs/10.14.1/firebase-auth-compat.js"></script>
</head>
<body>
  <div class="card">
    <h1>บัญชี AetherDeckAi</h1>
    <p>เข้าสู่ระบบด้วยบัญชี Google เดียวกับแอปมือถือ<br/>ไม่ต้องตั้งค่า OAuth Client ID หรือ Secret</p>
    <button class="gbtn" id="googleBtn" type="button">
      <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
        <path fill="#4285F4" d="M23.52 12.27c0-.85-.08-1.68-.22-2.48H12v4.69h6.46a5.52 5.52 0 0 1-2.4 3.62v3h3.88c2.27-2.09 3.58-5.17 3.58-8.83z"/>
        <path fill="#34A853" d="M12 24c3.24 0 5.95-1.07 7.94-2.9l-3.88-3c-1.08.72-2.45 1.15-4.06 1.15-3.12 0-5.77-2.11-6.72-4.95H1.27v3.1A12 12 0 0 0 12 24z"/>
        <path fill="#FBBC05" d="M5.28 14.3a7.18 7.18 0 0 1 0-4.6V6.6H1.27a12 12 0 0 0 0 10.8l4.01-3.1z"/>
        <path fill="#EA4335" d="M12 4.75c1.76 0 3.34.6 4.58 1.79l3.44-3.44C17.95 1.19 15.24 0 12 0A12 12 0 0 0 1.27 6.6l4.01 3.1c.95-2.84 3.6-4.95 6.72-4.95z"/>
      </svg>
      <span>เลือกบัญชี Google</span>
    </button>
    <div id="statusBox" class="status"></div>
    <div id="domainHelpBox" class="help">
      <div><strong>วิธีแก้ครั้งเดียว (ใช้ได้ตลอด):</strong></div>
      <div>1. กดปุ่มด้านล่างเพื่อเปิดหน้า Firebase Authentication Settings</div>
      <div>2. เลื่อนลงไปที่ <strong>Authorized domains</strong> แล้วกด <strong>Add domain</strong></div>
      <div>3. พิมพ์ <code>localhost</code> แล้วกด <strong>Add</strong> จากนั้นกลับมาคลิกปุ่มเลือกบัญชี Google ด้านบนอีกครั้ง</div>
      <a href="https://console.firebase.google.com/project/${escapeHtml(encodeURIComponent(fbCfg.projectId))}/authentication/settings" target="_blank" rel="noopener noreferrer">เปิด Firebase Console เพิ่ม localhost</a>
    </div>
    <div class="foot">Firebase Auth · ${escapeHtml(fbCfg.projectId)}</div>
  </div>
  <script>
    (function(){
      var fbConfig = ${safeCfgJson};
      var stateToken = ${safeStateJson};
      var btn = document.getElementById("googleBtn");
      var statusBox = document.getElementById("statusBox");
      var helpBox = document.getElementById("domainHelpBox");
      function show(cls, msg){ statusBox.className = "status " + cls; statusBox.textContent = msg; }
      function mapErr(err){
        var code = (err && err.code) || "";
        if (code === "auth/popup-blocked") return "เบราว์เซอร์บล็อกหน้าต่างป๊อปอัป — กดอนุญาตป๊อปอัปแล้วกดปุ่มอีกครั้ง";
        if (code === "auth/popup-closed-by-user") return "คุณปิดหน้าต่างเลือกบัญชีก่อนเสร็จสิ้น";
        if (code === "auth/unauthorized-domain") return "โดเมน localhost ยังไม่ได้รับอนุญาตใน Firebase Authentication";
        if (code === "auth/operation-not-allowed") return "ยังไม่ได้เปิด Google Sign-In ใน Firebase Console";
        return (err && (err.message || err.code)) || "เข้าสู่ระบบไม่สำเร็จ";
      }
      async function reportError(msg){
        try {
          await fetch("/api/auth/firebase-callback", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ state: stateToken, error: String(msg || "Sign-in cancelled") })
          });
        } catch (_e) {}
      }
      if (!window.firebase) {
        show("err", "โหลด Firebase Auth SDK ไม่สำเร็จ — กรุณาตรวจสอบอินเทอร์เน็ต");
        btn.disabled = true;
        return;
      }
      firebase.initializeApp(fbConfig);
      var provider = new firebase.auth.GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      btn.addEventListener("click", async function(){
        btn.disabled = true;
        helpBox.classList.remove("show");
        show("info", "กำลังเปิดหน้าเลือกบัญชี Google...");
        try {
          var result = await firebase.auth().signInWithPopup(provider);
          var idToken = await result.user.getIdToken(true);
          var refreshToken = result.user.refreshToken || "";
          var resp = await fetch("/api/auth/firebase-callback", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ state: stateToken, idToken: idToken, refreshToken: refreshToken })
          });
          var data = await resp.json().catch(function(){ return {}; });
          if (!resp.ok || !data.ok) {
            throw new Error(data.error || ("HTTP " + resp.status));
          }
          show("ok", "เข้าสู่ระบบสำเร็จ (" + (data.email || "") + ") — ปิดแท็บนี้แล้วกลับไปที่โปรแกรม AetherDeckAi ได้เลย");
        } catch (err) {
          var msg = mapErr(err);
          show("err", msg);
          if (err && err.code === "auth/unauthorized-domain") {
            helpBox.classList.add("show");
          }
          btn.disabled = false;
          if (!err || (err.code !== "auth/popup-blocked" && err.code !== "auth/unauthorized-domain")) {
            await reportError(msg);
          }
        }
      });
    })();
  </script>
</body>
</html>`;
}

async function verifyFirebaseIdToken(idToken) {
  const fbCfg = getFirebaseWebConfig();
  const resp = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(fbCfg.apiKey)}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ idToken: String(idToken || "") })
  });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !Array.isArray(data.users) || !data.users[0]) {
    const errMsg = String(data?.error?.message || `Firebase verify HTTP ${resp.status}`);
    throw new Error(`ตรวจสอบโทเคน Google ไม่สำเร็จ: ${errMsg}`);
  }
  const u = data.users[0];
  const email = normalizeEmail(u.email);
  if (!isValidEmail(email)) throw new Error("ไม่พบอีเมลที่ยืนยันแล้วจากบัญชี Google");
  return {
    uid: String(u.localId || ""),
    email,
    displayName: String(u.displayName || email.split("@")[0] || "User").trim().slice(0, 40),
    picture: isSafeGoogleAvatar(u.photoUrl) ? String(u.photoUrl) : ""
  };
}

// --- Firestore REST Cloud Sync & Account-Based PC Presence ---
const cloudSyncState = {
  lastSyncAt: 0,
  syncing: false,
  error: "",
  devicePublishedAt: 0
};
let cloudTimersStarted = false;

function sanitizeDocId(raw, prefix = "id") {
  const cleaned = String(raw || "").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120);
  return cleaned || `${prefix}_${crypto.randomBytes(6).toString("hex")}`;
}

export function encodeFsValue(val) {
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    if (!Number.isFinite(val)) return { integerValue: "0" };
    if (Number.isInteger(val)) return { integerValue: String(val) };
    return { doubleValue: val };
  }
  if (typeof val === "string") return { stringValue: val };
  if (Array.isArray(val)) return { arrayValue: { values: val.map((item) => encodeFsValue(item)) } };
  if (val instanceof Date) return { timestampValue: val.toISOString() };
  if (typeof val === "object") {
    const fields = {};
    for (const [k, v] of Object.entries(val)) {
      if (v !== undefined) fields[k] = encodeFsValue(v);
    }
    return { mapValue: { fields } };
  }
  return { stringValue: String(val) };
}

export function decodeFsValue(v) {
  if (!v || typeof v !== "object") return null;
  if ("nullValue" in v) return null;
  if ("booleanValue" in v) return Boolean(v.booleanValue);
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return Number(v.doubleValue);
  if ("stringValue" in v) return String(v.stringValue);
  if ("timestampValue" in v) return String(v.timestampValue);
  if ("arrayValue" in v) {
    return Array.isArray(v.arrayValue?.values) ? v.arrayValue.values.map(decodeFsValue) : [];
  }
  if ("mapValue" in v) {
    const out = {};
    const fields = v.mapValue?.fields || {};
    for (const [k, fv] of Object.entries(fields)) out[k] = decodeFsValue(fv);
    return out;
  }
  return null;
}

function getActiveFirebaseSession() {
  const sess = accountsStore.session;
  if (!sess || !sess.email) return null;
  const rec = accountsStore.accounts[sess.email];
  if (!rec) return null;
  const uid = String(rec.firebaseUid || sess.firebaseUid || config.firebaseUid || "").trim();
  const idToken = String(rec.firebaseIdToken || sess.firebaseIdToken || "").trim();
  const refreshToken = String(rec.firebaseRefreshToken || sess.firebaseRefreshToken || "").trim();
  const expiresAt = Number(rec.firebaseIdTokenExpiresAt || sess.firebaseIdTokenExpiresAt || 0);
  if (!uid || (!idToken && !refreshToken)) return null;
  return { email: sess.email, uid, idToken, refreshToken, expiresAt, record: rec };
}

function getCloudSyncSummary() {
  const fbSess = getActiveFirebaseSession();
  return {
    enabled: Boolean(fbSess),
    uid: fbSess ? fbSess.uid : "",
    email: fbSess ? fbSess.email : "",
    lastSyncAt: cloudSyncState.lastSyncAt || 0,
    devicePublishedAt: cloudSyncState.devicePublishedAt || 0,
    syncing: Boolean(cloudSyncState.syncing),
    error: cloudSyncState.error || ""
  };
}

async function ensureFreshFirebaseIdToken() {
  const fbSess = getActiveFirebaseSession();
  if (!fbSess) return null;
  if (fbSess.idToken && fbSess.expiresAt > Date.now() + 60_000) {
    return { uid: fbSess.uid, email: fbSess.email, idToken: fbSess.idToken };
  }
  if (!fbSess.refreshToken) {
    return fbSess.idToken ? { uid: fbSess.uid, email: fbSess.email, idToken: fbSess.idToken } : null;
  }
  const fbCfg = getFirebaseWebConfig();
  const body = new URLSearchParams({
    grant_type: "refresh_token",
    refresh_token: fbSess.refreshToken
  });
  const resp = await fetch(`https://securetoken.googleapis.com/v1/token?key=${encodeURIComponent(fbCfg.apiKey)}`, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: body.toString()
  });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !data.id_token) {
    throw new Error(`ต่ออายุโทเคนบัญชีไม่สำเร็จ (HTTP ${resp.status})`);
  }
  const expiresInSec = Number(data.expires_in || 3600);
  const newExpiresAt = Date.now() + Math.max(300, expiresInSec - 300) * 1000;
  fbSess.record.firebaseIdToken = String(data.id_token);
  fbSess.record.firebaseIdTokenExpiresAt = newExpiresAt;
  if (data.refresh_token) fbSess.record.firebaseRefreshToken = String(data.refresh_token);
  if (accountsStore.session && accountsStore.session.email === fbSess.email) {
    accountsStore.session.firebaseIdToken = String(data.id_token);
    accountsStore.session.firebaseIdTokenExpiresAt = newExpiresAt;
    if (data.refresh_token) accountsStore.session.firebaseRefreshToken = String(data.refresh_token);
  }
  saveAccountsStore();
  return { uid: fbSess.uid, email: fbSess.email, idToken: String(data.id_token) };
}

function getFirestoreBaseUrl() {
  const fbCfg = getFirebaseWebConfig();
  return `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(fbCfg.projectId)}/databases/${encodeURIComponent(FIRESTORE_DB_ID)}/documents`;
}

async function firestoreRequest(method, docPath, body = null, query = "") {
  const auth = await ensureFreshFirebaseIdToken();
  if (!auth) throw new Error("กรุณาเข้าสู่ระบบด้วย Google เพื่อใช้งาน Cloud Sync");
  const cleanPath = String(docPath || "").replace(/^\/+/, "");
  const url = `${getFirestoreBaseUrl()}/${cleanPath}${query ? `?${query}` : ""}`;
  const headers = { Authorization: `Bearer ${auth.idToken}` };
  const opts = { method, headers };
  if (body !== null && method !== "GET" && method !== "DELETE") {
    headers["Content-Type"] = "application/json";
    opts.body = JSON.stringify(body);
  }
  const resp = await fetch(url, opts);
  if (resp.status === 404 && method === "GET") return null;
  if (resp.status === 404 && method === "DELETE") return { deleted: false };
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok) {
    const msg = data?.error?.message || `Firestore HTTP ${resp.status}`;
    throw new Error(String(msg).slice(0, 220));
  }
  return data;
}

function parseFsDoc(doc) {
  if (!doc || !doc.name) return null;
  const id = doc.name.split("/").pop() || "";
  const out = { _id: id };
  const fields = doc.fields || {};
  for (const [k, v] of Object.entries(fields)) out[k] = decodeFsValue(v);
  return out;
}

function buildDevicePayloadFields(uid, email) {
  const lanUrls = getLanUrls().filter((u) => !u.includes("127.0.0.1") && !u.includes("localhost"));
  const tunnelUrl = String(tunnelState.url || config.remoteUrl || "").trim();
  return {
    userId: encodeFsValue(uid),
    deviceName: encodeFsValue(String(config.deviceName || os.hostname() || "Windows PC").slice(0, 80)),
    platform: encodeFsValue(process.platform === "win32" ? "windows" : process.platform),
    version: encodeFsValue(VERSION),
    accountEmail: encodeFsValue(String(email || "").toLowerCase()),
    lanUrls: encodeFsValue(lanUrls.slice(0, 10)),
    tunnelUrl: encodeFsValue(tunnelUrl.slice(0, 300)),
    pairingToken: encodeFsValue(String(config.pairingToken || "")),
    extensionConnected: encodeFsValue(isExtensionConnected()),
    lastSeenAt: { timestampValue: new Date().toISOString() }
  };
}

async function publishDevicePresence() {
  const fbSess = getActiveFirebaseSession();
  if (!fbSess) return { ok: false, skipped: true };
  try {
    const deviceDocId = sanitizeDocId(config.deviceId, "pc");
    if (config.deviceId !== deviceDocId) {
      config.deviceId = deviceDocId;
      saveConfig();
    }
    const fields = buildDevicePayloadFields(fbSess.uid, fbSess.email);
    await firestoreRequest("PATCH", `users/${fbSess.uid}/devices/${deviceDocId}`, { fields });
    cloudSyncState.devicePublishedAt = Date.now();
    return { ok: true, deviceId: deviceDocId };
  } catch (err) {
    cloudSyncState.error = err?.message || "อัปเดตสถานะเครื่องไม่สำเร็จ";
    return { ok: false, error: cloudSyncState.error };
  }
}

async function removeDevicePresence() {
  const fbSess = getActiveFirebaseSession();
  if (!fbSess) return;
  try {
    const deviceDocId = sanitizeDocId(config.deviceId, "pc");
    await firestoreRequest("DELETE", `users/${fbSess.uid}/devices/${deviceDocId}`);
  } catch { /* best-effort */ }
}

function toIsoStringSafe(ts) {
  if (typeof ts === "string" && ts.includes("T")) {
    const d = new Date(ts);
    if (!Number.isNaN(d.getTime())) return d.toISOString();
  }
  const num = Number(ts || 0);
  if (Number.isFinite(num) && num > 0) return new Date(num).toISOString();
  return new Date().toISOString();
}

function parseIsoMs(val) {
  if (typeof val === "number" && Number.isFinite(val)) return val;
  if (typeof val === "string") {
    const ms = Date.parse(val);
    if (!Number.isNaN(ms)) return ms;
  }
  return Date.now();
}

async function deleteCloudConversation(convId) {
  const fbSess = getActiveFirebaseSession();
  if (!fbSess || !convId) return;
  try {
    const safeConvId = sanitizeDocId(convId, "conv");
    await firestoreRequest("DELETE", `users/${fbSess.uid}/conversations/${safeConvId}`);
  } catch { /* best-effort */ }
}

async function syncConversationsWithCloud() {
  const fbSess = getActiveFirebaseSession();
  if (!fbSess) return { ok: false, error: "กรุณาเข้าสู่ระบบด้วย Google เพื่อซิงก์แชทระหว่างคอมและมือถือ", cloudSync: getCloudSyncSummary() };
  if (cloudSyncState.syncing) return { ok: true, syncing: true, conversations, cloudSync: getCloudSyncSummary() };
  cloudSyncState.syncing = true;
  cloudSyncState.error = "";
  try {
    const uid = fbSess.uid;
    // 1. Pull remote conversation headers
    const remoteListRes = await firestoreRequest("GET", `users/${uid}/conversations`, null, "pageSize=60");
    const remoteDocs = Array.isArray(remoteListRes?.documents) ? remoteListRes.documents.map(parseFsDoc).filter(Boolean) : [];
    const remoteById = new Map(remoteDocs.map((d) => [d._id, d]));

    // Ensure every local conversation has a sanitized Firestore-compatible ID
    const localMap = new Map();
    for (const c of conversations) {
      if (!c || !c.id) continue;
      const sid = sanitizeDocId(c.id, "conv");
      c.id = sid;
      localMap.set(sid, c);
    }

    // 2. Push local conversations & messages that are new or updated
    for (const conv of localMap.values()) {
      const remote = remoteById.get(conv.id);
      const localUpdated = Number(conv.updatedAt || 0);
      const remoteUpdated = remote ? parseIsoMs(remote.updatedAt) : 0;
      const msgs = Array.isArray(conv.messages) ? conv.messages.slice(-80) : [];
      if (!remote || localUpdated >= remoteUpdated || (conv._dirtyCloud === true)) {
        const convFields = {
          userId: encodeFsValue(uid),
          title: encodeFsValue(String(conv.title || "New Conversation").slice(0, 120)),
          mode: encodeFsValue(String(conv.mode || "SINGLE")),
          isPinned: encodeFsValue(Boolean(conv.isPinned)),
          isArchived: encodeFsValue(Boolean(conv.isArchived)),
          createdAt: { timestampValue: toIsoStringSafe(conv.createdAt || conv.updatedAt) },
          updatedAt: { timestampValue: toIsoStringSafe(conv.updatedAt) }
        };
        await firestoreRequest("PATCH", `users/${uid}/conversations/${conv.id}`, { fields: convFields });

        for (let i = 0; i < msgs.length; i++) {
          const m = msgs[i];
          if (!m || m.isError || m.pending) continue;
          const mId = sanitizeDocId(m.id || `${conv.id}_m_${i}`, "msg");
          m.id = mId;
          if (m._syncedCloud === true && remote) continue;
          const msgFields = {
            userId: encodeFsValue(uid),
            conversationId: encodeFsValue(conv.id),
            role: encodeFsValue(m.role === "assistant" ? "ASSISTANT" : (m.role === "system" ? "SYSTEM" : "USER")),
            content: encodeFsValue(String(m.content || "").slice(0, 20000)),
            createdAt: { timestampValue: toIsoStringSafe(m.createdAt || localUpdated + i) }
          };
          if (typeof m.workedSeconds === "number" && Number.isFinite(m.workedSeconds) && m.workedSeconds >= 0) {
            msgFields.workedSeconds = { integerValue: String(Math.min(86400, Math.round(m.workedSeconds))) };
          }
          if (typeof m.statusSummary === "string" && m.statusSummary.trim()) {
            msgFields.statusSummary = encodeFsValue(m.statusSummary.trim().slice(0, 300));
          }
          await firestoreRequest("PATCH", `users/${uid}/conversations/${conv.id}/messages/${mId}`, { fields: msgFields });
          m._syncedCloud = true;
        }
        delete conv._dirtyCloud;
      }
    }

    // 3. Pull remote conversations & messages that are newer or missing locally
    for (const remote of remoteDocs) {
      const convId = sanitizeDocId(remote._id, "conv");
      const local = localMap.get(convId);
      const remoteUpdated = parseIsoMs(remote.updatedAt);
      const localUpdated = local ? Number(local.updatedAt || 0) : 0;
      if (local && localUpdated > remoteUpdated) continue;

      const remoteMsgRes = await firestoreRequest("GET", `users/${uid}/conversations/${convId}/messages`, null, "pageSize=120");
      const remoteMsgs = (Array.isArray(remoteMsgRes?.documents) ? remoteMsgRes.documents.map(parseFsDoc).filter(Boolean) : [])
        .map((rm) => {
          const roleRaw = String(rm.role || "USER").toUpperCase();
          const role = roleRaw === "ASSISTANT" ? "assistant" : (roleRaw === "SYSTEM" ? "system" : "user");
          const msgObj = {
            id: sanitizeDocId(rm._id, "msg"),
            role,
            content: String(rm.content || ""),
            createdAt: parseIsoMs(rm.createdAt),
            _syncedCloud: true
          };
          if (typeof rm.workedSeconds === "number" && Number.isFinite(rm.workedSeconds)) {
            msgObj.workedSeconds = Math.round(rm.workedSeconds);
          }
          if (typeof rm.statusSummary === "string" && rm.statusSummary.trim()) {
            msgObj.statusSummary = rm.statusSummary.trim();
          }
          return msgObj;
        })
        .sort((a, b) => a.createdAt - b.createdAt);

      if (!local) {
        if (remoteMsgs.length === 0 && !remote.title) continue;
        const added = {
          id: convId,
          title: String(remote.title || "New Conversation").slice(0, 80),
          mode: String(remote.mode || "SINGLE"),
          messages: remoteMsgs,
          createdAt: parseIsoMs(remote.createdAt),
          updatedAt: remoteUpdated
        };
        localMap.set(convId, added);
      } else {
        const mergedById = new Map();
        for (const lm of (Array.isArray(local.messages) ? local.messages : [])) {
          const id = sanitizeDocId(lm.id, "msg");
          lm.id = id;
          mergedById.set(id, lm);
        }
        for (const rm of remoteMsgs) {
          const existing = mergedById.get(rm.id);
          if (!existing) mergedById.set(rm.id, rm);
          else {
            if (rm.workedSeconds !== undefined && existing.workedSeconds === undefined) existing.workedSeconds = rm.workedSeconds;
            if (rm.statusSummary && !existing.statusSummary) existing.statusSummary = rm.statusSummary;
            existing._syncedCloud = true;
          }
        }
        local.title = String(remote.title || local.title || "New Conversation").slice(0, 80);
        local.updatedAt = Math.max(localUpdated, remoteUpdated);
        local.messages = [...mergedById.values()].sort((a, b) => Number(a.createdAt || 0) - Number(b.createdAt || 0)).slice(-100);
      }
    }

    conversations = [...localMap.values()].sort((a, b) => Number(b.updatedAt || 0) - Number(a.updatedAt || 0)).slice(0, 60);
    saveConversations();
    cloudSyncState.lastSyncAt = Date.now();
    return { ok: true, conversations, cloudSync: getCloudSyncSummary() };
  } catch (err) {
    cloudSyncState.error = err?.message || "ซิงก์แชทกับ Cloud ไม่สำเร็จ";
    return { ok: false, error: cloudSyncState.error, conversations, cloudSync: getCloudSyncSummary() };
  } finally {
    cloudSyncState.syncing = false;
  }
}

function startCloudSyncTimers() {
  if (cloudTimersStarted) return;
  cloudTimersStarted = true;
  if (getActiveFirebaseSession()) {
    publishDevicePresence().catch(() => {});
    syncConversationsWithCloud().catch(() => {});
  }
  const presenceTimer = setInterval(() => {
    if (getActiveFirebaseSession()) publishDevicePresence().catch(() => {});
  }, 30_000);
  if (typeof presenceTimer.unref === "function") presenceTimer.unref();

  const chatSyncTimer = setInterval(() => {
    if (getActiveFirebaseSession()) syncConversationsWithCloud().catch(() => {});
  }, 45_000);
  if (typeof chatSyncTimer.unref === "function") chatSyncTimer.unref();
}

function startFirebaseGoogleFlow({ skipOpenBrowser = false } = {}) {
  const fbCfg = getFirebaseWebConfig();
  if (!fbCfg.apiKey || !fbCfg.authDomain || !fbCfg.projectId) {
    throw new Error("ไม่พบค่า Firebase Auth ในโปรแกรม");
  }
  closePendingGoogleOAuth();
  const stateToken = crypto.randomBytes(24).toString("hex");
  pendingFirebaseAuth = {
    state: stateToken,
    expiresAt: Date.now() + 300_000,
    timer: setTimeout(() => {
      if (googleAuthState.status === "pending") {
        googleAuthState = { status: "error", error: "หมดเวลารอการเข้าสู่ระบบจากเบราว์เซอร์ (5 นาที)", startedAt: Date.now() };
      }
      closePendingFirebaseAuth();
    }, 300_000)
  };
  googleAuthState = { status: "pending", error: "", startedAt: Date.now() };
  const authPageUrl = `http://localhost:${PORT}/auth/google?state=${encodeURIComponent(stateToken)}`;
  if (!skipOpenBrowser) {
    try { openUrlNative(authPageUrl); } catch { /* ignore */ }
  }
  logAction("auth_google_start", "Opened Firebase Google Sign-In in system browser");
  return { ok: true, pending: true, mode: "firebase", authPageUrl, auth: getAuthSummary() };
}

function renderOAuthCallbackHtml(ok, title, message) {
  const accent = ok ? "#34d399" : "#f87171";
  return `<!doctype html><html lang="th"><head><meta charset="utf-8"><title>${escapeHtml(title)}</title>
<style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#090b10;color:#f1f5f9;font-family:"Segoe UI",system-ui,sans-serif}
.card{max-width:420px;padding:28px;border-radius:16px;background:#141724;border:1px solid rgba(255,255,255,.12);text-align:center}
h1{font-size:20px;margin:0 0 8px;color:${accent}}p{font-size:14px;color:rgba(226,232,240,.82);line-height:1.5;margin:0}</style></head>
<body><div class="card"><h1>${escapeHtml(title)}</h1><p>${escapeHtml(message)}</p></div></body></html>`;
}

function startGoogleOAuthFlow({ skipOpenBrowser = false } = {}) {
  const gCfg = getGoogleOAuthConfig();
  if (!gCfg.configured) {
    throw new Error("กรุณาใส่ Google Desktop OAuth Client ID (...apps.googleusercontent.com) ก่อนเข้าสู่ระบบด้วย Google");
  }
  closePendingGoogleOAuth();

  const codeVerifier = base64UrlEncode(crypto.randomBytes(32));
  const codeChallenge = base64UrlEncode(crypto.createHash("sha256").update(codeVerifier).digest());
  const expectedState = crypto.randomBytes(24).toString("hex");
  googleAuthState = { status: "pending", error: "", startedAt: Date.now() };

  return new Promise((resolve, reject) => {
    const server = http.createServer(async (req, res) => {
      try {
        const reqUrl = new URL(req.url || "/", "http://127.0.0.1");
        if (reqUrl.pathname !== "/oauth/callback") {
          res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
          res.end("Not found");
          return;
        }
        const oauthErr = reqUrl.searchParams.get("error");
        if (oauthErr) {
          const msg = oauthErr === "access_denied" ? "คุณยกเลิกการเข้าสู่ระบบด้วย Google" : `Google OAuth error: ${oauthErr}`;
          googleAuthState = { status: "error", error: msg, startedAt: Date.now() };
          res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "เข้าสู่ระบบไม่สำเร็จ", msg));
          closePendingGoogleOAuth();
          return;
        }
        const stateParam = String(reqUrl.searchParams.get("state") || "");
        const a = Buffer.from(stateParam);
        const b = Buffer.from(expectedState);
        if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
          const msg = "ตรวจสอบความปลอดภัย (state) ไม่ผ่าน กรุณาลองใหม่อีกครั้ง";
          googleAuthState = { status: "error", error: msg, startedAt: Date.now() };
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "เข้าสู่ระบบไม่สำเร็จ", msg));
          closePendingGoogleOAuth();
          return;
        }
        const code = String(reqUrl.searchParams.get("code") || "");
        if (!code) {
          const msg = "ไม่ได้รับรหัสยืนยันจาก Google";
          googleAuthState = { status: "error", error: msg, startedAt: Date.now() };
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "เข้าสู่ระบบไม่สำเร็จ", msg));
          closePendingGoogleOAuth();
          return;
        }

        const addr = server.address();
        const redirectUri = `http://127.0.0.1:${addr.port}/oauth/callback`;
        const tokenParams = new URLSearchParams({
          client_id: gCfg.clientId,
          code,
          code_verifier: codeVerifier,
          grant_type: "authorization_code",
          redirect_uri: redirectUri
        });
        if (gCfg.clientSecret) tokenParams.set("client_secret", gCfg.clientSecret);

        const tokenResp = await fetch("https://oauth2.googleapis.com/token", {
          method: "POST",
          headers: { "Content-Type": "application/x-www-form-urlencoded" },
          body: tokenParams.toString()
        });
        const tokenData = await tokenResp.json().catch(() => ({}));
        if (!tokenResp.ok || !tokenData.access_token) {
          const msg = String(tokenData.error_description || tokenData.error || `Token HTTP ${tokenResp.status}`);
          googleAuthState = { status: "error", error: msg, startedAt: Date.now() };
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "แลกโทเคนไม่สำเร็จ", msg));
          closePendingGoogleOAuth();
          return;
        }

        const profileResp = await fetch("https://openidconnect.googleapis.com/v1/userinfo", {
          headers: { Authorization: `Bearer ${tokenData.access_token}` }
        });
        const profile = await profileResp.json().catch(() => ({}));
        const email = normalizeEmail(profile.email);
        if (!profileResp.ok || !isValidEmail(email)) {
          const msg = "อ่านข้อมูลบัญชี Google ไม่สำเร็จ";
          googleAuthState = { status: "error", error: msg, startedAt: Date.now() };
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "เข้าสู่ระบบไม่สำเร็จ", msg));
          closePendingGoogleOAuth();
          return;
        }

        const displayName = String(profile.name || email.split("@")[0] || "User").trim().slice(0, 40);
        const picture = isSafeGoogleAvatar(profile.picture) ? String(profile.picture) : "";
        const prev = accountsStore.accounts[email] || {};
        accountsStore.accounts[email] = {
          ...prev,
          email,
          displayName,
          provider: "google",
          googleSub: String(profile.sub || ""),
          picture,
          createdAt: prev.createdAt || Date.now()
        };
        accountsStore.session = { email, displayName, provider: "google", loggedInAt: Date.now() };
        saveAccountsStore();
        config.accountEmail = email;
        config.displayName = displayName;
        saveConfig();
        googleAuthState = { status: "success", error: "", startedAt: Date.now() };
        logAction("auth_google", `Signed in via Google: ${email}`);

        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end(
          renderOAuthCallbackHtml(
            true,
            "เข้าสู่ระบบด้วย Google สำเร็จ!",
            `ยินดีต้อนรับ ${displayName} (${email}) — ปิดแท็บนี้แล้วกลับไปที่โปรแกรม AetherDeckAi ได้เลย`
          )
        );
        closePendingGoogleOAuth();
      } catch (err) {
        const msg = err?.message || "Google Sign-In failed";
        googleAuthState = { status: "error", error: msg, startedAt: Date.now() };
        try {
          res.writeHead(500, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "เกิดข้อผิดพลาด", msg));
        } catch { /* ignore */ }
        closePendingGoogleOAuth();
      }
    });

    server.on("error", (err) => {
      googleAuthState = { status: "error", error: err?.message || "Loopback server error", startedAt: Date.now() };
      closePendingGoogleOAuth();
      reject(err);
    });

    server.listen(0, "127.0.0.1", () => {
      const addr = server.address();
      const redirectUri = `http://127.0.0.1:${addr.port}/oauth/callback`;
      const authParams = new URLSearchParams({
        client_id: gCfg.clientId,
        redirect_uri: redirectUri,
        response_type: "code",
        scope: "openid email profile",
        code_challenge: codeChallenge,
        code_challenge_method: "S256",
        state: expectedState,
        prompt: "select_account"
      });
      const authUrl = `https://accounts.google.com/o/oauth2/v2/auth?${authParams.toString()}`;
      pendingGoogleOAuth.server = server;
      pendingGoogleOAuth.timer = setTimeout(() => {
        if (googleAuthState.status === "pending") {
          googleAuthState = { status: "error", error: "หมดเวลารอการเข้าสู่ระบบจากเบราว์เซอร์ (3 นาที)", startedAt: Date.now() };
        }
        closePendingGoogleOAuth();
      }, 180_000);

      if (!skipOpenBrowser) {
        try { openUrlNative(authUrl); } catch { /* ignore */ }
      }
      logAction("auth_google_start", `Opened Google Sign-In loopback on port ${addr.port}`);
      resolve({ ok: true, pending: true, redirectUri, auth: getAuthSummary() });
    });
  });
}

function normalizeEmail(raw) {
  return String(raw || "").trim().toLowerCase();
}

function isValidEmail(email) {
  return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email);
}

const MAX_MODELS = 1000;

let lastMobileVersion = "";
let lastMobileSeenAt = 0;

let tunnelProc = null;
const tunnelState = { status: "stopped", url: "", error: "", startedAt: 0 };

function getTunnelSummary() {
  return {
    status: tunnelState.status,
    url: tunnelState.url || "",
    savedUrl: config.remoteUrl || "",
    effectiveUrl: tunnelState.url || config.remoteUrl || "",
    error: tunnelState.error || "",
    startedAt: tunnelState.startedAt || 0
  };
}

export function stopRemoteTunnel() {
  if (tunnelProc) {
    try { tunnelProc.kill(); } catch { /* ignore */ }
    tunnelProc = null;
  }
  tunnelState.status = "stopped";
  tunnelState.url = "";
  tunnelState.error = "";
  tunnelState.startedAt = 0;
  publishDevicePresence().catch(() => {});
  return getTunnelSummary();
}

function startRemoteTunnel() {
  if (tunnelProc) {
    return Promise.resolve({ ok: true, ...getTunnelSummary() });
  }
  return new Promise((resolve) => {
    let settled = false;
    tunnelState.status = "starting";
    tunnelState.url = "";
    tunnelState.error = "";
    tunnelState.startedAt = Date.now();
    const finish = (ok, extra = {}) => {
      if (settled) return;
      settled = true;
      resolve({ ok, ...getTunnelSummary(), ...extra });
    };
    const timer = setTimeout(() => {
      if (tunnelState.url) finish(true);
      else finish(true, { pending: true });
    }, 15_000);

    try {
      const child = spawn(
        "cloudflared",
        ["tunnel", "--no-autoupdate", "--url", `http://127.0.0.1:${PORT}`],
        { shell: false, stdio: ["ignore", "pipe", "pipe"], windowsHide: true }
      );
      tunnelProc = child;
      const handleChunk = (chunk) => {
        const txt = String(chunk || "");
        const m = txt.match(/https:\/\/[a-z0-9-]+\.trycloudflare\.com/i);
        if (m && m[0] && tunnelState.url !== m[0]) {
          tunnelState.url = m[0];
          tunnelState.status = "running";
          tunnelState.error = "";
          logAction("tunnel", `Remote Tunnel active: ${m[0]}`);
          publishDevicePresence().catch(() => {});
          clearTimeout(timer);
          finish(true);
        }
      };
      child.stdout?.on("data", handleChunk);
      child.stderr?.on("data", handleChunk);
      child.on("error", (err) => {
        clearTimeout(timer);
        tunnelProc = null;
        tunnelState.status = "error";
        tunnelState.error = err && err.code === "ENOENT"
          ? "ไม่พบ cloudflared ในเครื่อง — ติดตั้ง Cloudflare Tunnel (cloudflared) หรือวาง Remote HTTPS URL (Tailscale / ngrok) ด้านล่างได้ทันที"
          : (err?.message || "เปิด Remote Tunnel ไม่สำเร็จ");
        finish(false, { error: tunnelState.error });
      });
      child.on("exit", (code) => {
        clearTimeout(timer);
        tunnelProc = null;
        if (tunnelState.status !== "error") {
          tunnelState.status = "stopped";
          if (code && code !== 0 && !tunnelState.url) {
            tunnelState.error = `cloudflared exited with code ${code}`;
          }
        }
        tunnelState.url = "";
        finish(false, { error: tunnelState.error || "Tunnel closed" });
      });
    } catch (err) {
      clearTimeout(timer);
      tunnelProc = null;
      tunnelState.status = "error";
      tunnelState.error = err?.message || "เปิด Remote Tunnel ไม่สำเร็จ";
      finish(false, { error: tunnelState.error });
    }
  });
}

process.on("exit", () => { try { tunnelProc?.kill(); } catch { /* ignore */ } });
process.on("SIGINT", () => { stopRemoteTunnel(); process.exit(0); });
process.on("SIGTERM", () => { stopRemoteTunnel(); process.exit(0); });

const PROVIDER_DEFAULTS = {
  ollama: { baseUrl: "http://127.0.0.1:11434", model: "qwen2.5-coder:7b" },
  openrouter: { baseUrl: "https://openrouter.ai/api", model: "meta-llama/llama-3.3-70b-instruct:free" },
  opencode: { baseUrl: "https://opencode.ai/zen/v1", model: "big-pickle" },
  gemini: { baseUrl: "https://generativelanguage.googleapis.com", model: "gemini-2.5-flash" },
  antigravity: { baseUrl: "https://generativelanguage.googleapis.com", model: "gemini-2.5-flash" },
  openai: { baseUrl: "https://api.openai.com", model: "gpt-4o-mini" },
  groq: { baseUrl: "https://api.groq.com/openai", model: "llama-3.3-70b-versatile" },
  deepseek: { baseUrl: "https://api.deepseek.com", model: "deepseek-chat" },
  qwen: { baseUrl: "https://dashscope-intl.aliyuncs.com/compatible-mode", model: "qwen-plus" },
  kimi: { baseUrl: "https://api.moonshot.cn", model: "moonshot-v1-8k" },
  grok: { baseUrl: "https://api.x.ai", model: "grok-2-latest" },
  anthropic: { baseUrl: "https://api.anthropic.com", model: "claude-3-5-sonnet-latest" },
  custom: { baseUrl: "", model: "" }
};

function normalizeProviderType(raw) {
  const p = String(raw || "").trim().toLowerCase();
  if (p.includes("opencode")) return "opencode";
  if (p.includes("antigravity")) return "antigravity";
  if (p.includes("gemini") || p.includes("google")) return "gemini";
  if (p.includes("openrouter")) return "openrouter";
  if (p.includes("groq")) return "groq";
  if (p.includes("deepseek")) return "deepseek";
  if (p.includes("qwen") || p.includes("dashscope")) return "qwen";
  if (p.includes("kimi") || p.includes("moonshot")) return "kimi";
  if (p.includes("grok") || p === "xai") return "grok";
  if (p.includes("anthropic") || p.includes("claude")) return "anthropic";
  if (p.includes("ollama")) return "ollama";
  if (p.includes("openai")) return "openai";
  return p || "custom";
}

function defaultBaseUrlForProvider(provider) {
  const key = normalizeProviderType(provider);
  return (PROVIDER_DEFAULTS[key] && PROVIDER_DEFAULTS[key].baseUrl) || "https://api.openai.com";
}

function isZeroPriceObj(obj, keys) {
  if (!obj || typeof obj !== "object") return false;
  let found = false;
  for (const k of keys) {
    if (!(k in obj)) continue;
    const n = Number(obj[k]);
    if (!Number.isFinite(n)) return false;
    found = true;
    if (n !== 0) return false;
  }
  return found;
}

function isFreeModelEntry(id, provider, pricing, meta = null) {
  const low = String(id || "").toLowerCase();
  if (meta && (meta.free === true || meta.is_free === true || meta.isFree === true || String(meta.tier || "").toLowerCase() === "free")) return true;
  if (provider === "ollama") return true;
  if (low.includes(":free") || low.includes("(free)") || low.endsWith("-free") || low.endsWith("_free") || low.includes("/free") ||
      low === "big-pickle" || low === "grok-code") return true;
  if (isZeroPriceObj(pricing, ["prompt", "completion"]) ||
      isZeroPriceObj(pricing, ["input", "output"]) ||
      isZeroPriceObj(meta?.cost, ["input", "output"])) return true;
  if ((provider === "gemini" || provider === "antigravity") && (low.includes("flash") || low.includes("gemma"))) return true;
  if (provider === "groq" && (low.includes("llama") || low.includes("gemma") || low.includes("qwen") || low.includes("mixtral") || low.includes("deepseek"))) return true;
  if (provider === "opencode" && OPENCODE_FREE_MODEL_IDS.has(low)) return true;
  return false;
}

function getCatalogProvidersSnapshot() {
  return PROVIDER_CATALOG_LIST.map((p) => ({
    id: p.id,
    name: p.name,
    providerType: p.providerType,
    baseUrl: p.baseUrl,
    defaultModel: p.defaultModel,
    models: p.models,
    modelDetails: p.models.map((id) => ({ id, isFree: isFreeModelEntry(id, p.providerType, null) }))
  }));
}

function sanitizeSyncedProvider(p) {
  const providerType = normalizeProviderType(p.providerType || p.provider || p.name);
  const models = Array.isArray(p.models)
    ? [...new Set(p.models.map((m) => String(m || "").trim()).filter(Boolean))].slice(0, MAX_MODELS)
    : [];
  const hasKey = Boolean(p.apiKey && String(p.apiKey).trim().length > 0);
  return {
    id: String(p.id || providerType),
    name: String(p.name || providerType),
    providerType,
    baseUrl: String(p.baseUrl || defaultBaseUrlForProvider(providerType)).trim().replace(/\/+$/, ""),
    defaultModel: String(p.defaultModel || models[0] || "").trim(),
    models,
    modelDetails: models.map((id) => ({ id, isFree: isFreeModelEntry(id, providerType, null) })),
    hasApiKey: hasKey
  };
}

function getSyncedModelCount() {
  return (config.syncedProviders || []).reduce((acc, p) => acc + (Array.isArray(p.models) ? p.models.length : 0), 0);
}

function getAiSummary() {
  const ai = config.ai || {};
  const key = String(ai.apiKey || "");
  return {
    provider: normalizeProviderType(ai.provider || "ollama"),
    baseUrl: ai.baseUrl || defaultBaseUrlForProvider(ai.provider || "ollama"),
    model: ai.model || "qwen2.5-coder:7b",
    hasApiKey: key.length > 0,
    apiKeyPreview: key.length > 6 ? `${key.slice(0, 3)}...${key.slice(-4)}` : (key ? "***" : "")
  };
}

function loadConversations() {
  try {
    if (fs.existsSync(CONV_PATH)) {
      const list = JSON.parse(fs.readFileSync(CONV_PATH, "utf8"));
      if (Array.isArray(list)) return list;
    }
  } catch { /* ignore */ }
  return [];
}

let conversations = loadConversations();
function saveConversations() {
  fs.mkdirSync(CONFIG_DIR, { recursive: true });
  fs.writeFileSync(CONV_PATH, JSON.stringify(conversations.slice(0, 60), null, 2), "utf8");
}

const auditLogs = [];
function logAction(action, detail, ok = true) {
  auditLogs.unshift({ at: new Date().toISOString(), action, detail: String(detail || "").slice(0, 240), ok });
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
      if (iface.family === "IPv4" && !iface.internal) urls.push(`http://${iface.address}:${PORT}`);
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
  if (!allowed) throw new Error("Path is outside allowed workspace folders");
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
    try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch { continue; }
    for (const ent of entries) {
      if (results.length >= maxResults) break;
      if (ent.name.startsWith(".") && ent.name !== ".env.example") continue;
      const full = path.join(dir, ent.name);
      if (ent.isDirectory()) {
        if (!SKIP_DIRS.has(ent.name) && depth < 5) queue.push({ dir: full, depth: depth + 1 });
      } else if (ent.isFile()) {
        if (!q || ent.name.toLowerCase().includes(q) || full.toLowerCase().includes(q)) {
          try {
            const st = fs.statSync(full);
            results.push({ name: ent.name, path: full, sizeBytes: st.size, updatedAt: st.mtime.toISOString() });
          } catch { /* ignore */ }
        }
      }
    }
  }
  return results;
}

function openUrlNative(url) {
  if (!isSafeHttpUrl(url)) throw new Error("Only http:// and https:// URLs are allowed");
  const plat = process.platform;
  if (plat === "win32") spawn("cmd", ["/c", "start", "", url], { detached: true, stdio: "ignore", windowsHide: true }).unref();
  else if (plat === "darwin") spawn("open", [url], { detached: true, stdio: "ignore" }).unref();
  else spawn("xdg-open", [url], { detached: true, stdio: "ignore" }).unref();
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

function sanitizeMcpServer(s) {
  const key = String(s.apiKey || "");
  return {
    id: s.id,
    name: s.name,
    presetType: s.presetType || "custom",
    endpointUrl: s.endpointUrl || "",
    description: s.description || "",
    isEnabled: Boolean(s.isEnabled),
    status: s.status || "disconnected",
    tools: Array.isArray(s.tools) ? s.tools : [],
    hasApiKey: key.length > 0,
    apiKeyPreview: key.length > 6 ? `${key.slice(0, 3)}...${key.slice(-4)}` : (key ? "***" : ""),
    lastTestedAt: s.lastTestedAt || 0
  };
}

async function testMcpServer(server) {
  if (!isSafeHttpUrl(server.endpointUrl)) {
    throw new Error("URL ของ MCP ไม่ถูกต้อง (ต้องขึ้นต้นด้วย http:// หรือ https://)");
  }
  const headers = {
    "Content-Type": "application/json",
    Accept: "application/json, text/event-stream",
    ...(server.apiKey ? { Authorization: `Bearer ${server.apiKey}` } : {})
  };
  const rpcBody = JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list", params: {} });
  const resp = await fetch(server.endpointUrl, { method: "POST", headers, body: rpcBody });
  const text = await resp.text().catch(() => "");
  if (resp.status === 401 || resp.status === 403) {
    server.status = "error";
    server.lastTestedAt = Date.now();
    saveConfig();
    return { ok: false, error: `เซิร์ฟเวอร์ต้องการ API Key / Token (HTTP ${resp.status})` };
  }
  if (!resp.ok) {
    server.status = "error";
    server.lastTestedAt = Date.now();
    saveConfig();
    return { ok: false, error: `เชื่อมต่อไม่สำเร็จ (HTTP ${resp.status}): ${text.slice(0, 140)}` };
  }
  let parsed = null;
  try {
    parsed = JSON.parse(text);
  } catch {
    const dataLine = text.split(/\r?\n/).find((l) => l.startsWith("data:"));
    if (dataLine) {
      try { parsed = JSON.parse(dataLine.slice(5).trim()); } catch { /* ignore */ }
    }
  }
  const tools = Array.isArray(parsed?.result?.tools)
    ? parsed.result.tools.map((t) => ({ name: t.name, description: String(t.description || "").slice(0, 160) }))
    : [];
  server.tools = tools;
  server.status = "connected";
  server.lastTestedAt = Date.now();
  saveConfig();
  logAction("mcp_test", `${server.name}: connected (${tools.length} tools)`);
  return { ok: true, server: sanitizeMcpServer(server), toolCount: tools.length };
}

async function callMcpTool(server, toolName, args) {
  const headers = {
    "Content-Type": "application/json",
    Accept: "application/json, text/event-stream",
    ...(server.apiKey ? { Authorization: `Bearer ${server.apiKey}` } : {})
  };
  const resp = await fetch(server.endpointUrl, {
    method: "POST",
    headers,
    body: JSON.stringify({
      jsonrpc: "2.0",
      id: Date.now(),
      method: "tools/call",
      params: { name: toolName, arguments: args || {} }
    })
  });
  const text = await resp.text().catch(() => "");
  if (!resp.ok) throw new Error(`MCP HTTP ${resp.status}: ${text.slice(0, 180)}`);
  try { return JSON.parse(text); } catch { return { raw: text.slice(0, 4000) }; }
}

function parseSkillMarkdown(rawMarkdown, fallbackName = "Imported Skill") {
  const raw = String(rawMarkdown || "").trim();
  if (!raw) throw new Error("เนื้อหา Skill ว่างเปล่า");
  let name = fallbackName;
  let description = "";
  let body = raw;
  const fm = raw.match(/^---\s*\n([\s\S]*?)\n---\s*\n?([\s\S]*)$/);
  if (fm) {
    const front = fm[1];
    body = fm[2].trim() || raw;
    const nm = front.match(/^name:\s*(.+)$/m);
    const ds = front.match(/^description:\s*(.+)$/m);
    if (nm) name = nm[1].trim().replace(/^["']|["']$/g, "");
    if (ds) description = ds[1].trim().replace(/^["']|["']$/g, "");
  } else {
    const h1 = raw.match(/^#\s+(.+)$/m);
    if (h1) name = h1[1].trim().slice(0, 64);
    const firstPara = raw.split(/\n\s*\n/).find((p) => !p.trim().startsWith("#"));
    if (firstPara) description = firstPara.trim().slice(0, 140);
  }
  return { name, description: description || "Custom Markdown Skill", systemInstructions: body.slice(0, 24_000) };
}

function toRawGithubUrl(url) {
  const u = String(url || "").trim();
  const blob = u.match(/^https:\/\/github\.com\/([^/]+)\/([^/]+)\/blob\/(.+)$/i);
  if (blob) return `https://raw.githubusercontent.com/${blob[1]}/${blob[2]}/${blob[3]}`;
  return u;
}

function compareVersions(current, candidate) {
  const parse = (raw) => {
    const clean = String(raw || "").trim().replace(/^[vV]/, "").split("+")[0];
    const [coreStr, ...preParts] = clean.split("-");
    const core = coreStr.split(".").map((t) => parseInt(t.replace(/\D.*$/, ""), 10) || 0);
    const pre = preParts.join("-").split(/[.\-_]/).filter(Boolean);
    return { core, pre };
  };
  const c = parse(current);
  const n = parse(candidate);
  const maxCore = Math.max(c.core.length, n.core.length);
  for (let i = 0; i < maxCore; i++) {
    const diff = (n.core[i] || 0) - (c.core[i] || 0);
    if (diff !== 0) return diff > 0 ? 1 : -1;
  }
  if (c.pre.length === 0 && n.pre.length === 0) return 0;
  if (c.pre.length > 0 && n.pre.length === 0) return 1;
  if (c.pre.length === 0 && n.pre.length > 0) return -1;
  const maxPre = Math.max(c.pre.length, n.pre.length);
  for (let i = 0; i < maxPre; i++) {
    if (c.pre[i] === undefined) return 1;
    if (n.pre[i] === undefined) return -1;
    const cn = /^\d+$/.test(c.pre[i]) ? Number(c.pre[i]) : null;
    const nn = /^\d+$/.test(n.pre[i]) ? Number(n.pre[i]) : null;
    if (cn !== null && nn !== null) {
      if (nn !== cn) return nn > cn ? 1 : -1;
    } else {
      const cmp = n.pre[i].toLowerCase().localeCompare(c.pre[i].toLowerCase());
      if (cmp !== 0) return cmp;
    }
  }
  return 0;
}

export async function checkDesktopUpdates(sourceInput) {
  const trimmed = String(sourceInput || "").trim();
  const candidates = trimmed ? [trimmed] : [DEFAULT_UPDATE_MANIFEST_URL, DEFAULT_GITHUB_REPO];
  let lastError = null;

  for (const candidate of candidates) {
    try {
      const isWebsite = /^https:\/\//i.test(candidate) && !/^https:\/\/(www\.)?github\.com\//i.test(candidate);
      if (isWebsite) {
        const parsed = new URL(candidate);
        const manifestUrl = parsed.pathname.toLowerCase().endsWith(".json")
          ? candidate
          : `${candidate.split("#")[0].split("?")[0].replace(/\/+$/, "")}/updates.json`;
        const resp = await fetch(manifestUrl, { headers: { Accept: "application/json", "Cache-Control": "no-cache" } });
        if (!resp.ok) throw new Error(`ดึง updates.json ไม่สำเร็จ (HTTP ${resp.status})`);
        const data = await resp.json();
        const win = data && data.windows;
        if (!win || !win.version) throw new Error("ไฟล์ updates.json ไม่มีข้อมูล windows.version");
        const latestVersion = String(win.version).replace(/^[vV]/, "").trim();
        const resolveUrl = (u) => {
          if (!u) return "";
          try {
            const out = new URL(String(u), manifestUrl).toString();
            return /^https:\/\//i.test(out) ? out : "";
          } catch { return ""; }
        };
        const isNewer = compareVersions(VERSION, latestVersion) > 0;
        return {
          ok: true,
          status: isNewer ? "available" : "up_to_date",
          currentVersion: VERSION,
          latestVersion,
          notes: String(win.notes || "").slice(0, 1200),
          downloadUrl: resolveUrl(win.downloadUrl),
          pageUrl: resolveUrl(win.pageUrl || "./") || manifestUrl,
          manifestUrl,
          sourceUsed: manifestUrl
        };
      }
      const ghMatch = candidate.replace(/^https?:\/\/github\.com\//i, "").match(/^([A-Za-z0-9_.-]+)\/([A-Za-z0-9_.-]+)/);
      if (!ghMatch) throw new Error("รูปแบบไม่ถูกต้อง กรุณาใส่ https:// URL หรือ GitHub owner/repo");
      const apiUrl = `https://api.github.com/repos/${ghMatch[1]}/${ghMatch[2].replace(/\.git$/i, "")}/releases?per_page=10`;
      const resp = await fetch(apiUrl, { headers: { Accept: "application/vnd.github+json", "User-Agent": `AetherDeckAi-Desktop/${VERSION}` } });
      if (!resp.ok) throw new Error(`ตรวจสอบ GitHub Releases ไม่สำเร็จ (HTTP ${resp.status})`);
      const list = await resp.json();
      let best = null;
      for (const rel of Array.isArray(list) ? list : []) {
        if (rel.draft) continue;
        const tag = String(rel.tag_name || "").replace(/^desktop-/i, "").replace(/^[vV]/, "").trim();
        if (!tag || compareVersions(VERSION, tag) <= 0) continue;
        const exeAsset = (rel.assets || []).find((a) => /\.exe$/i.test(String(a.name || "")));
        const zipAsset = (rel.assets || []).find((a) => /desktop.*\.zip$/i.test(String(a.name || "")));
        const picked = exeAsset || zipAsset;
        if (!best || compareVersions(best.latestVersion, tag) > 0) {
          best = {
            ok: true,
            status: "available",
            currentVersion: VERSION,
            latestVersion: tag,
            notes: String(rel.body || "").slice(0, 1200),
            downloadUrl: picked && isSafeHttpUrl(picked.browser_download_url) ? picked.browser_download_url : "",
            pageUrl: isSafeHttpUrl(rel.html_url) ? rel.html_url : "",
            sourceUsed: candidate
          };
        }
      }
      return best || { ok: true, status: "up_to_date", currentVersion: VERSION, latestVersion: VERSION, notes: "", downloadUrl: "", pageUrl: "", sourceUsed: candidate };
    } catch (err) {
      lastError = err;
    }
  }
  throw lastError || new Error("ตรวจสอบอัปเดตไม่สำเร็จ");
}

function getStatusSnapshot(includeToken = false) {
  const activeMcp = config.mcpServers.filter((m) => m.isEnabled).length;
  const activeSkills = config.skills.filter((s) => s.isEnabled).length;
  return {
    ok: true,
    version: VERSION,
    deviceId: config.deviceId || "",
    deviceName: config.deviceName || os.hostname() || "Windows PC",
    accountEmail: config.accountEmail,
    displayName: config.displayName || "",
    auth: getAuthSummary(),
    cloudSync: getCloudSyncSummary(),
    ai: getAiSummary(),
    syncedProviders: (config.syncedProviders || []).map(sanitizeSyncedProvider),
    catalogProviders: getCatalogProvidersSnapshot(),
    syncedActiveProviderId: config.syncedActiveProviderId || "",
    syncedActiveModelId: config.syncedActiveModelId || "",
    syncedAt: config.syncedAt || 0,
    syncedModelCount: getSyncedModelCount(),
    updateSourceUrl: config.updateSourceUrl || "",
    defaultUpdateManifestUrl: DEFAULT_UPDATE_MANIFEST_URL,
    workspaceRoots: config.workspaceRoots,
    lanUrls: getLanUrls(),
    tunnel: getTunnelSummary(),
    lastMobileVersion,
    lastMobileSeenAt,
    extensionConnected: isExtensionConnected(),
    extensionInfo,
    allowedApps: Object.keys(APP_COMMANDS),
    activeMcpCount: activeMcp,
    activeSkillCount: activeSkills,
    auditLogs,
    ...(includeToken ? { pairingToken: config.pairingToken } : {})
  };
}

export function addWorkspaceRoot(folderPath) {
  const resolved = path.resolve(String(folderPath || "").trim());
  if (!resolved || !fs.existsSync(resolved)) throw new Error("Folder does not exist");
  if (!config.workspaceRoots.includes(resolved)) {
    config.workspaceRoots.unshift(resolved);
    saveConfig();
  }
  logAction("workspace_add", resolved);
  return { ok: true, path: resolved, workspaceRoots: config.workspaceRoots };
}

export function importSkillFromFile(filePath) {
  const content = fs.readFileSync(filePath, "utf8");
  const parsed = parseSkillMarkdown(content, path.basename(filePath, path.extname(filePath)));
  const skill = {
    id: "skill_" + crypto.randomBytes(6).toString("hex"),
    ...parsed,
    category: "Imported",
    isEnabled: true,
    source: path.basename(filePath),
    createdAt: Date.now()
  };
  config.skills.unshift(skill);
  saveConfig();
  logAction("skill_import", `Imported ${skill.name}`);
  return { ok: true, skill };
}

async function runAiChat(body) {
  const ai = config.ai || {};
  const provider = String(ai.provider || "ollama").toLowerCase();
  const baseUrl = String(ai.baseUrl || (provider === "ollama" ? "http://127.0.0.1:11434" : "")).replace(/\/+$/, "");
  const model = String(ai.model || "").trim();
  const apiKey = String(ai.apiKey || "").trim();

  if (!model) throw new Error("กรุณาตั้งค่าชื่อโมเดลในเมนู Settings → AI Provider ก่อนใช้งาน");
  if (provider !== "ollama" && !apiKey) {
    throw new Error(`กรุณาใส่ API Key สำหรับ ${provider} ในเมนู Settings → AI Provider (หรือสลับเป็น Ollama ในเครื่อง)`);
  }

  const enabledSkills = config.skills.filter((s) => s.isEnabled);
  const skillsPrompt = enabledSkills.length > 0
    ? "\n\n# Active Skills\n" + enabledSkills.map((s) => `## ${s.name}\n${String(s.systemInstructions || "").slice(0, 2500)}`).join("\n\n")
    : "";

  const enabledMcp = config.mcpServers.filter((m) => m.isEnabled);
  const mcpPrompt = enabledMcp.length > 0
    ? "\n\n# Enabled MCP Servers\n" + enabledMcp.map((m) => {
        const toolList = (m.tools || []).map((t) => t.name).slice(0, 12).join(", ") || "tools/list not discovered yet";
        return `- id="${m.id}" name="${m.name}" tools=[${toolList}]`;
      }).join("\n") +
      '\n- Call MCP tool: {"tool":"mcp_call","serverId":"ID","name":"TOOL_NAME","arguments":{}}'
    : "";

  const activeFile = body.activeFile && body.activeFile.path
    ? `\nActive open file: ${body.activeFile.path}\n\`\`\`\n${String(body.activeFile.content || "").slice(0, 14_000)}\n\`\`\``
    : "";

  const systemPrompt = [
    "You are AetherDeckAi Desktop Agent — a fast, accurate coding & PC automation assistant running inside the native AetherDeckAi Desktop app.",
    `Approved workspace folders: ${config.workspaceRoots.join(", ")}`,
    `Allowed apps to open: ${Object.keys(APP_COMMANDS).join(", ")}`,
    `Browser extension connected: ${isExtensionConnected() ? "YES" : "NO"}`,
    "When you need to perform a real PC, workspace, browser, or MCP action, output ONLY one JSON block inside <tool_call>...</tool_call> tags:",
    '- Search files: {"tool":"search_files","query":"index"}',
    '- Read file: {"tool":"read_file","path":"FULL_PATH"}',
    '- Write/create file: {"tool":"write_file","path":"FULL_PATH","content":"..."}',
    '- Compress files/folders into ZIP: {"tool":"zip_files","sources":["FULL_PATH_1"],"outputPath":"FULL_ZIP_PATH"}',
    '- Extract ZIP archive safely: {"tool":"unzip_file","zipPath":"FULL_ZIP_PATH","destDir":"FULL_DEST_DIR"}',
    '- Open app: {"tool":"open_app","app":"vscode"}',
    '- Open website: {"tool":"open_url","url":"https://..."}',
    '- Browser control (requires extension): {"tool":"browser_command","action":"read_page|list_tabs|open_tab|click|type|scroll","url":"","selector":"","text":"","direction":"down"}',
    "After receiving a tool result, continue reasoning or give a clear concise Thai final answer.",
    mcpPrompt,
    skillsPrompt,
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
    if (provider === "anthropic") {
      const sys = msgs.find((m) => m.role === "system")?.content || "";
      const anthMsgs = msgs.filter((m) => m.role !== "system");
      const rootUrl = (baseUrl || "https://api.anthropic.com").replace(/\/+$/, "");
      const endpoint = rootUrl.endsWith("/v1") ? `${rootUrl}/messages` : `${rootUrl}/v1/messages`;
      const r = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-api-key": apiKey,
          "anthropic-version": "2023-06-01"
        },
        body: JSON.stringify({ model, max_tokens: 4096, system: sys, messages: anthMsgs })
      });
      if (!r.ok) {
        const t = await r.text().catch(() => "");
        throw new Error(`Anthropic error HTTP ${r.status}: ${t.slice(0, 220)}`);
      }
      const d = await r.json();
      return String(Array.isArray(d?.content) ? d.content.map((c) => c.text || "").join("") : "");
    }
    const rootUrl = (baseUrl || defaultBaseUrlForProvider(provider)).replace(/\/+$/, "");
    const endpoint = rootUrl.endsWith("/chat/completions")
      ? rootUrl
      : (rootUrl.endsWith("/v1") || rootUrl.endsWith("/v1beta/openai")
          ? `${rootUrl}/chat/completions`
          : `${rootUrl}/v1/chat/completions`);
    const headers = { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` };
    if (provider === "openrouter") {
      headers["HTTP-Referer"] = "https://github.com/NonKungCh";
      headers["X-Title"] = "AetherDeckAi Desktop";
    }
    const r = await fetch(endpoint, {
      method: "POST",
      headers,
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
    if (tool === "zip_files") {
      const rawSources = Array.isArray(call.sources) ? call.sources : (call.source ? [call.source] : []);
      const safeSources = rawSources.map((s) => resolveInsideWorkspace(String(s || "")));
      const safeOut = resolveInsideWorkspace(call.outputPath || call.zipPath || "");
      if (!safeOut.toLowerCase().endsWith(".zip")) throw new Error("Output archive must end with .zip");
      return { ok: true, ...createZipArchive(safeSources, safeOut) };
    }
    if (tool === "unzip_file") {
      const safeZip = resolveInsideWorkspace(call.zipPath || call.path || "");
      const safeDest = resolveInsideWorkspace(call.destDir || call.outputDir || path.dirname(safeZip));
      return { ok: true, ...extractZipArchive(safeZip, safeDest) };
    }
    if (tool === "open_app") return { ok: true, app: openAppNative(call.app) };
    if (tool === "open_url") {
      const url = String(call.url || "").trim();
      if (!isSafeHttpUrl(url)) throw new Error("Invalid URL");
      if (isExtensionConnected()) return { ok: true, via: "extension", result: await queueBrowserCommand({ action: "open_tab", url }) };
      openUrlNative(url);
      return { ok: true, via: "native", url };
    }
    if (tool === "browser_command") {
      return {
        ok: true,
        result: await queueBrowserCommand({
          action: String(call.action || "read_page"),
          url: call.url || "",
          selector: call.selector || "",
          text: call.text || "",
          direction: call.direction || "down"
        })
      };
    }
    if (tool === "mcp_call") {
      const srv = config.mcpServers.find((m) => m.id === call.serverId && m.isEnabled);
      if (!srv) throw new Error(`MCP server "${call.serverId}" not found or disabled`);
      return { ok: true, result: await callMcpTool(srv, call.name, call.arguments || {}) };
    }
    throw new Error(`Unknown tool: ${tool}`);
  }

  const startedAt = Date.now();
  const toolSteps = [];
  let reply = "";
  const workingMsgs = [...messages];
  for (let step = 0; step < 5; step++) {
    reply = await callProvider(workingMsgs);
    const match = reply.match(/<tool_call>\s*([\s\S]*?)\s*<\/tool_call>/i);
    if (!match) break;
    let parsed;
    try { parsed = JSON.parse(match[1]); } catch { break; }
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
  const workedSeconds = Math.max(1, Math.round((Date.now() - startedAt) / 1000));
  const statusSummary = toolSteps.length > 0
    ? toolSteps.map((s) => `${s.tool}: ${s.result && s.result.ok !== false ? "สำเร็จ" : "ล้มเหลว"}`).join(" · ").slice(0, 300)
    : "คิดและเรียบเรียงคำตอบ";
  return { ok: true, reply: cleanReply || reply, toolSteps, workedSeconds, statusSummary, provider, model };
}

export async function handleLocalCall(action, payload = {}) {
  switch (action) {
    case "status":
      return getStatusSnapshot(true);
    case "account:save": {
      if (typeof payload.accountEmail === "string") config.accountEmail = payload.accountEmail.trim().toLowerCase();
      if (typeof payload.displayName === "string") config.displayName = payload.displayName.trim().slice(0, 40);
      if (typeof payload.updateSourceUrl === "string") config.updateSourceUrl = payload.updateSourceUrl.trim().slice(0, 300);
      if (Array.isArray(payload.workspaceRoots)) {
        const cleaned = payload.workspaceRoots.map((p) => path.resolve(String(p || "").trim())).filter((p) => p && fs.existsSync(p));
        if (cleaned.length > 0) config.workspaceRoots = [...new Set(cleaned)];
      }
      saveConfig();
      logAction("settings", `Updated profile/workspace`);
      return getStatusSnapshot(true);
    }
    case "updates:check":
      return checkDesktopUpdates(payload.sourceUrl ?? config.updateSourceUrl ?? "");
    case "token:rotate": {
      config.pairingToken = "ad_" + crypto.randomBytes(18).toString("hex");
      saveConfig();
      logAction("token_rotate", "Generated new pairing token");
      return { ok: true, pairingToken: config.pairingToken };
    }
    case "conversations:list":
      return { ok: true, conversations, cloudSync: getCloudSyncSummary() };
    case "conversations:save": {
      const conv = payload.conversation;
      if (!conv || !conv.id) throw new Error("Invalid conversation");
      const safeId = sanitizeDocId(conv.id, "conv");
      const existing = conversations.find((c) => c.id === safeId);
      const entry = {
        id: safeId,
        title: String(conv.title || "New Conversation").slice(0, 80),
        messages: Array.isArray(conv.messages) ? conv.messages.slice(-100) : [],
        createdAt: existing?.createdAt || conv.createdAt || Date.now(),
        updatedAt: Date.now(),
        _dirtyCloud: true
      };
      conversations = conversations.filter((c) => c.id !== entry.id);
      conversations.unshift(entry);
      saveConversations();
      if (getActiveFirebaseSession()) syncConversationsWithCloud().catch(() => {});
      return { ok: true, conversations, cloudSync: getCloudSyncSummary() };
    }
    case "conversations:sync": {
      return syncConversationsWithCloud();
    }
    case "conversations:delete": {
      const targetId = sanitizeDocId(payload.id, "conv");
      conversations = conversations.filter((c) => c.id !== payload.id && c.id !== targetId);
      saveConversations();
      if (getActiveFirebaseSession()) deleteCloudConversation(targetId).catch(() => {});
      return { ok: true, conversations, cloudSync: getCloudSyncSummary() };
    }
    case "auth:status":
      return { ok: true, auth: getAuthSummary() };
    case "auth:googleConfigGet": {
      const gCfg = getGoogleOAuthConfig();
      return { ok: true, clientId: gCfg.clientId, hasClientSecret: gCfg.hasClientSecret, configured: gCfg.configured };
    }
    case "auth:googleConfigSave": {
      const clientId = String(payload.clientId || "").trim();
      if (clientId && !clientId.endsWith(".apps.googleusercontent.com")) {
        throw new Error("Google OAuth Client ID ต้องลงท้ายด้วย .apps.googleusercontent.com");
      }
      const prev = config.googleOAuth || { clientId: "", clientSecret: "" };
      const nextSecret = payload.clearClientSecret
        ? ""
        : (typeof payload.clientSecret === "string" && payload.clientSecret.trim() ? payload.clientSecret.trim() : (prev.clientSecret || ""));
      config.googleOAuth = { clientId, clientSecret: nextSecret };
      saveConfig();
      googleAuthState = { status: "idle", error: "", startedAt: 0 };
      logAction("auth_google_config", clientId ? "Updated Google Desktop OAuth Client ID" : "Cleared Google OAuth Client ID");
      return { ok: true, auth: getAuthSummary(), status: getStatusSnapshot(true) };
    }
    case "auth:googleStart":
      if (getGoogleOAuthConfig().configured && !payload.useFirebase) {
        return startGoogleOAuthFlow({ skipOpenBrowser: Boolean(payload.skipOpenBrowser) });
      }
      return startFirebaseGoogleFlow({ skipOpenBrowser: Boolean(payload.skipOpenBrowser) });
    case "auth:googleCancel":
      closePendingGoogleOAuth();
      googleAuthState = { status: "idle", error: "", startedAt: Date.now() };
      return { ok: true, auth: getAuthSummary(), status: getStatusSnapshot(true) };
    case "auth:register": {
      const email = normalizeEmail(payload.email);
      const password = String(payload.password || "");
      const displayName = String(payload.displayName || "").trim().slice(0, 40) || (email.split("@")[0] || "User");
      if (!isValidEmail(email)) throw new Error("รูปแบบอีเมลไม่ถูกต้อง");
      if (password.length < 6) throw new Error("รหัสผ่านต้องมีอย่างน้อย 6 ตัวอักษร");
      if (accountsStore.accounts[email]) throw new Error("อีเมลนี้ถูกสมัครใช้งานไว้แล้ว กรุณาเข้าสู่ระบบ");
      const salt = crypto.randomBytes(16).toString("hex");
      const hash = hashPassword(password, salt);
      accountsStore.accounts[email] = { email, displayName, provider: "email", salt, hash, createdAt: Date.now() };
      accountsStore.session = { email, displayName, provider: "email", loggedInAt: Date.now() };
      saveAccountsStore();
      config.accountEmail = email;
      config.displayName = displayName;
      saveConfig();
      logAction("auth_register", `Registered ${email}`);
      return { ok: true, auth: getAuthSummary(), status: getStatusSnapshot(true) };
    }
    case "auth:login": {
      const email = normalizeEmail(payload.email);
      const password = String(payload.password || "");
      if (!isValidEmail(email)) throw new Error("กรุณากรอกอีเมลให้ถูกต้อง");
      const record = accountsStore.accounts[email];
      if (!record || !record.salt || !record.hash) {
        if (record && record.provider === "google") {
          throw new Error("บัญชีนี้สมัครด้วย Google — กรุณากดปุ่ม ดำเนินการต่อด้วย Google");
        }
        throw new Error("อีเมลหรือรหัสผ่านไม่ถูกต้อง");
      }
      if (!verifyPassword(password, record.salt, record.hash)) {
        throw new Error("อีเมลหรือรหัสผ่านไม่ถูกต้อง");
      }
      accountsStore.session = { email, displayName: record.displayName || "", provider: record.provider || "email", loggedInAt: Date.now() };
      saveAccountsStore();
      config.accountEmail = email;
      if (record.displayName) config.displayName = record.displayName;
      saveConfig();
      logAction("auth_login", `Signed in ${email}`);
      return { ok: true, auth: getAuthSummary(), status: getStatusSnapshot(true) };
    }
    case "auth:logout": {
      closePendingGoogleOAuth();
      await removeDevicePresence();
      googleAuthState = { status: "idle", error: "", startedAt: 0 };
      const prevEmail = accountsStore.session?.email || "";
      if (prevEmail && accountsStore.accounts[prevEmail]) {
        delete accountsStore.accounts[prevEmail].firebaseIdToken;
        delete accountsStore.accounts[prevEmail].firebaseRefreshToken;
        delete accountsStore.accounts[prevEmail].firebaseIdTokenExpiresAt;
      }
      accountsStore.session = null;
      saveAccountsStore();
      config.accountEmail = "";
      saveConfig();
      logAction("auth_logout", prevEmail ? `Signed out ${prevEmail}` : "Signed out");
      return { ok: true, auth: getAuthSummary(), status: getStatusSnapshot(true) };
    }
    case "mcp:list":
      return { ok: true, servers: config.mcpServers.map(sanitizeMcpServer), presets: MCP_PRESETS, categories: MCP_CATEGORIES };
    case "mcp:save": {
      const name = String(payload.name || "").trim();
      const endpointUrl = String(payload.endpointUrl || "").trim();
      if (!name || !endpointUrl) throw new Error("กรุณากรอกชื่อ MCP และ Endpoint URL");
      if (!isSafeHttpUrl(endpointUrl)) throw new Error("Endpoint URL ต้องขึ้นต้นด้วย http:// หรือ https://");
      const existing = payload.id ? config.mcpServers.find((m) => m.id === payload.id) : null;
      if (existing) {
        existing.name = name;
        existing.endpointUrl = endpointUrl;
        existing.description = String(payload.description || existing.description || "");
        existing.presetType = String(payload.presetType || existing.presetType || "custom");
        if (typeof payload.apiKey === "string" && payload.apiKey.trim()) existing.apiKey = payload.apiKey.trim();
        if (payload.clearApiKey) existing.apiKey = "";
        saveConfig();
        return { ok: true, servers: config.mcpServers.map(sanitizeMcpServer) };
      }
      const created = {
        id: "mcp_" + crypto.randomBytes(6).toString("hex"),
        name,
        presetType: String(payload.presetType || "custom"),
        endpointUrl,
        description: String(payload.description || ""),
        apiKey: String(payload.apiKey || "").trim(),
        isEnabled: payload.isEnabled !== false,
        status: "disconnected",
        tools: [],
        lastTestedAt: 0
      };
      config.mcpServers.unshift(created);
      saveConfig();
      logAction("mcp_add", `${created.name} (${created.presetType})`);
      return { ok: true, server: sanitizeMcpServer(created), servers: config.mcpServers.map(sanitizeMcpServer) };
    }
    case "mcp:toggle": {
      const srv = config.mcpServers.find((m) => m.id === payload.id);
      if (!srv) throw new Error("MCP server not found");
      srv.isEnabled = Boolean(payload.isEnabled);
      saveConfig();
      return { ok: true, servers: config.mcpServers.map(sanitizeMcpServer) };
    }
    case "mcp:delete": {
      config.mcpServers = config.mcpServers.filter((m) => m.id !== payload.id);
      saveConfig();
      return { ok: true, servers: config.mcpServers.map(sanitizeMcpServer) };
    }
    case "mcp:test": {
      const srv = config.mcpServers.find((m) => m.id === payload.id);
      if (!srv) throw new Error("MCP server not found");
      return testMcpServer(srv);
    }
    case "skills:list":
      return { ok: true, skills: config.skills };
    case "skills:save": {
      const raw = payload.markdown || payload.systemInstructions || "";
      const parsed = payload.markdown
        ? parseSkillMarkdown(raw, payload.name || "Custom Skill")
        : {
            name: String(payload.name || "Custom Skill").trim(),
            description: String(payload.description || "Custom Skill").trim(),
            systemInstructions: String(raw).trim()
          };
      if (!parsed.name || !parsed.systemInstructions) throw new Error("กรุณากรอกชื่อและคำสั่ง Skill");
      const skill = {
        id: "skill_" + crypto.randomBytes(6).toString("hex"),
        ...parsed,
        category: String(payload.category || "Custom"),
        isEnabled: payload.isEnabled !== false,
        source: String(payload.source || "manual"),
        createdAt: Date.now()
      };
      config.skills.unshift(skill);
      saveConfig();
      logAction("skill_add", skill.name);
      return { ok: true, skill, skills: config.skills };
    }
    case "skills:importUrl": {
      const rawUrl = toRawGithubUrl(payload.url || "");
      if (!isSafeHttpUrl(rawUrl)) throw new Error("URL ต้องขึ้นต้นด้วย https:// หรือ http://");
      const resp = await fetch(rawUrl);
      if (!resp.ok) throw new Error(`ดาวน์โหลด Skill ไม่สำเร็จ (HTTP ${resp.status})`);
      const md = await resp.text();
      const parsed = parseSkillMarkdown(md, path.basename(new URL(rawUrl).pathname, ".md") || "GitHub Skill");
      const skill = {
        id: "skill_" + crypto.randomBytes(6).toString("hex"),
        ...parsed,
        category: "GitHub",
        isEnabled: true,
        source: rawUrl,
        createdAt: Date.now()
      };
      config.skills.unshift(skill);
      saveConfig();
      logAction("skill_import_url", skill.name);
      return { ok: true, skill, skills: config.skills };
    }
    case "skills:toggle": {
      const sk = config.skills.find((s) => s.id === payload.id);
      if (!sk) throw new Error("Skill not found");
      sk.isEnabled = Boolean(payload.isEnabled);
      saveConfig();
      return { ok: true, skills: config.skills };
    }
    case "skills:delete": {
      config.skills = config.skills.filter((s) => s.id !== payload.id);
      saveConfig();
      return { ok: true, skills: config.skills };
    }
    case "files:tree": {
      const requested = String(payload.path || "");
      if (!requested) {
        const roots = config.workspaceRoots.map((r) => path.resolve(r)).filter((r) => fs.existsSync(r))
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
          if (e.isFile()) { try { sizeBytes = fs.statSync(full).size; } catch { /* ignore */ } }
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
    case "files:zip": {
      const rawSources = Array.isArray(payload.sources)
        ? payload.sources
        : (payload.source ? [payload.source] : (payload.path ? [payload.path] : []));
      if (rawSources.length === 0) throw new Error("กรุณาระบุไฟล์หรือโฟลเดอร์ที่ต้องการบีบอัด");
      const safeSources = rawSources.map((s) => resolveInsideWorkspace(String(s || "")));
      const safeOut = resolveInsideWorkspace(payload.outputPath || payload.zipPath || "");
      if (!safeOut.toLowerCase().endsWith(".zip")) throw new Error("ไฟล์ปลายทางต้องลงท้ายด้วย .zip");
      const res = createZipArchive(safeSources, safeOut);
      logAction("files_zip", `${res.entryCount} entries -> ${safeOut}`);
      return { ok: true, ...res };
    }
    case "files:unzip": {
      const safeZip = resolveInsideWorkspace(payload.zipPath || payload.path || "");
      const safeDest = resolveInsideWorkspace(payload.destDir || payload.outputDir || path.dirname(safeZip));
      const res = extractZipArchive(safeZip, safeDest);
      logAction("files_unzip", `${res.extractedCount} entries -> ${safeDest}`);
      return { ok: true, ...res };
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
    case "ai:getConfig":
      return { ok: true, ...getAiSummary() };
    case "ai:saveConfig": {
      const prev = config.ai || {};
      const provider = normalizeProviderType(payload.provider || prev.provider || "ollama");
      const baseUrl = String(payload.baseUrl ?? prev.baseUrl ?? defaultBaseUrlForProvider(provider)).trim().replace(/\/+$/, "");
      const model = String(payload.model ?? prev.model ?? "").trim();
      const apiKey = payload.clearApiKey
        ? ""
        : (typeof payload.apiKey === "string" && payload.apiKey.trim() ? payload.apiKey.trim() : (prev.apiKey || ""));
      config.ai = { provider, baseUrl, model, apiKey };
      saveConfig();
      logAction("ai_config", `Updated provider=${provider}, model=${model}`);
      return { ok: true, ...getAiSummary() };
    }
    case "ai:selectModel": {
      const model = String(payload.model || "").trim();
      if (!model) throw new Error("กรุณาเลือกโมเดล");
      const prev = config.ai || {};
      let nextProvider = normalizeProviderType(payload.provider || prev.provider || "ollama");
      let nextBaseUrl = String(payload.baseUrl || prev.baseUrl || defaultBaseUrlForProvider(nextProvider)).trim().replace(/\/+$/, "");
      let nextApiKey = prev.apiKey || "";
      if (payload.providerId) {
        const synced = (config.syncedProviders || []).find((p) => p.id === payload.providerId);
        if (synced) {
          nextProvider = normalizeProviderType(synced.providerType);
          nextBaseUrl = String(synced.baseUrl || defaultBaseUrlForProvider(nextProvider)).trim().replace(/\/+$/, "");
          if (synced.apiKey && String(synced.apiKey).trim()) nextApiKey = String(synced.apiKey).trim();
          else if (nextProvider === "ollama") nextApiKey = "";
          config.syncedActiveProviderId = synced.id;
          config.syncedActiveModelId = model;
        }
      }
      config.ai = { provider: nextProvider, baseUrl: nextBaseUrl, model, apiKey: nextApiKey };
      saveConfig();
      logAction("ai_select", `${nextProvider} · ${model}`);
      return { ok: true, ...getAiSummary(), status: getStatusSnapshot(true) };
    }
    case "ai:fetchModels": {
      const res = await fetchLiveModels(payload);
      return res;
    }
    case "ai:syncApply": {
      return applyMobileAiSync(payload);
    }
    case "tunnel:status":
      return { ok: true, ...getTunnelSummary() };
    case "tunnel:start":
      return startRemoteTunnel();
    case "tunnel:stop":
      return { ok: true, ...stopRemoteTunnel() };
    case "tunnel:saveUrl": {
      const rawUrl = String(payload.url || "").trim();
      if (rawUrl && !isSafeHttpUrl(rawUrl)) {
        throw new Error("Remote URL ต้องขึ้นต้นด้วย https:// หรือ http://");
      }
      config.remoteUrl = rawUrl.replace(/\/+$/, "");
      saveConfig();
      logAction("tunnel_url", config.remoteUrl || "cleared");
      return { ok: true, ...getTunnelSummary() };
    }
    case "ai:chat":
      return runAiChat(payload);
    default:
      throw new Error(`Unknown IPC action: ${action}`);
  }
}

function applyMobileAiSync(payload) {
  if (typeof payload?.mobileVersion === "string" && payload.mobileVersion.trim()) {
    lastMobileVersion = payload.mobileVersion.trim().slice(0, 40);
    lastMobileSeenAt = Date.now();
  }
  const incoming = Array.isArray(payload?.providers) ? payload.providers.slice(0, 60) : [];
  if (incoming.length === 0) throw new Error("ไม่มีรายการโมเดลหรือ Provider จากมือถือ");
  const prevById = new Map((config.syncedProviders || []).map((p) => [p.id, p]));
  const merged = incoming.map((raw) => {
    const id = String(raw.id || "").trim() || String(raw.name || "provider").toLowerCase().replace(/[^a-z0-9_-]/g, "_");
    const prev = prevById.get(id);
    const providerType = normalizeProviderType(raw.providerType || raw.provider || raw.name);
    const models = Array.isArray(raw.models)
      ? [...new Set(raw.models.map((m) => String(m || "").trim()).filter(Boolean))].slice(0, MAX_MODELS)
      : [];
    const incomingKey = typeof raw.apiKey === "string" ? raw.apiKey.trim() : "";
    const apiKey = incomingKey || (prev?.apiKey || "");
    return {
      id,
      name: String(raw.name || providerType).slice(0, 80),
      providerType,
      baseUrl: String(raw.baseUrl || defaultBaseUrlForProvider(providerType)).trim().replace(/\/+$/, ""),
      defaultModel: String(raw.defaultModel || models[0] || "").trim(),
      models,
      apiKey
    };
  });
  config.syncedProviders = merged;
  config.syncedActiveProviderId = String(payload.activeProviderId || merged[0]?.id || "");
  config.syncedActiveModelId = String(payload.activeModelId || "");
  config.syncedAt = Date.now();

  const activeSynced = merged.find((p) => p.id === config.syncedActiveProviderId) || merged[0];
  if (activeSynced) {
    const chosenModel = config.syncedActiveModelId || activeSynced.defaultModel || activeSynced.models[0] || config.ai.model;
    const prevKey = config.ai?.provider === activeSynced.providerType ? (config.ai?.apiKey || "") : "";
    config.ai = {
      provider: activeSynced.providerType,
      baseUrl: activeSynced.baseUrl || defaultBaseUrlForProvider(activeSynced.providerType),
      model: chosenModel,
      apiKey: activeSynced.apiKey || prevKey
    };
  }
  saveConfig();
  const modelCount = getSyncedModelCount();
  logAction("ai_sync", `Synced ${merged.length} providers / ${modelCount} models from mobile${lastMobileVersion ? ` (v${lastMobileVersion})` : ""}`);
  return { ok: true, providerCount: merged.length, modelCount, syncedAt: config.syncedAt, ai: getAiSummary() };
}

function extractModelEntriesFromJson(data) {
  if (!data) return [];
  const list = Array.isArray(data)
    ? data
    : Array.isArray(data.data)
      ? data.data
      : Array.isArray(data.models)
        ? data.models
        : Array.isArray(data.items)
          ? data.items
          : Array.isArray(data.result?.data)
            ? data.result.data
            : Array.isArray(data.result)
              ? data.result
              : null;
  if (list) {
    return list.map((m) => (typeof m === "string" ? { id: m.trim() } : m)).filter(Boolean);
  }
  const mapObj = (data.data && typeof data.data === "object")
    ? data.data
    : (data.models && typeof data.models === "object") ? data.models : null;
  if (mapObj) {
    return Object.entries(mapObj).map(([k, v]) =>
      v && typeof v === "object" ? { id: String(v.id || k).trim(), ...v } : { id: String(k).trim() }
    );
  }
  return [];
}

export async function fetchLiveModels(payload = {}) {
  let provider = normalizeProviderType(payload.provider || config.ai?.provider || "ollama");
  let baseUrl = String(payload.baseUrl || config.ai?.baseUrl || defaultBaseUrlForProvider(provider)).trim().replace(/\/+$/, "");
  let apiKey = typeof payload.apiKey === "string" && payload.apiKey.trim() ? payload.apiKey.trim() : "";
  const syncedMatch = payload.providerId ? (config.syncedProviders || []).find((p) => p.id === payload.providerId) : null;
  if (syncedMatch) {
    provider = normalizeProviderType(syncedMatch.providerType);
    baseUrl = String(syncedMatch.baseUrl || defaultBaseUrlForProvider(provider)).trim().replace(/\/+$/, "");
    if (!apiKey && syncedMatch.apiKey) apiKey = String(syncedMatch.apiKey).trim();
  }
  if (!apiKey && provider !== "ollama" && config.ai?.provider === provider) {
    apiKey = String(config.ai?.apiKey || "").trim();
  }
  if (provider !== "ollama" && provider !== "opencode" && !apiKey) {
    throw new Error(`กรุณาใส่ API Key สำหรับ ${provider} ก่อนดึงรายชื่อโมเดล`);
  }
  if (!isSafeHttpUrl(baseUrl)) {
    throw new Error("Base URL ไม่ถูกต้อง (ต้องขึ้นต้นด้วย http:// หรือ https://)");
  }

  let models = [];
  const excluded = ["embedding", "embed-", "whisper", "tts-", "-tts", "dall-e", "moderation", "imagen", "veo-", "sora"];
  const isOpenCodeReq = provider === "opencode" || baseUrl.includes("opencode.ai");
  const keepChatModel = (id) => Boolean(id) && (isOpenCodeReq || !excluded.some((ex) => id.toLowerCase().includes(ex)));

  if (provider === "ollama") {
    const resp = await fetch(`${baseUrl}/api/tags`);
    if (!resp.ok) throw new Error(`Ollama HTTP ${resp.status}`);
    const data = await resp.json();
    models = (Array.isArray(data?.models) ? data.models : [])
      .map((m) => ({ id: String(m.name || m.model || "").trim(), isFree: true }))
      .filter((m) => m.id);
  } else if (provider === "gemini" || provider === "antigravity") {
    const collected = new Map();
    let pageToken = "";
    for (let page = 0; page < 12; page++) {
      const tokParam = pageToken ? `&pageToken=${encodeURIComponent(pageToken)}` : "";
      const apiBase = baseUrl.endsWith("/v1beta") ? baseUrl : `${baseUrl}/v1beta`;
      const resp = await fetch(`${apiBase}/models?pageSize=200${tokParam}`, {
        headers: { "x-goog-api-key": apiKey }
      });
      if (!resp.ok) throw new Error(`Gemini HTTP ${resp.status}`);
      const data = await resp.json();
      for (const m of (Array.isArray(data?.models) ? data.models : [])) {
        if (Array.isArray(m.supportedGenerationMethods) && m.supportedGenerationMethods.length > 0 && !m.supportedGenerationMethods.includes("generateContent")) continue;
        const id = String(m.name || "").replace(/^models\//, "").trim();
        if (!keepChatModel(id)) continue;
        collected.set(id, { id, isFree: isFreeModelEntry(id, provider, null, m) });
      }
      pageToken = typeof data?.nextPageToken === "string" ? data.nextPageToken : "";
      if (!pageToken) break;
    }
    models = [...collected.values()].slice(0, MAX_MODELS);
  } else if (provider === "anthropic") {
    const endpoint = baseUrl.endsWith("/v1") ? `${baseUrl}/models` : `${baseUrl}/v1/models`;
    const collected = new Map();
    let afterId = "";
    for (let page = 0; page < 10; page++) {
      const afterParam = afterId ? `&after_id=${encodeURIComponent(afterId)}` : "";
      const resp = await fetch(`${endpoint}?limit=1000${afterParam}`, {
        headers: { "x-api-key": apiKey, "anthropic-version": "2023-06-01" }
      });
      if (!resp.ok) throw new Error(`Anthropic HTTP ${resp.status}`);
      const data = await resp.json();
      for (const m of (Array.isArray(data?.data) ? data.data : [])) {
        const id = String(m.id || "").trim();
        if (id) collected.set(id, { id, isFree: false });
      }
      if (data?.has_more && data?.last_id && data.last_id !== afterId) afterId = String(data.last_id);
      else break;
    }
    models = [...collected.values()].slice(0, MAX_MODELS);
  } else {
    const candidates = [
      `${baseUrl}/models`,
      !baseUrl.endsWith("/v1") ? `${baseUrl}/v1/models` : null,
      baseUrl.endsWith("/v1") ? `${baseUrl.slice(0, -3)}/models` : null,
      isOpenCodeReq ? "https://opencode.ai/zen/v1/models" : null,
      isOpenCodeReq ? "https://opencode.ai/api/v1/models" : null
    ].filter((v, i, arr) => Boolean(v) && arr.indexOf(v) === i);

    let lastErr = null;
    const collected = new Map();
    for (const endpoint of candidates) {
      let cursor = "";
      let okThis = false;
      for (let page = 0; page < 10; page++) {
        try {
          const url = cursor
            ? `${endpoint}${endpoint.includes("?") ? "&" : "?"}after_id=${encodeURIComponent(cursor)}&limit=1000`
            : endpoint;
          const headers = { Accept: "application/json" };
          if (apiKey) headers.Authorization = `Bearer ${apiKey}`;
          const resp = await fetch(url, { headers });
          if (!resp.ok) {
            lastErr = new Error(`${provider} HTTP ${resp.status}`);
            if (resp.status === 404 || resp.status === 405) break;
            if (!okThis) throw lastErr;
            break;
          }
          const data = await resp.json();
          const rawList = extractModelEntriesFromJson(data);
          if (rawList.length === 0 && page === 0) break;
          okThis = true;
          const before = collected.size;
          for (const m of rawList) {
            const id = String(m.id || m.name || m.model || "").trim();
            if (!keepChatModel(id)) continue;
            collected.set(id, { id, isFree: isFreeModelEntry(id, provider, m.pricing || m.price || null, m) });
          }
          const nextCursor = data?.last_id || data?.next_cursor || data?.nextPageToken || "";
          if (data?.has_more && nextCursor && collected.size > before && String(nextCursor) !== cursor) {
            cursor = String(nextCursor);
          } else {
            break;
          }
        } catch (e) {
          lastErr = e;
          break;
        }
      }
      if (okThis && collected.size > 0) break;
    }
    if (isOpenCodeReq) {
      for (const id of OPENCODE_ALL_MODELS) {
        if (!collected.has(id)) collected.set(id, { id, isFree: isFreeModelEntry(id, "opencode", null) });
      }
    }
    if (collected.size === 0) throw lastErr || new Error("ดึงรายชื่อโมเดลไม่สำเร็จ");
    models = [...collected.values()].slice(0, MAX_MODELS);
  }

  // Merge built-in catalog models for this provider so fetching never drops known models.
  const catalogEntry = PROVIDER_CATALOG_LIST.find((p) => p.providerType === provider || p.id === provider);
  if (catalogEntry) {
    const seen = new Set(models.map((m) => m.id));
    for (const id of catalogEntry.models) {
      if (!seen.has(id)) {
        models.push({ id, isFree: isFreeModelEntry(id, provider, null) });
        seen.add(id);
      }
    }
    models = models.slice(0, MAX_MODELS);
  }

  models.sort((a, b) => (a.isFree === b.isFree ? a.id.localeCompare(b.id) : a.isFree ? -1 : 1));
  if (syncedMatch) {
    syncedMatch.models = models.map((m) => m.id);
    saveConfig();
  }
  const freeCount = models.filter((m) => m.isFree).length;
  logAction("ai_fetch_models", `${provider}: ${models.length} models (${freeCount} free)`);
  return { ok: true, provider, baseUrl, models, freeCount };
}

function readJsonBody(req, maxBytes = 2 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > maxBytes) { reject(new Error("Payload too large")); req.destroy(); return; }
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
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-AetherDeck-Account, X-AetherDeck-Mobile-Version, X-Extension-Version, ngrok-skip-browser-warning",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS"
  });
  res.end(JSON.stringify(data));
}

function isAuthorized(req) {
  const mobileVer = String(req.headers["x-aetherdeck-mobile-version"] || "").trim();
  if (mobileVer) {
    lastMobileVersion = mobileVer.slice(0, 40);
    lastMobileSeenAt = Date.now();
  }
  const auth = String(req.headers.authorization || "");
  const bearer = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  const isLocal = req.socket.remoteAddress === "127.0.0.1" || req.socket.remoteAddress === "::1" || req.socket.remoteAddress === "::ffff:127.0.0.1";
  if (!bearer) return { ok: false, reason: "Missing Authorization Bearer token" };
  const a = Buffer.from(bearer);
  const b = Buffer.from(config.pairingToken);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return { ok: false, reason: "Invalid pairing token" };
  const accountHdr = String(req.headers["x-aetherdeck-account"] || "").trim().toLowerCase();
  if (!isLocal && config.accountEmail && (!accountHdr || accountHdr !== config.accountEmail.toLowerCase())) {
    return { ok: false, reason: "Account email does not match paired PC account" };
  }
  return { ok: true, isLocal };
}

export function startApiBridge() {
  const server = http.createServer(async (req, res) => {
    if (req.method === "OPTIONS") { sendJson(res, 204, {}); return; }
    const urlObj = new URL(req.url || "/", `http://${req.headers.host || "127.0.0.1"}`);
    const pathname = urlObj.pathname;
    try {
      if (pathname === "/" || pathname === "/api/health") {
        sendJson(res, 200, {
          ok: true, app: "AetherDeckAi Desktop API Bridge", mode: "api-only",
          version: VERSION, accountEmail: config.accountEmail || "",
          extensionConnected: isExtensionConnected(), platform: process.platform,
          allowedApps: Object.keys(APP_COMMANDS)
        });
        return;
      }
      const isLoopbackReq = req.socket.remoteAddress === "127.0.0.1" || req.socket.remoteAddress === "::1" || req.socket.remoteAddress === "::ffff:127.0.0.1";
      if (pathname === "/auth/google" && req.method === "GET") {
        if (!isLoopbackReq) {
          res.writeHead(403, { "Content-Type": "text/plain; charset=utf-8" });
          res.end("Loopback access only");
          return;
        }
        const stParam = String(urlObj.searchParams.get("state") || "");
        if (!verifyFirebaseState(stParam)) {
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderOAuthCallbackHtml(false, "ลิงก์เข้าสู่ระบบหมดอายุ", "กรุณากดปุ่ม ดำเนินการต่อด้วย Google ในโปรแกรม AetherDeckAi ใหม่อีกครั้ง"));
          return;
        }
        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" });
        res.end(renderFirebaseGooglePageHtml(stParam));
        return;
      }
      if (pathname === "/api/auth/firebase-callback" && req.method === "POST") {
        if (!isLoopbackReq) { sendJson(res, 403, { ok: false, error: "Loopback access only" }); return; }
        const body = await readJsonBody(req, 64 * 1024);
        if (!verifyFirebaseState(body.state)) {
          sendJson(res, 400, { ok: false, error: "ลิงก์เข้าสู่ระบบหมดอายุหรือไม่ถูกต้อง กรุณาลองใหม่" });
          return;
        }
        closePendingFirebaseAuth();
        if (body.error) {
          googleAuthState = { status: "error", error: String(body.error).slice(0, 240), startedAt: Date.now() };
          sendJson(res, 200, { ok: false, error: googleAuthState.error });
          return;
        }
        const verified = await verifyFirebaseIdToken(body.idToken);
        const incomingRefreshToken = typeof body.refreshToken === "string" ? body.refreshToken.trim() : "";
        const tokenExpiresAt = Date.now() + 50 * 60 * 1000;
        const prev = accountsStore.accounts[verified.email] || {};
        accountsStore.accounts[verified.email] = {
          ...prev,
          email: verified.email,
          displayName: verified.displayName,
          provider: "google",
          authSource: "firebase",
          firebaseUid: verified.uid,
          firebaseIdToken: String(body.idToken || ""),
          firebaseRefreshToken: incomingRefreshToken || prev.firebaseRefreshToken || "",
          firebaseIdTokenExpiresAt: tokenExpiresAt,
          picture: verified.picture,
          createdAt: prev.createdAt || Date.now()
        };
        accountsStore.session = {
          email: verified.email,
          displayName: verified.displayName,
          provider: "google",
          authSource: "firebase",
          firebaseUid: verified.uid,
          firebaseIdToken: String(body.idToken || ""),
          firebaseRefreshToken: incomingRefreshToken || prev.firebaseRefreshToken || "",
          firebaseIdTokenExpiresAt: tokenExpiresAt,
          loggedInAt: Date.now()
        };
        saveAccountsStore();
        config.accountEmail = verified.email;
        config.displayName = verified.displayName;
        config.firebaseUid = verified.uid;
        saveConfig();
        googleAuthState = { status: "success", error: "", startedAt: Date.now() };
        logAction("auth_google_firebase", `Signed in via Firebase Google: ${verified.email}`);
        publishDevicePresence().catch(() => {});
        syncConversationsWithCloud().catch(() => {});
        sendJson(res, 200, { ok: true, email: verified.email, displayName: verified.displayName });
        return;
      }
      const auth = isAuthorized(req);
      if (!auth.ok) { sendJson(res, 401, { ok: false, error: auth.reason }); return; }
      if (pathname === "/api/status" && req.method === "GET") { sendJson(res, 200, getStatusSnapshot(false)); return; }
      if (pathname === "/api/sync/ai" && req.method === "GET") {
        sendJson(res, 200, {
          ok: true,
          activeProviderId: config.syncedActiveProviderId || "",
          activeModelId: config.syncedActiveModelId || "",
          syncedAt: config.syncedAt || 0,
          modelCount: getSyncedModelCount(),
          providers: (config.syncedProviders || []).map(sanitizeSyncedProvider)
        });
        return;
      }
      if (pathname === "/api/sync/ai" && req.method === "POST") {
        sendJson(res, 200, applyMobileAiSync(await readJsonBody(req, 4 * 1024 * 1024)));
        return;
      }
      if (pathname === "/api/files/search" && req.method === "GET") {
        sendJson(res, 200, await handleLocalCall("files:search", { q: urlObj.searchParams.get("q") || "", root: urlObj.searchParams.get("root") || "" })); return;
      }
      if (pathname === "/api/files/read" && req.method === "GET") {
        sendJson(res, 200, await handleLocalCall("files:read", { path: urlObj.searchParams.get("path") || "" })); return;
      }
      if (pathname === "/api/files/write" && req.method === "POST") { sendJson(res, 200, await handleLocalCall("files:write", await readJsonBody(req))); return; }
      if (pathname === "/api/files/zip" && req.method === "POST") { sendJson(res, 200, await handleLocalCall("files:zip", await readJsonBody(req))); return; }
      if (pathname === "/api/files/unzip" && req.method === "POST") { sendJson(res, 200, await handleLocalCall("files:unzip", await readJsonBody(req))); return; }
      if (pathname === "/api/open-url" && req.method === "POST") { sendJson(res, 200, await handleLocalCall("open:url", await readJsonBody(req))); return; }
      if (pathname === "/api/open-app" && req.method === "POST") { sendJson(res, 200, await handleLocalCall("open:app", await readJsonBody(req))); return; }
      if (pathname === "/api/browser/command" && req.method === "POST") { sendJson(res, 200, await handleLocalCall("browser:command", await readJsonBody(req))); return; }
      if (pathname === "/api/extension/poll" && req.method === "GET") {
        extensionLastSeenAt = Date.now();
        extensionInfo = { version: String(req.headers["x-extension-version"] || VERSION), browser: String(urlObj.searchParams.get("browser") || "Chrome/Edge") };
        sendJson(res, 200, { ok: true, command: pendingBrowserCommands.shift() || null }); return;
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
        sendJson(res, 200, { ok: true }); return;
      }
      sendJson(res, 404, { ok: false, error: "Not found" });
    } catch (err) {
      logAction("error", `${pathname}: ${err.message}`, false);
      sendJson(res, 400, { ok: false, error: err.message || "Request failed" });
    }
  });
  server.on("error", (err) => {
    if (err && err.code === "EADDRINUSE") { writeLog(`API bridge port ${PORT} already in use.`); return; }
    writeLog(`API bridge error: ${err?.message || err}`);
  });
  server.listen(PORT, HOST, () => {
    writeLog(`AetherDeckAi API bridge (api-only) listening on ${HOST}:${PORT}`);
    startCloudSyncTimers();
  });
  return server;
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isMain) {
  startApiBridge();
  writeLog(`Pairing Token: ${config.pairingToken}`);
}
