(function () {
  const STORAGE_KEY = "beatles_arcade_apk_profile_v1";
  let profile = {
    id: null,
    username: "tamu",
    displayName: "Pemain",
    avatarUrl: "",
    source: "guest",
    level: 1,
    isVerified: false,
  };

  function safeAvatar(val) {
    const s = String(val || "").trim();
    if (!s) return "";
    if (s === "/__avatar" || /^data:image\/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(s)) {
      return s;
    }
    return "";
  }

  function applyProfile(p, save = true) {
    if (!p || typeof p !== "object") return;
    if (p.lang && window.ArcadeI18n) {
      window.ArcadeI18n.setLang(p.lang, false);
    }
    profile = {
      id: p.id || null,
      username: String(p.username || "tamu").slice(0, 24),
      displayName: String(p.displayName || p.username || "Pemain").slice(0, 28),
      avatarUrl: safeAvatar(p.avatarUrl),
      source: p.source === "cloud" ? "cloud" : "guest",
      level: Number(p.level || 1),
      isVerified: !!p.isVerified,
    };
    if (save) {
      try { localStorage.setItem(STORAGE_KEY, JSON.stringify({ displayName: profile.displayName, username: profile.username })); } catch {}
    }
    listeners.forEach((fn) => fn({ ...profile }));
  }

  const listeners = new Set();

  // Read native profile injected by Beatles Android WebView bridge
  function loadFromNative() {
    try {
      if (window.BeatlesNative && typeof window.BeatlesNative.getProfileJson === "function") {
        const raw = window.BeatlesNative.getProfileJson();
        if (raw) {
          const parsed = JSON.parse(raw);
          if (parsed && parsed.displayName) {
            applyProfile(parsed, parsed.source !== "cloud");
            return true;
          }
        }
      }
    } catch {}
    try {
      const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || "null");
      if (saved && saved.displayName) applyProfile({ ...saved, source: "guest", avatarUrl: "" }, false);
    } catch {}
    return false;
  }

  async function refreshActiveProfile() {
    try {
      if (window.BeatlesNative && typeof window.BeatlesNative.refreshProfile === "function") {
        window.BeatlesNative.refreshProfile();
      }
    } catch {}
    loadFromNative();
    return { ...profile };
  }

  window.setBeatlesProfile = function (p) {
    applyProfile(p, false);
  };

  window.ArcadeCloud = {
    getProfile: () => ({ ...profile }),
    onChange: (fn) => {
      listeners.add(fn);
      return () => listeners.delete(fn);
    },
    searchUsers: async () => [],
    refreshActiveProfile,
    selectCloudUser: (u) => applyProfile({ ...u, source: "cloud" }, false),
    setGuestName: (name) => {
      const clean = String(name || "").trim().slice(0, 24) || "Pemain";
      applyProfile({
        id: null,
        username: clean.toLowerCase().replace(/[^a-z0-9_]/g, "").slice(0, 16) || "tamu",
        displayName: clean,
        avatarUrl: "",
        source: "guest",
        level: 1,
        isVerified: false,
      }, true);
    },
    isNative: () => !!(window.BeatlesNative),
    sanitizeAvatar: safeAvatar,
  };

  loadFromNative();
})();
