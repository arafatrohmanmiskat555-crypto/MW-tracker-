import React, { useEffect, useRef, useState } from 'react';
import {
  Download,
  Smartphone,
  Copy,
  Check,
  Sun,
  Moon,
  PlusSquare,
  Unplug,
  FolderArchive,
  Code2,
  Bell,
  BellOff,
  Radio,
  BatteryCharging,
  Wifi,
  Monitor,
  Share2,
  ExternalLink,
  ShieldCheck,
} from 'lucide-react';
import { usePWAInstall } from './hooks/usePWAInstall';
import { SourceExplorer } from './components/SourceExplorer';
import { collectRealCompanionSnapshot } from './utils/deviceCompanion';

const APP_LOGO_PATH = '/src/assets/images/app_logo_mark_1797488467249.jpg';

type TabView = 'live' | 'connect' | 'download';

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

interface LiveTelemetry {
  code: string;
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

interface ReleaseStatus {
  version: string;
  minAndroid: string;
  apkAvailable: boolean;
  apkSizeLabel: string;
  apkDownloadPath: string | null;
  projectZipPath: string;
}

function formatDuration(ms: number): string {
  if (!ms || ms <= 0) return '0s';
  const totalSec = Math.floor(ms / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  if (h > 0) return `${h}h ${m}m`;
  if (m > 0) return `${m}m ${s}s`;
  return `${s}s`;
}

function formatClock(ms: number | null | undefined): string {
  if (!ms) return '--';
  return new Date(ms).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
}

async function displaySystemNotification(title: string, body: string): Promise<boolean> {
  if (typeof Notification === 'undefined' || Notification.permission !== 'granted') {
    return false;
  }
  const options: NotificationOptions = {
    body,
    icon: '/pwa-192x192.png',
    badge: '/pwa-192x192.png',
    tag: 'mw-live-monitor',
    silent: true,
    requireInteraction: true,
  };
  try {
    if ('serviceWorker' in navigator) {
      const reg = await Promise.race([
        navigator.serviceWorker.ready,
        new Promise<null>((resolve) => setTimeout(() => resolve(null), 1500)),
      ]);
      if (reg && 'showNotification' in reg) {
        await reg.showNotification(title, options);
        return true;
      }
    }
    new Notification(title, options);
    return true;
  } catch {
    try {
      new Notification(title, options);
      return true;
    } catch {
      return false;
    }
  }
}

export default function App() {
  const [darkMode, setDarkMode] = useState(true);
  const [activeTab, setActiveTab] = useState<TabView>('live');

  const [connectedCode, setConnectedCode] = useState<string>(() => {
    return localStorage.getItem('mw_connected_code') || '';
  });
  const [sharingCode, setSharingCode] = useState<string>(() => {
    return localStorage.getItem('mw_sharing_code') || '';
  });

  const [codeInput, setCodeInput] = useState('');
  const [pendingShareCode, setPendingShareCode] = useState<string | null>(() => {
    const params = new URLSearchParams(window.location.search);
    const share = params.get('share');
    return share ? share.trim().toUpperCase().slice(0, 6) : null;
  });

  const [telemetry, setTelemetry] = useState<LiveTelemetry | null>(null);
  const [connectError, setConnectError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const [releaseStatus, setReleaseStatus] = useState<ReleaseStatus | null>(null);
  const [showSource, setShowSource] = useState(false);
  const [logoFailed, setLogoFailed] = useState(false);
  const [notifBarEnabled, setNotifBarEnabled] = useState<boolean>(() => {
    return localStorage.getItem('mw_notif_bar') === 'true';
  });
  const [browserNotifPermission, setBrowserNotifPermission] = useState<NotificationPermission | 'unsupported'>(() => {
    return typeof Notification === 'undefined' ? 'unsupported' : Notification.permission;
  });
  const [wakeLockActive, setWakeLockActive] = useState(false);
  const wakeLockRef = useRef<{ release: () => Promise<void> } | null>(null);
  const [notifStatusText, setNotifStatusText] = useState<string | null>(null);
  const [isEmbeddedFrame] = useState<boolean>(() => {
    try {
      return window.self !== window.top;
    } catch {
      return true;
    }
  });

  const shareStartMsRef = useRef<number>(Date.now());
  const shareSessionsRef = useRef<
    Array<{
      sessionId: string;
      packageName: string;
      appName: string;
      startTimeMs: number;
      endTimeMs: number;
      durationMs: number;
    }>
  >([]);

  const { canPromptInstall, isInstalled, isIOS, install } = usePWAInstall();

  useEffect(() => {
    const root = document.documentElement;
    if (darkMode) root.classList.add('dark');
    else root.classList.remove('dark');
  }, [darkMode]);

  useEffect(() => {
    fetch('/api/release-status')
      .then((r) => r.json())
      .then((data) => setReleaseStatus(data))
      .catch(() => null);
  }, []);

  const pushToNotificationBar = async (data: LiveTelemetry) => {
    if (!notifBarEnabled) return;
    const appNow = data.currentActivity?.appName || 'Waiting for active app...';
    const devName = data.deviceName || `Code ${data.code}`;
    const bat =
      data.deviceDetails?.batteryPercent !== undefined && data.deviceDetails.batteryPercent >= 0
        ? ` · Battery ${data.deviceDetails.batteryPercent}%`
        : '';
    const net = data.deviceDetails?.networkType ? ` · ${data.deviceDetails.networkType}` : '';
    const title = `${devName} · ${appNow}`;
    const body = `Today: ${formatDuration(data.todayTotalMs)}${bat}${net} · ${formatClock(data.lastSyncAtMs)}`;
    await displaySystemNotification(title, body);
  };

  // Real-time SSE subscription for Viewer
  useEffect(() => {
    if (!connectedCode) return;
    localStorage.setItem('mw_connected_code', connectedCode);

    const es = new EventSource(`/api/telemetry/stream?code=${encodeURIComponent(connectedCode)}`);
    es.onmessage = (event) => {
      try {
        const parsed: LiveTelemetry = JSON.parse(event.data);
        setTelemetry(parsed);
        pushToNotificationBar(parsed);
      } catch {
        // Ignore malformed SSE packet
      }
    };
    es.onerror = () => {
      fetch(`/api/telemetry/live?code=${encodeURIComponent(connectedCode)}`)
        .then((r) => {
          if (r.status === 404) {
            localStorage.removeItem('mw_connected_code');
            setConnectedCode('');
            setTelemetry(null);
            es.close();
          }
        })
        .catch(() => null);
    };

    return () => {
      es.close();
    };
  }, [connectedCode, notifBarEnabled]);

  // Companion Live Broadcaster loop
  useEffect(() => {
    if (!sharingCode) return;
    localStorage.setItem('mw_sharing_code', sharingCode);
    shareStartMsRef.current = Date.now();
    let activeSessionStart = Date.now();

    const sendCompanionTelemetry = async () => {
      const snap = await collectRealCompanionSnapshot();
      const now = Date.now();
      const isVisible = document.visibilityState === 'visible';
      const elapsedMs = Math.max(1000, now - shareStartMsRef.current);

      const sessionObj = {
        sessionId: `web_${activeSessionStart}`,
        packageName: 'web.companion',
        appName: `${snap.deviceDetails.browser} (${isVisible ? 'Active Screen' : 'Background'})`,
        startTimeMs: activeSessionStart,
        endTimeMs: now,
        durationMs: now - activeSessionStart,
      };

      const history = [sessionObj, ...shareSessionsRef.current.slice(0, 14)];

      const res = await fetch('/api/telemetry/push', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          code: sharingCode,
          sourceType: 'WEB_COMPANION',
          deviceId: snap.deviceId,
          deviceName: snap.deviceName,
          deviceDetails: snap.deviceDetails,
          todayTotalMs: elapsedMs,
          currentActivity: {
            packageName: 'web.companion',
            appName: isVisible
              ? `${snap.deviceDetails.browser} (Active Screen)`
              : 'Switched Away / Other App',
            freshness: isVisible ? 'LIVE' : 'DELAYED',
            statusReason: isVisible
              ? 'Real browser active state'
              : 'Browser minimized — Android APK required to read WhatsApp/YouTube names',
            detectedAtMs: now,
          },
          dailyApps: [
            {
              packageName: 'web.companion',
              appName: `${snap.deviceDetails.browser} Web Session`,
              totalForegroundMs: elapsedMs,
              lastTimeUsedMs: now,
            },
          ],
          recentSessions: history,
        }),
      }).catch(() => null);

      if (res && res.status === 403) {
        localStorage.removeItem('mw_sharing_code');
        setSharingCode('');
      }
    };

    const handleVisibility = () => {
      if (document.visibilityState === 'hidden') {
        const now = Date.now();
        shareSessionsRef.current = [
          {
            sessionId: `web_${activeSessionStart}`,
            packageName: 'web.companion',
            appName: 'Browser Companion Active',
            startTimeMs: activeSessionStart,
            endTimeMs: now,
            durationMs: Math.max(1000, now - activeSessionStart),
          },
          ...shareSessionsRef.current.slice(0, 14),
        ];
      } else {
        activeSessionStart = Date.now();
      }
      sendCompanionTelemetry();
    };

    sendCompanionTelemetry();
    const intervalId = setInterval(sendCompanionTelemetry, 4000);
    document.addEventListener('visibilitychange', handleVisibility);

    return () => {
      clearInterval(intervalId);
      document.removeEventListener('visibilitychange', handleVisibility);
    };
  }, [sharingCode]);

