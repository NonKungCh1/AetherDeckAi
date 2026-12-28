import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import crypto from "node:crypto";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT_DIR = path.resolve(__dirname, "..");
const PUBLIC_DIR = path.join(__dirname, "public");
const RELEASE_DIR = path.join(ROOT_DIR, "release");
const DOCS_DOWNLOADS_DIR = path.join(ROOT_DIR, "docs", "downloads");

const pkg = JSON.parse(fs.readFileSync(path.join(__dirname, "package.json"), "utf8"));
const VERSION = pkg.version || "1.0.0-bata";
const EXE_NAME = `AetherDeckAi-Desktop-${VERSION}.exe`;
const NODE_VERSION = process.version; // e.g. v22.24.0
const WIN_NODE_URL = `https://nodejs.org/dist/${NODE_VERSION}/win-x64/node.exe`;
const WIN_NODE_SHA_URL = `https://nodejs.org/dist/${NODE_VERSION}/SHASUMS256.txt`;

const BUILD_DIR = fs.mkdtempSync(path.join(os.tmpdir(), "aetherdeck-sea-"));
const CACHE_NODE_EXE = path.join(os.tmpdir(), `node-${NODE_VERSION}-win-x64.exe`);

async function downloadFile(url, dest) {
  console.log(`Downloading ${url} ...`);
  const resp = await fetch(url);
  if (!resp.ok) {
    throw new Error(`Download failed: HTTP ${resp.status} for ${url}`);
  }
  const buf = Buffer.from(await resp.arrayBuffer());
  fs.writeFileSync(dest, buf);
  return buf;
}

async function ensureWindowsNodeExe() {
  const shaTextResp = await fetch(WIN_NODE_SHA_URL);
  if (!shaTextResp.ok) {
    throw new Error(`Failed to fetch SHASUMS256.txt (HTTP ${shaTextResp.status})`);
  }
  const shaText = await shaTextResp.text();
  const shaLine = shaText
    .split(/\r?\n/)
    .find((line) => line.trim().endsWith("win-x64/node.exe"));
  if (!shaLine) {
    throw new Error(`Could not find win-x64/node.exe checksum for ${NODE_VERSION}`);
  }
  const expectedSha = shaLine.trim().split(/\s+/)[0].toLowerCase();

  if (fs.existsSync(CACHE_NODE_EXE)) {
    const actualSha = crypto
      .createHash("sha256")
      .update(fs.readFileSync(CACHE_NODE_EXE))
      .digest("hex");
    if (actualSha === expectedSha) {
      console.log(`Using cached Windows node.exe (${NODE_VERSION})`);
      return CACHE_NODE_EXE;
    }
    fs.unlinkSync(CACHE_NODE_EXE);
  }

  const buf = await downloadFile(WIN_NODE_URL, CACHE_NODE_EXE);
  const actualSha = crypto.createHash("sha256").update(buf).digest("hex");
  if (actualSha !== expectedSha) {
    fs.unlinkSync(CACHE_NODE_EXE);
    throw new Error(`Checksum mismatch for Windows node.exe! Expected ${expectedSha}, got ${actualSha}`);
  }
  console.log(`Verified official Node.js ${NODE_VERSION} win-x64/node.exe SHA-256`);
  return CACHE_NODE_EXE;
}

function buildEmbeddedAssets() {
  const assets = {};
  const walk = (dir, prefix = "") => {
    for (const ent of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, ent.name);
      const rel = `${prefix}/${ent.name}`;
      if (ent.isDirectory()) {
        walk(full, rel);
      } else if (ent.isFile()) {
        assets[rel] = fs.readFileSync(full).toString("base64");
      }
    }
  };
  walk(PUBLIC_DIR);
  return assets;
}

