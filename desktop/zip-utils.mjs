import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";

const MAX_ENTRIES = 2000;
const MAX_TOTAL_BYTES = 250 * 1024 * 1024; // 250 MB safety cap
const DEFAULT_SKIP_DIRS = new Set(["node_modules", ".git", ".gradle", "__pycache__"]);

// Pure JS CRC32 table fallback for Node versions < 22.2 without zlib.crc32
let crcTable = null;
function getCrcTable() {
  if (crcTable) return crcTable;
  crcTable = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    }
    crcTable[i] = c >>> 0;
  }
  return crcTable;
}

export function computeCrc32(buf) {
  if (typeof zlib.crc32 === "function") {
    return zlib.crc32(buf) >>> 0;
  }
  const table = getCrcTable();
  let crc = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    crc = table[(crc ^ buf[i]) & 0xff] ^ (crc >>> 8);
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function toDosDateTime(date = new Date()) {
  const year = Math.max(1980, date.getFullYear());
  const dosTime =
    ((date.getHours() & 0x1f) << 11) |
    ((date.getMinutes() & 0x3f) << 5) |
    ((Math.floor(date.getSeconds() / 2)) & 0x1f);
  const dosDate =
    (((year - 1980) & 0x7f) << 9) |
    (((date.getMonth() + 1) & 0x0f) << 5) |
    (date.getDate() & 0x1f);
  return { dosTime, dosDate };
}

function collectFiles(sourceAbs, baseDir, out, state, skipDirs = DEFAULT_SKIP_DIRS) {
  const stat = fs.lstatSync(sourceAbs);
  if (stat.isSymbolicLink()) return;
  if (stat.isFile()) {
    state.entries += 1;
    state.totalBytes += stat.size;
    if (state.entries > MAX_ENTRIES) {
      throw new Error(`Too many files for archive (limit ${MAX_ENTRIES})`);
    }
    if (state.totalBytes > MAX_TOTAL_BYTES) {
      throw new Error(`Archive input exceeds ${Math.round(MAX_TOTAL_BYTES / (1024 * 1024))} MB limit`);
    }
    const rel = path.relative(baseDir, sourceAbs).replace(/\\/g, "/");
    out.push({ abs: sourceAbs, rel: rel || path.basename(sourceAbs), mtime: stat.mtime, size: stat.size });
    return;
  }
  if (stat.isDirectory()) {
    const dirName = path.basename(sourceAbs);
    if (out.length > 0 && skipDirs.has(dirName)) return;
    const children = fs.readdirSync(sourceAbs);
    if (children.length === 0) {
      const rel = path.relative(baseDir, sourceAbs).replace(/\\/g, "/");
      if (rel) {
        state.entries += 1;
        if (state.entries > MAX_ENTRIES) {
          throw new Error(`Too many entries for archive (limit ${MAX_ENTRIES})`);
        }
        out.push({ abs: sourceAbs, rel: rel.endsWith("/") ? rel : `${rel}/`, isDir: true, mtime: stat.mtime, size: 0 });
      }
      return;
    }
    for (const child of children) {
      if (skipDirs.has(child)) continue;
      collectFiles(path.join(sourceAbs, child), baseDir, out, state, skipDirs);
    }
  }
}

/**
 * Creates a standard ZIP archive using pure Node zlib (zero external dependencies).
 * @param {string[]} sourcePaths Absolute file or directory paths
 * @param {string} outZipPath Absolute path of target .zip file
 * @param {{ baseDir?: string, skipDirs?: Set<string> }} [options]
 */
export function createZipArchive(sourcePaths, outZipPath, options = {}) {
  const list = Array.isArray(sourcePaths) ? sourcePaths.filter(Boolean) : [sourcePaths];
  if (list.length === 0) throw new Error("No source paths provided");
  const resolvedOut = path.resolve(outZipPath);
  const items = [];
  const state = { entries: 0, totalBytes: 0 };

  for (const src of list) {
    const abs = path.resolve(src);
    if (!fs.existsSync(abs)) {
      throw new Error(`Source path not found: ${src}`);
    }
    const stat = fs.lstatSync(abs);
    if (stat.isSymbolicLink()) continue;
    const baseDir = options.baseDir
      ? path.resolve(options.baseDir)
      : stat.isDirectory()
        ? path.dirname(abs)
        : path.dirname(abs);
    collectFiles(abs, baseDir, items, state, options.skipDirs || DEFAULT_SKIP_DIRS);
  }

  if (items.length === 0) throw new Error("No files found to compress");

  const localChunks = [];
  const centralChunks = [];
  let offset = 0;

  for (const item of items) {
    const normalizedName = item.rel.replace(/^[A-Za-z]:/, "").replace(/^\/+/, "");
    const nameBuf = Buffer.from(normalizedName, "utf8");
    const isDir = Boolean(item.isDir);
    const rawData = isDir ? Buffer.alloc(0) : fs.readFileSync(item.abs);
    const crc = computeCrc32(rawData);
    const useDeflate = !isDir && rawData.length > 64;
    const compressed = useDeflate ? zlib.deflateRawSync(rawData, { level: 6 }) : rawData;
    const method = useDeflate && compressed.length < rawData.length ? 8 : 0;
    const payload = method === 8 ? compressed : rawData;
    const { dosTime, dosDate } = toDosDateTime(item.mtime || new Date());
    const gpFlag = 0x0800; // UTF-8 filename flag

    // Local file header (30 bytes + name)
    const lfh = Buffer.alloc(30);
    lfh.writeUInt32LE(0x04034b50, 0);
    lfh.writeUInt16LE(20, 4);
    lfh.writeUInt16LE(gpFlag, 6);
    lfh.writeUInt16LE(method, 8);
    lfh.writeUInt16LE(dosTime, 10);
    lfh.writeUInt16LE(dosDate, 12);
    lfh.writeUInt32LE(crc, 14);
    lfh.writeUInt32LE(payload.length, 18);
    lfh.writeUInt32LE(rawData.length, 22);
    lfh.writeUInt16LE(nameBuf.length, 26);
    lfh.writeUInt16LE(0, 28);
    localChunks.push(lfh, nameBuf, payload);

    // Central directory header (46 bytes + name)
    const cdh = Buffer.alloc(46);
    cdh.writeUInt32LE(0x02014b50, 0);
    cdh.writeUInt16LE(20, 4);
    cdh.writeUInt16LE(20, 6);
    cdh.writeUInt16LE(gpFlag, 8);
    cdh.writeUInt16LE(method, 10);
    cdh.writeUInt16LE(dosTime, 12);
    cdh.writeUInt16LE(dosDate, 14);
    cdh.writeUInt32LE(crc, 16);
    cdh.writeUInt32LE(payload.length, 20);
    cdh.writeUInt32LE(rawData.length, 24);
    cdh.writeUInt16LE(nameBuf.length, 28);
    cdh.writeUInt16LE(0, 30);
    cdh.writeUInt16LE(0, 32);
    cdh.writeUInt16LE(0, 34);
    cdh.writeUInt16LE(0, 36);
    cdh.writeUInt32LE(isDir ? 0x10 : 0, 38);
    cdh.writeUInt32LE(offset, 42);
    centralChunks.push(cdh, nameBuf);

    offset += lfh.length + nameBuf.length + payload.length;
  }

  const centralDirBuf = Buffer.concat(centralChunks);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(0, 4);
  eocd.writeUInt16LE(0, 6);
  eocd.writeUInt16LE(items.length, 8);
  eocd.writeUInt16LE(items.length, 10);
  eocd.writeUInt32LE(centralDirBuf.length, 12);
  eocd.writeUInt32LE(offset, 16);
  eocd.writeUInt16LE(0, 20);

  fs.mkdirSync(path.dirname(resolvedOut), { recursive: true });
  const zipBuf = Buffer.concat([...localChunks, centralDirBuf, eocd]);
  fs.writeFileSync(resolvedOut, zipBuf);

  return {
    zipPath: resolvedOut,
    entryCount: items.length,
    uncompressedBytes: state.totalBytes,
    zipBytes: zipBuf.length,
    entries: items.slice(0, 100).map((it) => it.rel)
  };
}

function findEocdOffset(buf) {
  const minOffset = Math.max(0, buf.length - 65557);
  for (let i = buf.length - 22; i >= minOffset; i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) {
      return i;
    }
  }
  return -1;
}

