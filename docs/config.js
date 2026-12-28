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
  currentVersion: "2.3.0-bata",
  releaseDate: "2026-12-28",
  androidMinSdk: "Android 7.0+ (API 24)",
  apkFileName: "AetherDeckAi-2.3.0-bata.apk",
  // Optional SHA-256 generated from the current local build; live GitHub Releases override this automatically.
  fallbackApkSha256: "43e94ab88ad6865d716899613921b81e901ba66f9aed3064965a430ed913bcb6",
  // Relative path used only if you host an APK directly inside docs/downloads/
  localApkPath: "./downloads/AetherDeckAi-2.3.0-bata.apk",
  desktopVersion: "1.0.0-bata",
  desktopExeFileName: "AetherDeckAi-Desktop-1.0.0-bata.exe",
  fallbackDesktopExeSha256: "9fb71cb95d59b9aae9ea9ec6c5e635cf49ae926ce861bbf78601f3e15901dd8b",
  localDesktopExePath: "./downloads/AetherDeckAi-Desktop-1.0.0-bata-win-x64.zip",
  highlights: [
    "Multi-Provider AI (OpenAI, Gemini, DeepSeek, Grok, Qwen, Kimi, Opencode, Antigravity, Ollama)",
    "Multi-Model Group Thinking & Synthesizer",
    "MCP Hub & Custom Skills (.md, .zip, GitHub URL)",
    "Linux Workspace & Sandboxed HTML Preview",
    "Encrypted Account Sync (Chats, Settings & API Keys)",
    "Built-in App Update Checker & Notification Alerts"
  ]
};
