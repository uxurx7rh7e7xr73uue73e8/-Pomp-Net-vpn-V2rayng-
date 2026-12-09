const http = require('http');
const https = require('https');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const zlib = require('zlib');

const PORT = 3000;
const PUBLIC_DIR = path.resolve(__dirname, 'public');
const APK_BUILD_PATH = path.resolve(__dirname, 'app/build/outputs/apk/debug/app-debug.apk');
const ZIP_PUBLIC_PATH = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG.zip');
const ALL_ANDROID_APK_PATH = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG-All-Android.apk');
const ALL_ANDROID_ZIP_PATH = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG-All-Android.zip');
const ARM64_APK_PATH = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG-arm64.apk');
const ARM64_ZIP_PATH = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG-arm64.zip');
const ARMV7_APK_PATH = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG-armv7.apk');

const apkHashCache = new Map();

const OFFICIAL_GITHUB_API = 'https://api.github.com/repos/2dust/v2rayNG/releases/latest';
const TRUSTED_DOWNLOAD_PREFIX = 'https://github.com/2dust/v2rayNG/releases/download/';

let cachedRelease = null;
let cachedReleaseAt = 0;
const RELEASE_CACHE_TTL_MS = 15 * 60 * 1000;

const MIRROR_CACHE_PATH = path.join(PUBLIC_DIR, '.cdn-mirrors.json');

const CDN_MIRRORS = {
  arm64: {
    filename: 'Mohammad-V2RayNG-arm64.apk',
    getFilePath: () => ARM64_APK_PATH,
    sha256: null,
    tmpPageUrl: null,
    gofileUrl: null,
    cachedDirectUrl: null,
    cachedAt: 0,
    inFlightPromise: null
  },
  universal: {
    filename: 'Mohammad-V2RayNG.apk',
    getFilePath: () => resolveLocalApkPath(),
    sha256: null,
    tmpPageUrl: null,
    gofileUrl: null,
    cachedDirectUrl: null,
    cachedAt: 0,
    inFlightPromise: null
  },
  armv7: {
    filename: 'Mohammad-V2RayNG-armv7.apk',
    getFilePath: () => ARMV7_APK_PATH,
    sha256: null,
    tmpPageUrl: null,
    gofileUrl: null,
    cachedDirectUrl: null,
    cachedAt: 0,
    inFlightPromise: null
  },
  all: {
    filename: 'Mohammad-V2RayNG-All-Android.apk',
    getFilePath: () => (fs.existsSync(ALL_ANDROID_APK_PATH) ? ALL_ANDROID_APK_PATH : resolveLocalApkPath()),
    sha256: null,
    tmpPageUrl: null,
    gofileUrl: null,
    cachedDirectUrl: null,
    cachedAt: 0,
    inFlightPromise: null
  }
};

function loadMirrorCache() {
  try {
    if (!fs.existsSync(MIRROR_CACHE_PATH)) return;
    const raw = JSON.parse(fs.readFileSync(MIRROR_CACHE_PATH, 'utf8'));
    if (!raw || typeof raw !== 'object') return;
    for (const key of Object.keys(CDN_MIRRORS)) {
      const saved = raw[key];
      const entry = CDN_MIRRORS[key];
      const filePath = entry.getFilePath();
      if (!saved || !filePath || !fs.existsSync(filePath)) continue;
      const currentSha = getFileSha256Sync(filePath, fs.statSync(filePath));
      if (saved.sha256 && saved.sha256 === currentSha) {
        entry.sha256 = saved.sha256;
        entry.tmpPageUrl = saved.tmpPageUrl || null;
        entry.gofileUrl = saved.gofileUrl || null;
        entry.cachedDirectUrl = saved.cachedDirectUrl || null;
        entry.cachedAt = saved.cachedAt || 0;
      }
    }
  } catch (_) {}
}

function saveMirrorCache() {
  try {
    const out = {};
    for (const key of Object.keys(CDN_MIRRORS)) {
      const e = CDN_MIRRORS[key];
      out[key] = {
        sha256: e.sha256,
        tmpPageUrl: e.tmpPageUrl,
        gofileUrl: e.gofileUrl,
        cachedDirectUrl: e.cachedDirectUrl,
        cachedAt: e.cachedAt
      };
    }
    fs.writeFileSync(MIRROR_CACHE_PATH, JSON.stringify(out, null, 2));
  } catch (_) {}
}

function getCurrentVariantSha(entry) {
  const filePath = entry.getFilePath();
  if (!filePath || !fs.existsSync(filePath)) return { filePath: null, sha256: null };
  const stats = fs.statSync(filePath);
  if (!stats || stats.size <= 0) return { filePath: null, sha256: null };
  return { filePath, sha256: getFileSha256Sync(filePath, stats) };
}