function safeResolveEntry(destRoot, rawEntryName) {
  const cleaned = String(rawEntryName || "").replace(/\\/g, "/");
  if (!cleaned || cleaned.includes("\0")) {
    throw new Error(`Invalid archive entry name: ${rawEntryName}`);
  }
  if (/^[A-Za-z]:/.test(cleaned) || cleaned.startsWith("/")) {
    throw new Error(`Zip Slip blocked (absolute path): ${rawEntryName}`);
  }
  const parts = cleaned.split("/");
  if (parts.some((p) => p === "..")) {
    throw new Error(`Zip Slip blocked (parent traversal): ${rawEntryName}`);
  }
  const resolved = path.resolve(destRoot, cleaned);
  const rootWithSep = destRoot.endsWith(path.sep) ? destRoot : destRoot + path.sep;
  if (resolved !== destRoot && !resolved.startsWith(rootWithSep)) {
    throw new Error(`Zip Slip blocked (escapes destination): ${rawEntryName}`);
  }
  return { resolved, cleaned };
}

/**
 * Safely extracts a ZIP archive using pure Node zlib with Zip Slip and zip-bomb protection.
 * @param {string} zipPath Absolute path of .zip file
 * @param {string} destDir Absolute path of extraction directory
 */
export function extractZipArchive(zipPath, destDir) {
  const resolvedZip = path.resolve(zipPath);
  const destRoot = path.resolve(destDir);
  if (!fs.existsSync(resolvedZip)) {
    throw new Error(`ZIP file not found: ${zipPath}`);
  }
  const stat = fs.statSync(resolvedZip);
  if (stat.size > MAX_TOTAL_BYTES) {
    throw new Error(`ZIP file exceeds ${Math.round(MAX_TOTAL_BYTES / (1024 * 1024))} MB limit`);
  }

  const buf = fs.readFileSync(resolvedZip);
  const eocdOffset = findEocdOffset(buf);
  if (eocdOffset < 0) {
    throw new Error("Invalid or corrupted ZIP archive (EOCD record missing)");
  }

  const totalEntries = buf.readUInt16LE(eocdOffset + 10);
  const cdOffset = buf.readUInt32LE(eocdOffset + 16);
  if (totalEntries > MAX_ENTRIES) {
    throw new Error(`ZIP exceeds maximum entry limit (${MAX_ENTRIES})`);
  }

  fs.mkdirSync(destRoot, { recursive: true });
  const extracted = [];
  let totalUncompressed = 0;
  let pos = cdOffset;

  for (let i = 0; i < totalEntries; i++) {
    if (pos + 46 > buf.length || buf.readUInt32LE(pos) !== 0x02014b50) {
      throw new Error("Corrupted ZIP central directory");
    }
    const gpFlag = buf.readUInt16LE(pos + 8);
    if ((gpFlag & 0x01) !== 0) {
      throw new Error("Encrypted ZIP entries are not supported");
    }
    const method = buf.readUInt16LE(pos + 10);
    const expectedCrc = buf.readUInt32LE(pos + 16);
    const compressedSize = buf.readUInt32LE(pos + 20);
    const uncompressedSize = buf.readUInt32LE(pos + 24);
    const nameLen = buf.readUInt16LE(pos + 28);
    const extraLen = buf.readUInt16LE(pos + 30);
    const commentLen = buf.readUInt16LE(pos + 32);
    const externalAttr = buf.readUInt32LE(pos + 38);
    const localHeaderOffset = buf.readUInt32LE(pos + 42);
    const rawName = buf.subarray(pos + 46, pos + 46 + nameLen).toString("utf8");
    pos += 46 + nameLen + extraLen + commentLen;

    // Validate path strictly BEFORE reading or creating anything on disk
    const { resolved, cleaned } = safeResolveEntry(destRoot, rawName);

    // Block Unix symlinks (mode 0120000)
    const unixMode = (externalAttr >>> 16) & 0xf000;
    if (unixMode === 0xa000) {
      continue;
    }

    if (cleaned.endsWith("/")) {
      fs.mkdirSync(resolved, { recursive: true });
      continue;
    }

    if (totalUncompressed + uncompressedSize > MAX_TOTAL_BYTES) {
      throw new Error(`Extraction blocked: total size exceeds ${Math.round(MAX_TOTAL_BYTES / (1024 * 1024))} MB limit`);
    }

    if (localHeaderOffset + 30 > buf.length || buf.readUInt32LE(localHeaderOffset) !== 0x04034b50) {
      throw new Error(`Corrupted local header for ${rawName}`);
    }
    const localNameLen = buf.readUInt16LE(localHeaderOffset + 26);
    const localExtraLen = buf.readUInt16LE(localHeaderOffset + 28);
    const dataStart = localHeaderOffset + 30 + localNameLen + localExtraLen;
    const dataEnd = dataStart + compressedSize;
    if (dataEnd > buf.length) {
      throw new Error(`Truncated ZIP entry data for ${rawName}`);
    }

    const compressedData = buf.subarray(dataStart, dataEnd);
    let outData;
    if (method === 0) {
      outData = compressedData;
    } else if (method === 8) {
      const remaining = MAX_TOTAL_BYTES - totalUncompressed;
      outData = zlib.inflateRawSync(compressedData, { maxOutputLength: remaining });
    } else {
      throw new Error(`Unsupported ZIP compression method (${method}) for ${rawName}`);
    }

    totalUncompressed += outData.length;
    if (totalUncompressed > MAX_TOTAL_BYTES) {
      throw new Error(`Extraction blocked: uncompressed output exceeds ${Math.round(MAX_TOTAL_BYTES / (1024 * 1024))} MB limit`);
    }

    if (expectedCrc !== 0 && computeCrc32(outData) !== expectedCrc) {
      throw new Error(`CRC checksum mismatch for ${rawName}`);
    }

    fs.mkdirSync(path.dirname(resolved), { recursive: true });
    fs.writeFileSync(resolved, outData);
    extracted.push(cleaned);
  }

  return {
    zipPath: resolvedZip,
    destDir: destRoot,
    extractedCount: extracted.length,
    totalUncompressedBytes: totalUncompressed,
    files: extracted.slice(0, 100)
  };
}
