const DEFAULT_BRIDGE = "http://127.0.0.1:4789";
const EXT_VERSION = "1.0.0-bata";

let pollTimer = null;

async function getSettings() {
  const data = await chrome.storage.local.get({
    bridgeUrl: DEFAULT_BRIDGE,
    pairingToken: "",
    enabled: true,
    lastStatus: "Disconnected"
  });
  return data;
}

async function executeCommand(cmd) {
  const action = cmd.action;
  if (action === "open_tab") {
    const raw = String(cmd.url || "");
    if (!raw.startsWith("http://") && !raw.startsWith("https://")) {
      throw new Error("Only http:// and https:// URLs allowed");
    }
    const tab = await chrome.tabs.create({ url: raw, active: true });
    return { tabId: tab.id, url: raw, title: tab.title || "" };
  }
  if (action === "list_tabs") {
    const tabs = await chrome.tabs.query({});
    return tabs.slice(0, 30).map((t) => ({ id: t.id, title: t.title, url: t.url, active: t.active }));
  }
  if (action === "switch_tab") {
    const id = Number(cmd.tabId);
    const tab = await chrome.tabs.update(id, { active: true });
    return { tabId: tab.id, title: tab.title, url: tab.url };
  }
  const [activeTab] = await chrome.tabs.query({ active: true, currentWindow: true });
  if (!activeTab?.id) throw new Error("No active browser tab found");

  if (action === "reload") {
    await chrome.tabs.reload(activeTab.id);
    return { reloaded: true, url: activeTab.url };
  }
  if (action === "back") {
    await chrome.tabs.goBack(activeTab.id);
    return { back: true };
  }
  if (action === "forward") {
    await chrome.tabs.goForward(activeTab.id);
    return { forward: true };
  }

  // DOM actions delegated to content script
  const resp = await chrome.tabs.sendMessage(activeTab.id, cmd);
  if (!resp?.ok) throw new Error(resp?.error || "Content script failed");
  return resp.result;
}

async function pollOnce() {
  const s = await getSettings();
  if (!s.enabled || !s.pairingToken) {
    await chrome.storage.local.set({ lastStatus: s.enabled ? "Need Token" : "Paused" });
    return;
  }
  const base = s.bridgeUrl.replace(/\/+$/, "");
  try {
    const res = await fetch(`${base}/api/extension/poll?browser=ChromeEdge`, {
      headers: {
        Authorization: `Bearer ${s.pairingToken}`,
        "X-Extension-Version": EXT_VERSION
      }
    });
    if (!res.ok) {
      await chrome.storage.local.set({ lastStatus: `Error HTTP ${res.status}` });
      return;
    }
    await chrome.storage.local.set({ lastStatus: "Connected" });
    const data = await res.json();
    if (data.command) {
      let ok = true;
      let result = null;
      let error = "";
      try {
        result = await executeCommand(data.command);
      } catch (e) {
        ok = false;
        error = e.message || "Command failed";
      }
      await fetch(`${base}/api/extension/result`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${s.pairingToken}`
        },
        body: JSON.stringify({ id: data.command.id, ok, result, error })
      });
    }
  } catch {
    await chrome.storage.local.set({ lastStatus: "Desktop Offline" });
  }
}

function startPolling() {
  if (pollTimer) clearInterval(pollTimer);
  pollTimer = setInterval(pollOnce, 1800);
  pollOnce();
}

chrome.runtime.onInstalled.addListener(() => {
  chrome.alarms.create("aetherdeck_keepalive", { periodInMinutes: 1 });
  startPolling();
});
chrome.runtime.onStartup.addListener(startPolling);
chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === "aetherdeck_keepalive") pollOnce();
});
chrome.storage.onChanged.addListener(() => startPolling());
startPolling();
