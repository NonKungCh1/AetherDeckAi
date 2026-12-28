/**
 * AetherDeckAi Website Configuration
 * ----------------------------------
 * Leave `githubRepo` empty to auto-detect on GitHub Pages (`owner.github.io/repo`),
 * or set it explicitly (e.g. "NonKungCh/AetherDeckAi") before deploying to any host.
 *
 * When you release Desktop builds (Windows .exe/.msi, macOS .dmg, Linux .AppImage/.deb)
 * to the SAME GitHub repository Releases, this site automatically enables their download buttons.
 */
window.AETHERDECK_CONFIG = {
  appName: "AetherDeckAi",
  creatorName: "NonKungCh",
  githubRepo: "",
  currentVersion: "2.0.0-bata",
  releaseDate: "2026-12-27",
  androidMinSdk: "Android 7.0+ (API 24)",
  apkFileName: "AetherDeckAi-2.0.0-bata.apk",
  // Optional SHA-256 generated from the current local build; live GitHub Releases override this automatically.
  fallbackApkSha256: "c63215b90403b42dab25a41d24808d767224172544f1fe56f7ba4957c1f7cbe0",
  // Relative path used only if you host an APK directly inside docs/downloads/
  localApkPath: "./downloads/AetherDeckAi-2.0.0-bata.apk",
  highlights: [
    "Multi-Provider AI (OpenAI, Gemini, DeepSeek, Grok, Qwen, Kimi, Opencode, Antigravity, Ollama)",
    "Multi-Model Group Thinking & Synthesizer",
    "MCP Hub & Custom Skills (.md, .zip, GitHub URL)",
    "Linux Workspace & Sandboxed HTML Preview",
    "Encrypted Account Sync (Chats, Settings & API Keys)",
    "Built-in App Update Checker & Notification Alerts"
  ]
};
