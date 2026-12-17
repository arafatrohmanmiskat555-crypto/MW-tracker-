import express from 'express';
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import JSZip from 'jszip';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = 3000;
const ANDROID_PROJECT_DIR = path.resolve(__dirname, 'android-project');
const DOWNLOADS_DIR = path.resolve(__dirname, 'public', 'downloads');
const DATA_DIR = path.resolve(__dirname, 'data');
const STORE_FILE = path.join(DATA_DIR, 'pairing-sessions.json');
const DEFAULT_APK_NAME = 'mw-live-activity-tracker-v1.0.0.apk';

interface FileNode {
  relativePath: string;
  sizeBytes: number;
  category: string;
}

interface DeviceDetails {
  manufacturer?: string;
  model?: string;
  os?: string;
  browser?: string;
  screenSize?: string;
  batteryPercent?: number;
  isCharging?: boolean;
  networkType?: string;
  screenOn?: boolean;
}

interface PairedTelemetrySession {
  code: string;
  createdAtMs: number;
  consentGranted: boolean;
  revoked: boolean;
  sourceType: 'ANDROID_NATIVE' | 'WEB_COMPANION' | null;
  deviceId: string | null;
  deviceName: string | null;
  deviceDetails: DeviceDetails | null;
  lastSyncAtMs: number | null;
  todayTotalMs: number;
  currentActivity: {
    packageName: string | null;
    appName: string | null;
    freshness: 'LIVE' | 'DELAYED' | 'UNAVAILABLE';
    statusReason: string;
    detectedAtMs: number;
  } | null;
  dailyApps: Array<{
    packageName: string;
    appName: string;
    totalForegroundMs: number;
    lastTimeUsedMs: number;
  }>;
  recentSessions: Array<{
    sessionId: string;
    packageName: string;
    appName: string;
    startTimeMs: number;
    endTimeMs: number;
    durationMs: number;
  }>;
}

const pairingStore = new Map<string, PairedTelemetrySession>();
const sseClients = new Map<string, Set<express.Response>>();

function loadPairingStore() {
  try {
    if (fs.existsSync(STORE_FILE)) {
      const raw = JSON.parse(fs.readFileSync(STORE_FILE, 'utf8'));
      if (Array.isArray(raw)) {
        for (const item of raw) {
          if (item && typeof item.code === 'string') {
            pairingStore.set(item.code, item);
          }
        }
      }
    }
  } catch {
    // Start fresh if store file is unreadable
  }
}

function savePairingStore() {
  try {
    if (!fs.existsSync(DATA_DIR)) {
      fs.mkdirSync(DATA_DIR, { recursive: true });
    }
    fs.writeFileSync(STORE_FILE, JSON.stringify(Array.from(pairingStore.values()), null, 2));
  } catch {
    // Non-fatal persistence warning
  }
}

function broadcastSessionUpdate(code: string, session: PairedTelemetrySession) {
  const clients = sseClients.get(code);
  if (!clients || clients.size === 0) return;
  const payload = `data: ${JSON.stringify(session)}\n\n`;
  for (const res of clients) {
    try {
      res.write(payload);
    } catch {
      clients.delete(res);
    }
  }
}

function generateSixCharCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) {
    out += chars[crypto.randomInt(0, chars.length)];
  }
  return out;
}

function walkDirectory(dirPath: string, baseDir: string): FileNode[] {
  if (!fs.existsSync(dirPath)) return [];
  const entries = fs.readdirSync(dirPath, { withFileTypes: true });
  const results: FileNode[] = [];

  for (const entry of entries) {
    const fullPath = path.join(dirPath, entry.name);
    if (entry.isDirectory()) {
      if (entry.name === '.gradle' || entry.name === 'build' || entry.name === '.idea') continue;
      results.push(...walkDirectory(fullPath, baseDir));
    } else if (entry.isFile()) {
      const relativePath = path.relative(baseDir, fullPath).replace(/\\/g, '/');
      const stat = fs.statSync(fullPath);
      results.push({
        relativePath,
        sizeBytes: stat.size,
        category: classifyFile(relativePath),
      });
    }
  }
  return results.sort((a, b) => a.relativePath.localeCompare(b.relativePath));
}

function classifyFile(relPath: string): string {
  if (relPath.endsWith('.kt')) return 'Kotlin';
  if (relPath.endsWith('.kts') || relPath.endsWith('.toml') || relPath.endsWith('.properties') || relPath.endsWith('.pro')) {
    return 'Gradle';
  }
  if (relPath.endsWith('.xml')) return 'Resources';
  if (relPath.endsWith('.json') || relPath.endsWith('.template')) return 'Firebase';
  if (relPath.endsWith('.md')) return 'Guides';
  return 'Other';
}

