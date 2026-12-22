(function () {
  let ctx = null;
  let muted = localStorage.getItem("beatles_arcade_mute") === "1";

  function ensure() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (AC) ctx = new AC();
    }
    if (ctx && ctx.state === "suspended") ctx.resume().catch(() => {});
    return ctx;
  }

  function tone(freq, dur = 0.12, type = "triangle", gain = 0.14, delay = 0) {
    if (muted) return;
    const ac = ensure();
    if (!ac) return;
    const t0 = ac.currentTime + delay;
    const osc = ac.createOscillator();
    const g = ac.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, t0);
    g.gain.setValueAtTime(0.0001, t0);
    g.gain.exponentialRampToValueAtTime(gain, t0 + 0.012);
    g.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
    osc.connect(g).connect(ac.destination);
    osc.start(t0);
    osc.stop(t0 + dur + 0.03);
  }

  window.ArcadeAudio = {
    isMuted: () => muted,
    toggleMute: () => {
      muted = !muted;
      localStorage.setItem("beatles_arcade_mute", muted ? "1" : "0");
      return muted;
    },
    click: () => tone(540, 0.06, "sine", 0.08),
    move: () => tone(310, 0.09, "triangle", 0.13),
    capture: () => { tone(220, 0.11, "sawtooth", 0.1); tone(140, 0.14, "square", 0.08, 0.05); },
    dice: () => {
      [0, 0.06, 0.12, 0.18].forEach((d, i) => tone(300 + i * 70 + Math.random() * 80, 0.06, "square", 0.06, d));
    },
    ladder: () => [330, 440, 554, 659, 880].forEach((f, i) => tone(f, 0.11, "triangle", 0.11, i * 0.065)),
    snake: () => [600, 480, 360, 260, 180].forEach((f, i) => tone(f, 0.13, "sawtooth", 0.08, i * 0.07)),
    ballHit: (power = 0.6) => tone(180 + power * 240, 0.07, "sine", Math.min(0.22, 0.06 + power * 0.14)),
    pocket: () => { tone(160, 0.16, "triangle", 0.18); tone(95, 0.22, "sine", 0.16, 0.05); },
    win: () => [523, 659, 784, 1046].forEach((f, i) => tone(f, 0.26, "triangle", 0.14, i * 0.1)),
    lose: () => [350, 300, 250, 190].forEach((f, i) => tone(f, 0.24, "sawtooth", 0.09, i * 0.11)),
    error: () => { tone(190, 0.13, "sawtooth", 0.1); tone(150, 0.16, "sawtooth", 0.09, 0.08); },
    card: () => tone(680, 0.06, "triangle", 0.09),
    go: () => { tone(880, 0.16, "sine", 0.16); tone(1320, 0.2, "triangle", 0.14, 0.06); },
    playNotes: (freqs, stepSec = 0.24, type = "triangle") => {
      if (muted) return;
      freqs.forEach((f, i) => tone(f, stepSec * 0.9, type, 0.14, i * stepSec));
    },
    playChord: (freqs, dur = 0.55) => {
      if (muted) return;
      freqs.forEach((f) => tone(f, dur, "triangle", 0.09, 0));
    },
  };
})();
