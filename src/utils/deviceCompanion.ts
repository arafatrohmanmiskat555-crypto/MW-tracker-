export interface CompanionDeviceSnapshot {
  deviceId: string;
  deviceName: string;
  deviceDetails: {
    manufacturer: string;
    model: string;
    os: string;
    browser: string;
    screenSize: string;
    batteryPercent?: number;
    isCharging?: boolean;
    networkType: string;
    screenOn: boolean;
  };
}

function getOrCreateBrowserDeviceId(): string {
  const existing = localStorage.getItem('mw_browser_device_id');
  if (existing) return existing;
  const id = `web_${Math.random().toString(36).slice(2, 10)}`;
  localStorage.setItem('mw_browser_device_id', id);
  return id;
}

function parseUserAgentInfo() {
  const ua = navigator.userAgent;
  let os = 'Unknown OS';
  let model = 'Web Device';
  let manufacturer = '';

  const androidMatch = ua.match(/Android\s+([0-9.]+)(?:;\s*([^;)]+))?/i);
  if (androidMatch) {
    os = `Android ${androidMatch[1]}`;
    if (androidMatch[2] && !androidMatch[2].includes('wv')) {
      model = androidMatch[2].trim();
    } else {
      model = 'Android Phone';
    }
  } else if (/iPhone/i.test(ua)) {
    const iosVer = ua.match(/OS\s+([0-9_]+)/i)?.[1]?.replace(/_/g, '.') || '';
    os = iosVer ? `iOS ${iosVer}` : 'iOS';
    manufacturer = 'Apple';
    model = 'iPhone';
  } else if (/iPad/i.test(ua)) {
    os = 'iPadOS';
    manufacturer = 'Apple';
    model = 'iPad';
  } else if (/Windows NT/i.test(ua)) {
    os = 'Windows';
    model = 'Windows PC';
  } else if (/Mac OS X/i.test(ua)) {
    os = 'macOS';
    manufacturer = 'Apple';
    model = 'Mac';
  } else if (/Linux/i.test(ua)) {
    os = 'Linux';
    model = 'Linux Device';
  }

  let browser = 'Browser';
  if (/Edg\//i.test(ua)) browser = 'Microsoft Edge';
  else if (/Chrome\//i.test(ua) && !/Edg\//i.test(ua)) browser = 'Chrome';
  else if (/Firefox\//i.test(ua)) browser = 'Firefox';
  else if (/Safari\//i.test(ua) && !/Chrome\//i.test(ua)) browser = 'Safari';

  return { manufacturer, model, os, browser };
}

export async function collectRealCompanionSnapshot(): Promise<CompanionDeviceSnapshot> {
  const parsed = parseUserAgentInfo();
  const deviceId = getOrCreateBrowserDeviceId();

  // Check navigator.userAgentData for exact Android model when available
  let model = parsed.model;
  const uaData = (navigator as unknown as {
    userAgentData?: { getHighEntropyValues?: (hints: string[]) => Promise<{ model?: string }> };
  }).userAgentData;
  if (uaData?.getHighEntropyValues) {
    try {
      const high = await uaData.getHighEntropyValues(['model']);
      if (high.model) model = high.model;
    } catch {
      // Ignore browser restriction
    }
  }

  // Real battery percentage if Battery Status API is available
  let batteryPercent: number | undefined;
  let isCharging: boolean | undefined;
  const navBat = navigator as unknown as {
    getBattery?: () => Promise<{ level: number; charging: boolean }>;
  };
  if (navBat.getBattery) {
    try {
      const bat = await navBat.getBattery();
      batteryPercent = Math.round(bat.level * 100);
      isCharging = bat.charging;
    } catch {
      // Not available
    }
  }

  // Real network connection type if Network Information API is available
  const conn = (navigator as unknown as {
    connection?: { effectiveType?: string; type?: string };
  }).connection;
  const networkType = !navigator.onLine
    ? 'Offline'
    : conn?.type === 'wifi'
    ? 'Wi-Fi'
    : conn?.effectiveType
    ? conn.effectiveType.toUpperCase()
    : 'Online';

  const screenSize = `${window.screen.width}x${window.screen.height}`;
  const screenOn = document.visibilityState === 'visible';
  const deviceName = `${parsed.manufacturer} ${model}`.trim();

  return {
    deviceId,
    deviceName,
    deviceDetails: {
      manufacturer: parsed.manufacturer,
      model,
      os: parsed.os,
      browser: parsed.browser,
      screenSize,
      batteryPercent,
      isCharging,
      networkType,
      screenOn,
    },
  };
}