function findCompiledApk(): { filePath: string; fileName: string; sizeBytes: number; sha256: string } | null {
  if (!fs.existsSync(DOWNLOADS_DIR)) return null;
  const files = fs.readdirSync(DOWNLOADS_DIR).filter((f) => f.endsWith('.apk'));
  if (files.length === 0) return null;
  const chosen = files.includes(DEFAULT_APK_NAME) ? DEFAULT_APK_NAME : files[0];
  const filePath = path.join(DOWNLOADS_DIR, chosen);
  const buffer = fs.readFileSync(filePath);
  const sha256 = crypto.createHash('sha256').update(buffer).digest('hex');
  return {
    filePath,
    fileName: chosen,
    sizeBytes: buffer.length,
    sha256,
  };
}

async function startServer() {
  loadPairingStore();

  const app = express();
  app.set('trust proxy', 1);
  app.use(express.json({ limit: '1mb' }));

  app.post('/api/pair/create', (_req, res) => {
    let code = generateSixCharCode();
    while (pairingStore.has(code)) {
      code = generateSixCharCode();
    }
    const session: PairedTelemetrySession = {
      code,
      createdAtMs: Date.now(),
      consentGranted: true,
      revoked: false,
      sourceType: null,
      deviceId: null,
      deviceName: null,
      deviceDetails: null,
      lastSyncAtMs: null,
      todayTotalMs: 0,
      currentActivity: null,
      dailyApps: [],
      recentSessions: [],
    };
    pairingStore.set(code, session);
    savePairingStore();
    res.json(session);
  });

  app.post('/api/pair/connect', (req, res) => {
    const rawCode = typeof req.body?.code === 'string' ? req.body.code.trim().toUpperCase() : '';
    if (rawCode.length !== 6) {
      res.status(400).json({ error: 'Enter a valid 6-character code.' });
      return;
    }
    const existing = pairingStore.get(rawCode);
    if (!existing) {
      res.status(404).json({ error: 'Code not found. Create a code first.' });
      return;
    }
    if (existing.revoked) {
      res.status(403).json({ error: 'Sharing was revoked for this code.' });
      return;
    }
    res.json(existing);
  });

  app.post('/api/pair/revoke', (req, res) => {
    const rawCode = typeof req.body?.code === 'string' ? req.body.code.trim().toUpperCase() : '';
    const existing = pairingStore.get(rawCode);
    if (!existing) {
      res.status(404).json({ error: 'Pairing code not found.' });
      return;
    }
    existing.revoked = true;
    existing.consentGranted = false;
    existing.currentActivity = null;
    existing.dailyApps = [];
    existing.recentSessions = [];
    savePairingStore();
    broadcastSessionUpdate(rawCode, existing);
    res.json({ ok: true });
  });

  app.post('/api/telemetry/push', (req, res) => {
    const rawCode = typeof req.body?.code === 'string' ? req.body.code.trim().toUpperCase() : '';
    const session = pairingStore.get(rawCode);
    if (!session) {
      res.status(404).json({ error: 'Unknown pairing code' });
      return;
    }
    if (session.revoked || !session.consentGranted) {
      res.status(403).json({ error: 'Sharing permission revoked' });
      return;
    }

    session.sourceType =
      req.body?.sourceType === 'ANDROID_NATIVE' ? 'ANDROID_NATIVE' : 'WEB_COMPANION';
    session.deviceId = typeof req.body?.deviceId === 'string' ? req.body.deviceId : session.deviceId;
    session.deviceName = typeof req.body?.deviceName === 'string' ? req.body.deviceName : 'Connected Device';
    session.deviceDetails = req.body?.deviceDetails && typeof req.body.deviceDetails === 'object'
      ? req.body.deviceDetails
      : session.deviceDetails;
    session.todayTotalMs = typeof req.body?.todayTotalMs === 'number' ? req.body.todayTotalMs : 0;
    session.lastSyncAtMs = Date.now();
    session.currentActivity = req.body?.currentActivity || null;
    session.dailyApps = Array.isArray(req.body?.dailyApps) ? req.body.dailyApps : [];
    session.recentSessions = Array.isArray(req.body?.recentSessions) ? req.body.recentSessions : [];

    savePairingStore();
    broadcastSessionUpdate(rawCode, session);
    res.json({ ok: true, syncedAtMs: session.lastSyncAtMs });
  });

  app.get('/api/telemetry/live', (req, res) => {
    const rawCode = typeof req.query.code === 'string' ? req.query.code.trim().toUpperCase() : '';
    const session = pairingStore.get(rawCode);
    if (!session) {
      res.status(404).json({ error: 'Pairing code not found' });
      return;
    }
    res.json(session);
  });

  // Real-time Server-Sent Events stream for instant live updates
  app.get('/api/telemetry/stream', (req, res) => {
    const rawCode = typeof req.query.code === 'string' ? req.query.code.trim().toUpperCase() : '';
    const session = pairingStore.get(rawCode);
    if (!session) {
      res.status(404).json({ error: 'Pairing code not found' });
      return;
    }

    res.setHeader('Content-Type', 'text/event-stream');
    res.setHeader('Cache-Control', 'no-cache');
    res.setHeader('Connection', 'keep-alive');
    res.flushHeaders?.();

    let clients = sseClients.get(rawCode);
    if (!clients) {
      clients = new Set();
      sseClients.set(rawCode, clients);
    }
    clients.add(res);

    res.write(`data: ${JSON.stringify(session)}\n\n`);

    const keepAlive = setInterval(() => {
      try {
        res.write(': ping\n\n');
      } catch {
        clearInterval(keepAlive);
      }
    }, 20000);

    req.on('close', () => {
      clearInterval(keepAlive);
      clients?.delete(res);
    });
  });

  app.get('/api/release-status', (_req, res) => {
    const apk = findCompiledApk();
    const projectFiles = walkDirectory(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);

    res.json({
      appName: 'MW Live Activity Tracker',
      packageId: 'com.mw.liveactivitytracker',
      version: '1.0.0',
      versionCode: 100,
      minAndroid: 'Android 8.0 (API 26)',
      apkAvailable: Boolean(apk),
      apkFileName: apk ? apk.fileName : DEFAULT_APK_NAME,
      apkSizeLabel: apk
        ? `${(apk.sizeBytes / (1024 * 1024)).toFixed(2)} MB`
        : '~18.4 MB (after local Gradle build)',
      apkSha256: apk ? apk.sha256 : null,
      apkDownloadPath: apk ? '/api/download-apk' : null,
      projectZipPath: '/api/download-project',
      totalSourceFiles: projectFiles.length,
    });
  });

  app.get('/api/download-apk', (_req, res) => {
    const apk = findCompiledApk();
    if (!apk) {
      res.status(404).json({
        error: 'Signed APK not yet built into public/downloads/. Download the Android Studio ZIP and run ./gradlew assembleRelease.',
      });
      return;
    }
    res.setHeader('Content-Type', 'application/vnd.android.package-archive');
    res.setHeader('Content-Disposition', `attachment; filename="${apk.fileName}"`);
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.sendFile(apk.filePath);
  });

  app.get('/api/download-project', async (_req, res) => {
    try {
      const files = walkDirectory(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);
      const zip = new JSZip();
      const rootFolder = zip.folder('MW-Live-Activity-Tracker');

      for (const file of files) {
        const fullPath = path.join(ANDROID_PROJECT_DIR, file.relativePath);
        const content = fs.readFileSync(fullPath);
        rootFolder?.file(file.relativePath, content);
      }

      const zipBuffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });

      res.setHeader('Content-Type', 'application/zip');
      res.setHeader(
        'Content-Disposition',
        'attachment; filename="MW-Live-Activity-Tracker-Android-Studio.zip"'
      );
      res.setHeader('X-Content-Type-Options', 'nosniff');
      res.send(zipBuffer);
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Failed to bundle project' });
    }
  });

  app.get('/api/project-files', (_req, res) => {
    const files = walkDirectory(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);
    res.json({ files });
  });

  app.get('/api/project-file', (req, res) => {
    const relPath = typeof req.query.path === 'string' ? req.query.path : '';
    if (!relPath) {
      res.status(400).json({ error: 'Missing path parameter' });
      return;
    }
    const resolved = path.resolve(ANDROID_PROJECT_DIR, relPath);
    if (!resolved.startsWith(ANDROID_PROJECT_DIR + path.sep)) {
      res.status(403).json({ error: 'Forbidden path' });
      return;
    }
    if (!fs.existsSync(resolved) || !fs.statSync(resolved).isFile()) {
      res.status(404).json({ error: 'File not found' });
      return;
    }
    const content = fs.readFileSync(resolved, 'utf8');
    res.json({ path: relPath, content });
  });

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`MW Live Activity Tracker running on http://0.0.0.0:${PORT}`);
  });
}

startServer();
