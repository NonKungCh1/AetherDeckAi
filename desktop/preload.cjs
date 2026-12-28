const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("aetherDesktop", {
  isElectron: true,
  invoke: (action, payload) => ipcRenderer.invoke("desktop:invoke", action, payload),
  pickFolder: () => ipcRenderer.invoke("desktop:pickFolder"),
  quit: () => ipcRenderer.invoke("desktop:quit")
});
