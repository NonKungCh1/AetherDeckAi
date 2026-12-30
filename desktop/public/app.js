(function () {
  "use strict";

  const bridge = window.aetherDesktop || {
    isElectron: false,
    invoke: async () => { throw new Error("Electron IPC bridge unavailable"); },
    pickFolder: async () => ({ ok: false, path: "" }),
    pickSkillFile: async () => ({ ok: false, canceled: true }),
    toggleMaximize: async () => ({ ok: false }),
    quit: async () => ({ ok: false })
  };

  const state = {
    view: "chat",
    navHistory: ["chat"],
    navIndex: 0,
    status: {
      displayName: "",
      accountEmail: "",
      auth: { loggedIn: false, email: "", displayName: "", accountCount: 0 },
      syncedProviders: [],
      syncedModelCount: 0,
      syncedAt: 0,
      workspaceRoots: [],
      lanUrls: [],
      pairingToken: "",
      extensionConnected: false,
      activeMcpCount: 0,
      activeSkillCount: 0,
      auditLogs: []
    },
    aiConfig: { provider: "ollama", baseUrl: "http://127.0.0.1:11434", model: "qwen2.5-coder:7b", hasApiKey: false, apiKeyPreview: "" },
    liveModels: [],
    modelSearch: "",
    modelFreeOnly: false,
    authMode: "login",
    conversations: [],
    activeConvId: null,
    messages: [],
    showAllConvs: false,
    convSearch: "",
    sending: false,
    attachedFile: null,
    editorTabs: [],
    activeTabPath: "",
    expandedDirs: new Set()
  };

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

  function el(tag, className, text) {
    const n = document.createElement(tag);
    if (className) n.className = className;
    if (text !== undefined && text !== null) n.textContent = String(text);
    return n;
  }

  let toastTimer = null;
  function toast(msg, isError = false) {
    const banner = document.getElementById("toastBanner");
    banner.textContent = String(msg || "");
    banner.classList.toggle("error", Boolean(isError));
    banner.classList.remove("hidden");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => banner.classList.add("hidden"), 3400);
  }

  function relativeTime(ts) {
    const diff = Math.max(0, Date.now() - Number(ts || 0));
    const min = Math.floor(diff / 60000);
    if (min < 1) return "now";
    if (min < 60) return `${min}m`;
    const hr = Math.floor(min / 60);
    if (hr < 24) return `${hr}h`;
    return `${Math.floor(hr / 24)}d`;
  }

  function getGreetingName() {
    if (state.status.displayName && state.status.displayName.trim()) return state.status.displayName.trim();
    if (state.status.accountEmail && state.status.accountEmail.includes("@")) {
      return state.status.accountEmail.split("@")[0];
    }
    return "there";
  }

  const plugins = window.AetherPlugins.createPluginsController({
    invoke: bridge.invoke,
    pickSkillFile: bridge.pickSkillFile,
    toast,
    onCountsChanged: ({ activeMcpCount, activeSkillCount }) => {
      state.status.activeMcpCount = activeMcpCount;
      state.status.activeSkillCount = activeSkillCount;
      renderBadges();
    }
  });

  function renderBadges() {
    const total = (state.status.activeMcpCount || 0) + (state.status.activeSkillCount || 0);
    const navBadge = document.getElementById("pluginsActiveBadge");
    navBadge.textContent = String(total);
    navBadge.classList.toggle("hidden", total === 0);

    const chip = document.getElementById("composerPluginChip");
    if (total > 0) {
      chip.textContent = `MCP ${state.status.activeMcpCount || 0} · Skill ${state.status.activeSkillCount || 0}`;
      chip.classList.remove("hidden");
    } else {
      chip.classList.add("hidden");
    }

    const extConnected = Boolean(state.status.extensionConnected);
    const browserBtn = document.getElementById("browserToggleBtn");
    browserBtn.classList.toggle("connected", extConnected);

    const topPill = document.getElementById("topStatusPill");
    topPill.textContent = extConnected ? "Extension Connected" : "Local Ready";
    topPill.classList.toggle("online", extConnected);

    const dot = document.getElementById("settingsDot");
    const aiReady = state.aiConfig.provider === "ollama" || state.aiConfig.hasApiKey;
    dot.classList.toggle("ready", aiReady);
  }

  function setAvatarContent(avatarEl, name, pictureUrl) {
    avatarEl.textContent = "";
    if (pictureUrl && /^https:\/\/[a-z0-9.-]*googleusercontent\.com\//i.test(pictureUrl)) {
      const img = document.createElement("img");
      img.src = pictureUrl;
      img.alt = name || "Avatar";
      img.referrerPolicy = "no-referrer";
      avatarEl.appendChild(img);
    } else {
      avatarEl.textContent = (name || "?").charAt(0).toUpperCase();
    }
  }

  function renderAuthButton() {
    const auth = state.status.auth || {};
    const labelEl = document.getElementById("authSidebarLabel");
    const avatarEl = document.getElementById("authAvatar");
    if (!labelEl || !avatarEl) return;
    if (auth.loggedIn) {
      const name = auth.displayName || auth.email.split("@")[0] || "Account";
      labelEl.textContent = name;
      setAvatarContent(avatarEl, name, auth.picture);
    } else {
      labelEl.textContent = "Sign In / Google";
      setAvatarContent(avatarEl, "?", "");
    }
  }

  function renderWelcome() {
    document.getElementById("welcomeTitle").textContent = `Welcome back, ${getGreetingName()}. Where should we pick up?`;
    const label = `${(state.aiConfig.provider || "ollama").toUpperCase()} · ${state.aiConfig.model || "No model"}`;
    document.getElementById("modelSelectorLabel").textContent = label;
    renderAuthButton();
  }

  function isLikelyFree(modelId, provider) {
    const low = String(modelId || "").toLowerCase();
    if (provider === "ollama") return true;
    if (low.includes(":free") || low.includes("(free)") || low.endsWith("-free") || low === "big-pickle") return true;
    if ((provider === "gemini" || provider === "antigravity") && (low.includes("flash") || low.includes("gemma"))) return true;
    if (provider === "groq" && (low.includes("llama") || low.includes("gemma") || low.includes("qwen") || low.includes("mixtral"))) return true;
    return false;
  }

  function renderModelPicker() {
    const listEl = document.getElementById("modelPickerList");
    const freeBtn = document.getElementById("modelFreeFilterBtn");
    const hintEl = document.getElementById("modelPopoverHint");
    if (!listEl) return;
    freeBtn.classList.toggle("active", state.modelFreeOnly);
    listEl.textContent = "";

    const q = state.modelSearch.trim().toLowerCase();
    let totalShown = 0;

    function addOption(labelText, isFree, isActive, onSelect) {
      const btn = el("button", "model-option-btn" + (isActive ? " active" : ""));
      btn.type = "button";
      btn.appendChild(el("span", "model-option-name", labelText));
      if (isFree) btn.appendChild(el("span", "free-badge", "FREE"));
      btn.addEventListener("click", onSelect);
      listEl.appendChild(btn);
      totalShown++;
    }

    const syncedProviders = Array.isArray(state.status.syncedProviders) ? state.status.syncedProviders : [];
    syncedProviders.forEach((p) => {
      const details = Array.isArray(p.modelDetails) && p.modelDetails.length > 0
        ? p.modelDetails
        : (p.models || []).map((id) => ({ id, isFree: isLikelyFree(id, p.providerType) }));
      const filtered = details.filter((m) => {
        if (state.modelFreeOnly && !m.isFree) return false;
        if (q && !`${p.name} ${p.providerType} ${m.id}`.toLowerCase().includes(q)) return false;
        return true;
      });
      if (filtered.length === 0) return;
      listEl.appendChild(el("div", "model-group-label", `มือถือ · ${p.name} (${filtered.length})`));
      filtered.forEach((m) => {
        const isActive = state.aiConfig.provider === p.providerType && state.aiConfig.model === m.id;
        addOption(m.id, m.isFree, isActive, async () => {
          try {
            const res = await bridge.invoke("ai:selectModel", { providerId: p.id, provider: p.providerType, baseUrl: p.baseUrl, model: m.id });
            state.status = res.status || state.status;
            state.aiConfig = { provider: res.provider, baseUrl: res.baseUrl, model: res.model, hasApiKey: res.hasApiKey, apiKeyPreview: res.apiKeyPreview };
            document.getElementById("modelPickerPopover").classList.add("hidden");
            renderBadges();
            renderWelcome();
            toast(`เปลี่ยนเป็น ${p.name} · ${m.id}`);
          } catch (err) {
            toast(err.message, true);
          }
        });
      });
    });

    const liveFiltered = (state.liveModels || []).filter((m) => {
      if (state.modelFreeOnly && !m.isFree) return false;
      if (q && !m.id.toLowerCase().includes(q)) return false;
      return true;
    });
    if (liveFiltered.length > 0) {
      listEl.appendChild(el("div", "model-group-label", `API Key ล่าสุด (${state.aiConfig.provider.toUpperCase()} · ${liveFiltered.length})`));
      liveFiltered.forEach((m) => {
        const isActive = state.aiConfig.model === m.id;
        addOption(m.id, m.isFree, isActive, async () => {
          try {
            const res = await bridge.invoke("ai:selectModel", { provider: state.aiConfig.provider, baseUrl: state.aiConfig.baseUrl, model: m.id });
            state.status = res.status || state.status;
            state.aiConfig = { provider: res.provider, baseUrl: res.baseUrl, model: res.model, hasApiKey: res.hasApiKey, apiKeyPreview: res.apiKeyPreview };
            document.getElementById("modelPickerPopover").classList.add("hidden");
            renderBadges();
            renderWelcome();
            toast(`เปลี่ยนเป็น ${m.id}`);
          } catch (err) {
            toast(err.message, true);
          }
        });
      });
    }

    const catalogProviders = Array.isArray(state.status.catalogProviders) ? state.status.catalogProviders : [];
    catalogProviders.forEach((p) => {
      const details = Array.isArray(p.modelDetails) && p.modelDetails.length > 0
        ? p.modelDetails
        : (p.models || []).map((id) => ({ id, isFree: isLikelyFree(id, p.providerType) }));
      const filtered = details.filter((m) => {
        if (state.modelFreeOnly && !m.isFree) return false;
        if (q && !`${p.name} ${p.providerType} ${m.id}`.toLowerCase().includes(q)) return false;
        return true;
      });
      if (filtered.length === 0) return;
      listEl.appendChild(el("div", "model-group-label", `${p.name} (${filtered.length})`));
      filtered.forEach((m) => {
        const isActive = state.aiConfig.provider === p.providerType && state.aiConfig.model === m.id;
        addOption(m.id, m.isFree, isActive, async () => {
          try {
            const res = await bridge.invoke("ai:selectModel", { providerId: p.id, provider: p.providerType, baseUrl: p.baseUrl, model: m.id });
            state.status = res.status || state.status;
            state.aiConfig = { provider: res.provider, baseUrl: res.baseUrl, model: res.model, hasApiKey: res.hasApiKey, apiKeyPreview: res.apiKeyPreview };
            document.getElementById("modelPickerPopover").classList.add("hidden");
            renderBadges();
            renderWelcome();
            toast(`เปลี่ยนเป็น ${p.name} · ${m.id}`);
          } catch (err) {
            toast(err.message, true);
          }
        });
      });
    });

    if (totalShown === 0) {
      listEl.appendChild(el("div", "conv-empty", "ไม่พบโมเดลที่ค้นหา — กด ↻ เพื่อดึงจาก API Key หรือกด Sync จากแอปมือถือ"));
    }
    hintEl.textContent = `ซิงก์จากมือถือ ${state.status.syncedModelCount || 0} โมเดล`;
  }

  function openAuthModal(defaultMode = "login") {
    state.authMode = defaultMode;
    document.getElementById("authModal").classList.remove("hidden");
    renderAuthModal();
  }

  function renderAuthModal() {
    const auth = state.status.auth || {};
    const tabsWrap = document.getElementById("authTabsWrap");
    const formPane = document.getElementById("authFormPane");
    const signedPane = document.getElementById("authSignedInPane");
    const errEl = document.getElementById("authErrorText");
    errEl.classList.add("hidden");
    errEl.textContent = "";

    if (auth.loggedIn) {
      tabsWrap.classList.add("hidden");
      formPane.classList.add("hidden");
      signedPane.classList.remove("hidden");
      const name = auth.displayName || auth.email.split("@")[0] || "User";
      document.getElementById("authSignedInName").textContent = name;
      document.getElementById("authSignedInEmail").textContent = auth.email;
      setAvatarContent(document.getElementById("authSignedInAvatar"), name, auth.picture);
      const badge = document.getElementById("authSignedInProviderBadge");
      if (badge) {
        badge.textContent = auth.provider === "google"
          ? (auth.googleMode === "firebase" ? "Google Account (Firebase)" : "Google Account")
          : "Email Account";
      }
      return;
    }

    tabsWrap.classList.remove("hidden");
    formPane.classList.remove("hidden");
    signedPane.classList.add("hidden");
    const isReg = state.authMode === "register";
    document.getElementById("authTabLogin").classList.toggle("active", !isReg);
    document.getElementById("authTabRegister").classList.toggle("active", isReg);
    document.getElementById("authDisplayNameField").classList.toggle("hidden", !isReg);
    document.getElementById("authSubmitBtn").textContent = isReg ? "สมัครสมาชิกด้วยอีเมล" : "เข้าสู่ระบบด้วยอีเมล";
    document.getElementById("authPasswordInput").setAttribute("autocomplete", isReg ? "new-password" : "current-password");

    const cidInput = document.getElementById("googleClientIdInput");
    if (cidInput && !cidInput.value && auth.googleClientId) cidInput.value = auth.googleClientId;

    const isPending = auth.googleStatus === "pending";
    document.getElementById("authGooglePendingBox").classList.toggle("hidden", !isPending);
    document.getElementById("authGoogleBtn").disabled = isPending;
    document.getElementById("authGoogleBtnLabel").textContent = isPending
      ? "กำลังรอยืนยันในเบราว์เซอร์..."
      : "ดำเนินการต่อด้วย Google";

    if (auth.googleStatus === "error" && auth.googleError) {
      errEl.textContent = auth.googleError;
      errEl.classList.remove("hidden");
    }
  }

  function renderProjectSelector() {
    const select = document.getElementById("composerProjectSelect");
    const prev = select.value;
    select.textContent = "";
    select.appendChild(new Option("No Project", ""));
    (state.status.workspaceRoots || []).forEach((root) => {
      const parts = root.replace(/[\\/]+$/, "").split(/[\\/]/);
      const name = parts[parts.length - 1] || root;
      select.appendChild(new Option(name, root));
    });
    select.appendChild(new Option("+ Open Folder...", "__add__"));
    if (prev && (state.status.workspaceRoots || []).includes(prev)) select.value = prev;
  }

  function setView(viewName, pushHistory = true) {
    state.view = viewName;
    if (pushHistory && state.navHistory[state.navIndex] !== viewName) {
      state.navHistory = state.navHistory.slice(0, state.navIndex + 1);
      state.navHistory.push(viewName);
      state.navIndex = state.navHistory.length - 1;
    }
    const map = { chat: "viewChat", plugins: "viewPlugins", automations: "viewAutomations", editor: "viewEditor" };
    Object.entries(map).forEach(([k, id]) => {
      document.getElementById(id).classList.toggle("active", k === viewName);
    });
    document.getElementById("navAutomationsBtn").classList.toggle("active", viewName === "automations");
    document.getElementById("navPluginsBtn").classList.toggle("active", viewName === "plugins");
    document.getElementById("composerModeSelect").value = viewName === "editor" ? "editor" : "computer";

    if (viewName === "plugins") plugins.refresh().catch((e) => toast(e.message, true));
    if (viewName === "editor") loadFileTree().catch((e) => toast(e.message, true));
  }

  function renderConversations() {
    const list = document.getElementById("conversationList");
    const moreBtn = document.getElementById("toggleMoreConvsBtn");
    list.textContent = "";
    const q = state.convSearch.trim().toLowerCase();
    const filtered = state.conversations.filter((c) => !q || String(c.title || "").toLowerCase().includes(q));
    if (filtered.length === 0) {
      list.appendChild(el("div", "conv-empty", q ? "No matching chats" : "No conversations yet"));
      moreBtn.classList.add("hidden");
      return;
    }
    const limit = state.showAllConvs ? filtered.length : 7;
    filtered.slice(0, limit).forEach((conv) => {
      const row = el("div", "conv-item" + (conv.id === state.activeConvId ? " active" : ""));
      row.appendChild(el("span", "conv-title", conv.title || "New Conversation"));
      row.appendChild(el("span", "conv-time", relativeTime(conv.updatedAt)));
      const del = el("button", "conv-del", "×");
      del.title = "Delete conversation";
      del.addEventListener("click", async (ev) => {
        ev.stopPropagation();
        const res = await bridge.invoke("conversations:delete", { id: conv.id });
        state.conversations = res.conversations || [];
        if (state.activeConvId === conv.id) startNewConversation();
        renderConversations();
      });
      row.appendChild(del);
      row.addEventListener("click", () => {
        state.activeConvId = conv.id;
        state.messages = Array.isArray(conv.messages) ? conv.messages.slice() : [];
        setView("chat");
        renderMessages();
        renderConversations();
      });
      list.appendChild(row);
    });
    if (filtered.length > 7) {
      moreBtn.classList.remove("hidden");
      moreBtn.textContent = state.showAllConvs ? "Show Less" : `Show More (${filtered.length - 7})`;
    } else {
      moreBtn.classList.add("hidden");
    }
  }

  function renderAttachments() {
    const wrap = document.getElementById("composerAttachments");
    wrap.textContent = "";
    if (!state.attachedFile) {
      wrap.classList.add("hidden");
      return;
    }
    wrap.classList.remove("hidden");
    const chip = el("span", "attach-chip", `📄 ${state.attachedFile.name}`);
    const rm = el("button", "", "×");
    rm.addEventListener("click", () => { state.attachedFile = null; renderAttachments(); });
    chip.appendChild(rm);
    wrap.appendChild(chip);
  }

  function createHistoryClockIcon() {
    const svgNS = "http://www.w3.org/2000/svg";
    const svg = document.createElementNS(svgNS, "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("width", "13");
    svg.setAttribute("height", "13");
    svg.setAttribute("fill", "none");
    svg.setAttribute("stroke", "currentColor");
    svg.setAttribute("stroke-width", "1.9");
    svg.setAttribute("stroke-linecap", "round");
    svg.setAttribute("stroke-linejoin", "round");
    svg.setAttribute("aria-hidden", "true");
    const p1 = document.createElementNS(svgNS, "path");
    p1.setAttribute("d", "M3 12a9 9 0 1 0 3-6.7L3 8");
    const p2 = document.createElementNS(svgNS, "path");
    p2.setAttribute("d", "M3 3v5h5");
    const p3 = document.createElementNS(svgNS, "path");
    p3.setAttribute("d", "M12 7v5l3 2");
    svg.appendChild(p1);
    svg.appendChild(p2);
    svg.appendChild(p3);
    return svg;
  }

  function renderMessages() {
    const welcome = document.getElementById("welcomeScreen");
    const box = document.getElementById("chatMessages");
    box.textContent = "";
    if (state.messages.length === 0) {
      welcome.classList.remove("hidden");
      box.classList.add("hidden");
      return;
    }
    welcome.classList.add("hidden");
    box.classList.remove("hidden");
    state.messages.forEach((m) => {
      const row = el("div", `msg-row ${m.role === "user" ? "user" : m.isError ? "error" : "assistant"}`);
      if (m.pending) {
        const liveWrap = el("div", "msg-live-row");
        liveWrap.appendChild(createHistoryClockIcon());
        const liveText = el("span", "msg-live-text", m.liveLabel || "กำลังคิด... (0s)");
        liveText.dataset.livePending = "1";
        liveWrap.appendChild(liveText);
        row.appendChild(liveWrap);
        box.appendChild(row);
        return;
      }
      row.appendChild(el("div", "msg-bubble", m.content || ""));
      if (Array.isArray(m.toolSteps) && m.toolSteps.length > 0) {
        const steps = el("div", "tool-steps");
        m.toolSteps.forEach((st) => {
          const ok = st.result && st.result.ok !== false;
          steps.appendChild(el("span", `tool-chip ${ok ? "ok" : "fail"}`, `${ok ? "✓" : "✕"} ${st.tool}`));
        });
        row.appendChild(steps);
      }
      if (m.role === "assistant" && !m.isError && typeof m.workedSeconds === "number" && m.workedSeconds >= 0) {
        const hasSummary = Boolean(m.statusSummary && String(m.statusSummary).trim());
        const workedRow = el("button", "msg-worked-row" + (hasSummary ? " clickable" : ""));
        workedRow.type = "button";
        workedRow.appendChild(createHistoryClockIcon());
        workedRow.appendChild(el("span", "", `Worked for ${Math.round(m.workedSeconds)}s`));
        const summaryEl = hasSummary ? el("div", "msg-step-summary hidden", m.statusSummary) : null;
        if (hasSummary && summaryEl) {
          workedRow.title = "คลิกเพื่อดูสรุปการทำงาน";
          workedRow.addEventListener("click", () => {
            summaryEl.classList.toggle("hidden");
          });
        }
        row.appendChild(workedRow);
        if (summaryEl) row.appendChild(summaryEl);
      }
      if (m.meta) row.appendChild(el("div", "msg-meta", m.meta));
      box.appendChild(row);
    });
    const stage = document.getElementById("chatStage");
    stage.scrollTop = stage.scrollHeight;
  }

  function startNewConversation() {
    state.activeConvId = null;
    state.messages = [];
    setView("chat");
    renderMessages();
    renderConversations();
    document.getElementById("composerInput").focus();
  }

  async function persistConversation() {
    if (state.messages.length === 0) return;
    if (!state.activeConvId) state.activeConvId = "conv_" + Date.now();
    const firstUser = state.messages.find((m) => m.role === "user");
    const title = firstUser ? String(firstUser.content).replace(/\s+/g, " ").slice(0, 48) : "New Conversation";
    const res = await bridge.invoke("conversations:save", {
      conversation: { id: state.activeConvId, title, messages: state.messages }
    });
    state.conversations = res.conversations || [];
    renderConversations();
  }

  async function sendMessage() {
    const input = document.getElementById("composerInput");
    const text = input.value.trim();
    if (!text || state.sending) return;

    if (text === "/new") { input.value = ""; return startNewConversation(); }
    if (text === "/plugins") { input.value = ""; return setView("plugins"); }
    if (text === "/automations") { input.value = ""; return setView("automations"); }
    if (text === "/editor") { input.value = ""; return setView("editor"); }

    input.value = "";
    const userMsg = {
      id: "msg_" + Date.now() + "_u",
      role: "user",
      content: text,
      createdAt: Date.now()
    };
    const pendingMsg = {
      id: "msg_pending_" + Date.now(),
      role: "assistant",
      pending: true,
      liveLabel: "กำลังคิด... (0s)",
      content: ""
    };
    state.messages.push(userMsg);
    state.messages.push(pendingMsg);
    renderMessages();

    const sendBtn = document.getElementById("sendMessageBtn");
    state.sending = true;
    sendBtn.disabled = true;
    const startedAt = Date.now();
    const liveTimer = setInterval(() => {
      const sec = Math.max(0, Math.floor((Date.now() - startedAt) / 1000));
      pendingMsg.liveLabel = `กำลังทำงาน... (${sec}s)`;
      const liveEl = document.querySelector('[data-live-pending="1"]');
      if (liveEl) liveEl.textContent = pendingMsg.liveLabel;
    }, 1000);

    try {
      const activeFile = state.attachedFile
        ? { path: state.attachedFile.path, content: state.attachedFile.content }
        : null;
      const historyPayload = state.messages
        .filter((m) => !m.pending && !m.isError)
        .map((m) => ({ role: m.role, content: m.content }));
      const res = await bridge.invoke("ai:chat", {
        messages: historyPayload,
        activeFile
      });
      const elapsedSec = Math.max(1, Math.round((Date.now() - startedAt) / 1000));
      state.messages = state.messages.filter((m) => !m.pending);
      state.messages.push({
        id: "msg_" + Date.now() + "_a",
        role: "assistant",
        content: res.reply || "(empty reply)",
        toolSteps: res.toolSteps || [],
        workedSeconds: typeof res.workedSeconds === "number" ? res.workedSeconds : elapsedSec,
        statusSummary: res.statusSummary || "",
        createdAt: Date.now(),
        meta: `${res.provider} · ${res.model}`
      });
      await persistConversation();
    } catch (err) {
      state.messages = state.messages.filter((m) => !m.pending);
      state.messages.push({
        id: "msg_" + Date.now() + "_e",
        role: "assistant",
        isError: true,
        content: err.message || "ส่งข้อความไม่สำเร็จ",
        createdAt: Date.now()
      });
    } finally {
      clearInterval(liveTimer);
      state.sending = false;
      sendBtn.disabled = false;
      renderMessages();
    }
  }

  // Automations
  const AUTOMATIONS = [
    { title: "Open VS Code", desc: "เปิดโปรแกรม Visual Studio Code บนเครื่อง", run: () => bridge.invoke("open:app", { app: "vscode" }) },
    { title: "Open File Explorer", desc: "เปิดโฟลเดอร์ไฟล์ของระบบ", run: () => bridge.invoke("open:app", { app: "explorer" }) },
    { title: "Open Terminal", desc: "เปิดหน้าต่าง Command Prompt / Terminal", run: () => bridge.invoke("open:app", { app: "terminal" }) },
    { title: "Open Chrome", desc: "เปิดเบราว์เซอร์ Google Chrome", run: () => bridge.invoke("open:app", { app: "chrome" }) },
    { title: "List Browser Tabs", desc: "ดึงรายการแท็บที่เปิดอยู่ผ่าน Extension", run: () => bridge.invoke("browser:command", { action: "list_tabs" }) },
    { title: "Read Active Tab", desc: "อ่านเนื้อหาหน้าเว็บปัจจุบันผ่าน Extension", run: () => bridge.invoke("browser:command", { action: "read_page" }) },
    { title: "Scan Workspace Files", desc: "ค้นหารายชื่อไฟล์ในโฟลเดอร์ที่อนุญาต", run: () => bridge.invoke("files:search", { q: "" }) },
    { title: "Open Calculator", desc: "เปิดเครื่องคิดเลขของระบบ", run: () => bridge.invoke("open:app", { app: "calculator" }) }
  ];

  function renderAutomations() {
    const grid = document.getElementById("automationGrid");
    grid.textContent = "";
    AUTOMATIONS.forEach((a) => {
      const card = el("button", "auto-card");
      card.type = "button";
      card.appendChild(el("div", "auto-card-title", a.title));
      card.appendChild(el("div", "auto-card-desc", a.desc));
      card.addEventListener("click", async () => {
        try {
          const res = await a.run();
          if (res.count !== undefined) toast(`${a.title}: พบ ${res.count} ไฟล์`);
          else if (res.result && Array.isArray(res.result.tabs)) toast(`เปิดอยู่ ${res.result.tabs.length} แท็บ`);
          else toast(`ทำงาน "${a.title}" สำเร็จ`);
        } catch (err) {
          toast(err.message, true);
        }
      });
      grid.appendChild(card);
    });
  }

  // Integrated Code Editor
  async function loadFileTree(parentEl, dirPath = "", depth = 0) {
    const target = parentEl || document.getElementById("editorFileTree");
    if (!parentEl) target.textContent = "";
    const res = await bridge.invoke("files:tree", { path: dirPath });
    (res.entries || []).forEach((ent) => {
      const row = el("div", "tree-row" + (state.activeTabPath === ent.path ? " active" : ""));
      row.style.paddingLeft = `${8 + depth * 14}px`;
      row.textContent = `${ent.isDir ? (state.expandedDirs.has(ent.path) ? "▾ " : "▸ ") : "· "}${ent.name}`;
      row.addEventListener("click", async () => {
        if (ent.isDir) {
          if (state.expandedDirs.has(ent.path)) state.expandedDirs.delete(ent.path);
          else state.expandedDirs.add(ent.path);
          await loadFileTree();
        } else {
          await openEditorFile(ent.path);
        }
      });
      target.appendChild(row);
      if (ent.isDir && state.expandedDirs.has(ent.path)) {
        const sub = el("div", "");
        target.appendChild(sub);
        loadFileTree(sub, ent.path, depth + 1).catch(() => {});
      }
    });
  }

  async function openEditorFile(filePath) {
    let tab = state.editorTabs.find((t) => t.path === filePath);
    if (!tab) {
      const res = await bridge.invoke("files:read", { path: filePath });
      const parts = filePath.split(/[\\/]/);
      tab = { path: filePath, name: parts[parts.length - 1] || filePath, content: res.content || "", dirty: false };
      state.editorTabs.push(tab);
    }
    state.activeTabPath = tab.path;
    renderEditor();
  }

  function updateGutter(text) {
    const lines = String(text || "").split("\n").length;
    document.getElementById("editorGutter").textContent = Array.from({ length: lines }, (_, i) => i + 1).join("\n");
  }

  function renderEditor() {
    const tabsBar = document.getElementById("editorTabs");
    tabsBar.textContent = "";
    state.editorTabs.forEach((tab) => {
      const btn = el("button", "editor-tab" + (tab.path === state.activeTabPath ? " active" : ""));
      btn.type = "button";
      btn.appendChild(el("span", "", (tab.dirty ? "● " : "") + tab.name));
      const x = el("span", "close-x", "×");
      x.addEventListener("click", (e) => {
        e.stopPropagation();
        state.editorTabs = state.editorTabs.filter((t) => t.path !== tab.path);
        if (state.activeTabPath === tab.path) state.activeTabPath = state.editorTabs[0]?.path || "";
        renderEditor();
      });
      btn.appendChild(x);
      btn.addEventListener("click", () => { state.activeTabPath = tab.path; renderEditor(); });
      tabsBar.appendChild(btn);
    });
    const active = state.editorTabs.find((t) => t.path === state.activeTabPath);
    const empty = document.getElementById("editorEmptyState");
    const gutter = document.getElementById("editorGutter");
    const area = document.getElementById("editorTextarea");
    if (!active) {
      empty.classList.remove("hidden");
      gutter.classList.add("hidden");
      area.classList.add("hidden");
      document.getElementById("editorFilePathLabel").textContent = "No file open";
      document.getElementById("editorDirtyLabel").textContent = "";
      return;
    }
    empty.classList.add("hidden");
    gutter.classList.remove("hidden");
    area.classList.remove("hidden");
    area.value = active.content;
    updateGutter(active.content);
    document.getElementById("editorFilePathLabel").textContent = active.path;
    document.getElementById("editorDirtyLabel").textContent = active.dirty ? "Unsaved changes" : "Saved";
  }

  async function saveActiveEditorFile() {
    const active = state.editorTabs.find((t) => t.path === state.activeTabPath);
    if (!active) return;
    await bridge.invoke("files:write", { path: active.path, content: active.content });
    active.dirty = false;
    renderEditor();
    toast(`บันทึก ${active.name} แล้ว`);
  }

  // Settings Modal
  function openSettings(tabName = "general") {
    document.getElementById("settingsModal").classList.remove("hidden");
    switchSettingsTab(tabName);
    fillSettingsFields();
  }

  function switchSettingsTab(tabName) {
    document.querySelectorAll("[data-settings-tab]").forEach((b) => {
      b.classList.toggle("active", b.dataset.settingsTab === tabName);
    });
    document.getElementById("settingsGeneralPane").classList.toggle("active", tabName === "general");
    document.getElementById("settingsAiPane").classList.toggle("active", tabName === "ai");
    document.getElementById("settingsSyncPane").classList.toggle("active", tabName === "sync");
  }

  function fillSettingsFields() {
    document.getElementById("settingDisplayName").value = state.status.displayName || "";
    document.getElementById("settingAccountEmail").value = state.status.accountEmail || "";
    document.getElementById("settingUpdateUrl").value = state.status.updateSourceUrl || "";
    document.getElementById("desktopVersionBadge").textContent = `v${state.status.version || "1.0.3-bata"}`;
    document.getElementById("settingAiProvider").value = state.aiConfig.provider || "ollama";
    document.getElementById("settingAiModel").value = state.aiConfig.model || "";
    document.getElementById("settingAiBaseUrl").value = state.aiConfig.baseUrl || "";
    document.getElementById("settingAiApiKey").value = "";
    document.getElementById("aiKeyPreviewText").textContent = state.aiConfig.hasApiKey
      ? `มีคีย์บันทึกไว้แล้ว (${state.aiConfig.apiKeyPreview})`
      : "ยังไม่ได้บันทึก API Key";
    document.getElementById("pairingTokenBox").textContent = state.status.pairingToken || "-";

    const lanWrap = document.getElementById("lanUrlsList");
    lanWrap.textContent = "";
    (state.status.lanUrls || []).forEach((u) => lanWrap.appendChild(el("code", "mono-item", u)));

    const t = state.status.tunnel || {};
    const liveUrlBox = document.getElementById("tunnelLiveUrlBox");
    if (liveUrlBox) liveUrlBox.textContent = t.effectiveUrl || "-";
    const remoteInput = document.getElementById("settingRemoteUrl");
    if (remoteInput && document.activeElement !== remoteInput) remoteInput.value = t.savedUrl || "";
    const tunnelStatusEl = document.getElementById("tunnelStatusText");
    if (tunnelStatusEl) {
      if (t.status === "running" && t.url) {
        tunnelStatusEl.textContent = `Remote Tunnel เปิดอยู่ — นำ URL ด้านล่างไปวางในแอปมือถือได้เลย (ไม่ต้องอยู่ Wi-Fi เดียวกัน)`;
      } else if (t.status === "starting") {
        tunnelStatusEl.textContent = "กำลังเปิด Cloudflare Quick Tunnel...";
      } else if (t.error) {
        tunnelStatusEl.textContent = t.error;
      } else {
        tunnelStatusEl.textContent = "รองรับเชื่อมต่อข้ามเวอร์ชันจาก 4G/5G หรือเน็ตคนละวง (Cloudflare Quick Tunnel, Tailscale, ngrok)";
      }
    }
    const mobileVerEl = document.getElementById("mobileVersionStatusText");
    if (mobileVerEl) {
      mobileVerEl.textContent = state.status.lastMobileVersion
        ? `มือถือเชื่อมต่อล่าสุด: v${state.status.lastMobileVersion} (รองรับข้ามเวอร์ชัน)`
        : "ยังไม่มีมือถือเชื่อมต่อ";
    }

    const rootsWrap = document.getElementById("workspaceRootsList");
    rootsWrap.textContent = "";
    (state.status.workspaceRoots || []).forEach((root) => {
      const row = el("div", "plugin-row");
      row.appendChild(el("div", "plugin-row-sub", root));
      const rm = el("button", "btn-danger sm", "ลบ");
      rm.addEventListener("click", async () => {
        const next = state.status.workspaceRoots.filter((r) => r !== root);
        if (next.length === 0) return toast("ต้องเหลืออย่างน้อย 1 โฟลเดอร์", true);
        state.status = await bridge.invoke("account:save", { workspaceRoots: next });
        renderProjectSelector();
        fillSettingsFields();
      });
      row.appendChild(rm);
      rootsWrap.appendChild(row);
    });

    const syncMsg = state.status.syncedModelCount > 0
      ? `ซิงก์จากมือถือแล้ว ${(state.status.syncedProviders || []).length} Providers · ${state.status.syncedModelCount} โมเดล`
      : "ยังไม่มีโมเดลที่ซิงก์จากมือถือ (เชื่อมต่อจากมือถือแล้วกด Sync โมเดล AI)";
    const aiSyncEl = document.getElementById("syncedModelsSummaryText");
    if (aiSyncEl) aiSyncEl.textContent = syncMsg;
    const syncPaneAiEl = document.getElementById("syncMobileAiSummaryText");
    if (syncPaneAiEl) syncPaneAiEl.textContent = syncMsg;

    const cs = state.status.cloudSync || {};
    const csBadge = document.getElementById("cloudSyncAccountBadge");
    const csText = document.getElementById("cloudSyncStatusText");
    if (csBadge) {
      csBadge.textContent = cs.enabled ? "Connected" : "Sign-In Needed";
      csBadge.classList.toggle("online", Boolean(cs.enabled));
    }
    if (csText) {
      if (cs.enabled) {
        const lastTxt = cs.lastSyncAt ? ` · ซิงก์ล่าสุด ${relativeTime(cs.lastSyncAt)}` : " · พร้อมซิงก์แชทและเชื่อมมือถือ";
        csText.textContent = `บัญชี ${cs.email || state.status.accountEmail}${lastTxt}${cs.error ? ` (${cs.error})` : ""}`;
      } else {
        csText.textContent = "เข้าสู่ระบบด้วยบัญชี Google เดียวกับแอปมือถือ เพื่อให้คอมและมือถือเชื่อมกันและซิงก์แชทอัตโนมัติโดยไม่ต้องกรอก IP หรือ Token";
      }
    }

    document.getElementById("extensionStatusDetail").textContent = state.status.extensionConnected
      ? `เชื่อมต่อแล้ว (${state.status.extensionInfo?.browser || "Chrome/Edge"} v${state.status.extensionInfo?.version || ""})`
      : "ยังไม่เชื่อมต่อ — โหลดโฟลเดอร์ browser-extension ใน Chrome/Edge แล้ววาง Pairing Token";

    const logs = document.getElementById("auditLogList");
    logs.textContent = "";
    (state.status.auditLogs || []).slice(0, 12).forEach((l) => {
      logs.appendChild(el("div", "", `[${l.action}] ${l.detail}`));
    });
  }

  async function refreshStatus() {
    const [st, ai, convs] = await Promise.all([
      bridge.invoke("status"),
      bridge.invoke("ai:getConfig"),
      bridge.invoke("conversations:list")
    ]);
    state.status = st;
    state.aiConfig = ai;
    state.conversations = convs.conversations || [];
    renderBadges();
    renderWelcome();
    renderProjectSelector();
    renderConversations();
  }

  // Top menu dropdowns
  const MENUS = {
    app: [
      { label: "New Conversation", action: () => startNewConversation() },
      { label: "Plugins (MCP & Skill)", action: () => setView("plugins") },
      { label: "Automations", action: () => setView("automations") },
      { label: "Settings", action: () => openSettings("general") },
      { sep: true },
      { label: "Quit AetherDeckAi", action: () => bridge.quit() }
    ],
    workspace: [
      { label: "Add Workspace Folder...", action: async () => { const r = await bridge.pickFolder(); if (r && r.path) { await refreshStatus(); toast(`เพิ่มโฟลเดอร์แล้ว`); } } },
      { label: "Open Code Editor", action: () => setView("editor") }
    ],
    view: [
      { label: "Chat / Welcome", action: () => setView("chat") },
      { label: "Plugins — MCP", action: () => { setView("plugins"); plugins.switchTab("mcp"); } },
      { label: "Plugins — Skill", action: () => { setView("plugins"); plugins.switchTab("skill"); } },
      { label: "Toggle Sidebar", action: () => toggleSidebar() }
    ],
    window: [
      { label: "Maximize / Restore", action: () => bridge.toggleMaximize() },
      { label: "Close App", action: () => bridge.quit() }
    ]
  };

  function toggleSidebar() {
    const sb = document.getElementById("sidebar");
    const collapsed = sb.classList.toggle("collapsed");
    document.getElementById("expandSidebarBtn").classList.toggle("hidden", !collapsed);
  }

  function wireEvents() {
    document.querySelectorAll("[data-menu]").forEach((btn) => {
      btn.addEventListener("click", (ev) => {
        ev.stopPropagation();
        const dd = document.getElementById("menuDropdown");
        const items = MENUS[btn.dataset.menu] || [];
        dd.textContent = "";
        items.forEach((it) => {
          if (it.sep) return dd.appendChild(document.createElement("hr"));
          const b = el("button", "", it.label);
          b.type = "button";
          b.addEventListener("click", () => { dd.classList.add("hidden"); it.action(); });
          dd.appendChild(b);
        });
        const rect = btn.getBoundingClientRect();
        dd.style.left = `${Math.min(rect.left, window.innerWidth - 230)}px`;
        dd.classList.remove("hidden");
      });
    });

    document.addEventListener("click", (ev) => {
      document.getElementById("menuDropdown").classList.add("hidden");
      document.getElementById("composerQuickMenu").classList.add("hidden");
      const pop = document.getElementById("modelPickerPopover");
      if (pop && !pop.contains(ev.target) && !document.getElementById("modelSelectorBtn").contains(ev.target)) {
        pop.classList.add("hidden");
      }
    });

    document.getElementById("homeLogoBtn").addEventListener("click", startNewConversation);
    document.getElementById("newConversationBtn").addEventListener("click", startNewConversation);
    document.getElementById("toggleSidebarBtn").addEventListener("click", toggleSidebar);
    document.getElementById("expandSidebarBtn").addEventListener("click", toggleSidebar);
    document.getElementById("navBackBtn").addEventListener("click", () => {
      if (state.navIndex > 0) { state.navIndex--; setView(state.navHistory[state.navIndex], false); }
    });
    document.getElementById("navForwardBtn").addEventListener("click", () => {
      if (state.navIndex < state.navHistory.length - 1) { state.navIndex++; setView(state.navHistory[state.navIndex], false); }
    });
    document.getElementById("searchToggleBtn").addEventListener("click", () => {
      const wrap = document.getElementById("sidebarSearchWrap");
      wrap.classList.toggle("hidden");
      if (!wrap.classList.contains("hidden")) document.getElementById("sidebarSearchInput").focus();
    });
    document.getElementById("sidebarSearchInput").addEventListener("input", (e) => {
      state.convSearch = e.target.value;
      renderConversations();
    });
    const runManualCloudSync = async (btnEl) => {
      if (btnEl) btnEl.disabled = true;
      try {
        const res = await bridge.invoke("conversations:sync");
        if (Array.isArray(res.conversations)) state.conversations = res.conversations;
        if (res.cloudSync) state.status.cloudSync = res.cloudSync;
        if (state.activeConvId) {
          const updated = state.conversations.find((c) => c.id === state.activeConvId);
          if (updated && Array.isArray(updated.messages) && !state.sending) {
            state.messages = updated.messages.slice();
            renderMessages();
          }
        }
        renderConversations();
        if (!document.getElementById("settingsModal").classList.contains("hidden")) fillSettingsFields();
        if (res.ok) toast(`ซิงก์แชทกับบัญชีสำเร็จ (${state.conversations.length} บทสนทนา)`);
        else toast(res.error || "ซิงก์แชทไม่สำเร็จ", true);
      } catch (err) {
        toast(err.message || "ซิงก์แชทไม่สำเร็จ", true);
      } finally {
        if (btnEl) btnEl.disabled = false;
      }
    };
    const syncConvsBtn = document.getElementById("syncConvsBtn");
    if (syncConvsBtn) syncConvsBtn.addEventListener("click", () => runManualCloudSync(syncConvsBtn));
    const syncNowSettingsBtn = document.getElementById("syncNowSettingsBtn");
    if (syncNowSettingsBtn) syncNowSettingsBtn.addEventListener("click", () => runManualCloudSync(syncNowSettingsBtn));

    document.getElementById("convFilterBtn").addEventListener("click", () => {
      state.convSearch = "";
      document.getElementById("sidebarSearchInput").value = "";
      state.showAllConvs = !state.showAllConvs;
      renderConversations();
    });
    document.getElementById("toggleMoreConvsBtn").addEventListener("click", () => {
      state.showAllConvs = !state.showAllConvs;
      renderConversations();
    });

    document.getElementById("navAutomationsBtn").addEventListener("click", () => setView("automations"));
    document.getElementById("navPluginsBtn").addEventListener("click", () => setView("plugins"));
    document.getElementById("openSettingsBtn").addEventListener("click", () => openSettings("general"));
    document.getElementById("openAuthBtn").addEventListener("click", () => openAuthModal("login"));
    document.getElementById("composerPluginChip").addEventListener("click", () => setView("plugins"));
    document.getElementById("modelSelectorBtn").addEventListener("click", (ev) => {
      ev.stopPropagation();
      const pop = document.getElementById("modelPickerPopover");
      const opening = pop.classList.contains("hidden");
      pop.classList.toggle("hidden", !opening);
      if (opening) {
        renderModelPicker();
        document.getElementById("modelSearchInput").focus();
      }
    });
    document.getElementById("modelSearchInput").addEventListener("input", (e) => {
      state.modelSearch = e.target.value || "";
      renderModelPicker();
    });
    document.getElementById("modelFreeFilterBtn").addEventListener("click", () => {
      state.modelFreeOnly = !state.modelFreeOnly;
      renderModelPicker();
    });
    document.getElementById("openAiSettingsFromPopoverBtn").addEventListener("click", () => {
      document.getElementById("modelPickerPopover").classList.add("hidden");
      openSettings("ai");
    });
    document.getElementById("modelFetchLiveBtn").addEventListener("click", async () => {
      const btn = document.getElementById("modelFetchLiveBtn");
      btn.disabled = true;
      try {
        const res = await bridge.invoke("ai:fetchModels", {});
        state.liveModels = res.models || [];
        renderModelPicker();
        toast(`พบ ${res.models.length} โมเดล (ฟรี ${res.freeCount})`);
      } catch (err) {
        toast(err.message, true);
      } finally {
        btn.disabled = false;
      }
    });
    document.getElementById("browserToggleBtn").addEventListener("click", () => openSettings("sync"));

    // Auth Modal Events
    let googlePollTimer = null;
    function stopGooglePoll() {
      if (googlePollTimer) { clearInterval(googlePollTimer); googlePollTimer = null; }
    }
    function startGooglePoll() {
      stopGooglePoll();
      googlePollTimer = setInterval(async () => {
        try {
          const st = await bridge.invoke("status");
          state.status = st;
          const gs = st.auth?.googleStatus || "idle";
          renderWelcome();
          renderAuthModal();
          if (gs === "success") {
            stopGooglePoll();
            toast(`เข้าสู่ระบบด้วย Google สำเร็จ (${st.auth?.email || ""})`);
            refreshStatus().catch(() => {});
          } else if (gs === "error" || gs === "idle") {
            stopGooglePoll();
          }
        } catch {
          stopGooglePoll();
        }
      }, 1500);
    }

    document.getElementById("closeAuthModalBtn").addEventListener("click", () => {
      document.getElementById("authModal").classList.add("hidden");
    });
    document.getElementById("authGoogleConfigToggleBtn").addEventListener("click", () => {
      document.getElementById("authGoogleConfigPane").classList.toggle("hidden");
    });
    document.getElementById("openGoogleConsoleBtn").addEventListener("click", () => {
      bridge.invoke("open:url", { url: "https://console.cloud.google.com/apis/credentials", preferExtension: false })
        .catch((err) => toast(err.message, true));
    });
    document.getElementById("saveGoogleConfigBtn").addEventListener("click", async () => {
      const clientId = document.getElementById("googleClientIdInput").value.trim();
      const clientSecret = document.getElementById("googleClientSecretInput").value.trim();
      try {
        const res = await bridge.invoke("auth:googleConfigSave", { clientId, clientSecret });
        state.status = res.status;
        document.getElementById("googleClientSecretInput").value = "";
        document.getElementById("authGoogleConfigPane").classList.add("hidden");
        renderAuthModal();
        toast(clientId ? "บันทึก Google OAuth Client ID แล้ว — กดปุ่ม Google ได้เลย" : "ล้างค่า Google Client ID แล้ว");
      } catch (err) {
        toast(err.message, true);
      }
    });
    document.getElementById("authGoogleBtn").addEventListener("click", async () => {
      const errEl = document.getElementById("authErrorText");
      errEl.classList.add("hidden");
      try {
        const res = await bridge.invoke("auth:googleStart", {});
        state.status.auth = res.auth;
        renderAuthModal();
        startGooglePoll();
        toast(res.mode === "firebase"
          ? "เปิดเบราว์เซอร์สำหรับเลือกบัญชี Google (เดียวกับมือถือ) แล้ว"
          : "เปิดเบราว์เซอร์สำหรับเข้าสู่ระบบด้วย Google แล้ว");
      } catch (err) {
        errEl.textContent = err.message || "เริ่มเข้าสู่ระบบด้วย Google ไม่สำเร็จ";
        errEl.classList.remove("hidden");
      }
    });
    document.getElementById("authGoogleCancelBtn").addEventListener("click", async () => {
      stopGooglePoll();
      try {
        const res = await bridge.invoke("auth:googleCancel");
        state.status = res.status;
        renderAuthModal();
      } catch (err) {
        toast(err.message, true);
      }
    });
    document.getElementById("authTabLogin").addEventListener("click", () => {
      state.authMode = "login";
      renderAuthModal();
    });
    document.getElementById("authTabRegister").addEventListener("click", () => {
      state.authMode = "register";
      renderAuthModal();
    });
    document.getElementById("authSubmitBtn").addEventListener("click", async () => {
      const email = document.getElementById("authEmailInput").value.trim();
      const password = document.getElementById("authPasswordInput").value;
      const displayName = document.getElementById("authDisplayNameInput").value.trim();
      const errEl = document.getElementById("authErrorText");
      errEl.classList.add("hidden");
      const btn = document.getElementById("authSubmitBtn");
      btn.disabled = true;
      try {
        const action = state.authMode === "register" ? "auth:register" : "auth:login";
        const res = await bridge.invoke(action, { email, password, displayName });
        state.status = res.status;
        document.getElementById("authPasswordInput").value = "";
        renderWelcome();
        renderAuthModal();
        toast(state.authMode === "register" ? "สมัครสมาชิกและเข้าสู่ระบบแล้ว" : "เข้าสู่ระบบสำเร็จ");
      } catch (err) {
        errEl.textContent = err.message || "ดำเนินการไม่สำเร็จ";
        errEl.classList.remove("hidden");
      } finally {
        btn.disabled = false;
      }
    });
    document.getElementById("authLogoutBtn").addEventListener("click", async () => {
      stopGooglePoll();
      try {
        const res = await bridge.invoke("auth:logout");
        state.status = res.status;
        renderWelcome();
        renderAuthModal();
        toast("ออกจากระบบแล้ว");
      } catch (err) {
        toast(err.message, true);
      }
    });

    document.getElementById("composerModeSelect").addEventListener("change", (e) => {
      setView(e.target.value === "editor" ? "editor" : "chat");
    });
    document.getElementById("composerProjectSelect").addEventListener("change", async (e) => {
      if (e.target.value === "__add__") {
        const res = await bridge.pickFolder();
        await refreshStatus();
        e.target.value = res && res.path ? res.path : "";
      }
    });
    document.getElementById("attachFileBtn").addEventListener("click", () => {
      const active = state.editorTabs.find((t) => t.path === state.activeTabPath);
      if (!active) return toast("เปิดไฟล์ใน Code Editor ก่อนแล้วกด Attach อีกครั้ง", true);
      state.attachedFile = { path: active.path, name: active.name, content: active.content };
      renderAttachments();
      toast(`แนบไฟล์ ${active.name} แล้ว`);
    });
    document.getElementById("composerPlusBtn").addEventListener("click", (ev) => {
      ev.stopPropagation();
      const q = document.getElementById("composerQuickMenu");
      q.textContent = "";
      [
        ["New Conversation", startNewConversation],
        ["Open Workspace Folder...", async () => { await bridge.pickFolder(); await refreshStatus(); }],
        ["Add MCP Server", () => { setView("plugins"); plugins.switchTab("mcp"); }],
        ["Import Skill (.md)", () => { setView("plugins"); plugins.switchTab("skill"); }]
      ].forEach(([label, fn]) => {
        const b = el("button", "", label);
        b.type = "button";
        b.addEventListener("click", () => { q.classList.add("hidden"); fn(); });
        q.appendChild(b);
      });
      q.classList.toggle("hidden");
    });

    const input = document.getElementById("composerInput");
    input.addEventListener("keydown", (e) => {
      if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); sendMessage(); }
    });
    document.getElementById("sendMessageBtn").addEventListener("click", sendMessage);

    // Editor events
    document.getElementById("editorOpenFolderBtn").addEventListener("click", async () => {
      await bridge.pickFolder();
      await refreshStatus();
      await loadFileTree();
    });
    document.getElementById("editorRefreshBtn").addEventListener("click", () => loadFileTree());
    document.getElementById("editorNewFileBtn").addEventListener("click", async () => {
      const root = state.status.workspaceRoots[0];
      if (!root) return toast("กรุณาเพิ่มโฟลเดอร์ก่อน", true);
      const name = window.prompt("ชื่อไฟล์ใหม่ (เช่น notes.txt):");
      if (!name) return;
      const full = root.replace(/[\\/]+$/, "") + "/" + name.replace(/^[\\/]+/, "");
      try {
        await bridge.invoke("files:create", { path: full, content: "" });
        await loadFileTree();
        await openEditorFile(full);
      } catch (err) { toast(err.message, true); }
    });
    document.getElementById("editorSaveBtn").addEventListener("click", () => saveActiveEditorFile().catch((e) => toast(e.message, true)));
    document.getElementById("editorAskAiBtn").addEventListener("click", () => {
      const active = state.editorTabs.find((t) => t.path === state.activeTabPath);
      if (active) {
        state.attachedFile = { path: active.path, name: active.name, content: active.content };
        renderAttachments();
      }
      setView("chat");
      document.getElementById("composerInput").focus();
    });
    const edArea = document.getElementById("editorTextarea");
    edArea.addEventListener("input", () => {
      const active = state.editorTabs.find((t) => t.path === state.activeTabPath);
      if (!active) return;
      active.content = edArea.value;
      active.dirty = true;
      updateGutter(edArea.value);
      document.getElementById("editorDirtyLabel").textContent = "Unsaved changes";
    });
    edArea.addEventListener("keydown", (e) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "s") {
        e.preventDefault();
        saveActiveEditorFile().catch((err) => toast(err.message, true));
      }
    });

    // Settings Modal
    document.getElementById("closeSettingsBtn").addEventListener("click", () => document.getElementById("settingsModal").classList.add("hidden"));
    document.querySelectorAll("[data-settings-tab]").forEach((btn) => {
      btn.addEventListener("click", () => switchSettingsTab(btn.dataset.settingsTab));
    });
    document.getElementById("saveGeneralSettingsBtn").addEventListener("click", async () => {
      state.status = await bridge.invoke("account:save", {
        displayName: document.getElementById("settingDisplayName").value.trim(),
        accountEmail: document.getElementById("settingAccountEmail").value.trim(),
        updateSourceUrl: document.getElementById("settingUpdateUrl").value.trim()
      });
      renderWelcome();
      toast("บันทึกโปรไฟล์และแหล่งอัปเดตแล้ว");
    });
    const updateAdvToggle = document.getElementById("updateAdvancedToggleBtn");
    if (updateAdvToggle) {
      updateAdvToggle.addEventListener("click", () => {
        document.getElementById("updateAdvancedPane").classList.toggle("hidden");
      });
    }
    let pendingDesktopDownloadUrl = "";
    document.getElementById("checkDesktopUpdateBtn").addEventListener("click", async () => {
      const btn = document.getElementById("checkDesktopUpdateBtn");
      const statusEl = document.getElementById("desktopUpdateStatusText");
      const dlBtn = document.getElementById("openDesktopDownloadBtn");
      const urlVal = document.getElementById("settingUpdateUrl").value.trim();
      btn.disabled = true;
      dlBtn.classList.add("hidden");
      statusEl.textContent = "กำลังตรวจสอบเวอร์ชันใหม่...";
      try {
        if (urlVal !== (state.status.updateSourceUrl || "")) {
          state.status = await bridge.invoke("account:save", { updateSourceUrl: urlVal });
        }
        const res = await bridge.invoke("updates:check", { sourceUrl: urlVal });
        if (res.status === "available") {
          pendingDesktopDownloadUrl = res.downloadUrl || res.pageUrl || "";
          statusEl.textContent = `พบเวอร์ชันใหม่ v${res.latestVersion} (ปัจจุบัน v${res.currentVersion}) ${res.notes ? "— " + res.notes : ""}`;
          if (pendingDesktopDownloadUrl) dlBtn.classList.remove("hidden");
        } else {
          pendingDesktopDownloadUrl = "";
          statusEl.textContent = `คุณใช้เวอร์ชันล่าสุดแล้ว (v${res.currentVersion})`;
        }
      } catch (err) {
        statusEl.textContent = err.message || "ตรวจสอบอัปเดตไม่สำเร็จ";
      } finally {
        btn.disabled = false;
      }
    });
    document.getElementById("openDesktopDownloadBtn").addEventListener("click", async () => {
      if (!pendingDesktopDownloadUrl) return;
      try {
        await bridge.invoke("open:url", { url: pendingDesktopDownloadUrl, preferExtension: false });
      } catch (err) {
        toast(err.message, true);
      }
    });
    document.getElementById("settingAiProvider").addEventListener("change", (e) => {
      const def = PROVIDER_DEFAULTS[e.target.value];
      if (!def) return;
      document.getElementById("settingAiBaseUrl").value = def.baseUrl;
      if (def.model) document.getElementById("settingAiModel").value = def.model;
    });
    document.getElementById("fetchAiModelsBtn").addEventListener("click", async () => {
      const btn = document.getElementById("fetchAiModelsBtn");
      const statusEl = document.getElementById("fetchedModelsStatusText");
      btn.disabled = true;
      statusEl.textContent = "กำลังดึงรายชื่อโมเดลทั้งหมด...";
      try {
        const res = await bridge.invoke("ai:fetchModels", {
          provider: document.getElementById("settingAiProvider").value,
          baseUrl: document.getElementById("settingAiBaseUrl").value.trim(),
          apiKey: document.getElementById("settingAiApiKey").value.trim()
        });
        state.liveModels = res.models || [];
        if (res.models.length > 0 && !document.getElementById("settingAiModel").value.trim()) {
          document.getElementById("settingAiModel").value = res.models[0].id;
        }
        statusEl.textContent = `พบทั้งหมด ${res.models.length} โมเดล (ฟรี ${res.freeCount} โมเดล) — กดปุ่มชื่อโมเดลด้านล่างช่องแชทเพื่อเลือกได้เลย`;
        toast(`ดึงโมเดลสำเร็จ ${res.models.length} ตัว (ฟรี ${res.freeCount})`);
      } catch (err) {
        statusEl.textContent = err.message || "ดึงรายชื่อโมเดลไม่สำเร็จ";
        toast(err.message, true);
      } finally {
        btn.disabled = false;
      }
    });
    document.getElementById("saveAiSettingsBtn").addEventListener("click", async () => {
      try {
        await bridge.invoke("ai:saveConfig", {
          provider: document.getElementById("settingAiProvider").value,
          baseUrl: document.getElementById("settingAiBaseUrl").value.trim(),
          model: document.getElementById("settingAiModel").value.trim(),
          apiKey: document.getElementById("settingAiApiKey").value.trim()
        });
        await refreshStatus();
        fillSettingsFields();
        toast("บันทึก AI Provider แล้ว");
      } catch (err) { toast(err.message, true); }
    });
    document.getElementById("clearAiKeyBtn").addEventListener("click", async () => {
      await bridge.invoke("ai:saveConfig", { clearApiKey: true });
      await refreshStatus();
      fillSettingsFields();
      toast("ล้าง API Key แล้ว");
    });
    document.getElementById("copyTokenBtn").addEventListener("click", async () => {
      try { await navigator.clipboard.writeText(state.status.pairingToken || ""); toast("คัดลอก Pairing Token แล้ว"); }
      catch { toast("คัดลอกไม่สำเร็จ", true); }
    });
    document.getElementById("rotateTokenBtn").addEventListener("click", async () => {
      const res = await bridge.invoke("token:rotate");
      state.status.pairingToken = res.pairingToken;
      fillSettingsFields();
      toast("สร้าง Pairing Token ใหม่แล้ว");
    });
    document.getElementById("settingsAddFolderBtn").addEventListener("click", async () => {
      await bridge.pickFolder();
      await refreshStatus();
      fillSettingsFields();
    });
    document.getElementById("startTunnelBtn").addEventListener("click", async () => {
      const btn = document.getElementById("startTunnelBtn");
      btn.disabled = true;
      toast("กำลังเปิด Remote Tunnel (cloudflared)...");
      try {
        const res = await bridge.invoke("tunnel:start");
        await refreshStatus();
        fillSettingsFields();
        if (res.ok && res.url) toast(`เปิด Remote Tunnel แล้ว: ${res.url}`);
        else if (res.error) toast(res.error, true);
      } catch (err) {
        toast(err.message || "เปิด Remote Tunnel ไม่สำเร็จ", true);
      } finally {
        btn.disabled = false;
      }
    });
    document.getElementById("stopTunnelBtn").addEventListener("click", async () => {
      try {
        await bridge.invoke("tunnel:stop");
        await refreshStatus();
        fillSettingsFields();
        toast("ปิด Remote Tunnel แล้ว");
      } catch (err) { toast(err.message, true); }
    });
    document.getElementById("copyTunnelUrlBtn").addEventListener("click", async () => {
      const url = (state.status.tunnel && state.status.tunnel.effectiveUrl) || "";
      if (!url) return toast("ยังไม่มี Remote URL ให้คัดลอก", true);
      try { await navigator.clipboard.writeText(url); toast("คัดลอก Remote URL แล้ว"); }
      catch { toast("คัดลอกไม่สำเร็จ", true); }
    });
    document.getElementById("saveRemoteUrlBtn").addEventListener("click", async () => {
      try {
        const url = document.getElementById("settingRemoteUrl").value.trim();
        await bridge.invoke("tunnel:saveUrl", { url });
        await refreshStatus();
        fillSettingsFields();
        toast(url ? "บันทึก Remote URL แล้ว" : "ล้าง Remote URL แล้ว");
      } catch (err) { toast(err.message, true); }
    });
  }

  async function init() {
    wireEvents();
    renderAutomations();
    try {
      await refreshStatus();
      await plugins.refresh();
    } catch (err) {
      toast(err.message || "เชื่อมต่อ Desktop core ไม่สำเร็จ", true);
    }
    setInterval(() => {
      bridge.invoke("status").then((st) => {
        const prevSyncAt = state.status.syncedAt || 0;
        const prevCloudSyncAt = state.status.cloudSync?.lastSyncAt || 0;
        state.status = st;
        if (st.ai) state.aiConfig = st.ai;
        renderBadges();
        renderWelcome();
        if ((st.syncedAt || 0) !== prevSyncAt && (st.syncedAt || 0) > 0) {
          toast(`ซิงก์โมเดล AI จากมือถือแล้ว (${st.syncedModelCount || 0} โมเดล)`);
          const pop = document.getElementById("modelPickerPopover");
          if (pop && !pop.classList.contains("hidden")) renderModelPicker();
        }
        if ((st.cloudSync?.lastSyncAt || 0) !== prevCloudSyncAt && !state.sending) {
          bridge.invoke("conversations:list").then((res) => {
            if (!Array.isArray(res.conversations)) return;
            state.conversations = res.conversations;
            renderConversations();
            if (state.activeConvId) {
              const updated = state.conversations.find((c) => c.id === state.activeConvId);
              if (updated && Array.isArray(updated.messages) && updated.messages.length > state.messages.length) {
                state.messages = updated.messages.slice();
                renderMessages();
              }
            }
          }).catch(() => {});
        }
      }).catch(() => {});
    }, 5000);
  }

  init();
})();
