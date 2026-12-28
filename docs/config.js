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
  currentVersion: "2.1.0-bata",
  releaseDate: "2026-12-28",
  androidMinSdk: "Android 7.0+ (API 24)",
  apkFileName: "AetherDeckAi-2.1.0-bata.apk",
  // Optional SHA-256 generated from the current local build; live GitHub Releases override this automatically.
  fallbackApkSha256: "1d1d0e485ad8fdfdec05fb67fa5365a56bec35bea6e5153f673e663c94b5b872",
  // Relative path used only if you host an APK directly inside docs/downloads/
  localApkPath: "./downloads/AetherDeckAi-2.1.0-bata.apk",
  highlights: [
    "Multi-Provider AI (OpenAI, Gemini, DeepSeek, Grok, Qwen, Kimi, Opencode, Antigravity, Ollama)",
    "Multi-Model Group Thinking & Synthesizer",
    "MCP Hub & Custom Skills (.md, .zip, GitHub URL)",
    "Linux Workspace & Sandboxed HTML Preview",
    "Encrypted Account Sync (Chats, Settings & API Keys)",
    "Built-in App Update Checker & Notification Alerts"
  ]
};