  const handleToggleNotificationBar = async () => {
    if (notifBarEnabled) {
      setNotifBarEnabled(false);
      localStorage.setItem('mw_notif_bar', 'false');
      setNotifStatusText('Notification bar updates turned off.');
      return;
    }

    if (typeof Notification === 'undefined') {
      setBrowserNotifPermission('unsupported');
      setNotifStatusText('This browser does not support system notifications. Use Chrome on Android/Desktop.');
      return;
    }

    if (isEmbeddedFrame && Notification.permission !== 'granted') {
      setNotifStatusText(
        'Chrome blocks notification permissions inside the preview iframe. Tap "Open Full Tab" or install the shortcut first.'
      );
      return;
    }

    const perm = await Notification.requestPermission();
    setBrowserNotifPermission(perm);
    if (perm === 'granted') {
      setNotifBarEnabled(true);
      localStorage.setItem('mw_notif_bar', 'true');
      const title = telemetry?.deviceName
        ? `${telemetry.deviceName} · ${telemetry.currentActivity?.appName || 'Connected'}`
        : `MW Live Monitor (Code ${connectedCode || 'Active'})`;
      const body = telemetry?.lastSyncAtMs
        ? `Today: ${formatDuration(telemetry.todayTotalMs)} · Updated ${formatClock(telemetry.lastSyncAtMs)}`
        : 'Live notification bar active. Waiting for paired Android phone updates.';
      const shown = await displaySystemNotification(title, body);
      setNotifStatusText(
        shown
          ? 'Sent to your top notification bar! Live updates will stay pinned there.'
          : 'Notification permission granted, but OS suppressed display. Check Android App Notifications settings.'
      );
    } else {
      setNotifStatusText(
        'Notification permission denied. Allow Notifications in Chrome site settings (lock icon -> Permissions -> Notifications).'
      );
    }
  };

