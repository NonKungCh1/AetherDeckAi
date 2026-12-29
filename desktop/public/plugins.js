(function () {
  "use strict";

  function el(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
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
    let skills = [];
    let activeTab = "mcp";

    const tabMcpBtn = document.getElementById("tabMcpBtn");
    const tabSkillBtn = document.getElementById("tabSkillBtn");
    const paneMcp = document.getElementById("paneMcp");
    const paneSkill = document.getElementById("paneSkill");
    const mcpSummaryText = document.getElementById("mcpSummaryText");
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

    function renderMcpServers() {
      mcpServerList.textContent = "";
      mcpSummaryText.textContent = `${mcpServers.length} servers · ${mcpServers.filter((s) => s.isEnabled).length} active`;
      if (mcpServers.length === 0) {
        mcpServerList.appendChild(el("div", "muted small", "ยังไม่มี MCP Server — กดเลือก Preset ด้านล่างหรือกรอก Custom Endpoint URL ได้เลย"));
        return;
      }
      mcpServers.forEach((srv) => {
        const row = el("div", "plugin-row");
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

    function renderPresets() {
      mcpPresetGrid.textContent = "";
      mcpPresets.forEach((p) => {
        const card = el("button", "preset-card");
        card.type = "button";
        card.appendChild(el("div", "preset-card-title", p.name));
        card.appendChild(el("div", "preset-card-desc", p.description || p.category || ""));
        card.addEventListener("click", () => {
          mcpNameInput.value = p.name || "";
          mcpUrlInput.value = p.defaultUrl || "";
          mcpPresetTypeInput.value = p.presetType || "custom";
          mcpDescInput.value = p.description || "";
          mcpKeyInput.value = "";
          mcpNameInput.scrollIntoView({ behavior: "smooth", block: "center" });
          mcpKeyInput.focus();
          toast(`ดึงค่า Preset "${p.name}" ลงฟอร์มแล้ว — ตรวจสอบ URL/Token แล้วกดบันทึก`);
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
      skills = Array.isArray(skRes.skills) ? skRes.skills : [];
      renderMcpServers();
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
