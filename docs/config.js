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
  currentVersion: "2.3.2-bata",
  releaseDate: "2026-12-29",
  androidMinSdk: "Android 7.0+ (API 24)",
  apkFileName: "AetherDeckAi-2.3.2-bata.apk",
  // Optional SHA-256 generated from the current local build; live GitHub Releases override this automatically.
  fallbackApkSha256: "19b8a570fe884776ad06157eb81c0d3fa2d45659ae8e3fe82a7f281f8ec1d664",
  // Relative path used only if you host an APK directly inside docs/downloads/
  localApkPath: "./downloads/AetherDeckAi-2.3.2-bata.apk",
  desktopVersion: "1.0.2-bata",
  desktopExeFileName: "AetherDeckAi-Desktop-Setup-1.0.2-bata.exe",
  fallbackDesktopExeSha256: "ef170447d1656d28bfd7f34ed529c61936655900f6129b095fe96d0a30d95725",
  localDesktopExePath: "./downloads/AetherDeckAi-Desktop-1.0.2-bata.zip",
  highlights: [
    "Multi-Provider AI (OpenAI, Gemini, DeepSeek, Grok, Qwen, Kimi, Opencode, Antigravity, Ollama)",
    "Multi-Model Group Thinking & Synthesizer",
    "MCP Hub & Custom Skills (.md, .zip, GitHub URL)",
    "Linux Workspace & Sandboxed HTML Preview",
    "Encrypted Account Sync (Chats, Settings & API Keys)",
    "Built-in App Update Checker & Notification Alerts"
  ]
};
