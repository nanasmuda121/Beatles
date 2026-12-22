(function () {
  const LANG_KEY = "beatles_arcade_lang_v1";
  let current = "id";
  try {
    const saved = localStorage.getItem(LANG_KEY);
    if (saved === "en" || saved === "id") current = saved;
  } catch {}

  const listeners = new Set();

  function normalize(code) {
    const s = String(code || "").toLowerCase();
    return s.startsWith("en") ? "en" : "id";
  }

  function setLang(code, persist = true) {
    const next = normalize(code);
    if (next === current && !persist) return current;
    current = next;
    if (persist) {
      try { localStorage.setItem(LANG_KEY, next); } catch {}
    }
    try { document.documentElement.lang = next; } catch {}
    listeners.forEach((fn) => fn(next));
    return current;
  }

  window.ArcadeI18n = {
    getLang: () => current,
    isEn: () => current === "en",
    t: (idText, enText) => (current === "en" ? enText : idText),
    setLang,
    toggle: () => setLang(current === "en" ? "id" : "en", true),
    onChange: (fn) => {
      listeners.add(fn);
      return () => listeners.delete(fn);
    },
  };
})();