function convertServerToCjs(assets) {
  let src = fs.readFileSync(path.join(__dirname, "server.mjs"), "utf8");
  const replacements = [
    ['import http from "node:http";', 'const http = require("node:http");'],
    ['import fs from "node:fs";', 'const fs = require("node:fs");'],
    ['import path from "node:path";', 'const path = require("node:path");'],
    ['import os from "node:os";', 'const os = require("node:os");'],
    ['import crypto from "node:crypto";', 'const crypto = require("node:crypto");'],
    ['import { spawn } from "node:child_process";', 'const { spawn } = require("node:child_process");'],
    ['import { fileURLToPath } from "node:url";', ""],
    [
      "const __dirname = path.dirname(fileURLToPath(import.meta.url));",
      "const __appDir = path.dirname(process.execPath);"
    ],
    [
      'const PUBLIC_DIR = path.join(__dirname, "public");',
      'const PUBLIC_DIR = path.join(__appDir, "public");'
    ]
  ];
  for (const [from, to] of replacements) {
    if (!src.includes(from)) {
      throw new Error(`Expected line not found in server.mjs: ${from}`);
    }
    src = src.replace(from, to);
  }
  const header = `globalThis.__EMBEDDED_ASSETS__ = ${JSON.stringify(assets)};\n`;
  return header + src;
}

