import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT_DIR = path.resolve(__dirname, "..");
const RELEASE_DIR = path.join(ROOT_DIR, "release");

const pkg = JSON.parse(fs.readFileSync(path.join(__dirname, "package.json"), "utf8"));
const VERSION = pkg.version || "1.0.1-bata";
const EXPECTED_EXE = path.join(RELEASE_DIR, `AetherDeckAi-Desktop-${VERSION}.exe`);

function run(cmd, args, opts = {}) {
  const isWin = process.platform === "win32";
  if (isWin && cmd.endsWith(".cmd")) {
    const q = (s) => (/\s/.test(s) ? `"${s}"` : s);
    return execFileSync(cmd, args.map(q), { stdio: "inherit", shell: true, cwd: __dirname, ...opts });
  }
  return execFileSync(cmd, args, { stdio: "inherit", cwd: __dirname, ...opts });
}

if (!fs.existsSync(path.join(__dirname, "node_modules", "electron-builder"))) {
  console.error("Missing Electron dependencies. Run `npm install` inside desktop/ first.");
  process.exit(1);
}

const skipSignEdit = process.env.SKIP_WIN_CODESIGN === "1" || process.argv.includes("--no-sign-edit");
const builderArgs = ["electron-builder", "--win", "portable", "--x64", "--publish", "never"];
if (skipSignEdit) builderArgs.push("-c.win.signAndEditExecutable=false");
console.log(`Building native Electron Windows EXE (no WebApp, no Edge/Chrome wrapper) v${VERSION}...`);
const npxCmd = process.platform === "win32" ? "npx.cmd" : "npx";
run(npxCmd, builderArgs);

if (!fs.existsSync(EXPECTED_EXE)) {
  throw new Error(`Expected EXE not found at ${EXPECTED_EXE}`);
}
const sizeMb = (fs.statSync(EXPECTED_EXE).size / (1024 * 1024)).toFixed(1);
console.log(`\n=== ELECTRON EXE BUILD COMPLETE ===`);
console.log(`Output: ${EXPECTED_EXE} (${sizeMb} MB)`);