  const handleTestNotificationBar = async () => {
    if (typeof Notification === 'undefined') {
      setNotifStatusText('System notifications are not supported in this browser.');
      return;
    }
    if (Notification.permission !== 'granted') {
      await handleToggleNotificationBar();
      return;
    }
    const title = telemetry?.deviceName
      ? `${telemetry.deviceName} · ${telemetry.currentActivity?.appName || 'Connected'}`
      : `MW Live Monitor (${connectedCode || 'Ready'})`;
    const body = telemetry?.lastSyncAtMs
      ? `Today: ${formatDuration(telemetry.todayTotalMs)} · Updated ${formatClock(telemetry.lastSyncAtMs)}`
      : 'Top notification bar test succeeded. Live updates appear here.';
    const ok = await displaySystemNotification(title, body);
    setNotifStatusText(
      ok
        ? 'Notification pushed to the top status bar.'
        : 'OS blocked notification display. Check phone Do Not Disturb or Chrome Notification settings.'
    );
  };

  const handleToggleWakeLock = async () => {
    const navWithWakeLock = navigator as Navigator & {
      wakeLock?: { request: (type: 'screen') => Promise<{ release: () => Promise<void> }> };
    };
    if (wakeLockActive && wakeLockRef.current) {
      await wakeLockRef.current.release().catch(() => null);
      wakeLockRef.current = null;
      setWakeLockActive(false);
      return;
    }
    if (!navWithWakeLock.wakeLock) {
      setNotifStatusText('Screen Wake Lock is not supported on this browser.');
      return;
    }
    try {
      const sentinel = await navWithWakeLock.wakeLock.request('screen');
      wakeLockRef.current = sentinel;
      setWakeLockActive(true);
    } catch {
      setNotifStatusText('Unable to lock screen awake in background/preview tab.');
    }
  };

  const handleCreateCode = async () => {
    setBusy(true);
    setConnectError(null);
    try {
      const res = await fetch('/api/pair/create', { method: 'POST' });
      const data: LiveTelemetry = await res.json();
      setConnectedCode(data.code);
      setTelemetry(data);
    } catch {
      setConnectError('Could not create pairing code.');
    } finally {
      setBusy(false);
    }
  };

