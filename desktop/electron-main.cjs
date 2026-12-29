const { app, BrowserWindow, ipcMain, dialog, Menu } = require("electron");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { pathToFileURL } = require("node:url");

const LOG_DIR = path.join(os.homedir(), ".aetherdeck");
const STARTUP_LOG = path.join(LOG_DIR, "startup.log");

function logStartup(message) {
  const line = `[${new Date().toISOString()}] ${message}\n`;
  try {
    fs.mkdirSync(LOG_DIR, { recursive: true });
    if (fs.existsSync(STARTUP_LOG) && fs.statSync(STARTUP_LOG).size > 256 * 1024) {
      fs.writeFileSync(STARTUP_LOG, "", "utf8");
    }
    fs.appendFileSync(STARTUP_LOG, line, "utf8");
  } catch {
    // ignore logging failure
  }
}

function showFatalError(title, err) {
  const detail = err && err.stack ? err.stack : String(err || "Unknown error");
  logStartup(`FATAL: ${title} -> ${detail}`);
  try {
    dialog.showErrorBox(
      title || "AetherDeckAi Desktop Error",
      `${String(err && err.message ? err.message : err)}\n\nLog file:\n${STARTUP_LOG}`
    );
  } catch {
    // ignore if dialog unavailable
  }
}

process.on("uncaughtException", (err) => {
  showFatalError("AetherDeckAi Desktop — Unexpected Error", err);
});

process.on("unhandledRejection", (reason) => {
  showFatalError("AetherDeckAi Desktop — Startup Error", reason);
});

let mainWindow = null;
let bridgeServer = null;
let desktopCore = null;
let showFallbackTimer = null;

if (process.platform === "win32") {
  try {
    app.setAppUserModelId("com.aistudio.aetherdeckai.desktop");
  } catch {
    // ignore
  }
}

logStartup(`Booting AetherDeckAi Desktop (packaged=${app.isPackaged}, platform=${process.platform}, electron=${process.versions.electron}, node=${process.versions.node})`);

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  logStartup("Another instance already holds the single-instance lock; exiting.");
  app.quit();
  process.exit(0);
}

app.on("second-instance", () => {
  logStartup("second-instance event received.");
  if (mainWindow) {
    if (mainWindow.isMinimized()) mainWindow.restore();
    if (!mainWindow.isVisible()) mainWindow.show();
    mainWindow.focus();
  } else if (app.isReady()) {
    createWindow();
  }
});

function resolveCoreServerPath() {
  const unpacked = path.join(process.resourcesPath || "", "app.asar.unpacked", "server.mjs");
  if (app.isPackaged && process.resourcesPath && fs.existsSync(unpacked)) {
    return unpacked;
  }
  return path.join(__dirname, "server.mjs");
}

async function loadCore() {
  const corePath = resolveCoreServerPath();
  logStartup(`Loading core module: ${corePath}`);
  try {
    desktopCore = await import(pathToFileURL(corePath).href);
  } catch (primaryErr) {
    const fallbackPath = path.join(__dirname, "server.mjs");
    if (fallbackPath !== corePath) {
      logStartup(`Primary core load failed (${primaryErr.message}); trying fallback: ${fallbackPath}`);
      desktopCore = await import(pathToFileURL(fallbackPath).href);
    } else {
      throw primaryErr;
    }
  }
  try {
    bridgeServer = desktopCore.startApiBridge();
    logStartup("Core API bridge started.");
  } catch (bridgeErr) {
    logStartup(`API bridge warning: ${bridgeErr && bridgeErr.message ? bridgeErr.message : bridgeErr}`);
  }
}

function registerIpc() {
  ipcMain.handle("desktop:invoke", async (_event, action, payload) => {
    if (!desktopCore) throw new Error("Desktop core is not initialized yet");
    return desktopCore.handleLocalCall(String(action || ""), payload || {});
  });

  ipcMain.handle("desktop:pickFolder", async () => {
    const result = await dialog.showOpenDialog(mainWindow, {
      title: "เลือกโฟลเดอร์โปรเจกต์สำหรับ AetherDeckAi Desktop",
      properties: ["openDirectory", "createDirectory"]
    });
    if (result.canceled || !result.filePaths || result.filePaths.length === 0) {
      return { ok: true, path: "" };
    }
    return desktopCore.addWorkspaceRoot(result.filePaths[0]);
  });

  ipcMain.handle("desktop:pickSkillFile", async () => {
    const result = await dialog.showOpenDialog(mainWindow, {
      title: "เลือกไฟล์ Skill (.md)",
      properties: ["openFile"],
      filters: [{ name: "Markdown Skill", extensions: ["md", "txt"] }]
    });
    if (result.canceled || !result.filePaths || result.filePaths.length === 0) {
      return { ok: true, canceled: true };
    }
    return desktopCore.importSkillFromFile(result.filePaths[0]);
  });

  ipcMain.handle("desktop:toggleMaximize", () => {
    if (!mainWindow) return { ok: false };
    if (mainWindow.isMaximized()) mainWindow.unmaximize();
    else mainWindow.maximize();
    return { ok: true, maximized: mainWindow.isMaximized() };
  });

  ipcMain.handle("desktop:quit", () => {
    app.quit();
    return { ok: true };
  });
}

