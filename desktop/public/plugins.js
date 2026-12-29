(function () {
  "use strict";

  const SVG_NS = "http://www.w3.org/2000/svg";

  function el(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  // Crisp stroke-based vector icon paths (Lucide-style 24x24) — rendered safely via createElementNS
  const ICON_PATHS = {
    mail: ["M4 6h16v12H4z", "M4 7l8 6 8-6"],
    calendar: ["M4 6h16v14H4z", "M8 3v4", "M16 3v4", "M4 10h16"],
    drive: ["M12 3l8 14H4L12 3z", "M8.5 17L12 11l3.5 6"],
    doc: ["M6 3h9l5 5v13H6z", "M14 3v6h6", "M9 13h6", "M9 17h6"],
    sheet: ["M4 5h16v14H4z", "M4 10h16", "M4 14h16", "M10 5v14"],
    slides: ["M3 5h18v12H3z", "M12 17v4", "M8 21h8"],
    cloud: ["M6.5 18h11a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7.4 8.7 3.8 3.8 0 0 0 6.5 18z"],
    globe: ["M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", "M3 12h18", "M12 3c2.5 2.7 3.8 5.7 3.8 9S14.5 18.3 12 21c-2.5-2.7-3.8-5.7-3.8-9S9.5 5.7 12 3z"],
    git: ["M7 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z", "M17 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z", "M12 15a2 2 0 1 0 0 4 2 2 0 0 0 0-4z", "M7 10v2a3 3 0 0 0 3 3h4a3 3 0 0 0 3-3v-2"],
    code: ["M8 7l-5 5 5 5", "M16 7l5 5-5 5", "M14 5l-4 14"],
    terminal: ["M4 5h16v14H4z", "M8 10l3 2-3 2", "M13 14h3"],
    database: ["M12 4c4.4 0 8 1.3 8 3s-3.6 3-8 3-8-1.3-8-3 3.6-3 8-3z", "M4 7v5c0 1.7 3.6 3 8 3s8-1.3 8-3V7", "M4 12v5c0 1.7 3.6 3 8 3s8-1.3 8-3v-5"],
    server: ["M4 4h16v6H4z", "M4 14h16v6H4z", "M8 7h.01", "M8 17h.01"],
    shield: ["M12 3l7 3v6c0 4.5-3 7.8-7 9-4-1.2-7-4.5-7-9V6l7-3z", "M9.5 12l2 2 3.5-4"],
    lock: ["M6 11h12v9H6z", "M8.5 11V8a3.5 3.5 0 0 1 7 0v3"],
    bug: ["M9 9h6v7a3 3 0 0 1-6 0V9z", "M10 9V7a2 2 0 0 1 4 0v2", "M4 12h5", "M15 12h5", "M5 7l4 2", "M19 7l-4 2", "M5 17l4-2", "M19 17l-4-2"],
    chart: ["M4 19h16", "M7 16v-5", "M12 16V8", "M17 16v-3"],
    flame: ["M12 3c2.5 3.2 5 5.6 5 9a5 5 0 0 1-10 0c0-2 .9-3.6 2-5 .3 1.4 1.2 2.2 2 2.2C11.4 7.1 11.4 5 12 3z"],
    chat: ["M4 5h16v11H8l-4 4V5z", "M8 10h8", "M8 13h5"],
    kanban: ["M4 5h4v14H4z", "M10 5h4v9h-4z", "M16 5h4v12h-4z"],
    palette: ["M12 3a9 9 0 1 0 0 18c1.7 0 2.5-1 2.5-2.1 0-.7-.4-1.2-.4-1.9 0-1 .8-1.8 1.9-1.8H18a3 3 0 0 0 3-3A9 9 0 0 0 12 3z", "M8 10h.01", "M11.5 7.5h.01", "M15.5 9.5h.01"],
    image: ["M4 5h16v14H4z", "M8.5 9.5a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z", "M4 17l5-5 4 4 3-3 4 4"],
    video: ["M3 6h13v12H3z", "M16 10l5-3v10l-5-3z"],
    music: ["M9 17a2.5 2.5 0 1 1-2.5-2.5", "M19 15a2.5 2.5 0 1 1-2.5-2.5", "M9 17V7l10-2v10"],
    card: ["M3 6h18v12H3z", "M3 10h18", "M7 15h4"],
    cpu: ["M7 7h10v10H7z", "M10 3v4", "M14 3v4", "M10 17v4", "M14 17v4", "M3 10h4", "M3 14h4", "M17 10h4", "M17 14h4"],
    bot: ["M6 9h12v10H6z", "M12 5v4", "M10 4h4", "M9.5 13h.01", "M14.5 13h.01", "M9.5 16h5"],
    flask: ["M9 3h6", "M10 3v5l-5 9a2 2 0 0 0 1.8 3h10.4a2 2 0 0 0 1.8-3l-5-9V3", "M7.5 14h9"],
    search: ["M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z", "M16.5 16.5L21 21"],
    mapPin: ["M12 21s7-6.2 7-11a7 7 0 1 0-14 0c0 4.8 7 11 7 11z", "M12 7.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z"],
    layers: ["M12 4l9 4.5-9 4.5-9-4.5L12 4z", "M3 12.5l9 4.5 9-4.5", "M3 16.5l9 4.5 9-4.5"],
    spark: ["M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2L12 3z"],
    plugin: ["M9 3v5", "M15 3v5", "M6 8h12v4a6 6 0 0 1-12 0V8z", "M12 18v3"],
    android: ["M7 11h10v7H7z", "M7 11a5 5 0 0 1 10 0", "M8 5l1.5 2", "M16 5l-1.5 2", "M9.5 9.5h.01", "M14.5 9.5h.01"],
    browser: ["M3 5h18v14H3z", "M3 9h18", "M7 7h.01", "M10 7h.01"],
    book: ["M4 5a2 2 0 0 1 2-2h14v18H6a2 2 0 0 1-2-2V5z", "M8 7h8", "M8 11h6"]
  };

  function resolveIconKey(presetType, category, name) {
    const key = `${presetType || ""} ${name || ""}`.toLowerCase();
    const cat = String(category || "").toLowerCase();
    if (key.includes("gmail") || key.includes("mail") || key.includes("resend") || key.includes("sendgrid")) return "mail";
    if (key.includes("calendar")) return "calendar";
    if (key.includes("drive") || key.includes("dropbox") || key.includes("box ") || key.includes("s3") || key.includes("storage")) return "drive";
    if (key.includes("sheet") || key.includes("excel") || key.includes("airtable")) return "sheet";
    if (key.includes("slide") || key.includes("powerpoint") || key.includes("pitch")) return "slides";
    if (key.includes("doc") || key.includes("notion") || key.includes("confluence") || key.includes("obsidian") || key.includes("coda")) return "doc";
    if (key.includes("firebase")) return "flame";
    if (key.includes("github") || key.includes("gitlab") || key.includes("git") || key.includes("bitbucket")) return "git";
    if (key.includes("android") || key.includes("kotlin") || key.includes("flutter")) return "android";
    if (key.includes("map") || key.includes("place") || key.includes("geo") || key.includes("weather")) return "mapPin";
    if (key.includes("slack") || key.includes("discord") || key.includes("teams") || key.includes("telegram") || key.includes("whatsapp") || key.includes("intercom") || key.includes("twilio") || key.includes("zendesk")) return "chat";
    if (key.includes("linear") || key.includes("jira") || key.includes("trello") || key.includes("asana") || key.includes("clickup") || key.includes("monday") || key.includes("todo")) return "kanban";
    if (key.includes("figma") || key.includes("canva") || key.includes("miro") || key.includes("excalidraw") || key.includes("design") || key.includes("blender") || key.includes("spline")) return "palette";
    if (key.includes("cloudinary") || key.includes("unsplash") || key.includes("image") || key.includes("photo")) return "image";
    if (key.includes("youtube") || key.includes("loom") || key.includes("video") || key.includes("mux") || key.includes("ffmpeg")) return "video";
    if (key.includes("spotify") || key.includes("audio") || key.includes("music") || key.includes("eleven")) return "music";
    if (key.includes("stripe") || key.includes("paypal") || key.includes("shopify") || key.includes("billing") || key.includes("square")) return "card";
    if (key.includes("postgres") || key.includes("mysql") || key.includes("sqlite") || key.includes("mongo") || key.includes("redis") || key.includes("supabase") || key.includes("neon") || key.includes("prisma") || key.includes("bigquery") || key.includes("snowflake") || key.includes("clickhouse") || key.includes("db")) return "database";
    if (key.includes("sentry") || key.includes("bug") || key.includes("crash") || key.includes("error")) return "bug";
    if (key.includes("analytics") || key.includes("datadog") || key.includes("grafana") || key.includes("posthog") || key.includes("prometheus") || key.includes("amplitude") || key.includes("metric") || key.includes("looker")) return "chart";
    if (key.includes("auth") || key.includes("clerk") || key.includes("okta") || key.includes("vault") || key.includes("1password") || key.includes("snyk") || key.includes("semgrep") || key.includes("security")) return "shield";
    if (key.includes("playwright") || key.includes("puppeteer") || key.includes("browser") || key.includes("chrome") || key.includes("devtools") || key.includes("firecrawl")) return "browser";
    if (key.includes("docker") || key.includes("kubernetes") || key.includes("k8s") || key.includes("terraform") || key.includes("pulumi") || key.includes("ansible") || key.includes("ssh")) return "server";
    if (key.includes("vercel") || key.includes("netlify") || key.includes("cloudflare") || key.includes("aws") || key.includes("azure") || key.includes("gcp") || key.includes("google cloud") || key.includes("heroku") || key.includes("railway") || key.includes("fly")) return "cloud";
    if (key.includes("ros") || key.includes("robot") || key.includes("drone") || key.includes("gazebo") || key.includes("isaac")) return "bot";
    if (key.includes("arduino") || key.includes("esp") || key.includes("raspberry") || key.includes("gpio") || key.includes("iot") || key.includes("mqtt") || key.includes("hardware") || key.includes("serial")) return "cpu";
    if (key.includes("arxiv") || key.includes("pubmed") || key.includes("bio") || key.includes("chem") || key.includes("science") || key.includes("wolfram") || key.includes("jupyter") || key.includes("math")) return "flask";
    if (key.includes("search") || key.includes("brave") || key.includes("exa") || key.includes("tavily") || key.includes("perplexity") || key.includes("wikipedia")) return "search";
    if (key.includes("book") || key.includes("scholar") || key.includes("paper") || key.includes("wiki") || key.includes("context7")) return "book";
    if (key.includes("gemini") || key.includes("vertex") || key.includes("hugging") || key.includes("ai") || key.includes("ml")) return "spark";
    if (key.includes("shell") || key.includes("terminal") || key.includes("bash") || key.includes("cli")) return "terminal";
    if (key.includes("wordpress") || key.includes("webflow") || key.includes("web")) return "globe";

    if (cat === "google_workspace") return "layers";
    if (cat === "google_dev") return "code";
    if (cat === "cloud_web") return "cloud";
    if (cat === "productivity") return "doc";
    if (cat === "design_media") return "palette";
    if (cat === "dev_infra") return "server";
    if (cat === "devtools_security") return "shield";
    if (cat === "robotics_hardware") return "bot";
    if (cat === "science_research") return "flask";
    return "plugin";
  }

  function createVectorIcon(presetType, category, name, accentHex) {
    const color = /^#[0-9a-fA-F]{6}$/.test(String(accentHex || "")) ? accentHex : "#8b5cf6";
    const wrap = el("span", "mcp-icon-badge");
    wrap.style.backgroundColor = `${color}24`;
    wrap.style.borderColor = `${color}55`;
    wrap.style.color = color;

    const svg = document.createElementNS(SVG_NS, "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("width", "18");
    svg.setAttribute("height", "18");
    svg.setAttribute("fill", "none");
    svg.setAttribute("stroke", "currentColor");
    svg.setAttribute("stroke-width", "1.9");
    svg.setAttribute("stroke-linecap", "round");
    svg.setAttribute("stroke-linejoin", "round");
    svg.setAttribute("aria-hidden", "true");

    const paths = ICON_PATHS[resolveIconKey(presetType, category, name)] || ICON_PATHS.plugin;
    paths.forEach((d) => {
      const p = document.createElementNS(SVG_NS, "path");
      p.setAttribute("d", d);
      svg.appendChild(p);
    });
    wrap.appendChild(svg);
    return wrap;
  }

  function createToggle(checked, onChange) {
    const label = el("label", "toggle");
    const input = document.createElement("input");
    input.type = "checkbox";
    input.checked = Boolean(checked);
    input.addEventListener("change", () => onChange(input.checked));
    const slider = el("span", "toggle-slider");
    label.appendChild(input);
    label.appendChild(slider);
    return label;
  }

  function createPluginsController({ invoke, pickSkillFile, toast, onCountsChanged }) {
    let mcpServers = [];
    let mcpPresets = [];
    let mcpCategories = [];
    let selectedCategory = "all";
    let presetSearch = "";
    let skills = [];
    let activeTab = "mcp";

    const tabMcpBtn = document.getElementById("tabMcpBtn");
    const tabSkillBtn = document.getElementById("tabSkillBtn");
    const paneMcp = document.getElementById("paneMcp");
    const paneSkill = document.getElementById("paneSkill");
    const mcpSummaryText = document.getElementById("mcpSummaryText");
    const mcpPresetCountLabel = document.getElementById("mcpPresetCountLabel");
    const mcpSearchInput = document.getElementById("mcpSearchInput");
    const mcpCategoryChips = document.getElementById("mcpCategoryChips");
    const mcpServerList = document.getElementById("mcpServerList");
    const mcpPresetGrid = document.getElementById("mcpPresetGrid");
    const mcpNameInput = document.getElementById("mcpNameInput");
    const mcpUrlInput = document.getElementById("mcpUrlInput");
    const mcpKeyInput = document.getElementById("mcpKeyInput");
    const mcpPresetTypeInput = document.getElementById("mcpPresetTypeInput");
    const mcpDescInput = document.getElementById("mcpDescInput");
    const mcpClearFormBtn = document.getElementById("mcpClearFormBtn");
    const mcpSaveBtn = document.getElementById("mcpSaveBtn");

    const skillSummaryText = document.getElementById("skillSummaryText");
    const skillList = document.getElementById("skillList");
    const pickSkillFileBtn = document.getElementById("pickSkillFileBtn");
    const skillUrlInput = document.getElementById("skillUrlInput");
    const importSkillUrlBtn = document.getElementById("importSkillUrlBtn");
    const skillNameInput = document.getElementById("skillNameInput");
    const skillDescInput = document.getElementById("skillDescInput");
    const skillContentInput = document.getElementById("skillContentInput");
    const skillSaveBtn = document.getElementById("skillSaveBtn");

    function switchTab(tab) {
      activeTab = tab === "skill" ? "skill" : "mcp";
      tabMcpBtn.classList.toggle("active", activeTab === "mcp");
      tabSkillBtn.classList.toggle("active", activeTab === "skill");
      paneMcp.classList.toggle("active", activeTab === "mcp");
      paneSkill.classList.toggle("active", activeTab === "skill");
    }

    function emitCounts() {
      if (typeof onCountsChanged === "function") {
        onCountsChanged({
          activeMcpCount: mcpServers.filter((s) => s.isEnabled).length,
          activeSkillCount: skills.filter((s) => s.isEnabled).length
        });
      }
    }

    function findPresetAccent(presetType, name) {
      const lowType = String(presetType || "").toLowerCase();
      const lowName = String(name || "").toLowerCase();
      const found = mcpPresets.find(
        (p) => String(p.presetType || "").toLowerCase() === lowType || String(p.name || "").toLowerCase() === lowName
      );
      if (found) return { accent: found.accent, category: found.category };
      return { accent: "#8b5cf6", category: "custom" };
    }

    function renderMcpServers() {
      mcpServerList.textContent = "";
      mcpSummaryText.textContent = `${mcpServers.length} servers · ${mcpServers.filter((s) => s.isEnabled).length} active`;
      if (mcpServers.length === 0) {
        mcpServerList.appendChild(el("div", "muted small", "ยังไม่มี MCP Server — กดเลือก Preset ด้านล่างหรือกรอก Custom Endpoint URL ได้เลย"));
        return;
      }
      mcpServers.forEach((srv) => {
        const meta = findPresetAccent(srv.presetType, srv.name);
        const row = el("div", "plugin-row");
        row.appendChild(createVectorIcon(srv.presetType, meta.category, srv.name, meta.accent));

        const main = el("div", "plugin-row-main");
        const title = el("div", "plugin-row-title");
        title.appendChild(el("span", "", srv.name));
        title.appendChild(el("span", "badge violet", srv.presetType || "custom"));
        const statusCls = srv.status === "connected" ? "badge ok" : srv.status === "error" ? "badge err" : "badge";
        const statusLabel = srv.status === "connected"
          ? `Connected (${(srv.tools || []).length} tools)`
          : srv.status === "error" ? "Error" : "Disconnected";
        title.appendChild(el("span", statusCls, statusLabel));
        main.appendChild(title);
        main.appendChild(el("div", "plugin-row-sub", srv.endpointUrl || ""));
        if (srv.description) main.appendChild(el("div", "plugin-row-sub", srv.description));

        const actions = el("div", "plugin-row-actions");
        const testBtn = el("button", "btn-secondary sm", "Test");
        testBtn.addEventListener("click", async () => {
          testBtn.disabled = true;
          testBtn.textContent = "Testing...";
          try {
            const res = await invoke("mcp:test", { id: srv.id });
            if (res.ok) toast(`เชื่อมต่อ ${srv.name} สำเร็จ (${res.toolCount} tools)`);
            else toast(res.error || "ทดสอบการเชื่อมต่อไม่สำเร็จ", true);
            await refresh();
          } catch (err) {
            toast(err.message || "ทดสอบการเชื่อมต่อไม่สำเร็จ", true);
          } finally {
            testBtn.disabled = false;
            testBtn.textContent = "Test";
          }
        });
        const delBtn = el("button", "btn-danger sm", "ลบ");
        delBtn.addEventListener("click", async () => {
          try {
            await invoke("mcp:delete", { id: srv.id });
            toast(`ลบ ${srv.name} แล้ว`);
            await refresh();
          } catch (err) {
            toast(err.message, true);
          }
        });
        actions.appendChild(createToggle(srv.isEnabled, async (val) => {
          try {
            await invoke("mcp:toggle", { id: srv.id, isEnabled: val });
            await refresh();
          } catch (err) {
            toast(err.message, true);
          }
        }));
        actions.appendChild(testBtn);
        actions.appendChild(delBtn);

        row.appendChild(main);
        row.appendChild(actions);
        mcpServerList.appendChild(row);
      });
    }

    function renderCategoryChips() {
      if (!mcpCategoryChips) return;
      mcpCategoryChips.textContent = "";
      const allChip = el("button", "chip-btn" + (selectedCategory === "all" ? " active" : ""), `ทั้งหมด (${mcpPresets.length})`);
      allChip.type = "button";
      allChip.addEventListener("click", () => {
        selectedCategory = "all";
        renderCategoryChips();
        renderPresets();
      });
      mcpCategoryChips.appendChild(allChip);

      mcpCategories.forEach((cat) => {
        const count = mcpPresets.filter((p) => p.category === cat.id).length;
        if (count === 0) return;
        const chip = el("button", "chip-btn" + (selectedCategory === cat.id ? " active" : ""), `${cat.titleTh || cat.titleEn || cat.id} (${count})`);
        chip.type = "button";
        if (selectedCategory === cat.id && /^#[0-9a-fA-F]{6}$/.test(cat.accent || "")) {
          chip.style.borderColor = cat.accent;
          chip.style.backgroundColor = `${cat.accent}28`;
          chip.style.color = "#ffffff";
        }
        chip.addEventListener("click", () => {
          selectedCategory = cat.id;
          renderCategoryChips();
          renderPresets();
        });
        mcpCategoryChips.appendChild(chip);
      });
    }

    function renderPresets() {
      mcpPresetGrid.textContent = "";
      const q = presetSearch.trim().toLowerCase();
      const catTitleMap = new Map(mcpCategories.map((c) => [c.id, c.titleTh || c.titleEn || c.id]));
      const filtered = mcpPresets.filter((p) => {
        if (selectedCategory !== "all" && p.category !== selectedCategory) return false;
        if (!q) return true;
        return `${p.name || ""} ${p.presetType || ""} ${p.descriptionTh || ""} ${p.descriptionEn || ""} ${p.description || ""}`
          .toLowerCase()
          .includes(q);
      });

      if (mcpPresetCountLabel) {
        mcpPresetCountLabel.textContent = `แสดง ${filtered.length} / ${mcpPresets.length} รายการ (ครบตามมือถือ)`;
      }

      if (filtered.length === 0) {
        mcpPresetGrid.appendChild(el("div", "muted small", "ไม่พบ MCP ที่ตรงกับคำค้นหา"));
        return;
      }

      filtered.forEach((p) => {
        const card = el("button", "preset-card");
        card.type = "button";

        const top = el("div", "preset-card-inner");
        top.appendChild(createVectorIcon(p.presetType, p.category, p.name, p.accent));

        const info = el("div", "preset-card-meta");
        info.appendChild(el("div", "preset-card-title", p.name));
        const tagText = catTitleMap.get(p.category) || p.category || "MCP";
        info.appendChild(el("div", "preset-cat-tag", tagText));
        top.appendChild(info);

        card.appendChild(top);
        card.appendChild(el("div", "preset-card-desc", p.descriptionTh || p.description || p.descriptionEn || ""));

        card.addEventListener("click", () => {
          mcpNameInput.value = p.name || "";
          mcpUrlInput.value = p.defaultUrl || "";
          mcpPresetTypeInput.value = p.presetType || "custom";
          mcpDescInput.value = p.descriptionTh || p.description || "";
          mcpKeyInput.value = "";
          mcpNameInput.scrollIntoView({ behavior: "smooth", block: "center" });
          mcpKeyInput.focus();
          const hint = p.authHintTh ? ` (${p.authHintTh})` : "";
          toast(`ดึงค่า "${p.name}" ลงฟอร์มแล้ว${hint}`);
        });
        mcpPresetGrid.appendChild(card);
      });
    }

    function renderSkills() {
      skillList.textContent = "";
      skillSummaryText.textContent = `${skills.length} skills · ${skills.filter((s) => s.isEnabled).length} active`;
      if (skills.length === 0) {
        skillList.appendChild(el("div", "muted small", "ยังไม่มี Skill — นำเข้าไฟล์ .md จากเครื่อง, วางลิงก์ GitHub, หรือสร้างเองด้านล่างได้เลย"));
        return;
      }
      skills.forEach((sk) => {
        const row = el("div", "plugin-row");
        row.appendChild(createVectorIcon("spark", "google_dev", sk.name, "#a855f7"));

        const main = el("div", "plugin-row-main");
        const title = el("div", "plugin-row-title");
        title.appendChild(el("span", "", sk.name));
        title.appendChild(el("span", "badge violet", sk.category || "Custom"));
        if (sk.source) title.appendChild(el("span", "badge", sk.source.length > 30 ? "URL/File" : sk.source));
        main.appendChild(title);
        if (sk.description) main.appendChild(el("div", "plugin-row-sub", sk.description));

        const actions = el("div", "plugin-row-actions");
        const delBtn = el("button", "btn-danger sm", "ลบ");
        delBtn.addEventListener("click", async () => {
          try {
            await invoke("skills:delete", { id: sk.id });
            toast(`ลบ Skill "${sk.name}" แล้ว`);
            await refresh();
          } catch (err) {
            toast(err.message, true);
          }
        });
        actions.appendChild(createToggle(sk.isEnabled, async (val) => {
          try {
            await invoke("skills:toggle", { id: sk.id, isEnabled: val });
            await refresh();
          } catch (err) {
            toast(err.message, true);
          }
        }));
        actions.appendChild(delBtn);

        row.appendChild(main);
        row.appendChild(actions);
        skillList.appendChild(row);
      });
    }

    async function refresh() {
      const [mcpRes, skRes] = await Promise.all([
        invoke("mcp:list"),
        invoke("skills:list")
      ]);
      mcpServers = Array.isArray(mcpRes.servers) ? mcpRes.servers : [];
      mcpPresets = Array.isArray(mcpRes.presets) ? mcpRes.presets : [];
      mcpCategories = Array.isArray(mcpRes.categories) ? mcpRes.categories : [];
      skills = Array.isArray(skRes.skills) ? skRes.skills : [];
      renderMcpServers();
      renderCategoryChips();
      renderPresets();
      renderSkills();
      emitCounts();
    }

    function clearMcpForm() {
      mcpNameInput.value = "";
      mcpUrlInput.value = "";
      mcpKeyInput.value = "";
      mcpPresetTypeInput.value = "custom";
      mcpDescInput.value = "";
    }

    if (mcpSearchInput) {
      mcpSearchInput.addEventListener("input", (e) => {
        presetSearch = e.target.value || "";
        renderPresets();
      });
    }

    tabMcpBtn.addEventListener("click", () => switchTab("mcp"));
    tabSkillBtn.addEventListener("click", () => switchTab("skill"));
    mcpClearFormBtn.addEventListener("click", clearMcpForm);

    mcpSaveBtn.addEventListener("click", async () => {
      try {
        await invoke("mcp:save", {
          name: mcpNameInput.value.trim(),
          endpointUrl: mcpUrlInput.value.trim(),
          apiKey: mcpKeyInput.value.trim(),
          presetType: mcpPresetTypeInput.value || "custom",
          description: mcpDescInput.value || ""
        });
        clearMcpForm();
        toast("บันทึก MCP Server แล้ว");
        await refresh();
      } catch (err) {
        toast(err.message, true);
      }
    });

    pickSkillFileBtn.addEventListener("click", async () => {
      try {
        const res = await pickSkillFile();
        if (res && !res.canceled && res.ok) {
          toast(`นำเข้า Skill "${res.skill.name}" แล้ว`);
          await refresh();
        }
      } catch (err) {
        toast(err.message, true);
      }
    });

    importSkillUrlBtn.addEventListener("click", async () => {
      const url = skillUrlInput.value.trim();
      if (!url) return toast("กรุณาวาง URL ของไฟล์ Skill (.md)", true);
      importSkillUrlBtn.disabled = true;
      try {
        const res = await invoke("skills:importUrl", { url });
        skillUrlInput.value = "";
        toast(`นำเข้า Skill "${res.skill.name}" จาก URL แล้ว`);
        await refresh();
      } catch (err) {
        toast(err.message, true);
      } finally {
        importSkillUrlBtn.disabled = false;
      }
    });

    skillSaveBtn.addEventListener("click", async () => {
      const md = skillContentInput.value.trim();
      const name = skillNameInput.value.trim();
      if (!md) return toast("กรุณากรอกเนื้อหา Markdown / Instructions", true);
      try {
        const payload = md.startsWith("---")
          ? { markdown: md, name: name || "Custom Skill" }
          : { name: name || "Custom Skill", description: skillDescInput.value.trim(), systemInstructions: md };
        await invoke("skills:save", payload);
        skillNameInput.value = "";
        skillDescInput.value = "";
        skillContentInput.value = "";
        toast("บันทึก Skill แล้ว");
        await refresh();
      } catch (err) {
        toast(err.message, true);
      }
    });

    return { refresh, switchTab };
  }

  window.AetherPlugins = { createPluginsController };
})();