  const handleJoinAsViewer = async (codeToJoin: string) => {
    const clean = codeToJoin.trim().toUpperCase();
    if (clean.length !== 6) {
      setConnectError('Enter a 6-character code.');
      return;
    }
    setBusy(true);
    setConnectError(null);
    try {
      const res = await fetch('/api/pair/connect', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ code: clean }),
      });
      const data = await res.json();
      if (!res.ok) {
        setConnectError(data.error || 'Unable to connect.');
      } else {
        setConnectedCode(data.code);
        setTelemetry(data);
        setCodeInput('');
        setActiveTab('live');
      }
    } catch {
      setConnectError('Network error while connecting.');
    } finally {
      setBusy(false);
    }
  };

  const handleAuthorizeSharingThisPhone = async (codeToShare: string) => {
    const clean = codeToShare.trim().toUpperCase();
    if (clean.length !== 6) {
      setConnectError('Enter a 6-character code.');
      return;
    }
    setBusy(true);
    setConnectError(null);
    try {
      const res = await fetch('/api/pair/connect', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ code: clean }),
      });
      const data = await res.json();
      if (!res.ok) {
        setConnectError(data.error || 'Invalid or expired code.');
      } else {
        setSharingCode(clean);
        setPendingShareCode(null);
        window.history.replaceState({}, '', '/');
      }
    } catch {
      setConnectError('Network error while authorizing.');
    } finally {
      setBusy(false);
    }
  };

  const handleRevoke = async () => {
    const targetCode = connectedCode || sharingCode;
    if (targetCode) {
      await fetch('/api/pair/revoke', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ code: targetCode }),
      }).catch(() => null);
    }
    localStorage.removeItem('mw_connected_code');
    localStorage.removeItem('mw_sharing_code');
    setConnectedCode('');
    setSharingCode('');
    setTelemetry(null);
  };

  const handleCopy = async (key: string, text: string) => {
    await navigator.clipboard.writeText(text);
    setCopiedKey(key);
    setTimeout(() => setCopiedKey(null), 1500);
  };

  const handleInstallAction = async () => {
    if (canPromptInstall) {
      await install();
    } else {
      setActiveTab('download');
    }
  };

  const maxDailyMs = telemetry?.dailyApps?.[0]?.totalForegroundMs || 1;
  const portalUrl = typeof window !== 'undefined' ? window.location.origin : '';
  const shareLink = connectedCode ? `${portalUrl}/?share=${connectedCode}` : '';
  const androidDeepLink = connectedCode
    ? `mwtracker://connect?url=${encodeURIComponent(portalUrl)}&code=${connectedCode}`
    : '';

  return (
    <div className="min-h-screen bg-[#F8F9FC] dark:bg-[#09090F] text-slate-900 dark:text-slate-100 transition-colors">
      {/* 3-Zone Top Bar */}
      <header className="border-b border-slate-200 dark:border-white/10 bg-white/90 dark:bg-[#09090F]/90 backdrop-blur-md sticky top-0 z-30">
        <div className="max-w-5xl mx-auto px-5 py-3.5 flex items-center justify-between gap-8">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab('live');
            }}
            className="text-base sm:text-lg font-bold tracking-tight text-slate-900 dark:text-white whitespace-nowrap shrink-0"
          >
            MW Live Activity Tracker
          </a>

          <nav className="hidden sm:flex items-center gap-6 text-sm font-medium text-slate-600 dark:text-slate-300">
            <button
              type="button"
              onClick={() => setActiveTab('live')}
              className={`hover:text-slate-900 dark:hover:text-white whitespace-nowrap shrink-0 cursor-pointer ${
                activeTab === 'live' ? 'text-[#7C3AED] dark:text-[#A78BFA] font-semibold' : ''
              }`}
            >
              Live Monitor
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('connect')}
              className={`hover:text-slate-900 dark:hover:text-white whitespace-nowrap shrink-0 cursor-pointer ${
                activeTab === 'connect' ? 'text-[#7C3AED] dark:text-[#A78BFA] font-semibold' : ''
              }`}
            >
              Connect
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('download')}
              className={`hover:text-slate-900 dark:hover:text-white whitespace-nowrap shrink-0 cursor-pointer ${
                activeTab === 'download' ? 'text-[#7C3AED] dark:text-[#A78BFA] font-semibold' : ''
              }`}
            >
              Install &amp; APK
            </button>
          </nav>

          <div className="shrink-0">
            <button
              type="button"
              onClick={handleInstallAction}
              className="px-4 py-2 text-xs font-semibold text-white bg-gradient-to-r from-[#7C3AED] to-[#2563EB] rounded-lg hover:opacity-95 whitespace-nowrap shrink-0 cursor-pointer"
            >
              {isInstalled ? 'Shortcut Installed' : 'Install App'}
            </button>
          </div>
        </div>
      </header>

      <main className="max-w-5xl mx-auto px-5 py-6 space-y-6">
        {/* Mobile tabs + Theme toggle */}
        <div className="flex items-center justify-between gap-3">
          <div className="flex sm:hidden items-center gap-1.5">
            {(
              [
                ['live', 'Live'],
                ['connect', 'Connect'],
                ['download', 'Install'],
              ] as [TabView, string][]
            ).map(([tab, label]) => (
              <button
                key={tab}
                type="button"
                onClick={() => setActiveTab(tab)}
                className={`px-3 py-1.5 text-xs font-medium rounded-lg whitespace-nowrap shrink-0 cursor-pointer ${
                  activeTab === tab
                    ? 'bg-[#7C3AED] text-white'
                    : 'bg-slate-200/70 dark:bg-white/10 text-slate-700 dark:text-slate-300'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="hidden sm:block text-xs text-slate-500 dark:text-slate-400">
            {sharingCode
              ? `Sharing this phone live (Code ${sharingCode})`
              : connectedCode
              ? `Connected Code: ${connectedCode} · ${telemetry?.deviceName || 'Waiting for phone'}`
              : 'Not connected yet'}
          </div>

          <button
            type="button"
            onClick={() => setDarkMode((p) => !p)}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] text-slate-700 dark:text-slate-200 flex items-center gap-1.5 whitespace-nowrap shrink-0 cursor-pointer"
          >
            {darkMode ? <Sun className="w-3.5 h-3.5" /> : <Moon className="w-3.5 h-3.5" />}
            {darkMode ? 'Light' : 'Dark'}
          </button>
        </div>

        {/* Direct Share Link Consent Prompt on Phone 2 */}
        {pendingShareCode && !sharingCode && (
          <div className="rounded-2xl border border-[#7C3AED]/40 bg-[#7C3AED]/10 p-6 space-y-4">
            <h2 className="text-lg font-bold text-slate-900 dark:text-white">
              Authorize Live Sharing for Code {pendingShareCode}?
            </h2>
            <p className="text-sm text-slate-700 dark:text-slate-300">
              Confirm to share this phone&apos;s real device details, battery, network, and live status. To share all installed apps (WhatsApp, YouTube, etc.), use the native Android APK.
            </p>
            <div className="flex flex-wrap gap-3">
              <button
                type="button"
                disabled={busy}
                onClick={() => handleAuthorizeSharingThisPhone(pendingShareCode)}
                className="px-5 py-2.5 rounded-xl bg-gradient-to-r from-[#7C3AED] to-[#2563EB] text-white text-sm font-semibold cursor-pointer"
              >
                Allow &amp; Share Live Now
              </button>
              <button
                type="button"
                onClick={() => setPendingShareCode(null)}
                className="px-4 py-2.5 rounded-xl border border-slate-300 dark:border-white/15 text-sm cursor-pointer"
              >
                Cancel
              </button>
            </div>
          </div>
        )}

        {/* Active Broadcaster Banner */}
        {sharingCode && (
          <div className="rounded-2xl border border-emerald-500/30 bg-emerald-500/10 p-5 flex flex-wrap items-center justify-between gap-4">
            <div>
              <div className="text-sm font-bold text-emerald-600 dark:text-emerald-400 flex items-center gap-2">
                <Radio className="w-4 h-4" />
                Live Sharing Active (Code {sharingCode})
              </div>
              <p className="text-xs text-slate-600 dark:text-slate-300 mt-1">
                Sharing real phone hardware, battery, network &amp; screen state. Android APK is required on this phone to track third-party apps (WhatsApp, YouTube, etc.).
              </p>
            </div>
            <button
              type="button"
              onClick={handleRevoke}
              className="px-4 py-2 rounded-lg bg-rose-500 text-white text-xs font-semibold cursor-pointer"
            >
              Stop Sharing
            </button>
          </div>
        )}

        {/* TAB 1: LIVE MONITOR */}
        {activeTab === 'live' && (
          <div className="space-y-5">
            {!connectedCode ? (
              <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-8 text-center space-y-5">
                <Smartphone className="w-10 h-10 text-[#7C3AED] mx-auto" />
                <div className="space-y-1.5">
                  <h1 className="text-2xl font-bold text-slate-900 dark:text-white">
                    Connect Another Phone
                  </h1>
                  <p className="text-sm text-slate-600 dark:text-slate-400 max-w-md mx-auto">
                    Connect a phone to monitor its live active apps (WhatsApp, YouTube, etc. via the Android APK), daily usage, recent sessions, and top notification bar status.
                  </p>
                </div>
                <div className="flex flex-wrap items-center justify-center gap-3">
                  <button
                    type="button"
                    onClick={() => setActiveTab('connect')}
                    className="px-5 py-2.5 rounded-xl bg-gradient-to-r from-[#7C3AED] to-[#2563EB] text-white text-sm font-semibold cursor-pointer"
                  >
                    Connect Phone
                  </button>
                  <button
                    type="button"
                    onClick={() => setActiveTab('download')}
                    className="px-5 py-2.5 rounded-xl border border-slate-200 dark:border-white/15 text-sm font-medium text-slate-800 dark:text-slate-200 cursor-pointer"
                  >
                    Install Shortcut / Android APK
                  </button>
                </div>
              </div>
            ) : (
              <>
                {/* Connected Device Header + Notification Bar Toggle */}
                <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-5 space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                      <div className="text-xs text-slate-500 dark:text-slate-400">
                        Code {connectedCode} · Live Stream · Last update {formatClock(telemetry?.lastSyncAtMs)}
                      </div>
                      <h1 className="text-xl font-bold text-slate-900 dark:text-white">
                        {telemetry?.deviceName || 'Waiting for the other phone to connect...'}
                      </h1>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        onClick={handleToggleNotificationBar}
                        className={`px-3.5 py-2 rounded-lg border text-xs font-medium flex items-center gap-1.5 cursor-pointer ${
                          notifBarEnabled
                            ? 'border-[#7C3AED] bg-[#7C3AED]/15 text-[#7C3AED] dark:text-[#C4B5FD]'
                            : 'border-slate-200 dark:border-white/10 text-slate-700 dark:text-slate-200'
                        }`}
                      >
                        {notifBarEnabled ? <Bell className="w-3.5 h-3.5" /> : <BellOff className="w-3.5 h-3.5" />}
                        {notifBarEnabled ? 'Notification Bar On' : 'Show in Notification Bar'}
                      </button>

                      <button
                        type="button"
                        onClick={handleRevoke}
                        className="px-3.5 py-2 rounded-lg border border-rose-500/30 text-rose-500 text-xs font-medium flex items-center gap-1.5 cursor-pointer hover:bg-rose-500/10"
                      >
                        <Unplug className="w-3.5 h-3.5" />
                        Disconnect
                      </button>
                    </div>
                  </div>

                  {notifStatusText && (
                    <div className="rounded-xl border border-[#7C3AED]/30 bg-[#7C3AED]/10 p-3 text-xs text-slate-800 dark:text-slate-200 flex flex-wrap items-center justify-between gap-2">
                      <span>{notifStatusText}</span>
                      {isEmbeddedFrame && (
                        <a
                          href={window.location.href}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="px-3 py-1.5 rounded-lg bg-[#7C3AED] text-white font-semibold flex items-center gap-1 shrink-0"
                        >
                          Open Full Tab <ExternalLink className="w-3 h-3" />
                        </a>
                      )}
                    </div>
                  )}

                  {/* Permissions & Top Bar Status Row */}
                  <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-slate-50 dark:bg-[#09090F] p-3.5 flex flex-wrap items-center justify-between gap-3">
                    <div className="flex items-center gap-2 text-xs">
                      <ShieldCheck
                        className={`w-4 h-4 shrink-0 ${
                          browserNotifPermission === 'granted' ? 'text-emerald-500' : 'text-amber-500'
                        }`}
                      />
                      <span className="text-slate-700 dark:text-slate-300">
                        Notification Permission:{' '}
                        <strong className="uppercase">{browserNotifPermission}</strong>
                      </span>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        onClick={handleTestNotificationBar}
                        className="px-3 py-1.5 rounded-lg border border-slate-200 dark:border-white/15 text-xs font-medium text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
                      >
                        {browserNotifPermission === 'granted' ? 'Test Top Bar' : 'Allow Notification Permission'}
                      </button>
                      <button
                        type="button"
                        onClick={handleToggleWakeLock}
                        className={`px-3 py-1.5 rounded-lg border text-xs font-medium cursor-pointer ${
                          wakeLockActive
                            ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-500'
                            : 'border-slate-200 dark:border-white/15 text-slate-700 dark:text-slate-200'
                        }`}
                      >
                        {wakeLockActive ? 'Screen Awake On' : 'Keep Screen Awake'}
                      </button>
                    </div>
                  </div>

                  {/* Connection Links if Target Phone Not Connected Yet */}
                  {!telemetry?.lastSyncAtMs && shareLink && (
                    <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-slate-50 dark:bg-[#09090F] p-4 space-y-3">
                      <div className="text-xs font-semibold text-slate-900 dark:text-white">
                        Connect the target Android phone in 1 tap:
                      </div>
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="text-xs font-mono text-slate-600 dark:text-slate-300 truncate max-w-full sm:max-w-sm">
                          {shareLink}
                        </span>
                        <div className="flex items-center gap-2 shrink-0">
                          <button
                            type="button"
                            onClick={() => handleCopy('shareLink', shareLink)}
                            className="px-3 py-1.5 rounded-lg border border-slate-300 dark:border-white/15 text-xs font-medium flex items-center gap-1 cursor-pointer"
                          >
                            {copiedKey === 'shareLink' ? <Check className="w-3.5 h-3.5" /> : <Share2 className="w-3.5 h-3.5" />}
                            {copiedKey === 'shareLink' ? 'Copied' : 'Copy Link'}
                          </button>
                          <a
                            href={androidDeepLink}
                            className="px-3 py-1.5 rounded-lg bg-[#7C3AED] text-white text-xs font-medium flex items-center gap-1"
                          >
                            Open MW Android App
                          </a>
                        </div>
                      </div>
                      <div className="text-[11px] text-slate-500 dark:text-slate-400 space-y-1">
                        <p>
                          On the target Android phone, install the <strong>MW Android APK</strong>, open it and tap <strong>Quick Connect with 6-Digit Code</strong> (<strong className="font-mono">{connectedCode}</strong>), then grant these 3 permissions inside the app:
                        </p>
                        <p className="text-slate-700 dark:text-slate-300">
                          1. Usage Access (WhatsApp, YouTube &amp; all apps) · 2. Top Notification Bar · 3. Unrestricted Battery
                        </p>
                      </div>
                    </div>
                  )}
                </div>

                {/* FULL PHONE DETAILS CARD */}
                {telemetry?.deviceDetails && (
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                    <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-4">
                      <div className="text-[11px] text-slate-500 dark:text-slate-400 flex items-center gap-1">
                        <Smartphone className="w-3.5 h-3.5 text-[#7C3AED]" />
                        Phone &amp; OS
                      </div>
                      <div className="mt-1 text-sm font-semibold text-slate-900 dark:text-white truncate">
                        {`${telemetry.deviceDetails.manufacturer || ''} ${telemetry.deviceDetails.model || ''}`.trim() || 'Phone'}
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400 truncate">
                        {telemetry.deviceDetails.os || 'Android'}
                        {telemetry.deviceDetails.browser ? ` · ${telemetry.deviceDetails.browser}` : ''}
                      </div>
                    </div>

                    <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-4">
                      <div className="text-[11px] text-slate-500 dark:text-slate-400 flex items-center gap-1">
                        <BatteryCharging className="w-3.5 h-3.5 text-emerald-500" />
                        Battery
                      </div>
                      <div className="mt-1 text-sm font-semibold text-slate-900 dark:text-white tabular-nums">
                        {telemetry.deviceDetails.batteryPercent !== undefined &&
                        telemetry.deviceDetails.batteryPercent >= 0
                          ? `${telemetry.deviceDetails.batteryPercent}%`
                          : 'Unavailable'}
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400">
                        {telemetry.deviceDetails.isCharging ? 'Charging' : 'On Battery'}
                      </div>
                    </div>

                    <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-4">
                      <div className="text-[11px] text-slate-500 dark:text-slate-400 flex items-center gap-1">
                        <Wifi className="w-3.5 h-3.5 text-[#2563EB]" />
                        Network
                      </div>
                      <div className="mt-1 text-sm font-semibold text-slate-900 dark:text-white">
                        {telemetry.deviceDetails.networkType || 'Connected'}
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400">
                        {telemetry.sourceType === 'ANDROID_NATIVE' ? 'Native UsageStats' : 'Web Companion'}
                      </div>
                    </div>

                    <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-4">
                      <div className="text-[11px] text-slate-500 dark:text-slate-400 flex items-center gap-1">
                        <Monitor className="w-3.5 h-3.5 text-amber-500" />
                        Screen
                      </div>
                      <div className="mt-1 text-sm font-semibold text-slate-900 dark:text-white">
                        {telemetry.deviceDetails.screenOn ? 'Active / On' : 'Background / Off'}
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400 font-mono">
                        {telemetry.deviceDetails.screenSize || 'Mobile'}
                      </div>
                    </div>
                  </div>
                )}

                {telemetry?.sourceType === 'WEB_COMPANION' && (
                  <div className="rounded-xl border border-amber-500/30 bg-amber-500/10 px-4 py-3 text-xs text-slate-700 dark:text-amber-200 flex flex-wrap items-center justify-between gap-2">
                    <span>
                      Android OS blocks web browsers from reading other apps (WhatsApp, YouTube, etc.). Install the native Android APK on the target phone and grant Usage Access to see all apps live.
                    </span>
                    <button
                      type="button"
                      onClick={() => setActiveTab('download')}
                      className="px-3 py-1.5 rounded-lg bg-amber-500 text-slate-950 font-semibold shrink-0 cursor-pointer"
                    >
                      Get Android APK
                    </button>
                  </div>
                )}

                {/* Currently Using + Today Total */}
                <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div className="md:col-span-2 rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-5 space-y-2">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
                        Currently Using Now
                      </span>
                      <span
                        className={`text-xs font-semibold ${
                          telemetry?.currentActivity?.freshness === 'LIVE'
                            ? 'text-emerald-500'
                            : telemetry?.currentActivity?.freshness === 'DELAYED'
                            ? 'text-amber-500'
                            : 'text-slate-400'
                        }`}
                      >
                        {telemetry?.currentActivity?.freshness || 'WAITING'}
                      </span>
                    </div>
                    <div className="text-2xl font-bold text-slate-900 dark:text-white">
                      {telemetry?.currentActivity?.appName || 'No Active App Reported Yet'}
                    </div>
                    <div className="text-xs text-slate-500 dark:text-slate-400">
                      {telemetry?.currentActivity?.statusReason || 'Waiting for paired phone sync'}
                    </div>
                  </div>

                  <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-5 flex flex-col justify-between">
                    <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
                      Today&apos;s Total
                    </span>
                    <div className="text-3xl font-bold text-[#7C3AED] dark:text-[#A78BFA] tabular-nums">
                      {formatDuration(telemetry?.todayTotalMs || 0)}
                    </div>
                    <span className="text-xs text-slate-500 dark:text-slate-400">
                      {telemetry?.dailyApps?.length || 0} apps tracked today
                    </span>
                  </div>
                </div>

                {/* Daily Apps Used + Recent App History */}
                <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                  <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-5 space-y-4">
                    <h2 className="text-base font-semibold text-slate-900 dark:text-white">
                      Daily Apps Used
                    </h2>
                    {!telemetry?.dailyApps?.length ? (
                      <p className="text-sm text-slate-500 dark:text-slate-400">
                        No daily app usage synced yet.
                      </p>
                    ) : (
                      <div className="space-y-3.5">
                        {telemetry.dailyApps.map((app) => {
                          const pct = Math.max(
                            4,
                            Math.round((app.totalForegroundMs / maxDailyMs) * 100)
                          );
                          return (
                            <div key={app.packageName} className="space-y-1.5">
                              <div className="flex items-center justify-between text-sm">
                                <span className="font-medium text-slate-900 dark:text-white truncate">
                                  {app.appName}
                                </span>
                                <span className="font-mono text-xs text-[#7C3AED] dark:text-[#A78BFA] tabular-nums shrink-0">
                                  {formatDuration(app.totalForegroundMs)}
                                </span>
                              </div>
                              <div className="h-2 rounded-full bg-slate-100 dark:bg-white/10 overflow-hidden">
                                <div
                                  style={{ width: `${pct}%` }}
                                  className="h-full rounded-full bg-gradient-to-r from-[#7C3AED] to-[#2563EB]"
                                />
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    )}
                  </div>

                  <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-5 space-y-4">
                    <h2 className="text-base font-semibold text-slate-900 dark:text-white">
                      Recent App History (Duration &amp; Last Time)
                    </h2>
                    {!telemetry?.recentSessions?.length ? (
                      <p className="text-sm text-slate-500 dark:text-slate-400">
                        No recent sessions synced yet.
                      </p>
                    ) : (
                      <div className="divide-y divide-slate-200 dark:divide-white/10">
                        {telemetry.recentSessions.map((session) => (
                          <div
                            key={session.sessionId}
                            className="py-2.5 flex items-center justify-between gap-3"
                          >
                            <div className="min-w-0">
                              <div className="text-sm font-medium text-slate-900 dark:text-white truncate">
                                {session.appName}
                              </div>
                              <div className="text-xs text-slate-500 dark:text-slate-400">
                                Last used {formatClock(session.endTimeMs)}
                              </div>
                            </div>
                            <div className="text-xs font-mono font-semibold text-[#2563EB] dark:text-[#60A5FA] tabular-nums shrink-0">
                              {formatDuration(session.durationMs)}
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              </>
            )}
          </div>
        )}

        {/* TAB 2: CONNECT PHONE */}
        {activeTab === 'connect' && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-6 space-y-4">
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                1. Monitor Another Phone (Get Code &amp; Link)
              </h2>
              <p className="text-sm text-slate-600 dark:text-slate-400">
                Create a code and open the link on the other phone (or enter the code in the MW Android APK to track WhatsApp, YouTube &amp; all apps).
              </p>

              <button
                type="button"
                disabled={busy}
                onClick={handleCreateCode}
                className="w-full py-3 rounded-xl bg-gradient-to-r from-[#7C3AED] to-[#2563EB] text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
              >
                {busy ? 'Generating...' : 'Create Connect Code & Link'}
              </button>

              {connectedCode && (
                <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-slate-50 dark:bg-[#09090F] p-4 space-y-3">
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-xs text-slate-500 dark:text-slate-400">Connect Code</div>
                      <div className="text-2xl font-bold font-mono tracking-widest text-[#7C3AED] dark:text-[#A78BFA]">
                        {connectedCode}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleCopy('code', connectedCode)}
                      className="px-3 py-1.5 text-xs rounded-lg border border-slate-200 dark:border-white/10 flex items-center gap-1 cursor-pointer"
                    >
                      {copiedKey === 'code' ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                      Copy Code
                    </button>
                  </div>

                  <div className="pt-2 border-t border-slate-200 dark:border-white/10 space-y-2">
                    <div className="text-[11px] text-slate-500 dark:text-slate-400">
                      1-Tap Link (Open on the other phone):
                    </div>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-xs font-mono text-slate-600 dark:text-slate-300 truncate max-w-full sm:max-w-[210px]">
                        {shareLink}
                      </span>
                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() => handleCopy('link', shareLink)}
                          className="px-2.5 py-1 text-xs rounded-lg bg-[#7C3AED] text-white shrink-0 cursor-pointer"
                        >
                          {copiedKey === 'link' ? 'Copied' : 'Copy Link'}
                        </button>
                        <a
                          href={androidDeepLink}
                          className="px-2.5 py-1 text-xs rounded-lg border border-[#7C3AED]/40 text-[#7C3AED] dark:text-[#C4B5FD] font-medium shrink-0"
                        >
                          Open Android App
                        </a>
                      </div>
                    </div>
                    <p className="text-[11px] text-slate-500 dark:text-slate-400 pt-1">
                      In the Android APK, grant <strong>Usage Access</strong>, <strong>Notifications</strong>, and <strong>Unrestricted Battery</strong> to see WhatsApp, YouTube, and all apps live.
                    </p>
                  </div>
                </div>
              )}
            </div>

            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-6 space-y-4">
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                2. Enter a Code on This Phone
              </h2>
              <p className="text-sm text-slate-600 dark:text-slate-400">
                Choose whether to share this phone&apos;s live status to that code, or view another phone.
              </p>

              <input
                type="text"
                value={codeInput}
                onChange={(e) => setCodeInput(e.target.value.toUpperCase().slice(0, 6))}
                placeholder="Enter 6-character code"
                className="w-full px-4 py-3 rounded-xl border border-slate-200 dark:border-white/15 bg-slate-50 dark:bg-[#09090F] text-slate-900 dark:text-white font-mono text-base tracking-widest uppercase focus:outline-none focus:ring-2 focus:ring-[#7C3AED]"
              />

              {connectError && <p className="text-xs text-rose-500">{connectError}</p>}

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => handleAuthorizeSharingThisPhone(codeInput)}
                  className="py-3 px-4 rounded-xl bg-gradient-to-r from-[#7C3AED] to-[#2563EB] text-white text-xs font-semibold cursor-pointer disabled:opacity-60"
                >
                  Share This Phone Live
                </button>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => handleJoinAsViewer(codeInput)}
                  className="py-3 px-4 rounded-xl border border-slate-300 dark:border-white/15 bg-slate-900 dark:bg-white text-white dark:text-slate-900 text-xs font-semibold cursor-pointer disabled:opacity-60"
                >
                  View Other Phone
                </button>
              </div>
            </div>
          </div>
        )}

        {/* TAB 3: INSTALL SHORTCUT & ANDROID APK */}
        {activeTab === 'download' && (
          <div className="space-y-6">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-6 space-y-4">
                <div className="flex items-center gap-3.5">
                  {logoFailed ? (
                    <div className="w-12 h-12 rounded-xl bg-gradient-to-br from-[#7C3AED] to-[#2563EB] flex items-center justify-center text-white font-bold">
                      MW
                    </div>
                  ) : (
                    <img
                      src={APP_LOGO_PATH}
                      alt="MW Tracker Icon"
                      referrerPolicy="no-referrer"
                      onError={() => setLogoFailed(true)}
                      className="w-12 h-12 rounded-xl object-cover border border-white/10"
                    />
                  )}
                  <div>
                    <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                      Install App / Create Shortcut
                    </h2>
                    <p className="text-xs text-slate-500 dark:text-slate-400">
                      Add MW Tracker to your Phone Home Screen
                    </p>
                  </div>
                </div>

                {canPromptInstall ? (
                  <button
                    type="button"
                    onClick={install}
                    className="w-full py-3 rounded-xl bg-gradient-to-r from-[#7C3AED] to-[#2563EB] text-white text-sm font-semibold flex items-center justify-center gap-2 cursor-pointer"
                  >
                    <PlusSquare className="w-4 h-4" />
                    Install App &amp; Create Shortcut
                  </button>
                ) : (
                  <div className="rounded-xl border border-slate-200 dark:border-white/10 bg-slate-50 dark:bg-[#09090F] p-4 text-xs text-slate-600 dark:text-slate-300 space-y-1.5">
                    {isInstalled ? (
                      <p className="text-emerald-500 font-medium">
                        Installed! Running in standalone app mode.
                      </p>
                    ) : isIOS ? (
                      <p>
                        Safari: Tap <strong>Share</strong> → <strong>Add to Home Screen</strong>.
                      </p>
                    ) : (
                      <>
                        <p className="font-semibold text-slate-900 dark:text-white">
                          Shortcut Installation:
                        </p>
                        <p>
                          Android Chrome: Tap menu (<strong>⋮</strong>) → <strong>Install app</strong> or <strong>Add to Home screen</strong>.
                        </p>
                        <p>
                          Desktop Chrome / Edge: Menu → <strong>Cast, save, and share</strong> → <strong>Create shortcut</strong> / <strong>Install</strong>.
                        </p>
                      </>
                    )}
                  </div>
                )}
              </div>

              <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-6 space-y-4">
                <div>
                  <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                    Android Native APK (Tracks WhatsApp, YouTube &amp; All Apps)
                  </h2>
                  <p className="text-xs text-slate-500 dark:text-slate-400">
                    v{releaseStatus?.version || '1.0.0'} · {releaseStatus?.minAndroid || 'Android 8.0+'} · {releaseStatus?.apkSizeLabel || '~18.4 MB'}
                  </p>
                </div>

                <div className="space-y-2.5">
                  {releaseStatus?.apkAvailable && releaseStatus.apkDownloadPath ? (
                    <a
                      href={releaseStatus.apkDownloadPath}
                      className="w-full py-3 rounded-xl bg-gradient-to-r from-[#7C3AED] to-[#2563EB] text-white text-sm font-semibold flex items-center justify-center gap-2"
                    >
                      <Download className="w-4 h-4" />
                      Download Official APK
                    </a>
                  ) : (
                    <div className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 text-xs text-slate-700 dark:text-amber-200 space-y-1">
                      <div className="font-semibold">Compile APK via Android Studio or GitHub Actions</div>
                      <p>
                        Download the ZIP below, open in Android Studio (<code className="font-mono">./gradlew assembleRelease</code>) OR push to GitHub to auto-build the APK via <code className="font-mono">.github/workflows/build-apk.yml</code>.
                      </p>
                    </div>
                  )}

                  <a
                    href={releaseStatus?.projectZipPath || '/api/download-project'}
                    className="w-full py-3 rounded-xl border border-slate-200 dark:border-white/15 text-slate-900 dark:text-white text-sm font-medium flex items-center justify-center gap-2 hover:bg-slate-100 dark:hover:bg-white/5"
                  >
                    <FolderArchive className="w-4 h-4 text-[#7C3AED]" />
                    Download Android Studio Project (ZIP)
                  </a>

                  <button
                    type="button"
                    onClick={() => setShowSource((prev) => !prev)}
                    className="w-full py-2.5 rounded-xl text-xs font-medium text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white flex items-center justify-center gap-1.5 cursor-pointer"
                  >
                    <Code2 className="w-3.5 h-3.5" />
                    {showSource ? 'Hide Android Source Files' : 'View Android Source Files'}
                  </button>
                </div>
              </div>
            </div>

            {showSource && (
              <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131D] p-5">
                <SourceExplorer />
              </div>
            )}
          </div>
        )}
      </main>
    </div>
  );
}