function invalidateMirrorIfChanged(entry, currentSha) {
  if (!currentSha || entry.sha256 !== currentSha) {
    entry.sha256 = currentSha || null;
    entry.tmpPageUrl = null;
    entry.gofileUrl = null;
    entry.cachedDirectUrl = null;
    entry.cachedAt = 0;
    return true;
  }
  return false;
}

async function verifyDirectBinaryUrl(url) {
  if (!url) return false;
  try {
    const check = await fetch(url, {
      method: 'HEAD',
      redirect: 'manual',
      signal: AbortSignal.timeout(6000)
    });
    const ct = (check.headers.get('content-type') || '').toLowerCase();
    const cl = parseInt(check.headers.get('content-length') || '0', 10);
    return check.status === 200 && !ct.includes('text/html') && cl > 1000000;
  } catch (_) {
    return false;
  }
}

async function extractSignedTmpFilesUrl(pageUrl) {
  if (!pageUrl) return null;
  try {
    const normalizedPageUrl = pageUrl.replace(/^http:\/\//i, 'https://');
    const resp = await fetch(normalizedPageUrl, { signal: AbortSignal.timeout(10000) });
    if (resp.ok) {
      const html = await resp.text();
      const m = html.match(/https?:\/\/tmpfiles\.org\/dl\/[^"'\s]+\.apk/i);
      if (m) {
        const directCandidate = m[0].replace(/^http:\/\//i, 'https://');
        if (await verifyDirectBinaryUrl(directCandidate)) {
          return directCandidate;
        }
      }
    }
    const fallbackDl = normalizedPageUrl.replace(/^https:\/\/tmpfiles\.org\//i, 'https://tmpfiles.org/dl/');
    if (fallbackDl !== normalizedPageUrl && await verifyDirectBinaryUrl(fallbackDl)) {
      return fallbackDl;
    }
    return null;
  } catch (_) {
    return null;
  }
}

async function uploadToGoFile(filePath, filename) {
  const endpoints = [];
  try {
    const srvRes = await fetch('https://api.gofile.io/servers', { signal: AbortSignal.timeout(6000) });
    if (srvRes.ok) {
      const srvJson = await srvRes.json();
      const servers = srvJson?.data?.servers || [];
      for (const s of servers.slice(0, 2)) {
        if (s && s.name) endpoints.push(`https://${s.name}.gofile.io/contents/uploadfile`);
      }
    }
  } catch (_) {}
  endpoints.push('https://upload.gofile.io/uploadfile');

  for (const uploadEndpoint of endpoints) {
    try {
      const gfForm = new FormData();
      const gfBlob = await fs.openAsBlob(filePath);
      gfForm.append('file', gfBlob, filename);
      const gfRes = await fetch(uploadEndpoint, {
        method: 'POST',
        body: gfForm,
        signal: AbortSignal.timeout(120000)
      });
      if (gfRes.ok) {
        const gfJson = await gfRes.json();
        if (gfJson && gfJson.status === 'ok' && gfJson.data && gfJson.data.downloadPage) {
          return gfJson.data.downloadPage;
        }
      }
    } catch (_) {}
  }
  return null;
}

async function uploadToTmpFiles(filePath, filename) {
  const form = new FormData();
  const blob = await fs.openAsBlob(filePath);
  form.append('file', blob, filename.toLowerCase());
  const upRes = await fetch('https://tmpfiles.org/api/v1/upload', {
    method: 'POST',
    body: form,
    signal: AbortSignal.timeout(120000)
  });
  if (!upRes.ok) return { pageUrl: null, directUrl: null };
  const upJson = await upRes.json();
  const rawUrl = upJson?.data?.url || null;
  const pageUrl = rawUrl ? rawUrl.replace(/^http:\/\//i, 'https://') : null;
  const directUrl = pageUrl ? await extractSignedTmpFilesUrl(pageUrl) : null;
  return { pageUrl, directUrl };
}

async function resolveDirectCdnMirror(variantKey, forceRefresh = false) {
  const key = CDN_MIRRORS[variantKey] ? variantKey : 'arm64';
  const entry = CDN_MIRRORS[key];
  const { filePath, sha256: currentSha } = getCurrentVariantSha(entry);

  if (!filePath || !currentSha) {
    invalidateMirrorIfChanged(entry, null);
    return {
      available: false,
      variant: key,
      filename: entry.filename,
      sha256: null,
      directUrl: null,
      tmpPageUrl: null,
      gofileUrl: null
    };
  }

  const changed = invalidateMirrorIfChanged(entry, currentSha);
  const now = Date.now();
  if (!forceRefresh && !changed && entry.cachedDirectUrl && entry.gofileUrl && (now - entry.cachedAt) < 45 * 1000) {
    return {
      available: true,
      variant: key,
      filename: entry.filename,
      sha256: entry.sha256,
      directUrl: entry.cachedDirectUrl,
      tmpPageUrl: entry.tmpPageUrl,
      gofileUrl: entry.gofileUrl
    };
  }

  if (entry.inFlightPromise) {
    return entry.inFlightPromise;
  }

  entry.inFlightPromise = (async () => {
    try {
      const latest = getCurrentVariantSha(entry);
      if (!latest.filePath || !latest.sha256) {
        return {
          available: false,
          variant: key,
          filename: entry.filename,
          sha256: null,
          directUrl: null,
          tmpPageUrl: null,
          gofileUrl: null
        };
      }
      invalidateMirrorIfChanged(entry, latest.sha256);

      let directUrl = (!forceRefresh && entry.tmpPageUrl) ? await extractSignedTmpFilesUrl(entry.tmpPageUrl) : null;
      const needTmp = !directUrl;
      const needGofile = forceRefresh || !entry.gofileUrl;

      if (needTmp || needGofile) {
        const tasks = [];
        tasks.push(needTmp ? uploadToTmpFiles(latest.filePath, entry.filename) : Promise.resolve(null));
        tasks.push(needGofile ? uploadToGoFile(latest.filePath, entry.filename) : Promise.resolve(null));
        const [tmpRes, gfRes] = await Promise.allSettled(tasks);

        if (needTmp && tmpRes.status === 'fulfilled' && tmpRes.value) {
          if (tmpRes.value.pageUrl) entry.tmpPageUrl = tmpRes.value.pageUrl;
          if (tmpRes.value.directUrl) directUrl = tmpRes.value.directUrl;
        }
        if (needGofile && gfRes.status === 'fulfilled' && gfRes.value) {
          entry.gofileUrl = gfRes.value;
        }
      }

      entry.sha256 = latest.sha256;
      if (directUrl) {
        entry.cachedDirectUrl = directUrl;
        entry.cachedAt = Date.now();
      } else {
        entry.cachedDirectUrl = null;
        entry.cachedAt = 0;
      }
      saveMirrorCache();

      return {
        available: Boolean(directUrl || entry.gofileUrl),
        variant: key,
        filename: entry.filename,
        sha256: entry.sha256,
        directUrl: directUrl || null,
        tmpPageUrl: entry.tmpPageUrl,
        gofileUrl: entry.gofileUrl
      };
    } finally {
      entry.inFlightPromise = null;
    }
  })();

  return entry.inFlightPromise;
}

// Pre-warm CDN mirrors right after startup & refresh every 35m so instant download is zero-wait
setTimeout(async () => {
  loadMirrorCache();
  for (const variant of ['arm64', 'all', 'universal', 'armv7']) {
    try {
      await resolveDirectCdnMirror(variant, false);
    } catch (_) {}
  }
}, 2500);

setInterval(() => {
  ['arm64', 'all', 'universal', 'armv7'].forEach(variant => {
    resolveDirectCdnMirror(variant, false).catch(() => {});
  });
}, 35 * 60 * 1000).unref();

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.apk': 'application/vnd.android.package-archive',
  '.zip': 'application/zip'
};

function fetchJson(url) {
  return new Promise((resolve, reject) => {
    const req = https.get(url, {
      headers: {
        'Accept': 'application/vnd.github+json',
        'X-GitHub-Api-Version': '2022-11-28',
        'User-Agent': 'POMP-NET-MOHAMMAD-Distribution-Server'
      },
      timeout: 12000
    }, (res) => {
      let raw = '';
      res.setEncoding('utf8');
      res.on('data', chunk => { raw += chunk; });
      res.on('end', () => {
        if (res.statusCode && res.statusCode >= 200 && res.statusCode < 300) {
          try {
            resolve(JSON.parse(raw));
          } catch (e) {
            reject(new Error('Invalid JSON from GitHub API'));
          }
        } else {
          reject(new Error(`GitHub API HTTP ${res.statusCode}`));
        }
      });
    });
    req.on('timeout', () => {
      req.destroy(new Error('GitHub API request timed out'));
    });
    req.on('error', reject);
  });
}

function extractAbi(name) {
  const lower = String(name || '').toLowerCase();
  if (lower.includes('arm64-v8a')) return 'arm64-v8a';
  if (lower.includes('armeabi-v7a')) return 'armeabi-v7a';
  if (lower.includes('x86_64')) return 'x86_64';
  if (lower.includes('_x86') || lower.includes('-x86')) return 'x86';
  return 'universal';
}

async function getLatestOfficialV2rayNgRelease(forceRefresh = false) {
  const now = Date.now();
  if (!forceRefresh && cachedRelease && (now - cachedReleaseAt) < RELEASE_CACHE_TTL_MS) {
    return cachedRelease;
  }

  const data = await fetchJson(OFFICIAL_GITHUB_API);
  if (!data || data.draft || !data.tag_name) {
    throw new Error('Official release metadata unavailable');
  }

  const assets = Array.isArray(data.assets) ? data.assets : [];
  const sigMap = new Map();
  for (const asset of assets) {
    if (
      typeof asset.name === 'string' &&
      asset.name.endsWith('.apk.sig') &&
      typeof asset.browser_download_url === 'string' &&
      asset.browser_download_url.startsWith(TRUSTED_DOWNLOAD_PREFIX)
    ) {
      sigMap.set(asset.name.slice(0, -4), asset.browser_download_url);
    }
  }

  const verifiedApks = assets
    .filter(a =>
      typeof a.name === 'string' &&
      a.name.toLowerCase().endsWith('.apk') &&
      a.state === 'uploaded' &&
      a.size > 0 &&
      typeof a.browser_download_url === 'string' &&
      a.browser_download_url.startsWith(TRUSTED_DOWNLOAD_PREFIX)
    )
    .map(a => ({
      name: a.name,
      abi: extractAbi(a.name),
      isFdroid: a.name.toLowerCase().includes('-fdroid'),
      sizeBytes: a.size,
      megabytes: (a.size / (1024 * 1024)).toFixed(2),
      sha256: typeof a.digest === 'string' ? a.digest.replace(/^sha256:/, '') : null,
      signatureUrl: sigMap.get(a.name) || null,
      downloadUrl: a.browser_download_url
    }));

  const preferred =
    verifiedApks.find(a => !a.isFdroid && a.abi === 'arm64-v8a') ||
    verifiedApks.find(a => !a.isFdroid && a.abi === 'universal') ||
    verifiedApks.find(a => !a.isFdroid) ||
    verifiedApks[0] ||
    null;

  const parsed = {
    repository: '2dust/v2rayNG',
    versionTag: data.tag_name,
    publishedAt: data.published_at || '',
    releasePageUrl: data.html_url || 'https://github.com/2dust/v2rayNG/releases/latest',
    preferredApk: preferred,
    apks: verifiedApks.filter(a => !a.isFdroid),
    fetchedAt: new Date().toISOString()
  };

  cachedRelease = parsed;
  cachedReleaseAt = now;
  return parsed;
}

function resolveLocalApkPath() {
  const primary = path.join(PUBLIC_DIR, 'Mohammad-V2RayNG.apk');
  if (fs.existsSync(primary)) return primary;
  if (fs.existsSync(APK_BUILD_PATH)) return APK_BUILD_PATH;
  const fallback = path.join(PUBLIC_DIR, 'PompNet-v2rayNG.apk');
  if (fs.existsSync(fallback)) return fallback;
  return null;
}

function getFileSha256Sync(filePath, stats) {
  const cached = apkHashCache.get(filePath);
  if (cached && cached.size === stats.size && cached.mtimeMs === stats.mtimeMs && cached.sha256) {
    return cached.sha256;
  }
  const hash = crypto.createHash('sha256');
  const fd = fs.openSync(filePath, 'r');
  const buf = Buffer.allocUnsafe(1024 * 1024);
  try {
    let bytesRead;
    while ((bytesRead = fs.readSync(fd, buf, 0, buf.length, null)) > 0) {
      hash.update(bytesRead === buf.length ? buf : buf.subarray(0, bytesRead));
    }
  } finally {
    fs.closeSync(fd);
  }
  const digest = hash.digest('hex');
  apkHashCache.set(filePath, { size: stats.size, mtimeMs: stats.mtimeMs, sha256: digest });
  return digest;
}

function buildVariantMeta(filePath, urlPath, downloadName, withHash) {
  if (!filePath || !fs.existsSync(filePath)) return null;
  const stats = fs.statSync(filePath);
  if (!stats || stats.size <= 0) return null;
  return {
    available: true,
    filename: downloadName,
    path: urlPath,
    bytes: stats.size,
    megabytes: (stats.size / (1024 * 1024)).toFixed(2),
    sha256: withHash ? getFileSha256Sync(filePath, stats) : null,
    updatedAt: stats.mtime.toISOString()
  };
}

function sendBinaryWithRanges(req, res, filePath, downloadFilename, mimeType) {
  if (res.socket && typeof res.socket.setNoDelay === 'function') {
    res.socket.setNoDelay(true);
  }
  const stats = fs.statSync(filePath);
  const totalSize = stats.size;
  const range = req.headers.range;
  const baseHeaders = {
    'Content-Type': mimeType,
    'Content-Disposition': `attachment; filename="${downloadFilename}"`,
    'X-Content-Type-Options': 'nosniff',
    'Accept-Ranges': 'bytes',
    'Cache-Control': 'no-store, no-cache, must-revalidate',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Expose-Headers': 'Content-Length, Content-Range, Accept-Ranges'
  };

  if (range && totalSize > 0) {
    const match = /^bytes=(\d*)-(\d*)$/i.exec(range.trim());
    if (!match) {
      res.writeHead(416, { 'Content-Range': `bytes */${totalSize}` });
      res.end();
      return;
    }
    let start = match[1] ? parseInt(match[1], 10) : 0;
    let end = match[2] ? Math.min(parseInt(match[2], 10), totalSize - 1) : totalSize - 1;
    if (!match[1] && match[2]) {
      const suffix = parseInt(match[2], 10);
      start = Math.max(0, totalSize - suffix);
      end = totalSize - 1;
    }
    if (Number.isNaN(start) || Number.isNaN(end) || start > end || start >= totalSize) {
      res.writeHead(416, { 'Content-Range': `bytes */${totalSize}` });
      res.end();
      return;
    }
    const chunksize = (end - start) + 1;
    res.writeHead(206, {
      ...baseHeaders,
      'Content-Range': `bytes ${start}-${end}/${totalSize}`,
      'Content-Length': chunksize
    });
    if (req.method === 'HEAD') {
      res.end();
      return;
    }
    fs.createReadStream(filePath, { start, end, highWaterMark: 1024 * 1024 }).pipe(res);
  } else {
    res.writeHead(200, {
      ...baseHeaders,
      'Content-Length': totalSize
    });
    if (req.method === 'HEAD') {
      res.end();
      return;
    }
    fs.createReadStream(filePath, { highWaterMark: 1024 * 1024 }).pipe(res);
  }
}

// Pre-warm SHA-256 hashes immediately so /api/apk-status responds in <1ms
setImmediate(() => {
  try {
    [resolveLocalApkPath(), ALL_ANDROID_APK_PATH, ARM64_APK_PATH, ARMV7_APK_PATH].forEach(p => {
      if (p && fs.existsSync(p)) {
        getFileSha256Sync(p, fs.statSync(p));
      }
    });
  } catch (_) {}
});

const textResponseCache = new Map();

function readStaticGzippedSync(filePath, stats) {
  const cached = textResponseCache.get(filePath);
  if (cached && cached.size === stats.size && cached.mtimeMs === stats.mtimeMs) {
    return cached;
  }
  const raw = fs.readFileSync(filePath);
  const gz = zlib.gzipSync(raw, { level: 6 });
  const etag = `"${stats.size}-${Math.floor(stats.mtimeMs)}"`;
  const entry = { raw, gz, etag, size: stats.size, mtimeMs: stats.mtimeMs };
  textResponseCache.set(filePath, entry);
  return entry;
}

const server = http.createServer(async (req, res) => {
  const urlObj = new URL(req.url, `http://127.0.0.1:${PORT}`);
  let reqPath = decodeURIComponent(urlObj.pathname);
  if (reqPath === '/healthz' || reqPath === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
    res.end('{"ok":true}');
    return;
  }
  if (reqPath === '/favicon.ico') {
    reqPath = '/pomp-app-icon.png';
  }
  if (reqPath === '/' || reqPath === '' || reqPath === '/download') {
    reqPath = '/index.html';
  }

  // Official 2dust/v2rayNG GitHub API endpoint (permanent upstream releases)
  if (reqPath === '/api/v2rayng-latest') {
    try {
      const force = urlObj.searchParams.get('refresh') === '1';
      const info = await getLatestOfficialV2rayNgRelease(force);
      res.writeHead(200, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'public, max-age=300',
        'Access-Control-Allow-Origin': '*'
      });
      res.end(JSON.stringify(info));
    } catch (err) {
      res.writeHead(502, {
        'Content-Type': 'application/json; charset=utf-8',
        'Access-Control-Allow-Origin': '*'
      });
      res.end(JSON.stringify({ error: err.message || 'Failed to fetch GitHub release' }));
    }
    return;
  }

  // Permanent redirect to latest verified official v2rayNG APK on GitHub Releases CDN
  if (reqPath === '/v2rayng/latest.apk') {
    try {
      const requestedAbi = (urlObj.searchParams.get('abi') || 'arm64-v8a').toLowerCase();
      const info = await getLatestOfficialV2rayNgRelease(false);
      const asset =
        info.apks.find(a => a.abi.toLowerCase() === requestedAbi) ||
        info.preferredApk;
      if (!asset) {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('No verified APK found in latest release');
        return;
      }
      res.writeHead(302, {
        'Location': asset.downloadUrl,
        'Cache-Control': 'no-cache'
      });
      res.end();
    } catch (err) {
      res.writeHead(302, { 'Location': 'https://github.com/2dust/v2rayNG/releases/latest' });
      res.end();
    }
    return;
  }

  // Custom POMP NET MOHAMMAD APK status endpoint (split arm64/armv7 + All-Android + universal + zip variants)
  if (reqPath === '/api/apk-status') {
    const universalPath = resolveLocalApkPath();
    const allAndroidMeta = buildVariantMeta(
      fs.existsSync(ALL_ANDROID_APK_PATH) ? ALL_ANDROID_APK_PATH : universalPath,
      '/Mohammad-V2RayNG-All-Android.apk',
      'Mohammad-V2RayNG-All-Android.apk',
      true
    );
    const allAndroidZipMeta = buildVariantMeta(ALL_ANDROID_ZIP_PATH, '/Mohammad-V2RayNG-All-Android.zip', 'Mohammad-V2RayNG-All-Android.zip', false);
    const arm64Meta = buildVariantMeta(ARM64_APK_PATH, '/Mohammad-V2RayNG-arm64.apk', 'Mohammad-V2RayNG-arm64.apk', true);
    const arm64ZipMeta = buildVariantMeta(ARM64_ZIP_PATH, '/Mohammad-V2RayNG-arm64.zip', 'Mohammad-V2RayNG-arm64.zip', false);
    const armv7Meta = buildVariantMeta(ARMV7_APK_PATH, '/Mohammad-V2RayNG-armv7.apk', 'Mohammad-V2RayNG-armv7.apk', true);
    const universalMeta = buildVariantMeta(universalPath, '/Mohammad-V2RayNG.apk', 'Mohammad-V2RayNG.apk', true);
    const universalZipMeta = buildVariantMeta(ZIP_PUBLIC_PATH, '/Mohammad-V2RayNG.zip', 'Mohammad-V2RayNG.zip', false);

    // Ensure mirrors match the current APK hashes cleanly (never advertise stale CDN/GoFile URLs)
    if (arm64Meta) invalidateMirrorIfChanged(CDN_MIRRORS.arm64, arm64Meta.sha256);
    if (allAndroidMeta) invalidateMirrorIfChanged(CDN_MIRRORS.all, allAndroidMeta.sha256);
    if (universalMeta) invalidateMirrorIfChanged(CDN_MIRRORS.universal, universalMeta.sha256);
    if (armv7Meta) invalidateMirrorIfChanged(CDN_MIRRORS.armv7, armv7Meta.sha256);

    const primary = universalMeta || allAndroidMeta || arm64Meta;
    if (primary) {
      res.writeHead(200, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'no-store, no-cache',
        'Access-Control-Allow-Origin': '*'
      });
      res.end(JSON.stringify({
        available: true,
        version: '3.0.0',
        versionCode: 3,
        brand: 'POMP NET MOHAMMAD • MoeinVenom',
        filename: primary.filename,
        bytes: primary.bytes,
        megabytes: primary.megabytes,
        sha256: primary.sha256,
        hasNativeXray: primary.bytes > 20 * 1024 * 1024,
        zipAvailable: Boolean(arm64ZipMeta || universalZipMeta || allAndroidZipMeta),
        updatedAt: primary.updatedAt,
        cdnReady: Boolean(
          CDN_MIRRORS.arm64.cachedDirectUrl &&
          arm64Meta &&
          CDN_MIRRORS.arm64.sha256 === arm64Meta.sha256
        ),
        directUrls: {
          arm64: (arm64Meta && CDN_MIRRORS.arm64.sha256 === arm64Meta.sha256) ? (CDN_MIRRORS.arm64.cachedDirectUrl || null) : null,
          all: (allAndroidMeta && CDN_MIRRORS.all.sha256 === allAndroidMeta.sha256) ? (CDN_MIRRORS.all.cachedDirectUrl || null) : null,
          universal: (universalMeta && CDN_MIRRORS.universal.sha256 === universalMeta.sha256) ? (CDN_MIRRORS.universal.cachedDirectUrl || null) : null,
          armv7: (armv7Meta && CDN_MIRRORS.armv7.sha256 === armv7Meta.sha256) ? (CDN_MIRRORS.armv7.cachedDirectUrl || null) : null
        },
        gofileUrls: {
          arm64: (arm64Meta && CDN_MIRRORS.arm64.sha256 === arm64Meta.sha256) ? (CDN_MIRRORS.arm64.gofileUrl || null) : null,
          all: (allAndroidMeta && CDN_MIRRORS.all.sha256 === allAndroidMeta.sha256) ? (CDN_MIRRORS.all.gofileUrl || null) : null,
          universal: (universalMeta && CDN_MIRRORS.universal.sha256 === universalMeta.sha256) ? (CDN_MIRRORS.universal.gofileUrl || null) : null,
          armv7: (armv7Meta && CDN_MIRRORS.armv7.sha256 === armv7Meta.sha256) ? (CDN_MIRRORS.armv7.gofileUrl || null) : null
        },
        variants: {
          arm64: arm64Meta,
          arm64Zip: arm64ZipMeta,
          all: allAndroidMeta,
          allZip: allAndroidZipMeta,
          armv7: armv7Meta,
          universal: universalMeta,
          zip: universalZipMeta
        }
      }));
    } else {
      res.writeHead(404, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ available: false }));
    }
    return;
  }

  // Real unauthenticated direct CDN mirror resolver (eliminates .apk.html in Chrome/ADM)
  if (reqPath === '/api/direct-cdn') {
    const variant = (urlObj.searchParams.get('variant') || 'arm64').toLowerCase();
    const forceRefresh = urlObj.searchParams.get('refresh') === '1';
    try {
      const mirror = await resolveDirectCdnMirror(variant, forceRefresh);
      res.writeHead(200, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'no-store',
        'Access-Control-Allow-Origin': '*'
      });
      res.end(JSON.stringify(mirror));
    } catch (err) {
      res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ available: false, error: err.message || 'Mirror error' }));
    }
    return;
  }

  // Fast split-ABI APKs (~43 MB instead of 89 MB universal)
  if (reqPath === '/Mohammad-V2RayNG-arm64.apk' && fs.existsSync(ARM64_APK_PATH)) {
    sendBinaryWithRanges(req, res, ARM64_APK_PATH, 'Mohammad-V2RayNG-arm64.apk', 'application/vnd.android.package-archive');
    return;
  }
  if (reqPath === '/Mohammad-V2RayNG-armv7.apk' && fs.existsSync(ARMV7_APK_PATH)) {
    sendBinaryWithRanges(req, res, ARMV7_APK_PATH, 'Mohammad-V2RayNG-armv7.apk', 'application/vnd.android.package-archive');
    return;
  }

  // Fast All-Phones compatibility APK + ZIP (armeabi-v7a + arm64-v8a + x86 + x86_64 + v1/v2/v3 signatures)
  if (reqPath === '/Mohammad-V2RayNG-All-Android.apk') {
    const allTarget = fs.existsSync(ALL_ANDROID_APK_PATH) ? ALL_ANDROID_APK_PATH : resolveLocalApkPath();
    if (allTarget) {
      sendBinaryWithRanges(req, res, allTarget, 'Mohammad-V2RayNG-All-Android.apk', 'application/vnd.android.package-archive');
      return;
    }
  }
  if (reqPath === '/Mohammad-V2RayNG-All-Android.zip' && fs.existsSync(ALL_ANDROID_ZIP_PATH)) {
    sendBinaryWithRanges(req, res, ALL_ANDROID_ZIP_PATH, 'Mohammad-V2RayNG-All-Android.zip', 'application/zip');
    return;
  }

  // Fast ZIP packages (bypasses Android DownloadManager .apk cookie/HTML interception)
  if (reqPath === '/Mohammad-V2RayNG-arm64.zip' && fs.existsSync(ARM64_ZIP_PATH)) {
    sendBinaryWithRanges(req, res, ARM64_ZIP_PATH, 'Mohammad-V2RayNG-arm64.zip', 'application/zip');
    return;
  }
  if (reqPath === '/Mohammad-V2RayNG.zip' && fs.existsSync(ZIP_PUBLIC_PATH)) {
    sendBinaryWithRanges(req, res, ZIP_PUBLIC_PATH, 'Mohammad-V2RayNG.zip', 'application/zip');
    return;
  }

  // Direct universal APK serving (all 4 ABIs)
  if (reqPath === '/Mohammad-V2RayNG.apk' || reqPath === '/PompNet-v2rayNG.apk' || reqPath === '/app-debug.apk' || reqPath === '/download/apk') {
    const targetApk = resolveLocalApkPath();
    if (targetApk) {
      sendBinaryWithRanges(req, res, targetApk, 'Mohammad-V2RayNG.apk', 'application/vnd.android.package-archive');
      return;
    }
  }

  let filePath = path.join(PUBLIC_DIR, reqPath);
  if (!filePath.startsWith(PUBLIC_DIR)) {
    res.writeHead(403, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Access Forbidden');
    return;
  }

  fs.stat(filePath, (err, stats) => {
    if (err) {
      // Never return index.html for binary/API paths so browsers never save HTML as .apk.html
      if (reqPath.endsWith('.apk') || reqPath.endsWith('.zip') || reqPath.startsWith('/api/')) {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8', 'X-Content-Type-Options': 'nosniff' });
        res.end('Binary package not found on server');
        return;
      }
      const fallbackIndex = path.join(PUBLIC_DIR, 'index.html');
      if (fs.existsSync(fallbackIndex)) {
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        fs.createReadStream(fallbackIndex).pipe(res);
      } else {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('404 Not Found');
      }
      return;
    }

    if (stats.isDirectory()) {
      filePath = path.join(filePath, 'index.html');
    }

    const ext = path.extname(filePath).toLowerCase();
    const contentType = MIME_TYPES[ext] || 'application/octet-stream';
    const etag = `"${stats.size}-${Math.floor(stats.mtimeMs)}"`;

    if (req.headers['if-none-match'] === etag) {
      res.writeHead(304, { 'ETag': etag, 'Cache-Control': 'public, max-age=3600' });
      res.end();
      return;
    }

    const isCompressibleText = ext === '.html' || ext === '.css' || ext === '.js' || ext === '.json' || ext === '.svg';
    const isImage = ext === '.jpg' || ext === '.jpeg' || ext === '.png' || ext === '.ico';
    if (isCompressibleText && !req.headers.range && stats.size < 2 * 1024 * 1024) {
      try {
        const cached = readStaticGzippedSync(filePath, stats);
        const acceptsGzip = /\bgzip\b/i.test(req.headers['accept-encoding'] || '');
        const bodyBuf = acceptsGzip ? cached.gz : cached.raw;
        res.writeHead(200, {
          'Content-Type': contentType,
          'Content-Length': bodyBuf.length,
          'ETag': cached.etag,
          'Vary': 'Accept-Encoding',
          'Cache-Control': ext === '.html' ? 'no-cache, must-revalidate' : 'public, max-age=3600',
          'Access-Control-Allow-Origin': '*',
          ...(reqPath === '/sw.js' ? { 'Service-Worker-Allowed': '/', 'Cache-Control': 'no-cache' } : {}),
          ...(acceptsGzip ? { 'Content-Encoding': 'gzip' } : {})
        });
        res.end(req.method === 'HEAD' ? undefined : bodyBuf);
        return;
      } catch (_) {}
    }

    const range = req.headers.range;
    if (range && stats.size > 0) {
      const parts = range.replace(/bytes=/, '').split('-');
      const start = parseInt(parts[0], 10);
      const end = parts[1] ? parseInt(parts[1], 10) : stats.size - 1;
      const chunksize = (end - start) + 1;

      res.writeHead(206, {
        'Content-Range': `bytes ${start}-${end}/${stats.size}`,
        'Accept-Ranges': 'bytes',
        'Content-Length': chunksize,
        'Content-Type': contentType,
        'Access-Control-Allow-Origin': '*'
      });
      fs.createReadStream(filePath, { start, end, highWaterMark: 256 * 1024 }).pipe(res);
    } else {
      res.writeHead(200, {
        'Content-Length': stats.size,
        'Content-Type': contentType,
        'Accept-Ranges': 'bytes',
        'ETag': etag,
        'Access-Control-Allow-Origin': '*',
        ...(isImage ? { 'Cache-Control': 'public, max-age=86400' } : {}),
        ...(reqPath === '/sw.js' ? {
          'Service-Worker-Allowed': '/',
          'Cache-Control': 'no-cache'
        } : {}),
        ...(ext === '.apk' ? {
          'Content-Disposition': 'attachment; filename="Mohammad-V2RayNG.apk"',
          'Cache-Control': 'no-cache'
        } : {})
      });
      if (req.method === 'HEAD') {
        res.end();
        return;
      }
      fs.createReadStream(filePath, { highWaterMark: 1024 * 1024 }).pipe(res);
    }
  });
});

server.keepAliveTimeout = 65000;
server.headersTimeout = 66000;

server.listen(PORT, '0.0.0.0', () => {
  console.log(`Mohammad V2RayNG Web Distribution Server running at http://0.0.0.0:${PORT}`);
});
