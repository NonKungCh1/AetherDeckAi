chrome.runtime.onMessage.addListener((cmd, _sender, sendResponse) => {
  try {
    if (cmd.action === "read_page") {
      const text = (document.body?.innerText || "").replace(/\s+/g, " ").trim().slice(0, 6000);
      const controls = Array.from(document.querySelectorAll("a, button, input, textarea, select"))
        .slice(0, 40)
        .map((el) => ({
          tag: el.tagName.toLowerCase(),
          text: (el.innerText || el.getAttribute("placeholder") || el.getAttribute("aria-label") || "").trim().slice(0, 60),
          selector: el.id
            ? `#${el.id}`
            : el.getAttribute("name")
              ? `${el.tagName.toLowerCase()}[name="${el.getAttribute("name")}"]`
              : el.tagName.toLowerCase()
        }));
      sendResponse({ ok: true, result: { title: document.title, url: location.href, text, controls } });
      return true;
    }

    if (cmd.action === "click") {
      const target = cmd.selector
        ? document.querySelector(cmd.selector)
        : Array.from(document.querySelectorAll("a, button, [role='button']")).find((el) =>
            (el.innerText || "").toLowerCase().includes(String(cmd.text || "").toLowerCase())
          );
      if (!target) {
        sendResponse({ ok: false, error: `Element not found (${cmd.selector || cmd.text})` });
        return true;
      }
      target.click();
      sendResponse({ ok: true, result: { clicked: target.tagName, text: (target.innerText || "").slice(0, 80) } });
      return true;
    }

    if (cmd.action === "type") {
      const el = cmd.selector ? document.querySelector(cmd.selector) : document.querySelector("input, textarea");
      if (!el) {
        sendResponse({ ok: false, error: `Input not found (${cmd.selector})` });
        return true;
      }
      el.focus();
      el.value = String(cmd.text || "");
      el.dispatchEvent(new Event("input", { bubbles: true }));
      el.dispatchEvent(new Event("change", { bubbles: true }));
      sendResponse({ ok: true, result: { typed: true, selector: cmd.selector || el.tagName } });
      return true;
    }

    if (cmd.action === "scroll") {
      const dir = String(cmd.direction || "down").toLowerCase();
      if (dir === "top") window.scrollTo({ top: 0, behavior: "smooth" });
      else if (dir === "bottom") window.scrollTo({ top: document.body.scrollHeight, behavior: "smooth" });
      else if (dir === "up") window.scrollBy({ top: -600, behavior: "smooth" });
      else window.scrollBy({ top: 600, behavior: "smooth" });
      sendResponse({ ok: true, result: { scrolled: dir, y: window.scrollY } });
      return true;
    }

    sendResponse({ ok: false, error: `Unsupported action: ${cmd.action}` });
  } catch (e) {
    sendResponse({ ok: false, error: e.message || "DOM error" });
  }
  return true;
});
