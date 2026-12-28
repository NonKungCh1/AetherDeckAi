let token = "";

function toast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.add("show");
  setTimeout(() => el.classList.remove("show"), 2600);
}

async function api(path, options = {}) {
  const headers = {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers || {})
  };
  const res = await fetch(path, { ...options, headers });
  const data = await res.json();
  if (!res.ok || data.ok === false) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data;
}

function renderStatus(data) {
  if (data.pairingToken) token = data.pairingToken;
  document.getElementById("pairingToken").textContent = token || "-";
  document.getElementById("accountEmail").value = data.accountEmail || "";
  document.getElementById("workspaceRoots").value = (data.workspaceRoots || []).join("\n");

  const ext = document.getElementById("extStatus");
  if (data.extensionConnected) {
    ext.textContent = `Extension: Connected (${data.extensionInfo?.browser || "Browser"})`;
    ext.className = "pill pill--on";
  } else {
    ext.textContent = "Extension: Disconnected";
    ext.className = "pill pill--off";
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
    btn.className = "btn btn--xs";
    btn.textContent = `เปิด ${app}`;
    btn.onclick = async () => {
      try {
        await api("/api/open-app", { method: "POST", body: JSON.stringify({ app }) });
        toast(`เปิดโปรแกรม ${app} แล้ว`);
        loadStatus();
      } catch (e) {
        toast(e.message);
      }
    };
    apps.appendChild(btn);
  });

  const logs = document.getElementById("auditLogs");
  logs.innerHTML = "";
  (data.auditLogs || []).slice(0, 25).forEach((l) => {
    const div = document.createElement("div");
    div.className = `log-item${l.ok ? "" : " err"}`;
    div.textContent = `[${l.at.slice(11, 19)}] ${l.action}: ${l.detail}`;
    logs.appendChild(div);
  });
}

async function loadStatus() {
  try {
    const data = token ? await api("/api/status") : await (await fetch("/api/local-bootstrap")).json();
    if (!data.ok) throw new Error(data.error || "Failed to load status");
    renderStatus(data);
  } catch (e) {
    toast(e.message);
  }
}

document.getElementById("refreshBtn").onclick = loadStatus;
document.getElementById("copyTokenBtn").onclick = () => {
  navigator.clipboard?.writeText(token);
  toast("คัดลอก Pairing Token แล้ว");
};

document.getElementById("saveAccountBtn").onclick = async () => {
  try {
    const accountEmail = document.getElementById("accountEmail").value.trim();
    const workspaceRoots = document.getElementById("workspaceRoots").value
      .split("\n")
      .map((s) => s.trim())
      .filter(Boolean);
    await api("/api/account", { method: "POST", body: JSON.stringify({ accountEmail, workspaceRoots }) });
    toast("บันทึกการตั้งค่าแล้ว");
    loadStatus();
  } catch (e) {
    toast(e.message);
  }
};

document.getElementById("rotateTokenBtn").onclick = async () => {
  try {
    const res = await api("/api/token/rotate", { method: "POST" });
    token = res.pairingToken;
    toast("สร้าง Token ใหม่แล้ว — อย่าลืมอัปเดตในมือถือและส่วนเสริม");
    loadStatus();
  } catch (e) {
    toast(e.message);
  }
};

document.getElementById("searchFilesBtn").onclick = async () => {
  try {
    const q = encodeURIComponent(document.getElementById("fileQuery").value.trim());
    const data = await api(`/api/files/search?q=${q}`);
    const list = document.getElementById("fileResults");
    list.innerHTML = "";
    data.files.forEach((f) => {
      const btn = document.createElement("button");
      btn.className = "file-item";
      btn.textContent = `${f.name} — ${f.path}`;
      btn.onclick = async () => {
        try {
          const read = await api(`/api/files/read?path=${encodeURIComponent(f.path)}`);
          document.getElementById("editorPath").value = read.path;
          document.getElementById("editorContent").value = read.content;
        } catch (err) {
          toast(err.message);
        }
      };
      list.appendChild(btn);
    });
    toast(`พบ ${data.count} ไฟล์`);
  } catch (e) {
    toast(e.message);
  }
};

document.getElementById("saveFileBtn").onclick = async () => {
  try {
    const filePath = document.getElementById("editorPath").value.trim();
    const content = document.getElementById("editorContent").value;
    await api("/api/files/write", { method: "POST", body: JSON.stringify({ path: filePath, content }) });
    toast("บันทึกไฟล์เรียบร้อยแล้ว");
    loadStatus();
  } catch (e) {
    toast(e.message);
  }
};

document.getElementById("openUrlBtn").onclick = async () => {
  try {
    const url = document.getElementById("urlInput").value.trim();
    const data = await api("/api/open-url", { method: "POST", body: JSON.stringify({ url }) });
    document.getElementById("browserResult").textContent = JSON.stringify(data, null, 2);
    toast(`เปิดเว็บผ่าน ${data.via}`);
    loadStatus();
  } catch (e) {
    toast(e.message);
  }
};

async function runBrowser(payload) {
  try {
    const data = await api("/api/browser/command", { method: "POST", body: JSON.stringify(payload) });
    document.getElementById("browserResult").textContent = JSON.stringify(data.result, null, 2);
    loadStatus();
  } catch (e) {
    document.getElementById("browserResult").textContent = "Error: " + e.message;
    toast(e.message);
  }
}

document.getElementById("readPageBtn").onclick = () => runBrowser({ action: "read_page" });
document.getElementById("listTabsBtn").onclick = () => runBrowser({ action: "list_tabs" });
document.getElementById("scrollDownBtn").onclick = () => runBrowser({ action: "scroll", direction: "down" });

loadStatus();
setInterval(loadStatus, 5000);
