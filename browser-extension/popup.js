async function load() {
  const s = await chrome.storage.local.get({
    bridgeUrl: "http://127.0.0.1:4789",
    pairingToken: "",
    enabled: true,
    lastStatus: "Disconnected"
  });
  document.getElementById("bridgeUrl").value = s.bridgeUrl;
  document.getElementById("pairingToken").value = s.pairingToken;
  document.getElementById("enabled").checked = s.enabled;
  document.getElementById("status").textContent = `สถานะ: ${s.lastStatus}`;
}

document.getElementById("saveBtn").onclick = async () => {
  const bridgeUrl = document.getElementById("bridgeUrl").value.trim() || "http://127.0.0.1:4789";
  const pairingToken = document.getElementById("pairingToken").value.trim();
  const enabled = document.getElementById("enabled").checked;
  await chrome.storage.local.set({ bridgeUrl, pairingToken, enabled });
  document.getElementById("status").textContent = "บันทึกแล้ว — กำลังเชื่อมต่อ...";
};

chrome.storage.onChanged.addListener(load);
load();
