(() => {
  "use strict";

  const cfg = window.AETHERDECK_CONFIG || {};
  const STORAGE_KEY_REPO = "aetherdeck_github_repo";
  const STORAGE_KEY_LANG = "aetherdeck_lang";

  const ALLOWED_DOWNLOAD_HOSTS = [
    "github.com",
    "objects.githubusercontent.com",
    "release-assets.githubusercontent.com",
    "api.github.com",
    ".githubusercontent.com"
  ];
  const ALLOWED_PAGE_HOSTS = ["github.com"];
  const SLUG_RE = /^[A-Za-z0-9_.-]+$/;
  const SHA256_RE = /\b[a-fA-F0-9]{64}\b/;

  const I18N = {
    th: {
      brandBy: "โดย NonKungCh",
      navDownload: "ดาวน์โหลด",
      navFeatures: "ฟีเจอร์",
      navDesktop: "เวอร์ชันคอม",
      navReleases: "อัปเดตล่าสุด",
      navInstall: "วิธีติดตั้ง",
      navCta: "รับ APK",
      heroTitleLead: "สตูดิโอ AI ส่วนตัว",
      heroTitleAccent: "ครบจบในเครื่องเดียว",
      heroSubtitle:
        "รวมโมเดล AI ชั้นนำไว้ในที่เดียว รองรับการคิดร่วมกันเป็นกลุ่ม เชื่อมต่อ MCP, นำเข้าสกิล, Linux Workspace และซิงก์ข้อมูลแบบเข้ารหัส — พร้อมขยายสู่คอมพิวเตอร์ในอนาคตในคลังเดียวกัน",
      heroDownloadCta: "ดาวน์โหลดสำหรับ Android",
      heroDesktopCta: "เวอร์ชันคอม (v1.0.0-bata)",
      statVersion: "เวอร์ชันปัจจุบัน",
      statProviders: "ผู้ให้บริการ AI",
      statSecurity: "ซิงก์แบบเข้ารหัส",
      showcaseSub: "Multi-Model AI Deck",
      dlEyebrow: "ศูนย์ดาวน์โหลด",
      dlTitle: "เลือกแพลตฟอร์มของคุณ",
      dlDesc:
        "ดึงไฟล์ APK ล่าสุดโดยตรงจาก GitHub Releases อัตโนมัติ พร้อมตรวจสอบขนาดไฟล์และค่า SHA-256 ก่อนติดตั้ง",
      sourceConnecting: "กำลังตรวจสอบไฟล์อัปเดตล่าสุด...",
      sourceLive: "เชื่อมต่อ GitHub Releases สำเร็จ:",
      sourceUnconfigured: "ยังไม่ได้เชื่อมต่อ GitHub Repo (ใช้ข้อมูลเวอร์ชันล่าสุดในเว็บ)",
      sourceError: "ไม่สามารถดึงข้อมูลจาก GitHub Releases ได้ชั่วคราว",
      sourceConfigBtn: "ตั้งค่า Repo GitHub",
      openRepoBtn: "เปิด GitHub",
      repoFormLabel: "ระบุ GitHub Repo (owner/repo) เพื่อดึงไฟล์ APK อัตโนมัติ",
      repoSaveBtn: "เชื่อมต่อ",
      repoResetBtn: "ล้างค่า",
      repoFormHint: "หากเปิดเว็บผ่าน GitHub Pages ระบบจะตรวจจับชื่อ repo ให้อัตโนมัติทันที",
      repoInvalid: "รูปแบบไม่ถูกต้อง กรุณาใส่ owner/repo เช่น NonKungCh/AetherDeckAi",
      repoSaved: "บันทึกและกำลังดึงข้อมูล Releases...",
      androidSubtitle: "ติดตั้งโดยตรงบนมือถือและแท็บเล็ต Android 7.0 ขึ้นไป",
      specVersion: "เวอร์ชัน",
      specFile: "ชื่อไฟล์",
      specSize: "ขนาดไฟล์",
      specUpdated: "อัปเดตเมื่อ",
      copyBtn: "คัดลอก",
      copied: "คัดลอกแล้ว!",
      androidDownloadBtn: "ดาวน์โหลด APK ล่าสุด",
      androidDownloadNote:
        "ไฟล์อัปเดตเชื่อมต่อกับ GitHub Releases อัตโนมัติ และแจ้งเตือนภายในแอปได้ในเมนูตั้งค่า",
      androidNeedRepoNote:
        "กด \"ตั้งค่า Repo GitHub\" ด้านบน หรือแก้ไขไฟล์ docs/config.js เพื่อผูกกับคลัง GitHub ของคุณ",
      releaseNotesBtn: "หน้า Release",
      desktopCardTitle: "AetherDeckAi Desktop (1.0.0-bata)",
      desktopCardDesc:
        "เชื่อมคอมพิวเตอร์กับมือถือผ่านบัญชีเดียวกัน ให้ AI ค้นหา/อ่าน/เขียนไฟล์ เปิดโปรแกรม เปิดเว็บ และควบคุมหน้าเว็บผ่านส่วนเสริมเบราว์เซอร์ได้ทันที",
      comingSoon: "เร็วๆ นี้",
      downloadReady: "ดาวน์โหลด",
      availableNow: "v1.0.0-bata",
      roadmap1: "ค้นหา อ่าน และเขียนไฟล์ในเครื่องคอมผ่านโฟลเดอร์ที่อนุญาต (ปลอดภัยจาก Path Traversal)",
      roadmap2: "เปิดโปรแกรม เปิดเว็บ และควบคุมหน้าเว็บด้วยส่วนเสริม Chrome / Edge (Manifest V3)",
      featEyebrow: "ความสามารถหลัก",
      featTitle: "ออกแบบมาเพื่อผู้ใช้สายจริงจัง",
      featDesc: "ใช้งาน API Key ของคุณเองอย่างปลอดภัย ปรับแต่งเวิร์กโฟลว์ AI ได้เต็มที่ทั้งออนไลน์และออฟไลน์",
      feat1Title: "Multi-Provider BYOK",
      feat1Desc:
        "รองรับ OpenAI, Gemini, DeepSeek, Grok, Qwen, Kimi, Opencode, Antigravity และ Ollama ในเครื่อง พร้อมดึงรายชื่อโมเดลสด",
      feat2Title: "Model Groups",
      feat2Desc: "ตั้งกลุ่มให้ AI หลายตัวช่วยกันคิด วิเคราะห์ และให้โมเดลหลักสังเคราะห์คำตอบที่ดีที่สุด",
      feat3Title: "MCP & Custom Skills",
      feat3Desc: "เชื่อมเซิร์ฟเวอร์ MCP และเพิ่มสกิลได้เองผ่านไฟล์ .md, .zip หรือลิงก์จาก GitHub",
      feat4Title: "Linux Workspace",
      feat4Desc: "รันคำสั่ง จัดการไฟล์ และดูตัวอย่าง HTML Preview แบบปลอดภัยได้ทันทีจากหน้าแชท",
      feat5Title: "ซิงก์ข้ามอุปกรณ์แบบเข้ารหัส",
      feat5Desc:
        "เข้าสู่ระบบ Google เพื่อจำประวัติแชท การตั้งค่า กลุ่มโมเดล และ API Key ที่เข้ารหัส AES-256-GCM ไว้บนเครื่องของคุณ",
      feat6Title: "แจ้งเตือนและอัปเดตในแอป",
      feat6Desc: "เช็กเวอร์ชันใหม่จาก GitHub Releases แจ้งเตือนทันที และดาวน์โหลดติดตั้งจากหน้าตั้งค่า",
      relEyebrow: "บันทึกการอัปเดต",
      relTitle: "ประวัติเวอร์ชันและไฟล์ดาวน์โหลด",
      relDefaultNotes:
        "อัปเดตมือถือเป็น 2.3.0-bata และเปิดตัวเวอร์ชันคอม + ส่วนเสริมเบราว์เซอร์ 1.0.0-bata: แก้สิทธิ์เข้าถึงไฟล์ทั้งเครื่องบน Android 11+ (All Files Access), แก้การเชื่อมต่อ Ollama (100.2.2 → 10.0.2.2 พร้อมปุ่มเลือก IP ด่วน), และเชื่อมต่อ PC Companion ให้ AI ค้นหา/อ่าน/เขียนไฟล์ เปิดโปรแกรม เปิดเว็บ และควบคุมหน้าเว็บผ่านบัญชีเดียวกันได้",
      insEyebrow: "คู่มือการติดตั้ง",
      insTitle: "ติดตั้ง APK บน Android ใน 3 ขั้นตอน",
      step1Title: "ดาวน์โหลดไฟล์ APK",
      step1Desc: "กดปุ่ม “ดาวน์โหลด APK ล่าสุด” ด้านบน และรอจนดาวน์โหลดไฟล์เสร็จสมบูรณ์",
      step2Title: "อนุญาตติดตั้งแอปภายนอก",
      step2Desc: "เปิดไฟล์ที่ดาวน์โหลด หากระบบถามให้เปิดสิทธิ์ “ติดตั้งแอปที่ไม่รู้จัก” สำหรับเบราว์เซอร์หรือตัวจัดการไฟล์",
      step3Title: "เปิดแอปและตั้งค่าอัปเดต",
      step3Desc: "เข้าหน้าตั้งค่าใน AetherDeckAi → กรอกชื่อคลัง GitHub เพื่อรับแจ้งเตือนและกดอัปเดตเวอร์ชันใหม่ได้ทันที",
      footerBy: "สร้างโดย NonKungCh",
      downloadsLabel: "ดาวน์โหลด"
    },
    en: {
      brandBy: "by NonKungCh",
      navDownload: "Download",
      navFeatures: "Features",
      navDesktop: "Desktop",
      navReleases: "Releases",
      navInstall: "Install",
      navCta: "Get APK",
      heroTitleLead: "Your private AI studio",
      heroTitleAccent: "all in one deck",
      heroSubtitle:
        "Combine leading AI providers with multi-model group thinking, MCP servers, installable skills, a Linux workspace, and encrypted sync — built in one repo ready for Desktop.",
      heroDownloadCta: "Download for Android",
      heroDesktopCta: "Desktop (v1.0.0-bata)",
      statVersion: "Current Version",
      statProviders: "AI Providers",
      statSecurity: "Encrypted Sync",
      showcaseSub: "Multi-Model AI Deck",
      dlEyebrow: "Download Hub",
      dlTitle: "Choose your platform",
      dlDesc:
        "Automatically pulls the latest APK from GitHub Releases with file size and SHA-256 verification before installing.",
      sourceConnecting: "Checking latest releases...",
      sourceLive: "Connected to GitHub Releases:",
      sourceUnconfigured: "GitHub repo not connected yet (showing bundled release info)",
      sourceError: "Unable to fetch GitHub Releases right now",
      sourceConfigBtn: "Configure GitHub Repo",
      openRepoBtn: "Open GitHub",
      repoFormLabel: "Enter your GitHub repo (owner/repo) to fetch APK releases automatically",
      repoSaveBtn: "Connect",
      repoResetBtn: "Clear",
      repoFormHint: "When hosted on GitHub Pages, the repository name is detected automatically.",
      repoInvalid: "Invalid format. Please enter owner/repo (e.g. NonKungCh/AetherDeckAi).",
      repoSaved: "Saved — fetching latest releases...",
      androidSubtitle: "Direct APK install for Android 7.0+ phones and tablets",
      specVersion: "Version",
      specFile: "Filename",
      specSize: "File size",
      specUpdated: "Updated",
      copyBtn: "Copy",
      copied: "Copied!",
      androidDownloadBtn: "Download Latest APK",
      androidDownloadNote:
        "Automatically linked to GitHub Releases with in-app update notifications inside Settings.",
      androidNeedRepoNote:
        "Click \"Configure GitHub Repo\" above or edit docs/config.js to link your GitHub repository.",
      releaseNotesBtn: "Release Page",
      desktopCardTitle: "AetherDeckAi Desktop (1.0.0-bata)",
      desktopCardDesc:
        "Pair your PC with mobile under the same account so AI can search/read/write local files, launch apps, open websites, and control web tabs via the browser extension.",
      comingSoon: "Coming Soon",
      downloadReady: "Download",
      availableNow: "v1.0.0-bata",
      roadmap1: "Path-safe local file search, read, and write inside approved workspace folders",
      roadmap2: "Open apps, launch URLs, and control web pages with Chrome/Edge Manifest V3 extension",
      featEyebrow: "Capabilities",
      featTitle: "Built for power users",
      featDesc: "Bring your own API keys securely and customize your AI workflow online or offline.",
      feat1Title: "Multi-Provider BYOK",
      feat1Desc:
        "Supports OpenAI, Gemini, DeepSeek, Grok, Qwen, Kimi, Opencode, Antigravity, and local Ollama with live model listing.",
      feat2Title: "Model Groups",
      feat2Desc: "Create groups where multiple AI models collaborate and a lead synthesizer merges the best answer.",
      feat3Title: "MCP & Custom Skills",
      feat3Desc: "Connect MCP servers and import your own skills via .md, .zip, or GitHub links.",
      feat4Title: "Linux Workspace",
      feat4Desc: "Run commands, manage files, and inspect sandboxed HTML previews directly from chat.",
      feat5Title: "Encrypted Cloud Sync",
      feat5Desc:
        "Sign in with Google to remember chats, settings, model groups, and AES-256-GCM encrypted API keys.",
      feat6Title: "In-App Update Alerts",
      feat6Desc: "Detect new GitHub Releases, get notified automatically, and install APK updates from Settings.",
      relEyebrow: "Changelog",
      relTitle: "Release history & downloads",
      relDefaultNotes:
        "Mobile updated to 2.3.0-bata and Desktop Companion + Browser Extension launched at 1.0.0-bata: added Android 11+ All Files Access toggle, fixed Ollama URL handling (100.2.2 → 10.0.2.2 with quick IP presets), and connected mobile to PC Companion so AI can search/read/write PC files, open apps, and control web pages via the extension.",
      insEyebrow: "Install Guide",
      insTitle: "Install Android APK in 3 steps",
      step1Title: "Download the APK",
      step1Desc: "Tap “Download Latest APK” above and wait until the file finishes downloading.",
      step2Title: "Allow unknown app installs",
      step2Desc: "Open the APK and enable “Install unknown apps” for your browser or file manager if prompted.",
      step3Title: "Open & enable auto-updates",
      step3Desc: "Go to AetherDeckAi Settings → enter your GitHub repo to receive notifications and install updates easily.",
      footerBy: "Created by NonKungCh",
      downloadsLabel: "downloads"
    }
  };

  let currentLang = safeGetStorage(STORAGE_KEY_LANG) === "en" ? "en" : "th";
  let lastSourceState = { mode: "loading", repo: "" };

  function safeGetStorage(key) {
    try {
      return window.localStorage.getItem(key);
    } catch {
      return null;
    }
  }

  function safeSetStorage(key, val) {
    try {
      if (val) window.localStorage.setItem(key, val);
      else window.localStorage.removeItem(key);
    } catch {
      // Ignore storage restrictions
    }
  }

  function normalizeRepoSlug(raw) {
    if (!raw || typeof raw !== "string") return null;
    const trimmed = raw.trim().replace(/\/+$/, "");
    if (!trimmed) return null;

    let pathPart = trimmed;
    if (/^https?:\/\/github\.com\//i.test(trimmed)) {
      pathPart = trimmed.replace(/^https?:\/\/github\.com\//i, "").split(/[?#]/)[0];
    } else if (/^github\.com\//i.test(trimmed)) {
      pathPart = trimmed.replace(/^github\.com\//i, "").split(/[?#]/)[0];
    } else if (trimmed.includes("://")) {
      return null;
    }

    const parts = pathPart.split("/").filter(Boolean);
    if (parts.length < 2) return null;
    const owner = parts[0];
    const repo = parts[1].replace(/\.git$/i, "");
    if (owner === "." || owner === ".." || repo === "." || repo === "..") return null;
    if (!SLUG_RE.test(owner) || !SLUG_RE.test(repo)) return null;
    return `${owner}/${repo}`;
  }

  function isAllowedHttpsUrl(rawUrl, allowedHosts) {
    try {
      const parsed = new URL(rawUrl);
      if (parsed.protocol !== "https:") return false;
      const host = parsed.hostname.toLowerCase();
      return allowedHosts.some((h) => (h.startsWith(".") ? host.endsWith(h) : host === h));
    } catch {
      return false;
    }
  }

  function detectRepoSlug() {
    // 1. Explicit config.js value
    const fromCfg = normalizeRepoSlug(cfg.githubRepo);
    if (fromCfg) return fromCfg;

    // 2. Query param (?repo=owner/repo)
    try {
      const qp = new URLSearchParams(window.location.search).get("repo");
      const fromQuery = normalizeRepoSlug(qp);
      if (fromQuery) return fromQuery;
    } catch {
      // Ignore
    }

    // 3. Saved user override in localStorage
    const fromStore = normalizeRepoSlug(safeGetStorage(STORAGE_KEY_REPO));
    if (fromStore) return fromStore;

    // 4. Auto-detect GitHub Pages hostname (`owner.github.io/repo/...`)
    const host = window.location.hostname.toLowerCase();
    if (host.endsWith(".github.io")) {
      const owner = host.slice(0, -".github.io".length);
      const firstSeg = window.location.pathname.split("/").filter(Boolean)[0];
      if (owner && firstSeg) {
        return normalizeRepoSlug(`${owner}/${firstSeg}`);
      }
    }
    return null;
  }

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "—";
    const mb = bytes / (1024 * 1024);
    return `${mb.toFixed(1)} MB`;
  }

  function formatDate(iso) {
    if (!iso) return cfg.releaseDate || "—";
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return iso.slice(0, 10);
    return d.toISOString().slice(0, 10);
  }

  function showToast(msg) {
    const el = document.getElementById("toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => el.classList.remove("show"), 2400);
  }

  function t(key) {
    const dict = I18N[currentLang] || I18N.th;
    return dict[key] || I18N.th[key] || key;
  }

  function applyTranslations() {
    document.documentElement.lang = currentLang;
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (key) el.textContent = t(key);
    });
    const langLabel = document.getElementById("langLabel");
    if (langLabel) langLabel.textContent = currentLang === "th" ? "TH → EN" : "EN → TH";
    updateSourceBarText();
  }

  function updateSourceBarText() {
    const dot = document.getElementById("sourceDot");
    const txt = document.getElementById("sourceStatusText");
    if (!dot || !txt) return;
    dot.classList.remove("source-dot--live", "source-dot--warn");

    if (lastSourceState.mode === "live") {
      dot.classList.add("source-dot--live");
      txt.textContent = `${t("sourceLive")} ${lastSourceState.repo}`;
    } else if (lastSourceState.mode === "unconfigured") {
      dot.classList.add("source-dot--warn");
      txt.textContent = t("sourceUnconfigured");
    } else if (lastSourceState.mode === "error") {
      dot.classList.add("source-dot--warn");
      txt.textContent = `${t("sourceError")} (${lastSourceState.repo})`;
    } else {
      txt.textContent = t("sourceConnecting");
    }
  }

  function pickDesktopAsset(assets, os) {
    return assets.find((asset) => {
      const name = String(asset.name || "").toLowerCase();
      if (!isAllowedHttpsUrl(asset.browser_download_url, ALLOWED_DOWNLOAD_HOSTS)) return false;
      if (os === "windows") return name.endsWith(".exe") || name.endsWith(".msi");
      if (os === "extension") return name.includes("extension") && name.endsWith(".zip");
      if (os === "macos") return name.endsWith(".dmg") || name.endsWith(".pkg");
      if (os === "linux") return name.endsWith(".appimage") || name.endsWith(".deb") || name.endsWith(".tar.gz");
      return false;
    });
  }

  function activateDesktopButtons(allAssets) {
    let anyActive = false;
    ["windows", "extension", "macos", "linux"].forEach((os) => {
      const row = document.querySelector(`.desktop-row[data-os="${os}"]`);
      if (!row) return;
      const btn = row.querySelector(".desktop-dl-btn");
      const subtitle = row.querySelector(".desktop-row__info span");
      if (!btn) return;
      const asset = pickDesktopAsset(allAssets, os);
      if (asset) {
        anyActive = true;
        btn.href = asset.browser_download_url;
        btn.removeAttribute("download");
        btn.setAttribute("rel", "noopener noreferrer");
        btn.removeAttribute("aria-disabled");
        btn.classList.remove("disabled", "btn--outline");
        btn.classList.add("btn--primary");
        btn.textContent = `${t("downloadReady")} (${formatBytes(asset.size)})`;
        if (os === "windows" && subtitle) {
          subtitle.textContent = `${asset.name} (${formatBytes(asset.size)})`;
        }
      }
    });

    const chip = document.getElementById("desktopStatusChip");
    if (chip && anyActive) {
      chip.classList.remove("chip--muted");
      chip.classList.add("chip--green");
      chip.textContent = t("availableNow");
    }
  }

  function renderReleases(releases) {
    const list = document.getElementById("releasesList");
    if (!list) return;
    list.replaceChildren();

    releases.slice(0, 6).forEach((rel, idx) => {
      const card = document.createElement("article");
      card.className = "release-item";

      const head = document.createElement("div");
      head.className = "release-item__head";

      const left = document.createElement("div");
      const tag = document.createElement("span");
      tag.className = "release-tag";
      tag.textContent = rel.tag_name || rel.name || "Release";
      left.appendChild(tag);

      if (idx === 0) {
        const badge = document.createElement("span");
        badge.className = "chip chip--green";
        badge.textContent = rel.prerelease ? "LATEST BETA" : "LATEST";
        left.appendChild(badge);
      } else if (rel.prerelease) {
        const badge = document.createElement("span");
        badge.className = "chip chip--muted";
        badge.textContent = "PRE-RELEASE";
        left.appendChild(badge);
      }

      const date = document.createElement("span");
      date.className = "release-date";
      date.textContent = formatDate(rel.published_at);

      head.append(left, date);
      card.appendChild(head);

      const notes = document.createElement("p");
      notes.className = "release-notes";
      const cleanBody = String(rel.body || "").trim().slice(0, 480);
      notes.textContent = cleanBody || t("relDefaultNotes");
      card.appendChild(notes);

      const assets = Array.isArray(rel.assets) ? rel.assets : [];
      const safeAssets = assets.filter((a) =>
        isAllowedHttpsUrl(a.browser_download_url, ALLOWED_DOWNLOAD_HOSTS)
      );

      if (safeAssets.length > 0) {
        const row = document.createElement("div");
        row.className = "release-assets";
        safeAssets.forEach((asset) => {
          const link = document.createElement("a");
          link.className = "btn btn--outline btn--xs";
          link.href = asset.browser_download_url;
          link.setAttribute("rel", "noopener noreferrer");
          const count = Number.isFinite(asset.download_count) && asset.download_count > 0
            ? ` • ${asset.download_count} ${t("downloadsLabel")}`
            : "";
          link.textContent = `${asset.name} (${formatBytes(asset.size)})${count}`;
          row.appendChild(link);
        });
        card.appendChild(row);
      }

      list.appendChild(card);
    });
  }

  function applyFallbackRelease() {
    const version = cfg.currentVersion || "2.3.0-bata";
    const apkFile = cfg.apkFileName || `AetherDeckAi-${version}.apk`;
    setText("heroVersionBadge", `v${version} • Android APK`);
    setText("heroReleaseCount", `v${version.split("-")[0]}`);
    setText("termVersion", `v${version}`);
    setText("androidVersion", version);
    setText("androidFileName", apkFile);
    setText("androidReleaseDate", cfg.releaseDate || "2026-12-27");
    setText("footerCopy", `© 2026 AetherDeckAi • v${version}`);

    const sha = cfg.fallbackApkSha256 || "";
    const shaBox = document.getElementById("checksumBox");
    if (sha && shaBox) {
      setText("androidSha256", sha);
      shaBox.classList.remove("hidden");
    }

    const dlBtn = document.getElementById("androidDownloadBtn");
    const heroBtn = document.getElementById("heroDownloadBtn");
    if (dlBtn && cfg.localApkPath) {
      dlBtn.href = cfg.localApkPath;
    }
    if (heroBtn) {
      heroBtn.href = "#download";
    }
  }

  function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
  }

  async function loadGitHubReleases(repoSlug) {
    const openRepoBtn = document.getElementById("openGithubRepoBtn");
    const repoUrl = `https://github.com/${repoSlug}`;

    if (openRepoBtn && isAllowedHttpsUrl(repoUrl, ALLOWED_PAGE_HOSTS)) {
      openRepoBtn.href = repoUrl;
      openRepoBtn.classList.remove("hidden");
    }

    lastSourceState = { mode: "loading", repo: repoSlug };
    updateSourceBarText();

    try {
      const apiUrl = `https://api.github.com/repos/${repoSlug}/releases?per_page=10`;
      const resp = await fetch(apiUrl, {
        headers: { Accept: "application/vnd.github+json" }
      });
      if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
      const releases = await resp.json();
      if (!Array.isArray(releases)) throw new Error("Unexpected response");

      const published = releases.filter((r) => r && !r.draft);
      if (published.length === 0) {
        lastSourceState = { mode: "error", repo: repoSlug };
        updateSourceBarText();
        return;
      }

      lastSourceState = { mode: "live", repo: repoSlug };
      updateSourceBarText();

      // Collect all assets across recent releases so desktop builds light up seamlessly
      const allAssets = published.flatMap((r) => (Array.isArray(r.assets) ? r.assets : []));
      activateDesktopButtons(allAssets);
      renderReleases(published);

      // Latest release containing an .apk asset
      let chosenRelease = published[0];
      let apkAsset = null;
      for (const rel of published) {
        const assets = Array.isArray(rel.assets) ? rel.assets : [];
        const match = assets.find(
          (a) =>
            String(a.name || "").toLowerCase().endsWith(".apk") &&
            isAllowedHttpsUrl(a.browser_download_url, ALLOWED_DOWNLOAD_HOSTS)
        );
        if (match) {
          chosenRelease = rel;
          apkAsset = match;
          break;
        }
      }

      const tag = String(chosenRelease.tag_name || cfg.currentVersion).trim();
      const ver = tag.replace(/^v/i, "");
      setText("heroVersionBadge", `v${ver} • Android APK`);
      setText("heroReleaseCount", `v${ver.split("-")[0]}`);
      setText("termVersion", `v${ver}`);
      setText("androidVersion", ver);
      setText("androidReleaseDate", formatDate(chosenRelease.published_at));
      setText("androidReleaseType", chosenRelease.prerelease ? "PRE-RELEASE" : "STABLE");
      setText("showcaseStatusChip", chosenRelease.prerelease ? "BETA" : "STABLE");
      setText("footerCopy", `© 2026 AetherDeckAi • v${ver}`);

      const relPageBtn = document.getElementById("androidReleasePageBtn");
      if (relPageBtn && isAllowedHttpsUrl(chosenRelease.html_url, ALLOWED_PAGE_HOSTS)) {
        relPageBtn.href = chosenRelease.html_url;
        relPageBtn.classList.remove("hidden");
      }

      if (apkAsset) {
        setText("androidFileName", apkAsset.name);
        setText("androidFileSize", formatBytes(apkAsset.size));
        const dlBtn = document.getElementById("androidDownloadBtn");
        const heroBtn = document.getElementById("heroDownloadBtn");
        if (dlBtn) {
          dlBtn.href = apkAsset.browser_download_url;
          dlBtn.removeAttribute("download");
          dlBtn.setAttribute("rel", "noopener noreferrer");
        }
        if (heroBtn) {
          heroBtn.href = apkAsset.browser_download_url;
          heroBtn.setAttribute("rel", "noopener noreferrer");
        }
      }

      // Extract SHA-256 from release notes if published by CI
      const shaMatch = String(chosenRelease.body || "").match(SHA256_RE);
      if (shaMatch) {
        setText("androidSha256", shaMatch[0].toLowerCase());
      }
    } catch {
      lastSourceState = { mode: "error", repo: repoSlug };
      updateSourceBarText();
    }
  }

  function wireEvents() {
    const langToggle = document.getElementById("langToggle");
    if (langToggle) {
      langToggle.addEventListener("click", () => {
        currentLang = currentLang === "th" ? "en" : "th";
        safeSetStorage(STORAGE_KEY_LANG, currentLang);
        applyTranslations();
      });
    }

    const menuToggle = document.getElementById("menuToggle");
    const navLinks = document.getElementById("navLinks");
    if (menuToggle && navLinks) {
      menuToggle.addEventListener("click", () => {
        const isOpen = navLinks.classList.toggle("open");
        menuToggle.setAttribute("aria-expanded", String(isOpen));
      });
      navLinks.querySelectorAll("a").forEach((a) => {
        a.addEventListener("click", () => {
          navLinks.classList.remove("open");
          menuToggle.setAttribute("aria-expanded", "false");
        });
      });
    }

    const copyBtn = document.getElementById("copyShaBtn");
    if (copyBtn) {
      copyBtn.addEventListener("click", async () => {
        const hash = (document.getElementById("androidSha256")?.textContent || "").trim();
        if (!hash) return;
        try {
          await navigator.clipboard.writeText(hash);
          showToast(t("copied"));
        } catch {
          showToast(hash.slice(0, 16) + "…");
        }
      });
    }

    const toggleFormBtn = document.getElementById("toggleRepoFormBtn");
    const repoForm = document.getElementById("repoConfigForm");
    const repoInput = document.getElementById("repoInput");
    const repoClearBtn = document.getElementById("repoClearBtn");

    if (toggleFormBtn && repoForm) {
      toggleFormBtn.addEventListener("click", () => {
        repoForm.classList.toggle("hidden");
        if (!repoForm.classList.contains("hidden") && repoInput) {
          repoInput.value = detectRepoSlug() || "";
          repoInput.focus();
        }
      });
    }

    if (repoForm && repoInput) {
      repoForm.addEventListener("submit", (e) => {
        e.preventDefault();
        const slug = normalizeRepoSlug(repoInput.value);
        if (!slug) {
          showToast(t("repoInvalid"));
          return;
        }
        safeSetStorage(STORAGE_KEY_REPO, slug);
        repoForm.classList.add("hidden");
        showToast(t("repoSaved"));
        loadGitHubReleases(slug);
      });
    }

    if (repoClearBtn) {
      repoClearBtn.addEventListener("click", () => {
        safeSetStorage(STORAGE_KEY_REPO, "");
        if (repoInput) repoInput.value = "";
        const openRepoBtn = document.getElementById("openGithubRepoBtn");
        if (openRepoBtn) openRepoBtn.classList.add("hidden");
        lastSourceState = { mode: "unconfigured", repo: "" };
        updateSourceBarText();
        applyFallbackRelease();
      });
    }
  }

  applyFallbackRelease();
  applyTranslations();
  wireEvents();

  const repoSlug = detectRepoSlug();
  if (repoSlug) {
    loadGitHubReleases(repoSlug);
  } else {
    lastSourceState = { mode: "unconfigured", repo: "" };
    updateSourceBarText();
    const note = document.getElementById("androidDownloadNote");
    if (note) note.textContent = t("androidNeedRepoNote");
  }
})();