async function main() {
  try {
    const assets = buildEmbeddedAssets();
    console.log(`Embedded ${Object.keys(assets).length} UI assets: ${Object.keys(assets).join(", ")}`);

    const bundlePath = path.join(BUILD_DIR, "server.cjs");
    fs.writeFileSync(bundlePath, convertServerToCjs(assets), "utf8");

    // Syntax check the generated CJS bundle before embedding
    execFileSync(process.execPath, ["--check", bundlePath], { stdio: "inherit" });

    const blobPath = path.join(BUILD_DIR, "sea-prep.blob");
    const seaConfigPath = path.join(BUILD_DIR, "sea-config.json");
    fs.writeFileSync(
      seaConfigPath,
      JSON.stringify(
        {
          main: bundlePath,
          output: blobPath,
          disableExperimentalSEAWarning: true,
          useSnapshot: false,
          useCodeCache: false
        },
        null,
        2
      ),
      "utf8"
    );

    console.log("Generating Node.js SEA blob...");
    execFileSync(process.execPath, ["--experimental-sea-config", seaConfigPath], { stdio: "inherit" });

    const baseNodeExe = await ensureWindowsNodeExe();
    fs.mkdirSync(RELEASE_DIR, { recursive: true });
    fs.mkdirSync(DOCS_DOWNLOADS_DIR, { recursive: true });

    const outExe = path.join(RELEASE_DIR, EXE_NAME);
    fs.copyFileSync(baseNodeExe, outExe);

function stripPeSignature(exePath) {
  const buf = fs.readFileSync(exePath);
  if (buf[0] !== 0x4d || buf[1] !== 0x5a) return false;
  const peOff = buf.readUInt32LE(0x3c);
  if (buf.subarray(peOff, peOff + 4).toString("ascii") !== "PE\0\0") return false;
  const optOff = peOff + 24;
  const magic = buf.readUInt16LE(optOff);
  if (magic !== 0x020b) return false; // PE32+ (x86_64)
  const numDirs = buf.readUInt32LE(optOff + 108);
  if (numDirs <= 4) return false;
  const secDirOff = optOff + 112 + 4 * 8;
  const certOff = buf.readUInt32LE(secDirOff);
  const certSize = buf.readUInt32LE(secDirOff + 4);
  if (certOff > 0 && certSize > 0 && certOff + certSize === buf.length) {
    buf.writeUInt32LE(0, secDirOff);
    buf.writeUInt32LE(0, secDirOff + 4);
    fs.writeFileSync(exePath, buf.subarray(0, certOff));
    return true;
  }
  return false;
}

function updatePeChecksum(exePath) {
  const buf = fs.readFileSync(exePath);
  const peOff = buf.readUInt32LE(0x3c);
  const checksumOff = peOff + 24 + 64;
  buf.writeUInt32LE(0, checksumOff);
  let sum = 0;
  for (let i = 0; i + 1 < buf.length; i += 2) {
    sum += buf.readUInt16LE(i);
    sum = (sum & 0xffffffff) + Math.floor(sum / 0x100000000);
  }
  if (buf.length % 2 === 1) {
    sum += buf[buf.length - 1];
  }
  sum = (sum & 0xffff) + (sum >>> 16);
  sum = (sum & 0xffff) + (sum >>> 16);
  const finalChecksum = (sum + buf.length) >>> 0;
  buf.writeUInt32LE(finalChecksum, checksumOff);
  fs.writeFileSync(exePath, buf);
}

    if (stripPeSignature(outExe)) {
      console.log("Stripped upstream Node.js Authenticode signature (clean unsigned PE before injection).");
    }

    console.log("Injecting SEA blob into Windows executable via postject...");
    const postjectArgs = [
      "--yes",
      "postject",
      outExe,
      "NODE_SEA_BLOB",
      blobPath,
      "--sentinel-fuse",
      "NODE_SEA_FUSE_fce680ab2cc467b6e072b8b5df1996b2"
    ];
    if (process.platform === "win32") {
      // Node.js 20.12+/22 blocks spawning .cmd without shell: true (CVE-2024-27980 / EINVAL).
      const quote = (s) => (/\s/.test(s) ? `"${s}"` : s);
      execFileSync("npx.cmd", postjectArgs.map(quote), { stdio: "inherit", shell: true });
    } else {
      execFileSync("npx", postjectArgs, { stdio: "inherit" });
    }

function setPeGuiSubsystem(exePath) {
  const buf = fs.readFileSync(exePath);
  const peOff = buf.readUInt32LE(0x3c);
  const optOff = peOff + 24;
  // IMAGE_SUBSYSTEM_WINDOWS_GUI = 2 (no black console window on Windows)
  const subsystemOff = optOff + 68;
  buf.writeUInt16LE(2, subsystemOff);
  fs.writeFileSync(exePath, buf);
}

    // Verify valid Windows PE ("MZ") header, switch to GUI subsystem (no black console), and update checksum
    const fd = fs.openSync(outExe, "r");
    const magic = Buffer.alloc(2);
    fs.readSync(fd, magic, 0, 2, 0);
    fs.closeSync(fd);
    if (magic[0] !== 0x4d || magic[1] !== 0x5a) {
      throw new Error("Generated file does not have a valid Windows PE (MZ) header!");
    }
    setPeGuiSubsystem(outExe);
    updatePeChecksum(outExe);
    console.log("Set PE subsystem to WINDOWS_GUI (no console window) and updated checksum.");

    // Keep raw .exe in release/ for GitHub Releases, and place a ~32MB zipped .exe in docs/downloads/
    // so GitHub/Pages pushes never drop the 84MB uncompressed binary.
    const zipName = `AetherDeckAi-Desktop-${VERSION}-win-x64.zip`;
    const docsZipPath = path.join(DOCS_DOWNLOADS_DIR, zipName);
    if (fs.existsSync(docsZipPath)) fs.unlinkSync(docsZipPath);
    if (process.platform === "win32") {
      execFileSync(
        "powershell",
        [
          "-NoProfile",
          "-Command",
          `Compress-Archive -Path '${outExe.replace(/'/g, "''")}' -DestinationPath '${docsZipPath.replace(/'/g, "''")}' -Force`
        ],
        { stdio: "inherit" }
      );
    } else {
      execFileSync("zip", ["-j", "-9", docsZipPath, outExe], { stdio: "inherit" });
    }

    const oldDocsExe = path.join(DOCS_DOWNLOADS_DIR, EXE_NAME);
    if (fs.existsSync(oldDocsExe)) fs.unlinkSync(oldDocsExe);

    const stat = fs.statSync(outExe);
    const zipStat = fs.statSync(docsZipPath);
    const sha256 = crypto.createHash("sha256").update(fs.readFileSync(outExe)).digest("hex");
    const zipSha256 = crypto.createHash("sha256").update(fs.readFileSync(docsZipPath)).digest("hex");
    console.log("\n=== BUILD SUCCESS ===");
    console.log(`EXE    : ${outExe}`);
    console.log(`Size   : ${(stat.size / (1024 * 1024)).toFixed(1)} MB (${stat.size} bytes)`);
    console.log(`SHA256 : ${sha256}`);
    console.log(`ZIP    : ${docsZipPath}`);
    console.log(`ZSize  : ${(zipStat.size / (1024 * 1024)).toFixed(1)} MB (${zipStat.size} bytes)`);
    console.log(`ZSHA256: ${zipSha256}`);
  } finally {
    fs.rmSync(BUILD_DIR, { recursive: true, force: true });
  }
}

main().catch((err) => {
  console.error("EXE build failed:", err);
  process.exit(1);
});
