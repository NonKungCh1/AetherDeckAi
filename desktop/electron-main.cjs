const { app, BrowserWindow, ipcMain, dialog, Menu } = require("electron");
const path = require("node:path");
const { pathToFileURL } = require("node:url");

let mainWindow = null;
let bridgeServer = null;
let desktopCore = null;

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
  process.exit(0);
}

app.on("second-instance", () => {
  if (mainWindow) {
    if (mainWindow.isMinimized()) mainWindow.restore();
    mainWindow.focus();
  }
});

async function loadCore() {
  const coreUrl = pathToFileURL(path.join(__dirname, "server.mjs")).href;
  desktopCore = await import(coreUrl);
  bridgeServer = desktopCore.startApiBridge();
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
  mainWindow = new BrowserWindow({
    width: 1280,
    height: 840,
    minWidth: 960,
    minHeight: 620,
    backgroundColor: "#080b10",
    title: "AetherDeckAi Desktop",
    icon: path.join(__dirname, "assets", "icon.png"),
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
  });

  // Load UI directly from local app bundle (NO WebApp server, NO browser)
  mainWindow.loadFile(path.join(__dirname, "public", "index.html"));

  mainWindow.on("closed", () => {
    mainWindow = null;
  });
}

app.whenReady().then(async () => {
  await loadCore();
  registerIpc();
  createWindow();

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("before-quit", () => {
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