function createWindow() {
  Menu.setApplicationMenu(null);
  const iconPath = path.join(__dirname, "assets", "icon.png");
  const winOpts = {
    width: 1280,
    height: 840,
    minWidth: 960,
    minHeight: 620,
    show: false,
    backgroundColor: "#080b10",
    title: "AetherDeckAi Desktop",
    autoHideMenuBar: true,
    titleBarStyle: process.platform === "win32" ? "hidden" : "default",
    ...(process.platform === "win32"
      ? {
          titleBarOverlay: {
            color: "#0e131b",
            symbolColor: "#e6edf7",
            height: 42
          }
        }
      : {}),
    webPreferences: {
      preload: path.join(__dirname, "preload.cjs"),
      contextIsolation: true,
      nodeIntegration: false,
      spellcheck: false
    }
  };
  if (fs.existsSync(iconPath)) {
    winOpts.icon = iconPath;
  }

  mainWindow = new BrowserWindow(winOpts);

  const revealWindow = () => {
    if (showFallbackTimer) {
      clearTimeout(showFallbackTimer);
      showFallbackTimer = null;
    }
    if (mainWindow && !mainWindow.isDestroyed() && !mainWindow.isVisible()) {
      mainWindow.show();
      mainWindow.focus();
    }
  };

  mainWindow.once("ready-to-show", () => {
    logStartup("Window ready-to-show.");
    revealWindow();
  });

  showFallbackTimer = setTimeout(() => {
    logStartup("Safety fallback revealing window.");
    revealWindow();
  }, 1800);

  mainWindow.webContents.on("did-fail-load", (_ev, errorCode, errorDesc, validatedUrl) => {
    logStartup(`did-fail-load (${errorCode}): ${errorDesc} @ ${validatedUrl}`);
    revealWindow();
    if (errorCode !== -3) {
      showFatalError("โหลดหน้าจอ AetherDeckAi ไม่สำเร็จ", new Error(`${errorDesc} (${errorCode})\n${validatedUrl}`));
    }
  });

  mainWindow.webContents.on("render-process-gone", (_ev, details) => {
    logStartup(`render-process-gone: ${JSON.stringify(details)}`);
    if (details && details.reason !== "clean-exit") {
      showFatalError("หน้าต่างโปรแกรมหยุดทำงาน", new Error(`Renderer exited: ${details.reason} (code ${details.exitCode})`));
    }
  });

  const htmlPath = path.join(__dirname, "public", "index.html");
  logStartup(`Loading UI bundle: ${htmlPath}`);
  mainWindow.loadFile(htmlPath).catch((err) => {
    revealWindow();
    showFatalError("เปิดไฟล์หน้าจอหลักไม่สำเร็จ", err);
  });

  mainWindow.on("closed", () => {
    if (showFallbackTimer) {
      clearTimeout(showFallbackTimer);
      showFallbackTimer = null;
    }
    mainWindow = null;
  });
}

app.whenReady().then(async () => {
  try {
    registerIpc();
    await loadCore();
  } catch (err) {
    showFatalError("เริ่มระบบหลังบ้าน AetherDeckAi ไม่สำเร็จ", err);
  }
  try {
    createWindow();
  } catch (err) {
    showFatalError("สร้างหน้าต่าง AetherDeckAi ไม่สำเร็จ", err);
    app.quit();
  }

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
}).catch((err) => {
  showFatalError("AetherDeckAi Desktop Startup Failed", err);
  app.quit();
});

app.on("before-quit", () => {
  if (desktopCore && typeof desktopCore.stopRemoteTunnel === "function") {
    try { desktopCore.stopRemoteTunnel(); } catch { /* ignore */ }
  }
  if (bridgeServer) {
    try {
      bridgeServer.close();
    } catch {
      // ignore close errors
    }
  }
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") {
    app.quit();
  }
});
